package com.andreyceilings.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.p7b_integration_attention
import com.andreyceilings.shared.theme.ceilingsStatusColors
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntegrationWarningDot(modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.p7b_integration_attention)
    val color = ceilingsStatusColors(MaterialTheme.colorScheme.surface.luminance() < 0.5f).warning
    Box(modifier.size(9.dp).background(color, CircleShape).semantics { contentDescription = label })
}
