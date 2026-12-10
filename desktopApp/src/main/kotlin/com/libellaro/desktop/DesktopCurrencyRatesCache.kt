package com.libellaro.desktop

import com.libellaro.shared.dashboard.CurrencyRatesCache

/** Per-user OS preferences only; public currency rates are outside SQLCipher. */
internal class DesktopCurrencyRatesCache : CurrencyRatesCache {
    private val preferences = DesktopPreferenceNodes.desktop()

    override fun read(): String? = preferences.get("monobank_currency_cache", null)

    override fun write(raw: String) {
        preferences.put("monobank_currency_cache", raw)
        preferences.flush()
    }
}
