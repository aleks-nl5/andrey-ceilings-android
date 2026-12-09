package com.andreyceilings.shared.adaptive

/**
 * Presentation only. Dimensions are usable window bounds in dp, excluding stable
 * system/cutout insets but not the temporary IME. No device or input-type guesses.
 * The host must measure the actual window; nested layouts use their own content width.
 */
enum class AdaptiveNavigation(val widthDp: Int) {
    BOTTOM(0), RAIL(80), EXPANDED(224)
}

enum class WorkspaceDensity { AUTO, COMFORTABLE, COMPACT }

enum class PaneSide { START, END }

/** The controlled pane is the one the user can resize; the other pane fills the remainder. */
enum class WorkspaceSection(
    val controlledSide: PaneSide,
    val minimumPaneDp: Int,
    val minimumOtherDp: Int,
    val defaultPaneDp: Int,
    val collapsible: Boolean = false,
) {
    OBJECTS(PaneSide.START, 280, 360, 320),
    SETTINGS(PaneSide.START, 240, 360, 280),
    PRICE(PaneSide.START, 240, 360, 280),
    CALENDAR(PaneSide.END, 280, 360, 320, collapsible = true),
    CALCULATOR(PaneSide.START, 320, 320, 360),
    CEILING_EDITOR(PaneSide.END, 280, 360, 320, collapsible = true),
}

object AdaptiveLayoutPolicy {
    const val MEDIUM_WIDTH_DP = 600
    const val EXPANDED_WIDTH_DP = 840
    const val MIN_SIDE_NAV_HEIGHT_DP = 480
    const val PANE_DIVIDER_DP = 16
    const val MAX_PREFERRED_PANE_DP = 4096
    const val MIN_TOUCH_TARGET_DP = 48

    fun navigation(
        usableWidthDp: Int,
        usableHeightDp: Int,
        expandedPreferred: Boolean = true,
    ): AdaptiveNavigation = when {
        usableHeightDp < MIN_SIDE_NAV_HEIGHT_DP || usableWidthDp < MEDIUM_WIDTH_DP ->
            AdaptiveNavigation.BOTTOM
        usableWidthDp >= EXPANDED_WIDTH_DP && expandedPreferred ->
            AdaptiveNavigation.EXPANDED
        else -> AdaptiveNavigation.RAIL
    }

    /** Null means sequential/single-pane presentation, never a new route or editor session. */
    fun paneWidth(
        section: WorkspaceSection,
        contentWidthDp: Int,
        preferredWidthDp: Int? = null,
        collapsed: Boolean = false,
    ): Int? {
        if (collapsed && section.collapsible) return null
        // Check before subtraction (unmeasured/invalid bounds must fail to single pane).
        val minimumTotal = section.minimumPaneDp + section.minimumOtherDp + PANE_DIVIDER_DP
        if (contentWidthDp < minimumTotal) return null
        val available = contentWidthDp - section.minimumOtherDp - PANE_DIVIDER_DP
        return (preferredWidthDp ?: section.defaultPaneDp)
            .coerceIn(section.minimumPaneDp, available)
    }
}
