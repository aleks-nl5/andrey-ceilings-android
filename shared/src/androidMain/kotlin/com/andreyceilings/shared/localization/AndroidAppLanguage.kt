package com.andreyceilings.shared.localization

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale
import androidx.compose.runtime.Composable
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
    AppLanguageResources(state.preference, locales[0]?.toLanguageTag(), content)
}

/** Resolve at the point of use, including background components started in a fresh process. */
fun Context.appLanguageContext(): Context {
    val preference = AppLanguagePreference.fromStoredValue(AndroidAppLanguageStorage(this).read())
    val systemLanguage = Resources.getSystem().configuration.locales[0]?.toLanguageTag()
    val language = preference.effectiveLanguage(systemLanguage)
    val config = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) }
    return createConfigurationContext(config)
}
