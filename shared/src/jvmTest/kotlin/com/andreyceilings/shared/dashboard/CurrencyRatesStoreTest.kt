package com.andreyceilings.shared.dashboard

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CurrencyRatesStoreTest {
    private val goodReply = """
        [
          {"currencyCodeA":840,"currencyCodeB":980,"rateBuy":41.5,"rateSell":42.5,"date":1000},
          {"currencyCodeA":978,"currencyCodeB":980,"rateBuy":47.1,"rateSell":48.1,"date":1000}
        ]
    """.trimIndent()

    private class FakeGateway(var response: String) : CurrencyRatesGateway {
        var cached: String? = null
        var requests: Int = 0
        var fail = false
        override fun readCache(): String? = cached
        override fun saveCache(value: String) { cached = value }
        override suspend fun fetchRatesJson(): String {
            requests++
            if (fail) throw IllegalStateException("Offline")
            return response
        }
    }

    @Test
    fun displaySlotsStayStableForEmptyPartialAndRefreshedSnapshots() {
        val empty = currencyRateSlots(null)
        val snapshot = assertNotNull(parseMonobankRates(goodReply, null, 1000L))
        val partial = currencyRateSlots(snapshot)
        assertEquals(listOf("USD", "EUR", "EUR/USD"), empty.map { it.first })
        assertEquals(empty.map { it.first }, partial.map { it.first })
        assertTrue(empty.all { it.second == null })
        assertEquals(snapshot.rows.first(), partial.first().second)
        assertEquals(null, partial.last().second)
    }

    @Test
    fun loadsBankDataOnceThrottlesRequestsAndPreservesOfflineCache() = runBlocking {
        var current = 10_000L
        val fake = FakeGateway(goodReply)
        val store = CurrencyRatesStore(fake) { current }

        store.start()
        assertEquals(1, fake.requests)
        assertEquals(2, assertNotNull(store.state.value.snapshot).rows.size)
        assertNotNull(fake.cached)
        store.refresh()
        assertEquals(1, fake.requests) // No requests during cooldown.
        current += CURRENCY_CACHE_MS
        store.tick()
        assertTrue(store.state.value.canRefresh)
        fake.fail = true
        store.refresh()
        assertEquals(2, fake.requests)
        assertEquals(2, assertNotNull(store.state.value.snapshot).rows.size)
        assertEquals(CurrencyRatesMessage.FETCH_FAILED, store.state.value.message)
        assertFalse(store.state.value.loading)

        // A failed fetch never replaces the cache and does not start cooldown.
        fake.fail = false
        store.refresh()
        assertEquals(3, fake.requests)
        assertNotNull(decodeCurrencyCache(fake.cached))
        assertFalse(store.state.value.canRefresh)

        // A recreated host uses persisted data without another HTTP request.
        val reopened = CurrencyRatesStore(fake) { current + 1L }
        reopened.start()
        assertEquals(3, fake.requests)
        assertEquals(store.state.value.snapshot?.rows, reopened.state.value.snapshot?.rows)
    }

    @Test
    fun badPayloadDoesNotDeletePreviouslySavedRates() = runBlocking {
        var current = 1_000_000L
        val fake = FakeGateway(goodReply)
        val store = CurrencyRatesStore(fake) { current }
        store.start()
        val before = store.state.value.snapshot
        current += CURRENCY_CACHE_MS
        fake.response = """[{"currencyCodeA":840,"currencyCodeB":980,"rateBuy":0}]"""
        store.refresh()
        assertEquals(before, store.state.value.snapshot)
        assertNotNull(fake.cached)
        assertEquals(before, decodeCurrencyCache(fake.cached))
    }

    @Test
    fun dismissesOnlyMatchingNotificationVersion() = runBlocking {
        var current = 1_000_000L
        val fake = FakeGateway(goodReply)
        val store = CurrencyRatesStore(fake) { current }
        store.start()

        current += CURRENCY_CACHE_MS
        fake.fail = true
        store.refresh()
        val olderVersion = store.state.value.messageVersion
        assertNotNull(store.state.value.message)
        // A subsequent request may return the exact same error text.
        store.refresh()
        val newerVersion = store.state.value.messageVersion
        assertTrue(newerVersion > olderVersion)
        store.dismissMessage(olderVersion)
        assertNotNull(store.state.value.message) // A previous timer must not dismiss it.
        store.dismissMessage(newerVersion)
        assertEquals(null, store.state.value.message)
        assertEquals(3, fake.requests)
    }
}
