package com.andreyceilings.shared.localization

import androidx.compose.runtime.Composable
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.settings.SettingsChoiceField
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppRegionSetting() {
    val state = LocalAppRegionState.current ?: return
    SettingsChoiceField(state.preference, AppRegion.entries, Res.string.region_format, label = {
        stringResource(when (it) {
            AppRegion.SYSTEM -> Res.string.language_system
            AppRegion.UA -> Res.string.region_ua
            AppRegion.UK -> Res.string.region_uk
            AppRegion.US -> Res.string.region_us
            AppRegion.SE -> Res.string.region_se
            AppRegion.PL -> Res.string.region_pl
            AppRegion.DE -> Res.string.region_de
        })
    }, onChange = state::select)
}
