package com.andreyceilings.shared.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.sqldelight.db.*
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.nio.file.Files
import java.util.concurrent.*
import kotlin.test.*

class BusinessRoleJdbcTest {
    @Test fun productionRolesReadWriteAndReprice(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { d -> PriceCatalogSchema.create(d); BusinessRoleProof.run(d) }
    }
    @Test fun currentRolePortableSnapshot(): Unit = runBlocking { fileProof(false, false) }
    @kotlin.test.Ignore
    @Test fun v14RollbackReopenAndFullSchema(): Unit = runBlocking { fileProof(false, true) }
    @Test fun windowsCurrentRolePortableSnapshot(): Unit = runBlocking {
        if (System.getProperty("os.name").startsWith("Windows", true)) fileProof(true, false)
    }
    @kotlin.test.Ignore
    @Test fun windowsPhysicalCipherV14RollbackReopen(): Unit = runBlocking {
        if (System.getProperty("os.name").startsWith("Windows", true)) fileProof(true, true)
    }
    private suspend fun fileProof(cipher: Boolean, historical: Boolean) {
        val dir = Files.createTempDirectory("business-roles-").toFile()
        val file = dir.resolve("roles.db")
        val key = ByteArray(32) { 42 }
        try {
            if (historical) BusinessRoleMigrationProof.lifecycle(PriceCatalogSchema) { schema ->
                val d = if (cipher) SqlCipherWindowsDriverFactory.open(file, key) else JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
                try {
                    if (schema === PriceCatalogSchema) openDesktopPriceCatalog(d, file.length() > 0)
                    else PrototypeDatabase(d).transaction {
                        val old = PriceNameUniquenessProof.scalar(d, "PRAGMA user_version")
                        if (old == 0L) schema.create(d) else if (old < schema.version) schema.migrate(d, old, schema.version)
                        d.execute(null, "PRAGMA user_version=${schema.version}", 0)
                    }
                    d
                } catch (t: Throwable) { d.close(); throw t }
            }
            val copy = dir.resolve("portable.db")
            fun openFile(file: java.io.File): SqlDriver = if (cipher) SqlCipherWindowsDriverFactory.open(file, key)
                else JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
            val evidence = openFile(file).use { d ->
                if (!historical) openDesktopPriceCatalog(d, false)
                BusinessRolePortableProof.snapshot(d, copy.absolutePath)
            }
            openFile(copy).use { d -> BusinessRolePortableProof.verify(d, evidence) }
        } finally { key.fill(0); dir.deleteRecursively() }
    }
    @Test fun currentMissingRoleIndexFailsAudit() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { d ->
            PriceCatalogSchema.create(d)
            d.execute(null, "DROP INDEX index_measurement_elements_canvas", 0)
            assertFails { PriceCatalogSchema.verifyStructure(d) }
        }
    }

    @kotlin.test.Ignore
    @Test fun malformedRoleSchemaFailsBeforeMigrationAndMissingIndexFailsAudit() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { d ->
            BusinessRoleMigrationProof.v14Schema.create(d)
            d.execute(null, "ALTER TABLE measurement_elements ADD COLUMN businessRole TEXT", 0)
            val before = PriceNameMigrationProof.schema(d)
            assertFails { PriceCatalogSchema.migrate(d, 14, 15) }
            assertEquals(before, PriceNameMigrationProof.schema(d))
        }
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { d ->
            PriceCatalogSchema.create(d)
            d.execute(null, "DROP INDEX index_measurement_elements_canvas", 0)
            assertFails { PriceCatalogSchema.verifyStructure(d) }
        }
    }

    @Test fun competingConnectionsCannotCreateTwoCanvases() {
        val dir = Files.createTempDirectory("role-race-").toFile()
        val file = dir.resolve("roles.db")
        val pool = Executors.newFixedThreadPool(2)
        try {
            JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}").use { d ->
                PriceCatalogSchema.create(d)
                val db = PrototypeDatabase(d)
                val f = LivePricingProof.seed(db)
                val repo = MeasurementElementRepository(db)
                val canvas = repo.find(f.elementUuid)!!
                repo.edit(canvas.version, canvas.note, canvas.approval, canvas.quantity, 500, businessRole = BusinessRole.ADDITIONAL_WORK)
                val start = CountDownLatch(1)
                val tasks = (1..2).map { index -> pool.submit<Boolean> {
                    JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}").use { concurrent ->
                        concurrent.execute(null, "PRAGMA busy_timeout=10000", 0)
                        val other = MeasurementElementRepository(PrototypeDatabase(concurrent))
                        start.await()
                        try {
                            other.createCatalogSelection(f.measurementUuid, PriceRepository(db).find(f.priceId)!!.uuid,
                                canvas.quantity, 600, uuid = "racing-canvas-$index", businessRole = BusinessRole.CANVAS)
                            true
                        } catch (_: MeasurementElementFailure.DuplicateRole) { false }
                    }
                } }
                start.countDown()
                assertEquals(1, tasks.count { it.get(20, TimeUnit.SECONDS) })
                assertEquals(1, repo.forMeasurement(f.measurementUuid).count { it.businessRole == BusinessRole.CANVAS })
            }
        } finally { pool.shutdownNow(); dir.deleteRecursively() }
    }
    @Test fun observerRefreshesOnRolesPricesAndGeometryAndCloseClearsSuccess(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { d ->
            PriceCatalogSchema.create(d)
            val db = PrototypeDatabase(d)
            val f = LivePricingProof.seed(db)
            val row = assertNotNull(MeasurementRepository(db).findByUuid(f.measurementUuid))
            val store = MeasurementEditStore(db) { 1000L }
            val model = MeasurementEditModel(store, store.load(f.projectId, row.id))
            val emissions = kotlinx.coroutines.channels.Channel<DraftPricingBasis?>(kotlinx.coroutines.channels.Channel.UNLIMITED)
            val observer = launch(start = CoroutineStart.UNDISPATCHED) {
                model.observeDraftPricingBasis(f.projectId, row.uuid, creating = false).collect { emissions.send(it) }
            }
            suspend fun basisMatching(predicate: (DraftPricingBasis?) -> Boolean): DraftPricingBasis? =
                withTimeout(10_000) {
                    var value = emissions.receive()
                    while (!predicate(value)) value = emissions.receive()
                    value
                }
            fun projection(basis: DraftPricingBasis): DraftPricingResult =
                projectDraftPricing(model, model.state.value, basis)
            fun preview(basis: DraftPricingBasis): LiveEstimatePreview =
                assertIs<DraftPricingResult.Loaded>(projection(basis)).preview

            try {
                val initial = assertIs<DraftPricingBasis.Saved>(basisMatching { it is DraftPricingBasis.Saved })
                assertEquals(12000L, preview(initial).confirmedTotalCents)
                assertTrue(preview(initial).canFinalizeFull)

                val prices = PriceRepository(db)
                val price = assertNotNull(prices.find(f.priceId))
                prices.updateSalePrice(price, 20.0, 500)
                // Keep the same collector alive: a fresh read alone would not prove invalidation.
                val repriced = assertIs<DraftPricingBasis.Saved>(basisMatching {
                    it is DraftPricingBasis.Saved && it.read.buildPreview().confirmedTotalCents == 24000L
                })
                assertEquals(24000L, preview(repriced).confirmedTotalCents)
                assertTrue(preview(repriced).canFinalizeFull)
                assertNotEquals(initial.read.catalog.signature, repriced.read.catalog.signature)
                assertEquals(initial.read.source, repriced.read.source)

                // Geometry changes in the current editor immediately project against the live catalog.
                model.accept(MeasurementCreateIntent.Dimension("length", "5"))
                val draft = assertIs<DraftPricingResult.Loaded>(projection(repriced))
                assertEquals(15.0, draft.projection.geometry.areaSquareMeters)
                assertEquals(30000L, draft.preview.confirmedTotalCents)
                assertEquals(row, MeasurementRepository(db).find(row.id))
                assertTrue(model.state.value.dirty)
                model.undo()
                assertFalse(model.state.value.dirty)
                assertEquals(24000L, preview(repriced).confirmedTotalCents)

                // A competing persisted geometry change must invalidate the old workspace baseline.
                val before = store.load(f.projectId, row.id)
                val changed = before.draft.reduce(MeasurementCreateIntent.Dimension("length", "5"))
                val updated = store.update(before, changed, now = 1000L)
                val geometryBasis = assertIs<DraftPricingBasis.Saved>(basisMatching {
                    it is DraftPricingBasis.Saved && it.read.source.geometry.areaSquareMeters == 15.0
                })
                assertEquals(DraftPricingResult.Unavailable(PricingProblemCode.STALE_SOURCE), projection(geometryBasis))
                model.reload()
                assertEquals(updated.updatedAt, model.state.value.original.updatedAt)
                assertEquals(30000L, preview(geometryBasis).confirmedTotalCents)
                assertTrue(preview(geometryBasis).canFinalizeFull)

                val repo = MeasurementElementRepository(db)
                val canvas = assertNotNull(repo.find(f.elementUuid))
                repo.edit(canvas.version, "", canvas.approval, canvas.quantity, 1001L,
                    businessRole = BusinessRole.ADDITIONAL_WORK)
                val roleBasis = assertIs<DraftPricingBasis.Saved>(basisMatching {
                    it is DraftPricingBasis.Saved && it.read.source.elements.any { e ->
                        e.uuid == f.elementUuid && e.businessRole == BusinessRole.ADDITIONAL_WORK
                    }
                })
                assertEquals(DraftPricingResult.Unavailable(PricingProblemCode.STALE_SOURCE), projection(roleBasis))
                model.reload()
                val missingCanvas = preview(roleBasis)
                assertFalse(missingCanvas.canFinalizeFull)
                assertTrue(missingCanvas.mandatoryProblems.any { it.code == PricingProblemCode.MISSING_MANDATORY_CANVAS })
                assertTrue(model.materials(BusinessRole.CANVAS).isEmpty())

                store.closeAndAwaitPointReads()
                val unavailable = DraftPricingBasis.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE)
                assertEquals(unavailable, basisMatching { it == unavailable })
                assertEquals(DraftPricingResult.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE), projection(unavailable))
                assertEquals(unavailable, model.observeDraftPricingBasis(f.projectId, row.uuid, creating = false).first())
            } finally {
                observer.cancelAndJoin()
                emissions.close()
                store.closeAndAwaitPointReads()
            }
        }
    }
}
