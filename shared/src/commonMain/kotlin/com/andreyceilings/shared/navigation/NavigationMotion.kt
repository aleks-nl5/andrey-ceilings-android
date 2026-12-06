package com.andreyceilings.shared.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.dp

// Owner-approved navigation motion. Keep the system-driven predictive seek
// in NavDisplay; this duration describes the matching transition transforms.
internal const val NAVIGATION_TRANSITION_MILLIS = 300
internal val NavigationSharedAxisDistance = 24.dp

/** Signed logical-axis pixel offset, supplied by the host for RTL and pop. */
internal fun navigationSharedAxis(offset: Int): ContentTransform =
    (fadeIn(tween(NAVIGATION_TRANSITION_MILLIS)) +
        slideInHorizontally(tween(NAVIGATION_TRANSITION_MILLIS)) { offset }) togetherWith
        (fadeOut(tween(NAVIGATION_TRANSITION_MILLIS)) +
            slideOutHorizontally(tween(NAVIGATION_TRANSITION_MILLIS)) { -offset })
