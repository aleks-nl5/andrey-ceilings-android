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
        assertArrayEquals(longArrayOf(4, 1, 3, 1, 1, 2, 1), h.counts())
        assertTrue(h.snapshotText().contains("deadline_miss_pct=33.3"))
    }

    @Test fun emptyAndOverflowAreExplicit() {
        val h = N0FrameHistogram()
        assertTrue(h.snapshotText().contains("mean_ms=—"))
        repeat(99) { h.add(5_500_000, 8_333_333, 0, false, 0) }
        h.add(2_000_000_000, 8_333_333, 0, false, 0)
        assertTrue(h.snapshotText().contains("p95_upper_ms=6.0 p99_upper_ms=6.0"))
        repeat(6) { h.add(2_000_000_000, 8_333_333, 0, false, 0) }
        assertTrue(h.snapshotText().contains("p99_upper_ms=1000.0"))
    }

    @Test fun freezesAtStopEvenIfCallbacksAreQueued() {
        val h = N0FrameHistogram()
        h.add(9_000_000, 8_333_333, 0, false, 0)
        h.freeze()
        val before = h.snapshotText()
        h.add(90_000_000, 8_333_333, 0, false, 7)
        assertEquals(before, h.snapshotText())
    }
}
