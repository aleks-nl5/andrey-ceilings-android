package com.andreyceilings.shared.prices

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.localization.AppLanguage
import com.andreyceilings.shared.localization.appLanguageResourceEnvironment
import org.jetbrains.compose.resources.DensityQualifier
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ThemeQualifier
import org.jetbrains.compose.resources.getString
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlin.test.*

class PriceCatalogP2FlowTest {
    @Test fun emptyGroupRenameAndDeletionEmitWithoutAnyItemUpdate(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            val db = PrototypeDatabase(driver)
            val repository = PriceRepository(db)
            val store = PriceCatalogStore(repository) { 1L }
            val events = Channel<List<PriceCatalogItem>>(Channel.UNLIMITED)
            val groupEvents = Channel<List<PriceCatalogGroup>>(Channel.UNLIMITED)
            val itemJob = launch { store.items.collect { events.send(it) } }
            val groupJob = launch { store.groups.collect { groupEvents.send(it) } }
            try {
                withTimeout(10000) {
                    assertTrue(events.receive().isEmpty())
                    assertTrue(groupEvents.receive().isEmpty())
                    val uuid = store.saveGroup(null, PriceGroupDraft("Порожня", "шт."))
                    var allGroups = groupEvents.receive()
                    while (allGroups.none { it.uuid == uuid }) allGroups = groupEvents.receive()
                    assertEquals("Порожня", allGroups.single().name)
                    val id = store.saveConfigured(null, ConfiguredPriceDraft("Позиція", uuid, "шт.", "12"))
                    var rows = events.receive()
                    while (rows.none { it.id == id }) rows = events.receive()
                    val original = repository.find(id)!!
                    val open = PriceItemEditor.open(rows.single())
                    store.saveGroup(allGroups.single(), PriceGroupDraft("Нова назва", "год."))
                    do { rows = events.receive() } while (rows.singleOrNull()?.category != "Нова назва")
                    assertEquals(original.updatedAt, rows.single().updatedAt)
                    assertEquals(original, repository.find(id)!!.copy(category = original.category))
                    assertEquals(uuid, open.draft.groupUuid)
                    assertEquals("шт.", open.draft.unit)
                    assertNull(open.draft.validationProblem(store.groups.first()))
                    store.saveConfigured(open.original, open.draft.copy(salePriceText = "13"))
                    val latest = store.items.first().single()
                    store.delete(latest)
                    val group = store.groups.first().single()
                    store.deleteGroup(group)
                    do { allGroups = groupEvents.receive() } while (allGroups.isNotEmpty())
                    assertNull(activePriceFilter(uuid, allGroups))
                    assertEquals(uuid, open.draft.groupUuid)
                    assertNotNull(open.draft.validationProblem(allGroups))
                    assertFailsWith<PriceCatalogConflict> { store.saveConfigured(null, open.draft) }
                }
            } finally { itemJob.cancelAndJoin(); groupJob.cancelAndJoin() }
        }
    }

    @Test fun quickPricePreservesMigratedDisplayTextExactly() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            val db = PrototypeDatabase(driver)
            val repository = PriceRepository(db)
            val store = PriceCatalogStore(repository) { 500L }
            val group = store.saveGroup(null, PriceGroupDraft("Group"))
            store.saveConfigured(null, ConfiguredPriceDraft("Title", group, "шт.", "10"))
            // v5 display strings are intentionally not normalized during migration.
            driver.execute(null, "UPDATE price_items SET title = '  Title  ', unit = ' шт. '", 0)
            val initial = store.items.first().single()
            store.quickPrice(initial, "999999999,99")
            val saved = store.items.first().single()
            assertEquals(initial.copy(price = 999_999_999.99, updatedAt = saved.updatedAt), saved)
        }
    }

    @OptIn(InternalResourceApi::class)
    @Test fun databaseErrorsRemainDistinctFromDuplicatesAndStaleVersions() = runBlocking {
        val uk = appLanguageResourceEnvironment(AppLanguage.UKRAINIAN, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val en = appLanguageResourceEnvironment(AppLanguage.ENGLISH, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        suspend fun catalogErrorMessage(error: Exception) = getString(uk, catalogErrorResource(error))
        assertEquals("Категорія з такою назвою вже існує", catalogErrorMessage(DuplicateGroupName()))
        assertEquals("Позиція з такою назвою вже існує", catalogErrorMessage(DuplicateItemTitle()))
        assertEquals("Дані змінилися. Оновіть і повторіть", catalogErrorMessage(PriceCatalogConflict()))
        for (problem in CatalogValidation.entries) {
            val mapped = catalogErrorResource(CatalogValidationFailure(problem))
            assertEquals(catalogValidationResource(problem), mapped)
            assertTrue(getString(uk, mapped).isNotBlank())
            assertTrue(getString(en, mapped).isNotBlank())
            assertNotEquals(getString(uk, mapped), getString(en, mapped))
        }
        val failure = IllegalStateException("SQLCipher I/O failure")
        assertFalse(catalogErrorMessage(failure).contains("вже існує"))
        assertEquals("Could not save your changes. Check the values and the database status.",
            getString(en, catalogErrorResource(failure)))
    }
    @Test fun invalidStoreInputKeepsCanonicalRowsAndTypedValidation() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val repository = PriceRepository(PrototypeDatabase(driver))
            val store = PriceCatalogStore(repository) { 500L }
            val group = store.saveGroup(null, PriceGroupDraft("Validation group"))
            val draft = ConfiguredPriceDraft("Title", group, "шт.", "10")
            val id = store.saveConfigured(null, draft)
            // Production initialization includes the starter catalog. Identify
            // the new row by its ID and verify all rows, not just that item.
            val beforeItems = store.items.first()
            val beforeGroups = store.groups.first()
            val before = beforeItems.single { it.id == id }
            fun assertUnchanged(items: List<PriceCatalogItem>, groups: List<PriceCatalogGroup>) {
                assertEquals(beforeItems, items)
                assertEquals(beforeGroups, groups)
            }
            assertEquals(CatalogValidation.GROUP_NAME, assertFailsWith<CatalogValidationFailure> {
                store.saveGroup(null, PriceGroupDraft())
            }.problem)
            assertUnchanged(store.items.first(), store.groups.first())
            assertEquals(CatalogValidation.AREA_UNIT, assertFailsWith<CatalogValidationFailure> {
                store.saveConfigured(before, draft.copy(quantityMode = QuantityMode.CEILING_AREA))
            }.problem)
            assertUnchanged(store.items.first(), store.groups.first())
            assertEquals(CatalogValidation.AMOUNT, assertFailsWith<CatalogValidationFailure> {
                store.quickPrice(before, "2,")
            }.problem)
            assertUnchanged(store.items.first(), store.groups.first())
        }
    }

}
