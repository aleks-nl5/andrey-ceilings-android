package com.andreyceilings.shared.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Indeterminate read progress, using the active app palette like backup/restore. */
@Composable
fun CeilingsLoadingBar(modifier: Modifier = Modifier, verticalPadding: Dp = 6.dp) {
    LinearProgressIndicator(
        modifier = modifier.fillMaxWidth().padding(vertical = verticalPadding).height(3.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}
