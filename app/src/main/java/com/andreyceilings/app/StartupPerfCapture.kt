package com.andreyceilings.app

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import com.andreyceilings.app.data.db.StartupDatabaseOpenPurpose
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.andreyceilings.shared.localization.localizedAndroidContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import com.andreyceilings.shared.objects.runSyntheticContourComparison
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opt-in isolated release APK only. No business data, disk logging, network or timing gates. */
internal class StartupPerfCapture(private val activity: MainActivity) {
    private val activityStart = clock()
    private val cpuStart = Process.getElapsedCpuTime()
    private val lock = Any()
    private val marks = linkedMapOf<String, Long>()
    private val phases = linkedMapOf<String, Long>()
    private var databaseAccess = "not_observed"
    private val routeFrames = ArrayDeque<Pair<String, Long>>()
    private var pendingRoot: Pair<String, Long>? = null
    private var firstAcceptedRoot = false
    private var latestAuditPhase: String? = null
    private val auditPhaseCounts = linkedMapOf<String, Int>()
    private var session: Session? = null
    private var lastSession: Session? = null
    private var worker: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var sampleJob: Job? = null
    private var running by mutableStateOf(false)
    private var contourJob: Job? = null
    private var contourBusy by mutableStateOf(false)

    fun clock(): Long = SystemClock.elapsedRealtime()
    fun mark(name: String) {
        synchronized(lock) {
            if (name !in marks) {
                marks[name] = clock() - activityStart
                if (name == "database_ready") marks["cpu_to_db_ready_ms"] = Process.getElapsedCpuTime() - cpuStart
            }
        }
    }
    fun duration(name: String, started: Long?) {
        if (started != null) synchronized(lock) { phases[name] = clock() - started }
    }
    fun <T> captureDatabase(block: () -> T): T {
        val started = clock()
        val previous = databaseCapture.get()
        databaseCapture.set(this)
        return try { block() } finally {
            databaseCapture.set(previous)
            duration("db_get_total", started)
        }
    }
    /** Bounded, per-session numeric snapshot; never retains an Activity or database handle. */
    class DbBuildTiming(val activityCaller: Boolean, val purpose: StartupDatabaseOpenPurpose) {
        val started = SystemClock.elapsedRealtime()
        private val values = linkedMapOf<String, Long>()
        fun clock(): Long = SystemClock.elapsedRealtime()
        fun duration(name: String, start: Long?) {
            if (start != null) record(name, clock() - start)
        }
        fun record(name: String, elapsed: Long) { values[name] = elapsed }
        fun finish() = DbBuildSnapshot(activityCaller, purpose, started, clock(), values.toMap())
    }

    data class DbBuildSnapshot(
        val activityCaller: Boolean, val purpose: StartupDatabaseOpenPurpose, val started: Long, val finished: Long,
        val phases: Map<String, Long>
    )

    private fun recordDatabaseAccess(reused: Boolean, snapshot: DbBuildSnapshot?) {
        synchronized(lock) {
            databaseAccess = "acquisition=" + (if (reused) "reused" else "built")
            if (snapshot != null) {
                databaseAccess += " build_owner=" + (if (snapshot.activityCaller) "activity_get" else "other_get") +
                    " build_purpose=${snapshot.purpose.name.lowercase()}" +
                    " build_start_activity_ms=${snapshot.started - activityStart}" +
                    " build_end_activity_ms=${snapshot.finished - activityStart}"
                phases.putAll(snapshot.phases)
                phases["db_build_total"] = snapshot.finished - snapshot.started
            } else databaseAccess += " build_snapshot=unavailable"
        }
    }

    fun auditPhase(phase: String) = synchronized(lock) {
        if (latestAuditPhase != phase) {
            latestAuditPhase = phase
            auditPhaseCounts[phase] = (auditPhaseCounts[phase] ?: 0) + 1
            mark("audit_first_${phase.lowercase()}")
        }
    }

    fun rootAttempt() = mark("first_root_attempt")
    fun rootAccepted(route: String) {
        synchronized(lock) {
            if (!firstAcceptedRoot) {
                firstAcceptedRoot = true
                mark("first_root_accepted")
            }
            if (latestAuditPhase == "RUNNING") mark("first_root_accepted_during_audit")
            pendingRoot = route to clock()
        }
    }
    fun rootFrame(route: String) {
        synchronized(lock) {
            val pending = pendingRoot ?: return
            if (pending.first != route) return
            if (routeFrames.size == 32) routeFrames.removeFirst()
            routeFrames.addLast(route to (clock() - pending.second))
            pendingRoot = null
        }
    }

    private class Session(val started: Long, val cpuStarted: Long, val refreshStart: Float?) {
        var active = true
        var elapsed = 0L
        var cpu = 0L
        var refreshEnd: Float? = null
        var stopReason = "running"
        var frameAttached = false
        var frames = 0L
        var droppedCallbacks = 0L
        var totalNs = 0L
        // 1 ms upper-bound bins; last bin is >=1000 ms, reported as overflow.
        val bins = LongArray(1001)
        var memoryCount = 0
        var firstPss: Long? = null
        var peakPss: Long? = null
        var lastPss: Long? = null
        var lastSampleAt: Long? = null
        fun frame(durationNs: Long, dropped: Int) = synchronized(this) {
            if (!active) return@synchronized
            droppedCallbacks += dropped.coerceAtLeast(0).toLong()
            if (durationNs <= 0) return@synchronized
            frames++
            totalNs += durationNs
            val bin = ((durationNs - 1) / 1_000_000L + 1).coerceAtMost(1000).toInt()
            bins[bin]++
        }
        fun sample(pss: Long, at: Long) = synchronized(this) {
            if (!active || pss <= 0) return@synchronized
            memoryCount++
            if (firstPss == null) firstPss = pss
            peakPss = maxOf(peakPss ?: 0, pss)
            lastPss = pss
            lastSampleAt = at - started
        }
        private fun quantile(pct: Int): String {
            if (frames == 0L) return "NA"
            val target = (frames * pct + 99) / 100
            var count = 0L
            for (i in bins.indices) {
                count += bins[i]
                if (count >= target) return if (i == 1000) ">=1000" else i.toString()
            }
            return "NA"
        }
        fun summary(): String = synchronized(this) {
            val mean = if (frames > 0) totalNs / frames / 1000 / 1000.0 else null
            "session_elapsed_ms=$elapsed cpu_ms=$cpu stop=$stopReason\n" +
                "refresh_start_hz=$refreshStart refresh_end_hz=$refreshEnd frame_listener=$frameAttached\n" +
                "window_frames=$frames mean_ms=$mean p50_bin_ms=${quantile(50)} p95_bin_ms=${quantile(95)} callback_drops=$droppedCallbacks\n" +
                "pss_samples=$memoryCount pss_first_kib=$firstPss pss_peak_sample_kib=$peakPss pss_last_kib=$lastPss pss_last_at_ms=$lastSampleAt"
        }
    }
    private fun refresh(): Float? = activity.display?.refreshRate

    private fun start() {
        if (session != null) return
        val current = Session(clock(), Process.getElapsedCpuTime(), refresh())
        session = current
        lastSession = current
        val thread = HandlerThread("startup-perf-frames").also { it.start() }
        worker = thread
        val callback = Window.OnFrameMetricsAvailableListener { _, metrics, drops ->
            current.frame(metrics.getMetric(FrameMetrics.TOTAL_DURATION), drops)
        }
        listener = callback
        current.frameAttached = runCatching {
            activity.window.addOnFrameMetricsAvailableListener(callback, Handler(thread.looper))
        }.isSuccess
        sampleJob = activity.lifecycleScope.launch {
            while (true) {
                val pss = withContext(Dispatchers.IO) { runCatching { Debug.getPss() }.getOrNull() }
                if (pss != null) current.sample(pss, clock())
                delay(5_000)
            }
        }
        running = true
    }
    fun stop(reason: String) {
        contourJob?.cancel()
        val current = session ?: return
        synchronized(current) {
            current.active = false
            current.elapsed = clock() - current.started
            current.cpu = Process.getElapsedCpuTime() - current.cpuStarted
            current.refreshEnd = refresh()
            current.stopReason = reason
        }
        listener?.let { runCatching { activity.window.removeOnFrameMetricsAvailableListener(it) } }
        listener = null
        worker?.quitSafely()
        worker = null
        sampleJob?.cancel()
        sampleJob = null
        session = null
        running = false
    }
    fun close() = stop("activity_destroy")
    private fun report(): String = synchronized(lock) {
        val startup = marks.entries.joinToString(" ") { (k,v) -> "$k=$v" }
        val db = phases.entries.joinToString(" ") { (k,v) -> "$k=$v" }
        val roots = routeFrames.joinToString(",") { (k,v) -> "$k:$v" }
        "Libellaro Startup PERF v4\nsource=${BuildConfig.PERF_SOURCE_SHA} package=${BuildConfig.APPLICATION_ID} version=${BuildConfig.VERSION_NAME}\n" +
            "device=${android.os.Build.MODEL} api=${android.os.Build.VERSION.SDK_INT}\n" +
            "activity_relative_ms: $startup\nphase_ms: $db\ndb_access: $databaseAccess\nroot_to_frame_proxy_ms: $roots\n" +
            "audit_phase_observations: ${auditPhaseCounts.entries.joinToString(" ") { (k,v) -> "$k=$v" }}\n" +
            (lastSession?.summary() ?: "session=not_started")
    }

    @Composable
    fun Control(modifier: Modifier = Modifier) {
        var open by remember { mutableStateOf(false) }
        var snapshot by remember { mutableStateOf("") }
        val strings = localizedAndroidContext()
        FilledTonalButton(onClick = {
            stop("manual")
            snapshot = report()
            open = true
        }, modifier = modifier) {
            Text(strings.getString(if (running) R.string.perf_stop else R.string.perf_open))
        }
        if (open) AlertDialog(
            onDismissRequest = { contourJob?.cancel(); open = false },
            title = { Text(strings.getString(R.string.perf_title)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    TextButton(enabled = !contourBusy, onClick = {
                        if (BuildConfig.STARTUP_DIAGNOSTICS && !contourBusy) {
                            contourBusy = true
                            snapshot = report()
                            contourJob = activity.lifecycleScope.launch {
                                try {
                                    val result = runSyntheticContourComparison()
                                    snapshot = report() + "\n" + result
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    snapshot = report() + "\ncontour_comparison=failed"
                                } finally {
                                    contourBusy = false
                                    contourJob = null
                                }
                            }
                        }
                    }) {
                        Text(strings.getString(if (contourBusy) R.string.perf_contour_running else R.string.perf_contour_compare))
                    }
                    Text(snapshot)
                }
            },
            confirmButton = {
                TextButton(enabled = !contourBusy, onClick = {
                    val clipboard = activity.getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText(strings.getString(R.string.perf_title), snapshot))
                    open = false
                }) { Text(strings.getString(R.string.perf_copy)) }
            },
            dismissButton = {
                TextButton(enabled = !contourBusy, onClick = { open = false; start() }) {
                    Text(strings.getString(R.string.perf_start))
                }
            }
        )
    }
    companion object {
        private val databaseCapture = ThreadLocal<StartupPerfCapture?>()
        fun newDbBuildTiming(purpose: StartupDatabaseOpenPurpose): DbBuildTiming? =
            if (BuildConfig.STARTUP_DIAGNOSTICS) DbBuildTiming(databaseCapture.get() != null, purpose) else null
        fun dbAccess(reused: Boolean, snapshot: DbBuildSnapshot?) {
            if (BuildConfig.STARTUP_DIAGNOSTICS) databaseCapture.get()?.recordDatabaseAccess(reused, snapshot)
        }
        fun dbClock(): Long? = if (BuildConfig.STARTUP_DIAGNOSTICS) databaseCapture.get()?.clock() else null
        fun dbDuration(name: String, started: Long?) {
            if (BuildConfig.STARTUP_DIAGNOSTICS) databaseCapture.get()?.duration(name, started)
        }
    }
}
