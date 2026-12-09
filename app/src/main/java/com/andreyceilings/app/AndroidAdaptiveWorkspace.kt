package com.andreyceilings.app

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.WorkspacePreferences
import kotlin.math.floor

internal data class AdaptiveWindow(val widthDp: Int, val heightDp: Int) {
    val supportsExpandedNavigation: Boolean
        get() = widthDp >= AdaptiveLayoutPolicy.EXPANDED_WIDTH_DP &&
            heightDp >= AdaptiveLayoutPolicy.MIN_SIDE_NAV_HEIGHT_DP

    fun navigation(expandedPreferred: Boolean) =
        AdaptiveLayoutPolicy.navigation(widthDp, heightDp, expandedPreferred)
}

/**
 * API 30+ current window bounds include system decorations. Subtract stable
 * system/cutout insets, never the temporary keyboard. Configuration is the
 * resize invalidation signal; do not key a navigation/editor session to it.
 */
@Composable
internal fun rememberAdaptiveWindow(
    activity: Activity?,
    configuration: Configuration,
    density: Density,
): AdaptiveWindow = remember(activity, configuration.screenWidthDp, configuration.screenHeightDp,
    configuration.orientation, density.density) {
    val metrics = activity?.windowManager?.currentWindowMetrics
    if (metrics == null) AdaptiveWindow(0, 0)
    else {
        val stable = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        val width = (metrics.bounds.width() - stable.left - stable.right).coerceAtLeast(0)
        val height = (metrics.bounds.height() - stable.top - stable.bottom).coerceAtLeast(0)
        AdaptiveWindow(floor(width / density.density).toInt(), floor(height / density.density).toInt())
    }
}

/** UI-only preferences; no database lifecycle, import/restore or cloud ownership. */
internal class AndroidWorkspacePreferences(context: Context) {
    private val storage = context.getSharedPreferences("workspace_preferences", Context.MODE_PRIVATE)
    var value by mutableStateOf(WorkspacePreferences.decode(storage.getString("layout_v1", null)))
        private set

    fun update(transform: (WorkspacePreferences) -> WorkspacePreferences) {
        val next = transform(value)
        if (next == value) return
        value = next
        storage.edit().putString("layout_v1", next.encode()).apply()
    }
}

@Composable
internal fun rememberAndroidWorkspacePreferences(): AndroidWorkspacePreferences {
    val context = LocalContext.current.applicationContext
    return remember(context) { AndroidWorkspacePreferences(context) }
}
