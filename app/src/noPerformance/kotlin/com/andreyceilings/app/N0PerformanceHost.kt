package com.andreyceilings.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable

// Normal builds contain no metrics collector and no overlay.
@Composable
internal fun N0PerformanceHost(activity: ComponentActivity, content: @Composable () -> Unit) {
    content()
}
