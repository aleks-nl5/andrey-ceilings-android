package com.libellaro.app.activation

import com.libellaro.admin.issuer.IssuerKey
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/** D2 Java issuer -> D1 Kotlin client. Only unit-test classpath contains the issuer. */
class AdminIssuerInteropTest {
    private fun pair(): KeyPair = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec("secp256r1"))
        generateKeyPair()
    }

    private class Device(var key: KeyPair? = null) : ActivationDeviceKey {
        override fun publicKey() = key?.public
        override fun generate() = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair().also { key = it }.public
        }
        override fun sign(challenge: ByteArray) = Signature.getInstance("SHA256withECDSA").run {
            initSign(checkNotNull(key).private)
            update(challenge)
            sign()
        }
    }

    private class Store(var token: String? = null) : ActivationLicenseStore {
        override fun read() = token
        override fun write(token: String) { this.token = token }
    }

    @Test fun actualAdminEncryptedKeyIssuesForClientAndPreservesPreviousLicense() {
        val password = "Disposable-interop-test".toCharArray()
        try {
            IssuerKey.generate().use { generated ->
                val trust = LicenseCodec.decode(generated.publicSpki())
                val envelope = generated.exportEncrypted(password)
                IssuerKey.importEncrypted(envelope, password).use { admin ->
                    val store = Store()
                    val device = Device()
                    val client = ActivationService(LicenseCodec.Verifier(listOf(trust)), device, store)
                    assertEquals(ActivationStatus.Missing, client.status())
                    val request = ActivationExchange.request(client.requestDevice().getOrThrow())
                    val first = admin.issue(request)
                    assertEquals(ActivationStatus.Valid(first.id()), client.install(first.token()))
                    val second = admin.issue(request)
                    assertNotEquals(first.id(), second.id())
                    assertEquals(ActivationStatus.Valid(second.id()), client.install(second.token()))
                    assertEquals(second.token(), store.token)
                    val verifier = LicenseCodec.Verifier(listOf(trust))
                    assertEquals(first.id(), verifier.verify(first.token(), checkNotNull(device.publicKey()))?.licenseId)
                    assertEquals(second.id(), verifier.verify(second.token(), checkNotNull(device.publicKey()))?.licenseId)
                    assertNull(verifier.verify(second.token(), pair().public))
                    assertNull(LicenseCodec.Verifier(emptyList()).verify(second.token(), checkNotNull(device.publicKey())))
                    IssuerKey.generate().use { foreign ->
                        assertEquals(ActivationStatus.Invalid, client.install(foreign.issue(request).token()))
                        assertEquals(second.token(), store.token)
                    }
                    // Warm re-verification cannot rely on the earlier valid result.
                    assertEquals(ActivationStatus.Valid(second.id()), client.status())
                    device.key = null
                    assertEquals(ActivationStatus.KeyLost, client.status())
                    assertEquals(second.token(), store.token)
                    client.requestDevice(confirmedReissue = true).getOrThrow()
                    assertEquals(ActivationStatus.Invalid, client.status())
                    store.token = null
                    assertEquals(ActivationStatus.Missing, client.status())
                }
            }
        } finally {
            password.fill('\u0000')
        }
    }
}
