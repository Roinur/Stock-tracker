package com.roinur.stocktracker.data.demo

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

internal data class StockGitHubDemoDataset(
    val holdings: List<StockHolding>,
    val transactions: List<StockTransaction>,
    val snapshots: Map<String, StockSnapshot>,
)

/**
 * Deterministic, completely synthetic neutral portfolio used when GitHub showcase mode
 * is toggled on by searching "github" in Holdings. Never persisted to disk or backups.
 */
internal fun buildStockGitHubDemoDataset(today: LocalDate = LocalDate.now()): StockGitHubDemoDataset {
    val addedAt = today.minusDays(390).toString() + "T09:30:00Z"
    val nowEpochSec = System.currentTimeMillis() / 1000L

    fun logo(domain: String) = "https://cdn.tickerlogos.com/$domain"

    fun buildCurve(
        startPrice: Double,
        endPrice: Double,
        seed: Int,
        volatility: Double,
        daysBack: Int = 420,
    ): List<StockHistoricalPoint> {
        val tradingDays = buildList {
            var cursor = today.minusDays(daysBack.toLong())
            while (!cursor.isAfter(today)) {
                if (cursor.dayOfWeek != DayOfWeek.SATURDAY && cursor.dayOfWeek != DayOfWeek.SUNDAY) {
                    add(cursor)
                }
                cursor = cursor.plusDays(1)
            }
        }
        val n = tradingDays.size.coerceAtLeast(2)
        val raw = DoubleArray(n) { i ->
            val t = i.toDouble() / (n - 1).toDouble()
            val trend = startPrice + (endPrice - startPrice) * t
            val wave1 = sin(t * 15.0 + seed * 1.7) * volatility * 0.55
            val wave2 = cos(t * 37.0 + seed * 2.9) * volatility * 0.28
            val wave3 = sin(t * 89.0 + seed * 4.3) * volatility * 0.17
            val taper = sin(t * Math.PI)
            (trend * (1.0 + (wave1 + wave2 + wave3) * (0.25 + 0.75 * taper))).coerceAtLeast(1.0)
        }
        raw[0] = startPrice
        raw[n - 1] = endPrice
        return tradingDays.mapIndexed { idx, date ->
            StockHistoricalPoint(
                date = date,
                close = (raw[idx] * 100.0).roundToLong() / 100.0,
            )
        }
    }

    fun priceNear(curve: List<StockHistoricalPoint>, daysAgo: Long): Pair<LocalDate, Double> {
        val target = today.minusDays(daysAgo)
        val point = curve.lastOrNull { !it.date.isAfter(target) } ?: curve.first()
        return point.date to point.close
    }

    fun quarterlyDividends(
        amountPerShare: Double,
        offsetsDays: List<Long> = listOf(330L, 240L, 150L, 60L),
    ): List<StockDividendEvent> = offsetsDays.map { d ->
        StockDividendEvent(date = today.minusDays(d), amountPerShare = amountPerShare)
    }

    fun quarterlyEarnings(
        baseEps: Double,
        surprises: List<Double> = listOf(4.2, 6.8, -1.5, 5.4),
    ): List<StockEarningsEvent> {
        val offsets = listOf(310L, 220L, 130L, 40L)
        val quarters = listOf("Q4", "Q1", "Q2", "Q3")
        return offsets.indices.map { i ->
            val est = ((baseEps * (0.94 + i * 0.03)) * 100.0).roundToLong() / 100.0
            val surprise = surprises[i % surprises.size]
            val actual = ((est * (1.0 + surprise / 100.0)) * 100.0).roundToLong() / 100.0
            StockEarningsEvent(
                date = today.minusDays(offsets[i]),
                fiscalQuarter = quarters[i],
                epsActual = actual,
                epsEstimate = est,
                surprisePercent = surprise,
            )
        }
    }

    val aaplCurve = buildCurve(186.0, 229.40, seed = 1, volatility = 0.065)
    val msftCurve = buildCurve(378.0, 462.80, seed = 2, volatility = 0.055)
    val nvdaCurve = buildCurve(104.0, 146.50, seed = 3, volatility = 0.115)
    val googlCurve = buildCurve(152.0, 184.20, seed = 4, volatility = 0.070)
    val amznCurve = buildCurve(174.0, 214.60, seed = 5, volatility = 0.075)
    val vooCurve = buildCurve(468.0, 548.90, seed = 6, volatility = 0.042)
    val costCurve = buildCurve(795.0, 912.30, seed = 7, volatility = 0.048)
    val nflxCurve = buildCurve(610.0, 785.00, seed = 8, volatility = 0.085)

    fun dayChangePct(curve: List<StockHistoricalPoint>): Double {
        if (curve.size < 2) return 0.0
        val prev = curve[curve.lastIndex - 1].close
        val curr = curve.last().close
        return if (prev > 0.0) ((curr - prev) / prev) * 100.0 else 0.0
    }

    val rawSnapshots = listOf(
        StockSnapshot(
            symbol = "AAPL.US",
            displaySymbol = "AAPL",
            name = "Apple Inc.",
            logoUrl = logo("apple.com"),
            price = aaplCurve.last().close,
            changePercent = dayChangePct(aaplCurve),
            trailingPeRatio = 31.4,
            forwardPeRatio = 28.2,
            pegRatio = 2.15,
            psRatio = 8.4,
            analystTargetOneYear = 248.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Technology",
            industry = "Consumer Electronics",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 1.00,
            exDividendDate = today.minusDays(60),
            earningsDate = today.plusDays(48),
            history = aaplCurve,
            dividendHistory = quarterlyDividends(0.25),
            earningsHistory = quarterlyEarnings(1.62, listOf(3.8, 5.1, 2.9, 4.6)),
        ),
        StockSnapshot(
            symbol = "MSFT.US",
            displaySymbol = "MSFT",
            name = "Microsoft Corporation",
            logoUrl = logo("microsoft.com"),
            price = msftCurve.last().close,
            changePercent = dayChangePct(msftCurve),
            trailingPeRatio = 34.8,
            forwardPeRatio = 30.1,
            pegRatio = 2.05,
            psRatio = 12.6,
            analystTargetOneYear = 505.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Technology",
            industry = "Software - Infrastructure",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 3.32,
            exDividendDate = today.minusDays(52),
            earningsDate = today.plusDays(55),
            history = msftCurve,
            dividendHistory = quarterlyDividends(0.83, listOf(322L, 232L, 142L, 52L)),
            earningsHistory = quarterlyEarnings(3.15, listOf(4.5, 6.2, 3.4, 5.8)),
        ),
        StockSnapshot(
            symbol = "NVDA.US",
            displaySymbol = "NVDA",
            name = "NVIDIA Corporation",
            logoUrl = logo("nvidia.com"),
            price = nvdaCurve.last().close,
            changePercent = dayChangePct(nvdaCurve),
            trailingPeRatio = 46.2,
            forwardPeRatio = 33.4,
            pegRatio = 1.18,
            psRatio = 24.5,
            analystTargetOneYear = 168.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Technology",
            industry = "Semiconductors",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 0.04,
            exDividendDate = today.minusDays(45),
            earningsDate = today.plusDays(62),
            history = nvdaCurve,
            dividendHistory = quarterlyDividends(0.01, listOf(315L, 225L, 135L, 45L)),
            earningsHistory = quarterlyEarnings(0.78, listOf(9.4, 7.6, 5.2, 8.1)),
        ),
        StockSnapshot(
            symbol = "GOOGL.US",
            displaySymbol = "GOOGL",
            name = "Alphabet Inc.",
            logoUrl = logo("abc.xyz"),
            price = googlCurve.last().close,
            changePercent = dayChangePct(googlCurve),
            trailingPeRatio = 22.8,
            forwardPeRatio = 19.6,
            pegRatio = 1.32,
            psRatio = 6.3,
            analystTargetOneYear = 208.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Communication Services",
            industry = "Internet Content & Information",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 0.80,
            exDividendDate = today.minusDays(58),
            earningsDate = today.plusDays(50),
            history = googlCurve,
            dividendHistory = quarterlyDividends(0.20, listOf(328L, 238L, 148L, 58L)),
            earningsHistory = quarterlyEarnings(2.04, listOf(5.6, 4.1, 7.2, 3.9)),
        ),
        StockSnapshot(
            symbol = "AMZN.US",
            displaySymbol = "AMZN",
            name = "Amazon.com, Inc.",
            logoUrl = logo("amazon.com"),
            price = amznCurve.last().close,
            changePercent = dayChangePct(amznCurve),
            trailingPeRatio = 38.5,
            forwardPeRatio = 31.2,
            pegRatio = 1.64,
            psRatio = 3.5,
            analystTargetOneYear = 242.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Consumer Cyclical",
            industry = "Internet Retail",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = today.plusDays(53),
            history = amznCurve,
            dividendHistory = emptyList(),
            earningsHistory = quarterlyEarnings(1.38, listOf(6.1, 8.4, -0.8, 7.3)),
        ),
        StockSnapshot(
            symbol = "VOO.US",
            displaySymbol = "VOO",
            name = "Vanguard S&P 500 ETF",
            logoUrl = logo("vanguard.com"),
            price = vooCurve.last().close,
            changePercent = dayChangePct(vooCurve),
            trailingPeRatio = 24.1,
            forwardPeRatio = 21.3,
            pegRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Index Fund",
            industry = "US Large Blend",
            country = "United States",
            exchange = "NYSE Arca",
            currency = "USD",
            dividendPerShare = 6.72,
            exDividendDate = today.minusDays(40),
            earningsDate = null,
            history = vooCurve,
            dividendHistory = quarterlyDividends(1.68, listOf(310L, 220L, 130L, 40L)),
            earningsHistory = emptyList(),
        ),
        StockSnapshot(
            symbol = "COST.US",
            displaySymbol = "COST",
            name = "Costco Wholesale Corp.",
            logoUrl = logo("costco.com"),
            price = costCurve.last().close,
            changePercent = dayChangePct(costCurve),
            trailingPeRatio = 51.2,
            forwardPeRatio = 46.8,
            pegRatio = 4.2,
            psRatio = 1.55,
            analystTargetOneYear = 960.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Consumer Defensive",
            industry = "Discount Stores",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = 4.64,
            exDividendDate = today.minusDays(35),
            earningsDate = today.plusDays(30),
            history = costCurve,
            dividendHistory = quarterlyDividends(1.16, listOf(305L, 215L, 125L, 35L)),
            earningsHistory = quarterlyEarnings(4.12, listOf(2.4, 3.1, 1.9, 3.8)),
        ),
        StockSnapshot(
            symbol = "NFLX.US",
            displaySymbol = "NFLX",
            name = "Netflix, Inc.",
            logoUrl = logo("netflix.com"),
            price = nflxCurve.last().close,
            changePercent = dayChangePct(nflxCurve),
            trailingPeRatio = 41.5,
            forwardPeRatio = 34.0,
            pegRatio = 1.52,
            psRatio = 8.9,
            analystTargetOneYear = 840.0,
            lastUpdateEpochSec = nowEpochSec,
            sector = "Communication Services",
            industry = "Entertainment",
            country = "United States",
            exchange = "NASDAQ",
            currency = "USD",
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = today.plusDays(44),
            history = nflxCurve,
            dividendHistory = emptyList(),
            earningsHistory = quarterlyEarnings(5.10, listOf(5.8, 4.9, 6.3, 4.1)),
        ),
    )
    val snapshots = rawSnapshots.associateBy { StockRepository.normalizeSymbol(it.symbol) }

    val holdings = listOf(
        StockHolding(
            id = 9001,
            symbol = "AAPL.US",
            shares = 18.0,
            buyPrice = 194.50,
            collectionName = "Portfolio",
            companyName = "Apple Inc.",
            rating = 5,
            pinned = true,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9002,
            symbol = "MSFT.US",
            shares = 10.0,
            buyPrice = 396.00,
            collectionName = "Portfolio",
            companyName = "Microsoft Corporation",
            rating = 5,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9003,
            symbol = "NVDA.US",
            shares = 22.0,
            buyPrice = 116.40,
            collectionName = "Portfolio",
            companyName = "NVIDIA Corporation",
            rating = 5,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9004,
            symbol = "GOOGL.US",
            shares = 15.0,
            buyPrice = 161.20,
            collectionName = "Portfolio",
            companyName = "Alphabet Inc.",
            rating = 4,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9005,
            symbol = "AMZN.US",
            shares = 14.0,
            buyPrice = 183.00,
            collectionName = "Portfolio",
            companyName = "Amazon.com, Inc.",
            rating = 4,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9006,
            symbol = "VOO.US",
            shares = 8.0,
            buyPrice = 486.00,
            collectionName = "Funds",
            companyName = "Vanguard S&P 500 ETF",
            rating = 5,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9007,
            symbol = "COST.US",
            shares = 0.0,
            buyPrice = 0.0,
            collectionName = "Watchlist",
            companyName = "Costco Wholesale Corp.",
            rating = 4,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9008,
            symbol = "NFLX.US",
            shares = 0.0,
            buyPrice = 635.00,
            collectionName = "Portfolio",
            companyName = "Netflix, Inc.",
            rating = 4,
            pinned = false,
            addedAt = addedAt,
        ),
        StockHolding(
            id = 9009,
            symbol = buildCashSymbol(9009, "USD"),
            shares = 4500.0,
            buyPrice = 1.0,
            collectionName = "Cash",
            companyName = "High-Yield Savings",
            sourceName = "Demo Bank",
            notes = "Emergency reserve",
            cashInterestRatePercent = 3.85,
            cashInterestCadence = CashInterestCadence.YEARLY,
            cashInterestCompound = true,
            rating = 0,
            pinned = false,
            addedAt = today.minusDays(240).toString() + "T09:00:00Z",
        ),
    )

    var nextTxId = 90001
    val transactions = buildList {
        fun addTx(
            holdingId: Int,
            type: StockTransactionType,
            shares: Double,
            curve: List<StockHistoricalPoint>,
            daysAgo: Long,
            priceOverride: Double? = null,
        ) {
            val (d, p) = priceNear(curve, daysAgo)
            add(
                StockTransaction(
                    id = nextTxId++,
                    holdingId = holdingId,
                    type = type,
                    shares = shares,
                    price = priceOverride ?: p,
                    date = d,
                    fees = 0.0,
                    createdAt = d.toString() + "T14:30:00Z",
                    settlementCurrency = "USD",
                    settlementFxRate = 1.0,
                )
            )
        }

        // AAPL: 12 + 6 = 18 shares
        addTx(9001, StockTransactionType.BUY, 12.0, aaplCurve, 340)
        addTx(9001, StockTransactionType.BUY, 6.0, aaplCurve, 145)

        // MSFT: 8 + 4 - 2 = 10 shares
        addTx(9002, StockTransactionType.BUY, 8.0, msftCurve, 320)
        addTx(9002, StockTransactionType.BUY, 4.0, msftCurve, 190)
        addTx(9002, StockTransactionType.SELL, 2.0, msftCurve, 55)

        // NVDA: 16 + 10 - 4 = 22 shares
        addTx(9003, StockTransactionType.BUY, 16.0, nvdaCurve, 300)
        addTx(9003, StockTransactionType.BUY, 10.0, nvdaCurve, 160)
        addTx(9003, StockTransactionType.SELL, 4.0, nvdaCurve, 42)

        // GOOGL: 10 + 5 = 15 shares
        addTx(9004, StockTransactionType.BUY, 10.0, googlCurve, 285)
        addTx(9004, StockTransactionType.BUY, 5.0, googlCurve, 95)

        // AMZN: 9 + 5 = 14 shares
        addTx(9005, StockTransactionType.BUY, 9.0, amznCurve, 270)
        addTx(9005, StockTransactionType.BUY, 5.0, amznCurve, 80)

        // VOO: 5 + 3 = 8 shares
        addTx(9006, StockTransactionType.BUY, 5.0, vooCurve, 310)
        addTx(9006, StockTransactionType.BUY, 3.0, vooCurve, 120)

        // NFLX (Closed): bought 3, sold 3 for realized gain
        addTx(9008, StockTransactionType.BUY, 3.0, nflxCurve, 290)
        addTx(9008, StockTransactionType.SELL, 3.0, nflxCurve, 65)
    }

    return StockGitHubDemoDataset(
        holdings = holdings,
        transactions = transactions,
        snapshots = snapshots,
    )
}
