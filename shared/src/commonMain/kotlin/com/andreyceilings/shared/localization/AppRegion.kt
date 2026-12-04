package com.andreyceilings.shared.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

enum class AppRegion(val tag: String?) {
    SYSTEM(null), UA("uk-UA"), UK("en-GB"), US("en-US"), SE("sv-SE"), PL("pl-PL"), DE("de-DE");

    companion object {
        fun fromStoredValue(value: String?): AppRegion = entries.firstOrNull { it.tag == value } ?: SYSTEM
    }
}

class AppRegionState(read: () -> String?, private val write: (String) -> Unit) {
    var preference by mutableStateOf(AppRegion.fromStoredValue(read()))
        private set

    fun select(value: AppRegion) {
        if (preference == value) return
        write(value.tag ?: "system")
        preference = value
    }
}

const val APP_REGION_KEY = "app_format_region"

enum class RegionalDateOrder { DAY_FIRST, MONTH_FIRST, YEAR_FIRST }

data class RegionalFormat(
    val decimalSeparator: Char = ',',
    val currencyBeforeAmount: Boolean = false,
    val dateOrder: RegionalDateOrder = RegionalDateOrder.DAY_FIRST,
    val dateSeparator: Char = '.',
    val twelveHourClock: Boolean = false,
    val padDayAndMonth: Boolean = true,
    val am: String = "AM",
    val pm: String = "PM",
) {
    /** Replace a decimal mark on a validated display value without changing the editable model. */
    fun decimal(value: String): String =
        if (plainDecimal.matches(value)) value.replace('.', decimalSeparator).replace(',', decimalSeparator) else value

    fun monthYear(value: LocalDate): String {
        val month = datePart(value.month.ordinal + 1)
        val year = value.year.toString().padStart(4, '0')
        return if (dateOrder == RegionalDateOrder.YEAR_FIRST) "$year$dateSeparator$month"
            else "$month$dateSeparator$year"
    }

    fun dayMonth(value: LocalDate): String {
        val day = datePart(value.day)
        val month = datePart(value.month.ordinal + 1)
        return if (dateOrder == RegionalDateOrder.DAY_FIRST) "$day$dateSeparator$month"
            else "$month$dateSeparator$day"
    }

    /** At a day boundary the caller supplies the localized next-day label for a 12-hour clock. */
    fun endOfDay(nextDay: (String) -> String): String =
        if (twelveHourClock) nextDay(time(LocalTime(0, 0))) else "24:00"

    private fun datePart(number: Int): String =
        if (padDayAndMonth) number.toString().padStart(2, '0') else number.toString()

    fun date(value: LocalDate): String {
        val day = datePart(value.day)
        val month = datePart(value.month.ordinal + 1)
        val year = value.year.toString().padStart(4, '0')
        return when (dateOrder) {
            RegionalDateOrder.DAY_FIRST -> listOf(day, month, year)
            RegionalDateOrder.MONTH_FIRST -> listOf(month, day, year)
            RegionalDateOrder.YEAR_FIRST -> listOf(year, month, day)
        }.joinToString(dateSeparator.toString())
    }

    fun time(value: LocalTime): String {
        val minute = value.minute.toString().padStart(2, '0')
        if (!twelveHourClock) return "${value.hour.toString().padStart(2, '0')}:$minute"
        val hour = (value.hour + 11) % 12 + 1
        val period = if (value.hour < 12) am else pm
        return "$hour:$minute $period"
    }

    fun timeRange(start: LocalDateTime, end: LocalDateTime): String {
        val range = "${time(start.time)}–${time(end.time)}"
        return if (start.date == end.date) range else "$range · ${date(end.date)}"
    }

    companion object {
        private val plainDecimal = Regex("[+−-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

        /** The OS locale supplies the formatting metadata for System, including unsupported UI languages. */
        fun system(
            decimalSeparator: Char,
            datePattern: String,
            currencyPattern: String,
            twelveHourClock: Boolean,
            am: String = "AM",
            pm: String = "PM",
        ): RegionalFormat {
            val fields = datePattern.filter { it in "dMy" }
            val order = when (fields.firstOrNull()) {
                'y' -> RegionalDateOrder.YEAR_FIRST
                'M' -> RegionalDateOrder.MONTH_FIRST
                else -> RegionalDateOrder.DAY_FIRST
            }
            return RegionalFormat(decimalSeparator, currencyPattern.trimStart().startsWith('¤'), order,
                datePattern.firstOrNull { it in "./-" } ?: '.', twelveHourClock,
                padDayAndMonth = "dd" in fields || "MM" in fields, am = am, pm = pm)
        }

        fun forTag(tag: String?): RegionalFormat {
            val parts = tag.orEmpty().replace('_', '-').split('-')
            val region = parts.drop(1).firstOrNull { it.length == 2 }?.uppercase()
            return when (region ?: parts.first().uppercase()) {
                "US", "PH" -> RegionalFormat('.', true, RegionalDateOrder.MONTH_FIRST, '/', true, false)
                "GB", "AU", "NZ" -> RegionalFormat('.', true, dateSeparator = '/')
                "SE", "CA", "JP", "CN", "KR" -> RegionalFormat(
                    if (region == "SE") ',' else '.', false, RegionalDateOrder.YEAR_FIRST, '-'
                )
                "FR", "ES", "IT", "PT" -> RegionalFormat(dateSeparator = '/')
                "EN" -> RegionalFormat('.', true, dateSeparator = '/')
                else -> RegionalFormat()
            }
        }
    }
}

val LocalRegionalFormat = staticCompositionLocalOf { RegionalFormat() }
internal val LocalSystemRegionalFormat = staticCompositionLocalOf { RegionalFormat() }
val LocalAppRegionState = staticCompositionLocalOf<AppRegionState?> { null }

@Composable
fun AppRegionFormats(state: AppRegionState, system: RegionalFormat, content: @Composable () -> Unit) {
    val tag = state.preference.tag
    val format = remember(tag, system) { if (tag == null) system else RegionalFormat.forTag(tag) }
    CompositionLocalProvider(LocalAppRegionState provides state, LocalRegionalFormat provides format,
        LocalSystemRegionalFormat provides system, content = content)
}
