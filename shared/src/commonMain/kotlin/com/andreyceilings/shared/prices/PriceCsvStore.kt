package com.andreyceilings.shared.prices

import com.andreyceilings.shared.db.PriceRepository
import com.andreyceilings.shared.db.Price_catalog_items
import com.andreyceilings.shared.db.Price_groups
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.newRecordUuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Exact row content is the preview basis, including identities, timestamps and tombstones. */
internal data class CsvDatabaseSnapshot(val groups: List<Price_groups>, val items: List<Price_catalog_items>) {
    fun catalog() = CsvCatalog(
        groups.filter { it.deletedAt == null }.map { row ->
            CsvGroup(row.uuid, row.name, row.defaultUnit, QuantityMode.entries.single { it.value == row.defaultQuantityMode },
                PlacementKind.entries.single { it.value == row.defaultPlacementKind })
        },
        items.filter { it.deletedAt == null }.map { row ->
            CsvItem(row.uuid, row.code, row.groupUuid, row.title, row.unit,
                QuantityMode.entries.single { it.value == row.quantityMode },
                PlacementKind.entries.single { it.value == row.placementKind }, row.price)
        },
        groups.filter { it.deletedAt != null }.mapTo(hashSetOf()) { it.uuid },
        items.filter { it.deletedAt != null }.mapTo(hashSetOf()) { it.uuid },
        items.filter { it.deletedAt != null }.mapTo(hashSetOf()) { it.code }
    )
}

class PriceCsvPreview internal constructor(
    internal val owner: PriceCsvStore,
    internal val basis: CsvDatabaseSnapshot,
    internal val mode: PriceCsvMode,
    internal val decisions: List<CsvDecision>
) {
    internal var committed = false
    val counts = decisions.groupingBy { it.status }.eachCount().toMap()
    val hasWrites: Boolean get() = (counts[PriceCsvStatus.NEW] ?: 0) + (counts[PriceCsvStatus.UPDATED] ?: 0) > 0
    internal val hasAliases = decisions.any { it.renamedGroup != null }
    val isPartial: Boolean get() = (counts[PriceCsvStatus.REJECTED] ?: 0) + (counts[PriceCsvStatus.SKIPPED] ?: 0) > 0

    // Delay projecting field values until the user opens a row. Bound presentation, not input.
    internal val beforeGroupNames by lazy { basis.groups.associate { it.uuid to it.name } }
    internal val afterGroupNames by lazy {
        beforeGroupNames + decisions.mapNotNull { (it.change as? CsvChange.Group)?.after }
            .associate { it.uuid to it.name }
    }
    internal val detailPages by lazy { CsvDetailPages(decisions) }
}

/** Bound each detail page without hiding any rejected or changed record. */
internal class CsvDetailPages(decisions: List<CsvDecision>) {
    private val all by lazy { decisions.filter { it.status != PriceCsvStatus.UNCHANGED || it.renamedGroup != null } }
    private val rejected by lazy { decisions.filter { it.status == PriceCsvStatus.REJECTED } }
    private fun rows(rejectedOnly: Boolean) = if (rejectedOnly) rejected else all

    fun pageCount(rejectedOnly: Boolean): Int = (rows(rejectedOnly).size + PAGE_SIZE - 1) / PAGE_SIZE

    fun page(rejectedOnly: Boolean, index: Int): List<CsvDecision> {
        val records = rows(rejectedOnly)
        if (index !in 0 until pageCount(rejectedOnly)) return emptyList()
        val start = index * PAGE_SIZE
        return records.subList(start, minOf(start + PAGE_SIZE, records.size))
    }

    private companion object { const val PAGE_SIZE = 100 }
}

enum class PriceCsvApplyResult { APPLIED, STALE, ALREADY_APPLIED }

/** One instance per database session. Android supplies restore admission around every transaction. */
class PriceCsvStore(
    private val database: PrototypeDatabase,
    private val nowMillis: () -> Long,
    private val admit: (() -> Unit) -> Unit = { it() }
) {
    private val repository = PriceRepository(database)
    private val queries = database.priceGroupsQueries
    private val confirms = Mutex()
    private var retired = false

    /** Called under Android's exclusive restore gate. */
    fun retire() { retired = true }

    suspend fun requireActiveSession() = withContext(Dispatchers.Default) { admit { check(!retired) } }

    suspend fun preview(bytes: ByteArray, mode: PriceCsvMode): PriceCsvPreview {
        val scope = currentCoroutineContext()
        val rows = withContext(Dispatchers.Default) { PriceCsvCodec.decode(bytes, scope::ensureActive, requirePrice = mode == PriceCsvMode.PRICES_ONLY) }
        val basis = readSnapshot()
        return withContext(Dispatchers.Default) {
            PriceCsvPreview(this@PriceCsvStore, basis, mode,
                PriceCsvPolicy(basis.catalog(), rows, mode, ::newRecordUuid).plan(scope::ensureActive))
        }
    }

    suspend fun export(groupUuids: Set<String>?, language: PriceCsvLanguage = PriceCsvLanguage.UK): ByteArray {
        val basis = readSnapshot()
        return withContext(Dispatchers.Default) {
            val scope = currentCoroutineContext()
            val catalog = basis.catalog()
            val groups = catalog.groups.filter { groupUuids == null || it.uuid in groupUuids }
                .sortedWith(compareBy({ normalizedNameKey(it.name) }, { it.uuid }))
            if (groupUuids != null && groups.size != groupUuids.size) throw PriceCsvFormatException(PriceCsvFormatError.CATALOG)
            val groupNames = groups.associate { it.uuid to csvEscape(it.name) }
            val items = catalog.items.filter { it.group in groupNames }
                .sortedWith(compareBy({ normalizedNameKey(it.title) }, { it.uuid }))
            val records = sequence {
                for (group in groups) yield(listOf(
                    "2", "GROUP", group.uuid, groupNames.getValue(group.uuid), csvEscape(group.unit.orEmpty()),
                    group.quantity.value, group.placement.value, "", "", "", "", "", "", ""
                ))
                for (item in items) {
                    val price = PriceCatalogRules.formatSalePrice(item.price)
                    if ('\u0000' in item.title || '\u0000' in item.unit || csvPrice(price) != item.price) throw PriceCsvFormatException(PriceCsvFormatError.CATALOG)
                    yield(listOf("2", "ITEM", item.group, groupNames.getValue(item.group), "", "", "",
                        item.uuid, csvEscape(item.code), csvEscape(item.title), csvEscape(item.unit),
                        item.quantity.value, item.placement.value, price))
                }
            }
            PriceCsvCodec.encode(records, scope::ensureActive, language)
        }
    }

    suspend fun apply(preview: PriceCsvPreview): PriceCsvApplyResult {
        if (preview.owner !== this) return PriceCsvApplyResult.STALE
        val caller = currentCoroutineContext()
        return confirms.withLock {
            if (preview.committed) return@withLock PriceCsvApplyResult.ALREADY_APPLIED
            var result = PriceCsvApplyResult.STALE
            // The caller's job is checked before each write and at the commit boundary.
            // Retain the committed outcome before switching back to the UI dispatcher.
            withContext(Dispatchers.Default + NonCancellable) {
                admit {
                    if (!retired) {
                        caller.ensureActive()
                        result = database.transactionWithResult {
                            queries.claimCatalogWrite()
                            val current = snapshot()
                            if (current != preview.basis) return@transactionWithResult PriceCsvApplyResult.STALE
                            write(preview, current, caller::ensureActive)
                            caller.ensureActive()
                            PriceCsvApplyResult.APPLIED
                        }
                        if (result == PriceCsvApplyResult.APPLIED) preview.committed = true
                    }
                }
            }
            result
        }
    }

    private fun write(preview: PriceCsvPreview, current: CsvDatabaseSnapshot, checkpoint: () -> Unit) {
        val groups = current.groups.associateBy { it.uuid }
        val items = current.items.associateBy { it.uuid }
        val changes = preview.decisions.asSequence()
            .filter { it.status == PriceCsvStatus.UPDATED || it.status == PriceCsvStatus.NEW }
            .map { checkNotNull(it.change) }.toList()
        val now = nowMillis()
        changes.filterIsInstance<CsvChange.Group>().forEach { change ->
            checkpoint()
            val next = change.after
            if (change.before == null) repository.groups.insertImported(next, now)
            else repository.groups.updateInTransaction(next.uuid, groups.getValue(next.uuid).updatedAt,
                next.name, now, next.unit, next.quantity, next.placement)
        }
        changes.filterIsInstance<CsvChange.Item>().forEach { change ->
            checkpoint()
            val next = change.after
            if (change.before == null) repository.insertImported(next, now)
            else {
                val original = items.getValue(next.uuid)
                if (preview.mode == PriceCsvMode.PRICES_ONLY) repository.updateSalePrice(original, next.price, now)
                else repository.updateConfiguredInTransaction(original, next.group, next.title, next.unit,
                    next.quantity, next.placement, next.price, now)
            }
        }
    }

    private suspend fun readSnapshot(): CsvDatabaseSnapshot = withContext(Dispatchers.Default) {
        var result: CsvDatabaseSnapshot? = null
        admit {
            check(!retired)
            result = database.transactionWithResult { snapshot() }
        }
        checkNotNull(result)
    }

    private fun snapshot() = CsvDatabaseSnapshot(
        queries.selectGroupsForCsv().executeAsList(),
        queries.selectItemsForCsv().executeAsList()
    )
}
