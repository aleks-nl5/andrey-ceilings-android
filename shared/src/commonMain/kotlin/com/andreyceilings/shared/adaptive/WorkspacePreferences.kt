package com.andreyceilings.shared.adaptive

/**
 * Device-local UI preferences only; never business data or a navigation snapshot.
 * Persist user actions, not the clamped effective size from a window resize.
 * Calendar display mode retains its existing preference owner.
 */
data class WorkspacePreferences private constructor(
    val density: WorkspaceDensity,
    val expandedNavigation: Boolean,
    val paneWidthsDp: Map<WorkspaceSection, Int>,
    val collapsedPanes: Set<WorkspaceSection>,
) {
    fun withDensity(value: WorkspaceDensity) = copy(density = value)

    fun withExpandedNavigation(value: Boolean) = copy(expandedNavigation = value)

    fun withPaneWidth(section: WorkspaceSection, widthDp: Int): WorkspacePreferences =
        copy(paneWidthsDp = paneWidthsDp + (section to widthDp.coerceIn(
            section.minimumPaneDp, AdaptiveLayoutPolicy.MAX_PREFERRED_PANE_DP,
        )))

    fun withPaneCollapsed(section: WorkspaceSection, collapsed: Boolean): WorkspacePreferences {
        if (!section.collapsible) return this
        return copy(collapsedPanes = if (collapsed) collapsedPanes + section else collapsedPanes - section)
    }

    fun effectivePaneWidth(section: WorkspaceSection, contentWidthDp: Int): Int? =
        AdaptiveLayoutPolicy.paneWidth(section, contentWidthDp, paneWidthsDp[section], section in collapsedPanes)

    fun resetSection(section: WorkspaceSection) =
        copy(paneWidthsDp = paneWidthsDp - section, collapsedPanes = collapsedPanes - section)

    /** Stable small representation; enum names are local preference IDs, not user-visible text. */
    fun encode(): String = buildString {
        append("1;density=").append(density.name)
        append(";expanded=").append(if (expandedNavigation) "1" else "0")
        for (section in WorkspaceSection.entries) {
            paneWidthsDp[section]?.let { append(";w.").append(section.name).append('=').append(it) }
            if (section in collapsedPanes) append(";c.").append(section.name).append("=1")
        }
    }

    companion object {
        val DEFAULT = WorkspacePreferences(WorkspaceDensity.AUTO, true, emptyMap(), emptySet())

        fun decode(value: String?): WorkspacePreferences {
            if (value == null || value.length > 1024) return DEFAULT
            val tokens = value.split(';')
            if (tokens.firstOrNull() != "1") return DEFAULT
            var result = DEFAULT
            val seen = mutableSetOf<String>()
            for (token in tokens.drop(1)) {
                val parts = token.split('=', limit = 2)
                if (parts.size != 2 || !seen.add(parts[0])) continue
                val (key, raw) = parts
                when (key) {
                    "density" -> WorkspaceDensity.entries.firstOrNull { it.name == raw }?.let {
                        result = result.withDensity(it)
                    }
                    "expanded" -> when (raw) {
                        "1" -> result = result.withExpandedNavigation(true)
                        "0" -> result = result.withExpandedNavigation(false)
                    }
                    else -> {
                        val section = WorkspaceSection.entries.firstOrNull {
                            key == "w.${it.name}" || key == "c.${it.name}"
                        } ?: continue
                        if (key.startsWith("w.")) {
                            val width = raw.toIntOrNull() ?: continue
                            if (width in section.minimumPaneDp..AdaptiveLayoutPolicy.MAX_PREFERRED_PANE_DP) {
                                result = result.withPaneWidth(section, width)
                            }
                        } else if (raw == "1") {
                            result = result.withPaneCollapsed(section, true)
                        }
                    }
                }
            }
            return result
        }
    }
}
