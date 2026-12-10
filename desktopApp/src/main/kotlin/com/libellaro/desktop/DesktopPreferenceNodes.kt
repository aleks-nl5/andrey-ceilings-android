package com.libellaro.desktop

import java.util.prefs.Preferences

/** Persisted OS preference paths must not follow future Kotlin package moves. */
internal object DesktopPreferenceNodes {
    fun localization(root: Preferences = Preferences.userRoot()): Preferences =
        root.node("com/andreyceilings/shared/localization")

    fun desktop(root: Preferences = Preferences.userRoot()): Preferences =
        root.node("com/andreyceilings/desktop")
}
