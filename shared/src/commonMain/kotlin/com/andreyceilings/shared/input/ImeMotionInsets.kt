package com.andreyceilings.shared.input

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/** Read in the owning window. Android endpoints are unavailable on other targets. */
internal data class ImeMotionInsets(
    val current: WindowInsets,
    val source: WindowInsets,
    val target: WindowInsets,
) {
    fun sample(density: Density): ImeMotionSample = ImeMotionSample(
        current.getBottom(density), source.getBottom(density), target.getBottom(density))
}

internal data class ImeMotionSample(val current: Int, val source: Int, val target: Int) {
    val engaged: Boolean get() = maxOf(current, source, target) > 0
    val settledOpen: Boolean get() = current > 0 && current == target
    // A nonzero-to-nonzero change is a keyboard resize, not a show/hide.
    val openFraction: Float get() {
        val maximum = maxOf(current, source, target)
        return when {
            maximum <= 0 -> 0f
            current <= 0 -> 0f
            source > 0 && target > 0 -> 1f
            else -> (current.toFloat() / maximum).coerceIn(0f, 1f)
        }
    }

    /** Recover the viewport endpoints after the safe bottom is consumed once. */
    fun availableHeights(available: Dp, safeBottom: Dp, density: Density): Pair<Dp, Dp> =
        with(density) {
            val currentOcclusion = (current.toDp() - safeBottom).coerceAtLeast(Dp(0f))
            val fullOcclusion = (maxOf(current, source, target).toDp() - safeBottom).coerceAtLeast(Dp(0f))
            val hidden = available + currentOcclusion
            hidden to (hidden - fullOcclusion).coerceAtLeast(Dp(0f))
        }

    fun layoutFraction(safeBottom: Dp, density: Density): Float = with(density) {
        val safe = safeBottom.toPx()
        val maximum = maxOf(current, source, target) - safe
        if (maximum <= 0f || source > 0 && target > 0) openFraction
        else ((current - safe) / maximum).coerceIn(0f, 1f)
    }
}

internal fun imeLerp(hidden: Dp, shown: Dp, fraction: Float): Dp =
    hidden + (shown - hidden) * fraction.coerceIn(0f, 1f)

@Composable
internal expect fun platformImeMotion(current: WindowInsets): ImeMotionInsets

@Composable
internal fun imeMotionInsets(override: WindowInsets? = null): ImeMotionInsets =
    if (override != null) ImeMotionInsets(override, override, override)
    else platformImeMotion(WindowInsets.ime)
