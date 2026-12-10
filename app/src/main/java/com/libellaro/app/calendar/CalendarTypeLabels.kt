package com.libellaro.app.calendar

import android.content.Context
import com.libellaro.app.R
import com.libellaro.shared.calendar.CalendarWorkType

/** Resolve built-in labels using the caller's app-language context; custom names stay verbatim. */
internal fun Context.localizedCalendarTypeLabel(types: List<CalendarWorkType>, code: String): String =
    types.firstOrNull { it.code == code }?.label ?: getString(when (code) {
        "MEASURE" -> R.string.p7b_measure
        "INSTALL" -> R.string.p7b_install
        "DELIVER" -> R.string.p7b_deliver
        else -> R.string.p7b_other
    })
