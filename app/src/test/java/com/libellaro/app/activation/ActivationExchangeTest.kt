package com.libellaro.app.activation

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

class ActivationExchangeTest {
    @Test fun requestContainsOnlyCanonicalPublicKeyAndQrIsBounded() {
        val key = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair().public
        }
        val identity = ActivationDeviceIdentity(LicenseCodec.encode(key.encoded), LicenseCodec.fingerprint(key))
        val request = ActivationExchange.request(identity)
        assertEquals(ActivationExchange.REQUEST_LENGTH, request.length)
        assertEquals("LBR1." + identity.publicKeySpki, request)
        assertArrayEquals(key.encoded, ActivationExchange.parseRequest(request).encoded)
        val qr = ActivationExchange.qr(request)
        assertTrue(qr.version in 1..10)
        assertEquals(qr.version * 4 + 17, qr.size)
        assertTrue(qr.getModule(0, 0))
        assertFalse(qr.getModule(-1, -1))
        assertThrows(IllegalArgumentException::class.java) {
            ActivationExchange.request(identity.copy(fingerprint = "foreign"))
        }
        for (bad in listOf(request + "=", " " + request, request.replace("LBR1", "LBL1"), "x".repeat(513))) {
            assertThrows(IllegalArgumentException::class.java) { ActivationExchange.qr(bad) }
        }
    }

    @Test fun boundedFileImportRejectsOversizeAndNonAsciiRatherThanTruncating() {
        fun read(bytes: ByteArray) = ActivationExchange.readLicense(ByteArrayInputStream(bytes))
        assertEquals("LBL1.a.b", read(" \r\nLBL1.a.b\n".toByteArray()))
        assertEquals("a".repeat(512), read(ByteArray(512) { 97 }))
        assertThrows(IllegalArgumentException::class.java) { read(ByteArray(513) { 97 }) }
        assertThrows(IllegalArgumentException::class.java) { read(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 65)) }
        assertThrows(IllegalArgumentException::class.java) { read(byteArrayOf()) }
    }
}
