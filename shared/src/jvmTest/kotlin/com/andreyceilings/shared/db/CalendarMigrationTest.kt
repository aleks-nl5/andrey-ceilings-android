package com.andreyceilings.shared.db

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.calendar.*
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import java.io.File
import java.nio.file.Files
import kotlin.test.*

class CalendarMigrationTest {
    @Test fun v27To28KeepsExistingCalendarRowsAndEnablesOvernight() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            PriceCatalogSchema.create(driver)
            removeAuditGenerationSchema(driver)
            driver.execute(null, "DROP TABLE calculator_preferences", 0)
            driver.execute(null, "DROP TABLE calendar_sync_rule_intent", 0)
            driver.execute(null, "DROP TABLE calendar_portable_intent", 0)
            // Construct the exact previously deployed calendar_days DDL,
            // not a hybrid schema; all other current DDL is unchanged.
            val sql = driver.executeQuery(null, "SELECT sql FROM sqlite_master WHERE name='calendar_days'", { cursor ->
                check(cursor.next().value)
                app.cash.sqldelight.db.QueryResult.Value(checkNotNull(cursor.getString(0)))
            }, 0).value
            driver.execute(null, "DROP TABLE calendar_days", 0)
            driver.execute(null, sql.replace("startSecond != endSecond", "startSecond < endSecond"), 0)
            driver.execute(null, "PRAGMA user_version=27", 0)
            PriceCatalogSchema.verifyStructure(driver, 27)
            val date = LocalDate(2026, 12, 1)
            val repo = CalendarRepository(PrototypeDatabase(driver))
            val old = CalendarWorkDraft(date, WorkSchedule(WorkTimeMode.TIMED, TimeZone.UTC,
                listOf(WorkDay(0, kotlinx.datetime.LocalTime(9, 0), kotlinx.datetime.LocalTime(10, 0)))), "Existing", "MEASURE")
            val key = assertIs<CalendarSaveResult.Saved>(repo.save(CalendarSave(old))).key
            assertFailsWith<IllegalStateException> {
                PriceCatalogSchema.migrate(driver, 27, 28, AfterVersion(27) { error("Injected failure") })
            }
            PriceCatalogSchema.verifyStructure(driver, 27)
            assertEquals(old.schedule, repo.exact(key)?.draft?.schedule)
            PriceCatalogSchema.migrate(driver, 27, 28)
            driver.execute(null, "PRAGMA user_version=28", 0)
            openDesktopPriceCatalog(driver, true)
            PriceCatalogSchema.verifyStructure(driver, PriceCatalogSchema.version)
            assertEquals(old.schedule, repo.exact(key)?.draft?.schedule)
            val night = old.copy(schedule = old.schedule.copy(days = listOf(
                WorkDay(0, kotlinx.datetime.LocalTime(23, 0), kotlinx.datetime.LocalTime(0, 0)))))
            val nightKey = assertIs<CalendarSaveResult.Saved>(repo.save(CalendarSave(night))).key
            assertEquals(night.schedule, repo.exact(nightKey)?.draft?.schedule)
            verifyCalendarContents(driver)
        }
    }

    @Test fun v28PortableIntentMigrationPreservesLegacySettingsAndExplicitChoices() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            removeAuditGenerationSchema(driver)
            driver.execute(null, "DROP TABLE calculator_preferences", 0)
            driver.execute(null, "DROP TABLE calendar_sync_rule_intent", 0)
            driver.execute(null, "DROP TABLE calendar_portable_intent", 0)
            driver.execute(null, "UPDATE calendar_integration_settings SET syncEnabled = 1", 0)
            PriceCatalogSchema.verifyStructure(driver, 28)
            assertFailsWith<IllegalStateException> {
                PriceCatalogSchema.migrate(driver, 28, 29, AfterVersion(28) { error("Injected failure") })
            }
            PriceCatalogSchema.verifyStructure(driver, 28)
            PriceCatalogSchema.migrate(driver, 28, 29)
            PriceCatalogSchema.verifyStructure(driver, 29)
            assertFailsWith<IllegalStateException> {
                PriceCatalogSchema.migrate(driver, 29, 30, AfterVersion(29) { error("Injected rule-intent failure") })
            }
            PriceCatalogSchema.verifyStructure(driver, 29)
            PriceCatalogSchema.migrate(driver, 29, 30)
            PriceCatalogSchema.verifyStructure(driver, 30)
            val repository = CalendarIntegrationRepository(PrototypeDatabase(driver))
            val legacy = repository.snapshot().settings
            assertTrue(legacy.syncEnabled)
            assertNull(legacy.remindersRequested)
            assertNull(legacy.busyRequested)
            assertFalse(legacy.remindersIntended(false))
            assertTrue(legacy.remindersIntended(true))
            val configured = legacy.copy(remindersRequested = true, busyRequested = true)
            repository.save(configured)
            val restored = CalendarIntegrationRepository(PrototypeDatabase(driver)).snapshot().settings
            assertEquals(configured, restored)
            assertTrue(restored.remindersIntended(false))
            assertTrue(restored.busyIntended(false))
            assertFalse(restored.copy(remindersEnabled = false).remindersIntended(true))
            assertFalse(restored.copy(remindersRequested = false).remindersIntended(true))
            assertFalse(restored.copy(busyRequested = false).busyIntended(true))
            verifyCalendarContents(driver)
        }
    }

    @Test fun portableRuleSuspensionSurvivesReopenAndExplicitReactivation() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val calendar = CalendarRepository(db)
            val integrations = CalendarIntegrationRepository(db)
            val date = LocalDate(2026, 12, 1)
            val draft = CalendarWorkDraft(date, WorkSchedule(WorkTimeMode.DATE_ONLY, TimeZone.UTC,
                listOf(WorkDay(0))), "Portable sync", "MEASURE")
            val key = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(draft,
                integration = CalendarWorkIntegration(syncMode = CalendarSyncMode.ON)))).key
            val rule = integrations.snapshot().enabledSyncRules().single()
            assertEquals(false, integrations.snapshot().syncRuleIntents[rule])
            integrations.applySyncTransition(false)
            val reopened = CalendarIntegrationRepository(PrototypeDatabase(driver))
            assertEquals(true, reopened.snapshot().syncRuleIntents[rule])
            assertFalse(reopened.snapshot().managed(checkNotNull(calendar.exact(key))))
            reopened.saveWork(key, CalendarEditScope.THIS_AND_FOLLOWING, CalendarWorkIntegration(syncMode = CalendarSyncMode.ON))
            assertEquals(false, reopened.snapshot().syncRuleIntents[rule])
            assertTrue(reopened.snapshot().managed(checkNotNull(calendar.exact(key))))
            reopened.applySyncTransition(false)
            reopened.applySyncTransition(true)
            assertEquals(false, reopened.snapshot().syncRuleIntents[rule])
            verifyCalendarContents(driver)
        }
    }

    @Test fun currentCalendarIntegrationReopenAndCorruptionAudit() = reopen(false) {
        JdbcSqliteDriver("jdbc:sqlite:${it.absolutePath}")
    }

    @Test fun currentEncryptedWindowsCalendarIntegrationReopenAndCorruptionAudit() = windows(false)

    @kotlin.test.Ignore
    @Test fun populatedV24RollbackMigrationAndReopen() = reopen(true) {
        JdbcSqliteDriver("jdbc:sqlite:${it.absolutePath}")
    }

    @kotlin.test.Ignore
    @Test fun encryptedWindowsMigrationAndCalendarReopen() = windows(true)

    private fun windows(historical: Boolean) {
        if (!System.getProperty("os.name").startsWith("Windows", true)) return
        val key = ByteArray(32) { 25 }
        try { reopen(historical) { SqlCipherWindowsDriverFactory.open(it, key) } }
        finally { key.fill(0) }
    }

    private fun reopen(historical: Boolean, open: (File) -> SqlDriver) {
        val directory = Files.createTempDirectory("work-calendar-migration").toFile()
        val file = directory.resolve("work.db")
        try {
            val (project, revision, bytes) = open(file).use { driver ->
                driver.execute(null, "PRAGMA foreign_keys = ON", 0)
                PriceCatalogSchema.create(driver)
                val db = PrototypeDatabase(driver)
                val source = MeasurementPricingFixture.seed(db)
                val quotes = ImmutableEstimateRepository(db)
                val quote = quotes.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 830)
                val payload = assertNotNull(quotes.revision(quote.initialRevisionUuid)).detailsJson
                if (historical) {
                    removeEmptyCalendarSchema(driver)
                    driver.execute(null, "PRAGMA user_version = 24", 0)
                    PriceCatalogSchema.verifyStructure(driver, 24)
                } else {
                    driver.execute(null, "PRAGMA user_version = ${PriceCatalogSchema.version}", 0)
                    PriceCatalogSchema.verifyStructure(driver)
                }
                Triple(source.projectId, quote.initialRevisionUuid, payload)
            }
            val date = LocalDate(2026, 12, 1)
            val workKey = open(file).use { driver ->
                driver.execute(null, "PRAGMA foreign_keys = ON", 0)
                if (historical) {
                    assertFailsWith<IllegalStateException> {
                        PriceCatalogSchema.migrate(driver, 24, 25, AfterVersion(24) { error("Injected migration failure") })
                    }
                    PriceCatalogSchema.verifyStructure(driver, 24)
                    assertEquals(24L, PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version"))
                    PriceCatalogSchema.migrate(driver, 24, 25)
                    driver.execute(null, "PRAGMA user_version = 25", 0)
                    PriceCatalogSchema.verifyStructure(driver, 25)
                } else assertEquals(PriceCatalogSchema.version, PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version"))
                val db = PrototypeDatabase(driver)
                val calendar = CalendarRepository(db)
                assertEquals(4, calendar.types().size)
                if (!historical) {
                    CalendarWorkIcon.entries.forEach { icon ->
                        calendar.saveType(CalendarWorkType("custom-${icon.code}", icon.code, 0x23ff44, icon.code, 45, false))
                    }
                    assertFailsWith<IllegalArgumentException> {
                        calendar.saveType(CalendarWorkType("bad", "Unsupported", 0, "invalid", 45, false))
                    }
                }
                assertTrue(calendar.period(WorkDateRange(date, date), TimeZone.UTC).isEmpty())
                assertEquals(bytes, assertNotNull(ImmutableEstimateRepository(db).revision(revision)).detailsJson)
                val uuid = assertNotNull(ProjectRepository(db).find(project)).uuid
                calendar.saveSettings(CalendarSettings(TimeZone.of("Europe/Kyiv"), null, emptySet()))
                val key = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(
                    CalendarWorkDraft(date, WorkSchedule(WorkTimeMode.DATE_ONLY, TimeZone.UTC, listOf(WorkDay(0))),
                        "Calendar-only content", "MEASURE", projectUuid = uuid)
                ))).key
                if (historical) {
                    assertFailsWith<IllegalStateException> {
                        PriceCatalogSchema.migrate(driver, 25, 26, AfterVersion(25) { error("Injected v26 failure") })
                    }
                    PriceCatalogSchema.verifyStructure(driver, 25)
                    assertEquals(25L, PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version"))
                }
                assertEquals("Calendar-only content", calendar.exact(key)?.draft?.title)
                key
            }
            open(file).use { driver ->
                openDesktopPriceCatalog(driver, true)
                assertEquals(PriceCatalogSchema.version, PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version"))
                val db = PrototypeDatabase(driver)
                val calendar = CalendarRepository(db)
                val integrations = CalendarIntegrationRepository(db)
                assertEquals(CalendarIntegrationSettings(), integrations.snapshot().settings)
                val work = assertNotNull(calendar.exact(workKey))
                val rules = CalendarWorkIntegration(ReminderMode.OFF, syncMode = CalendarSyncMode.ON)
                assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(work.draft, work.key, work.version, integration = rules)))
                assertEquals(rules, integrations.snapshot().overrides(workKey))
                assertEquals("Calendar-only content", calendar.exact(workKey)?.draft?.title)
                assertEquals("Europe/Kyiv", calendar.settings().zone.id)
                verifyCalendarContents(driver)
            }
            open(file).use { driver ->
                openDesktopPriceCatalog(driver, true)
                val db = PrototypeDatabase(driver)
                val rules = CalendarWorkIntegration(ReminderMode.OFF, syncMode = CalendarSyncMode.ON)
                assertEquals(rules, CalendarIntegrationRepository(db).snapshot().overrides(workKey))
                val calendar = CalendarRepository(db)
                assertEquals("Calendar-only content", calendar.exact(workKey)?.draft?.title)
                if (!historical) {
                    assertEquals(CalendarWorkIcon.entries.map { it.code }.toSet(),
                        calendar.types().filter { it.label != null }.map { it.icon }.toSet())
                    assertEquals(4, calendar.types().count { it.label == null })
                }
                driver.execute(null, "DROP INDEX calendar_single_range", 0)
                assertFails { verifyCalendarStructure(driver, PriceCatalogSchema.version) }
            }
        } finally { directory.deleteRecursively() }
    }
}
