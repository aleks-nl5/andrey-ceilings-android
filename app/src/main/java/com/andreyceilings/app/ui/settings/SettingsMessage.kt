package com.andreyceilings.app.ui.settings

import android.content.Context
import androidx.annotation.StringRes

/** Keep operation results independent of the language in use when the operation ran. */
internal class SettingsMessage private constructor(private val render: (Context) -> String) {
    constructor(@StringRes resource: Int, vararg arguments: Any) : this({ context ->
        val localized = arguments.map { if (it is SettingsMessage) it.text(context) else it }
        context.getString(resource, *localized.toTypedArray())
    })

    fun text(context: Context): String = render(context)

    companion object {
        fun join(messages: List<SettingsMessage>, separator: String): SettingsMessage =
            SettingsMessage { context -> messages.joinToString(separator) { it.text(context) } }
    }
}
