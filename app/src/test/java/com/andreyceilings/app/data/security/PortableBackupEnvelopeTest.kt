package com.andreyceilings.app.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PortableBackupEnvelopeTest {
    @get:Rule val temporary = TemporaryFolder()
    private val password = "correct horse battery".toCharArray()
    private val payload = "СтеляПро portable backup test payload".toByteArray(Charsets.UTF_8)

    @Test
    fun roundTripRestoresOriginalPayload() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        assertArrayEquals(payload, PortableBackupEnvelope.open(sealed, password))
    }

    @Test
    fun eachBackupUsesFreshRandomSaltAndNonce() {
        val first = PortableBackupEnvelope.seal(payload, password)
        val second = PortableBackupEnvelope.seal(payload, password)
        assertNotEquals(first.toList(), second.toList())
    }

    @Test
    fun wrongPasswordIsRejected() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        assertThrows(Exception::class.java) {
            PortableBackupEnvelope.open(sealed, "incorrect password".toCharArray())
        }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        sealed[sealed.lastIndex] = (sealed.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) {
            PortableBackupEnvelope.open(sealed, password)
        }
    }

    @Test
    fun streamReadsValidateLengthAndRejectMalformedOrTrailingData() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        assertArrayEquals(sealed, PortableBackupEnvelope.readEnvelope(ByteArrayInputStream(sealed), sealed.size.toLong()))
        assertArrayEquals(sealed, PortableBackupEnvelope.readUnknownLengthEnvelope(ByteArrayInputStream(sealed), temporary.root))
        assertThrows(Exception::class.java) {
            PortableBackupEnvelope.readEnvelope(ByteArrayInputStream(sealed.copyOf(sealed.size - 1)), sealed.size.toLong())
        }
        assertThrows(Exception::class.java) {
            PortableBackupEnvelope.readUnknownLengthEnvelope(ByteArrayInputStream(sealed + byteArrayOf(1)), temporary.root)
        }
        val forged = sealed.copyOf()
        ByteBuffer.wrap(forged).putInt(19, Int.MAX_VALUE)
        assertThrows(Exception::class.java) {
            PortableBackupEnvelope.readUnknownLengthEnvelope(ByteArrayInputStream(forged), temporary.root)
        }
        org.junit.Assert.assertTrue(temporary.root.list().orEmpty().isEmpty())
    }

    @Test
    fun cancelledStreamReadLeavesNoSpool() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            PortableBackupEnvelope.readUnknownLengthEnvelope(ByteArrayInputStream(sealed), temporary.root) {
                throw java.util.concurrent.CancellationException()
            }
        }
        org.junit.Assert.assertTrue(temporary.root.list().orEmpty().isEmpty())
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            PortableBackupEnvelope.readEnvelope(ByteArrayInputStream(sealed), sealed.size.toLong()) {
                throw java.util.concurrent.CancellationException()
            }
        }
    }

    @Test
    fun encryptionOutputMatchesOriginalV1WireFormat() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        val header = sealed.copyOfRange(0, 51)
        val iterations = ByteBuffer.wrap(header).getInt(13)
        val salt = header.copyOfRange(23, 39)
        val nonce = header.copyOfRange(39, 51)
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val key = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(header)
            val original = header + cipher.doFinal(payload)
            assertArrayEquals(original, sealed)
            assertArrayEquals(payload, PortableBackupEnvelope.open(original, password))
        } finally { key.fill(0) }
    }

    @Test
    fun truncatedEnvelopeIsRejected() {
        val sealed = PortableBackupEnvelope.seal(payload, password)
        assertThrows(IllegalArgumentException::class.java) {
            PortableBackupEnvelope.open(sealed.copyOf(sealed.size - 1), password)
        }
    }
}
