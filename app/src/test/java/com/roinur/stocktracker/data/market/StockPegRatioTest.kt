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
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StockPegRatioTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseEodPegRatio_readsHighlightsAndFallsBackToValuation() {
        val highlightsPayload = json.parseToJsonElement(
            """
            {
              "Highlights": { "PEGRatio": 2.8397 },
              "Valuation": { "PEGRatio": 3.1 }
            }
            """.trimIndent()
        ) as JsonObject
        assertEquals(2.8397, StockRepository.parseEodPegRatio(highlightsPayload)!!, 0.0001)

        val valuationFallback = json.parseToJsonElement(
            """
            {
              "Highlights": { "PEGRatio": 0 },
              "Valuation": { "PEGRatio": "1.75" }
            }
            """.trimIndent()
        ) as JsonObject
        assertEquals(1.75, StockRepository.parseEodPegRatio(valuationFallback)!!, 0.0001)

        val negativePeg = json.parseToJsonElement(
            """
            {
              "Highlights": { "PEGRatio": -1.25 }
            }
            """.trimIndent()
        ) as JsonObject
        assertEquals(-1.25, StockRepository.parseEodPegRatio(negativePeg)!!, 0.0001)

        val missingPayload = json.parseToJsonElement(
            """
            {
              "Highlights": { "PEGRatio": "None" },
              "Valuation": { "PEGRatio": null }
            }
            """.trimIndent()
        ) as JsonObject
        assertNull(StockRepository.parseEodPegRatio(missingPayload))
        assertNull(StockRepository.parseEodPegRatio(null))
    }

    @Test
    fun parseStockAnalysisPegRatio_readsHoverFallsBackToValueAndIgnoresNaOrOtherStats() {
        val withHover = """
            data:[{id:"pe",title:"PE Ratio",value:"39.98",hover:"39.981"},{id:"pegRatio",title:"PEG Ratio",value:"4.39",hover:"4.390"},{id:"ps",title:"PS Ratio",value:"10.79",hover:"10.792"}]
        """.trimIndent()
        assertEquals(4.39, StockRepository.parseStockAnalysisPegRatio(withHover)!!, 0.0001)

        val valueOnly = """
            data:[{id:"pegRatio",title:"PEG Ratio",value:"1.44"},{id:"ps",title:"PS Ratio",value:"10.79",hover:"10.792"}]
        """.trimIndent()
        assertEquals(1.44, StockRepository.parseStockAnalysisPegRatio(valueOnly)!!, 0.0001)

        val naValue = """
            data:[{id:"pegRatio",title:"PEG Ratio",value:"n/a",hover:"n/a"},{id:"ps",title:"PS Ratio",value:"10.79",hover:"10.792"}]
        """.trimIndent()
        assertNull(StockRepository.parseStockAnalysisPegRatio(naValue))

        val zeroValue = """
            data:[{id:"pegRatio",title:"PEG Ratio",value:"0.00",hover:"0.000"}]
        """.trimIndent()
        assertNull(StockRepository.parseStockAnalysisPegRatio(zeroValue))
    }

    @Test
    fun stockUiBridge_roundTripsPegRatioAndHandlesMissingValues() {
        val holding = StockHolding(
            id = 7,
            symbol = "NVDA.US",
            shares = 10.0,
            buyPrice = 120.0,
            collectionName = "Portfolio",
            companyName = "NVIDIA Corporation",
            rating = 5,
            pinned = false,
            addedAt = "2026-03-01 00:00:00",
        )
        val snapshot = StockSnapshot(
            symbol = "NVDA.US",
            displaySymbol = "NVDA",
            name = "NVIDIA Corporation",
            logoUrl = null,
            price = 140.0,
            changePercent = 2.1,
            trailingPeRatio = 45.2,
            forwardPeRatio = 31.4,
            pegRatio = 0.87,
            psRatio = 24.5,
            analystTargetOneYear = 175.0,
            lastUpdateEpochSec = 1770000000L,
            sector = "Technology",
            industry = "Semiconductors",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 0.04,
            exDividendDate = null,
            earningsDate = null,
            history = emptyList(),
            dividendHistory = emptyList(),
        )

        val encoded = toStockEntryDetail(
            holding = holding,
            snapshot = snapshot,
            nowUtc = "2026-03-10 12:00:00",
        )
        val decoded = decodeStockDetailPayload(encoded)
        assertNotNull(decoded)
        assertEquals(45.2, decoded!!.trailingPeRatio!!, 0.0001)
        assertEquals(31.4, decoded.forwardPeRatio!!, 0.0001)
        assertEquals(0.87, decoded.pegRatio!!, 0.0001)
        assertEquals(24.5, decoded.psRatio!!, 0.0001)

        val fallbackEncoded = toStockEntryDetail(
            holding = holding,
            snapshot = null,
            nowUtc = "2026-03-10 12:00:00",
        )
        val fallbackDecoded = decodeStockDetailPayload(fallbackEncoded)
        assertNotNull(fallbackDecoded)
        assertNull(fallbackDecoded!!.pegRatio)

        val withoutPegTag = encoded.copy(tagsByType = encoded.tagsByType - "stock_peg_ratio")
        val legacyDecoded = decodeStockDetailPayload(withoutPegTag)
        assertNotNull(legacyDecoded)
        assertNull(legacyDecoded!!.pegRatio)
    }
}
