package com.andreyceilings.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.db.ProductionDatabaseGate
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.ClientRepository
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.objects.ClientDraft
import com.andreyceilings.shared.objects.ProjectDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shell-only, fixed synthetic fixture. Compiled into benchmark APK alone. */
class BenchmarkFixtureActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        check(BuildConfig.PERFORMANCE_TOOLING && packageName == "com.andreyceilings.app.benchmark")
        val status = TextView(this)
        setContentView(status)
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { prepare() } }
            status.id = if (result.isSuccess) R.id.benchmark_fixture_ready else R.id.benchmark_fixture_failed
            status.setText(if (result.isSuccess) R.string.benchmark_fixture_ready_label else R.string.benchmark_fixture_failed_label)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun prepare() {
        val db = CeilingsDatabase.get(applicationContext)
        ProductionDatabaseGate.read {
            check(CeilingsDatabase.isCurrentSession(db))
            val database = db.database
            val clients = ClientRepository(database)
            val projects = ProjectRepository(database)
            val measurements = MeasurementRepository(database)
            database.transaction {
                check(db.activeEstimateCount() == 0L)
                if (clients.all().isEmpty() && projects.all().isEmpty() && measurements.all().isEmpty()) {
                    val client = db.objectsClientsStore.saveClient(null, ClientDraft("PERF Client 01", "0000000000"))
                    val project = db.objectsClientsStore.saveProject(null, ProjectDraft("PERF Project 01", client))
                    MeasurementCreateStore(database, System::currentTimeMillis).create(
                        MeasurementCreateDraft(project, MeasurementPrecision.ONE_MILLIMETER, "PERF Ceiling 01", "",
                            MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3")))
                    )
                }
                // Refuse to alter nonfixture data; never clear or replace a database.
                val client = clients.all().single()
                val project = projects.all().single()
                val ceiling = measurements.all().single()
                check(client.name == "PERF Client 01" && client.phone == "0000000000")
                check(project.address == "PERF Project 01" && project.clientId == client.id)
                check(ceiling.name == "PERF Ceiling 01" && ceiling.projectId == project.id &&
                    ceiling.shape == "rectangle" && ceiling.areaSquareMeters == 12.0 && ceiling.perimeterMeters == 14.0)
            }
        }
    }
}
