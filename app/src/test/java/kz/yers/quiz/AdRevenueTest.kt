package kz.yers.quiz

import kz.yers.quiz.data.ads.AdRevenue
import kz.yers.quiz.data.ads.adRetryDelayMs
import kz.yers.quiz.data.ads.parseAdRevenue
import org.junit.Assert.assertEquals
import org.junit.Test

class AdRevenueTest {
    @Test
    fun readsAmountNetworkAndPrecision() {
        val raw =
            """{"currency":"RUB","revenue":"1.0","revenueUSD":"0.0134","precision":"estimated",
               "network":{"name":"Yandex","adapter":"Yandex"}}"""
        assertEquals(AdRevenue(0.0134, "estimated", "Yandex"), parseAdRevenue(raw))
    }

    @Test
    fun acceptsNumericAmount() {
        assertEquals(0.5, parseAdRevenue("""{"revenueUSD":0.5}""").usd!!, 0.0)
    }

    @Test
    fun toleratesMissingOrBrokenData() {
        val empty = AdRevenue(null, null, null)
        listOf(null, "", "not json", "[]", "{}", """{"revenueUSD":null,"network":"x"}""", """{"revenueUSD":"NaN"}""")
            .forEach { assertEquals("for $it", empty, parseAdRevenue(it)) }
    }

    @Test
    fun retryPauseDoublesUpToTenMinutes() {
        assertEquals(
            listOf(30L, 60L, 120L, 240L, 480L, 600L, 600L),
            (1..7).map { adRetryDelayMs(it) / 1000 },
        )
        assertEquals(600_000L, adRetryDelayMs(1_000))
    }
}
