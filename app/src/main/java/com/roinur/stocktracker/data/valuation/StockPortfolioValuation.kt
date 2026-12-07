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

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ConvertedMoney(
    val amount: Double,
    val currency: String?,
    val converted: Boolean,
    val missingRateForCurrency: String? = null,
)

data class StockValuedPosition(
    val position: StockPositionSummary,
    val sourceCurrency: String?,
    val converted: Boolean,
    val currentValue: Double,
    val costBasis: Double,
    val unrealizedPnL: Double,
    val realizedPnL: Double,
    val dividendIncome: Double,
    val averageCost: Double = if (position.holding.shares > 0.0) costBasis / position.holding.shares else 0.0,
    val settlementCurrency: String? = null,
    val usesHistoricalFx: Boolean = false,
)

data class StockPortfolioValuation(
    val targetCurrency: String?,
    val positions: List<StockValuedPosition>,
    val totalValue: Double,
    val totalCostBasis: Double,
    val totalUnrealizedPnL: Double,
    val totalRealizedPnL: Double,
    val totalDividendIncome: Double,
    val stockDividendIncome: Double,
    val cashInterestIncome: Double,
    val unconvertedCurrencies: Set<String>,
) {
    private val byHoldingId: Map<Int, StockValuedPosition> = positions.associateBy { it.position.holding.id }

    fun valuedPosition(holdingId: Int): StockValuedPosition? = byHoldingId[holdingId]

    fun allocationValue(holdingId: Int): Double {
        val valued = byHoldingId[holdingId] ?: return 0.0
        return if (valued.converted) valued.currentValue.coerceAtLeast(0.0) else 0.0
    }
}

class StockCurrencyConverter(
    rawExchangeRates: Map<String, Double>,
    rawHistoricalRates: Map<String, List<StockHistoricalPoint>> = emptyMap(),
) {
    private val exchangeRates: Map<String, Double> = buildMap {
        rawExchangeRates.forEach { (key, value) ->
            if (!value.isFinite() || value <= 0.0) return@forEach
            val parts = key.split("->")
            if (parts.size != 2) return@forEach
            val from = normalizeCurrencyCode(parts[0]) ?: return@forEach
            val to = normalizeCurrencyCode(parts[1]) ?: return@forEach
            if (from != to) {
                put("$from->$to", value)
            }
        }
    }

    private val historicalRates: Map<String, List<StockHistoricalPoint>> = buildMap {
        rawHistoricalRates.forEach { (key, points) ->
            val parts = key.split("->")
            if (parts.size != 2) return@forEach
            val from = normalizeCurrencyCode(parts[0]) ?: return@forEach
            val to = normalizeCurrencyCode(parts[1]) ?: return@forEach
            if (from == to) return@forEach
            val cleaned = cleanAndSortHistoryPoints(points)
            if (cleaned.isNotEmpty()) {
                put("$from->$to", cleaned)
            }
        }
    }

    fun resolveRate(fromCurrency: String?, toCurrency: String?): Double? {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (from == null || to == null || from == to) return 1.0

        directOrInverse(from, to)?.let { return it }

        for (pivot in PIVOT_CURRENCIES) {
            if (pivot == from || pivot == to) continue
            val firstLeg = directOrInverse(from, pivot) ?: continue
            val secondLeg = directOrInverse(pivot, to) ?: continue
            val cross = firstLeg * secondLeg
            if (cross.isFinite() && cross > 0.0) return cross
        }
        return null
    }

    /**
     * Resolves the FX rate on [date] (falling back to the nearest earlier trading day,
     * earliest available point, or current spot rate if historical data is unavailable).
     */
    fun resolveRateOnDate(fromCurrency: String?, toCurrency: String?, date: LocalDate): Double? {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (from == null || to == null || from == to) return 1.0

        directOrInverseOnDate(from, to, date)?.let { return it }

        for (pivot in PIVOT_CURRENCIES) {
            if (pivot == from || pivot == to) continue
            val firstLeg = directOrInverseOnDate(from, pivot, date) ?: continue
            val secondLeg = directOrInverseOnDate(pivot, to, date) ?: continue
            val cross = firstLeg * secondLeg
            if (cross.isFinite() && cross > 0.0) return cross
        }

        return resolveRate(from, to)
    }

    fun hasHistoricalRate(fromCurrency: String?, toCurrency: String?): Boolean {
        val from = normalizeCurrencyCode(fromCurrency) ?: return false
        val to = normalizeCurrencyCode(toCurrency) ?: return false
        if (from == to) return true
        if (historicalRates.containsKey("$from->$to") || historicalRates.containsKey("$to->$from")) return true
        return PIVOT_CURRENCIES.any { pivot ->
            pivot != from && pivot != to &&
                (historicalRates.containsKey("$from->$pivot") || historicalRates.containsKey("$pivot->$from")) &&
                (historicalRates.containsKey("$pivot->$to") || historicalRates.containsKey("$to->$pivot"))
        }
    }

    fun convert(amount: Double, fromCurrency: String?, targetCurrency: String?): ConvertedMoney {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(targetCurrency)
        if (!amount.isFinite()) {
            return ConvertedMoney(
                amount = amount,
                currency = to ?: from,
                converted = false,
                missingRateForCurrency = from,
            )
        }
        if (to == null || from == null || from == to) {
            return ConvertedMoney(
                amount = amount,
                currency = to ?: from,
                converted = true,
            )
        }
        val rate = resolveRate(from, to)
        return if (rate != null && rate.isFinite() && rate > 0.0) {
            ConvertedMoney(
                amount = amount * rate,
                currency = to,
                converted = true,
            )
        } else {
            ConvertedMoney(
                amount = amount,
                currency = from,
                converted = false,
                missingRateForCurrency = from,
            )
        }
    }

    private fun directOrInverse(from: String, to: String): Double? {
        exchangeRates["$from->$to"]?.takeIf { it.isFinite() && it > 0.0 }?.let { return it }
        exchangeRates["$to->$from"]?.takeIf { it.isFinite() && it > 0.0 }?.let { return 1.0 / it }
        historicalRates["$from->$to"]?.lastOrNull()?.close?.takeIf { it.isFinite() && it > 0.0 }?.let { return it }
        historicalRates["$to->$from"]?.lastOrNull()?.close?.takeIf { it.isFinite() && it > 0.0 }?.let { return 1.0 / it }
        return null
    }

    private fun directOrInverseOnDate(from: String, to: String, date: LocalDate): Double? {
        historicalRates["$from->$to"]?.let { series ->
            lookupCloseOnOrBefore(series, date)?.let { return it }
        }
        historicalRates["$to->$from"]?.let { series ->
            lookupCloseOnOrBefore(series, date)?.takeIf { it > 0.0 }?.let { return 1.0 / it }
        }
        return null
    }

    internal fun resolveRatesForSortedDates(
        fromCurrency: String?,
        toCurrency: String?,
        sortedDates: List<LocalDate>,
    ): DoubleArray? {
        if (sortedDates.isEmpty()) return DoubleArray(0)
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (from == null || to == null || from == to) {
            return DoubleArray(sortedDates.size) { 1.0 }
        }

        historicalRates["$from->$to"]?.let { series ->
            return evaluateSingleLegForSortedDates(series, invert = false, sortedDates = sortedDates)
        }
        historicalRates["$to->$from"]?.let { series ->
            return evaluateSingleLegForSortedDates(series, invert = true, sortedDates = sortedDates)
        }

        for (pivot in PIVOT_CURRENCIES) {
            if (pivot == from || pivot == to) continue
            val leg1Direct = historicalRates["$from->$pivot"]
            val leg1Inverse = if (leg1Direct == null) historicalRates["$pivot->$from"] else null
            if (leg1Direct == null && leg1Inverse == null) continue

            val leg2Direct = historicalRates["$pivot->$to"]
            val leg2Inverse = if (leg2Direct == null) historicalRates["$to->$pivot"] else null
            if (leg2Direct == null && leg2Inverse == null) continue

            val leg1Series = leg1Direct ?: leg1Inverse!!
            val leg1Invert = leg1Direct == null
            val leg2Series = leg2Direct ?: leg2Inverse!!
            val leg2Invert = leg2Direct == null

            val out = DoubleArray(sortedDates.size)
            var idx1 = 0
            var idx2 = 0
            var fallbackSpot: Double? = null
            var fallbackResolved = false
            for (i in sortedDates.indices) {
                val date = sortedDates[i]
                while (idx1 + 1 < leg1Series.size && !leg1Series[idx1 + 1].date.isAfter(date)) {
                    idx1++
                }
                while (idx2 + 1 < leg2Series.size && !leg2Series[idx2 + 1].date.isAfter(date)) {
                    idx2++
                }
                val v1 = leg1Series[idx1].close
                val v2 = leg2Series[idx2].close
                val r1 = if (leg1Invert) 1.0 / v1 else v1
                val r2 = if (leg2Invert) 1.0 / v2 else v2
                val cross = r1 * r2
                if (cross.isFinite() && cross > 0.0) {
                    out[i] = cross
                } else {
                    if (!fallbackResolved) {
                        fallbackSpot = resolveRate(from, to)
                        fallbackResolved = true
                    }
                    out[i] = fallbackSpot ?: return null
                }
            }
            return out
        }

        val spot = resolveRate(from, to) ?: return null
        return DoubleArray(sortedDates.size) { spot }
    }

    private fun evaluateSingleLegForSortedDates(
        series: List<StockHistoricalPoint>,
        invert: Boolean,
        sortedDates: List<LocalDate>,
    ): DoubleArray {
        val out = DoubleArray(sortedDates.size)
        var idx = 0
        for (i in sortedDates.indices) {
            val date = sortedDates[i]
            while (idx + 1 < series.size && !series[idx + 1].date.isAfter(date)) {
                idx++
            }
            val close = series[idx].close
            out[i] = if (invert) 1.0 / close else close
        }
        return out
    }

    private fun lookupCloseOnOrBefore(series: List<StockHistoricalPoint>, date: LocalDate): Double? {
        if (series.isEmpty()) return null
        // Binary search for last index with pt.date <= date
        var low = 0
        var high = series.lastIndex
        var best = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (!series[mid].date.isAfter(date)) {
                best = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        val point = if (best >= 0) series[best] else series.first()
        return point.close.takeIf { it.isFinite() && it > 0.0 }
    }

    companion object {
        private val PIVOT_CURRENCIES = listOf("USD", "SEK", "EUR")

        fun normalizeCurrencyCode(raw: String?): String? {
            return raw?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        }

        internal fun cleanAndSortHistoryPoints(points: List<StockHistoricalPoint>): List<StockHistoricalPoint> {
            if (points.isEmpty()) return emptyList()
            var prevDate: LocalDate? = null
            var cleanAndSorted = true
            for (i in points.indices) {
                val pt = points[i]
                if (!pt.close.isFinite() || pt.close <= 0.0) {
                    cleanAndSorted = false
                    break
                }
                if (prevDate != null && pt.date.isBefore(prevDate)) {
                    cleanAndSorted = false
                    break
                }
                prevDate = pt.date
            }
            if (cleanAndSorted) return points
            return points
                .filter { it.close.isFinite() && it.close > 0.0 }
                .sortedBy(StockHistoricalPoint::date)
        }
    }
}

object StockPortfolioValuationEngine {
    fun inferCurrency(symbol: String, snapshotCurrency: String?): String? {
        StockCurrencyConverter.normalizeCurrencyCode(snapshotCurrency)?.let { return it }
        val normalized = StockRepository.normalizeSymbol(symbol)
        if (normalized.startsWith("CASH.")) {
            val code = normalized.removePrefix("CASH.").substringBefore(".")
            if (code.length == 3 && code.all { it.isLetter() }) {
                return code.uppercase(Locale.US)
            }
        }
        if (StockRepository.looksLikeIsin(normalized)) {
            return when {
                normalized.startsWith("SE") -> "SEK"
                normalized.startsWith("US") -> "USD"
                normalized.startsWith("NO") -> "NOK"
                normalized.startsWith("DK") -> "DKK"
                normalized.startsWith("GB") -> "GBP"
                else -> null
            }
        }
        return when (normalized.substringAfter('.', "")) {
            "ST", "STO", "XSTO", "OMX", "OMXSTO" -> "SEK"
            "US", "NYSE", "NASDAQ" -> "USD"
            else -> null
        }
    }

    fun resolveTargetCurrency(
        positions: List<StockPositionSummary>,
        preferredCurrency: String?,
    ): String? {
        StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)?.let { return it }
        val activePositions = positions.filter { it.holding.shares > 0.0 || it.currentValue > 0.0 }
            .ifEmpty { positions }
        val currencyCounts = linkedMapOf<String, Int>()
        activePositions.forEach { position ->
            val code = inferCurrency(position.holding.symbol, position.snapshot?.currency) ?: return@forEach
            currencyCounts[code] = (currencyCounts[code] ?: 0) + 1
        }
        if (currencyCounts.isEmpty()) return null
        if (currencyCounts.size == 1) return currencyCounts.keys.first()
        return currencyCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy {
                        when (it.key) {
                            "SEK" -> 0
                            "USD" -> 1
                            "EUR" -> 2
                            else -> 3
                        }
                    }
                    .thenBy { it.key }
            )
            .first()
            .key
    }

    fun evaluatePortfolio(
        positions: List<StockPositionSummary>,
        preferredCurrency: String?,
        converter: StockCurrencyConverter,
        isCashPosition: (StockPositionSummary) -> Boolean = { isCashSymbolCompat(it.holding.symbol) },
        transactionsByHoldingId: Map<Int, List<StockTransaction>> = emptyMap(),
        defaultSettlementCurrency: String? = null,
    ): StockPortfolioValuation {
        val targetCurrency = resolveTargetCurrency(positions, preferredCurrency)
        val normalizedDefaultSettlement = StockCurrencyConverter.normalizeCurrencyCode(defaultSettlementCurrency)
        val missingCurrencies = linkedSetOf<String>()
        val valuedPositions = positions.map { position ->
            val sourceCurrency = inferCurrency(position.holding.symbol, position.snapshot?.currency)
            val isCash = isCashPosition(position)
            val holdingTx = if (isCash) emptyList() else transactionsByHoldingId[position.holding.id].orEmpty()
            val explicitSettlement = holdingTx
                .mapNotNull { StockCurrencyConverter.normalizeCurrencyCode(it.settlementCurrency) }
                .lastOrNull()
            val effectiveSettlement = explicitSettlement ?: normalizedDefaultSettlement
            val needsTxFxReplay = !isCash &&
                holdingTx.isNotEmpty() &&
                sourceCurrency != null &&
                targetCurrency != null &&
                (sourceCurrency != targetCurrency || (effectiveSettlement != null && effectiveSettlement != sourceCurrency))

            if (needsTxFxReplay) {
                val replayed = evaluatePositionWithHistoricalFx(
                    position = position,
                    sourceCurrency = sourceCurrency!!,
                    targetCurrency = targetCurrency!!,
                    transactions = holdingTx,
                    converter = converter,
                    defaultSettlementCurrency = normalizedDefaultSettlement,
                )
                if (replayed != null) {
                    return@map replayed
                }
            }

            val convertedValue = converter.convert(position.currentValue, sourceCurrency, targetCurrency)
            val convertedCost = converter.convert(position.costBasis, sourceCurrency, targetCurrency)
            val convertedUnrealized = converter.convert(position.unrealizedPnL, sourceCurrency, targetCurrency)
            val convertedRealized = converter.convert(position.realizedPnL, sourceCurrency, targetCurrency)
            val convertedDividend = converter.convert(position.dividendIncome, sourceCurrency, targetCurrency)
            val allConverted = convertedValue.converted &&
                convertedCost.converted &&
                convertedUnrealized.converted &&
                convertedRealized.converted &&
                convertedDividend.converted
            if (!allConverted) {
                convertedValue.missingRateForCurrency?.let { missingCurrencies += it }
            }
            val finalCost = if (allConverted) convertedCost.amount.coerceAtLeast(0.0) else 0.0
            val shares = position.holding.shares
            StockValuedPosition(
                position = position,
                sourceCurrency = sourceCurrency,
                converted = allConverted,
                currentValue = if (allConverted) convertedValue.amount else 0.0,
                costBasis = finalCost,
                unrealizedPnL = if (allConverted) convertedUnrealized.amount else 0.0,
                realizedPnL = if (allConverted) convertedRealized.amount else 0.0,
                dividendIncome = if (allConverted) convertedDividend.amount else 0.0,
                averageCost = if (allConverted && shares > 0.0) finalCost / shares else 0.0,
                settlementCurrency = explicitSettlement,
                usesHistoricalFx = false,
            )
        }
        val included = valuedPositions.filter { it.converted }
        val cashInterest = included
            .filter { isCashPosition(it.position) }
            .sumOf { it.dividendIncome }
            .coerceAtLeast(0.0)
        val stockDividends = included
            .filterNot { isCashPosition(it.position) }
            .sumOf { it.dividendIncome }
            .coerceAtLeast(0.0)

        return StockPortfolioValuation(
            targetCurrency = targetCurrency,
            positions = valuedPositions,
            totalValue = included.sumOf { it.currentValue }.coerceAtLeast(0.0),
            totalCostBasis = included.sumOf { it.costBasis }.coerceAtLeast(0.0),
            totalUnrealizedPnL = included.sumOf { it.unrealizedPnL },
            totalRealizedPnL = included.sumOf { it.realizedPnL },
            totalDividendIncome = included.sumOf { it.dividendIncome },
            stockDividendIncome = stockDividends,
            cashInterestIncome = cashInterest,
            unconvertedCurrencies = missingCurrencies.toSet(),
        )
    }

    /**
     * Replays a holding's transactions (including auto-dividends when provided) using historical FX
     * on each trade date. If a transaction specifies a settlement currency (e.g., paid in SEK for a
     * USD stock), its cost is anchored in that settlement currency on the trade date and converted
     * to [targetCurrency] at today's spot FX rate so % return stays consistent across display currencies.
     */
    private fun evaluatePositionWithHistoricalFx(
        position: StockPositionSummary,
        sourceCurrency: String,
        targetCurrency: String,
        transactions: List<StockTransaction>,
        converter: StockCurrencyConverter,
        defaultSettlementCurrency: String? = null,
    ): StockValuedPosition? {
        val spotNativeToTarget = converter.resolveRate(sourceCurrency, targetCurrency) ?: return null
        val ordered = transactions.sortedWith(
            compareBy<StockTransaction> { it.date }
                .thenBy {
                    when (it.type) {
                        StockTransactionType.DIVIDEND -> 0
                        StockTransactionType.BUY -> 1
                        StockTransactionType.SELL -> 2
                    }
                }
                .thenBy { it.id }
        )
        val hasHistoricalSourceToTarget = converter.hasHistoricalRate(sourceCurrency, targetCurrency)
        val settlementToTargetCache = hashMapOf<String, Double>()
        var missingSettlementTarget = false

        fun resolveSettlementToTarget(settlement: String): Double? {
            settlementToTargetCache[settlement]?.let { return it }
            if (missingSettlementTarget) return null
            val rate = converter.resolveRate(settlement, targetCurrency)
            if (rate == null) {
                missingSettlementTarget = true
                return null
            }
            settlementToTargetCache[settlement] = rate
            return rate
        }

        fun txFactorToTarget(tx: StockTransaction, settlement: String?): Double? {
            if (settlement != null) {
                val nativeToSettlement = if (settlement == sourceCurrency) {
                    1.0
                } else {
                    tx.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 }
                        ?: converter.resolveRateOnDate(sourceCurrency, settlement, tx.date)
                        ?: return null
                }
                val settlementToTarget = resolveSettlementToTarget(settlement) ?: return null
                return nativeToSettlement * settlementToTarget
            }
            return converter.resolveRateOnDate(sourceCurrency, targetCurrency, tx.date)
        }

        var sharesHeld = 0.0
        var totalCostInTarget = 0.0
        var realizedPnLInTarget = 0.0
        var dividendIncomeInTarget = 0.0
        var resolvedSettlement: String? = defaultSettlementCurrency
        var anyHistorical = false

        for (tx in ordered) {
            val txSettlement = StockCurrencyConverter.normalizeCurrencyCode(tx.settlementCurrency)
                ?: defaultSettlementCurrency
            val factor = txFactorToTarget(tx, txSettlement) ?: return null
            if (txSettlement != null) {
                resolvedSettlement = txSettlement
                if (txSettlement != sourceCurrency) {
                    anyHistorical = true
                }
            } else if (hasHistoricalSourceToTarget) {
                anyHistorical = true
            }

            when (tx.type) {
                StockTransactionType.BUY -> {
                    totalCostInTarget += ((tx.shares * tx.price) + tx.fees) * factor
                    sharesHeld += tx.shares
                }
                StockTransactionType.SELL -> {
                    val avgCostBeforeSell = if (sharesHeld > 0.0) totalCostInTarget / sharesHeld else 0.0
                    val proceedsInTarget = ((tx.shares * tx.price) - tx.fees) * factor
                    val costRemoved = avgCostBeforeSell * tx.shares
                    realizedPnLInTarget += proceedsInTarget - costRemoved
                    sharesHeld = (sharesHeld - tx.shares).coerceAtLeast(0.0)
                    totalCostInTarget = (totalCostInTarget - costRemoved).coerceAtLeast(0.0)
                    if (sharesHeld <= 0.0000001) {
                        sharesHeld = 0.0
                        totalCostInTarget = 0.0
                    }
                }
                StockTransactionType.DIVIDEND -> {
                    val divInTarget = (tx.shares * tx.price).coerceAtLeast(0.0) * factor
                    dividendIncomeInTarget += divInTarget
                    realizedPnLInTarget += divInTarget
                }
            }
        }

        val currentValueInTarget = position.currentValue * spotNativeToTarget
        val finalCost = totalCostInTarget.coerceAtLeast(0.0)
        val unrealizedInTarget = if (position.holding.shares > 0.0) {
            currentValueInTarget - finalCost
        } else {
            0.0
        }
        val averageCost = if (position.holding.shares > 0.0) finalCost / position.holding.shares else 0.0

        return StockValuedPosition(
            position = position,
            sourceCurrency = sourceCurrency,
            converted = true,
            currentValue = currentValueInTarget,
            costBasis = finalCost,
            unrealizedPnL = unrealizedInTarget,
            realizedPnL = realizedPnLInTarget,
            dividendIncome = dividendIncomeInTarget,
            averageCost = averageCost,
            settlementCurrency = resolvedSettlement,
            usesHistoricalFx = anyHistorical,
        )
    }

    fun buildPortfolioHistory(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        transactions: List<StockTransaction>,
        preferredCurrency: String?,
        converter: StockCurrencyConverter,
    ): List<StockHistoricalPoint> {
        return buildPortfolioReturnHistory(
            holdings = holdings,
            snapshots = snapshots,
            transactions = transactions,
            preferredCurrency = preferredCurrency,
            converter = converter,
        ).map { point ->
            StockHistoricalPoint(date = point.date, close = point.value)
        }
    }

    /**
     * Builds daily portfolio valuation + Time-Weighted Return (TWR) index history.
     *
     * [StockPortfolioPoint.returnIndex] starts at 100.0 on the first invested date and chain-links
     * daily market & FX returns (plus recorded dividends) while neutralizing deposits and withdrawals
     * so adding or removing capital never creates fake spikes or drops on the return chart.
     */
    fun buildPortfolioReturnHistory(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        transactions: List<StockTransaction>,
        preferredCurrency: String?,
        converter: StockCurrencyConverter,
    ): List<StockPortfolioPoint> {
        if (holdings.isEmpty()) return emptyList()
        val targetCurrency = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
            ?: resolveTargetCurrency(
                positions = holdings.map { holding ->
                    val snapshot = snapshots[StockRepository.normalizeSymbol(holding.symbol)]
                    StockPositionSummary(
                        holding = holding,
                        snapshot = snapshot,
                        currentValue = (snapshot?.price ?: holding.buyPrice) * holding.shares,
                        costBasis = holding.buyPrice * holding.shares,
                        unrealizedPnL = 0.0,
                        realizedPnL = 0.0,
                        dividendIncome = 0.0,
                    )
                },
                preferredCurrency = null,
            )
        val transactionsByHoldingId = transactions.groupBy(StockTransaction::holdingId)

        data class PositionHistorySeries(
            val holdingId: Int,
            val shareSchedule: ShareSchedule,
            val history: List<StockHistoricalPoint>,
            val fallbackPrice: Double,
            val sourceCurrency: String?,
            val fallbackFxRate: Double,
        )

        val seriesList = holdings.mapNotNull { holding ->
            val normalized = StockRepository.normalizeSymbol(holding.symbol)
            val snapshot = snapshots[normalized]
            val sourceCurrency = inferCurrency(holding.symbol, snapshot?.currency)
            val fxRate = converter.resolveRate(sourceCurrency, targetCurrency) ?: return@mapNotNull null
            val holdingTx = transactionsByHoldingId[holding.id].orEmpty()
                .filter { it.type == StockTransactionType.BUY || it.type == StockTransactionType.SELL }
            val schedule = buildShareSchedule(holding, holdingTx)
            if (!schedule.hasPositiveSharesEver) return@mapNotNull null

            val marketHistory = StockCurrencyConverter.cleanAndSortHistoryPoints(snapshot?.history.orEmpty())
            val txFallbackHistory = if (marketHistory.isEmpty()) {
                holdingTx
                    .filter { it.price.isFinite() && it.price > 0.0 }
                    .sortedBy(StockTransaction::date)
                    .groupBy(StockTransaction::date)
                    .map { (date, txs) -> StockHistoricalPoint(date = date, close = txs.last().price) }
                    .sortedBy(StockHistoricalPoint::date)
            } else {
                emptyList()
            }
            val sortedHistory = marketHistory.ifEmpty { txFallbackHistory }
            val fallbackPrice = snapshot?.price?.takeIf { it.isFinite() && it > 0.0 }
                ?: holding.buyPrice.takeIf { it.isFinite() && it > 0.0 }
                ?: holdingTx.lastOrNull { it.price.isFinite() && it.price > 0.0 }?.price
                ?: 0.0
            if (sortedHistory.isEmpty() && fallbackPrice <= 0.0) return@mapNotNull null

            PositionHistorySeries(
                holdingId = holding.id,
                shareSchedule = schedule,
                history = sortedHistory,
                fallbackPrice = fallbackPrice,
                sourceCurrency = sourceCurrency,
                fallbackFxRate = fxRate,
            )
        }
        if (seriesList.isEmpty()) return emptyList()

        val seriesByHoldingId = seriesList.associateBy { it.holdingId }
        val dividendsByDate = hashMapOf<LocalDate, Double>()
        transactions.forEach { tx ->
            if (tx.type != StockTransactionType.DIVIDEND) return@forEach
            val series = seriesByHoldingId[tx.holdingId] ?: return@forEach
            val rawAmount = (tx.shares * tx.price).coerceAtLeast(0.0)
            if (rawAmount <= 0.0 || !rawAmount.isFinite()) return@forEach
            val fx = converter.resolveRateOnDate(series.sourceCurrency, targetCurrency, tx.date)
                ?: series.fallbackFxRate
            dividendsByDate[tx.date] = (dividendsByDate[tx.date] ?: 0.0) + (rawAmount * fx)
        }

        val dateSet = HashSet<LocalDate>()
        var minMarketDate: LocalDate? = null
        var maxMarketDate: LocalDate? = null
        for (series in seriesList) {
            val hist = series.history
            if (hist.isEmpty()) continue
            val firstDate = hist.first().date
            val lastDate = hist.last().date
            if (minMarketDate == null || firstDate.isBefore(minMarketDate)) {
                minMarketDate = firstDate
            }
            if (maxMarketDate == null || lastDate.isAfter(maxMarketDate)) {
                maxMarketDate = lastDate
            }
            for (pt in hist) {
                dateSet.add(pt.date)
            }
        }
        for (series in seriesList) {
            for (date in series.shareSchedule.changeDates) {
                if (minMarketDate == null || (!date.isBefore(minMarketDate) && (maxMarketDate == null || !date.isAfter(maxMarketDate)))) {
                    dateSet.add(date)
                }
            }
        }
        if (dateSet.isEmpty()) return emptyList()
        val allDates = dateSet.sorted()

        val fxRatesByCurrency = hashMapOf<String?, DoubleArray?>()
        val seriesFxRates = Array(seriesList.size) { index ->
            val sourceCurrency = seriesList[index].sourceCurrency
            if (fxRatesByCurrency.containsKey(sourceCurrency)) {
                fxRatesByCurrency[sourceCurrency]
            } else {
                val computed = converter.resolveRatesForSortedDates(sourceCurrency, targetCurrency, allDates)
                fxRatesByCurrency[sourceCurrency] = computed
                computed
            }
        }

        val result = ArrayList<StockPortfolioPoint>(allDates.size)
        val prevShares = DoubleArray(seriesList.size)
        val priceCursors = IntArray(seriesList.size)
        val shareCursors = IntArray(seriesList.size) { -1 }
        var prevTotal = 0.0
        var started = false
        var twrIndex = 100.0
        var cumulativeNetFlow = 0.0

        for (dayIdx in allDates.indices) {
            val date = allDates[dayIdx]
            var todayTotal = 0.0
            var prevHoldingsAtTodayPrice = 0.0
            for (i in seriesList.indices) {
                val series = seriesList[i]
                val currShares = series.shareSchedule.sharesAtAscending(date, shareCursors, i)
                val pPrev = prevShares[i]
                if (currShares > 0.0000001 || pPrev > 0.0000001) {
                    val fxOnDate = seriesFxRates[i]?.get(dayIdx) ?: series.fallbackFxRate
                    val hist = series.history
                    val price = if (hist.isEmpty()) {
                        series.fallbackPrice
                    } else {
                        var cursor = priceCursors[i]
                        while (cursor + 1 < hist.size && !hist[cursor + 1].date.isAfter(date)) {
                            cursor++
                        }
                        priceCursors[i] = cursor
                        hist[cursor].close
                    }
                    val unitVal = price * fxOnDate
                    if (currShares > 0.0000001) {
                        todayTotal += unitVal * currShares
                    }
                    if (pPrev > 0.0000001) {
                        prevHoldingsAtTodayPrice += unitVal * pPrev
                    }
                }
                prevShares[i] = currShares
            }

            if (!started) {
                if (todayTotal > 0.0000001) {
                    started = true
                    twrIndex = 100.0
                    cumulativeNetFlow = todayTotal
                    result.add(
                        StockPortfolioPoint(
                            date = date,
                            value = todayTotal,
                            returnIndex = twrIndex,
                            cumulativeNetFlow = cumulativeNetFlow,
                        )
                    )
                }
                prevTotal = todayTotal
            } else {
                val dailyFlow = todayTotal - prevHoldingsAtTodayPrice
                val divToday = if (dividendsByDate.isNotEmpty()) dividendsByDate[date] ?: 0.0 else 0.0
                if (prevTotal > 0.0000001) {
                    val dailyFactor = (prevHoldingsAtTodayPrice + divToday) / prevTotal
                    if (dailyFactor.isFinite() && dailyFactor > 0.0) {
                        twrIndex *= dailyFactor
                    }
                }
                cumulativeNetFlow += dailyFlow
                result.add(
                    StockPortfolioPoint(
                        date = date,
                        value = todayTotal,
                        returnIndex = twrIndex,
                        cumulativeNetFlow = cumulativeNetFlow,
                    )
                )
                prevTotal = todayTotal
            }
        }
        return result
    }

    /**
     * Builds a high-resolution intraday (5m / 1h) portfolio curve across [holdings] using
     * [intradayBySymbol] (keyed by normalized symbol). Actively traded stocks update at every
     * intraday timestamp, funds follow their daily NAV history across dates, and cash stays
     * smoothly anchored at its current value.
     */
    fun buildIntradayPortfolioHistory(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        intradayBySymbol: Map<String, List<StockHistoricalPoint>>,
        preferredCurrency: String?,
        converter: StockCurrencyConverter,
        dayOnly: Boolean,
        fundNavObservations: Map<String, FundNavObservation> = emptyMap(),
    ): List<StockHistoricalPoint> {
        val active = holdings.filter { it.shares > 0.0 || isCashSymbol(it.symbol) }
        if (active.isEmpty()) return emptyList()
        val targetCurrency = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
            ?: resolveTargetCurrency(
                positions = active.map { holding ->
                    val snap = snapshots[StockRepository.normalizeSymbol(holding.symbol)]
                    StockPositionSummary(
                        holding = holding,
                        snapshot = snap,
                        currentValue = (snap?.price ?: holding.buyPrice) * holding.shares,
                        costBasis = holding.buyPrice * holding.shares,
                        unrealizedPnL = 0.0,
                        realizedPnL = 0.0,
                        dividendIncome = 0.0,
                    )
                },
                preferredCurrency = null,
            )

        data class IntradaySeriesEntry(
            val symbol: String,
            val isCash: Boolean,
            val shareFxFactor: Double,
            val points: List<StockHistoricalPoint>,
            val dailyPoints: List<StockHistoricalPoint>,
            val snapshot: StockSnapshot?,
            val fallbackPrice: Double,
        )

        val entries = active.mapNotNull { holding ->
            val norm = StockRepository.normalizeSymbol(holding.symbol)
            val snap = snapshots[norm]
            val cash = isCashSymbol(holding.symbol)
            val sourceCurrency = inferCurrency(holding.symbol, snap?.currency)
            val fxRate = converter.resolveRate(sourceCurrency, targetCurrency) ?: return@mapNotNull null
            val pts = cleanAndSortIntradayPoints(intradayBySymbol[norm].orEmpty())
            val fallback = snap?.price?.takeIf { it.isFinite() && it > 0.0 }
                ?: holding.buyPrice.takeIf { it.isFinite() && it > 0.0 }
                ?: pts.lastOrNull()?.close
                ?: 0.0
            val dailyPoints: List<StockHistoricalPoint> = if (pts.isEmpty() && !cash) {
                val baseDaily = snap?.history
                    .orEmpty()
                    .filter { it.close.isFinite() && it.close > 0.0 }
                    .sortedBy(StockHistoricalPoint::date)
                val navDate = snap?.fundNavDate()
                if (navDate != null && fallback > 0.0 && (baseDaily.isEmpty() || navDate.isAfter(baseDaily.last().date))) {
                    baseDaily + StockHistoricalPoint(date = navDate, close = fallback)
                } else {
                    baseDaily
                }
            } else {
                emptyList()
            }
            if (pts.isEmpty() && dailyPoints.isEmpty() && fallback <= 0.0) return@mapNotNull null
            IntradaySeriesEntry(
                symbol = norm,
                isCash = cash,
                shareFxFactor = holding.shares.coerceAtLeast(0.0) * fxRate,
                points = pts,
                dailyPoints = dailyPoints,
                snapshot = snap,
                fallbackPrice = fallback,
            )
        }

        val timestampToDate = HashMap<Long, LocalDate>()
        for (entry in entries) {
            for (pt in entry.points) {
                val epoch = pt.timestampEpochSec ?: continue
                if (!timestampToDate.containsKey(epoch)) {
                    timestampToDate[epoch] = pt.date
                }
            }
        }
        if (timestampToDate.size < 2) return emptyList()
        val allTimestamps = timestampToDate.entries
            .sortedBy { it.key }
            .map { it.key to it.value }

        val selectedTimestamps = if (dayOnly) {
            val latestDate = allTimestamps.last().second
            val todayOnly = allTimestamps.filter { it.second == latestDate }
            val prevClose = allTimestamps.lastOrNull { it.second.isBefore(latestDate) }
            val combined = if (prevClose != null) listOf(prevClose) + todayOnly else todayOnly
            if (combined.size >= 2) combined else allTimestamps.takeLast(minOf(30, allTimestamps.size))
        } else {
            allTimestamps
        }

        val latestDate = selectedTimestamps.last().second
        val hasPrevCloseAnchor = dayOnly && selectedTimestamps.first().second.isBefore(latestDate)
        val systemZone = ZoneId.systemDefault()
        // For Today (1D), align both stocks (official previousClose -> live regularMarketPrice)
        // and funds whose NAV update became visible today (prior NAV -> current NAV) so
        // Show All (1D) == Portfolio (1D) + Funds (1D) == Widget "Savings today".
        val dayAnchors: Array<Pair<Double, Double>?> = if (dayOnly) {
            Array(entries.size) { i ->
                val entry = entries[i]
                val snap = entry.snapshot
                if (entry.isCash) {
                    null
                } else if (entry.points.isEmpty()) {
                    val navDate = snap?.fundNavDate(latestDate)
                    val obs = fundNavObservations[entry.symbol]
                    val visibleDate = resolveFundVisibleDate(obs?.priceDate, obs?.visibleDate, navDate, latestDate)
                    if (visibleDate == latestDate && entry.fallbackPrice > 0.0) {
                        val priorFromHistory = if (
                            navDate != null &&
                            entry.dailyPoints.size >= 2 &&
                            entry.dailyPoints.last().date == navDate
                        ) {
                            entry.dailyPoints[entry.dailyPoints.lastIndex - 1].close
                        } else {
                            null
                        }
                        val pct = snap?.changePercent?.takeIf { it.isFinite() && it > -100.0 }
                        val priorFromPct = pct?.let {
                            (entry.fallbackPrice / (1.0 + it / 100.0)).takeIf { v -> v.isFinite() && v > 0.0 }
                        }
                        val startPrice = priorFromHistory ?: priorFromPct ?: entry.fallbackPrice
                        startPrice to entry.fallbackPrice
                    } else {
                        entry.fallbackPrice to entry.fallbackPrice
                    }
                } else {
                    val snapPrice = snap?.price?.takeIf { it.isFinite() && it > 0.0 }
                    val snapPct = snap?.changePercent?.takeIf { it.isFinite() && it > -100.0 }
                    val snapDateMatches = snap?.lastUpdateEpochSec != null &&
                        Instant.ofEpochSecond(snap.lastUpdateEpochSec).atZone(systemZone).toLocalDate() == latestDate
                    if (snapPrice != null && snapPct != null && snapDateMatches && entry.points.last().date == latestDate) {
                        val officialPrev = snapPrice / (1.0 + snapPct / 100.0)
                        if (officialPrev.isFinite() && officialPrev > 0.0) {
                            officialPrev to snapPrice
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                }
            }
        } else {
            arrayOfNulls(entries.size)
        }

        val cursors = IntArray(entries.size)
        val lastTimestampIndex = selectedTimestamps.lastIndex
        return selectedTimestamps.mapIndexed { idx, (epochSec, date) ->
            var total = 0.0
            for (i in entries.indices) {
                val entry = entries[i]
                val pts = entry.points
                val dayAnchor = dayAnchors[i]
                val price = when {
                    dayOnly && pts.isEmpty() && dayAnchor != null -> {
                        if (hasPrevCloseAnchor && idx == 0) dayAnchor.first else dayAnchor.second
                    }
                    pts.isNotEmpty() -> {
                        var cursor = cursors[i]
                        while (cursor + 1 < pts.size && (pts[cursor + 1].timestampEpochSec ?: 0L) <= epochSec) {
                            cursor++
                        }
                        cursors[i] = cursor
                        when {
                            dayAnchor != null && hasPrevCloseAnchor && idx == 0 -> dayAnchor.first
                            dayAnchor != null && idx == lastTimestampIndex -> dayAnchor.second
                            else -> pts[cursor].close
                        }
                    }
                    entry.dailyPoints.isNotEmpty() -> {
                        val daily = entry.dailyPoints
                        var cursor = cursors[i]
                        while (cursor + 1 < daily.size && !daily[cursor + 1].date.isAfter(date)) {
                            cursor++
                        }
                        while (cursor > 0 && daily[cursor].date.isAfter(date)) {
                            cursor--
                        }
                        cursors[i] = cursor
                        daily[cursor].close
                    }
                    else -> entry.fallbackPrice
                }
                total += price * entry.shareFxFactor
            }
            StockHistoricalPoint(
                date = date,
                close = total,
                timestampEpochSec = epochSec,
            )
        }
    }

    private fun cleanAndSortIntradayPoints(points: List<StockHistoricalPoint>): List<StockHistoricalPoint> {
        if (points.isEmpty()) return emptyList()
        var prevEpoch = Long.MIN_VALUE
        var cleanAndSorted = true
        for (i in points.indices) {
            val pt = points[i]
            val epoch = pt.timestampEpochSec
            if (epoch == null || !pt.close.isFinite() || pt.close <= 0.0 || epoch < prevEpoch) {
                cleanAndSorted = false
                break
            }
            prevEpoch = epoch
        }
        if (cleanAndSorted) return points
        return points
            .filter { it.close.isFinite() && it.close > 0.0 && it.timestampEpochSec != null }
            .sortedBy { it.timestampEpochSec!! }
    }

    private data class ShareSchedule(
        private val checkpoints: List<Pair<LocalDate, Double>>,
        private val staticShares: Double?,
        private val staticStartDate: LocalDate?,
    ) {
        val hasPositiveSharesEver: Boolean
            get() = if (staticShares != null) {
                staticShares > 0.0000001
            } else {
                checkpoints.any { it.second > 0.0000001 }
            }

        val changeDates: List<LocalDate>
            get() = checkpoints.map { it.first }

        fun sharesAtAscending(date: LocalDate, cursors: IntArray, cursorIndex: Int): Double {
            if (staticShares != null) {
                val start = staticStartDate
                return if (start == null || !date.isBefore(start)) staticShares else 0.0
            }
            if (checkpoints.isEmpty()) return 0.0
            var idx = cursors[cursorIndex]
            while (idx + 1 < checkpoints.size && !checkpoints[idx + 1].first.isAfter(date)) {
                idx++
            }
            cursors[cursorIndex] = idx
            return if (idx >= 0) checkpoints[idx].second else 0.0
        }

        fun sharesAt(date: LocalDate): Double {
            if (staticShares != null) {
                val start = staticStartDate
                return if (start == null || !date.isBefore(start)) staticShares else 0.0
            }
            if (checkpoints.isEmpty()) return 0.0
            var lo = 0
            var hi = checkpoints.lastIndex
            var best = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (!checkpoints[mid].first.isAfter(date)) {
                    best = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            return if (best >= 0) checkpoints[best].second else 0.0
        }
    }

    private fun buildShareSchedule(
        holding: StockHolding,
        buySellTransactions: List<StockTransaction>,
    ): ShareSchedule {
        if (buySellTransactions.isEmpty()) {
            val shares = holding.shares.coerceAtLeast(0.0)
            return ShareSchedule(
                checkpoints = emptyList(),
                staticShares = shares,
                staticStartDate = parseHoldingAddedDate(holding.addedAt),
            )
        }
        val ordered = buySellTransactions.sortedWith(
            compareBy<StockTransaction> { it.date }
                .thenBy { if (it.type == StockTransactionType.BUY) 0 else 1 }
                .thenBy { it.id }
        )
        var runningShares = 0.0
        val checkpointsByDate = linkedMapOf<LocalDate, Double>()
        ordered.forEach { tx ->
            runningShares = when (tx.type) {
                StockTransactionType.BUY -> runningShares + tx.shares.coerceAtLeast(0.0)
                StockTransactionType.SELL -> (runningShares - tx.shares.coerceAtLeast(0.0)).coerceAtLeast(0.0)
                StockTransactionType.DIVIDEND -> runningShares
            }
            if (runningShares <= 0.0000001) {
                runningShares = 0.0
            }
            checkpointsByDate[tx.date] = runningShares
        }
        return ShareSchedule(
            checkpoints = checkpointsByDate.entries.map { it.key to it.value },
            staticShares = null,
            staticStartDate = null,
        )
    }

    private fun parseHoldingAddedDate(raw: String): LocalDate? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        val datePart = cleaned.substringBefore('T').substringBefore(' ')
        return runCatching { LocalDate.parse(datePart, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
    }

    private fun isCashSymbolCompat(symbol: String): Boolean {
        return StockRepository.normalizeSymbol(symbol).startsWith("CASH.")
    }
}
