package com.andreyceilings.app.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class PortableBackupPayloadTest {
    @Test
    fun encodeDecodePreservesDatabaseAndPassphrase() {
        val database = byteArrayOf(1, 2, 3, 4, 5)
        val passphrase = ByteArray(32) { (it + 1).toByte() }
        val decoded = PortableBackupPayload.decode(PortableBackupPayload.encode(database, passphrase))
        assertArrayEquals(database, decoded.database)
        assertArrayEquals(passphrase, decoded.passphrase)
    }

    @Test
    fun snapshotEncodingMatchesOriginalV1WireFormat() {
        val database = ByteArray(160_013) { (it * 31).toByte() }
        val passphrase = ByteArray(32) { it.toByte() }
        val expected = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { out ->
                out.write("STELDB01".toByteArray(Charsets.US_ASCII))
                out.writeInt(1)
                out.writeInt(database.size)
                out.write(passphrase)
                out.write(database)
            }
            bytes.toByteArray()
        }
        val file = File.createTempFile("snapshot-test", ".db")
        try {
            file.writeBytes(database)
            assertArrayEquals(expected, PortableBackupPayload.encode(database, passphrase))
            assertArrayEquals(expected, PortableBackupPayload.encodeSnapshot(file, passphrase))
            val restored = PortableBackupPayload.decode(expected)
            assertArrayEquals(database, restored.database)
            assertArrayEquals(passphrase, restored.passphrase)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsInvalidPassphraseLength() {
        assertThrows(IllegalArgumentException::class.java) {
            PortableBackupPayload.encode(byteArrayOf(1), byteArrayOf(1, 2))
        }
    }

    @Test
    fun rejectsTruncatedPayload() {
        val valid = PortableBackupPayload.encode(byteArrayOf(1, 2, 3), ByteArray(32) { 7 })
        assertThrows(IllegalArgumentException::class.java) {
            PortableBackupPayload.decode(valid.copyOf(valid.size - 1))
        }
    }
}
