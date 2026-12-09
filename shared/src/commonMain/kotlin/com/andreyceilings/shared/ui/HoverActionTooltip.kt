package com.andreyceilings.shared.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/** Hover-only hint: Material tooltip's touch long press must not steal quick-create
 * or pane drag. The actual action retains its existing touch and focus semantics. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HoverActionTooltip(
    label: String,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val state = rememberTooltipState(isPersistent = true)
    LaunchedEffect(hovered, enabled) {
        if (hovered && enabled) {
            delay(450)
            try { state.show() } finally { state.dismiss() }
        } else state.dismiss()
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = state, enableUserInput = false,
    ) {
        Box(Modifier.hoverable(interaction, enabled)) { content() }
    }
}
