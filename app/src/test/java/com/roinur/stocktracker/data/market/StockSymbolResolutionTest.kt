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
import org.junit.Test
import java.time.LocalDate

class StockSymbolResolutionTest {

    @Test
    fun yahooUsExchangeCodes_mapToCanonicalUsAndBareYahooTicker() {
        assertEquals("AMD.US", StockRepository.buildCanonicalSymbol("AMD", "NMS"))
        assertEquals("AVGO.US", StockRepository.buildCanonicalSymbol("AVGO", "NMS"))
        assertEquals("JPM.US", StockRepository.buildCanonicalSymbol("JPM", "NYQ"))
        assertEquals("SPY.US", StockRepository.buildCanonicalSymbol("SPY", "PCX"))

        assertEquals("AMD", StockRepository.yahooSymbolForCandidate("AMD.US"))
        assertEquals("AMD", StockRepository.yahooSymbolForCandidate("AMD.NMS"))
        assertEquals("AVGO", StockRepository.yahooSymbolForCandidate("AVGO.NMS"))
        assertEquals("JPM", StockRepository.yahooSymbolForCandidate("JPM.NYQ"))
        assertEquals("SPY", StockRepository.yahooSymbolForCandidate("SPY.PCX"))
    }

    @Test
    fun nordicAndEuropeanSymbols_preserveWorkingYahooSuffixes() {
        assertEquals("VOLV-B.ST", StockRepository.buildCanonicalSymbol("VOLV-B.ST", "STO"))
        assertEquals("VOLV-B.ST", StockRepository.yahooSymbolForCandidate("VOLV-B.ST"))
        assertEquals("SAP.DE", StockRepository.buildCanonicalSymbol("SAP", "GER"))
        assertEquals("SAP.DE", StockRepository.yahooSymbolForCandidate("SAP.GER"))
        assertEquals("AZN.L", StockRepository.buildCanonicalSymbol("AZN", "LSE"))
        assertEquals("AZN.L", StockRepository.yahooSymbolForCandidate("AZN.LSE"))
    }

    @Test
    fun parseNasdaqEarningsSurprise_extractsDatesQuarterEpsAndSurprise() {
        val json = Json { ignoreUnknownKeys = true }
        val payload = json.parseToJsonElement(
            """
            {
              "data": {
                "earningsSurpriseTable": {
                  "rows": [
                    {
                      "fiscalQtrEnd": "Sep 2026",
                      "dateReported": "10/21/2026",
                      "eps": 7.4,
                      "consensusForecast": "6.52",
                      "percentageSurprise": "13.5"
                    },
                    {
                      "fiscalQtrEnd": "Jun 2026",
                      "dateReported": "7/29/2026",
                      "eps": 6.18,
                      "consensusForecast": "7.1",
                      "percentageSurprise": "-12.96"
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        )
        val events = StockRepository.parseNasdaqEarningsSurprise(payload)
        assertEquals(2, events.size)
        assertEquals(LocalDate.of(2026, 7, 29), events[0].date)
        assertEquals("Jun 2026", events[0].fiscalQuarter)
        assertEquals(6.18, events[0].epsActual!!, 0.001)
        assertEquals(7.1, events[0].epsEstimate!!, 0.001)
        assertEquals(-12.96, events[0].surprisePercent!!, 0.001)

        assertEquals(LocalDate.of(2026, 10, 21), events[1].date)
        assertEquals(7.4, events[1].epsActual!!, 0.001)
        assertEquals(13.5, events[1].surprisePercent!!, 0.001)
    }

    @Test
    fun stockFinanceUrl_routesToOfficialNasdaqNyseAndAvanzaNeverYahoo() {
        assertEquals(
            "https://www.nasdaq.com/market-activity/stocks/nvda/advanced-charting",
            stockFinanceUrl("NVDA.US", "NASDAQ")
        )
        assertEquals(
            "https://www.nyse.com/quote/XNYS:IBM",
            stockFinanceUrl("IBM.US", "NYSE")
        )
        assertEquals(
            "https://www.nyse.com/quote/ARCX:SPY",
            stockFinanceUrl("SPY.US", "PCX")
        )
        assertEquals(
            "https://www.avanza.se/fonder/lista.html?query=SE0005188836",
            stockFinanceUrl("SE0005188836", "Fund")
        )
    }
}
