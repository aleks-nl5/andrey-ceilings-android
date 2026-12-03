package com.andreyceilings.shared.db

import com.andreyceilings.shared.prices.*
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers

/** Groups are ordinary editable rows. UUID, never the name, owns item membership. */
class PriceGroupRepository(private val database: PrototypeDatabase) {
    private val queries = database.priceGroupsQueries
    fun all() = queries.selectGroups().executeAsList()
    fun observeAll() = queries.selectGroups().asFlow().mapToList(Dispatchers.Default)
    fun find(uuid: String) = queries.selectGroup(uuid).executeAsOneOrNull()
    fun findByName(name: String) = queries.selectGroupByName(normalizedNameKey(name)).executeAsOneOrNull()

    fun create(
        name: String, now: Long, defaultUnit: String? = null,
        defaultQuantityMode: QuantityMode = QuantityMode.MANUAL,
        defaultPlacementKind: PlacementKind = PlacementKind.NONE
    ): String = insert(newRecordUuid(), name.trim(), now, defaultUnit?.trim(), defaultQuantityMode, defaultPlacementKind)

    internal fun insertImported(group: CsvGroup, now: Long) {
        require(csvNewUuid.matches(group.uuid))
        insert(group.uuid, group.name, now, group.unit, group.quantity, group.placement)
    }

    private fun insert(
        uuid: String, name: String, now: Long, defaultUnit: String?,
        defaultQuantityMode: QuantityMode, defaultPlacementKind: PlacementKind
    ): String {
        validate(name, defaultUnit, defaultQuantityMode)
        return queries.insertGroup(uuid, name, normalizedNameKey(name), defaultUnit,
            defaultQuantityMode.value, defaultPlacementKind.value, now, now).executeAsOneOrNull()
            ?: throw DuplicateGroupName()
    }

    /** For the P1 compatibility editor and the isolated legacy-import proof only. */
    fun ensureByName(name: String, now: Long): String = database.transactionWithResult {
        queries.claimCatalogWrite()
        findByName(name)?.uuid ?: create(name, now)
    }

    fun update(
        uuid: String, expectedUpdatedAt: Long, name: String, now: Long,
        defaultUnit: String? = null, defaultQuantityMode: QuantityMode = QuantityMode.MANUAL,
        defaultPlacementKind: PlacementKind = PlacementKind.NONE
    ) = database.transaction {
        updateInTransaction(uuid, expectedUpdatedAt, name.trim(), now, defaultUnit?.trim(),
            defaultQuantityMode, defaultPlacementKind)
    }

    internal fun updateInTransaction(
        uuid: String, expectedUpdatedAt: Long, name: String, now: Long, defaultUnit: String?,
        defaultQuantityMode: QuantityMode, defaultPlacementKind: PlacementKind
    ) {
        validate(name, defaultUnit, defaultQuantityMode)
        val written = queries.updateGroupIfVersion(name, normalizedNameKey(name), defaultUnit,
            defaultQuantityMode.value, defaultPlacementKind.value, now, uuid, expectedUpdatedAt).executeAsOneOrNull()
        if (written == null) {
            check(find(uuid)?.updatedAt == expectedUpdatedAt) { throw PriceCatalogConflict() }
            if (findByName(name)?.uuid?.let { it != uuid } == true) throw DuplicateGroupName()
            throw PriceCatalogConflict()
        }
    }

    /** Rename alone preserves defaults as well as item membership. */
    fun rename(uuid: String, expectedUpdatedAt: Long, name: String, now: Long) {
        val group = checkNotNull(find(uuid)) { "Групу видалено. Оновіть дані." }
        update(uuid, expectedUpdatedAt, name, now, group.defaultUnit,
            QuantityMode.entries.single { it.value == group.defaultQuantityMode },
            PlacementKind.entries.single { it.value == group.defaultPlacementKind })
    }

    fun delete(uuid: String, expectedUpdatedAt: Long, now: Long) = database.transaction {
        queries.claimCatalogWrite()
        val current = find(uuid)
        if (current == null || current.updatedAt != expectedUpdatedAt) throw PriceCatalogConflict()
        if (queries.deleteGroupIfVersion(now, uuid, expectedUpdatedAt).executeAsOneOrNull() == null)
            throw PriceGroupNotEmpty()
    }

    private fun validate(name: String, unit: String?, mode: QuantityMode) {
        require(name.isNotBlank()) { "Вкажіть назву групи." }
        if (unit != null) PriceParameters.validate(unit.trim(), mode)
    }
}
