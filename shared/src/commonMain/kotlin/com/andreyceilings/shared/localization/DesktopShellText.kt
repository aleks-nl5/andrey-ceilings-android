package com.andreyceilings.shared.localization

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

data class DesktopShellText(
    val externalFailed: String,
    val externalPhoneRequired: String,
    val priceList: String,
    val unlockHelp: String,
    val driverUnavailable: String,
    val password: String,
    val unlockFailed: String,
    val unlocking: String,
    val unlock: String,
)

@Composable
fun desktopWindowTitle(): String = stringResource(Res.string.desktop_window_title)

@Composable
fun desktopShellText(): DesktopShellText = DesktopShellText(
    stringResource(Res.string.desktop_external_failed),
    stringResource(Res.string.oc_messenger_international_number),
    stringResource(Res.string.p8a_price_title),
    stringResource(Res.string.desktop_unlock_help),
    stringResource(Res.string.desktop_driver_unavailable),
    stringResource(Res.string.desktop_password),
    stringResource(Res.string.desktop_unlock_failed),
    stringResource(Res.string.desktop_unlocking),
    stringResource(Res.string.desktop_unlock),
)

@Composable
fun DesktopAppearanceDialog(onClose: () -> Unit) {
    AlertDialog(
        title = { Text(stringResource(Res.string.p6c_appearance)) },
        text = { AppRegionSetting() },
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.oc_close)) } },
    )
}
