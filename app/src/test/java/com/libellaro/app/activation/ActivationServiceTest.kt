package com.libellaro.app.activation

import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

class ActivationServiceTest {
    private fun pair(curve: String = "secp256r1"): KeyPair =
        KeyPairGenerator.getInstance("EC").run { initialize(ECGenParameterSpec(curve)); generateKeyPair() }
    private fun sign(key: KeyPair, data: ByteArray): ByteArray =
        Signature.getInstance("SHA256withECDSA").run { initSign(key.private); update(data); sign() }

    // Test-only issuer. Construct payload independently of the production encoder.
    private val issuer = pair()
    private val id = UUID.fromString("12345678-1234-4321-8765-123456789abc")
    private fun token(device: KeyPair, signer: KeyPair = issuer): String {
        val data = "LIBELLARO-LICENSE-V1\u0000".toByteArray(Charsets.US_ASCII) +
            LicenseCodec.hash(signer.public.encoded) + LicenseCodec.hash(device.public.encoded) +
            java.nio.ByteBuffer.allocate(16).putLong(id.mostSignificantBits).putLong(id.leastSignificantBits).array()
        return "LBL1." + LicenseCodec.encode(data) + "." + LicenseCodec.encode(sign(signer, data))
    }
    private class MemoryStore(var value: String? = null, var fail: Boolean = false) : ActivationLicenseStore {
        override fun read() = value
        override fun write(token: String) { if (fail) error("test failure"); value = token }
    }
    private inner class Device(var key: KeyPair? = null) : ActivationDeviceKey {
        var generated = 0
        var wrongProof = false
        override fun publicKey() = key?.public
        override fun generate() = pair().also { key = it; generated++ }.public
        override fun sign(challenge: ByteArray) = sign(if (wrongProof) pair() else checkNotNull(key), challenge)
    }
    private fun service(d: Device, s: MemoryStore, trust: List<ByteArray> = listOf(issuer.public.encoded)) =
        ActivationService(LicenseCodec.Verifier(trust), d, s)

    @Test fun noImplicitKeyCreationAndValidOfflineReopen() {
        val d = Device()
        val s = MemoryStore()
        val a = service(d, s)
        assertEquals(ActivationStatus.Missing, a.status())
        assertEquals(0, d.generated)
        assertEquals(ActivationStatus.KeyLost, a.install("LBL1.a.b"))
        assertEquals(0, d.generated)
        val identity = a.requestDevice().getOrThrow()
        assertEquals(1, d.generated)
        assertEquals(identity, a.requestDevice().getOrThrow())
        val t = token(checkNotNull(d.key))
        assertEquals(ActivationStatus.Valid(id), a.install(" \n" + t + "\r\n"))
        assertEquals(t, s.value)
        assertEquals(ActivationStatus.Valid(id), service(d, s).status())
    }

    @Test fun foreignTamperedAndMalformedNeverReplaceValidToken() {
        val d = Device(pair())
        val t = token(checkNotNull(d.key))
        val s = MemoryStore(t)
        val a = service(d, s)
        val parts = t.split('.')
        val bytes = LicenseCodec.decode(parts[1]).also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        val sig = LicenseCodec.decode(parts[2]).also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        val bad = listOf(token(pair()), token(checkNotNull(d.key), pair()),
            "LBL1." + LicenseCodec.encode(bytes) + "." + parts[2],
            "LBL1." + parts[1] + "." + LicenseCodec.encode(sig),
            t + "=", t + ".x", t.replace("LBL1", "D0A1"), t.replace("LBL1", "LBL2"),
            "x".repeat(513), "", "LBL1.!.", t + "\u00a0")
        for (candidate in bad) {
            assertEquals(ActivationStatus.Invalid, a.install(candidate))
            assertEquals(t, s.value)
        }
        assertEquals(ActivationStatus.Invalid, service(d, s, emptyList()).status())
        assertEquals(ActivationStatus.Valid(id), a.status())
    }

    @Test fun explicitReissueAndProofOfPossession() {
        val d = Device(pair())
        val original = token(checkNotNull(d.key))
        val s = MemoryStore(original)
        val a = service(d, s)
        d.key = null
        assertEquals(ActivationStatus.KeyLost, a.status())
        assertTrue(a.requestDevice().isFailure)
        assertEquals(0, d.generated)
        a.requestDevice(confirmedReissue = true).getOrThrow()
        assertEquals(original, s.value)
        assertEquals(ActivationStatus.Invalid, a.status())
        val next = token(checkNotNull(d.key))
        d.wrongProof = true
        assertEquals(ActivationStatus.Unavailable, a.install(next))
        assertEquals(original, s.value)
        d.wrongProof = false
        assertEquals(ActivationStatus.Valid(id), a.install(next))
        assertEquals(next, s.value)
    }

    @Test fun persistenceFailureDoesNotReturnValid() {
        val d = Device(pair())
        val s = MemoryStore(fail = true)
        val a = service(d, s)
        assertEquals(ActivationStatus.Unavailable, a.install(token(checkNotNull(d.key))))
        assertNull(s.value)
    }

    @Test fun strictKeyAndDerEncoding() {
        assertThrows(IllegalArgumentException::class.java) {
            LicenseCodec.Verifier(listOf(pair("secp384r1").public.encoded))
        }
        val d = pair()
        val t = token(d)
        val v = LicenseCodec.Verifier(listOf(issuer.public.encoded))
        assertEquals(id, v.verify(t, d.public)?.licenseId)
        val parts = t.split('.')
        val sig = LicenseCodec.decode(parts[2])
        val trailing = sig + byteArrayOf(0)
        assertNull(v.verify(parts[0] + "." + parts[1] + "." + LicenseCodec.encode(trailing), d.public))
        assertNull(v.verify(parts[0] + "." + parts[1] + "." + LicenseCodec.encode(byteArrayOf(0x30, 6, 2, 1, 0, 2, 1, 1)), d.public))
    }

    /** Independent Python cryptography/OpenSSL fixture, not an Android-generated round trip.
     * P-256 scalars 2 and 3 are deliberately public test values, not the acceptance or real issuer.
     */
    @Test fun independentPcFixtureMatchesCanonicalRequestAndLicense() {
        val issuerSpki = LicenseCodec.decode("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEfPJ7GI0DT36KUjgDBLUaw8CJaeJ38hs1pgtI_EdmmXgHd1UQ247QQCk9msafdDDbun2t5jzpgimeBLedInhz0Q")
        val deviceSpki = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXsvk0aYzCkTI9--VHUvxZebGtyHvramF-0FmG8bn_WyHNGQMSZj_fjdLBs4aZKLs2CqwNjhPuD2aebEnon1QMg"
        val fingerprint = "K5hbrfG6yCk_a5LowKzBE5vFpey7-Xpicdzw1PbGivY"
        val deviceKey = ActivationExchange.parseRequest("LBR1." + deviceSpki)
        assertEquals(fingerprint, LicenseCodec.fingerprint(deviceKey))
        assertEquals("LBR1." + deviceSpki,
            ActivationExchange.request(ActivationDeviceIdentity(deviceSpki, fingerprint)))
        val token = "LBL1.TElCRUxMQVJPLUxJQ0VOU0UtVjEA3AzmM9vMkT2vr6S4msRNjOaD_fw_YMi98hITufK1NLormFut8brIKT9rkujArMETm8Wl7Lv5emJx3PDU9saK9tIAAAAAAEAAgAAAAAAAAAE.MEUCIQC5oXEy4f9vZL_OhQW9zSdtcubGvrTeyzRgxQHcLtNbWwIgLcxFxMNbrBwabK63M1oxGET_i39rXTh_EkH2GZBz0WA"
        val verifier = LicenseCodec.Verifier(listOf(issuerSpki))
        assertEquals(UUID.fromString("d2000000-0000-4000-8000-000000000001"),
            verifier.verify(token, deviceKey)?.licenseId)
        assertNull(verifier.verify(token, pair().public))
        assertNull(LicenseCodec.Verifier(emptyList()).verify(token, deviceKey))
    }
}
