package com.andreyceilings.shared.prices

enum class PriceCsvMode { PRICES_ONLY, ALL_PARAMETERS }
enum class PriceCsvStatus { NEW, UPDATED, UNCHANGED, SKIPPED, REJECTED }
enum class PriceCsvReason {
    INVALID_FIELDS, INVALID_IDENTITY, DUPLICATE_SOURCE, RETIRED_IDENTITY, IDENTITY_CONFLICT,
    DUPLICATE_TARGET, NAME_TAKEN, CODE_TAKEN, GROUP_REFERENCE, INVALID_PRICE, NEW_IN_PRICE_ONLY,
    GROUP_IN_PRICE_ONLY, INVALID_TYPE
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
    val change: CsvChange? = null,
    val name: String? = null,
    val issue: CsvIssue? = null,
    val renamedGroup: String? = null
)

internal data class CsvIssue(val column: CsvColumn, val value: String)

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
    private val groupsById = catalog.groups.associateBy { it.uuid }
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
                match.error != null -> row.rejectMatch(match)
                groupTargets[match.value?.uuid].orEmpty().size > 1 -> row.reject(PriceCsvReason.DUPLICATE_TARGET)
                else -> planGroup(row, match.value)
            }
        }
        // Index accepted new names and previous names. Rejected group records
        // block explicit dependants; no silent fallback to another category.
        val aliases = mutableMapOf<String, MutableList<CsvDecision>>()
        for (source in groupRows) {
            checkpoint()
            val decision = groups.getValue(source.number)
            // A rejected match may not have a single value. Still register all
            // candidate names, including the old name reached by a conflicting UUID.
            val candidates = groupsByUuid[source.groupUuid.lowercase()].orEmpty()
            val previous = (decision.change as? CsvChange.Group)?.before
                ?: groupMatches[source.number]?.value
            val names = (listOfNotNull(nameKey(source.groupName), nameKey(previous?.name)) +
                candidates.mapNotNull { nameKey(it.name) }).distinct()
            for (name in names) aliases.getOrPut(name) { mutableListOf() }.add(decision)
        }
        val plannedGroups = groups.values.mapNotNull { (it.change as? CsvChange.Group)?.after }.associateBy { it.uuid }
        val itemMatches = itemRows.associate { it.number to matchItem(it) }
        val itemTargets = itemRows.indexedBy { itemMatches[it.number]?.value?.uuid }
        val decisions = itemRows.map { row ->
            checkpoint()
            val match = itemMatches.getValue(row.number)
            when {
                match.error != null -> row.rejectMatch(match)
                itemTargets[match.value?.uuid].orEmpty().size > 1 -> row.reject(PriceCsvReason.DUPLICATE_TARGET)
                else -> planItem(row, match.value, aliases, plannedGroups)
            }
        }
        val destinations = decisions.indexedBy { decision ->
            (decision.change as? CsvChange.Item)?.after?.let { it.group to it.code }
        }
        val items = decisions.associate { decision ->
            val to = (decision.change as? CsvChange.Item)?.after
            decision.row to if (to != null && destinations[to.group to to.code].orEmpty().size > 1)
                decision.copy(status = PriceCsvStatus.REJECTED, reason = PriceCsvReason.CODE_TAKEN, change = null,
                    issue = CsvIssue(CsvColumn.CODE, to.code)) else decision
        }
        return rows.map { row -> when (row.kind) {
            CsvKind.GROUP -> groups.getValue(row.number)
            CsvKind.ITEM -> items.getValue(row.number)
            CsvKind.INVALID -> row.reject(PriceCsvReason.INVALID_TYPE, CsvColumn.TYPE)
        } }
    }

    private data class Match<T>(val value: T? = null, val error: PriceCsvReason? = null,
        val column: CsvColumn? = null)

    private fun CsvRow.rejectMatch(match: Match<*>): CsvDecision {
        val reason = checkNotNull(match.error)
        return match.column?.let { reject(reason, it) } ?: reject(reason)
    }

    private fun matchGroup(row: CsvRow): Match<CsvGroup> {
        val id = row.groupUuid.lowercase()
        val key = nameKey(row.groupName)
        if (row.groupUuid.isNotEmpty() && !uuidSyntax.matches(row.groupUuid))
            return Match(error = PriceCsvReason.INVALID_IDENTITY)
        val duplicateColumn = when {
            sourceGroupUuid[id].orEmpty().size > 1 -> CsvColumn.UUID
            sourceGroupName[key].orEmpty().size > 1 -> CsvColumn.GROUP
            else -> null
        }
        val duplicate = duplicateColumn != null
        if (id in retiredGroups) return Match(error = PriceCsvReason.RETIRED_IDENTITY)
        val byId = groupsByUuid[id].orEmpty()
        val byName = groupsByName[key]
        if (byId.size > 1 || (byId.size == 1 && byName != null && byId.single() != byName))
            return Match(error = if (duplicate) PriceCsvReason.DUPLICATE_SOURCE else PriceCsvReason.IDENTITY_CONFLICT,
                column = duplicateColumn ?: CsvColumn.GROUP)
        return Match(byId.singleOrNull() ?: byName, PriceCsvReason.DUPLICATE_SOURCE.takeIf { duplicate }, duplicateColumn)
    }

    private fun planGroup(row: CsvRow, before: CsvGroup?): CsvDecision {
        val name = if (row.cells[3].isBlank()) before?.name else row.groupName?.takeIf(::validLabel)
        if (name == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.GROUP)
        val quantity = if (row.cells[5].isBlank()) before?.quantity ?: QuantityMode.MANUAL else quantities[row.cells[5]]
        if (quantity == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.QUANTITY)
        val placement = if (row.cells[6].isBlank()) before?.placement ?: PlacementKind.NONE else placements[row.cells[6]]
        if (placement == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.PLACEMENT)
        val unit = if (row.cells[4].isBlank()) {
            if (before == null) defaultUnit(quantity, null) else before.unit
        } else csvText(row.cells[4])?.takeIf(::validLabel)
            ?: return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.UNIT)
        for ((index, column) in listOf(9 to CsvColumn.TITLE, 13 to CsvColumn.PRICE, 8 to CsvColumn.CODE)) {
            if (row.cells[index].isNotBlank()) return row.reject(PriceCsvReason.INVALID_FIELDS, column)
        }
        if (unit != null && !validUnit(unit, quantity)) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.UNIT)
        if (before == null && row.groupUuid.isNotEmpty() && !csvNewUuid.matches(row.groupUuid))
            return row.reject(PriceCsvReason.INVALID_IDENTITY)
        val after = CsvGroup(before?.uuid ?: present(row.groupUuid) ?: uuid(), name, unit, quantity, placement)
        return row.change(before, after, CsvChange.Group(row.number, before, after))
    }

    private fun defaultUnit(quantity: QuantityMode, inherited: String?): String =
        inherited?.takeIf { validUnit(it, quantity) } ?: when (quantity) {
            QuantityMode.MANUAL -> "шт."
            QuantityMode.CEILING_AREA -> "м²"
            QuantityMode.CEILING_PERIMETER, QuantityMode.ENTERED_LENGTH -> "м.п."
        }

    private fun matchItem(row: CsvRow): Match<CsvItem> {
        val id = row.itemUuid.lowercase()
        val code = row.code ?: return Match(error = PriceCsvReason.INVALID_IDENTITY, column = CsvColumn.CODE)
        if (id.isNotEmpty() && !uuidSyntax.matches(row.itemUuid))
            return Match(error = PriceCsvReason.INVALID_IDENTITY, column = CsvColumn.UUID)
        if (code.isNotEmpty() && code !in itemsByCode && code !in catalog.deletedCodes && !codeSyntax.matches(code))
            return Match(error = PriceCsvReason.INVALID_IDENTITY, column = CsvColumn.CODE)
        val duplicateColumn = when {
            sourceItemUuid[id].orEmpty().size > 1 -> CsvColumn.UUID
            sourceItemCode[code].orEmpty().size > 1 -> CsvColumn.CODE
            full && sourceItemTitle[nameKey(row.title)].orEmpty().size > 1 -> CsvColumn.TITLE
            else -> null
        }
        val duplicate = duplicateColumn != null
        if (id in retiredItems || code in catalog.deletedCodes)
            return Match(error = PriceCsvReason.RETIRED_IDENTITY,
                column = if (id in retiredItems) CsvColumn.UUID else CsvColumn.CODE)
        val byId = itemsByUuid[id].orEmpty()
        val byCode = itemsByCode[code].orEmpty()
        if (byId.size > 1 || byCode.size > 1 ||
            (byId.size == 1 && byCode.size == 1 && byId.single() != byCode.single()))
            return Match(error = if (duplicate) PriceCsvReason.DUPLICATE_SOURCE else PriceCsvReason.IDENTITY_CONFLICT,
                column = duplicateColumn ?: if (byId.size > 1) CsvColumn.UUID else CsvColumn.CODE)
        return Match(byId.singleOrNull() ?: byCode.singleOrNull(), PriceCsvReason.DUPLICATE_SOURCE.takeIf { duplicate }, duplicateColumn)
    }

    private fun planItem(row: CsvRow, before: CsvItem?, aliases: Map<String, List<CsvDecision>>,
        plannedGroups: Map<String, CsvGroup>): CsvDecision {
        if (!full && before == null) return row.skip(PriceCsvReason.NEW_IN_PRICE_ONLY)
        val price = if (full && before != null && row.cells[13].isBlank()) before.price else csvPrice(row.cells[13])
        if (price == null) return row.reject(PriceCsvReason.INVALID_PRICE, CsvColumn.PRICE)
        if (!full) {
            val existing = checkNotNull(before)
            val after = existing.copy(price = price)
            return row.change(existing, after, CsvChange.Item(row.number, existing, after))
        }
        val group = resolveGroup(row, before, aliases, plannedGroups)
            ?: return row.reject(PriceCsvReason.GROUP_REFERENCE, CsvColumn.GROUP)
        val title = if (row.cells[9].isBlank()) before?.title else row.title?.takeIf(::validLabel)
        if (title == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.TITLE)
        val quantity = if (row.cells[11].isBlank()) before?.quantity ?: group.quantity else quantities[row.cells[11]]
        if (quantity == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.QUANTITY)
        val placement = if (row.cells[12].isBlank()) before?.placement ?: group.placement else placements[row.cells[12]]
        if (placement == null) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.PLACEMENT)
        val unit = if (row.cells[10].isBlank()) before?.unit ?: defaultUnit(quantity, group.unit)
            else csvText(row.cells[10])?.takeIf(::validLabel)
        if (unit == null || !validUnit(unit, quantity)) return row.reject(PriceCsvReason.INVALID_FIELDS, CsvColumn.UNIT)
        val titleOwner = itemsByName[normalizedNameKey(title)]
        if (titleOwner != null && titleOwner != before) return row.reject(PriceCsvReason.NAME_TAKEN, CsvColumn.TITLE)
        val suppliedCode = checkNotNull(row.code)
        if (before == null) {
            if (row.itemUuid.isEmpty() != suppliedCode.isEmpty())
                return row.reject(PriceCsvReason.INVALID_IDENTITY,
                    if (row.itemUuid.isEmpty()) CsvColumn.UUID else CsvColumn.CODE)
            if (row.itemUuid.isNotEmpty() && !csvNewUuid.matches(row.itemUuid))
                return row.reject(PriceCsvReason.INVALID_IDENTITY, CsvColumn.UUID)
        }
        val code = before?.code ?: present(suppliedCode) ?: "custom.${uuid()}"
        val codeOwner = itemsByGroupCode[group.uuid to code]
        if (codeOwner != null && codeOwner != before) return row.reject(PriceCsvReason.CODE_TAKEN, CsvColumn.CODE)
        val after = CsvItem(before?.uuid ?: present(row.itemUuid) ?: uuid(), code, group.uuid, title, unit, quantity, placement, price)
        val alias = row.groupName?.takeIf { it.isNotBlank() && normalizedNameKey(it) != normalizedNameKey(group.name) }
        return row.change(before, after, CsvChange.Item(row.number, before, after)).copy(renamedGroup = alias)
    }

    private fun resolveGroup(row: CsvRow, before: CsvItem?, aliases: Map<String, List<CsvDecision>>,
        plannedGroups: Map<String, CsvGroup>): CsvGroup? {
        val key = if (row.cells[3].isBlank()) {
            // An omitted category retains membership, but is still a dependency
            // of any rejected GROUP row targeting that membership.
            nameKey(before?.group?.let { groupsById[it]?.name })
        } else nameKey(row.groupName)
        if (key == null) return null
        val sources = aliases[key].orEmpty()
        if (sources.size > 1 || sources.any { it.status == PriceCsvStatus.REJECTED }) return null
        val fromSource = (sources.singleOrNull()?.change as? CsvChange.Group)?.after
        val existing = groupsByName[key]
        if (fromSource != null && existing != null && fromSource.uuid != existing.uuid) return null
        return fromSource ?: existing?.let { plannedGroups[it.uuid] ?: it }
    }
}

private fun CsvRow.displayName(): String? = (title?.takeIf { it.isNotBlank() } ?: groupName)?.take(200)
private fun CsvRow.reject(reason: PriceCsvReason, column: CsvColumn = when (reason) {
    PriceCsvReason.INVALID_TYPE -> CsvColumn.TYPE
    PriceCsvReason.INVALID_PRICE -> CsvColumn.PRICE
    PriceCsvReason.NAME_TAKEN -> if (kind == CsvKind.GROUP) CsvColumn.GROUP else CsvColumn.TITLE
    PriceCsvReason.CODE_TAKEN -> CsvColumn.CODE
    PriceCsvReason.GROUP_REFERENCE -> CsvColumn.GROUP
    else -> if (value(CsvColumn.UUID).isNotBlank() || kind == CsvKind.GROUP) CsvColumn.UUID else CsvColumn.CODE
}) = CsvDecision(number, PriceCsvStatus.REJECTED, reason, name = displayName(),
    issue = CsvIssue(column, value(column).take(200)))
private fun CsvRow.skip(reason: PriceCsvReason) = CsvDecision(number, PriceCsvStatus.SKIPPED, reason, name = displayName())
private fun <T> CsvRow.change(before: T?, after: T, change: CsvChange): CsvDecision =
    CsvDecision(number, when (before) {
        null -> PriceCsvStatus.NEW
        after -> PriceCsvStatus.UNCHANGED
        else -> PriceCsvStatus.UPDATED
    }, change = change, name = displayName())
