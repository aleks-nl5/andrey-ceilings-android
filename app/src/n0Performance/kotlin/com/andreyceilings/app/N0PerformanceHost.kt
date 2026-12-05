package com.andreyceilings.app

import android.content.Intent
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.andreyceilings.shared.localization.localizedAndroidContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil

private fun number(v: Double?) = v?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—"

private data class FrameSummary(
    val count: Long, val durationMs: Double?, val p95: Double?, val p99: Double?,
    val missed: Long, val deadlineCount: Long, val estimated: Long,
    val firstDraw: Long, val dropped: Long, val invalid: Long,
) {
    val jank get() = if (deadlineCount > 0) 100.0 * missed / deadlineCount else null
}

// Bounded histogram: 1 ms buckets, last bucket >= 1000 ms. No per-frame allocations.
internal class N0FrameHistogram {
    private val buckets = LongArray(1001)
    private var sumNs = 0.0
    private var count = 0L
    private var missed = 0L
    private var deadlineCount = 0L
    private var estimated = 0L
    private var firstDraw = 0L
    private var dropped = 0L
    private var invalid = 0L
    private var frozen = false

    @Synchronized
    internal fun freeze() { frozen = true }

    @Synchronized
    internal fun add(ns: Long, deadline: Long, estimate: Long, first: Boolean, lost: Int) {
        if (frozen) return
        dropped += lost.coerceAtLeast(0)
        if (first) { firstDraw++; return }
        if (ns <= 0) { invalid++; return }
        count++
        sumNs += ns
        buckets[(ns / 1_000_000L).coerceAtMost(1000).toInt()]++
        val budget = if (deadline > 0) deadline else estimate
        if (budget > 0) {
            deadlineCount++
            if (deadline <= 0) estimated++
            if (ns >= budget) missed++
        }
    }

    private fun percentile(p: Double): Double? {
        if (count == 0L) return null
        val rank = ceil(count * p).toLong()
        var cumulative = 0L
        for (i in buckets.indices) {
            cumulative += buckets[i]
            if (cumulative >= rank) return if (i == 1000) 1000.0 else i + 1.0
        }
        return null
    }

    @Synchronized
    private fun summary() = FrameSummary(count, if (count > 0) sumNs / count / 1_000_000.0 else null,
        percentile(.95), percentile(.99), missed, deadlineCount, estimated, firstDraw, dropped, invalid)

    // Kept private to this implementation except for a numeric test-facing view.
    internal fun counts(): LongArray = synchronized(this) {
        longArrayOf(count, missed, deadlineCount, estimated, firstDraw, dropped, invalid)
    }

    internal fun snapshotText(): String = summary().let {
        "frames=${it.count} mean_ms=${number(it.durationMs)} p95_upper_ms=${number(it.p95)} " +
            "p99_upper_ms=${number(it.p99)} deadline_miss_pct=${number(it.jank)} " +
            "deadline_samples=${it.deadlineCount} estimated_deadlines=${it.estimated} " +
            "first_draw_excluded=${it.firstDraw} callback_drops=${it.dropped} invalid_frames=${it.invalid}"
    }

    internal fun liveText(): String = summary().let {
        "Frame ${number(it.durationMs)} ms  P95 ${number(it.p95)}\nP99 ${number(it.p99)} ms  Jank ${number(it.jank)}%"
    }
}

private data class Sample(val pssKiB: Int?, val thermal: Int?, val hz: Float)
private class HudRun(val activity: ComponentActivity, val visible: Boolean) {
    val stats = N0FrameHistogram()
    private val thread = HandlerThread("n0-frame-metrics").apply { start() }
    private val started = SystemClock.elapsedRealtime()
    private val cpuStart = Process.getElapsedCpuTime()
    private var pssFirst: Int? = null
    private var pssLast: Int? = null
    private var pssPeak: Int? = null
    private var thermalFirst: Int? = null
    private var thermalLast: Int? = null
    private var thermalPeak: Int? = null
    private var samples = 0
    private var hzMin = Float.POSITIVE_INFINITY
    private var hzMax = 0f
    @Volatile private var estimatedBudget = 0L
    private var closed = false
    private var attached = false
    private var lastTime = started
    private var lastFrames = 0L
    private var lastCpu = cpuStart
    private var liveFps: Double? = null
    private var liveCpu: Double? = null

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, lost ->
        stats.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION),
            if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1L,
            estimatedBudget, metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L, lost)
    }

    init {
        updateHz()
        attached = runCatching {
            activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
        }.isSuccess
    }

    fun updateHz(): Float {
        val hz = activity.display?.refreshRate ?: 0f
        if (hz > 0 && hz.isFinite()) {
            hzMin = minOf(hzMin, hz)
            hzMax = maxOf(hzMax, hz)
            // API30 only: current display rate is a proxy, not a frame deadline.
            estimatedBudget = if (Build.VERSION.SDK_INT == 30) (1_000_000_000.0 / hz).toLong() else 0L
        }
        return hz
    }

    // Memory sampling is intentionally infrequent and off the UI/metrics thread.
    suspend fun sample() {
        val hz = updateHz()
        val sample = withContext(Dispatchers.IO) {
            val pss = runCatching {
                val info = Debug.MemoryInfo()
                Debug.getMemoryInfo(info)
                info.totalPss.takeIf { it > 0 }
            }.getOrNull()
            val thermal = runCatching {
                activity.getSystemService(PowerManager::class.java)?.currentThermalStatus
            }.getOrNull()
            Sample(pss, thermal, hz)
        }
        if (closed) return
        samples++
        sample.pssKiB?.let {
            if (pssFirst == null) pssFirst = it
            pssLast = it
            pssPeak = maxOf(pssPeak ?: it, it)
        }
        sample.thermal?.let {
            if (thermalFirst == null) thermalFirst = it
            thermalLast = it
            thermalPeak = maxOf(thermalPeak ?: it, it)
        }
    }

    fun live(): String {
        val hz = updateHz()
        val now = SystemClock.elapsedRealtime()
        val cpu = Process.getElapsedCpuTime()
        val frames = stats.counts()[0]
        if (now > lastTime) {
            liveFps = (frames - lastFrames) * 1000.0 / (now - lastTime)
            liveCpu = (cpu - lastCpu) * 100.0 / (now - lastTime)
            lastFrames = frames
            lastCpu = cpu
            lastTime = now
        }
        return "FPS* ${number(liveFps)} / ${number(hz.toDouble().takeIf { it > 0 })} Hz\n" +
            stats.liveText() + "\nCPU* ${number(liveCpu)}%  PSS ${number(pssLast?.div(1024.0))} MiB\n" +
            "Thermal ${thermalLast ?: "—"}  N=${frames}"
    }

    // Always invoked on main. Stop listener before report, never keep a recorder in background.
    fun stop(reason: String): String {
        if (!closed) {
            closed = true
            stats.freeze()
            if (attached) activity.window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
        }
        val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(1)
        val cpu = Process.getElapsedCpuTime() - cpuStart
        return buildString {
            appendLine("Libellaro N0 HUD v1")
            appendLine("package=${activity.packageName} version=${BuildConfig.VERSION_NAME} version_code=${BuildConfig.VERSION_CODE}")
            appendLine("source=${BuildConfig.N0_HUD_SOURCE}")
            appendLine("nav3=${BuildConfig.NAV3_N0_PROBE} mode=${if (visible) "visible" else "quiet"} stop=$reason")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL} api=${Build.VERSION.SDK_INT} elapsed_ms=$elapsed")
            appendLine("frame_listener_attached=$attached refresh_hz_min=${number(hzMin.toDouble().takeIf { it.isFinite() })} max=${number(hzMax.toDouble().takeIf { it > 0 })}")
            appendLine(stats.snapshotText())
            appendLine("cpu_process_ms=$cpu cpu_pct_one_core=${number(cpu * 100.0 / elapsed)}")
            appendLine("pss_first_kib=${pssFirst ?: "NA"} pss_last_kib=${pssLast ?: "NA"} pss_sampled_peak_kib=${pssPeak ?: "NA"} samples=$samples")
            appendLine("thermal_first=${thermalFirst ?: "NA"} thermal_last=${thermalLast ?: "NA"} thermal_max=${thermalPeak ?: "NA"}")
            appendLine("FrameMetrics: main window only; first draws excluded; percentiles upper 1 ms buckets, 1000 means >=1000 ms.")
            appendLine("FPS* = recorded non-first-draw frames/s, not compositor FPS; CPU* = one logical core equivalent, may exceed 100%.")
            appendLine("PSS sampled ~5s; not exact peak or final snapshot. HUD overhead included; quiet preferred. Pending callbacks after Stop are excluded.")
            appendLine("Thermal Android status 0–6; NA = unavailable. Callback drops or missing deadlines reduce confidence.")
        }
    }
}

@Composable
internal fun N0PerformanceHost(activity: ComponentActivity, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        PerformanceOverlay(activity)
    }
}

@Composable
private fun PerformanceOverlay(activity: ComponentActivity) {
    val strings = localizedAndroidContext()
    var expanded by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }
    var run by remember { mutableStateOf<HudRun?>(null) }
    var report by remember { mutableStateOf<String?>(null) }
    var live by remember { mutableStateOf("") }

    fun stop(reason: String) {
        run?.let { report = it.stop(reason) }
        run = null
        expanded = true
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && run != null) stop("pause")
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            run?.stop("dispose")
        }
    }
    LaunchedEffect(run) {
        val current = run ?: return@LaunchedEffect
        var tick = 0
        while (true) {
            if (tick % 5 == 0) current.sample()
            else current.updateHz()
            if (current.visible) live = current.live()
            tick++
            delay(1000)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd)
                .safeDrawingPadding().padding(4.dp)
                .background(Color(0xE610141A), RoundedCornerShape(6.dp)),
            horizontalAlignment = Alignment.End,
        ) {
            val current = run
            if (current != null) {
                if (current.visible) Text(live, Modifier.padding(6.dp),
                    color = Color(0xFF8EE6A0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                TextButton(onClick = { stop("manual") }) {
                    Text(strings.getString(R.string.n0_hud_stop), color = Color.White)
                }
            } else if (expanded) {
                Text(if (BuildConfig.NAV3_N0_PROBE) "NAV3 · HUD" else "BASELINE · HUD",
                    Modifier.padding(6.dp), color = Color.White, fontSize = 11.sp)
                TextButton(onClick = { live = ""; run = HudRun(activity, true); report = null }) {
                    Text(strings.getString(R.string.n0_hud_live), color = Color.White)
                }
                TextButton(onClick = { run = HudRun(activity, false); report = null }) {
                    Text(strings.getString(R.string.n0_hud_quiet), color = Color.White)
                }
                report?.let { result ->
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, result)
                        }
                        activity.startActivity(Intent.createChooser(intent, strings.getString(R.string.n0_hud_share)))
                    }) { Text(strings.getString(R.string.n0_hud_share), color = Color.White) }
                }
                TextButton(onClick = { left = !left }) {
                    Text(strings.getString(R.string.n0_hud_move), color = Color.White)
                }
                TextButton(onClick = { expanded = false }) {
                    Text(strings.getString(R.string.n0_hud_hide), color = Color.White)
                }
            } else {
                TextButton(onClick = { expanded = true }) { Text("HUD", color = Color.White) }
            }
        }
    }
}
