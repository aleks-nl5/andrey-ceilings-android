package com.andreyceilings.shared.prices

enum class PriceCsvMode { PRICES_ONLY, ALL_PARAMETERS }
enum class PriceCsvStatus { NEW, UPDATED, UNCHANGED, SKIPPED, REJECTED }
enum class PriceCsvReason {
    INVALID_FIELDS, INVALID_IDENTITY, DUPLICATE_SOURCE, RETIRED_IDENTITY, IDENTITY_CONFLICT,
    DUPLICATE_TARGET, NAME_TAKEN, CODE_TAKEN, GROUP_REFERENCE, INVALID_PRICE, NEW_IN_PRICE_ONLY,
    GROUP_IN_PRICE_ONLY
}

internal data class CsvGroup(
    val uuid: String,
    val name: String,
    val unit: String?,
    val quantity: QuantityMode,
    val placement: PlacementKind
)

internal data class CsvItem(
    val uuid: String,
    val code: String,
    val group: String,
    val title: String,
    val unit: String,
    val quantity: QuantityMode,
    val placement: PlacementKind,
    val price: Double
)

internal data class CsvCatalog(
    val groups: List<CsvGroup>,
    val items: List<CsvItem>,
    val deletedGroups: Set<String> = emptySet(),
    val deletedItems: Set<String> = emptySet(),
    val deletedCodes: Set<String> = emptySet()
)

internal sealed interface CsvChange {
    val row: Int

    data class Group(override val row: Int, val before: CsvGroup?, val after: CsvGroup) : CsvChange
    data class Item(override val row: Int, val before: CsvItem?, val after: CsvItem) : CsvChange
}

internal data class CsvDecision(
    val row: Int,
    val status: PriceCsvStatus,
    val reason: PriceCsvReason? = null,
    val change: CsvChange? = null
)

private val uuidSyntax = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)
internal val csvNewUuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)
private val codeSyntax = Regex("[a-zA-Z_][a-zA-Z0-9_.-]*")
private val quantities = QuantityMode.entries.associateBy { it.value }
private val placements = PlacementKind.entries.associateBy { it.value }

private fun validLabel(text: String): Boolean = text.isNotBlank() && '\u0000' !in text
private fun present(text: String): String? = text.takeUnless(String::isEmpty)
private fun nameKey(text: String?): String? = text?.let(::normalizedNameKey)?.let(::present)
private fun validUnit(unit: String, quantity: QuantityMode): Boolean =
    runCatching { PriceParameters.validate(unit, quantity) }.isSuccess

private fun <T, K : Any> List<T>.indexedBy(key: (T) -> K?): Map<K, List<T>> = buildMap<K, MutableList<T>> {
    for (row in this@indexedBy) key(row)?.let { getOrPut(it, ::mutableListOf).add(row) }
}

/** Source and destination indexes are built before any records are accepted. */
internal class PriceCsvPolicy(
    private val catalog: CsvCatalog,
    private val rows: List<CsvRow>,
    private val mode: PriceCsvMode,
    private val uuid: () -> String
) {
    private val full = mode == PriceCsvMode.ALL_PARAMETERS
    private val groupRows = rows.filter { it.kind == CsvKind.GROUP }
    private val itemRows = rows.filter { it.kind == CsvKind.ITEM }
    private val groupsByUuid = catalog.groups.indexedBy { it.uuid.lowercase() }
    private val groupsByName = catalog.groups.associateBy { normalizedNameKey(it.name) }
    private val itemsByUuid = catalog.items.indexedBy { it.uuid.lowercase() }
    private val itemsByCode = catalog.items.indexedBy { it.code }
    private val itemsByName = catalog.items.associateBy { normalizedNameKey(it.title) }
    private val itemsByGroupCode = catalog.items.associateBy { it.group to it.code }
    private val retiredGroups = catalog.deletedGroups.mapTo(hashSetOf()) { it.lowercase() }
    private val retiredItems = catalog.deletedItems.mapTo(hashSetOf()) { it.lowercase() }
    private val sourceGroupUuid = groupRows.indexedBy { present(it.groupUuid.lowercase()) }
    private val sourceGroupName = groupRows.indexedBy { nameKey(it.groupName) }
    private val sourceItemUuid = itemRows.indexedBy { present(it.itemUuid.lowercase()) }
    private val sourceItemCode = itemRows.indexedBy { it.code?.let(::present) }
    private val sourceItemTitle = if (full) itemRows.indexedBy { nameKey(it.title) } else emptyMap()

    fun plan(checkpoint: () -> Unit): List<CsvDecision> {
        val groupMatches = if (full) groupRows.associate { it.number to matchGroup(it) } else emptyMap()
        val groupTargets = groupRows.indexedBy { groupMatches[it.number]?.value?.uuid }
        val groups = groupRows.associate { row ->
            checkpoint()
            val match = groupMatches[row.number]
            row.number to when {
                match == null -> row.skip(PriceCsvReason.GROUP_IN_PRICE_ONLY)
                match.error != null -> row.reject(match.error)
                groupTargets[match.value?.uuid].orEmpty().size > 1 -> row.reject(PriceCsvReason.DUPLICATE_TARGET)
                else -> planGroup(row, match.value)
            }
        }
        val itemMatches = itemRows.associate { it.number to matchItem(it) }
        val itemTargets = itemRows.indexedBy { itemMatches[it.number]?.value?.uuid }
        val decisions = itemRows.map { row ->
            checkpoint()
            val match = itemMatches.getValue(row.number)
            when {
                match.error != null -> row.reject(match.error)
                itemTargets[match.value?.uuid].orEmpty().size > 1 -> row.reject(PriceCsvReason.DUPLICATE_TARGET)
                else -> planItem(row, match.value, groups)
            }
        }
        val destinations = decisions.indexedBy { decision ->
            (decision.change as? CsvChange.Item)?.after?.let { it.group to it.code }
        }
        val items = decisions.associate { decision ->
            val to = (decision.change as? CsvChange.Item)?.after
            decision.row to if (to != null && destinations[to.group to to.code].orEmpty().size > 1)
                CsvDecision(decision.row, PriceCsvStatus.REJECTED, PriceCsvReason.CODE_TAKEN) else decision
        }
        return rows.map { groups[it.number] ?: items.getValue(it.number) }
    }

    private data class Match<T>(val value: T? = null, val error: PriceCsvReason? = null)

    private fun matchGroup(row: CsvRow): Match<CsvGroup> {
        val id = row.groupUuid.lowercase()
        val key = nameKey(row.groupName)
        if (row.groupUuid.isNotEmpty() && !uuidSyntax.matches(row.groupUuid))
            return Match(error = PriceCsvReason.INVALID_IDENTITY)
        val duplicate = sourceGroupUuid[id].orEmpty().size > 1 || sourceGroupName[key].orEmpty().size > 1
        if (id in retiredGroups) return Match(error = PriceCsvReason.RETIRED_IDENTITY)
        val byId = groupsByUuid[id].orEmpty()
        val byName = groupsByName[key]
        if (byId.size > 1 || (byId.size == 1 && byName != null && byId.single() != byName))
            return Match(error = if (duplicate) PriceCsvReason.DUPLICATE_SOURCE else PriceCsvReason.IDENTITY_CONFLICT)
        return Match(byId.singleOrNull() ?: byName, PriceCsvReason.DUPLICATE_SOURCE.takeIf { duplicate })
    }

    private fun planGroup(row: CsvRow, before: CsvGroup?): CsvDecision {
        val name = row.groupName?.takeIf(::validLabel) ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val quantity = quantities[row.cells[5]] ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val placement = placements[row.cells[6]] ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val rawUnit = csvText(row.cells[4]) ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val unit = present(rawUnit)
        if (row.cells.subList(7, 14).any(String::isNotEmpty) || (unit != null && (!validLabel(unit) || !validUnit(unit, quantity))))
            return row.reject(PriceCsvReason.INVALID_FIELDS)
        if (before == null && row.groupUuid.isNotEmpty() && !csvNewUuid.matches(row.groupUuid))
            return row.reject(PriceCsvReason.INVALID_IDENTITY)
        val after = CsvGroup(before?.uuid ?: present(row.groupUuid) ?: uuid(), name, unit, quantity, placement)
        return row.change(before, after, CsvChange.Group(row.number, before, after))
    }

    private fun matchItem(row: CsvRow): Match<CsvItem> {
        val id = row.itemUuid.lowercase()
        val code = row.code ?: return Match(error = PriceCsvReason.INVALID_IDENTITY)
        if ((id.isNotEmpty() && !uuidSyntax.matches(row.itemUuid)) ||
            (code.isNotEmpty() && code !in itemsByCode && code !in catalog.deletedCodes && !codeSyntax.matches(code)))
            return Match(error = PriceCsvReason.INVALID_IDENTITY)
        val duplicate = sourceItemUuid[id].orEmpty().size > 1 || sourceItemCode[code].orEmpty().size > 1 ||
            (full && sourceItemTitle[nameKey(row.title)].orEmpty().size > 1)
        if (id in retiredItems || code in catalog.deletedCodes)
            return Match(error = PriceCsvReason.RETIRED_IDENTITY)
        val byId = itemsByUuid[id].orEmpty()
        val byCode = itemsByCode[code].orEmpty()
        if (byId.size > 1 || byCode.size > 1 ||
            (byId.size == 1 && byCode.size == 1 && byId.single() != byCode.single()))
            return Match(error = if (duplicate) PriceCsvReason.DUPLICATE_SOURCE else PriceCsvReason.IDENTITY_CONFLICT)
        return Match(byId.singleOrNull() ?: byCode.singleOrNull(), PriceCsvReason.DUPLICATE_SOURCE.takeIf { duplicate })
    }

    private fun planItem(row: CsvRow, before: CsvItem?, groups: Map<Int, CsvDecision>): CsvDecision {
        val price = csvPrice(row.cells[13]) ?: return row.reject(PriceCsvReason.INVALID_PRICE)
        if (!full) {
            if (before == null) return row.skip(PriceCsvReason.NEW_IN_PRICE_ONLY)
            val after = before.copy(price = price)
            return row.change(before, after, CsvChange.Item(row.number, before, after))
        }
        val group = resolveGroup(row, groups) ?: return row.reject(PriceCsvReason.GROUP_REFERENCE)
        val title = row.title?.takeIf(::validLabel) ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val unit = csvText(row.cells[10])?.takeIf(::validLabel) ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val quantity = quantities[row.cells[11]] ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        val placement = placements[row.cells[12]] ?: return row.reject(PriceCsvReason.INVALID_FIELDS)
        if (row.cells.subList(4, 7).any(String::isNotEmpty) || !validUnit(unit, quantity))
            return row.reject(PriceCsvReason.INVALID_FIELDS)
        val titleOwner = itemsByName[normalizedNameKey(title)]
        if (titleOwner != null && titleOwner != before) return row.reject(PriceCsvReason.NAME_TAKEN)
        val suppliedCode = checkNotNull(row.code)
        if (before == null && (row.itemUuid.isEmpty() != suppliedCode.isEmpty() ||
                (row.itemUuid.isNotEmpty() && !csvNewUuid.matches(row.itemUuid))))
            return row.reject(PriceCsvReason.INVALID_IDENTITY)
        val code = before?.code ?: present(suppliedCode) ?: "custom.${uuid()}"
        val codeOwner = itemsByGroupCode[group to code]
        if (codeOwner != null && codeOwner != before) return row.reject(PriceCsvReason.CODE_TAKEN)
        val after = CsvItem(before?.uuid ?: present(row.itemUuid) ?: uuid(), code, group, title, unit, quantity, placement, price)
        return row.change(before, after, CsvChange.Item(row.number, before, after))
    }

    private fun resolveGroup(row: CsvRow, groups: Map<Int, CsvDecision>): String? {
        val id = row.groupUuid.lowercase()
        val name = row.groupName ?: return null
        val key = nameKey(name)
        if (id in retiredGroups || (id.isNotEmpty() && !uuidSyntax.matches(row.groupUuid))) return null
        val bySourceId = sourceGroupUuid[id].orEmpty()
        val bySourceName = sourceGroupName[key].orEmpty()
        if (bySourceId.size > 1 || bySourceName.size > 1) return null
        val fromId = bySourceId.singleOrNull()?.let { groups.getValue(it.number) }
        val fromName = bySourceName.singleOrNull()?.let { groups.getValue(it.number) }
        if (fromId?.status == PriceCsvStatus.REJECTED || fromName?.status == PriceCsvStatus.REJECTED) return null
        val activeIds = groupsByUuid[id].orEmpty()
        if (activeIds.size > 1) return null
        val idTarget = (fromId?.change as? CsvChange.Group)?.after?.uuid ?: activeIds.singleOrNull()?.uuid
        val nameTarget = (fromName?.change as? CsvChange.Group)?.after?.uuid ?: groupsByName[key]?.uuid
        if (idTarget != null && nameTarget != null && idTarget != nameTarget) return null
        return idTarget ?: nameTarget
    }
}

private fun CsvRow.reject(reason: PriceCsvReason) = CsvDecision(number, PriceCsvStatus.REJECTED, reason)
private fun CsvRow.skip(reason: PriceCsvReason) = CsvDecision(number, PriceCsvStatus.SKIPPED, reason)
private fun <T> CsvRow.change(before: T?, after: T, change: CsvChange): CsvDecision =
    CsvDecision(number, when (before) {
        null -> PriceCsvStatus.NEW
        after -> PriceCsvStatus.UNCHANGED
        else -> PriceCsvStatus.UPDATED
    }, change = change)
