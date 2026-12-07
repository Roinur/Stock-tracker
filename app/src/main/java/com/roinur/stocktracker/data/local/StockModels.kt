package com.roinur.stocktracker.data.local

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
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.DayOfWeek
import java.time.LocalDate

data class StockHistoricalPoint(
    val date: LocalDate,
    val close: Double,
    val timestampEpochSec: Long? = null,
)

data class StockDividendEvent(
    val date: LocalDate,
    val amountPerShare: Double,
)

data class StockEarningsEvent(
    val date: LocalDate,
    val fiscalQuarter: String? = null,
    val epsActual: Double? = null,
    val epsEstimate: Double? = null,
    val surprisePercent: Double? = null,
)

data class StockSnapshot(
    val symbol: String,
    val displaySymbol: String,
    val name: String,
    val logoUrl: String?,
    val price: Double,
    val changePercent: Double?,
    val trailingPeRatio: Double?,
    val forwardPeRatio: Double?,
    val pegRatio: Double? = null,
    val psRatio: Double?,
    val analystTargetOneYear: Double?,
    val lastUpdateEpochSec: Long?,
    val sector: String?,
    val industry: String?,
    val country: String?,
    val exchange: String?,
    val currency: String?,
    val dividendPerShare: Double?,
    val exDividendDate: LocalDate?,
    val earningsDate: LocalDate?,
    val history: List<StockHistoricalPoint>,
    val dividendHistory: List<StockDividendEvent>,
    val earningsHistory: List<StockEarningsEvent> = emptyList(),
)

data class FundNavObservation(
    val priceDate: LocalDate,
    val visibleDate: LocalDate,
)

internal fun previousBusinessDay(date: LocalDate): LocalDate = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> date.minusDays(3)
    DayOfWeek.SUNDAY -> date.minusDays(2)
    else -> date.minusDays(1)
}

internal fun resolveFundVisibleDate(
    previousPriceDate: LocalDate?,
    previousVisibleDate: LocalDate?,
    incomingPriceDate: LocalDate?,
    observedToday: LocalDate,
): LocalDate? {
    if (incomingPriceDate == null) return null
    if (!incomingPriceDate.isBefore(observedToday)) return incomingPriceDate
    if (previousPriceDate == incomingPriceDate && previousVisibleDate != null) {
        return previousVisibleDate
    }
    if (observedToday.dayOfWeek != DayOfWeek.SATURDAY &&
        observedToday.dayOfWeek != DayOfWeek.SUNDAY &&
        incomingPriceDate == previousBusinessDay(observedToday)
    ) {
        return observedToday
    }
    return incomingPriceDate
}

internal fun StockSnapshot.fundNavDate(referenceDate: LocalDate = LocalDate.now()): LocalDate? {
    val historyDate = history.lastOrNull()?.date
    val declaredDate = earningsDate?.takeIf { !it.isAfter(referenceDate.plusDays(1)) }
    return when {
        declaredDate != null && historyDate != null ->
            if (declaredDate.isAfter(historyDate)) declaredDate else historyDate
        else -> declaredDate ?: historyDate
    }
}

internal fun mergeUpdatedFundSnapshot(
    existing: StockSnapshot?,
    incoming: StockSnapshot,
    incomingNavDate: LocalDate? = incoming.fundNavDate(),
    incomingPrice: Double = incoming.price,
    incomingChangePercent: Double? = incoming.changePercent,
    incomingCurrency: String? = incoming.currency,
    incomingLastUpdateEpochSec: Long? = incoming.lastUpdateEpochSec,
): StockSnapshot? {
    if (!incomingPrice.isFinite() || incomingPrice <= 0.0) return null
    val symbol = StockRepository.normalizeSymbol(incoming.symbol.ifBlank { existing?.symbol.orEmpty() })
    if (symbol.isBlank()) return null
    val existingNavDate = existing?.fundNavDate()
    val resolvedIncomingCurrency = incomingCurrency ?: incoming.currency
    val sameCurrency = existing == null ||
        existing.currency == null ||
        resolvedIncomingCurrency == null ||
        existing.currency.equals(resolvedIncomingCurrency, ignoreCase = true)
    val incomingIsOlder = existing != null &&
        existingNavDate != null &&
        (incomingNavDate == null || incomingNavDate.isBefore(existingNavDate))
    if (incomingIsOlder) {
        // Never roll back headline price/percentage/NAV date to an older response;
        // only backfill missing historical dates without replacing existing points.
        if (sameCurrency && incoming.history.isNotEmpty()) {
            val byDate = incoming.history.associateByTo(linkedMapOf()) { it.date }
            existing!!.history.forEach { byDate[it.date] = it }
            val backfilledHistory = byDate.values.sortedBy { it.date }
            if (backfilledHistory.size > existing.history.size) {
                return existing.copy(history = backfilledHistory)
            }
        }
        return null
    }
    val mergedHistory = if (existing != null && sameCurrency && existing.history.isNotEmpty()) {
        val byDate = existing.history.associateByTo(linkedMapOf()) { it.date }
        incoming.history.forEach { byDate[it.date] = it }
        byDate.values.sortedBy { it.date }
    } else {
        incoming.history.sortedBy { it.date }
    }
    val derivedChange = if (
        incomingNavDate != null &&
        mergedHistory.size >= 2 &&
        mergedHistory.last().date == incomingNavDate
    ) {
        val prev = mergedHistory[mergedHistory.lastIndex - 1].close
        val latest = mergedHistory.last().close
        if (prev.isFinite() && prev > 0.0 && latest.isFinite()) {
            ((latest - prev) / prev) * 100.0
        } else {
            null
        }
    } else {
        null
    }
    val compatibleExistingChange = if (
        existing != null && sameCurrency && existingNavDate == incomingNavDate
    ) {
        existing.changePercent
    } else {
        null
    }
    return incoming.copy(
        symbol = symbol,
        displaySymbol = incoming.displaySymbol.ifBlank { existing?.displaySymbol ?: symbol },
        name = incoming.name.ifBlank { existing?.name.orEmpty() },
        logoUrl = incoming.logoUrl?.takeIf { it.isNotBlank() } ?: existing?.logoUrl,
        price = incomingPrice,
        changePercent = incomingChangePercent ?: derivedChange ?: compatibleExistingChange,
        lastUpdateEpochSec = incomingLastUpdateEpochSec ?: existing?.lastUpdateEpochSec,
        sector = incoming.sector ?: existing?.sector,
        industry = incoming.industry ?: existing?.industry,
        country = incoming.country ?: existing?.country,
        exchange = incoming.exchange ?: existing?.exchange,
        earningsDate = incomingNavDate ?: incoming.earningsDate,
        history = mergedHistory,
        dividendHistory = incoming.dividendHistory.ifEmpty { existing?.dividendHistory.orEmpty() },
        earningsHistory = incoming.earningsHistory.ifEmpty { existing?.earningsHistory.orEmpty() },
        currency = resolvedIncomingCurrency ?: existing?.currency,
    )
}

data class StockSearchResult(
    val symbol: String,
    val displaySymbol: String,
    val name: String,
)

data class StockHolding(
    val id: Int,
    val symbol: String,
    val shares: Double,
    val buyPrice: Double,
    val collectionName: String,
    val companyName: String,
    val sourceName: String = "",
    val notes: String = "",
    val customThumbnailUrl: String = "",
    val cashInterestRatePercent: Double = 0.0,
    val cashInterestCadence: CashInterestCadence = CashInterestCadence.YEARLY,
    val cashInterestCompound: Boolean = true,
    val rating: Int,
    val pinned: Boolean,
    val addedAt: String,
)

enum class CashInterestCadence {
    MONTHLY,
    YEARLY,
}

enum class StockTransactionType {
    BUY,
    SELL,
    DIVIDEND,
}

data class StockTransaction(
    val id: Int,
    val holdingId: Int,
    val type: StockTransactionType,
    val shares: Double,
    val price: Double,
    val date: LocalDate,
    val fees: Double,
    val createdAt: String,
    val settlementCurrency: String? = null,
    val settlementFxRate: Double? = null,
)

data class StockTransactionDraft(
    val type: StockTransactionType,
    val shares: Double,
    val price: Double,
    val date: LocalDate,
    val fees: Double = 0.0,
    val settlementCurrency: String? = null,
    val settlementFxRate: Double? = null,
)

data class StockTransactionComputed(
    val transaction: StockTransaction,
    val sharesAfter: Double,
    val averageCostAfter: Double,
    val realizedGain: Double?,
    val realizedGainPercent: Double?,
    val totalCost: Double,
)

data class StockHoldingMetrics(
    val shares: Double,
    val averageCost: Double,
    val costBasis: Double,
    val realizedPnL: Double,
    val dividendIncome: Double,
    val transactions: List<StockTransactionComputed>,
)

data class StockPositionSummary(
    val holding: StockHolding,
    val snapshot: StockSnapshot?,
    val currentValue: Double,
    val costBasis: Double,
    val unrealizedPnL: Double,
    val realizedPnL: Double,
    val dividendIncome: Double,
)

data class StockPortfolioSummary(
    val positions: List<StockPositionSummary>,
    val totalValue: Double,
    val totalCostBasis: Double,
    val totalUnrealizedPnL: Double,
    val totalRealizedPnL: Double,
    val totalDividendIncome: Double,
)

data class StockPortfolioPoint(
    val date: LocalDate,
    val value: Double,
    val returnIndex: Double = 100.0,
    val cumulativeNetFlow: Double = 0.0,
)

data class StockPortfolioActivityRow(
    val holdingId: Int,
    val displaySymbol: String,
    val companyName: String,
    val currency: String?,
    val computed: StockTransactionComputed,
)
