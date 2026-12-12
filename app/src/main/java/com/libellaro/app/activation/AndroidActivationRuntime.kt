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
    private val admission = ActivationAdmission()
    val admissionState get() = admission.state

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
            admission.record(allowed)
            allowed
        }
    }

    suspend fun allowsEntryAsync(context: Context): Boolean =
        if (!required) true else withContext(Dispatchers.IO) { allowsEntry(context) }

    fun requireEntry(context: Context) {
        if (!allowsEntry(context)) throw ActivationRequiredException()
    }

    // Only call after a fresh allowsEntry. A concurrent denial still wins.
    fun currentPermit(): Long? =
        if (!required) null else admission.permit() ?: throw ActivationRequiredException()

    fun acceptsPermit(permit: Long?): Boolean =
        !required || (permit != null && admission.accepts(permit))

    // Scheduling is not authorization. Actual worker/effect boundaries revalidate.
    fun maySchedule(): Boolean = !required || admission.state.value.allowed
}

internal class ActivationRequiredException : IllegalStateException("Activation required")

/** Cancellation for a retained, now-revoked database handle; never a recovery trigger. */
internal class ActivationSessionRevokedException : kotlinx.coroutines.CancellationException("Activation session revoked")
