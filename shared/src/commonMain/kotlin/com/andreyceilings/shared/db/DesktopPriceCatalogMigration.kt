package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** Narrow v3–v7 Windows probe for installations that did not persist user_version. */
fun openDesktopPriceCatalog(driver: SqlDriver, previouslyExisting: Boolean) {
    val database = PrototypeDatabase(driver)
    val persistedVersion = driver.executeQuery(null, "PRAGMA user_version", { cursor ->
        cursor.next(); QueryResult.Value(checkNotNull(cursor.getLong(0)))
    }, 0).value
    check(persistedVersion <= PriceCatalogSchema.version) { "Unsupported future database version" }
    database.transaction {
        // Acquire the writer lock before probing. Two concurrent first opens must
        // not both observe the old schema. Preserve the old token until DDL succeeds;
        // even this lock-acquiring write rolls back on any failure.
        driver.execute(null, "PRAGMA user_version = $persistedVersion", 0)
        fun columns(table: String): Set<String> = driver.executeQuery(null,
            "PRAGMA table_info($table)", { cursor ->
                val names = mutableSetOf<String>()
                while (cursor.next().value) cursor.getString(1)?.let(names::add)
                QueryResult.Value(names)
            }, 0).value
        if (!previouslyExisting) {
            // A competing opener may have created it while we waited for the lock.
            if (columns("projects").isEmpty()) PriceCatalogSchema.create(driver)
        }
        // A competing opener may also have upgraded the structure while we waited for the lock.
        val wallVersionSchema = driver.executeQuery(null,
            "SELECT count(*) FROM sqlite_master WHERE name = 'ceiling_refresh_unchanged_wall_versions'", { cursor ->
                cursor.next(); QueryResult.Value(cursor.getLong(0) == 1L)
            }, 0).value
        val consolidatedSchema = driver.executeQuery(null,
            "SELECT count(*) FROM sqlite_master WHERE name GLOB 'consolidated_*'", { cursor ->
                cursor.next(); QueryResult.Value(cursor.getLong(0) != 0L)
            }, 0).value
        val structuralVersion = when {
            calendarSchemaExists(driver) -> {
                val calendarVersion = when {
                    persistedVersion >= 35L ||
                        persistedVersion == 0L && columns("audit_v35_evidence").isNotEmpty() -> 35L
                    persistedVersion >= 34L ||
                        persistedVersion == 0L && columns("audit_v34_run").isNotEmpty() -> 34L
                    persistedVersion >= 33L ||
                        persistedVersion == 0L && columns("audit_v33_finance_summary").isNotEmpty() -> 33L
                    persistedVersion >= 32L ||
                        persistedVersion == 0L && columns("audit_v32_generation").isNotEmpty() -> 32L
                    persistedVersion >= 31L || columns("calculator_preferences").isNotEmpty() -> 31L
                    persistedVersion >= 30L || hasV30CalendarSchema(driver) -> 30L
                    persistedVersion >= 29L || hasV29CalendarSchema(driver) -> 29L
                    persistedVersion >= 28L || hasV28CalendarSchema(driver) -> 28L
                    persistedVersion >= 27L || hasV27CalendarSchema(driver) -> 27L
                    columns("calendar_integration_settings").isNotEmpty() -> 26L
                    else -> 25L
                }
                verifyCalendarStructure(driver, calendarVersion)
                verifyFrozenEstimateStructure(driver, calendarVersion)
                calendarVersion
            }
            consolidatedSchema -> {
                verifyFrozenEstimateStructure(driver, 24L)
                24L
            }
            columns("estimate_issuance_policy").isNotEmpty() || columns("estimate_number_reservations").isNotEmpty() -> {
                check(wallVersionSchema && columns("estimate_revision_tombstones").isNotEmpty())
                if (runCatching { verifyPointPlacementStructure(driver, 23L) }.isSuccess) 23L else 22L
            }
            columns("estimate_revision_tombstones").isNotEmpty() -> {
                check(wallVersionSchema) { "Revision tombstones require the wall-version schema" }
                21L
            }
            wallVersionSchema -> 20L
            else -> 0L
        }
        val versionFloor = maxOf(structuralVersion, persistedVersion)
        val projectColumns = columns("projects")
        check("status" in projectColumns && "seriesUuid" in columns("estimates")) {
            "Існуюча SQLCipher БД має непідтримувану схему. Оновлення скасовано."
        }
        val priceColumns = columns("price_items")
        val detectedVersion = when {
            "groupUuid" in priceColumns -> {
                check("paymentStatus" in projectColumns && "quantityMode" in priceColumns &&
                    "placementKind" in priceColumns && "seedVersion" in columns("price_catalog_state")) {
                    "Неповна структура каталогу. Оновлення скасовано."
                }
                val groupColumns = columns("price_groups")
                check(("titleKey" in priceColumns) == ("nameKey" in groupColumns)) {
                    "Неповна структура ключів каталогу. Оновлення скасовано."
                }
                if ("titleKey" in priceColumns) {
                    if (columns("measurement_elements").isEmpty()) 6L else {
                        verifyMeasurementElementStructure(driver, if ("businessRole" in columns("measurement_elements")) 15L else 14L)
                        if (columns("point_placements").isEmpty()) {
                            val partial = driver.executeQuery(null,
                                "SELECT count(*) FROM sqlite_master WHERE name LIKE 'point_%'", { cursor ->
                                    cursor.next(); QueryResult.Value(cursor.getLong(0))
                                }, 0).value
                            check(partial == 0L) { "Partial point placement schema" }
                            7L
                        } else {
                            val pointColumns = columns("point_placements")
                            check(("precision" in pointColumns) == ("lastMoveUuid" in pointColumns)) { "Partial point position schema" }
                            check(("mountingJson" in pointColumns) == ("lastCeilingEditUuid" in pointColumns)) { "Partial mounting schema" }
                            val detected = if ("mountingJson" in pointColumns) {
                                if("areaVersions" in columns("ceiling_operation_results") || columns("area_features").isNotEmpty()) {
                                    val guarded=driver.executeQuery(null,"SELECT count(*) FROM sqlite_master WHERE name='ceiling_result_insert_guard'",{c ->c.next();QueryResult.Value(c.getLong(0))},0).value
                                    if ("businessRole" in columns("measurement_elements")) 15L else if(guarded==1L)14L else 13L
                                }
                                else if("lineVersions" in columns("ceiling_operation_results") || columns("line_placements").isNotEmpty()) 12L
                                else if(runCatching { verifyPointPlacementStructure(driver,11L) }.isSuccess) 11L else 10L
                            } else if ("precision" in pointColumns) 9L else 8L
                            verifyPointPlacementStructure(driver, maxOf(detected, versionFloor))
                            detected
                        }
                    }
                } else {
                    check(columns("measurement_elements").isEmpty()) { "Partial measurement element schema" }
                    5L
                }
            }
            "category" in priceColumns -> if ("paymentStatus" in projectColumns) 4L else 3L
            else -> error("Непідтримувана структура прайсу. Оновлення скасовано.")
        }
        val frozenParts = listOf("suffixLabel" in columns("estimate_number_settings"),
            "publicNumber" in columns("estimate_series"), columns("estimate_v1_frozen").isNotEmpty(),
            columns("estimate_workflow").isNotEmpty(), columns("estimate_save_receipts").isNotEmpty())
        check(frozenParts.all { it } || frozenParts.none { it }) { "Partial frozen estimate schema" }
        val oldVersion = if (frozenParts.all { it }) {
            check(detectedVersion == 15L) { "Frozen estimates require business roles" }
            val revisionParts = listOf(columns("estimate_revision_frozen").isNotEmpty(), columns("estimate_revision_receipts").isNotEmpty())
            check(revisionParts.all { it } || revisionParts.none { it }) { "Partial frozen revision schema" }
            val workflowParts = listOf(columns("estimate_revision_workflow").isNotEmpty(), columns("estimate_revision_choice").isNotEmpty())
            check(workflowParts.all { it } || workflowParts.none { it }) { "Partial revision metadata schema" }
            check(workflowParts.none { it } || revisionParts.all { it }) { "Revision metadata requires frozen revisions" }
            val frozenVersion = if (workflowParts.all { it }) maxOf(18L, versionFloor) else if (revisionParts.all { it }) 17L else 16L
            verifyFrozenEstimateStructure(driver, frozenVersion)
            frozenVersion
        } else detectedVersion
        check(versionFloor < 8L || oldVersion >= versionFloor) { "Incomplete point placement schema" }
        if (oldVersion < PriceCatalogSchema.version)
            PriceCatalogSchema.migrate(driver, oldVersion, PriceCatalogSchema.version)
        PriceCatalogSchema.verifyStructure(driver)
        verifyFrozenEstimateContents(driver, PriceCatalogSchema.version)
        verifyCalendarContents(driver)
        driver.execute(null, "PRAGMA user_version = ${PriceCatalogSchema.version}", 0)
    }
}
