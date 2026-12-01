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
}
