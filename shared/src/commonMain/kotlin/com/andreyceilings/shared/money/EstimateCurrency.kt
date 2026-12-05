package com.andreyceilings.shared.money

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import androidx.compose.runtime.Composable
import com.andreyceilings.shared.localization.LocalRegionalFormat
import com.andreyceilings.shared.localization.RegionalFormat
import kotlin.math.abs

/** Active standard currencies with two minor digits, SIX ISO 4217 List One, 2026-09-17. */
object EstimateCurrency {
    const val DEFAULT = "UAH"
    private val preferred = listOf("UAH", "EUR", "USD", "PLN", "SEK", "GBP")
    private val codes = """
        AED AFN ALL AMD AOA ARS AUD AWG AZN BAM BBD BDT BMD BND BOB BRL BSD BTN BWP BYN BZD CAD
        CDF CHF CNY COP CRC CUP CVE CZK DKK DOP DZD EGP ERN ETB EUR FJD FKP GBP GEL GHS GIP GMD
        GTQ GYD HKD HNL HTG HUF IDR ILS INR IRR JMD KES KGS KHR KPW KYD KZT LAK LBP LKR LRD LSL
        MAD MDL MGA MKD MMK MNT MOP MRU MUR MVR MWK MXN MYR MZN NAD NGN NIO NOK NPR NZD PAB PEN
        PGK PHP PKR PLN QAR RON RSD RUB SAR SBD SCR SDG SEK SGD SHP SLE SOS SRD SSP STN SVC SYP
        SZL THB TJS TMT TOP TRY TTD TWD TZS UAH USD UYU UZS VED VES WST XCD XCG YER ZAR ZMW ZWG
    """.trim().split(Regex("\\s+")).toSet()

    val supported: List<String> = preferred + (codes - preferred.toSet()).sorted()

    fun supports(code: String): Boolean = code in codes

    fun symbol(code: String): String = currencySymbols[code] ?: code
}

@Serializable
enum class CurrencyPlacement { AUTO, BEFORE, AFTER }

@Serializable
data class EstimateMoneyFormat(
    val useCode: Boolean = false,
    val placement: CurrencyPlacement = CurrencyPlacement.AUTO,
    val fixedFraction: Boolean = false,
    @Transient val region: RegionalFormat = RegionalFormat(),
) {
    fun format(cents: Long, currency: String, disambiguate: Boolean = false): String {
        require(EstimateCurrency.supports(currency))
        val label = if (useCode || disambiguate) currency else EstimateCurrency.symbol(currency)
        val value = moneyNumber(cents, fixedFraction, region.decimalSeparator)
        val before = placement == CurrencyPlacement.BEFORE ||
            placement == CurrencyPlacement.AUTO && region.currencyBeforeAmount
        return if (before) "$label $value" else "$value $label"
    }
}

val LocalEstimateMoneyFormat = staticCompositionLocalOf { EstimateMoneyFormat() }
val LocalBaseEstimateCurrency = staticCompositionLocalOf { EstimateCurrency.DEFAULT }

@Composable
internal fun regionalMoneyFormat(): EstimateMoneyFormat =
    LocalEstimateMoneyFormat.current.copy(region = LocalRegionalFormat.current)

fun moneyNumber(cents: Long, fixedFraction: Boolean = true, decimalSeparator: Char = ','): String {
    val sign = if (cents < 0) "-" else ""
    val fraction = abs(cents % 100)
    val amount = "$sign${abs(cents / 100)}"
    return if (!fixedFraction && fraction == 0L) amount
    else "$amount$decimalSeparator${fraction.toString().padStart(2, '0')}"
}

@androidx.compose.runtime.Composable
fun displayMoney(cents: Long, currency: String = LocalBaseEstimateCurrency.current): String =
    regionalMoneyFormat().format(cents, currency)

@androidx.compose.runtime.Composable
internal fun approvedMoney(totals: Map<String, Long>): String {
    val format = regionalMoneyFormat()
    return (totals.ifEmpty { mapOf(LocalBaseEstimateCurrency.current to 0L) }).entries
        .joinToString("\n") { (currency, total) -> format.format(total, currency, disambiguate = totals.size > 1) }
}

@androidx.compose.runtime.Composable
fun displayCurrencyUnit(): String {
    val currency = LocalBaseEstimateCurrency.current
    return if (LocalEstimateMoneyFormat.current.useCode) currency else EstimateCurrency.symbol(currency)
}

@androidx.compose.runtime.Composable
fun displayCatalogPrice(value: Double): String {
    val cents = com.andreyceilings.shared.livepricing.PricingMath.salePriceCents(value)
    return if (cents == null) "—" else displayMoney(cents)
}

/** The calculator's legacy engine already rounds each component to a whole currency unit. */
@androidx.compose.runtime.Composable
fun displayCalculatorAmount(value: Double): String {
    if (!value.isFinite() || value < 0 || value >= Long.MAX_VALUE.toDouble() / 100) return "—"
    val scaled = value * 100
    return displayMoney(kotlin.math.round(scaled).toLong())
}
