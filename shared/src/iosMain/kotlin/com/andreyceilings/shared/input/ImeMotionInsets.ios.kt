package com.andreyceilings.shared.input

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable

@Composable
internal actual fun platformImeMotion(current: WindowInsets): ImeMotionInsets =
    ImeMotionInsets(current, current, current)
