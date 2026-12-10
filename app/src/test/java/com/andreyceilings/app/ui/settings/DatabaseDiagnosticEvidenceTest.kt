package com.andreyceilings.app.ui.settings

import com.andreyceilings.app.R
import com.andreyceilings.app.data.security.InsufficientInternalStorage
import com.andreyceilings.app.data.security.StorageSpaceGuard
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DatabaseDiagnosticEvidenceTest {
    @Test fun onlyACompleteReadableHeaderCanProvideHeaderEvidence() {
        val file = File.createTempFile("diagnostic_header_", ".db")
        try {
            assertEquals(R.string.p8a_native_header_unavailable, databaseHeaderLabel(file))
            file.writeBytes("SQLite format 3".toByteArray(Charsets.US_ASCII))
            assertEquals(R.string.p8a_native_header_unavailable, databaseHeaderLabel(file))
            file.writeBytes("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII))
            assertEquals(R.string.p8a_native_plain_header, databaseHeaderLabel(file))
            file.writeBytes("SQLite format 3X".toByteArray(Charsets.US_ASCII))
            assertEquals(R.string.p8a_native_no_plain_header, databaseHeaderLabel(file))
            file.writeBytes(ByteArray(16) { 42 })
            assertEquals(R.string.p8a_native_no_plain_header, databaseHeaderLabel(file))
            assertTrue(file.delete())
            assertEquals(R.string.p8a_native_header_unavailable, databaseHeaderLabel(file))
        } finally {
            file.delete()
        }
    }

    @Test fun spaceEvidenceIsTypedAndRoundingCannotOverflow() {
        val mib = 1024L * 1024L
        StorageSpaceGuard.requireAvailableSpace(mib, mib)
        val failure = assertThrows(InsufficientInternalStorage::class.java) {
            StorageSpaceGuard.requireAvailableSpace(mib, mib + 1L)
        }
        assertEquals(1L, failure.availableMiB)
        assertEquals(2L, failure.requiredMiB)
        assertSame(failure, internalStorageFailure(IllegalStateException("wrapper", failure)))
        assertNull(internalStorageFailure(IllegalStateException("unrelated")))
        val huge = assertThrows(InsufficientInternalStorage::class.java) {
            StorageSpaceGuard.requireAvailableSpace(0L, Long.MAX_VALUE)
        }
        assertEquals(Long.MAX_VALUE / mib + 1L, huge.requiredMiB)
    }
}
