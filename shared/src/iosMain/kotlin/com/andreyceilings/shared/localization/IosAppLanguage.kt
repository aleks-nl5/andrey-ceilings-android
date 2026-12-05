package com.andreyceilings.shared.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import platform.Foundation.NSCurrentLocaleDidChangeNotification
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages
import platform.Foundation.currentLocale
import platform.UIKit.UIApplicationDidBecomeActiveNotification

class IosAppLanguageStorage(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults
) : AppLanguageStorage {
    override fun read(): String? = defaults.stringForKey(APP_LANGUAGE_KEY)

    override fun write(value: String) {
        defaults.setObject(value, forKey = APP_LANGUAGE_KEY)
    }
}

@Composable
fun IosAppLanguageResources(state: AppLanguageState, content: @Composable () -> Unit) {
    var tag by remember { mutableStateOf(NSLocale.preferredLanguages.firstOrNull() as? String) }
    var systemFormat by remember { mutableStateOf(iosSystemRegionalFormat()) }
    val region = remember {
        val defaults = NSUserDefaults.standardUserDefaults
        AppRegionState({ defaults.stringForKey(APP_REGION_KEY) }) { defaults.setObject(it, forKey = APP_REGION_KEY) }
    }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val observers = listOf(NSCurrentLocaleDidChangeNotification, UIApplicationDidBecomeActiveNotification).map { name ->
            center.addObserverForName(name, null, NSOperationQueue.mainQueue) {
                tag = NSLocale.preferredLanguages.firstOrNull() as? String
                systemFormat = iosSystemRegionalFormat()
            }
        }
        onDispose { observers.forEach { center.removeObserver(it) } }
    }
    AppLanguageResources(state.preference, tag) { AppRegionFormats(region, systemFormat, content) }
}

private fun iosSystemRegionalFormat(): RegionalFormat {
    val current = NSLocale.currentLocale
    val date = NSDateFormatter().apply {
        locale = current
        dateStyle = NSDateFormatterShortStyle
    }
    val time = NSDateFormatter().apply {
        locale = current
        timeStyle = NSDateFormatterShortStyle
    }
    val currency = NSNumberFormatter().apply {
        locale = current
        numberStyle = NSNumberFormatterCurrencyStyle
    }
    return RegionalFormat.system(
        currency.decimalSeparator?.firstOrNull() ?: ',',
        date.dateFormat.orEmpty(),
        currency.positiveFormat.orEmpty(),
        time.dateFormat.orEmpty().contains('a'),
        time.AMSymbol.orEmpty(),
        time.PMSymbol.orEmpty(),
    )
}
