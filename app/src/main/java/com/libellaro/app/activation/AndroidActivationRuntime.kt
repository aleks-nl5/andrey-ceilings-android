package com.libellaro.app.activation

import android.content.Context
import com.libellaro.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * D1 acceptance only. Normal build is unchanged while the real D2 trust anchor is absent.
 * Never ship activation as complete with this development policy. The test issuer is public,
 * and is accepted only in the distinct .activationtest package, never in the normal APK.
 */
internal object AndroidActivationRuntime {
    private const val ACCEPTANCE_PACKAGE = "com.libellaro.app.activationtest"
    val required: Boolean get() = BuildConfig.ACTIVATION_ACCEPTANCE
    @Volatile private var instance: ActivationService? = null
    @Volatile private var lastVerified = false

    @Synchronized
    fun service(context: Context): ActivationService {
        check(required && context.applicationContext.packageName == ACCEPTANCE_PACKAGE)
        return instance ?: ActivationService(
            LicenseCodec.Verifier(listOf(LicenseCodec.decode(BuildConfig.ACTIVATION_TEST_ISSUER_SPKI))),
            AndroidActivationDeviceKey(),
            AndroidActivationLicenseStore(context.applicationContext),
        ).also { instance = it }
    }

    /** Fresh verification on a worker/IO thread, including warm DB admission; no implicit generation. */
    fun allowsEntry(context: Context): Boolean {
        if (!required) return true
        // Serialize publishing the scheduling hint with verification. A slow
        // earlier success must not overwrite a later denial. The hint is NOT
        // authorization to access the database or perform an effect.
        return synchronized(this) {
            val allowed = try {
                service(context).status() is ActivationStatus.Valid
            } catch (_: Exception) {
                false
            }
            lastVerified = allowed
            allowed
        }
    }

    suspend fun allowsEntryAsync(context: Context): Boolean =
        if (!required) true else withContext(Dispatchers.IO) { allowsEntry(context) }

    fun requireEntry(context: Context) {
        if (!allowsEntry(context)) throw ActivationRequiredException()
    }

    // Scheduling is not authorization. Avoid blocking a main-thread enqueue on Keystore;
    // every actual worker, callback and DB admission below independently revalidates.
    fun maySchedule(): Boolean = !required || lastVerified
}

internal class ActivationRequiredException : IllegalStateException("Activation required")
