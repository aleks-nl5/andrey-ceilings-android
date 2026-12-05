package com.andreyceilings.app

import org.junit.Assert.*
import org.junit.Test

class N0FrameHistogramTest {
    @Test fun countsDeadlineMissesAndUnavailableDeadlinesSeparately() {
        val h = N0FrameHistogram()
        h.add(7_000_000, 8_333_333, 0, false, 0)
        h.add(8_333_333, 8_333_333, 0, false, 2)
        h.add(12_000_000, -1, 16_666_666, false, 0)
        h.add(25_000_000, -1, 0, false, 0)
        h.add(50_000_000, 8_333_333, 0, true, 0)
        h.add(-1, 8_333_333, 0, false, 0)
        assertArrayEquals(longArrayOf(4, 1, 2, 1, 1, 2, 1), h.counts())
        assertTrue(h.snapshotText().contains("deadline_miss_pct=50.0"))
    }

    @Test fun emptyAndOverflowAreExplicit() {
        val h = N0FrameHistogram()
        assertTrue(h.snapshotText().contains("mean_ms=—"))
        repeat(99) { h.add(5_500_000, 8_333_333, 0, false, 0) }
        h.add(2_000_000_000, 8_333_333, 0, false, 0)
        assertTrue(h.snapshotText().contains("p95_upper_ms=6.0 p99_upper_ms=6.0"))
        repeat(6) { h.add(2_000_000_000, 8_333_333, 0, false, 0) }
        assertTrue(h.snapshotText().contains("p99_upper_ms=>1000"))
    }

    @Test fun exactOneSecondIsNotOverflow() {
        val h = N0FrameHistogram()
        h.add(1_000_000_000, -1, 0, false, 0)
        assertTrue(h.snapshotText().contains("p99_upper_ms=1000.0"))
        h.add(1_000_000_001, -1, 0, false, 0)
        assertTrue(h.snapshotText().contains("p99_upper_ms=>1000"))
    }

    @Test fun freezesAtStopEvenIfCallbacksAreQueued() {
        val h = N0FrameHistogram()
        h.add(9_000_000, 8_333_333, 0, false, 0)
        h.freeze()
        val before = h.snapshotText()
        h.add(90_000_000, 8_333_333, 0, false, 7)
        assertEquals(before, h.snapshotText())
    }
    @Test fun separatesRefreshProxyFromNativeDeadlineAndReportsRawBudget() {
        val h = N0FrameHistogram()
        h.add(20_000_000, 30_000_000, 8_333_333, false, 0)
        h.add(20_000_000, 0, 8_333_333, false, 0)
        h.add(20_000_000, -1, 0, false, 0)
        h.add(20_000_000, 2_000_000_000, 0, false, 0)
        val report = h.snapshotText()
        assertTrue(report.contains("deadline_miss_pct=0.0 deadline_misses=0 deadline_samples=2"))
        assertTrue(report.contains("deadline_zero=1 deadline_negative=1 deadline_over_1s=1"))
        assertTrue(report.contains("deadline_min_ns=30000000 deadline_max_ns=2000000000"))
        assertTrue(report.contains("refresh_proxy_samples=2 refresh_proxy_slow=2 refresh_proxy_slow_pct=100.0"))
    }

    @Test fun timestampDiagnosticsAndRecordingWindow() {
        val h = N0FrameHistogram(100)
        fun add(actual: Long, intended: Long = actual) =
            h.add(8_000_000, 10_000_000, 8_333_333, false, 0, actual, intended, 1000)
        add(99)
        add(1001)
        add(200, 190)
        add(200)
        add(150, 160)
        add(300)
        add(-1, -1)
        val report = h.snapshotText(1_000_000_000)
        assertTrue(report.contains("frames=5"))
        assertTrue(report.contains("callback_count=7"))
        assertTrue(report.contains("pre_start_excluded=1 future_vsync_excluded=1"))
        assertTrue(report.contains("actual_vsync_missing=1 intended_vsync_missing=1"))
        assertTrue(report.contains("intended_after_actual=1 intended_before_actual=1"))
        assertTrue(report.contains("advancing_actual_vsync=2 repeated_highwater_vsync=1 nonmonotonic_vsync=1"))
        assertTrue(report.contains("callback_rate_hz=7.0 advancing_vsync_rate_hz=2.0"))
    }

    @Test fun memoryTraceKeepsMatchedPeakAndLastEvenAfterBoundedHistoryFills() {
        val trace = N0MemoryTrace(limit = 2)
        val a = N0MemorySample(0, 100, listOf(10, 20, null, 0, 1, 2, 3))
        val b = N0MemorySample(5000, 300, listOf(50, 60, 70, 0, 1, 2, 3))
        val c = N0MemorySample(10000, 200, listOf(15, 25, 0, 0, 1, 2, 3))
        trace.add(a)
        trace.add(b)
        trace.add(c)
        trace.add(c.copy(pssKiB = 0))
        assertEquals(a, trace.first)
        assertEquals(b, trace.peak)
        assertEquals(c, trace.last)
        assertTrue(trace.report().contains("memory_first=0,100,10,20,NA,0,1,2,3"))
        assertTrue(trace.report().contains("memory_trace_rows=2 memory_trace_omitted=1"))
        assertTrue(trace.report().contains("memory_last=10000,200,15,25,0,0,1,2,3"))
    }

    @Test fun missingNativeDeadlineDoesNotBecomeAZeroMissRate() {
        val h = N0FrameHistogram()
        h.add(8_000_000, -1, 8_333_333, false, 0)
        assertTrue(h.snapshotText().contains("deadline_miss_pct=—"))
    }
}
