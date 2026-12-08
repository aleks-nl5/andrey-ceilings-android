package com.andreyceilings.shared.objects

import android.os.Process
import android.os.SystemClock
import com.andreyceilings.shared.measurement.MeasurementDrawingContour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * Explicitly invoked only by the isolated PERF Activity. Synthetic data only:
 * no database, cache mutation, business data, or production scheduling changes.
 * Exercises the exact existing pure contour projection used on a cache miss.
 */
suspend fun runSyntheticContourComparison(): String = withContext(Dispatchers.Default) {
    val fixtures = listOf(
        CeilingContourSource("rectangle", """{"shape":"rectangle","geometrySchemaVersion":2,"vertices":[{"xMm":0,"yMm":0},{"xMm":5000,"yMm":0},{"xMm":5000,"yMm":4000},{"xMm":0,"yMm":4000}],"measurementsMm":{"length":5000,"width":4000},"areaSquareMeters":20,"perimeterMeters":18,"precisionStepMeters":0.01}""", 0.0, 0.0),
        CeilingContourSource("l_shaped", """{"shape":"l_shaped","geometrySchemaVersion":2,"vertices":[{"xMm":0,"yMm":0},{"xMm":5000,"yMm":0},{"xMm":5000,"yMm":2000},{"xMm":2000,"yMm":2000},{"xMm":2000,"yMm":4000},{"xMm":0,"yMm":4000}],"measurementsMm":{"A":5000,"B":4000,"C":2000,"D":2000},"areaSquareMeters":14,"perimeterMeters":18,"precisionStepMeters":0.01}""", 0.0, 0.0),
        CeilingContourSource("polygon", """{"shape":"polygon","geometrySchemaVersion":2,"vertices":[{"xMm":0,"yMm":0},{"xMm":6000,"yMm":0},{"xMm":6000,"yMm":2000},{"xMm":3000,"yMm":2000},{"xMm":3000,"yMm":5000},{"xMm":0,"yMm":5000}],"measurementsMm":{},"areaSquareMeters":21,"perimeterMeters":22,"precisionStepMeters":0.01}""", 0.0, 0.0),
        CeilingContourSource("polygon", """{"shape":"polygon","geometrySchemaVersion":3,"vertices":[{"xMm":0,"yMm":0},{"xMm":5000,"yMm":0},{"xMm":5000,"yMm":2000},{"xMm":2000,"yMm":2000},{"xMm":2000,"yMm":4000},{"xMm":0,"yMm":4000}],"measurementsMm":{},"areaSquareMeters":14,"perimeterMeters":18,"sides":[{"lengthMm":5000,"turnAfter":"RIGHT"},{"lengthMm":2000,"turnAfter":"RIGHT"},{"lengthMm":3000,"turnAfter":"LEFT"},{"lengthMm":2000,"turnAfter":"RIGHT"},{"lengthMm":2000,"turnAfter":"RIGHT"},{"lengthMm":4000,"turnAfter":"RIGHT"}],"precisionStepMeters":0.01}""", 0.0, 0.0),
        CeilingContourSource("rectangle", "{}", 5.0, 4.0),
    )
    val repetitions = 5
    val pairs = 7
    buildString {
        appendLine("contour_comparison=v1 synthetic_only=true lanes=1,2 processors=${Runtime.getRuntime().availableProcessors()}")
        appendLine("contour_workload=valid_simple_4_to_6_vertices_and_legacy_rectangle batches_per_sample=$repetitions pairs=$pairs warmup_pairs=2 equality=checked")
        for (size in listOf(15, 40)) {
            val sources = List(size) { fixtures[it % fixtures.size] }
            val expected = contourBatch(sources, 1)
            check(expected.all { it != null }) { "Invalid synthetic contour fixture" }
            repeat(2) {
                check(contourBatch(sources, 1) == expected)
                check(contourBatch(sources, 2) == expected)
            }
            val sequential = ArrayList<ContourSample>(pairs)
            val parallel = ArrayList<ContourSample>(pairs)
            repeat(pairs) { pair ->
                // Alternate order so one mode is not always measured with warmer code.
                if (pair % 2 == 0) {
                    sequential += measureContours(sources, expected, 1, repetitions)
                    yield()
                    parallel += measureContours(sources, expected, 2, repetitions)
                } else {
                    parallel += measureContours(sources, expected, 2, repetitions)
                    yield()
                    sequential += measureContours(sources, expected, 1, repetitions)
                }
                yield()
            }
            appendLine("contours=$size sequential_wall_us=${sequential.joinToString(",") { it.wallUs.toString() }} parallel_wall_us=${parallel.joinToString(",") { it.wallUs.toString() }}")
            appendLine("contours=$size sequential_process_cpu_ms=${sequential.joinToString(",") { it.processCpuMs.toString() }} parallel_process_cpu_ms=${parallel.joinToString(",") { it.processCpuMs.toString() }}")
        }
        append("contour_result=equal_all_samples")
    }
}

private data class ContourSample(val wallUs: Long, val processCpuMs: Long)

private suspend fun measureContours(
    sources: List<CeilingContourSource>,
    expected: List<MeasurementDrawingContour?>,
    lanes: Int,
    repetitions: Int,
): ContourSample {
    val started = SystemClock.elapsedRealtimeNanos()
    val cpuStarted = Process.getElapsedCpuTime()
    repeat(repetitions) {
        currentCoroutineContext().ensureActive()
        check(contourBatch(sources, lanes) == expected) { "Contour result mismatch" }
    }
    return ContourSample((SystemClock.elapsedRealtimeNanos() - started) / 1_000,
        Process.getElapsedCpuTime() - cpuStarted)
}

private suspend fun contourBatch(
    sources: List<CeilingContourSource>, lanes: Int,
): List<MeasurementDrawingContour?> = if (lanes == 1) {
    projectContours(sources)
} else coroutineScope {
    val half = sources.size / 2
    val left = async { projectContours(sources.subList(0, half)) }
    val right = async { projectContours(sources.subList(half, sources.size)) }
    left.await() + right.await()
}

private suspend fun projectContours(sources: List<CeilingContourSource>): List<MeasurementDrawingContour?> {
    val caller = currentCoroutineContext()
    return sources.map { source ->
        caller.ensureActive()
        source.project()
    }
}
