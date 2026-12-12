package com.libellaro.app.activation

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/** Dedicated non-exportable signing key. Never touches database or backup aliases. */
internal class AndroidActivationDeviceKey(
    private val alias: String = "libellaro_activation_device_p256_v1",
) : ActivationDeviceKey {
    private fun store(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun entry(): KeyStore.PrivateKeyEntry? {
        val ks = store()
        if (!ks.containsAlias(alias)) return null
        return ks.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
            ?: error("Activation key entry unavailable")
    }

    override fun publicKey(): PublicKey? = entry()?.certificate?.publicKey

    @Synchronized
    override fun generate(): PublicKey {
        publicKey()?.let { return it }
        return KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").run {
            initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(false)
                .build())
            generateKeyPair().public
        }
    }

    override fun sign(challenge: ByteArray): ByteArray {
        val key = checkNotNull(entry()) { "Activation key unavailable" }.privateKey
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key)
            update(challenge)
            sign()
        }
    }
}

/** App-private, no-backup, atomic signed token. No issuer key or business data is stored here. */
internal class AndroidActivationLicenseStore(
    private val path: File,
) : ActivationLicenseStore {
    constructor(context: Context) : this(File(context.noBackupFilesDir, "libellaro_activation_v1.lic"))
    private val file = AtomicFile(path)

    @Synchronized
    override fun read(): String? {
        val stream = try {
            file.openRead()
        } catch (e: FileNotFoundException) {
            if (!path.exists() && !File(path.path + ".bak").exists() &&
                !File(path.path + ".new").exists()) return null
            throw e
        }
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(256)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                check(output.size() + n <= LicenseCodec.MAX_TOKEN_BYTES) { "License file too large" }
                output.write(buffer, 0, n)
            }
            val bytes = output.toByteArray()
            check(bytes.all { it.toInt() in 0..127 }) { "Invalid license encoding" }
            String(bytes, Charsets.US_ASCII)
        }
    }

    @Synchronized
    override fun write(token: String) {
        require(LicenseCodec.normalize(token) == token)
        val output = file.startWrite()
        try {
            output.write(token.toByteArray(Charsets.US_ASCII))
            output.fd.sync()
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
        check(read() == token) { "License persistence failed" }
    }
}
