package com.andreyceilings.shared.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.adaptive_pane_width
import com.andreyceilings.shared.resources.adaptive_resize_pane
import com.andreyceilings.shared.resources.adaptive_pane_wider
import com.andreyceilings.shared.resources.adaptive_pane_narrower
import com.andreyceilings.shared.resources.adaptive_pane_reset
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// Only new pane affordances use this token. Existing Nav3 motion remains 300ms.
// Stock Compose animation clocks honor system animation-duration scale.
const val ADAPTIVE_PANE_MOTION_MILLIS = 180
private const val PANE_KEY_STEP_DP = 24

/**
 * Place at the pane boundary, independently of either scrolling pane.
 * The grip is 64dp tall; the narrow divider keeps more width for content.
 *
 * The screen owns preview width and persists only on commit. It must keep its
 * route/editor owner outside the resize slot and guard commit/reset callbacks.
 * A cancelled gesture or changed window clears preview without persisting it.
 */
@Composable
fun AdaptivePaneResizeHandle(
    section: WorkspaceSection,
    contentWidthDp: Int,
    widthDp: Int,
    onPreviewWidth: (Int?) -> Unit,
    onCommitWidth: (Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentWidth by rememberUpdatedState(widthDp)
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val preview by rememberUpdatedState(onPreviewWidth)
    val commit by rememberUpdatedState(onCommitWidth)
    var dragging by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint by animateColorAsState(
        if (enabled && (dragging || focused || hovered)) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else .38f),
        animationSpec = tween(ADAPTIVE_PANE_MOTION_MILLIS),
    )
    val label = stringResource(Res.string.adaptive_pane_width, widthDp)
    val resizeLabel = stringResource(Res.string.adaptive_resize_pane)
    val wider = stringResource(Res.string.adaptive_pane_wider)
    val narrower = stringResource(Res.string.adaptive_pane_narrower)
    val reset = stringResource(Res.string.adaptive_pane_reset)
    fun commitWidth(next: Int?): Boolean {
        if (!enabled || next == null || next == currentWidth) return false
        commit(next)
        return true
    }
    fun step(delta: Int): Boolean = commitWidth(
        AdaptiveLayoutPolicy.paneWidth(section, contentWidthDp, currentWidth + delta)
    )
    Box(
        modifier = modifier.width(AdaptiveLayoutPolicy.PANE_DIVIDER_DP.dp).height(64.dp)
            .onGloballyPositioned { coordinates.value = it }
            .hoverable(interaction, enabled)
            .semantics {
                contentDescription = resizeLabel
                stateDescription = label
                if (enabled) customActions = listOf(
                    CustomAccessibilityAction(wider) { step(PANE_KEY_STEP_DP) },
                    CustomAccessibilityAction(narrower) { step(-PANE_KEY_STEP_DP) },
                    CustomAccessibilityAction(reset) { onReset(); true },
                )
            }
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) false
                else {
                    val delta = when (event.key) {
                        Key.DirectionLeft -> -PANE_KEY_STEP_DP
                        Key.DirectionRight -> PANE_KEY_STEP_DP
                        else -> return@onKeyEvent false
                    }
                    commitWidth(AdaptiveLayoutPolicy.resizePane(section, contentWidthDp, currentWidth, delta, rtl))
                    true
                }
            }
            .focusable(enabled)
            .pointerInput(section, contentWidthDp, rtl, enabled) {
                if (!enabled) return@pointerInput
                var startWidth = 0
                var startRootX = 0f
                var deltaPx = 0f
                fun rootX(position: Offset): Float? = coordinates.value?.takeIf { it.isAttached }?.localToRoot(position)?.x
                var nextWidth: Int? = null
                try {
                    detectHorizontalDragGestures(
                        onDragStart = { position ->
                            startWidth = currentWidth
                            startRootX = rootX(position) ?: position.x
                            deltaPx = 0f
                            nextWidth = null
                            dragging = true
                        },
                        onDragEnd = {
                            val next = nextWidth
                            if (next != null && next != startWidth) commit(next)
                            preview(null)
                            dragging = false
                        },
                        onDragCancel = {
                            preview(null)
                            dragging = false
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            // The grip moves when the preview changes. Use a fixed root-space origin.
                            deltaPx = rootX(change.position)?.let { it - startRootX } ?: (deltaPx + amount)
                            nextWidth = AdaptiveLayoutPolicy.resizePane(
                                section, contentWidthDp, startWidth,
                                (deltaPx / density).roundToInt(), rtl,
                            )
                            preview(nextWidth)
                        },
                    )
                } finally {
                    if (dragging) {
                        preview(null)
                        dragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.DragIndicator, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}
