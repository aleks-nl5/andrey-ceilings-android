package com.andreyceilings.shared.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeDefaults
import com.andreyceilings.shared.theme.CeilingsEdgeGradient

private enum class WorkspaceSlot { Insets, Header, Drawing, TopFade, Overlay, BottomFade }

/**
 * CMP foundation for a persistent drawing surface with pinned controls and a temporary overlay.
 * The host supplies safe padding once. Only the remaining IME inset is applied to the workspace.
 * The measured header is available to content in both modes. The drawing stays in the same slot.
 */
@Composable
internal fun CeilingsWorkspaceScaffold(
    safePadding: PaddingValues,
    keyboard: WindowInsets,
    fullscreen: Boolean,
    clipOverlay: Boolean = false,
    header: @Composable BoxWithConstraintsScope.() -> Unit,
    overlay: @Composable BoxWithConstraintsScope.(Dp) -> Unit,
    content: @Composable BoxWithConstraintsScope.(Dp) -> Unit
) {
    val topInset = safePadding.calculateTopPadding()
    val layoutDirection = LocalLayoutDirection.current
    val drawPadding = PaddingValues(
        start = safePadding.calculateStartPadding(layoutDirection),
        end = safePadding.calculateEndPadding(layoutDirection),
        bottom = if (fullscreen) 0.dp else safePadding.calculateBottomPadding()
    )
    // Fullscreen drawing continues under the transparent Android navigation bar,
    // just as it already does behind the status bar. The editor passes the safe
    // bottom inset to MeasurementDrawing.viewportPadding so geometry fit and
    // pointer hit-testing remain ABOVE the system buttons.
    // The canvas must reach the physical top edge, behind the transparent system bar.
    // Only foreground controls are kept inside the host's safe system-bar padding.
    val drawingWorkspace = Modifier.fillMaxSize().padding(drawPadding)
        .consumeWindowInsets(drawPadding).windowInsetsPadding(keyboard)
    val safeInsets = Modifier.padding(safePadding)
        .consumeWindowInsets(safePadding).windowInsetsPadding(keyboard)
    CeilingsScreenSurface {
        SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            // Measure the actual safe-area wrapper and header in this pass.
            // Their difference supplies the header height before either
            // dependent slot lays out, including the first frame with an IME.
            val insets = subcompose(WorkspaceSlot.Insets) { Spacer(safeInsets) }
                .single().measure(loose)
            val measuredHeader = subcompose(WorkspaceSlot.Header) {
                BoxWithConstraints(Modifier.fillMaxWidth().then(safeInsets)) { header() }
            }.single().measure(loose)
            val headerHeight = maxOf(
                CeilingsFabProfile.COMPACT.touchSize,
                (measuredHeader.height - insets.height).coerceAtLeast(0).toDp(),
            )
            val drawing = subcompose(WorkspaceSlot.Drawing) {
                BoxWithConstraints(drawingWorkspace) { content(headerHeight + topInset) }
            }.single().measure(constraints)
            val topFade = subcompose(WorkspaceSlot.TopFade) {
                CeilingsEdgeGradient(
                    CeilingsEdge.TOP,
                    Modifier.fillMaxWidth().height(topInset + headerHeight + CeilingsEdgeDefaults.FadeHeight)
                        .testTag(if (fullscreen) "ceilings-workspace-fullscreen-gradient" else "ceilings-workspace-normal-gradient")
                )
            }.single().measure(loose)
            val controls = subcompose(WorkspaceSlot.Overlay) {
                BoxWithConstraints(Modifier.fillMaxSize().then(safeInsets)
                    .then(if (clipOverlay) Modifier.clipToBounds() else Modifier)) { overlay(headerHeight) }
            }.single().measure(constraints)
            val bottomFade = subcompose(WorkspaceSlot.BottomFade) {
                CeilingsEdgeGradient(
                    CeilingsEdge.BOTTOM,
                    Modifier.fillMaxWidth().height(safePadding.calculateBottomPadding() + CeilingsEdgeDefaults.FadeHeight)
                        .testTag("ceilings-workspace-bottom-gradient")
                )
            }.single().measure(loose)
            layout(drawing.width, drawing.height) {
                drawing.place(0, 0)
                topFade.place(0, 0)
                measuredHeader.place(0, 0)
                controls.place(0, 0)
                bottomFade.place(0, drawing.height - bottomFade.height)
            }
        }
    }
}
