package com.andreyceilings.shared.input

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity

internal data class MeasurementInputFocus(val imeOverride: WindowInsets?)

internal val LocalMeasurementInputFocus = compositionLocalOf<MeasurementInputFocus?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun formFieldFocusModifier(): Modifier {
    // A modal reads the insets of its own window. The override makes this policy
    // exercisable in headless scenes using the same padding as the editor.
    val motion = imeMotionInsets(LocalMeasurementInputFocus.current?.imeOverride)
    val density = LocalDensity.current
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, motion, density) {
        if (!focused) return@LaunchedEffect
        var first = true
        // The text field already relocates during layout. Make only an initial
        // custom request and one correction on arrival at the open endpoint.
        // Closing the keyboard never starts another request.
        snapshotFlow { motion.sample(density).settledOpen }.collectLatest { settled ->
            if (first || settled) {
                first = false
                withFrameNanos { }
                requester.bringIntoView()
            }
        }
    }
    return Modifier.bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
}
