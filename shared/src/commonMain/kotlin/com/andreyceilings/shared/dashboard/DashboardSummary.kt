package com.andreyceilings.shared.dashboard

import com.andreyceilings.shared.localization.RegionalFormat
import kotlin.math.roundToLong

/** A measurement must belong to a visible (non-deleted) project to count on the dashboard. */
data class DashboardMeasurement(val projectId: Long, val areaSquareMeters: Double)

/** Values on the home screen are derived only from real, active SQLDelight records. */
data class DashboardSummary(
    val projectCount: Int,
    val measurementCount: Int,
    val measuredAreaSquareMeters: Double
) {
    fun areaLabel(): String = dashboardAreaLabel(measuredAreaSquareMeters)

    companion object {
        fun fromRecords(
            activeProjectIds: Set<Long>,
            measurements: List<DashboardMeasurement>
        ): DashboardSummary {
            val visible = measurements.filter { it.projectId in activeProjectIds }
            val area = visible.sumOf {
                it.areaSquareMeters.takeIf { value -> value.isFinite() && value >= 0.0 } ?: 0.0
            }
            return DashboardSummary(
                projectCount = activeProjectIds.size,
                measurementCount = visible.size,
                measuredAreaSquareMeters = area
            )
        }
    }
}


internal fun dashboardAreaLabel(squareMeters: Double): String {
    val tenths = dashboardAreaTenths(squareMeters) ?: return "—"
    return "${tenths / 10},${tenths % 10} м²"
}

internal fun dashboardAreaLabel(squareMeters: Double, region: RegionalFormat, unit: String): String {
    val tenths = dashboardAreaTenths(squareMeters) ?: return "—"
    return "${region.decimal("${tenths / 10},${tenths % 10}")} $unit"
}

private fun dashboardAreaTenths(squareMeters: Double): Long? =
    if (!squareMeters.isFinite() || squareMeters < 0.0 || squareMeters > Long.MAX_VALUE / 10.0) null
    else (squareMeters * 10.0).roundToLong()
