package com.libellaro.shared.measurement

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.libellaro.shared.livepricing.BusinessRole
import com.libellaro.shared.prices.PlacementKind
import com.libellaro.shared.prices.QuantityMode

/** Working quantities in thousandths, independent of measurement precision and placements. */
// Keep the legacy JSON names used by pricing signatures and frozen estimate receipts.
@Serializable
@SerialName("com.andreyceilings.shared.measurement.ElementQuantity")
sealed interface ElementQuantity {
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementQuantity.Unknown")
    data object Unknown : ElementQuantity
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementQuantity.Exact")
    data class Exact(val milli: Long) : ElementQuantity
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementQuantity.Range")
    data class Range(val minMilli: Long, val maxMilli: Long) : ElementQuantity
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementQuantity.CeilingArea")
    data object CeilingArea : ElementQuantity
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementQuantity.CeilingPerimeter")
    data object CeilingPerimeter : ElementQuantity
}

@Serializable

enum class ElementApproval(val value: String) { DISCUSSING("discussing"), APPROVED("approved") }
@Serializable
enum class ElementPlacement(val value: String) { UNPLACED("unplaced"), APPROXIMATE("approximate"), EXACT("exact") }
@Serializable
enum class CatalogAvailability { ACTIVE, DELETED_OR_MISSING }

@Serializable

@SerialName("com.andreyceilings.shared.measurement.ElementSource")
sealed interface ElementSource {
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementSource.Wish")
    data object Wish : ElementSource
    /** Selection-time metadata. No sale price or automatic rebinding. */
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.ElementSource.CatalogSelection")
    data class CatalogSelection(
        val priceItemUuid: String,
        val code: String,
        val quantityMode: QuantityMode,
        val placementKind: PlacementKind,
        val availability: CatalogAvailability
    ) : ElementSource
}

@Serializable

data class ElementVersion(val uuid: String, val measurementUuid: String, val expectedUpdatedAt: Long)

/** Explicit edit intent; Clear persists SQL NULL and requires Unknown quantity. */
@Serializable
@SerialName("com.andreyceilings.shared.measurement.WishUnitChange")
sealed interface WishUnitChange {
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.WishUnitChange.Keep")
    data object Keep : WishUnitChange
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.WishUnitChange.Set")
    data class Set(val unit: String) : WishUnitChange
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.WishUnitChange.Clear")
    data object Clear : WishUnitChange
}

@Serializable

data class MeasurementElement(
    val uuid: String,
    val measurementUuid: String,
    val source: ElementSource,
    val label: String,
    val note: String,
    val unit: String?,
    val approval: ElementApproval,
    val quantity: ElementQuantity,
    val placement: ElementPlacement,
    val placedQuantityMilli: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val businessRole: BusinessRole? = null
) {
    val version get() = ElementVersion(uuid, measurementUuid, updatedAt)
}

/** Keep never converts incompatible units/bases; Replace is explicit caller correction. */
@Serializable
@SerialName("com.andreyceilings.shared.measurement.LinkQuantity")
sealed interface LinkQuantity {
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.LinkQuantity.Keep")
    data object Keep : LinkQuantity
    @Serializable
    @SerialName("com.andreyceilings.shared.measurement.LinkQuantity.Replace")
    data class Replace(val quantity: ElementQuantity) : LinkQuantity
}

sealed class MeasurementElementFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class ParentUnavailable : MeasurementElementFailure("Measurement or project missing/deleted")
    class CatalogUnavailable : MeasurementElementFailure("Catalog item or group missing/deleted")
    class RoleRequired : MeasurementElementFailure("Choose an explicit business role")
    class IncompatibleRole : MeasurementElementFailure("Role is incompatible with catalog selection")
    class DuplicateRole : MeasurementElementFailure("Measurement already has this main role")
    class InvalidQuantity : MeasurementElementFailure("Invalid quantity, bounds, unit or basis")
    class InvalidInput : MeasurementElementFailure("Invalid element input")
    class StaleVersion : MeasurementElementFailure("Element changed or deleted; reload")
    class RetryConflict : MeasurementElementFailure("UUID already used with a different payload or tombstone")
    class IncompatibleQuantity : MeasurementElementFailure("Explicit quantity correction required")
    class PlacementsInUse : MeasurementElementFailure("Remove point markers before reducing or changing quantity mode")
    class DatabaseUnavailable(cause: Throwable) : MeasurementElementFailure("Element database unavailable", cause)
}

object ElementQuantityRules {
    const val MAX_MILLI = 9_000_000_000_000_000L

    fun validate(quantity: ElementQuantity, unit: String?, mode: QuantityMode? = null) {
        fun reject(): Nothing = throw MeasurementElementFailure.InvalidQuantity()
        if (unit != null && unit.isBlank()) reject()
        fun value(milli: Long) {
            if (unit.isNullOrBlank() || milli !in 1..MAX_MILLI || (unit == "шт." && milli % 1000L != 0L)) reject()
        }
        when (quantity) {
            is ElementQuantity.Exact -> value(quantity.milli)
            is ElementQuantity.Range -> {
                value(quantity.minMilli); value(quantity.maxMilli)
                if (quantity.minMilli >= quantity.maxMilli) reject()
            }
            else -> Unit
        }
        when (mode) {
            null, QuantityMode.MANUAL, QuantityMode.ENTERED_LENGTH -> {
                if (quantity == ElementQuantity.CeilingArea || quantity == ElementQuantity.CeilingPerimeter) reject()
                if (mode == QuantityMode.ENTERED_LENGTH && unit != "м.п.") reject()
            }
            QuantityMode.CEILING_AREA -> if (quantity != ElementQuantity.CeilingArea || unit != "м²") reject()
            QuantityMode.CEILING_PERIMETER -> if (quantity != ElementQuantity.CeilingPerimeter || unit != "м.п.") reject()
        }
    }
}

/** Selection metadata is immutable; choosing a role never converts quantity or catalog identity. */
object ElementBusinessRoleRules {
    fun validate(role: BusinessRole?, source: ElementSource, unit: String?) {
        if (source == ElementSource.Wish) {
            if (role != null) throw MeasurementElementFailure.IncompatibleRole()
            return
        }
        val mode = (source as ElementSource.CatalogSelection).quantityMode
        if (role == BusinessRole.CANVAS && (mode != QuantityMode.CEILING_AREA || unit != "м²") ||
            role == BusinessRole.PRIMARY_PROFILE && (mode != QuantityMode.CEILING_PERIMETER || unit != "м.п."))
            throw MeasurementElementFailure.IncompatibleRole()
    }
}
