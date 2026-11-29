package com.andreyceilings.shared.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.p8a_back
import org.jetbrains.compose.resources.stringResource

/**
 * The original header arrow stays in its existing slot. Like the project-details
 * action, only the circle and shadow fade in as content leaves the top.
 * A single action stays clickable throughout; no second bottom button.
 */
@Composable
internal fun CeilingsHeaderBackAction(
    scrolled: Boolean,
    blocked: Boolean,
    onBack: () -> Unit,
    actionModifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 190),
    )
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.4f
    val restingTint = LocalContentColor.current
    // Preserve the original 48dp title slot while allowing the accepted
    // 56dp compact FAB drawing area (including its shadow) to remain centered.
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        CeilingsFab(
            onClick = onBack,
            actionLabel = stringResource(Res.string.p8a_back),
            modifier = Modifier.requiredSize(CeilingsFabProfile.COMPACT.drawSize),
            actionModifier = actionModifier,
            profile = CeilingsFabProfile.COMPACT,
            progress = progress,
            enabled = !blocked,
            containerColor = if (dark) scheme.surfaceContainerHigh else Color.White,
            outlineAlpha = ceilingsFloatingOutlineAlpha(dark),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = lerp(restingTint, scheme.onSurface, progress))
        }
    }
}
