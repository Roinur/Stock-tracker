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

import java.time.LocalDate
import java.time.ZoneOffset

data class StockCollectionPortfolioState(
    val summary: StockPortfolioSummary,
    val transactionsByHoldingId: Map<Int, List<StockTransaction>>,
    val history: List<StockPortfolioPoint>,
    val anchorDate: LocalDate?,
    val resolvedSnapshots: Map<String, StockSnapshot>,
)

data class StockComputationCacheStats(
    val converterBuilds: Int,
    val holdingMetricsComputations: Int,
    val collectionHits: Int,
    val collectionMisses: Int,
    val activityHits: Int,
    val activityMisses: Int,
    val valuationHits: Int,
    val valuationMisses: Int,
    val intradayHits: Int,
    val intradayMisses: Int,
)

/**
 * Thread-safe, bounded backend cache for Stock Tracker portfolio computations.
 *
 * Automatically invalidates dependent caches whenever immutable input references
 * (holdings, transactions, snapshots, spot FX, historical FX) change, or whenever
 * explicit invalidation is requested. Time-dependent cash accruals and intraday
 * symbol fetch timestamps are encoded directly in cache keys so stale values
 * cannot be returned across day/accrual rollovers or live price refreshes.
 */
class StockPortfolioComputationCache {

    private data class CollectionPortfolioKey(
        val dataRevision: Long,
        val fxRevision: Long,
        val collectionId: String,
        val preferredCurrency: String?,
        val evaluationDateUtc: LocalDate,
        val cashAccrualFingerprint: List<Pair<Int, Long>>,
    )

    private data class ActivityRowsKey(
        val dataRevision: Long,
        val collectionId: String,
    )

    private data class IntradayPortfolioKey(
        val dataRevision: Long,
        val fxRevision: Long,
        val collectionId: String,
        val rangeKey: String,
        val preferredCurrency: String?,
        val evaluationDateUtc: LocalDate,
        val cashAccrualFingerprint: List<Pair<Int, Long>>,
        val symbolFetchTimestamps: List<Pair<String, Long>>,
    )

    private class ValuationCacheEntry(
        val positionsRef: List<StockPositionSummary>,
        val preferredCurrency: String?,
        val defaultSettlementCurrency: String?,
        val exchangeRatesRef: Map<String, Double>,
        val historicalExchangeRatesRef: Map<String, List<StockHistoricalPoint>>,
        val transactionsByHoldingIdRef: Map<Int, List<StockTransaction>>,
        val valuation: StockPortfolioValuation,
    )

    private data class CachedHoldingMetrics(
        val metrics: StockHoldingMetrics?,
    )

    private val lock = Any()

    private var dataRevision: Long = 0L
    private var fxRevision: Long = 0L

    private var lastHoldingsRef: List<StockHolding>? = null
    private var lastTransactionsRef: List<StockTransaction>? = null
    private var lastSnapshotsRef: Map<String, StockSnapshot>? = null
    private var lastSpotRatesRef: Map<String, Double>? = null
    private var lastHistoricalRatesRef: Map<String, List<StockHistoricalPoint>>? = null

    private var cachedConverter: StockCurrencyConverter? = null
    private var transactionsByHoldingIdIndex: Map<Int, List<StockTransaction>>? = null
    private var minTxDateByHoldingIdIndex: Map<Int, LocalDate>? = null
    private val holdingMetricsCache = HashMap<Int, CachedHoldingMetrics>()

    private val collectionCache = LinkedHashMap<CollectionPortfolioKey, StockCollectionPortfolioState>(
        MAX_COLLECTION_ENTRIES + 1,
        0.75f,
        true,
    )
    private val activityCache = LinkedHashMap<ActivityRowsKey, List<StockPortfolioActivityRow>>(
        MAX_COLLECTION_ENTRIES + 1,
        0.75f,
        true,
    )
    private val intradayCache = LinkedHashMap<IntradayPortfolioKey, List<StockHistoricalPoint>>(
        MAX_INTRADAY_ENTRIES + 1,
        0.75f,
        true,
    )
    private val valuationEntries = ArrayList<ValuationCacheEntry>(MAX_VALUATION_ENTRIES)

    private var converterBuilds = 0
    private var holdingMetricsComputations = 0
    private var collectionHits = 0
    private var collectionMisses = 0
    private var activityHits = 0
    private var activityMisses = 0
    private var valuationHits = 0
    private var valuationMisses = 0
    private var intradayHits = 0
    private var intradayMisses = 0

    fun stats(): StockComputationCacheStats = synchronized(lock) {
        StockComputationCacheStats(
            converterBuilds = converterBuilds,
            holdingMetricsComputations = holdingMetricsComputations,
            collectionHits = collectionHits,
            collectionMisses = collectionMisses,
            activityHits = activityHits,
            activityMisses = activityMisses,
            valuationHits = valuationHits,
            valuationMisses = valuationMisses,
            intradayHits = intradayHits,
            intradayMisses = intradayMisses,
        )
    }

    fun invalidateData() = synchronized(lock) {
        lastHoldingsRef = null
        lastTransactionsRef = null
        lastSnapshotsRef = null
        dataRevision += 1L
        clearDataCachesLocked()
    }

    fun invalidateFx() = synchronized(lock) {
        lastSpotRatesRef = null
        lastHistoricalRatesRef = null
        fxRevision += 1L
        clearFxCachesLocked()
    }

    fun invalidateAll() = synchronized(lock) {
        lastHoldingsRef = null
        lastTransactionsRef = null
        lastSnapshotsRef = null
        lastSpotRatesRef = null
        lastHistoricalRatesRef = null
        dataRevision += 1L
        fxRevision += 1L
        clearDataCachesLocked()
        clearFxCachesLocked()
    }

    fun converterFor(
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
    ): StockCurrencyConverter = synchronized(lock) {
        syncFxRevisionLocked(exchangeRates, historicalExchangeRates)
        converterForLocked(exchangeRates, historicalExchangeRates)
    }

    fun transactionsForHolding(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        holdingId: Int,
    ): List<StockTransaction> = synchronized(lock) {
        if (holdingId <= 0) return emptyList()
        syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
        transactionsIndexLocked(allTransactions)[holdingId].orEmpty()
    }

    fun minTransactionDateByHoldingId(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
    ): Map<Int, LocalDate> = synchronized(lock) {
        syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
        minTxDateByHoldingIdIndex ?: buildMap<Int, LocalDate> {
            allTransactions.forEach { tx ->
                val existing = this[tx.holdingId]
                if (existing == null || tx.date.isBefore(existing)) {
                    this[tx.holdingId] = tx.date
                }
            }
        }.also { minTxDateByHoldingIdIndex = it }
    }

    fun holdingMetricsFor(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        holding: StockHolding,
        dividendHistory: List<StockDividendEvent>,
    ): StockHoldingMetrics? = synchronized(lock) {
        syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
        val txIndex = transactionsIndexLocked(allTransactions)
        getOrComputeHoldingMetricsLocked(
            holdingId = holding.id,
            holdingTransactions = txIndex[holding.id].orEmpty(),
            dividendHistory = dividendHistory,
        )
    }

    fun augmentedTransactionsForHolding(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        holding: StockHolding,
        dividendHistory: List<StockDividendEvent>,
    ): List<StockTransaction> {
        val metrics = holdingMetricsFor(
            allHoldings = allHoldings,
            allTransactions = allTransactions,
            rawSnapshots = rawSnapshots,
            holding = holding,
            dividendHistory = dividendHistory,
        ) ?: return emptyList()
        return metrics.transactions.map { it.transaction }
    }

    fun getOrComputeCollectionPortfolio(
        repository: StockRepository,
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        collectionId: String,
        filteredHoldings: List<StockHolding>,
        preferredCurrency: String?,
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
        evaluationDateUtc: LocalDate = LocalDate.now(ZoneOffset.UTC),
        isCashHolding: (StockHolding) -> Boolean = { isCashSymbol(it.symbol) },
        cashAccruedAmount: (StockHolding) -> Double = { it.buyPrice.coerceAtLeast(0.0) },
        cashInterestEarned: (StockHolding) -> Double = { 0.0 },
        resolveSnapshots: (List<StockHolding>) -> Map<String, StockSnapshot>,
    ): StockCollectionPortfolioState {
        val normalizedCurrency = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
        val cashFingerprint = buildCashAccrualFingerprint(filteredHoldings, isCashHolding, cashAccruedAmount)

        val key: CollectionPortfolioKey
        val converter: StockCurrencyConverter
        val txIndex: Map<Int, List<StockTransaction>>
        synchronized(lock) {
            val dRev = syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
            val fRev = syncFxRevisionLocked(exchangeRates, historicalExchangeRates)
            key = CollectionPortfolioKey(
                dataRevision = dRev,
                fxRevision = fRev,
                collectionId = collectionId,
                preferredCurrency = normalizedCurrency,
                evaluationDateUtc = evaluationDateUtc,
                cashAccrualFingerprint = cashFingerprint,
            )
            collectionCache[key]?.let { cached ->
                collectionHits += 1
                return cached
            }
            collectionMisses += 1
            converter = converterForLocked(exchangeRates, historicalExchangeRates)
            txIndex = transactionsIndexLocked(allTransactions)
        }

        val resolvedSnapshots = resolveSnapshots(filteredHoldings)
        val metricsByHoldingId = HashMap<Int, StockHoldingMetrics>(filteredHoldings.size)
        val filteredTransactions = ArrayList<StockTransaction>()
        var anchorDate: LocalDate? = null

        synchronized(lock) {
            val sameDataRev = dataRevision == key.dataRevision
            for (holding in filteredHoldings) {
                val holdingTx = txIndex[holding.id].orEmpty()
                if (holdingTx.isEmpty()) continue
                filteredTransactions.addAll(holdingTx)
                for (tx in holdingTx) {
                    if (anchorDate == null || tx.date.isBefore(anchorDate)) {
                        anchorDate = tx.date
                    }
                }
                val dividendHistory = resolvedSnapshots[StockRepository.normalizeSymbol(holding.symbol)]
                    ?.dividendHistory
                    .orEmpty()
                val metrics = if (sameDataRev) {
                    getOrComputeHoldingMetricsLocked(holding.id, holdingTx, dividendHistory)
                } else {
                    holdingMetricsComputations += 1
                    StockRepository.computeHoldingMetrics(holdingTx, dividendHistory)
                }
                if (metrics != null) {
                    metricsByHoldingId[holding.id] = metrics
                }
            }
        }

        val baseSummary = repository.buildPortfolioSummaryFromMetrics(
            holdings = filteredHoldings,
            snapshots = resolvedSnapshots,
            metricsByHoldingId = metricsByHoldingId,
        )
        val adjustedPositions = baseSummary.positions.map { position ->
            if (isCashHolding(position.holding)) {
                val interestEarned = cashInterestEarned(position.holding).coerceAtLeast(0.0)
                position.copy(
                    realizedPnL = position.realizedPnL + interestEarned,
                    dividendIncome = position.dividendIncome + interestEarned,
                )
            } else {
                position
            }
        }
        val summary = baseSummary.copy(
            positions = adjustedPositions,
            totalRealizedPnL = adjustedPositions.sumOf { it.realizedPnL },
            totalDividendIncome = adjustedPositions.sumOf { it.dividendIncome },
        )
        val augmentedTxByHoldingId = buildMap<Int, List<StockTransaction>>(filteredHoldings.size) {
            filteredHoldings.forEach { holding ->
                val metrics = metricsByHoldingId[holding.id]
                put(holding.id, metrics?.transactions?.map { it.transaction } ?: emptyList())
            }
        }
        val history = StockPortfolioValuationEngine.buildPortfolioReturnHistory(
            holdings = filteredHoldings,
            snapshots = resolvedSnapshots,
            transactions = filteredTransactions,
            preferredCurrency = normalizedCurrency,
            converter = converter,
        )

        val computed = StockCollectionPortfolioState(
            summary = summary,
            transactionsByHoldingId = augmentedTxByHoldingId,
            history = history,
            anchorDate = anchorDate,
            resolvedSnapshots = resolvedSnapshots,
        )

        synchronized(lock) {
            if (dataRevision == key.dataRevision && fxRevision == key.fxRevision) {
                collectionCache[key] = computed
                trimMap(collectionCache, MAX_COLLECTION_ENTRIES)
            }
        }
        return computed
    }

    fun getOrComputeActivityRows(
        repository: StockRepository,
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        collectionId: String,
        filteredHoldings: List<StockHolding>,
        resolveSnapshots: (List<StockHolding>) -> Map<String, StockSnapshot>,
    ): List<StockPortfolioActivityRow> {
        val key: ActivityRowsKey
        val txIndex: Map<Int, List<StockTransaction>>
        synchronized(lock) {
            val dRev = syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
            key = ActivityRowsKey(dataRevision = dRev, collectionId = collectionId)
            activityCache[key]?.let { cached ->
                activityHits += 1
                return cached
            }
            activityMisses += 1
            txIndex = transactionsIndexLocked(allTransactions)
        }

        if (filteredHoldings.isEmpty() || allTransactions.isEmpty()) {
            synchronized(lock) {
                if (dataRevision == key.dataRevision) {
                    activityCache[key] = emptyList()
                    trimMap(activityCache, MAX_COLLECTION_ENTRIES)
                }
            }
            return emptyList()
        }

        val resolvedSnapshots = resolveSnapshots(filteredHoldings)
        val metricsByHoldingId = HashMap<Int, StockHoldingMetrics>(filteredHoldings.size)
        synchronized(lock) {
            val sameDataRev = dataRevision == key.dataRevision
            for (holding in filteredHoldings) {
                val holdingTx = txIndex[holding.id].orEmpty()
                if (holdingTx.isEmpty()) continue
                val dividendHistory = resolvedSnapshots[StockRepository.normalizeSymbol(holding.symbol)]
                    ?.dividendHistory
                    .orEmpty()
                val metrics = if (sameDataRev) {
                    getOrComputeHoldingMetricsLocked(holding.id, holdingTx, dividendHistory)
                } else {
                    holdingMetricsComputations += 1
                    StockRepository.computeHoldingMetrics(holdingTx, dividendHistory)
                }
                if (metrics != null) {
                    metricsByHoldingId[holding.id] = metrics
                }
            }
        }

        val rows = repository.buildPortfolioActivityRowsFromMetrics(
            holdings = filteredHoldings,
            snapshots = resolvedSnapshots,
            metricsByHoldingId = metricsByHoldingId,
        )
        synchronized(lock) {
            if (dataRevision == key.dataRevision) {
                activityCache[key] = rows
                trimMap(activityCache, MAX_COLLECTION_ENTRIES)
            }
        }
        return rows
    }

    fun getOrComputeValuation(
        positions: List<StockPositionSummary>,
        preferredCurrency: String?,
        defaultSettlementCurrency: String?,
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
        transactionsByHoldingId: Map<Int, List<StockTransaction>>,
        isCashPosition: (StockPositionSummary) -> Boolean = { isCashSymbol(it.holding.symbol) },
    ): StockPortfolioValuation {
        val normalizedPreferred = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
        val normalizedSettlement = StockCurrencyConverter.normalizeCurrencyCode(defaultSettlementCurrency)

        val converter: StockCurrencyConverter
        val capturedFxRev: Long
        synchronized(lock) {
            capturedFxRev = syncFxRevisionLocked(exchangeRates, historicalExchangeRates)
            for (i in valuationEntries.lastIndex downTo 0) {
                val entry = valuationEntries[i]
                if (
                    entry.positionsRef === positions &&
                    entry.preferredCurrency == normalizedPreferred &&
                    entry.defaultSettlementCurrency == normalizedSettlement &&
                    entry.exchangeRatesRef === exchangeRates &&
                    entry.historicalExchangeRatesRef === historicalExchangeRates &&
                    entry.transactionsByHoldingIdRef === transactionsByHoldingId
                ) {
                    valuationHits += 1
                    return entry.valuation
                }
            }
            valuationMisses += 1
            converter = converterForLocked(exchangeRates, historicalExchangeRates)
        }

        val computed = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = positions,
            preferredCurrency = normalizedPreferred,
            converter = converter,
            isCashPosition = isCashPosition,
            transactionsByHoldingId = transactionsByHoldingId,
            defaultSettlementCurrency = normalizedSettlement,
        )

        synchronized(lock) {
            if (fxRevision == capturedFxRev) {
                if (valuationEntries.size >= MAX_VALUATION_ENTRIES) {
                    valuationEntries.removeAt(0)
                }
                valuationEntries.add(
                    ValuationCacheEntry(
                        positionsRef = positions,
                        preferredCurrency = normalizedPreferred,
                        defaultSettlementCurrency = normalizedSettlement,
                        exchangeRatesRef = exchangeRates,
                        historicalExchangeRatesRef = historicalExchangeRates,
                        transactionsByHoldingIdRef = transactionsByHoldingId,
                        valuation = computed,
                    )
                )
            }
        }
        return computed
    }

    fun getCachedIntradayPortfolio(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        collectionId: String,
        filteredHoldings: List<StockHolding>,
        rangeKey: String,
        preferredCurrency: String?,
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
        symbolFetchTimestamps: List<Pair<String, Long>>,
        evaluationDateUtc: LocalDate = LocalDate.now(ZoneOffset.UTC),
        isCashHolding: (StockHolding) -> Boolean = { isCashSymbol(it.symbol) },
        cashAccruedAmount: (StockHolding) -> Double = { it.buyPrice.coerceAtLeast(0.0) },
    ): List<StockHistoricalPoint>? {
        val normalizedCurrency = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
        val cashFingerprint = buildCashAccrualFingerprint(filteredHoldings, isCashHolding, cashAccruedAmount)
        val normalizedStamps = symbolFetchTimestamps.sortedBy { it.first }
        synchronized(lock) {
            val dRev = syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
            val fRev = syncFxRevisionLocked(exchangeRates, historicalExchangeRates)
            val key = IntradayPortfolioKey(
                dataRevision = dRev,
                fxRevision = fRev,
                collectionId = collectionId,
                rangeKey = rangeKey,
                preferredCurrency = normalizedCurrency,
                evaluationDateUtc = evaluationDateUtc,
                cashAccrualFingerprint = cashFingerprint,
                symbolFetchTimestamps = normalizedStamps,
            )
            val hit = intradayCache[key]
            if (hit != null) {
                intradayHits += 1
            }
            return hit
        }
    }

    fun getOrComputeIntradayPortfolio(
        allHoldings: List<StockHolding>,
        allTransactions: List<StockTransaction>,
        rawSnapshots: Map<String, StockSnapshot>,
        collectionId: String,
        filteredHoldings: List<StockHolding>,
        resolvedSnapshots: Map<String, StockSnapshot>,
        intradayBySymbol: Map<String, List<StockHistoricalPoint>>,
        rangeKey: String,
        dayOnly: Boolean,
        preferredCurrency: String?,
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
        symbolFetchTimestamps: List<Pair<String, Long>>,
        evaluationDateUtc: LocalDate = LocalDate.now(ZoneOffset.UTC),
        isCashHolding: (StockHolding) -> Boolean = { isCashSymbol(it.symbol) },
        cashAccruedAmount: (StockHolding) -> Double = { it.buyPrice.coerceAtLeast(0.0) },
    ): List<StockHistoricalPoint> {
        val normalizedCurrency = StockCurrencyConverter.normalizeCurrencyCode(preferredCurrency)
        val cashFingerprint = buildCashAccrualFingerprint(filteredHoldings, isCashHolding, cashAccruedAmount)
        val normalizedStamps = symbolFetchTimestamps.sortedBy { it.first }

        val key: IntradayPortfolioKey
        val converter: StockCurrencyConverter
        synchronized(lock) {
            val dRev = syncDataRevisionLocked(allHoldings, allTransactions, rawSnapshots)
            val fRev = syncFxRevisionLocked(exchangeRates, historicalExchangeRates)
            key = IntradayPortfolioKey(
                dataRevision = dRev,
                fxRevision = fRev,
                collectionId = collectionId,
                rangeKey = rangeKey,
                preferredCurrency = normalizedCurrency,
                evaluationDateUtc = evaluationDateUtc,
                cashAccrualFingerprint = cashFingerprint,
                symbolFetchTimestamps = normalizedStamps,
            )
            intradayCache[key]?.let { cached ->
                intradayHits += 1
                return cached
            }
            intradayMisses += 1
            converter = converterForLocked(exchangeRates, historicalExchangeRates)
        }

        val built = StockPortfolioValuationEngine.buildIntradayPortfolioHistory(
            holdings = filteredHoldings,
            snapshots = resolvedSnapshots,
            intradayBySymbol = intradayBySymbol,
            preferredCurrency = normalizedCurrency,
            converter = converter,
            dayOnly = dayOnly,
        )

        synchronized(lock) {
            if (dataRevision == key.dataRevision && fxRevision == key.fxRevision) {
                intradayCache[key] = built
                trimMap(intradayCache, MAX_INTRADAY_ENTRIES)
            }
        }
        return built
    }

    private fun syncDataRevisionLocked(
        holdings: List<StockHolding>,
        transactions: List<StockTransaction>,
        snapshots: Map<String, StockSnapshot>,
    ): Long {
        if (lastHoldingsRef !== holdings || lastTransactionsRef !== transactions || lastSnapshotsRef !== snapshots) {
            lastHoldingsRef = holdings
            lastTransactionsRef = transactions
            lastSnapshotsRef = snapshots
            dataRevision += 1L
            clearDataCachesLocked()
        }
        return dataRevision
    }

    private fun syncFxRevisionLocked(
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
    ): Long {
        if (lastSpotRatesRef !== exchangeRates || lastHistoricalRatesRef !== historicalExchangeRates) {
            lastSpotRatesRef = exchangeRates
            lastHistoricalRatesRef = historicalExchangeRates
            fxRevision += 1L
            clearFxCachesLocked()
        }
        return fxRevision
    }

    private fun converterForLocked(
        exchangeRates: Map<String, Double>,
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>>,
    ): StockCurrencyConverter {
        return cachedConverter ?: StockCurrencyConverter(
            rawExchangeRates = exchangeRates,
            rawHistoricalRates = historicalExchangeRates,
        ).also {
            converterBuilds += 1
            cachedConverter = it
        }
    }

    private fun transactionsIndexLocked(
        allTransactions: List<StockTransaction>,
    ): Map<Int, List<StockTransaction>> {
        return transactionsByHoldingIdIndex
            ?: allTransactions.groupBy(StockTransaction::holdingId).also {
                transactionsByHoldingIdIndex = it
            }
    }

    private fun getOrComputeHoldingMetricsLocked(
        holdingId: Int,
        holdingTransactions: List<StockTransaction>,
        dividendHistory: List<StockDividendEvent>,
    ): StockHoldingMetrics? {
        holdingMetricsCache[holdingId]?.let { return it.metrics }
        val computed = if (holdingTransactions.isEmpty()) {
            null
        } else {
            holdingMetricsComputations += 1
            StockRepository.computeHoldingMetrics(
                transactions = holdingTransactions,
                dividendHistory = dividendHistory,
            )
        }
        holdingMetricsCache[holdingId] = CachedHoldingMetrics(computed)
        return computed
    }

    private fun clearDataCachesLocked() {
        transactionsByHoldingIdIndex = null
        minTxDateByHoldingIdIndex = null
        holdingMetricsCache.clear()
        collectionCache.clear()
        activityCache.clear()
        valuationEntries.clear()
        intradayCache.clear()
    }

    private fun clearFxCachesLocked() {
        cachedConverter = null
        collectionCache.clear()
        valuationEntries.clear()
        intradayCache.clear()
    }

    private fun buildCashAccrualFingerprint(
        holdings: List<StockHolding>,
        isCashHolding: (StockHolding) -> Boolean,
        cashAccruedAmount: (StockHolding) -> Double,
    ): List<Pair<Int, Long>> {
        var list: MutableList<Pair<Int, Long>>? = null
        for (holding in holdings) {
            if (!isCashHolding(holding)) continue
            if (list == null) list = ArrayList(4)
            list.add(holding.id to cashAccruedAmount(holding).toBits())
        }
        return list ?: emptyList()
    }

    private fun <K, V> trimMap(map: LinkedHashMap<K, V>, maxSize: Int) {
        val iterator = map.entries.iterator()
        while (map.size > maxSize && iterator.hasNext()) {
            iterator.next()
            iterator.remove()
        }
    }

    companion object {
        private const val MAX_COLLECTION_ENTRIES = 16
        private const val MAX_INTRADAY_ENTRIES = 24
        private const val MAX_VALUATION_ENTRIES = 16
    }
}
