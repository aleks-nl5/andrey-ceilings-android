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

/** Only spacing changes; typography and minimum touch areas remain unchanged. */
enum class WorkspaceSpacing(val gapDp: Int, val cardPaddingDp: Int, val rowVerticalPaddingDp: Int) {
    COMFORTABLE(12, 14, 10),
    COMPACT(8, 10, 8),
}

enum class PaneSide { START, END }

/** The controlled pane is the one the user can resize; the other pane fills the remainder. */
enum class WorkspaceSection(
    val controlledSide: PaneSide,
    val minimumPaneDp: Int,
    val minimumOtherDp: Int,
    val defaultPaneDp: Int,
    val collapsible: Boolean = false,
) {
    OBJECTS(PaneSide.START, 280, 360, 427),
    SETTINGS(PaneSide.START, 240, 360, 280),
    PRICE(PaneSide.START, 240, 360, 280),
    CALENDAR(PaneSide.END, 280, 360, 400, collapsible = true),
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

    fun spacing(
        preference: WorkspaceDensity,
        usableWidthDp: Int,
        fontScale: Float,
        hardwareKeyboard: Boolean,
    ): WorkspaceSpacing = when (preference) {
        WorkspaceDensity.COMFORTABLE -> WorkspaceSpacing.COMFORTABLE
        WorkspaceDensity.COMPACT -> WorkspaceSpacing.COMPACT
        WorkspaceDensity.AUTO -> if (usableWidthDp >= EXPANDED_WIDTH_DP &&
            hardwareKeyboard && fontScale in 1f..1.15f
        ) WorkspaceSpacing.COMPACT else WorkspaceSpacing.COMFORTABLE
    }

    /** Physical rightward drag grows a start pane in LTR and an end pane in RTL. */
    fun resizePane(
        section: WorkspaceSection,
        contentWidthDp: Int,
        startWidthDp: Int,
        physicalDeltaDp: Int,
        rtl: Boolean,
    ): Int? {
        val sign = if ((section.controlledSide == PaneSide.START) != rtl) 1L else -1L
        val desired = (startWidthDp.toLong() + sign * physicalDeltaDp)
            .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        return paneWidth(section, contentWidthDp, desired)
    }

    /** Explicit fullscreen and expanded quote views keep their existing presentation. */
    fun editorSidePaneEligible(contentWidthDp: Int, stableHeightAllowed: Boolean,
        fullscreen: Boolean, expandedQuote: Boolean): Boolean =
        stableHeightAllowed && !fullscreen && !expandedQuote &&
            paneWidth(WorkspaceSection.CEILING_EDITOR, contentWidthDp) != null

    /** A required editor temporarily overrides collapse without rewriting the preference. */
    fun editorSidePaneVisible(eligible: Boolean, collapsed: Boolean, panelRequired: Boolean): Boolean =
        eligible && (!collapsed || panelRequired)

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
