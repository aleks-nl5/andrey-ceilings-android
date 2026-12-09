package com.andreyceilings.shared.input

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.runtime.Composable

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun platformImeMotion(current: WindowInsets): ImeMotionInsets =
    ImeMotionInsets(current, WindowInsets.imeAnimationSource, WindowInsets.imeAnimationTarget)
