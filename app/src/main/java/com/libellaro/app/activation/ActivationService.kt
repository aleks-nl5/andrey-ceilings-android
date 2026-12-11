package com.libellaro.app.activation

import java.security.PublicKey
import java.security.SecureRandom
import java.util.UUID

internal sealed interface ActivationStatus {
    data object Missing : ActivationStatus
    data object Invalid : ActivationStatus
    data object KeyLost : ActivationStatus
    data object Unavailable : ActivationStatus
    data class Valid(val licenseId: UUID) : ActivationStatus
}

internal interface ActivationDeviceKey {
    fun publicKey(): PublicKey?
    fun generate(): PublicKey
    fun sign(challenge: ByteArray): ByteArray
}

internal interface ActivationLicenseStore {
    fun read(): String?
    fun write(token: String)
}

internal data class ActivationDeviceIdentity(val publicKeySpki: String, val fingerprint: String)

/**
 * Storage and key operations are synchronous; use an IO dispatcher in callers.
 * D1A has no runtime admission/UI wiring. Future runtime must own one process-wide service.
 * Issuer trust must be configured by the reviewed D2 trust anchor, never by UI/import.
 */
internal class ActivationService(
    private val verifier: LicenseCodec.Verifier,
    private val device: ActivationDeviceKey,
    private val store: ActivationLicenseStore,
) {
    private val random = SecureRandom()

    @Synchronized
    fun status(): ActivationStatus = guarded {
        val token = store.read() ?: return@guarded ActivationStatus.Missing
        validate(token)
    }

    /** Returns the result of this import attempt, not the status of an earlier saved license. */
    @Synchronized
    fun install(input: String): ActivationStatus = guarded {
        val token = try {
            LicenseCodec.normalize(input)
        } catch (_: IllegalArgumentException) {
            return@guarded ActivationStatus.Invalid
        }
        val result = validate(token)
        if (result is ActivationStatus.Valid) {
            store.write(token)
            if (store.read() != token) return@guarded ActivationStatus.Unavailable
        }
        result
    }

    /** Explicit request only; never generates on status/import. Reissue leaves old token intact. */
    @Synchronized
    fun requestDevice(confirmedReissue: Boolean = false): Result<ActivationDeviceIdentity> {
        return try {
            val existing = device.publicKey()
            val key = existing ?: run {
                check(confirmedReissue || store.read() == null) { "Explicit reissue required" }
                device.generate()
            }
            check(possession(key)) { "Device key unavailable" }
            Result.success(ActivationDeviceIdentity(
                LicenseCodec.encode(LicenseCodec.publicKey(key.encoded).encoded),
                LicenseCodec.fingerprint(key),
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun validate(token: String): ActivationStatus {
        val key = device.publicKey() ?: return ActivationStatus.KeyLost
        val verified = verifier.verify(token, key) ?: return ActivationStatus.Invalid
        return if (possession(key)) ActivationStatus.Valid(verified.licenseId)
        else ActivationStatus.Unavailable
    }

    private fun possession(key: PublicKey): Boolean {
        val nonce = ByteArray(32).also(random::nextBytes)
        val challenge = "LIBELLARO-DEVICE-POSSESSION-V1\u0000".toByteArray(Charsets.US_ASCII) + nonce
        return LicenseCodec.verifySignature(key, challenge, device.sign(challenge))
    }

    private inline fun guarded(block: () -> ActivationStatus): ActivationStatus =
        try { block() } catch (_: Exception) { ActivationStatus.Unavailable }
}
