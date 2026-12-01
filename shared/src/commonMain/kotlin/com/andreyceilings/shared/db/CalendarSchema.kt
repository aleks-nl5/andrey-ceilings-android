package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import kotlinx.datetime.TimeZone
import org.kotlincrypto.hash.sha2.SHA256

private fun calendarDefinitions(driver: SqlDriver): List<String> = driver.executeQuery(
    null,
    "SELECT sql FROM sqlite_master WHERE name GLOB 'calendar_*' ORDER BY name",
    { cursor ->
        val definitions = mutableListOf<String>()
        while (cursor.next().value) {
            definitions += checkNotNull(cursor.getString(0)).replace(Regex("\\s+"), " ").trim().removeSuffix(";")
        }
        QueryResult.Value(definitions)
    },
    0,
).value

internal fun calendarSchemaExists(driver: SqlDriver): Boolean = calendarDefinitions(driver).isNotEmpty()

internal fun hasV27CalendarSchema(driver: SqlDriver): Boolean =
    calendarDefinitions(driver).any { it.startsWith("CREATE TABLE calendar_types ") && "'clipboard_check'" in it }

internal fun hasV30CalendarSchema(driver: SqlDriver): Boolean =
    calendarDefinitions(driver).any { it.startsWith("CREATE TABLE calendar_sync_rule_intent ") }

internal fun hasV29CalendarSchema(driver: SqlDriver): Boolean =
    calendarDefinitions(driver).any { it.startsWith("CREATE TABLE calendar_portable_intent ") }

internal fun hasV28CalendarSchema(driver: SqlDriver): Boolean =
    calendarDefinitions(driver).any { it.startsWith("CREATE TABLE calendar_days ") && "startSecond != endSecond" in it }

fun verifyCalendarStructure(driver: SqlDriver, version: Long) {
    val allDefinitions = calendarDefinitions(driver)
    val portable = allDefinitions.filter { it.startsWith("CREATE TABLE calendar_portable_intent ") }
    if (version >= 29) {
        check(portable == listOf("CREATE TABLE calendar_portable_intent ( singleton INTEGER NOT NULL PRIMARY KEY CHECK(singleton = 1), remindersRequested INTEGER CHECK(remindersRequested IN (0, 1)), busyRequested INTEGER CHECK(busyRequested IN (0, 1)) )")) {
            "Invalid portable calendar integration intent schema"
        }
    } else check(portable.isEmpty())
    val ruleIntents = allDefinitions.filter { it.startsWith("CREATE TABLE calendar_sync_rule_intent ") }
    if (version >= 30) {
        check(ruleIntents == listOf("CREATE TABLE calendar_sync_rule_intent ( rootUuid TEXT NOT NULL, originalDay INTEGER NOT NULL, following INTEGER NOT NULL CHECK(following IN (0, 1)), suspended INTEGER NOT NULL CHECK(suspended IN (0, 1)), PRIMARY KEY(rootUuid, originalDay, following), FOREIGN KEY(rootUuid, originalDay, following) REFERENCES calendar_work_integrations(rootUuid, originalDay, following) ON DELETE CASCADE )")) {
            "Invalid portable sync rule intent schema"
        }
    } else check(ruleIntents.isEmpty())
    val definitions = allDefinitions - portable.toSet() - ruleIntents.toSet()
    if (version < 25) {
        check(definitions.isEmpty()) { "Calendar schema requires version 25" }
        return
    }
    check(definitions.size == if (version >= 26) 24 else 19)
    // v28 changes exactly one CHECK in calendar_days. Normalize that known
    // delta only, then use the exact audited v27 fingerprint for all other DDL.
    if (version >= 28) check(definitions.count { it.startsWith("CREATE TABLE calendar_days ") } == 1)
    val audited = if (version >= 28) definitions.map { definition ->
        if (definition.startsWith("CREATE TABLE calendar_days ")) {
            check("startSecond != endSecond" in definition) { "Missing overnight calendar constraint" }
            definition.replace("startSecond != endSecond", "startSecond < endSecond")
        } else definition
    } else definitions
    val signature = SHA256().digest(audited.joinToString("\n").encodeToByteArray()).toHexString()
    val expectedSignature = when {
        version >= 27 -> CALENDAR_V27_SIGNATURE
        version == 26L -> CALENDAR_V26_SIGNATURE
        else -> CALENDAR_V25_SIGNATURE
    }
    check(signature == expectedSignature) { "Invalid calendar schema" }
}

fun verifyCalendarContents(driver: SqlDriver, version: Long = PriceCatalogSchema.version) {
    fun count(sql: String): Long = driver.executeQuery(null, sql, { cursor ->
        check(cursor.next().value)
        QueryResult.Value(checkNotNull(cursor.getLong(0)))
    }, 0).value

    if (version >= 30) {
        check(count("""
            SELECT count(*) FROM calendar_sync_rule_intent i LEFT JOIN calendar_work_integrations w
                USING(rootUuid, originalDay, following)
            WHERE w.syncMode IS NULL OR w.syncMode != 'ON' OR i.suspended NOT IN (0, 1)
        """.trimIndent()) == 0L)
    }
    if (version >= 29) {
        check(count("SELECT count(*) FROM calendar_portable_intent WHERE singleton = 1") == 1L)
        check(count("SELECT count(*) FROM calendar_portable_intent WHERE remindersRequested NOT IN (0, 1) OR busyRequested NOT IN (0, 1)") == 0L)
    }
    if (version >= 26) {
        check(count("SELECT count(*) FROM calendar_integration_settings") == 1L)
        check(count("""
            SELECT count(*) FROM calendar_type_reminders r JOIN calendar_type_integrations t USING(typeCode)
            WHERE t.customReminders = 0
        """.trimIndent()) == 0L)
        check(count("""
            SELECT count(*) FROM calendar_work_reminders r JOIN calendar_work_integrations w
                USING(rootUuid, originalDay, following)
            WHERE w.reminderMode IS NULL OR w.reminderMode NOT IN ('ADD', 'REPLACE')
        """.trimIndent()) == 0L)
    }
    if (version >= 27) {
        val icons = com.andreyceilings.shared.calendar.CalendarWorkIcon.entries.joinToString(",") { "'${it.code}'" }
        check(count("SELECT count(*) FROM calendar_types WHERE icon NOT IN ($icons)") == 0L) {
            "Invalid calendar icon"
        }
    }
    check(count("SELECT count(*) FROM calendar_settings") == 1L)
    check(count("SELECT count(*) FROM calendar_types WHERE code IN ('MEASURE','INSTALL','DELIVER','OTHER')") == 4L)
    check(count("""
        SELECT count(*) FROM calendar_works w LEFT JOIN calendar_rules r ON r.workUuid = w.uuid
        WHERE (w.kind = 'SEGMENT') != (r.workUuid IS NOT NULL)
            OR NOT EXISTS (SELECT 1 FROM calendar_days d WHERE d.workUuid = w.uuid AND d.dayOffset = 0)
            OR lastDay != dateDay + (SELECT max(dayOffset) FROM calendar_days d WHERE d.workUuid = w.uuid)
            OR EXISTS (SELECT 1 FROM calendar_days d WHERE d.workUuid = w.uuid
                AND ((w.timeMode = 'TIMED') != (d.startSecond IS NOT NULL)
                    OR (d.overrideFields != 0 AND (w.kind != 'OVERRIDE' OR w.timeMode != 'TIMED'))))
            OR (r.untilDay IS NOT NULL AND r.untilDay < w.dateDay)
            OR (w.explicitCeilings = 0 AND EXISTS (SELECT 1 FROM calendar_ceilings c WHERE c.workUuid = w.uuid))
    """.trimIndent()) == 0L) { "Invalid calendar schedule" }
    check(count("""
        SELECT count(*) FROM calendar_exceptions e
        JOIN calendar_works s ON s.uuid = e.segmentUuid
        LEFT JOIN calendar_works o ON o.uuid = e.overrideUuid
        WHERE s.kind != 'SEGMENT' OR (o.uuid IS NOT NULL AND o.kind NOT IN ('OVERRIDE','SINGLE'))
    """.trimIndent()) == 0L) { "Invalid calendar exception" }
    driver.executeQuery(null, """
        SELECT zoneId FROM calendar_settings WHERE zoneId IS NOT NULL
        UNION SELECT zoneId FROM calendar_works
    """.trimIndent(), { cursor ->
        while (cursor.next().value) TimeZone.of(checkNotNull(cursor.getString(0)))
        QueryResult.Unit
    }, 0).value
}

private const val CALENDAR_V25_SIGNATURE = "cae9557977546a56ad7f53399ac68c0e8296b7d6244eeb1bb619d1cc91d667fa"

private const val CALENDAR_V26_SIGNATURE = "5c4c0e288607af703de07c931ae843ac6e6e6c57012a2f4c3b1177c1ecf9a171"

private const val CALENDAR_V27_SIGNATURE = "bc9dff8d791c10ddd9e748eba289c524a1844cac56bf758bc7edf2ee9f68447d"
