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
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class MarketIndicesTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseYahooIndexChart_extractsPriceAndDailyHistory() {
        val spec = MarketIndexSpec(symbol = "^OMX", shortName = "OMXS30", subtitle = "Stockholm")
        val payload = json.parseToJsonElement(
            """
            {
              "chart": {
                "result": [
                  {
                    "meta": { "regularMarketPrice": 3251.38, "currency": "SEK" },
                    "timestamp": [1795305600, 1795392000, 1795478400],
                    "indicators": {
                      "quote": [
                        { "close": [3190.0, 3210.5, 3251.38] }
                      ]
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val quote = MarketIndexClient.parseYahooIndexChart(spec, payload)
        assertNotNull(quote)
        assertEquals("OMXS30", quote!!.shortName)
        assertEquals(3251.38, quote.price, 0.001)
        assertEquals(3, quote.history.size)

        val metrics = MarketIndexCatalog.computePeriodMetrics(quote, daysBack = 7L)
        assertEquals(3, metrics.points.size)
        assertEquals(61.38, metrics.delta!!, 0.01)
        assertEquals((61.38 / 3190.0) * 100.0, metrics.percentChange!!, 0.01)
    }

    @Test
    fun computePeriodMetrics_slicesByDaysBack() {
        val quote = MarketIndexQuote(
            symbol = "^GSPC",
            shortName = "S&P 500",
            subtitle = "United States",
            price = 7200.0,
            currency = "USD",
            history = listOf(
                StockHistoricalPoint(LocalDate.of(2026, 1, 1), 6000.0),
                StockHistoricalPoint(LocalDate.of(2026, 11, 1), 7000.0),
                StockHistoricalPoint(LocalDate.of(2026, 11, 20), 7100.0),
                StockHistoricalPoint(LocalDate.of(2026, 11, 25), 7200.0),
            )
        )

        val monthMetrics = MarketIndexCatalog.computePeriodMetrics(quote, daysBack = 30L)
        assertEquals(3, monthMetrics.points.size)
        assertEquals(200.0, monthMetrics.delta!!, 0.001)

        val dayMetrics = MarketIndexCatalog.computePeriodMetrics(quote, daysBack = 1L)
        assertEquals(2, dayMetrics.points.size)
        assertEquals(100.0, dayMetrics.delta!!, 0.001)
    }

    @Test
    fun intradayPoints_powerHighResolutionDayAndWeekMetrics() {
        val prevDay = LocalDate.of(2026, 11, 26)
        val today = LocalDate.of(2026, 11, 27)
        val intraday = listOf(
            StockHistoricalPoint(prevDay, 3250.0, timestampEpochSec = 1795705200L),
            StockHistoricalPoint(today, 3260.0, timestampEpochSec = 1795766400L),
            StockHistoricalPoint(today, 3275.0, timestampEpochSec = 1795766700L),
            StockHistoricalPoint(today, 3297.0, timestampEpochSec = 1795767000L),
        )
        val quote = MarketIndexQuote(
            symbol = "^OMX",
            shortName = "OMXS30",
            subtitle = "Stockholm",
            price = 3297.0,
            currency = "SEK",
            history = listOf(
                StockHistoricalPoint(prevDay, 3250.0),
                StockHistoricalPoint(today, 3297.0),
            ),
            intradayHistory = intraday,
        )

        val dayMetrics = MarketIndexCatalog.computePeriodMetrics(quote, daysBack = 1L)
        assertEquals(4, dayMetrics.points.size)
        assertEquals(47.0, dayMetrics.delta!!, 0.01)
        assertEquals((47.0 / 3250.0) * 100.0, dayMetrics.percentChange!!, 0.01)
    }

    @Test
    fun resolveSelectedSpecs_enforcesMaxFiveOrderAndFallback() {
        val custom = MarketIndexCatalog.resolveSelectedSpecs(
            listOf("^GSPC", "^GSPC", "^OMX", "EURSEK=X", "^DJI", "^GDAXI", "^FTSE", "UNKNOWN")
        )
        assertEquals(MarketIndexCatalog.MAX_SELECTED_INDICES, custom.size)
        assertEquals(listOf("^GSPC", "^OMX", "EURSEK=X", "^DJI", "^GDAXI"), custom.map { it.symbol })

        val emptyFallback = MarketIndexCatalog.resolveSelectedSpecs(emptyList())
        assertEquals(MarketIndexCatalog.DEFAULT_INDICES.map { it.symbol }, emptyFallback.map { it.symbol })
    }
}
