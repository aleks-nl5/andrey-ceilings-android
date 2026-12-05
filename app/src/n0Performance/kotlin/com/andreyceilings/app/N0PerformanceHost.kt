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

// Main-window samples only; no allocations on the callback path.
internal class N0FrameHistogram(private val startNs: Long = Long.MIN_VALUE) {
    private val buckets = LongArray(1001)
    private var sumNs = 0.0
    private var count = 0L
    private var callbacks = 0L
    private var missed = 0L
    private var deadlineCount = 0L
    private var deadlineZero = 0L
    private var deadlineNegative = 0L
    private var deadlineMin = Long.MAX_VALUE
    private var deadlineMax = 0L
    private var deadlineSum = 0.0
    private var deadlineOverSecond = 0L
    private var proxyCount = 0L
    private var proxySlow = 0L
    private var firstDraw = 0L
    private var dropped = 0L
    private var invalid = 0L
    private var beforeStart = 0L
    private var futureVsync = 0L
    private var actualMissing = 0L
    private var intendedMissing = 0L
    private var intendedAfterActual = 0L
    private var intendedBeforeActual = 0L
    private var advancing = 0L
    private var duplicates = 0L
    private var nonmonotonic = 0L
    private var lastVsync = 0L
    private var firstVsync = 0L
    private var frozen = false

    @Synchronized
    internal fun freeze(): Long {
        frozen = true
        return System.nanoTime()
    }

    @Synchronized
    internal fun add(
        ns: Long, deadline: Long, estimate: Long, first: Boolean, lost: Int,
        actual: Long = -1L, intended: Long = -1L, callbackNs: Long = Long.MAX_VALUE,
    ) {
        if (frozen) return
        callbacks++
        dropped += lost.coerceAtLeast(0)
        if (first) { firstDraw++; return }
        if (ns <= 0) { invalid++; return }
        if (actual > 0 && actual < startNs) { beforeStart++; return }
        if (actual > 0 && actual > callbackNs) { futureVsync++; return }
        count++
        sumNs += ns
        buckets[((ns - 1) / 1_000_000L).coerceAtMost(1000).toInt()]++
        when {
            deadline > 0 -> {
                deadlineCount++
                deadlineMin = minOf(deadlineMin, deadline)
                deadlineMax = maxOf(deadlineMax, deadline)
                deadlineSum += deadline
                if (deadline > 1_000_000_000L) deadlineOverSecond++
                if (ns >= deadline) missed++
            }
            deadline == 0L -> deadlineZero++
            else -> deadlineNegative++
        }
        // Display-period proxy on every API, independent of the platform deadline.
        if (estimate > 0) {
            proxyCount++
            if (ns >= estimate) proxySlow++
        }
        if (intended <= 0) intendedMissing++
        if (actual <= 0) {
            actualMissing++
        } else {
            if (intended > 0) {
                if (intended > actual) intendedAfterActual++
                if (intended < actual) intendedBeforeActual++
            }
            when {
                actual > lastVsync -> {
                    if (advancing == 0L) firstVsync = actual
                    advancing++
                    lastVsync = actual
                }
                actual == lastVsync -> duplicates++
                else -> nonmonotonic++
            }
        }
    }

    private fun percentile(p: Double): String {
        if (count == 0L) return "—"
        val rank = ceil(count * p).toLong()
        var cumulative = 0L
        for (i in buckets.indices) {
            cumulative += buckets[i]
            if (cumulative >= rank) return if (i == 1000) ">1000" else number(i + 1.0)
        }
        return "—"
    }

    private fun pct(n: Long, total: Long) = if (total > 0) 100.0 * n / total else null
    private fun mean() = if (count > 0) sumNs / count / 1_000_000.0 else null

    @Synchronized
    internal fun counts(): LongArray = longArrayOf(
        count, missed, deadlineCount, proxyCount, firstDraw, dropped, invalid,
    )

    @Synchronized
    internal fun snapshotText(elapsedNs: Long = 0L): String = buildString {
        appendLine("frames=$count mean_ms=${number(mean())} p95_upper_ms=${percentile(.95)} " +
            "p99_upper_ms=${percentile(.99)} callback_count=$callbacks")
        appendLine("deadline_miss_pct=${number(pct(missed, deadlineCount))} deadline_misses=$missed " +
            "deadline_samples=$deadlineCount deadline_zero=$deadlineZero deadline_negative=$deadlineNegative " +
            "deadline_over_1s=$deadlineOverSecond")
        appendLine("deadline_min_ns=${if (deadlineCount > 0) deadlineMin else "NA"} " +
            "deadline_max_ns=${if (deadlineCount > 0) deadlineMax else "NA"} " +
            "deadline_mean_ms=${number(if (deadlineCount > 0) deadlineSum / deadlineCount / 1_000_000.0 else null)}")
        appendLine("refresh_proxy_samples=$proxyCount refresh_proxy_slow=$proxySlow " +
            "refresh_proxy_slow_pct=${number(pct(proxySlow, proxyCount))}")
        appendLine("first_draw_excluded=$firstDraw callback_drops=$dropped invalid_frames=$invalid " +
            "pre_start_excluded=$beforeStart future_vsync_excluded=$futureVsync")
        appendLine("actual_vsync_missing=$actualMissing intended_vsync_missing=$intendedMissing " +
            "intended_after_actual=$intendedAfterActual intended_before_actual=$intendedBeforeActual")
        appendLine("advancing_actual_vsync=$advancing repeated_highwater_vsync=$duplicates nonmonotonic_vsync=$nonmonotonic " +
            "actual_vsync_span_ns=${if (advancing > 1) lastVsync - firstVsync else "NA"}")
        append("callback_rate_hz=${number(if (elapsedNs > 0) callbacks * 1e9 / elapsedNs else null)} " +
            "advancing_vsync_rate_hz=${number(if (elapsedNs > 0 && advancing > 0) advancing * 1e9 / elapsedNs else null)}")
    }

    @Synchronized
    internal fun liveText(): String =
        "Frame ${number(mean())} ms  P95 ${percentile(.95)}\n" +
            "P99 ${percentile(.99)} ms  Deadline miss ${number(pct(missed, deadlineCount))}%"
}

// App Summary categories follow Debug.MemoryInfo.getMemoryStat; they are not
// separate PSS buckets. Android may omit protected graphics allocations.
internal val n0MemorySummaryKeys = listOf("java-heap", "native-heap", "graphics", "code", "stack", "private-other", "system")
internal data class N0MemorySample(val elapsedMs: Long, val pssKiB: Int, val summaryKiB: List<Int?>) {
    fun row(): String = (listOf(elapsedMs, pssKiB) + summaryKiB).joinToString(",") { it?.toString() ?: "NA" }
}

internal class N0MemoryTrace(private val limit: Int = 180) {
    private val rows = mutableListOf<N0MemorySample>()
    var first: N0MemorySample? = null
        private set
    var last: N0MemorySample? = null
        private set
    var peak: N0MemorySample? = null
        private set
    private var omitted = 0

    fun add(sample: N0MemorySample) {
        if (sample.pssKiB <= 0) return
        if (first == null) first = sample
        last = sample
        if (sample.pssKiB > (peak?.pssKiB ?: 0)) peak = sample
        if (rows.size < limit) rows.add(sample) else omitted++
    }

    fun report(): String = buildString {
        appendLine("memory_columns=elapsed_ms,pss_kib," + n0MemorySummaryKeys.joinToString(",") { it.replace('-', '_') + "_kib" })
        appendLine("memory_first=" + (first?.row() ?: "NA"))
        appendLine("memory_peak_pss=" + (peak?.row() ?: "NA"))
        appendLine("memory_last=" + (last?.row() ?: "NA"))
        appendLine("memory_trace_rows=${rows.size} memory_trace_omitted=$omitted")
        rows.forEach { appendLine("memory_sample=" + it.row()) }
    }.trimEnd()
}

private data class Sample(val memory: N0MemorySample?, val thermal: Int?)
private class HudRun(val activity: ComponentActivity, val visible: Boolean) {
    private val thread = HandlerThread("n0-frame-metrics").apply { start() }
    private val startedNs = System.nanoTime()
    val stats = N0FrameHistogram(startedNs)
    private val started = SystemClock.elapsedRealtime()
    private val cpuStart = Process.getElapsedCpuTime()
    private val memory = N0MemoryTrace()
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
    private var liveSampleRate: Double? = null
    private var liveCpu: Double? = null

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, lost ->
        stats.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION),
            if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1L,
            estimatedBudget, metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L, lost,
            metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP),
            metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), System.nanoTime())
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
            // Sampled display period is a proxy on every API, never a native deadline.
            estimatedBudget = (1_000_000_000.0 / hz).toLong()
        } else estimatedBudget = 0L
        return hz
    }

    // Memory sampling is intentionally infrequent and off the UI/metrics thread.
    suspend fun sample() {
        updateHz()
        val sample = withContext(Dispatchers.IO) {
            val snapshot = runCatching {
                val elapsed = SystemClock.elapsedRealtime() - started
                val info = Debug.MemoryInfo()
                Debug.getMemoryInfo(info)
                info.totalPss.takeIf { it > 0 }?.let { total ->
                    N0MemorySample(elapsed, total, n0MemorySummaryKeys.map { key ->
                        info.getMemoryStat("summary.$key")?.toIntOrNull()?.takeIf { it >= 0 }
                    })
                }
            }.getOrNull()
            val thermal = runCatching {
                activity.getSystemService(PowerManager::class.java)?.currentThermalStatus
            }.getOrNull()
            Sample(snapshot, thermal)
        }
        if (closed) return
        samples++
        sample.memory?.let(memory::add)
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
            liveSampleRate = (frames - lastFrames) * 1000.0 / (now - lastTime)
            liveCpu = (cpu - lastCpu) * 100.0 / (now - lastTime)
            lastFrames = frames
            lastCpu = cpu
            lastTime = now
        }
        return "Samples/s ${number(liveSampleRate)} / ${number(hz.toDouble().takeIf { it > 0 })} Hz\n" +
            stats.liveText() + "\nCPU* ${number(liveCpu)}%  PSS ${number(memory.last?.pssKiB?.div(1024.0))} MiB\n" +
            "Thermal ${thermalLast ?: "—"}  N=${frames}"
    }

    // Always invoked on main. Stop listener before report, never keep a recorder in background.
    fun stop(reason: String): String {
        val stoppedNs = stats.freeze()
        val cpu = Process.getElapsedCpuTime() - cpuStart
        val elapsedNs = (stoppedNs - startedNs).coerceAtLeast(1L)
        if (!closed) {
            closed = true
            if (attached) activity.window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
        }
        val elapsed = (elapsedNs / 1_000_000L).coerceAtLeast(1)
        return buildString {
            appendLine("Libellaro N0 HUD v3")
            appendLine("package=${activity.packageName} version=${BuildConfig.VERSION_NAME} version_code=${BuildConfig.VERSION_CODE}")
            appendLine("source=${BuildConfig.N0_HUD_SOURCE}")
            appendLine("nav3=${BuildConfig.NAV3_N0_PROBE} mode=${if (visible) "visible" else "quiet"} stop=$reason")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL} api=${Build.VERSION.SDK_INT} elapsed_ms=$elapsed")
            appendLine("frame_listener_attached=$attached refresh_hz_min=${number(hzMin.toDouble().takeIf { it.isFinite() })} max=${number(hzMax.toDouble().takeIf { it > 0 })}")
            appendLine(stats.snapshotText(elapsedNs))
            appendLine("cpu_process_ms=$cpu cpu_pct_one_core=${number(cpu * 100.0 / elapsed)}")
            appendLine("pss_first_kib=${memory.first?.pssKiB ?: "NA"} pss_last_kib=${memory.last?.pssKiB ?: "NA"} pss_sampled_peak_kib=${memory.peak?.pssKiB ?: "NA"} samples=$samples")
            appendLine(memory.report())
            appendLine("Memory App Summary: categories are not independent PSS buckets; protected graphics may be unavailable even when reported zero. Peak row is the sample with highest total PSS, not each category maximum.")
            appendLine("thermal_first=${thermalFirst ?: "NA"} thermal_last=${thermalLast ?: "NA"} thermal_max=${thermalPeak ?: "NA"}")
            appendLine("FrameMetrics: main window only; first draws excluded; percentiles upper 1 ms buckets; >1000 means overflow, not an upper bound.")
            appendLine("Rates use recording duration, not compositor FPS. Advancing vsync = strictly increasing actual timestamp, not exact distinct frame count. CPU* = one logical core equivalent.")
            appendLine("PSS sampled ~5s; not exact peak or final snapshot. HUD overhead included; quiet preferred. Pending callbacks after Stop are excluded. Callbacks received before start are not possible; pre-start frame timestamps may arrive during recording.")
            appendLine("Thermal Android status 0–6; NA = unavailable. Native deadline and sampled refresh-period proxy are separate. Missing, anomalous timestamps, callback drops or suspect deadlines reduce confidence.")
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
