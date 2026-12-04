package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.livepricing.LiveEstimatePreview
import com.andreyceilings.shared.livepricing.PricingProblemCode

sealed interface MeasurementPricingState {
    data object Loading : MeasurementPricingState
    data class Unavailable(val reason: PricingProblemCode) : MeasurementPricingState
    data class Loaded(
        val preview: LiveEstimatePreview,
        val measurementUpdatedAt: Long? = null,
        val elementVersions: Map<String, Long>? = null,
    ) : MeasurementPricingState
}
