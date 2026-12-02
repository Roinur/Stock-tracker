package com.example.saucetracker.stock

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AvanzaFundClientTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseSearchHits_extractsFundOrderBookIdsAndPrices() {
        val payload = json.parseToJsonElement(
            """
            {
              "totalNumberOfHits": 2,
              "hits": [
                {
                  "type": "FUND",
                  "title": "Länsförsäkringar Global Index",
                  "orderBookId": "417655",
                  "isin": "SE0005188836",
                  "price": { "last": "598,16", "currency": "SEK" }
                },
                {
                  "type": "STOCK",
                  "title": "Ignored Stock",
                  "orderBookId": "999999"
                }
              ]
            }
            """.trimIndent()
        )

        val hits = AvanzaFundClient.parseSearchHits(payload)
        assertEquals(1, hits.size)
        assertEquals("417655", hits[0].orderBookId)
        assertEquals("Länsförsäkringar Global Index", hits[0].title)
        assertEquals(598.16, hits[0].lastPrice!!, 0.001)
        assertEquals("SEK", hits[0].currency)
        assertEquals("SE0005188836", hits[0].isin)
    }

    @Test
    fun parseFundGuide_enforcesExactIsinShareClassMatch() {
        val payload = json.parseToJsonElement(
            """
            {
              "isin": "SE0005188836",
              "name": "Länsförsäkringar Global Index",
              "nav": 598.1552,
              "navDate": "2026-11-25T00:00:00",
              "currency": "SEK",
              "developmentOneDay": -0.0125,
              "fundTypeName": "Aktiefond",
              "adminCompany": { "name": "Länsförsäkringar", "country": "Sverige" }
            }
            """.trimIndent()
        )

        val matched = AvanzaFundClient.parseFundGuide("417655", payload, expectedIsin = "SE0005188836")
        assertNotNull(matched)
        assertEquals("SE0005188836", matched!!.isin)
        assertEquals(598.1552, matched.nav!!, 0.0001)
        assertEquals(LocalDate.of(2026, 11, 25), matched.navDate)
        assertEquals("SEK", matched.currency)
        assertEquals("Aktiefond", matched.fundTypeName)
        assertEquals("Länsförsäkringar", matched.adminCompanyName)

        val wrongClass = AvanzaFundClient.parseFundGuide("417655", payload, expectedIsin = "SE0006963518")
        assertNull(wrongClass)
    }

    @Test
    fun parsePriceChart_convertsStockholmMidnightTimestampsWithoutOffByOneDay() {
        val payload = json.parseToJsonElement(
            """
            {
              "ohlc": [
                { "timestamp": 1795474800000, "close": 598.23 },
                { "timestamp": 1795561200000, "close": 598.1552 }
              ]
            }
            """.trimIndent()
        )

        val history = AvanzaFundClient.parsePriceChart(payload)
        assertEquals(2, history.size)
        // 1795474800000 ms == 2026-11-24T00:00:00+01:00 (Europe/Stockholm)
        // 1795561200000 ms == 2026-11-25T00:00:00+01:00 (Europe/Stockholm)
        assertEquals(LocalDate.of(2026, 11, 24), history[0].date)
        assertEquals(598.23, history[0].close, 0.0001)
        assertEquals(LocalDate.of(2026, 11, 25), history[1].date)
        assertEquals(598.1552, history[1].close, 0.0001)
    }

    @Test
    fun parseFundGuideChart_reconstructsExactHistoricalNavPricesFromPercentSeries() {
        val payload = json.parseToJsonElement(
            """
            {
              "id": "417655",
              "dataSerie": [
                { "x": 1638313200000, "y": 0.0 },
                { "x": 1795474800000, "y": 50.0 },
                { "x": 1795561200000, "y": 100.0 }
              ]
            }
            """.trimIndent()
        )

        val history = AvanzaFundClient.parseFundGuideChart(payload, latestNav = 600.0)
        assertEquals(3, history.size)
        // Baseline NAV = 600 / (1 + 100/100) = 300.0
        assertEquals(300.0, history[0].close, 0.001)
        assertEquals(450.0, history[1].close, 0.001)
        assertEquals(600.0, history[2].close, 0.001)
        assertEquals(LocalDate.of(2026, 11, 25), history[2].date)
    }

    @Test
    fun reconcileFundNavHistory_appendsNewerNavDateAndRescalesLaggingGuideChart() {
        val lagging = listOf(
            StockHistoricalPoint(LocalDate.of(2026, 11, 24), 505.0),
            StockHistoricalPoint(LocalDate.of(2026, 11, 25), 606.0),
        )
        val reconciled = AvanzaFundClient.reconcileFundNavHistory(
            history = lagging,
            navDate = LocalDate.of(2026, 11, 26),
            resolvedPrice = 606.0,
            changePercent = 1.0,
            scaledByLatestNav = true,
        )
        assertEquals(3, reconciled.size)
        assertEquals(LocalDate.of(2026, 11, 25), reconciled[1].date)
        assertEquals(600.0, reconciled[1].close, 0.001)
        assertEquals(LocalDate.of(2026, 11, 26), reconciled[2].date)
        assertEquals(606.0, reconciled[2].close, 0.001)

        // Empty history stays empty so snapshot fallback can recover real history.
        assertEquals(
            emptyList<StockHistoricalPoint>(),
            AvanzaFundClient.reconcileFundNavHistory(
                history = emptyList(),
                navDate = LocalDate.of(2026, 11, 26),
                resolvedPrice = 606.0,
                changePercent = null,
                scaledByLatestNav = true,
            ),
        )

        // Scaled lagging chart without developmentOneDay must not append a duplicate price (false 0%).
        val noDup = AvanzaFundClient.reconcileFundNavHistory(
            history = lagging,
            navDate = LocalDate.of(2026, 11, 26),
            resolvedPrice = 606.0,
            changePercent = null,
            scaledByLatestNav = true,
        )
        assertEquals(2, noDup.size)
        assertEquals(LocalDate.of(2026, 11, 25), noDup.last().date)
    }

    @Test
    fun mergeFundSnapshots_prefersFresherFallbackNavWhileKeepingFullHistory() {
        val repo = StockRepository()
        val olderAvanza = StockSnapshot(
            symbol = "SE0005188836",
            displaySymbol = "SE0005188836",
            name = "Länsförsäkringar Global Index",
            logoUrl = "https://example.com/lf.png",
            price = 600.0,
            changePercent = 0.5,
            trailingPeRatio = null,
            forwardPeRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = 100L,
            sector = "Aktiefond",
            industry = "Länsförsäkringar",
            country = "Sweden",
            exchange = "Fund",
            currency = "SEK",
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = LocalDate.of(2026, 12, 1),
            history = listOf(
                StockHistoricalPoint(LocalDate.of(2026, 11, 28), 590.0),
                StockHistoricalPoint(LocalDate.of(2026, 12, 1), 600.0),
            ),
            dividendHistory = emptyList(),
        )
        val fresherLfWithoutChange = olderAvanza.copy(
            price = 606.0,
            changePercent = null,
            lastUpdateEpochSec = 200L,
            earningsDate = LocalDate.of(2026, 12, 2),
            history = listOf(
                StockHistoricalPoint(LocalDate.of(2026, 12, 2), 606.0),
            ),
        )
        val merged = repo.mergeFundSnapshots(primary = olderAvanza, fallback = fresherLfWithoutChange)!!
        assertEquals(606.0, merged.price, 0.001)
        // Derived from merged history (600 -> 606 = +1.0%), NOT borrowed from Avanza's Tuesday 0.5%!
        assertEquals(1.0, merged.changePercent!!, 0.001)
        assertEquals(LocalDate.of(2026, 12, 2), merged.earningsDate)
        assertEquals(3, merged.history.size)
        assertEquals(LocalDate.of(2026, 11, 28), merged.history.first().date)
        assertEquals(LocalDate.of(2026, 12, 2), merged.history.last().date)

        // When no prior close exists for the newer NAV date, changePercent stays null rather than borrowing older date's %
        val noHistoryAvanza = olderAvanza.copy(history = emptyList())
        val mergedUnknown = repo.mergeFundSnapshots(primary = noHistoryAvanza, fallback = fresherLfWithoutChange)!!
        assertNull(mergedUnknown.changePercent)
    }

    @Test
    fun resolveYahooLookupDisplayName_prefersLongNameWhenShortNameIsFundTicker() {
        val name = StockRepository.resolveYahooLookupDisplayName(
            symbol = "0P0000YVZ3.ST",
            canonical = "0P0000YVZ3.ST",
            quoteType = "MUTUALFUND",
            shortName = "0P0000YVZ3.ST",
            longName = "Länsförsäkringar Global Index",
            fallbackName = null,
        )
        assertEquals("Länsförsäkringar Global Index", name)
    }
}
