package com.andreyceilings.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.NAVIGATION_TRANSITION_MILLIS
import kotlin.math.roundToInt

private data class SectionLayer(val section: AppRoute, val layer: GraphicsLayer)

@Composable
internal fun rememberPeerSectionMotion(session: Any): PeerSectionMotion = key(session) {
    val first = rememberGraphicsLayer()
    val second = rememberGraphicsLayer()
    remember(first, second) { PeerSectionMotion(first, second) }
}

/**
 * Draw a crossfade between two opaque section bodies. Only the current body is composed.
 * The old body is a hardware display list with no input, effects or window ownership.
 * Ordinary layout, scroll/state saving and the chrome above this modifier stay live.
 */
internal class PeerSectionMotion(private val first: GraphicsLayer, private val second: GraphicsLayer) {
    private var lastDrawn: SectionLayer? = null
    // Sampled synchronously when leaving Settings, so a partially blended frame
    // cannot become the source of the existing legacy predictive Back preview.
    var drewOutgoingBody = false
        private set

    @Composable
    fun bodyModifier(section: AppRoute?): Modifier {
        val outgoing = remember(this, section) {
            lastDrawn?.takeIf { section != null && it.section != section }
        }
        if (section == null) {
            SideEffect {
                lastDrawn = null
                drewOutgoingBody = false
                first.clearSection()
                second.clearSection()
            }
            return Modifier
        }
        val liveLayer = if (outgoing?.layer === first) second else first
        val outgoingAlpha = remember(this, section) { Animatable(if (outgoing == null) 0f else 1f) }
        LaunchedEffect(outgoingAlpha, outgoing) {
            if (outgoing != null) {
                outgoingAlpha.animateTo(0f, tween(NAVIGATION_TRANSITION_MILLIS))
                outgoing.layer.clearSection()
            }
        }
        val background = MaterialTheme.colorScheme.background
        return Modifier.drawWithContent {
            drewOutgoingBody = false
            if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                lastDrawn = null
                drawContent()
            } else {
                liveLayer.alpha = 1f
                liveLayer.record {
                    drawRect(background)
                    this@drawWithContent.drawContent()
                }
                drawLayer(liveLayer)
                lastDrawn = SectionLayer(section, liveLayer)
                val retiringLayer = outgoing?.layer
                val viewport = IntSize(size.width.roundToInt(), size.height.roundToInt())
                if (retiringLayer != null && retiringLayer.size == viewport && outgoingAlpha.value > 0f) {
                    retiringLayer.alpha = outgoingAlpha.value
                    drawLayer(retiringLayer)
                    drewOutgoingBody = true
                }
            }
        }
    }
}

private fun GraphicsLayer.clearSection() {
    if (size != IntSize.Zero) record(Density(1f), LayoutDirection.Ltr, IntSize.Zero) {}
}
