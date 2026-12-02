package com.example.saucetracker.stock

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

internal data class FundNavObservation(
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
