package com.roinur.stocktracker.feature.desktopbridge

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
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StockBridgeDataProviderTest {

    @Test
    fun encodePortfolioPayload_serializesStockSummaryAllocationAndHistory() {
        val msft = StockHolding(
            id = 1,
            symbol = "MSFT.US",
            shares = 2.0,
            buyPrice = 400.0,
            collectionName = "Portfolio",
            companyName = "Microsoft",
            rating = 5,
            pinned = true,
            addedAt = "2026-03-01 00:00:00",
        )
        val snapshot = StockSnapshot(
            symbol = "MSFT.US",
            displaySymbol = "MSFT",
            name = "Microsoft",
            logoUrl = null,
            price = 450.0,
            changePercent = 1.5,
            trailingPeRatio = null,
            forwardPeRatio = null,
            pegRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = null,
            sector = "Technology",
            industry = "Software",
            country = "US",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = null,
            history = listOf(
                StockHistoricalPoint(LocalDate.of(2026, 3, 10), 420.0),
                StockHistoricalPoint(LocalDate.of(2026, 3, 11), 450.0),
            ),
            dividendHistory = emptyList(),
        )
        val pos = StockPositionSummary(
            holding = msft,
            snapshot = snapshot,
            currentValue = 900.0,
            costBasis = 800.0,
            unrealizedPnL = 100.0,
            realizedPnL = 0.0,
            dividendIncome = 0.0,
        )
        val valuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = listOf(pos),
            preferredCurrency = "USD",
            converter = StockCurrencyConverter(emptyMap()),
        )

        val payload = LocalStockBridgeDataProvider.encodePortfolioPayload(
            selectedCollection = "__show_all__",
            availableCollections = listOf("__show_all__", "Portfolio"),
            valuation = valuation,
            historyPoints = listOf(
                StockHistoricalPoint(LocalDate.of(2026, 3, 10), 840.0),
                StockHistoricalPoint(LocalDate.of(2026, 3, 11), 900.0),
            ),
            activityRows = emptyList(),
        )

        assertTrue(payload["ok"]!!.jsonPrimitive.boolean)
        assertEquals("Stock Tracker", payload["app"]!!.jsonPrimitive.content)
        assertEquals("stock_portfolio_readonly", payload["mode"]!!.jsonPrimitive.content)
        assertEquals("USD", payload["display_currency"]!!.jsonPrimitive.content)
        assertEquals(900.0, payload["summary"]!!.jsonObject["total_value"]!!.jsonPrimitive.double, 0.001)
        val positions = payload["positions"]!!.jsonArray
        assertEquals(1, positions.size)
        assertEquals(100.0, positions[0].jsonObject["allocation_percent"]!!.jsonPrimitive.double, 0.001)
        assertEquals(2, payload["history"]!!.jsonArray.size)
    }
}
