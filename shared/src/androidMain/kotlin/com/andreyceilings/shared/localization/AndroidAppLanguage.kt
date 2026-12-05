package com.andreyceilings.shared.localization

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.text.DateFormat
import java.text.DateFormatSymbols
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration

class AndroidAppLanguageStorage(private val preferences: SharedPreferences) : AppLanguageStorage {
    override fun read(): String? = preferences.all[APP_LANGUAGE_KEY] as? String

    override fun write(value: String) {
        preferences.edit().putString(APP_LANGUAGE_KEY, value).apply()
    }

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    )
}

@Composable
fun AndroidAppLanguageResources(state: AppLanguageState, content: @Composable () -> Unit) {
    val locales = LocalConfiguration.current.locales
    val context = LocalContext.current.applicationContext
    val region = remember(context) {
        val preferences = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        AppRegionState({ preferences.all[APP_REGION_KEY] as? String }) {
            preferences.edit().putString(APP_REGION_KEY, it).apply()
        }
    }
    val tag = locales[0]?.toLanguageTag()
    AppLanguageResources(state.preference, tag) {
        AppRegionFormats(region, context.systemRegionalFormat(locales[0]), content)
    }
}

/** Resolve at the point of use, including background components started in a fresh process. */
fun Context.appLanguageContext(): Context {
    val preference = AppLanguagePreference.fromStoredValue(AndroidAppLanguageStorage(this).read())
    val systemLanguage = Resources.getSystem().configuration.locales[0]?.toLanguageTag()
    return appLanguageContext(preference.effectiveLanguage(systemLanguage))
}

@Composable
fun localizedAndroidContext(): Context {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val language = LocalEffectiveAppLanguage.current
    return remember(context, configuration, language) { context.appLanguageContext(language) }
}

private fun Context.appLanguageContext(language: AppLanguage): Context {
    val config = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) }
    return createConfigurationContext(config)
}

private fun Context.systemRegionalFormat(locale: Locale?): RegionalFormat {
    val selected = locale ?: Locale.getDefault(Locale.Category.FORMAT)
    val periods = DateFormatSymbols.getInstance(selected).amPmStrings
    return RegionalFormat.system(
        DecimalFormatSymbols.getInstance(selected).decimalSeparator,
        (DateFormat.getDateInstance(DateFormat.SHORT, selected) as? SimpleDateFormat)?.toPattern().orEmpty(),
        (NumberFormat.getCurrencyInstance(selected) as? DecimalFormat)?.toPattern().orEmpty(),
        !android.text.format.DateFormat.is24HourFormat(this),
        periods[0], periods[1],
    )
}

fun Context.appRegionalFormat(): RegionalFormat {
    val preferences = applicationContext.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    val selected = AppRegion.fromStoredValue(preferences.all[APP_REGION_KEY] as? String)
    return selected.tag?.let(RegionalFormat::forTag)
        ?: systemRegionalFormat(Resources.getSystem().configuration.locales[0])
}
