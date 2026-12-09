package com.andreyceilings.shared.estimate

import kotlinx.coroutines.CancellationException

/** A confirmed mismatch in persisted document data. Driver failures propagate separately. */
internal class FrozenEstimateIntegrityViolation : IllegalStateException("Invalid frozen estimate data")

internal fun checkFrozen(condition: Boolean) {
    if (!condition) throw FrozenEstimateIntegrityViolation()
}

internal fun <T : Any> requireFrozen(value: T?): T = value ?: throw FrozenEstimateIntegrityViolation()

// Only use around pure persisted-value validation, never around driver calls.
internal inline fun <T> validateFrozenValue(validate: () -> T): T = try {
    validate()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: IllegalArgumentException) {
    throw FrozenEstimateIntegrityViolation()
} catch (_: IllegalStateException) {
    throw FrozenEstimateIntegrityViolation()
} catch (_: NoSuchElementException) {
    throw FrozenEstimateIntegrityViolation()
} catch (_: ArithmeticException) {
    throw FrozenEstimateIntegrityViolation()
}

// Retain the established localized read errors for unsupported or invalid content.
internal fun decodeExactFrozenIndividual(payload: String): FrozenIndividualEstimate = try {
    decodeFrozenIndividualEstimate(payload)
} catch (failure: UnsupportedFrozenEstimateFormat) {
    throw failure
} catch (failure: UnsupportedFrozenEstimateCurrency) {
    throw failure
} catch (failure: InvalidFrozenEstimateDrawing) {
    throw failure
} catch (failure: IllegalArgumentException) {
    throw FrozenEstimateIntegrityViolation()
} catch (failure: IllegalStateException) {
    if (failure is CancellationException) throw failure
    throw FrozenEstimateIntegrityViolation()
} catch (_: NoSuchElementException) {
    throw FrozenEstimateIntegrityViolation()
} catch (_: ArithmeticException) {
    throw FrozenEstimateIntegrityViolation()
}

internal fun verifyFrozenReservation(seriesUuid: String, issueDate: String, issueYear: Long,
    encodedPolicy: String, sequence: Long, publicNumber: String): EstimateNumberPolicy {
    val date = kotlinx.datetime.LocalDate.parse(issueDate)
    val policy = frozenEstimateJson.decodeFromString<EstimateNumberPolicy>(encodedPolicy)
    require(isEstimateUuid(seriesUuid) && date.year.toLong() == issueYear && date.toString() == issueDate &&
        EstimateNumbering.render(policy, date, sequence) == publicNumber)
    return policy
}

/** Hide only affected outputs. Transient driver errors and cancellation reach their caller. */
internal inline fun <T> frozenOrUnavailable(read: () -> T): T? = try {
    read()
} catch (_: FrozenEstimateIntegrityViolation) {
    null
} catch (_: UnsupportedFrozenEstimateFormat) {
    null
} catch (_: UnsupportedFrozenEstimateCurrency) {
    null
} catch (_: InvalidFrozenEstimateDrawing) {
    null
}
