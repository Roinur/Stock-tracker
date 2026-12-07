package com.roinur.stocktracker.data.market

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockExtendedQuoteTest {
    private fun payload(regularTime: Long, regularPrice: Int = 100) = Json.parseToJsonElement("""
        {"chart":{"result":[{
            "meta":{"regularMarketPrice":$regularPrice,"regularMarketTime":$regularTime,"currency":"USD",
                "currentTradingPeriod":{"pre":{"start":100000,"end":101000},
                    "regular":{"start":101000,"end":110000},"post":{"start":110000,"end":114000}}},
            "timestamp":[99999,100100,100200,101000,110000,110300],
            "indicators":{"quote":[{"close":[80,102,103,100,99,98]}]}
        }]}}
    """.trimIndent())

    @Test fun premarketUsesLastAvailableBarAndPreviousClose() {
        val quote = parseStockExtendedQuote(payload(98000), 100150)!!
        assertTrue(quote.preMarket)
        assertEquals(102.0, quote.price, 0.0)
        assertEquals(2.0, quote.changeAmount, 0.0)
        assertEquals(2.0, quote.changePercent, 1e-9)
        assertEquals(100100L, quote.epochSeconds)
        assertEquals(101000L, quote.validUntilEpochSeconds)
        assertNull(parseStockExtendedQuote(payload(98000), 101000))
    }

    @Test fun afterHoursUsesOnlyBarsFromPostSession() {
        val quote = parseStockExtendedQuote(payload(110000), 110301)!!
        assertFalse(quote.preMarket)
        assertEquals(-2.0, quote.changePercent, 1e-9)
        assertNull(parseStockExtendedQuote(payload(110000), 101500))
        assertNull(parseStockExtendedQuote(payload(110000), 160000))
        assertNull(parseStockExtendedQuote(payload(98000), 110301))
    }

    @Test fun yahooClosingPrintCanArriveOneSecondAfterScheduledClose() {
        val quote = parseStockExtendedQuote(payload(110001), 110301)!!
        assertEquals(-2.0, quote.changePercent, 1e-9)
        assertNull(parseStockExtendedQuote(payload(110060), 110301))
    }

    @Test fun moneyChangeIsNotThePriceOrThePercentage() {
        val quote = parseStockExtendedQuote(payload(110000, regularPrice = 200), 110301)!!
        assertEquals(-102.0, quote.changeAmount, 0.0)
        assertEquals(-51.0, quote.changePercent, 1e-9)
    }

    @Test fun positionChangeScalesWithSharesButPercentageDoesNot() {
        val quote = parseStockExtendedQuote(payload(110000), 110301)!!
        assertEquals(-2.0, quote.changeForShares(1.0), 0.0)
        assertEquals(-20.0, quote.changeForShares(10.0), 0.0)
        assertEquals(-1.0, quote.changeForShares(0.5), 0.0)
        assertEquals(-2.0, quote.changePercent, 1e-9)
    }
}
