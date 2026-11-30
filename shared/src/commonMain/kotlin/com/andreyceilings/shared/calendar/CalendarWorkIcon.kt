package com.andreyceilings.shared.calendar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.StringResource

internal enum class CalendarWorkIcon(val code: String, val label: StringResource, val vector: () -> ImageVector) {
    MEASURE("measure", Res.string.work_measure, { Icons.Default.SquareFoot }),
    INSTALL("install", Res.string.work_install, { Icons.Default.Handyman }),
    DELIVER("deliver", Res.string.work_delivery, { Icons.Default.LocalShipping }),
    OTHER("other", Res.string.work_other, { Icons.Default.Event }),
    WRENCH("wrench", Res.string.work_icon_wrench, { Icons.Default.Build }),
    SETTINGS("settings", Res.string.work_icon_settings, { Icons.Default.Settings }),
    ZAP("zap", Res.string.work_icon_zap, { Icons.Default.Bolt }),
    LIGHTBULB("lightbulb", Res.string.work_icon_lightbulb, { Icons.Default.Lightbulb }),
    PAINT_ROLLER("paint_roller", Res.string.work_icon_paint_roller, { Icons.Default.FormatPaint }),
    PACKAGE("package", Res.string.work_icon_package, { Icons.Default.Inventory2 }),
    SHOPPING_CART("shopping_cart", Res.string.work_icon_shopping_cart, { Icons.Default.ShoppingCart }),
    USERS("users", Res.string.work_icon_users, { Icons.Default.Group }),
    CLIPBOARD_CHECK("clipboard_check", Res.string.work_icon_clipboard_check, { Icons.Default.AssignmentTurnedIn }),
    FILE_TEXT("file_text", Res.string.work_icon_file_text, { Icons.Default.Description }),
    WALLET("wallet", Res.string.work_icon_wallet, { Icons.Default.AccountBalanceWallet });

    companion object {
        private val byCode = entries.associateBy { it.code }

        fun find(code: String?): CalendarWorkIcon? = byCode[code]
    }
}
