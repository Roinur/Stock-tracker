package com.roinur.stocktracker.data.valuation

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
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StockPortfolioValuationTest {

    @Test
    fun mixedCurrencyShowAll_excludesUnconvertedInsteadOfAddingRawNumbers() {
        val usdHolding = holding(id = 1, symbol = "MSFT.US", shares = 1.0, buyPrice = 400.0, collection = "Portfolio")
        val sekHolding = holding(id = 2, symbol = "SE0005188836", shares = 2.0, buyPrice = 500.0, collection = "Funds")

        val positions = listOf(
            position(usdHolding, snapshot("MSFT.US", "USD", 430.0), currentValue = 430.0, costBasis = 400.0, unrealizedPnL = 30.0),
            position(sekHolding, snapshot("SE0005188836", "SEK", 600.0), currentValue = 1200.0, costBasis = 1000.0, unrealizedPnL = 200.0),
        )

        val valuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = positions,
            preferredCurrency = "USD",
            converter = StockCurrencyConverter(emptyMap()),
        )

        assertEquals("USD", valuation.targetCurrency)
        assertEquals(430.0, valuation.totalValue, 0.001)
        assertEquals(400.0, valuation.totalCostBasis, 0.001)
        assertEquals(setOf("SEK"), valuation.unconvertedCurrencies)
        assertFalse(valuation.valuedPosition(2)!!.converted)
        assertEquals(0.0, valuation.allocationValue(2), 0.001)
    }

    @Test
    fun mixedCurrencyShowAll_usesDirectInverseAndCrossRatesConsistently() {
        val usdHolding = holding(id = 1, symbol = "MSFT.US", shares = 1.0, buyPrice = 400.0, collection = "Portfolio")
        val sekHolding = holding(id = 2, symbol = "SE0005188836", shares = 2.0, buyPrice = 500.0, collection = "Funds")
        val cashHolding = holding(id = 3, symbol = "CASH.SEK.3", shares = 1.0, buyPrice = 1000.0, collection = "Cash")

        val positions = listOf(
            position(usdHolding, snapshot("MSFT.US", "USD", 400.0), currentValue = 400.0, costBasis = 350.0, unrealizedPnL = 50.0),
            position(sekHolding, snapshot("SE0005188836", "SEK", 500.0), currentValue = 1000.0, costBasis = 900.0, unrealizedPnL = 100.0),
            position(cashHolding, snapshot("CASH.SEK.3", "SEK", 1000.0), currentValue = 1000.0, costBasis = 1000.0, unrealizedPnL = 0.0, dividendIncome = 25.0),
        )

        // Only USD->SEK is provided; SEK->USD must resolve via inverse (0.10).
        val converter = StockCurrencyConverter(mapOf("USD->SEK" to 10.0))

        val usdValuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = positions,
            preferredCurrency = "USD",
            converter = converter,
        )
        assertEquals("USD", usdValuation.targetCurrency)
        assertTrue(usdValuation.unconvertedCurrencies.isEmpty())
        assertEquals(600.0, usdValuation.totalValue, 0.001) // 400 + 100 + 100
        assertEquals(2.5, usdValuation.cashInterestIncome, 0.001)
        assertEquals(400.0, usdValuation.allocationValue(1), 0.001)
        assertEquals(100.0, usdValuation.allocationValue(2), 0.001)
        assertEquals(100.0, usdValuation.allocationValue(3), 0.001)

        // AUTO mode picks SEK (2 SEK positions vs 1 USD position) and converts USD->SEK!
        val autoValuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = positions,
            preferredCurrency = null,
            converter = converter,
        )
        assertEquals("SEK", autoValuation.targetCurrency)
        assertEquals(6000.0, autoValuation.totalValue, 0.001)
    }

    @Test
    fun portfolioReturnHistory_neutralizesDepositsAndWithdrawalsInTwr() {
        val d1 = LocalDate.of(2026, 1, 1)
        val d2 = LocalDate.of(2026, 2, 1)
        val d3 = LocalDate.of(2026, 3, 1)
        val d4 = LocalDate.of(2026, 4, 1)

        // Start with 10 shares @ 100 (= 1000). On d2 price stays 100 and deposit 5000 (buy 50 shares -> 60 shares).
        // On d3 price rises +10% to 110 (value = 6600, profit = +600, true return = +10%).
        // On d4 price stays 110 and sell 30 shares (withdraw 3300 -> value = 3300, true return still +10%!).
        val nvda = holding(id = 1, symbol = "NVDA.US", shares = 30.0, buyPrice = 100.0, collection = "Portfolio")
        val snapshots = mapOf(
            "NVDA.US" to snapshot(
                symbol = "NVDA.US",
                currency = "USD",
                price = 110.0,
                history = listOf(
                    StockHistoricalPoint(d1, 100.0),
                    StockHistoricalPoint(d2, 100.0),
                    StockHistoricalPoint(d3, 110.0),
                    StockHistoricalPoint(d4, 110.0),
                )
            )
        )
        val transactions = listOf(
            StockTransaction(1, 1, StockTransactionType.BUY, 10.0, 100.0, d1, 0.0, ""),
            StockTransaction(2, 1, StockTransactionType.BUY, 50.0, 100.0, d2, 0.0, ""),
            StockTransaction(3, 1, StockTransactionType.SELL, 30.0, 110.0, d4, 0.0, ""),
        )

        val points = StockPortfolioValuationEngine.buildPortfolioReturnHistory(
            holdings = listOf(nvda),
            snapshots = snapshots,
            transactions = transactions,
            preferredCurrency = "USD",
            converter = StockCurrencyConverter(emptyMap()),
        )

        assertEquals(listOf(d1, d2, d3, d4), points.map { it.date })
        // Deposit on d2 must NOT create fake positive return
        assertEquals(100.0, points[0].returnIndex, 0.001)
        assertEquals(100.0, points[1].returnIndex, 0.001)
        // +10% gain on d3
        assertEquals(110.0, points[2].returnIndex, 0.001)
        // Withdrawal on d4 must NOT create fake crash
        assertEquals(110.0, points[3].returnIndex, 0.001)

        // Investment gain excluding cash flows: (3300 - 1000) - (2700 - 1000) = +600 USD!
        val periodGain = (points.last().value - points.first().value) -
            (points.last().cumulativeNetFlow - points.first().cumulativeNetFlow)
        assertEquals(600.0, periodGain, 0.001)
    }

    @Test
    fun portfolioHistory_usesHistoricalTransactionShareCountsAndSharedCurrency() {
        val d1 = LocalDate.of(2026, 3, 10)
        val d2 = LocalDate.of(2026, 3, 15)
        val d3 = LocalDate.of(2026, 3, 20)
        val d4 = LocalDate.of(2026, 3, 25)

        val msft = holding(id = 1, symbol = "MSFT.US", shares = 1.5, buyPrice = 100.0, collection = "Portfolio")
        val fund = holding(id = 2, symbol = "SE0005188836", shares = 1.0, buyPrice = 1000.0, collection = "Funds")

        val snapshots = mapOf(
            "MSFT.US" to snapshot(
                symbol = "MSFT.US",
                currency = "USD",
                price = 120.0,
                history = listOf(
                    StockHistoricalPoint(d1, 100.0),
                    StockHistoricalPoint(d2, 110.0),
                    StockHistoricalPoint(d3, 100.0),
                    StockHistoricalPoint(d4, 120.0),
                )
            ),
            "SE0005188836" to snapshot(
                symbol = "SE0005188836",
                currency = "SEK",
                price = 1100.0,
                history = listOf(
                    StockHistoricalPoint(d1, 1000.0),
                    StockHistoricalPoint(d2, 1000.0),
                    StockHistoricalPoint(d3, 1000.0),
                    StockHistoricalPoint(d4, 1100.0),
                )
            ),
        )

        val transactions = listOf(
            // Buy 2 MSFT on d2 (not owned on d1!)
            StockTransaction(1, 1, StockTransactionType.BUY, 2.0, 110.0, d2, 0.0, ""),
            // Sell 0.5 MSFT on d3 (1.5 shares remaining)
            StockTransaction(2, 1, StockTransactionType.SELL, 0.5, 100.0, d3, 0.0, ""),
            // Buy 1 SEK fund on d3 (worth 100 USD at 10 SEK/USD on d3, 110 USD on d4)
            StockTransaction(3, 2, StockTransactionType.BUY, 1.0, 1000.0, d3, 0.0, ""),
        )

        val points = StockPortfolioValuationEngine.buildPortfolioHistory(
            holdings = listOf(msft, fund),
            snapshots = snapshots,
            transactions = transactions,
            preferredCurrency = "USD",
            converter = StockCurrencyConverter(mapOf("SEK->USD" to 0.1)),
        )

        // d1 has 0 shares of everything and should be trimmed from leading zeros
        assertEquals(listOf(d2, d3, d4), points.map { it.date })
        // d2: 2.0 * 110 USD = 220 USD
        assertEquals(220.0, points[0].close, 0.001)
        // d3: 1.5 * 100 USD + 1.0 * 1000 SEK * 0.1 = 250 USD
        assertEquals(250.0, points[1].close, 0.001)
        // d4: 1.5 * 120 USD + 1.0 * 1100 SEK * 0.1 = 290 USD
        assertEquals(290.0, points[2].close, 0.001)
    }

    @Test
    fun historicalFx_paidInSekForUsdStock_computesTrueGainInBothSekAndUsd() {
        // Real-world scenario: bought 5 META on Nov 5 at $639 when USD/SEK was 9.45 (paid 30,192.75 SEK).
        // Today META is $632 (-$35 raw USD), while USD/SEK rose to 10.35 (worth 32,706.00 SEK -> +2,513.25 SEK / +8.32%).
        val buyDate = LocalDate.of(2025, 11, 5)
        val today = LocalDate.of(2026, 11, 27)
        val meta = holding(id = 1, symbol = "META.US", shares = 5.0, buyPrice = 639.0, collection = "Portfolio")
        val snap = snapshot("META.US", "USD", 632.0)
        val pos = position(
            holding = meta,
            snapshot = snap,
            currentValue = 5.0 * 632.0,
            costBasis = 5.0 * 639.0,
            unrealizedPnL = -35.0,
        )
        val tx = StockTransaction(
            id = 10,
            holdingId = 1,
            type = StockTransactionType.BUY,
            shares = 5.0,
            price = 639.0,
            date = buyDate,
            fees = 0.0,
            createdAt = "",
            settlementCurrency = "SEK",
            settlementFxRate = 9.45,
        )
        val converter = StockCurrencyConverter(
            rawExchangeRates = mapOf("USD->SEK" to 10.35),
            rawHistoricalRates = mapOf(
                "USD->SEK" to listOf(
                    StockHistoricalPoint(buyDate, 9.45),
                    StockHistoricalPoint(today, 10.35),
                )
            ),
        )

        // Viewing in SEK: cost basis is anchored at Nov 5 FX (30,192.75 SEK), value at today's FX (32,706.00 SEK)
        val sekValuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = listOf(pos),
            preferredCurrency = "SEK",
            converter = converter,
            transactionsByHoldingId = mapOf(1 to listOf(tx)),
        )
        val sekPos = sekValuation.valuedPosition(1)!!
        assertEquals(32706.0, sekPos.currentValue, 0.01)
        assertEquals(30192.75, sekPos.costBasis, 0.01)
        assertEquals(2513.25, sekPos.unrealizedPnL, 0.01)
        assertEquals("SEK", sekPos.settlementCurrency)
        assertTrue(sekPos.usesHistoricalFx)

        // Viewing in USD when paid in SEK: preserves exact same +8.324% return!
        val usdValuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = listOf(pos),
            preferredCurrency = "USD",
            converter = converter,
            transactionsByHoldingId = mapOf(1 to listOf(tx)),
        )
        val usdPos = usdValuation.valuedPosition(1)!!
        assertEquals(3160.0, usdPos.currentValue, 0.01)
        assertEquals(30192.75 / 10.35, usdPos.costBasis, 0.01)
        assertEquals(2513.25 / 10.35, usdPos.unrealizedPnL, 0.01)
        assertEquals(
            sekPos.unrealizedPnL / sekPos.costBasis,
            usdPos.unrealizedPnL / usdPos.costBasis,
            0.0001
        )
    }

    @Test
    fun historicalFx_legacyTransactionWithoutSettlementCurrency_usesTradeDateFxWhenViewingInSek() {
        val buyDate = LocalDate.of(2025, 11, 5)
        val meta = holding(id = 1, symbol = "META.US", shares = 1.0, buyPrice = 639.0, collection = "Portfolio")
        val snap = snapshot("META.US", "USD", 604.0)
        val pos = position(meta, snap, currentValue = 604.0, costBasis = 639.0, unrealizedPnL = -35.0)
        // Legacy tx with no settlementCurrency set
        val tx = StockTransaction(1, 1, StockTransactionType.BUY, 1.0, 639.0, buyDate, 0.0, "")
        val converter = StockCurrencyConverter(
            rawExchangeRates = mapOf("USD->SEK" to 11.50),
            rawHistoricalRates = mapOf(
                "USD->SEK" to listOf(
                    StockHistoricalPoint(LocalDate.of(2025, 11, 4), 9.50),
                    StockHistoricalPoint(LocalDate.of(2025, 11, 10), 10.00),
                )
            ),
        )

        val sekValuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = listOf(pos),
            preferredCurrency = "SEK",
            converter = converter,
            transactionsByHoldingId = mapOf(1 to listOf(tx)),
        )
        val valued = sekValuation.valuedPosition(1)!!
        // On 2025-11-05, latest point on-or-before is 2025-11-04 (9.50) -> cost = 639 * 9.50 = 6070.50
        // Today value = 604 * 11.50 = 6946.00 -> unrealized = +875.50 SEK!
        assertEquals(6070.50, valued.costBasis, 0.01)
        assertEquals(6946.00, valued.currentValue, 0.01)
        assertEquals(875.50, valued.unrealizedPnL, 0.01)
    }

    @Test
    fun transactionCurrencySek_displayCurrencyUsd_preservesSwedishCalculationsForBothUsdStocksAndSekFunds() {
        val buyDate = LocalDate.of(2025, 11, 5)
        val today = LocalDate.of(2026, 11, 27)
        // META bought in USD without per-tx settlementCurrency, plus an LF fund bought in SEK
        val meta = holding(id = 1, symbol = "META.US", shares = 5.0, buyPrice = 639.0, collection = "Portfolio")
        val lfFund = holding(id = 2, symbol = "SE0005188836", shares = 10.0, buyPrice = 1000.0, collection = "Funds")

        val positions = listOf(
            position(meta, snapshot("META.US", "USD", 632.0), currentValue = 3160.0, costBasis = 3195.0, unrealizedPnL = -35.0),
            position(lfFund, snapshot("SE0005188836", "SEK", 1200.0), currentValue = 12000.0, costBasis = 10000.0, unrealizedPnL = 2000.0),
        )
        val transactionsByHolding = mapOf(
            1 to listOf(StockTransaction(1, 1, StockTransactionType.BUY, 5.0, 639.0, buyDate, 0.0, "")),
            2 to listOf(StockTransaction(2, 2, StockTransactionType.BUY, 10.0, 1000.0, buyDate, 0.0, "")),
        )
        val converter = StockCurrencyConverter(
            rawExchangeRates = mapOf("USD->SEK" to 10.35),
            rawHistoricalRates = mapOf(
                "USD->SEK" to listOf(
                    StockHistoricalPoint(buyDate, 9.45),
                    StockHistoricalPoint(today, 10.35),
                )
            ),
        )

        // Transaction currency = SEK, Display (showcase) currency = USD
        val valuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = positions,
            preferredCurrency = "USD",
            converter = converter,
            transactionsByHoldingId = transactionsByHolding,
            defaultSettlementCurrency = "SEK",
        )
        assertEquals("USD", valuation.targetCurrency)

        // META: Swedish calculation (+2513.25 SEK / +8.324%) converted at today's spot 10.35 -> +$242.83 USD
        val metaVal = valuation.valuedPosition(1)!!
        assertEquals(3160.0, metaVal.currentValue, 0.01)
        assertEquals(30192.75 / 10.35, metaVal.costBasis, 0.01)
        assertEquals(2513.25 / 10.35, metaVal.unrealizedPnL, 0.01)
        assertEquals("SEK", metaVal.settlementCurrency)

        // LF Fund: Swedish calculation (+2000 SEK / +20.0%) converted at today's spot 10.35 -> +$193.24 USD (no FX distortion!)
        val lfVal = valuation.valuedPosition(2)!!
        assertEquals(12000.0 / 10.35, lfVal.currentValue, 0.01)
        assertEquals(10000.0 / 10.35, lfVal.costBasis, 0.01)
        assertEquals(2000.0 / 10.35, lfVal.unrealizedPnL, 0.01)
        assertEquals(0.20, lfVal.unrealizedPnL / lfVal.costBasis, 0.0001)
    }

    @Test
    fun resolveKnownFundLogoUrl_matchesLansforsakringarFunds() {
        assertEquals(
            StockRepository.LF_FUND_LOGO_URL,
            StockRepository.resolveKnownFundLogoUrl("Länsförsäkringar Global Index", null, "SE0005188836")
        )
        assertEquals(
            StockRepository.LF_FUND_LOGO_URL,
            StockRepository.resolveKnownFundLogoUrl("LF USA Index", "Länsförsäkringar Fondförvaltning", "SE0005188836")
        )
    }

    @Test
    fun buildPortfolioHistory_retainsClosedFundBeforeSellDateEvenWithoutSnapshot() {
        val buyDate = LocalDate.of(2025, 1, 10)
        val midDate = LocalDate.of(2026, 8, 20)
        val sellDate = LocalDate.of(2026, 11, 5)
        val newBuyDate = LocalDate.of(2026, 11, 7)

        // Old fund completely sold (shares = 0, buyPrice = 0, no snapshot yet)
        val soldFund = holding(id = 1, symbol = "0P00015KOT.ST", shares = 0.0, buyPrice = 0.0, collection = "Funds")
        // New fund bought with proceeds two days later
        val newFund = holding(id = 2, symbol = "SE0005188836", shares = 38.39, buyPrice = 589.683, collection = "Funds")

        val newFundSnap = snapshot(
            symbol = "SE0005188836",
            currency = "SEK",
            price = 598.155,
            history = listOf(
                StockHistoricalPoint(buyDate, 450.0),
                StockHistoricalPoint(midDate, 570.0),
                StockHistoricalPoint(sellDate, 588.0),
                StockHistoricalPoint(newBuyDate, 589.683),
            ),
        )
        val transactions = listOf(
            StockTransaction(1, 1, StockTransactionType.BUY, 126.77, 97.0, buyDate, 0.0, ""),
            StockTransaction(2, 1, StockTransactionType.SELL, 126.77, 178.577, sellDate, 0.0, ""),
            StockTransaction(3, 2, StockTransactionType.BUY, 38.39, 589.683, newBuyDate, 0.0, ""),
        )

        val history = StockPortfolioValuationEngine.buildPortfolioHistory(
            holdings = listOf(soldFund, newFund),
            snapshots = mapOf("SE0005188836" to newFundSnap),
            transactions = transactions,
            preferredCurrency = "SEK",
            converter = StockCurrencyConverter(emptyMap()),
        )

        val valueOnMidDate = history.first { it.date == midDate }.close
        val valueOnNewBuyDate = history.first { it.date == newBuyDate }.close
        // Sold fund must contribute value before sellDate instead of dropping to 0
        assertEquals(126.77 * 97.0, valueOnMidDate, 1.0)
        assertEquals(38.39 * 589.683, valueOnNewBuyDate, 1.0)
    }

    private fun holding(
        id: Int,
        symbol: String,
        shares: Double,
        buyPrice: Double,
        collection: String,
    ) = StockHolding(
        id = id,
        symbol = symbol,
        shares = shares,
        buyPrice = buyPrice,
        collectionName = collection,
        companyName = symbol,
        rating = 0,
        pinned = false,
        addedAt = "2026-03-01 00:00:00",
    )

    private fun snapshot(
        symbol: String,
        currency: String,
        price: Double,
        history: List<StockHistoricalPoint> = emptyList(),
    ) = StockSnapshot(
        symbol = symbol,
        displaySymbol = symbol,
        name = symbol,
        logoUrl = null,
        price = price,
        changePercent = null,
        trailingPeRatio = null,
        forwardPeRatio = null,
        pegRatio = null,
        psRatio = null,
        analystTargetOneYear = null,
        lastUpdateEpochSec = null,
        sector = null,
        industry = null,
        country = null,
        exchange = null,
        currency = currency,
        dividendPerShare = null,
        exDividendDate = null,
        earningsDate = null,
        history = history,
        dividendHistory = emptyList(),
    )

    @Test
    fun buildIntradayPortfolioHistory_includesFundDailyNavMovementInShowAll() {
        val startDate = LocalDate.of(2026, 11, 25)
        val midDate = LocalDate.of(2026, 11, 28)
        val endDate = LocalDate.of(2026, 12, 1)
        val stock = holding(id = 1, symbol = "EVO.ST", shares = 10.0, buyPrice = 100.0, collection = "Portfolio")
        val fund = holding(id = 2, symbol = "SE0005188836", shares = 100.0, buyPrice = 500.0, collection = "Funds")

        val snapshots = mapOf(
            "EVO.ST" to snapshot("EVO.ST", "SEK", 110.0),
            "SE0005188836" to snapshot(
                "SE0005188836",
                "SEK",
                570.0,
                history = listOf(
                    StockHistoricalPoint(startDate, 500.0),
                    StockHistoricalPoint(midDate, 530.0),
                    StockHistoricalPoint(endDate, 570.0),
                ),
            ),
        )
        val intradayBySymbol = mapOf(
            "EVO.ST" to listOf(
                StockHistoricalPoint(startDate, 100.0, timestampEpochSec = 1_000L),
                StockHistoricalPoint(midDate, 105.0, timestampEpochSec = 2_000L),
                StockHistoricalPoint(endDate, 110.0, timestampEpochSec = 3_000L),
            ),
        )

        val curve = StockPortfolioValuationEngine.buildIntradayPortfolioHistory(
            holdings = listOf(stock, fund),
            snapshots = snapshots,
            intradayBySymbol = intradayBySymbol,
            preferredCurrency = "SEK",
            converter = StockCurrencyConverter(emptyMap()),
            dayOnly = false,
        )

        assertEquals(3, curve.size)
        // Start: stock 10*100 (1000) + fund 100*500 (50000) = 51000
        assertEquals(51_000.0, curve.first().close, 0.01)
        // End: stock 10*110 (1100) + fund 100*570 (57000) = 58100 -> total gain = +100 + +7000 = +7100!
        assertEquals(58_100.0, curve.last().close, 0.01)
        assertEquals(7_100.0, curve.last().close - curve.first().close, 0.01)
    }

    @Test
    fun buildIntradayPortfolioHistory_dayOnlyIncludesTodayVisibleT1FundAndMatchesOfficialStockMove() {
        val mon = LocalDate.of(2026, 11, 30)
        val tue = LocalDate.of(2026, 12, 1)
        val wed = LocalDate.of(2026, 12, 2)
        val wedEpoch = wed.atTime(16, 0).atZone(java.time.ZoneId.systemDefault()).toEpochSecond()

        val stock = holding(id = 1, symbol = "EVO.ST", shares = 10.0, buyPrice = 100.0, collection = "Portfolio")
        val visibleTodayFund = holding(id = 2, symbol = "SE0005188836", shares = 100.0, buyPrice = 500.0, collection = "Funds")
        val alreadySeenFund = holding(id = 3, symbol = "SE0004297927", shares = 10.0, buyPrice = 100.0, collection = "Funds")

        val snapshots = mapOf(
            // Official stock move: prevClose = 100.0 -> live = 98.0 (-2.0% => -20.0 SEK for 10 shares),
            // even though intraday 5m bars drifted slightly (100.5 -> 98.2).
            "EVO.ST" to snapshot("EVO.ST", "SEK", 98.0).copy(
                changePercent = -2.0,
                lastUpdateEpochSec = wedEpoch,
            ),
            // T-1 fund whose Tue NAV became visible on Wed: 600 -> 615 (+1500 SEK for 100 shares).
            "SE0005188836" to snapshot(
                "SE0005188836",
                "SEK",
                615.0,
                history = listOf(
                    StockHistoricalPoint(mon, 600.0),
                    StockHistoricalPoint(tue, 615.0),
                ),
            ).copy(changePercent = 2.5, earningsDate = tue, exchange = "Fund"),
            // Fund whose Tue NAV was already visible on Tue: must add 0 on Wed.
            "SE0004297927" to snapshot(
                "SE0004297927",
                "SEK",
                120.0,
                history = listOf(
                    StockHistoricalPoint(mon, 100.0),
                    StockHistoricalPoint(tue, 120.0),
                ),
            ).copy(changePercent = 20.0, earningsDate = tue, exchange = "Fund"),
        )
        val intradayBySymbol = mapOf(
            "EVO.ST" to listOf(
                StockHistoricalPoint(tue, 100.5, timestampEpochSec = wedEpoch - 86_400L),
                StockHistoricalPoint(wed, 99.0, timestampEpochSec = wedEpoch - 1_800L),
                StockHistoricalPoint(wed, 98.2, timestampEpochSec = wedEpoch),
            ),
        )
        val observations = mapOf(
            "SE0005188836" to FundNavObservation(priceDate = tue, visibleDate = wed),
            "SE0004297927" to FundNavObservation(priceDate = tue, visibleDate = tue),
        )

        val dayCurve = StockPortfolioValuationEngine.buildIntradayPortfolioHistory(
            holdings = listOf(stock, visibleTodayFund, alreadySeenFund),
            snapshots = snapshots,
            intradayBySymbol = intradayBySymbol,
            preferredCurrency = "SEK",
            converter = StockCurrencyConverter(emptyMap()),
            dayOnly = true,
            fundNavObservations = observations,
        )

        assertEquals(3, dayCurve.size)
        // Start: stock 10*100 (1000) + visibleTodayFund 100*600 (60000) + alreadySeenFund 10*120 (1200) = 62200
        assertEquals(62_200.0, dayCurve.first().close, 0.01)
        // End: stock 10*98 (980) + visibleTodayFund 100*615 (61500) + alreadySeenFund 10*120 (1200) = 63680
        // Total Today gain = -20 (stock) + +1500 (T-1 fund visible today) + 0 (already seen yesterday) = +1480!
        assertEquals(63_680.0, dayCurve.last().close, 0.01)
        assertEquals(1_480.0, dayCurve.last().close - dayCurve.first().close, 0.01)
    }

    private fun position(
        holding: StockHolding,
        snapshot: StockSnapshot,
        currentValue: Double,
        costBasis: Double,
        unrealizedPnL: Double,
        realizedPnL: Double = 0.0,
        dividendIncome: Double = 0.0,
    ) = StockPositionSummary(
        holding = holding,
        snapshot = snapshot,
        currentValue = currentValue,
        costBasis = costBasis,
        unrealizedPnL = unrealizedPnL,
        realizedPnL = realizedPnL,
        dividendIncome = dividendIncome,
    )
}
