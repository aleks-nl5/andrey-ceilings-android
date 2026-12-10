package com.andreyceilings.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.calculator.QuickCalculatorScreen
import com.andreyceilings.shared.calculator.QuickCalculatorStore
import com.andreyceilings.shared.calculator.QuickCalculatorSession

@Composable
internal fun QuickCalculatorHost(
    store: QuickCalculatorStore?,
    precision: MeasurementPrecision,
    padding: PaddingValues,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    headerVisibleFraction: Float = 0f,
    onResetScroll: () -> Unit = {},
    session: QuickCalculatorSession? = null,
    foreground: Boolean = true,
    ownsEntry: () -> Boolean = { true },
    onPaneWidthChange: ((Int?) -> Unit)? = null,
) {
    val context = LocalContext.current
    QuickCalculatorScreen(store, precision, padding, darkTheme, modifier,
        headerVisibleFraction = headerVisibleFraction,
        onResetScroll = onResetScroll,
        session = session,
        foreground = foreground,
        ownsEntry = ownsEntry,
        onPaneWidthChange = onPaneWidthChange,
        backHandler = { enabled, close -> BackHandler(enabled, close) },
        shareText = { text ->
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            runCatching {
                if (intent.resolveActivity(context.packageManager) == null) false
                else {
                    context.startActivity(Intent.createChooser(intent, null))
                    true
                }
            }.getOrDefault(false)
        },
        copyText = { text ->
            runCatching {
                checkNotNull(context.getSystemService(ClipboardManager::class.java))
                    .setPrimaryClip(ClipData.newPlainText(null, text))
            }.isSuccess
        })
}
