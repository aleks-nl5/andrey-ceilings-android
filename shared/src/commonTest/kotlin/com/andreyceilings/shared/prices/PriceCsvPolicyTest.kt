package com.andreyceilings.shared.prices

import kotlin.test.*

class PriceCsvPolicyTest {
    private val source = PriceCsvCodec.decode(PRICE_CSV_GOLDEN.encodeToByteArray())
    private val item = source.last()
    private val remoteGroup = source[1]
    private val localGroup = CsvGroup("aaaa0000-0000-4000-8000-000000000003", checkNotNull(remoteGroup.groupName),
        "м.п.", QuantityMode.ENTERED_LENGTH, PlacementKind.LINE)
    private val localItem = CsvItem("bbbb0000-0000-4000-8000-000000000002", checkNotNull(item.code), localGroup.uuid,
        checkNotNull(item.title), "м.п.", QuantityMode.ENTERED_LENGTH, PlacementKind.LINE, 10.0)

    @Test fun independentIdentitiesMatchByGroupNameAndCode() {
        val planned = plan(CsvCatalog(listOf(localGroup), listOf(localItem)), listOf(item, remoteGroup))
        val row = assertIs<CsvChange.Item>(planned.first().change)
        assertEquals(localItem.copy(price = 0.0), row.after)
        assertEquals(PriceCsvStatus.UNCHANGED, planned[1].status)
        assertEquals(PriceCsvStatus.UNCHANGED, plan(CsvCatalog(listOf(localGroup), listOf(row.after)),
            listOf(item, remoteGroup)).first().status)
    }

    @Test fun codeUuidAndDeletedCandidatesCannotSilentlyPickATarget() {
        val unrelated = localItem.copy(uuid = item.itemUuid, code = "different", title = "Other")
        val ambiguous = unrelated.copy(code = localItem.code, group = remoteGroup.groupUuid)
        val cases = listOf(
            CsvCatalog(listOf(localGroup), listOf(localItem, unrelated)) to PriceCsvReason.IDENTITY_CONFLICT,
            CsvCatalog(listOf(localGroup), listOf(localItem, ambiguous)) to PriceCsvReason.IDENTITY_CONFLICT,
            CsvCatalog(listOf(localGroup), listOf(localItem), deletedCodes = setOf(localItem.code)) to PriceCsvReason.RETIRED_IDENTITY,
            CsvCatalog(listOf(localGroup), listOf(localItem), deletedItems = setOf(item.itemUuid.uppercase())) to PriceCsvReason.RETIRED_IDENTITY
        )
        for ((catalog, reason) in cases) assertEquals(reason, plan(catalog, listOf(item)).single().reason)
    }

    @Test fun groupConflictsRejectDependenciesAndRetiredGroupsCannotReturn() {
        val other = localGroup.copy(uuid = remoteGroup.groupUuid, name = "Other group")
        val sameName = CsvCatalog(listOf(localGroup, other), emptyList())
        val first = plan(sameName, listOf(remoteGroup, item))
        assertEquals(listOf(PriceCsvReason.IDENTITY_CONFLICT, PriceCsvReason.GROUP_REFERENCE), first.map { it.reason })
        val deleted = sameName.copy(groups = listOf(localGroup), deletedGroups = setOf(other.uuid))
        assertEquals(listOf(PriceCsvReason.RETIRED_IDENTITY, PriceCsvReason.GROUP_REFERENCE),
            plan(deleted, listOf(remoteGroup, item)).map { it.reason })
        val duplicate = remoteGroup.with(2 to "", 3 to remoteGroup.groupName!!.uppercase()).copy(number = 20)
        assertEquals(listOf(PriceCsvReason.DUPLICATE_SOURCE, PriceCsvReason.DUPLICATE_SOURCE, PriceCsvReason.GROUP_REFERENCE),
            plan(sameName, listOf(remoteGroup, duplicate, item)).map { it.reason })
    }

    @Test fun blankIdentityCreatesOnceAndNamesNeverIdentifyItems() {
        val blankGroup = remoteGroup.with(2 to "")
        val blankItem = item.with(2 to "", 7 to "", 8 to "")
        val empty = CsvCatalog(emptyList(), emptyList())
        val decisions = plan(empty, listOf(blankGroup, blankItem))
        assertEquals(listOf(PriceCsvStatus.NEW, PriceCsvStatus.NEW), decisions.map { it.status })
        val group = assertIs<CsvChange.Group>(decisions[0].change).after
        val after = assertIs<CsvChange.Item>(decisions[1].change).after
        assertTrue(csvNewUuid.matches(after.uuid))
        assertTrue(after.code.startsWith("custom."))
        assertEquals(group.uuid, after.group)
        assertEquals(PriceCsvReason.NAME_TAKEN, plan(CsvCatalog(listOf(group), listOf(after)),
            listOf(blankGroup, blankItem)).last().reason)
        assertEquals(PriceCsvReason.INVALID_IDENTITY,
            plan(empty, listOf(remoteGroup, item.with(7 to ""))).last().reason)
        assertEquals(PriceCsvReason.INVALID_IDENTITY,
            plan(empty, listOf(remoteGroup, item.with(8 to "1234"))).last().reason)
    }

    @Test fun duplicateSourcesAndSeparateKeysForOneLocalTargetRejectBoth() {
        val base = CsvCatalog(listOf(localGroup), listOf(localItem))
        val rival = item.with(7 to "", 9 to "Different").copy(number = 9)
        assertEquals(listOf(PriceCsvReason.DUPLICATE_SOURCE, PriceCsvReason.DUPLICATE_SOURCE),
            plan(base, listOf(item, rival)).map { it.reason })
        val byUuid = item.with(7 to localItem.uuid, 8 to "", 9 to "New title")
        assertEquals(listOf(PriceCsvReason.DUPLICATE_TARGET, PriceCsvReason.DUPLICATE_TARGET),
            plan(base, listOf(byUuid, rival)).map { it.reason })
    }

    @Test fun priceOnlyIgnoresOtherFieldsButFullRejectsIncompatibleUnits() {
        val broken = item.with(2 to "wrong", 3 to "=unsafe", 9 to "Unrelated", 10 to "шт.", 11 to "wrong")
        val fresh = item.with(7 to "", 8 to "", 9 to "Fresh").copy(number = 10)
        val base = CsvCatalog(listOf(localGroup), listOf(localItem))
        val decisions = plan(base, listOf(remoteGroup, broken, fresh), PriceCsvMode.PRICES_ONLY)
        assertEquals(listOf(PriceCsvStatus.SKIPPED, PriceCsvStatus.UPDATED, PriceCsvStatus.SKIPPED), decisions.map { it.status })
        assertEquals(localItem.copy(price = 0.0), assertIs<CsvChange.Item>(decisions[1].change).after)
        assertEquals(PriceCsvReason.INVALID_FIELDS,
            plan(base, listOf(remoteGroup, item.with(10 to "шт."))).last().reason)
        assertEquals(PriceCsvReason.INVALID_PRICE, plan(base, listOf(item.with(13 to "")), PriceCsvMode.PRICES_ONLY).single().reason)
    }

    @Test fun defaultsPartialUpdatesRenameAliasesAndUsefulErrors() {
        val empty = CsvCatalog(emptyList(), emptyList())
        val group = remoteGroup.with(2 to "", 4 to "", 5 to "ceiling_area", 6 to "")
        val fresh = item.with(7 to "", 8 to "", 10 to "", 11 to "", 12 to "")
        val created = plan(empty, listOf(fresh, group))
        val newItem = assertIs<CsvChange.Item>(created.first().change).after
        assertEquals("м²", newItem.unit)
        assertEquals(QuantityMode.CEILING_AREA, newItem.quantity)
        assertEquals(PlacementKind.NONE, newItem.placement)
        val existing = CsvCatalog(listOf(localGroup), listOf(localItem))
        val rename = remoteGroup.with(2 to localGroup.uuid, 3 to "Renamed", 4 to "", 5 to "", 6 to "")
        val unchanged = item.with(7 to localItem.uuid, 8 to "", 9 to "", 10 to "", 11 to "", 12 to "", 13 to "")
        val changes = plan(existing, listOf(unchanged, rename))
        assertEquals(localItem, assertIs<CsvChange.Item>(changes.first().change).after)
        assertEquals(localGroup.name, changes.first().renamedGroup)
        assertEquals(PriceCsvStatus.UPDATED, changes.last().status)
        val failure = plan(existing, listOf(item.with(11 to "wrong"))).single()
        assertEquals(CsvColumn.QUANTITY, failure.issue?.column)
        val badKind = CsvRow(20, CsvKind.INVALID, item.cells)
        assertEquals(PriceCsvReason.INVALID_TYPE, plan(existing, listOf(badKind)).single().reason)
    }

    @Test fun rejectedRenameBlocksOldNewAndImplicitCategoryReferences() {
        val other = localGroup.copy(uuid = remoteGroup.groupUuid, name = "Other group")
        val own = localItem.copy(group = other.uuid)
        val catalog = CsvCatalog(listOf(localGroup, other), listOf(own))
        val conflicting = remoteGroup.with(2 to other.uuid, 3 to localGroup.name)
        for (reference in listOf(other.name, localGroup.name, "")) {
            val position = item.with(7 to own.uuid, 8 to own.code, 3 to reference)
            for (rows in listOf(listOf(conflicting, position), listOf(position, conflicting))) {
                val decisions = plan(catalog, rows).associateBy { it.row }
                assertEquals(PriceCsvReason.IDENTITY_CONFLICT, decisions.getValue(conflicting.number).reason)
                assertEquals(PriceCsvReason.GROUP_REFERENCE, decisions.getValue(position.number).reason)
                assertTrue(decisions.values.all { it.change == null })
            }
            val prices = plan(catalog, listOf(conflicting, position), PriceCsvMode.PRICES_ONLY)
            assertEquals(PriceCsvStatus.UPDATED, prices.last().status)
        }
        val badParameters = remoteGroup.with(2 to other.uuid, 3 to "New name", 5 to "bad")
        assertEquals(PriceCsvReason.GROUP_REFERENCE,
            plan(catalog, listOf(badParameters, item.with(7 to own.uuid, 8 to own.code, 3 to ""))).last().reason)
        val unrelated = localItem.copy(uuid = "bbbb0000-0000-4000-8000-000000000099", code = "unrelated", title = "Unrelated")
        val independent = item.with(7 to unrelated.uuid, 8 to unrelated.code, 9 to unrelated.title, 3 to localGroup.name)
        val rejectedOther = remoteGroup.with(2 to other.uuid, 3 to "New name", 5 to "bad")
        assertEquals(PriceCsvStatus.UPDATED,
            plan(catalog.copy(items = listOf(own, unrelated)), listOf(rejectedOther, independent)).last().status)
    }

    @Test fun identityErrorsPointToActualInvalidOrDuplicateColumn() {
        val base = CsvCatalog(listOf(localGroup), listOf(localItem))
        val badCode = plan(base, listOf(item.with(7 to localItem.uuid, 8 to "bad code"))).single()
        assertEquals(CsvIssue(CsvColumn.CODE, "bad code"), badCode.issue)
        val badUuid = plan(base, listOf(item.with(7 to "bad uuid"))).single()
        assertEquals(CsvIssue(CsvColumn.UUID, "bad uuid"), badUuid.issue)
        val retired = plan(base.copy(deletedCodes = setOf(localItem.code)), listOf(item)).single()
        assertEquals(CsvColumn.CODE, retired.issue?.column)
        val twin = item.with(7 to "", 8 to "", 9 to checkNotNull(item.title)).copy(number = 20)
        // Keep the escaped CSV spelling for the title in this fixture.
        val duplicate = plan(base, listOf(item, twin.with(9 to item.cells[9])))
        assertTrue(duplicate.all { it.reason == PriceCsvReason.DUPLICATE_SOURCE && it.issue?.column == CsvColumn.TITLE })
    }

    @Test fun detailPagesExposeEveryRejectionAfterManyChanges() {
        val decisions = (2..206).map { CsvDecision(it, PriceCsvStatus.UPDATED) } +
            (207..311).map { CsvDecision(it, PriceCsvStatus.REJECTED, PriceCsvReason.INVALID_PRICE) } +
            CsvDecision(312, PriceCsvStatus.UNCHANGED)
        val pages = CsvDetailPages(decisions)
        assertEquals(4, pages.pageCount(false))
        assertEquals((2..311).toList(), (0 until pages.pageCount(false)).flatMap { pages.page(false, it) }.map { it.row })
        assertEquals(2, pages.pageCount(true))
        assertEquals((207..306).toList(), pages.page(true, 0).map { it.row })
        assertEquals((307..311).toList(), pages.page(true, 1).map { it.row })
        assertTrue(pages.page(true, 2).isEmpty())
        assertTrue(pages.page(false, -1).isEmpty())
        assertEquals(0, CsvDetailPages(emptyList()).pageCount(false))
    }

    private fun plan(catalog: CsvCatalog, rows: List<CsvRow>, mode: PriceCsvMode = PriceCsvMode.ALL_PARAMETERS): List<CsvDecision> {
        var next = 0
        return PriceCsvPolicy(catalog, rows, mode) { "eeee0000-0000-4000-8000-${(++next).toString().padStart(12, '0')}" }.plan {}
    }

    private fun CsvRow.with(vararg fields: Pair<Int, String>) = copy(source = null, cells = cells.toMutableList().apply {
        fields.forEach { (index, value) -> set(index, value) }
    })
}
