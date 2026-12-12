package com.libellaro.app.activation

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidActivationStorageTest {
    @Test fun realKeystoreAndAtomicStoreSurviveReopenAndRejectLostKey() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val suffix = UUID.randomUUID().toString()
        val alias = "libellaro_activation_test_" + suffix
        val path = File(context.noBackupFilesDir, "activation-test-" + suffix)
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val issuer = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1")); generateKeyPair()
        }
        val id = UUID.randomUUID()
        fun service() = ActivationService(
            LicenseCodec.Verifier(listOf(issuer.public.encoded)),
            AndroidActivationDeviceKey(alias),
            AndroidActivationLicenseStore(path),
        )
        try {
            val a = service()
            assertEquals(ActivationStatus.Missing, a.status())
            assertFalse(ks.containsAlias(alias))
            val identity = a.requestDevice().getOrThrow()
            val device = LicenseCodec.publicKey(LicenseCodec.decode(identity.publicKeySpki))
            assertNull((ks.getEntry(alias, null) as KeyStore.PrivateKeyEntry).privateKey.encoded)
            val payload = LicenseCodec.payload(issuer.public, device, id)
            val sig = Signature.getInstance("SHA256withECDSA").run {
                initSign(issuer.private); update(payload); sign()
            }
            val token = "LBL1." + LicenseCodec.encode(payload) + "." + LicenseCodec.encode(sig)
            assertEquals(ActivationStatus.Valid(id), a.install(token))
            assertEquals(ActivationStatus.Valid(id), service().status())
            assertEquals(identity, service().requestDevice().getOrThrow())
            ks.deleteEntry(alias)
            assertEquals(ActivationStatus.KeyLost, service().status())
            assertTrue(service().requestDevice().isFailure)
            assertEquals(token, AndroidActivationLicenseStore(path).read())
            val replacement = service().requestDevice(confirmedReissue = true).getOrThrow()
            assertNotEquals(identity, replacement)
            assertEquals(ActivationStatus.Invalid, service().status())
        } finally {
            ks.deleteEntry(alias)
            path.delete()
            File(path.path + ".bak").delete()
            File(path.path + ".new").delete()
        }
    }
}
