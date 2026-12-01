package com.example.saucetracker

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.saucetracker.stock.CashInterestCadence
import com.example.saucetracker.stock.StockDetailPayload
import com.example.saucetracker.stock.StockFinancialHistory
import com.example.saucetracker.stock.StockFinancialMetric
import com.example.saucetracker.stock.StockCurrencyConverter
import com.example.saucetracker.stock.StockHistoricalPoint
import com.example.saucetracker.stock.StockPortfolioValuation
import com.example.saucetracker.stock.StockPositionSummary
import com.example.saucetracker.stock.StockRepository
import com.example.saucetracker.stock.StockSearchResult
import com.example.saucetracker.stock.StockSnapshot
import com.example.saucetracker.stock.StockValuedPosition
import com.example.saucetracker.stock.StockValuationHistory
import com.example.saucetracker.stock.StockValuationMetric
import com.example.saucetracker.stock.StockTransaction
import com.example.saucetracker.stock.StockTransactionComputed
import com.example.saucetracker.stock.StockTransactionDraft
import com.example.saucetracker.stock.StockTransactionType
import com.example.saucetracker.stock.cashCurrencyFromSymbol
import com.example.saucetracker.stock.decodeStockDetailPayload
import com.example.saucetracker.stock.isCashSymbol
import com.example.saucetracker.stock.stockIdentifierLabel
import com.example.saucetracker.stock.stockIdentifierValue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun StockHoldingDetailScreen(
    detail: EntryDetail,
    valuation: StockPortfolioValuation?,
    stockTransactions: List<StockTransaction>,
    initialChartRange: StockChartRange,
    showThumbnails: Boolean,
    incognitoModeEnabled: Boolean,
    isRefreshing: Boolean = false,
    portfolioCompareCandidates: List<StockPositionSummary> = emptyList(),
    onSearchCompareCandidates: (suspend (String) -> List<StockSearchResult>)? = null,
    onFetchCompareSnapshot: (suspend (String) -> Result<StockSnapshot>)? = null,
    onOpenInBrowser: () -> Unit,
    onCopyCode: (Int) -> Unit,
    onToggleReadStatus: (Int) -> Unit,
    onSetRating: (Int, Int) -> Unit,
    onResetRating: (Int) -> Unit,
    onRefetch: (Int) -> Unit,
    onUpdateStockTicker: ((Int, String) -> Unit)? = null,
    onSaveCashHolding: ((Int, String, String, String, String, Double, Double, CashInterestCadence, Boolean, LocalDate) -> String?)? = null,
    onSaveStockTransaction: ((Int, Int?, StockTransactionDraft) -> String?)? = null,
    onDeleteStockTransaction: ((Int, Int) -> String?)? = null,
    onDeleteStockTransactionMatching: ((Int, StockTransaction) -> String?)? = null,
    onPickCustomThumbnail: ((Int) -> Unit)? = null,
    onClearCustomThumbnail: ((Int) -> Unit)? = null,
    onSelectedThumbnailClick: (Int, String, String) -> Unit,
    onDelete: (Int) -> Unit,
    seriesNeighbors: SeriesNeighbors = SeriesNeighbors(null, null),
    onOpenSeriesEntry: ((Int) -> Unit)? = null,
    onResolveHistoricalFxRate: (suspend (String?, String?, LocalDate) -> Double?)? = null,
    onFetchIntradayPoints: (suspend (String, StockChartRange) -> List<StockHistoricalPoint>)? = null,
    onFetchExtendedQuote: (suspend (String) -> com.example.saucetracker.stock.StockExtendedQuote?)? = null,
    onFetchValuationHistory: (suspend (String) -> StockValuationHistory)? = null,
    onFetchFinancialHistory: (suspend (String) -> StockFinancialHistory?)? = null,
    modifier: Modifier = Modifier
) {
    val stockDetail = remember(detail) { decodeStockDetailPayload(detail) } ?: return
    val isCash = isCashSymbol(stockDetail.symbol)
    val valuedPosition = valuation?.valuedPosition(detail.code)
    val targetCurrency = valuation?.targetCurrency
    val portfolioWeightPct = remember(valuation, detail.code) {
        if (valuation == null || valuation.totalValue <= 0.0) {
            null
        } else {
            val holdingVal = valuation.allocationValue(detail.code)
            if (holdingVal > 0.0) (holdingVal / valuation.totalValue) * 100.0 else null
        }
    }

    var localPullActive by remember(detail.code) { mutableStateOf(false) }
    var lastFetchedAtAtPull by remember(detail.code) { mutableStateOf(detail.fetchedAt) }
    LaunchedEffect(localPullActive, isRefreshing, detail.fetchedAt) {
        if (localPullActive) {
            if (detail.fetchedAt != lastFetchedAtAtPull) {
                delay(200)
                localPullActive = false
            } else if (!isRefreshing) {
                delay(1800)
                localPullActive = false
            }
        }
    }
    val showPullIndicator = !isCash && (localPullActive || isRefreshing)

    val scrollBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            StockHoldingDetailContent(
                detail = detail,
                stockDetail = stockDetail,
                valuedPosition = valuedPosition,
                targetCurrency = targetCurrency,
                portfolioWeightPct = portfolioWeightPct,
                stockTransactions = stockTransactions,
                initialChartRange = initialChartRange,
                showThumbnails = showThumbnails,
                incognitoModeEnabled = incognitoModeEnabled,
                portfolioCompareCandidates = portfolioCompareCandidates,
                onSearchCompareCandidates = onSearchCompareCandidates,
                onFetchCompareSnapshot = onFetchCompareSnapshot,
                onOpenInBrowser = onOpenInBrowser,
                onCopyCode = onCopyCode,
                onToggleReadStatus = onToggleReadStatus,
                onSetRating = onSetRating,
                onResetRating = onResetRating,
                onRefetch = onRefetch,
                onUpdateStockTicker = onUpdateStockTicker,
                onSaveCashHolding = onSaveCashHolding,
                onSaveStockTransaction = onSaveStockTransaction,
                onDeleteStockTransaction = onDeleteStockTransaction,
                onDeleteStockTransactionMatching = onDeleteStockTransactionMatching,
                onPickCustomThumbnail = onPickCustomThumbnail,
                onClearCustomThumbnail = onClearCustomThumbnail,
                onSelectedThumbnailClick = onSelectedThumbnailClick,
                onDelete = onDelete,
                seriesNeighbors = seriesNeighbors,
                onOpenSeriesEntry = onOpenSeriesEntry,
                onResolveHistoricalFxRate = onResolveHistoricalFxRate,
                onFetchIntradayPoints = onFetchIntradayPoints,
                onFetchExtendedQuote = onFetchExtendedQuote,
                onFetchValuationHistory = onFetchValuationHistory,
                onFetchFinancialHistory = onFetchFinancialHistory,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (isCash) {
        Box(modifier = modifier.fillMaxSize()) {
            scrollBody()
        }
    } else {
        StockPullToRefreshBox(
            isRefreshing = showPullIndicator,
            onRefresh = {
                if (!incognitoModeEnabled) {
                    lastFetchedAtAtPull = detail.fetchedAt
                    localPullActive = true
                    onRefetch(detail.code)
                }
            },
            modifier = modifier.fillMaxSize()
        ) {
            scrollBody()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StockHoldingDetailContent(
    detail: EntryDetail,
    stockDetail: StockDetailPayload,
    valuedPosition: StockValuedPosition? = null,
    targetCurrency: String? = null,
    portfolioWeightPct: Double? = null,
    stockTransactions: List<StockTransaction>,
    initialChartRange: StockChartRange = StockUiPreferencesState.chartRange,
    showThumbnails: Boolean,
    incognitoModeEnabled: Boolean,
    portfolioCompareCandidates: List<StockPositionSummary> = emptyList(),
    onSearchCompareCandidates: (suspend (String) -> List<StockSearchResult>)? = null,
    onFetchCompareSnapshot: (suspend (String) -> Result<StockSnapshot>)? = null,
    onOpenInBrowser: () -> Unit,
    onCopyCode: (Int) -> Unit,
    onToggleReadStatus: (Int) -> Unit,
    onSetRating: (Int, Int) -> Unit,
    onResetRating: (Int) -> Unit,
    onRefetch: (Int) -> Unit,
    onUpdateStockTicker: ((Int, String) -> Unit)? = null,
    onSaveCashHolding: ((Int, String, String, String, String, Double, Double, CashInterestCadence, Boolean, LocalDate) -> String?)? = null,
    onSaveStockTransaction: ((Int, Int?, StockTransactionDraft) -> String?)? = null,
    onDeleteStockTransaction: ((Int, Int) -> String?)? = null,
    onDeleteStockTransactionMatching: ((Int, StockTransaction) -> String?)? = null,
    onPickCustomThumbnail: ((Int) -> Unit)? = null,
    onClearCustomThumbnail: ((Int) -> Unit)? = null,
    onSelectedThumbnailClick: (Int, String, String) -> Unit,
    onDelete: (Int) -> Unit,
    seriesNeighbors: SeriesNeighbors = SeriesNeighbors(null, null),
    onOpenSeriesEntry: ((Int) -> Unit)? = null,
    onResolveHistoricalFxRate: (suspend (String?, String?, LocalDate) -> Double?)? = null,
    onFetchIntradayPoints: (suspend (String, StockChartRange) -> List<StockHistoricalPoint>)? = null,
    onFetchExtendedQuote: (suspend (String) -> com.example.saucetracker.stock.StockExtendedQuote?)? = null,
    onFetchValuationHistory: (suspend (String) -> StockValuationHistory)? = null,
    onFetchFinancialHistory: (suspend (String) -> StockFinancialHistory?)? = null,
    headerCenterText: String? = null,
    modifier: Modifier = Modifier
) {
    val isCash = isCashSymbol(stockDetail.symbol)
    val isFund = StockRepository.looksLikeIsin(stockDetail.symbol) ||
        stockDetail.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true)
    val canChartValuation = !isCash && !isFund && !incognitoModeEnabled && onFetchValuationHistory != null
    val canChartFinancials = !isCash && !isFund && !incognitoModeEnabled && onFetchFinancialHistory != null
    val isWatchlist = stockDetail.shares <= 0.0 && !isCash
    var showChartEvents by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val privacyOverlay = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = INCOGNITO_OVERLAY_ALPHA)
    val resolvedCurrency = stockDetail.currency ?: cashCurrencyFromSymbol(stockDetail.symbol)
    val nativeQuoteCurrency = LocalStockNativeQuoteCurrency.current

    var chartRange by rememberSaveable(detail.code) { mutableStateOf(initialChartRange) }
    var showAllTransactions by remember(detail.code) { mutableStateOf(false) }

    // Compare mode state (stocks/funds overlaid on chart + side-by-side key metrics)
    var showCompareDialog by rememberSaveable(detail.code) { mutableStateOf(false) }
    var comparedStocks by rememberSaveable(detail.code, stateSaver = stockCompareSaver) {
        mutableStateOf(emptyList<StockCompareSelection>())
    }
    var valuationMetric by rememberSaveable(detail.code) { mutableStateOf<StockValuationMetric?>(null) }
    var financialMetric by rememberSaveable(detail.code) { mutableStateOf<StockFinancialMetric?>(null) }
    var valuationHistory by remember(detail.code) { mutableStateOf(emptyMap<String, StockValuationHistory>()) }
    val chartRequester = remember { BringIntoViewRequester() }
    val chartScope = rememberCoroutineScope()
    fun selectValuationMetric(metric: StockValuationMetric?) {
        financialMetric = null
        valuationMetric = metric
        chartScope.launch { chartRequester.bringIntoView() }
    }
    fun selectFinancialMetric(metric: StockFinancialMetric) {
        valuationMetric = null
        financialMetric = metric
        chartScope.launch { chartRequester.bringIntoView() }
    }
    var comparedIntradayBySymbol by remember(detail.code, chartRange) {
        mutableStateOf<Map<String, List<StockHistoricalPoint>>>(emptyMap())
    }
    val currentSymbolNorm = remember(stockDetail.symbol) {
        StockRepository.normalizeSymbol(stockDetail.symbol).uppercase(Locale.US)
    }
    val comparePendingKeys = remember(comparedStocks) {
        comparedStocks.filter { it.loading && it.snapshot == null }.map { it.symbol }
    }
    LaunchedEffect(comparePendingKeys, onFetchCompareSnapshot, portfolioCompareCandidates) {
        if (comparePendingKeys.isEmpty()) return@LaunchedEffect
        val savedSnapshots = portfolioCompareCandidates.mapNotNull { position ->
            position.snapshot?.let { StockRepository.normalizeSymbol(position.holding.symbol) to it }
        }.toMap()
        val fetched = coroutineScope {
            comparePendingKeys.map { sym ->
                async {
                    val saved = savedSnapshots[StockRepository.normalizeSymbol(sym)]
                    val snapshot = saved?.takeIf { it.history.size >= 2 }
                        ?: runCatching { onFetchCompareSnapshot?.invoke(sym)?.getOrNull() }.getOrNull()
                        ?: saved
                    sym to snapshot
                }
            }.awaitAll()
        }.toMap()
        ensureActive()
        comparedStocks = comparedStocks.map { item ->
            if (!fetched.containsKey(item.symbol)) {
                item
            } else {
                val snap = fetched[item.symbol]
                item.copy(
                    displaySymbol = snap?.displaySymbol?.takeIf { it.isNotBlank() } ?: item.displaySymbol,
                    companyName = snap?.name?.takeIf { it.isNotBlank() } ?: item.companyName,
                    snapshot = snap ?: item.snapshot,
                    loading = false,
                    error = if (snap == null) "Unavailable" else null,
                )
            }
        }
    }
    val compareSymbolsKey = remember(comparedStocks) { comparedStocks.map { it.symbol } }
    LaunchedEffect(valuationMetric != null, stockDetail.symbol, compareSymbolsKey, incognitoModeEnabled, onFetchValuationHistory) {
        val fetch = onFetchValuationHistory ?: return@LaunchedEffect
        if (valuationMetric == null || incognitoModeEnabled) return@LaunchedEffect
        val missing = (listOf(stockDetail.symbol) + compareSymbolsKey).distinct().filterNot(valuationHistory::containsKey)
        val loaded = coroutineScope { missing.map { symbol -> async { symbol to fetch(symbol) } }.awaitAll() }
        valuationHistory = valuationHistory + loaded
    }
    val intradayCompareSymbols = remember(compareSymbolsKey, chartRange, onFetchIntradayPoints != null) {
        if (onFetchIntradayPoints == null || chartRange == StockChartRange.YEAR || chartRange == StockChartRange.ALL) {
            emptySet()
        } else {
            compareSymbolsKey.filterNot {
                StockRepository.looksLikeIsin(it) || StockRepository.looksLikeYahooFundTicker(it) || isCashSymbol(it)
            }.mapTo(linkedSetOf()) { it.uppercase(Locale.US) }
        }
    }
    LaunchedEffect(intradayCompareSymbols, chartRange, onFetchIntradayPoints) {
        val fetch = onFetchIntradayPoints ?: return@LaunchedEffect
        val missing = intradayCompareSymbols.filterNot(comparedIntradayBySymbol::containsKey)
        coroutineScope {
            missing.map { sym ->
                async {
                    val points = runCatching { fetch(sym, chartRange) }.getOrDefault(emptyList())
                    ensureActive()
                    comparedIntradayBySymbol = comparedIntradayBySymbol + (sym to points)
                }
            }.awaitAll()
        }
    }

    fun selectCompareTarget(
        symbol: String,
        displaySymbol: String,
        companyName: String,
        existingSnapshot: StockSnapshot? = null,
    ) {
        val norm = StockRepository.normalizeSymbol(symbol).uppercase(Locale.US)
        showCompareDialog = false
        if (norm == currentSymbolNorm) return
        val already = comparedStocks.any { StockRepository.normalizeSymbol(it.symbol).uppercase(Locale.US) == norm }
        comparedStocks = if (already) {
            comparedStocks.filterNot { StockRepository.normalizeSymbol(it.symbol).uppercase(Locale.US) == norm }
        } else {
            val usableSnap = existingSnapshot?.takeIf { it.history.size >= 2 }
            comparedStocks + StockCompareSelection(
                symbol = symbol,
                displaySymbol = displaySymbol.ifBlank { StockRepository.displayTicker(symbol) },
                companyName = companyName.ifBlank { displaySymbol },
                snapshot = usableSnap,
                loading = usableSnap == null,
            )
        }
    }

    fun removeComparedStock(symbol: String) {
        val norm = StockRepository.normalizeSymbol(symbol).uppercase(Locale.US)
        comparedStocks = comparedStocks.filterNot {
            StockRepository.normalizeSymbol(it.symbol).uppercase(Locale.US) == norm
        }
    }

    // Holding / Cash edit dialog state
    var showEditHoldingDialog by remember(detail.code) { mutableStateOf(false) }
    var tickerInput by remember(detail.code, stockDetail.displaySymbol) {
        mutableStateOf(stockDetail.displaySymbol)
    }

    // Transaction dialog state
    var txDialogOpen by remember(detail.code) { mutableStateOf(false) }
    var txEditingId by remember(detail.code) { mutableStateOf<Int?>(null) }
    var txEditingOriginal by remember(detail.code) { mutableStateOf<StockTransaction?>(null) }
    var txType by remember(detail.code) { mutableStateOf(StockTransactionType.BUY) }
    var txSharesInput by remember(detail.code) { mutableStateOf("") }
    var txPriceInput by remember(detail.code) { mutableStateOf("") }
    var txTotalInput by remember(detail.code) { mutableStateOf("") }
    var txDateInput by remember(detail.code) { mutableStateOf(LocalDate.now().toString()) }
    var txFeesInput by remember(detail.code) { mutableStateOf("0") }
    var txSettlementCurrency by remember(detail.code) { mutableStateOf<String?>(null) }
    var txEnterInSettlement by remember(detail.code) { mutableStateOf(false) }
    var txResolvedFxRate by remember(detail.code) { mutableStateOf<Double?>(null) }
    var txFxLoading by remember(detail.code) { mutableStateOf(false) }
    var txError by remember(detail.code) { mutableStateOf<String?>(null) }

    // Cash edit dialog state
    fun parseCashStartDate(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return LocalDate.now().toString()
        return runCatching {
            LocalDateTime.parse(trimmed, UTC_TIMESTAMP_FORMAT).toLocalDate().toString()
        }.getOrElse { trimmed.take(10).ifBlank { LocalDate.now().toString() } }
    }

    var cashLabelInput by remember(detail.code, stockDetail.companyName) { mutableStateOf(stockDetail.companyName) }
    var cashSourceInput by remember(detail.code, stockDetail.sourceName) { mutableStateOf(stockDetail.sourceName.orEmpty()) }
    var cashNotesInput by remember(detail.code, stockDetail.notes) { mutableStateOf(stockDetail.notes.orEmpty()) }
    var cashCurrencyInput by remember(detail.code, stockDetail.currency) {
        mutableStateOf(resolvedCurrency ?: "SEK")
    }
    var cashAmountInput by remember(detail.code, stockDetail.buyPrice) {
        mutableStateOf(stockDetail.buyPrice.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) }.orEmpty())
    }
    var cashRateInput by remember(detail.code, stockDetail.cashInterestRatePercent) {
        mutableStateOf(stockDetail.cashInterestRatePercent?.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) } ?: "0")
    }
    var cashCadence by remember(detail.code, stockDetail.cashInterestCadence) {
        mutableStateOf(stockDetail.cashInterestCadence ?: CashInterestCadence.YEARLY)
    }
    var cashCompound by remember(detail.code, stockDetail.cashInterestCompound) {
        mutableStateOf(stockDetail.cashInterestCompound)
    }
    var cashInterestEnabled by remember(detail.code, stockDetail.cashInterestRatePercent) {
        mutableStateOf((stockDetail.cashInterestRatePercent ?: 0.0) > 0.0)
    }
    var cashStartDateInput by remember(detail.code, detail.addedAt) {
        mutableStateOf(parseCashStartDate(detail.addedAt))
    }
    var cashError by remember(detail.code) { mutableStateOf<String?>(null) }

    val computedTransactions = remember(stockTransactions) {
        StockRepository.computeHoldingMetrics(stockTransactions).transactions.reversed()
    }

    fun openTransactionDialog(existing: StockTransaction?) {
        txDialogOpen = true
        txEditingId = existing?.id?.takeIf { it > 0 }
        txEditingOriginal = existing
        txType = existing?.type ?: StockTransactionType.BUY
        txSharesInput = existing?.shares?.let(::formatStockShares).orEmpty()
        txPriceInput = existing?.price?.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) }
            ?: stockDetail.price.takeIf { it.isFinite() && it > 0.0 && existing == null }?.let { "%.2f".format(Locale.US, it) }.orEmpty()
        txTotalInput = existing?.let {
            if (it.shares.isFinite() && it.price.isFinite()) "%.2f".format(Locale.US, it.shares * it.price) else ""
        }.orEmpty()
        txDateInput = existing?.date?.toString() ?: LocalDate.now().toString()
        txFeesInput = existing?.fees?.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) } ?: "0"
        val defaultSettlement = existing?.settlementCurrency
            ?: StockUiPreferencesState.transactionCurrency.currencyCode
                ?.takeIf { resolvedCurrency != null && !it.equals(resolvedCurrency, ignoreCase = true) }
            ?: StockUiPreferencesState.displayCurrency.currencyCode
                ?.takeIf { resolvedCurrency != null && !it.equals(resolvedCurrency, ignoreCase = true) }
        txSettlementCurrency = defaultSettlement?.takeIf { resolvedCurrency == null || !it.equals(resolvedCurrency, ignoreCase = true) }
        txEnterInSettlement = false
        txResolvedFxRate = existing?.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 }
        txFxLoading = false
        txError = null
    }

    fun openCashDialog() {
        cashLabelInput = stockDetail.companyName
        cashSourceInput = stockDetail.sourceName.orEmpty()
        cashNotesInput = stockDetail.notes.orEmpty()
        cashCurrencyInput = resolvedCurrency ?: "SEK"
        cashAmountInput = stockDetail.buyPrice.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) }.orEmpty()
        cashRateInput = stockDetail.cashInterestRatePercent?.takeIf { it.isFinite() }?.let { "%.2f".format(Locale.US, it) } ?: "0"
        cashCadence = stockDetail.cashInterestCadence ?: CashInterestCadence.YEARLY
        cashCompound = stockDetail.cashInterestCompound
        cashInterestEnabled = (stockDetail.cashInterestRatePercent ?: 0.0) > 0.0
        cashStartDateInput = parseCashStartDate(detail.addedAt)
        cashError = null
        showEditHoldingDialog = true
    }

    fun pickDate(currentIso: String, onPicked: (String) -> Unit) {
        val initial = runCatching { LocalDate.parse(currentIso.ifBlank { LocalDate.now().toString() }) }
            .getOrElse { LocalDate.now() }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                onPicked(LocalDate.of(year, month + 1, dayOfMonth).toString())
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).show()
    }

    // Derived presentation values
    val identifierLabel = stockIdentifierLabel(stockDetail.symbol)
    val identifierValue = stockIdentifierValue(
        symbol = stockDetail.symbol,
        displaySymbol = stockDetail.displaySymbol,
        companyName = stockDetail.companyName,
        sourceName = stockDetail.sourceName
    )
    val accentColor = stockAllocationColorForSymbol(stockDetail.symbol)
    val thumbnailUrl = stockDetail.customThumbnailUrl.orEmpty().ifBlank { detail.thumbnailUrl }
    val needsIntraday = onFetchIntradayPoints != null && !isCash && !isFund &&
        (chartRange == StockChartRange.DAY || chartRange == StockChartRange.WEEK || chartRange == StockChartRange.MONTH)
    var intradayResult by remember(stockDetail.symbol, chartRange, needsIntraday) {
        mutableStateOf<List<StockHistoricalPoint>?>(null)
    }
    LaunchedEffect(stockDetail.symbol, chartRange, isCash, isFund, onFetchIntradayPoints) {
        if (
            onFetchIntradayPoints != null &&
            !isCash &&
            !isFund &&
            (chartRange == StockChartRange.DAY || chartRange == StockChartRange.WEEK || chartRange == StockChartRange.MONTH)
        ) {
            val loaded = runCatching { onFetchIntradayPoints(stockDetail.symbol, chartRange) }
                .getOrDefault(emptyList())
            ensureActive()
            intradayResult = loaded
        }
    }
    val historyLoading = needsIntraday && intradayResult == null
    val intradayPoints = intradayResult.orEmpty()
    val dailyRangePoints = remember(stockDetail.history, chartRange) {
        stockHistoryPointsForRange(
            points = stockDetail.history,
            range = chartRange,
            anchorDate = null
        )
    }
    val rangePoints = remember(dailyRangePoints, intradayPoints, chartRange) {
        if (
            intradayPoints.size >= 2 &&
            (chartRange == StockChartRange.DAY || chartRange == StockChartRange.WEEK || chartRange == StockChartRange.MONTH)
        ) {
            intradayPoints
        } else {
            dailyRangePoints
        }
    }
    val rangePercent = remember(rangePoints, chartRange, stockDetail.changePercent) {
        stockHistoryPercentChange(rangePoints)
            ?: if (chartRange == StockChartRange.DAY) stockDetail.changePercent else null
    }
    val rangeTrend = remember(rangePoints) { stockHistoryTrend(rangePoints) }
    val trendTint = when {
        rangeTrend != null -> if (rangeTrend >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
        rangePercent != null -> if (rangePercent >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
        else -> MaterialTheme.colorScheme.primary
    }

    val useValuedPosition = !isCash && valuedPosition != null && valuedPosition.converted && !targetCurrency.isNullOrBlank()
    val positionCurrency = if (useValuedPosition) targetCurrency else resolvedCurrency
    val positionCurrentValue = if (useValuedPosition) valuedPosition!!.currentValue else stockDetail.currentValue
    val positionCostBasis = if (useValuedPosition) valuedPosition!!.costBasis else stockDetail.costBasis
    val positionAverageCost = if (useValuedPosition) valuedPosition!!.averageCost else stockDetail.buyPrice
    val positionUnrealizedPnL = if (useValuedPosition) valuedPosition!!.unrealizedPnL else stockDetail.unrealizedPnL
    val positionRealizedPnL = if (useValuedPosition) valuedPosition!!.realizedPnL else stockDetail.realizedPnL
    val positionDividendIncome = if (useValuedPosition) valuedPosition!!.dividendIncome else stockDetail.dividendIncome
    val positionSettlementCurrency = valuedPosition?.settlementCurrency
        ?: stockTransactions.mapNotNull { StockCurrencyConverter.normalizeCurrencyCode(it.settlementCurrency) }.lastOrNull()
    val costBasis = positionCostBasis
    val unrealizedPct = if (costBasis > 0.0) (positionUnrealizedPnL / costBasis) * 100.0 else null
    val dividendYieldPct = stockDetail.dividendPerShare?.takeIf { it.isFinite() && it > 0.0 && stockDetail.price > 0.0 }
        ?.let { (it / stockDetail.price) * 100.0 }
    val targetUpsidePct = stockDetail.analystTargetOneYear?.takeIf { it.isFinite() && it > 0.0 && stockDetail.price > 0.0 }
        ?.let { ((it - stockDetail.price) / stockDetail.price) * 100.0 }

    val mask = { text: String -> if (incognitoModeEnabled) "••••" else text }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        headerCenterText?.takeIf { it.isNotBlank() }?.let { note ->
            Text(
                text = mask(note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 1. Identity Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showThumbnails) {
                val fallbackIcon = when {
                    isCash -> StockNavIcon.Cash
                    isFund -> StockNavIcon.Donut
                    else -> StockNavIcon.Holdings
                }
                val fallbackBadge: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        StockGlyph(icon = fallbackIcon, size = 22.dp, tint = accentColor)
                    }
                }
                if (thumbnailUrl.isNotBlank()) {
                    ThumbnailImage(
                        thumbnailUrl = thumbnailUrl,
                        backupCode = detail.code,
                        contentDescription = identifierValue,
                        obscure = incognitoModeEnabled,
                        contentScale = ContentScale.Crop,
                        onClick = if (!incognitoModeEnabled) {
                            { onSelectedThumbnailClick(detail.code, thumbnailUrl, stockDetail.companyName) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        fallback = fallbackBadge
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !incognitoModeEnabled && onPickCustomThumbnail != null) {
                                onPickCustomThumbnail?.invoke(detail.code)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        fallbackBadge()
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = mask(stockDetail.companyName.ifBlank { detail.title }),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = mask(identifierValue),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !incognitoModeEnabled) { onCopyCode(detail.code) }
                            .padding(vertical = 2.dp)
                    )
                    val contextParts = buildList {
                        if (!isCash) {
                            stockDetail.exchange?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                        resolvedCurrency?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                    if (contextParts.isNotEmpty()) {
                        Text(
                            text = mask("· ${contextParts.joinToString(" · ")}"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!isCash) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (portfolioCompareCandidates.isNotEmpty() || onSearchCompareCandidates != null) {
                        IconButton(
                            onClick = { showCompareDialog = true },
                            enabled = !incognitoModeEnabled
                        ) {
                            StockGlyph(
                                icon = StockNavIcon.Compare,
                                size = 20.dp,
                                description = "Compare stocks",
                                tint = if (comparedStocks.isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    IconButton(onClick = onOpenInBrowser, enabled = !incognitoModeEnabled) {
                        StockGlyph(
                            icon = StockNavIcon.OpenInNew,
                            size = 20.dp,
                            description = stockText("Open in browser", "Öppna i webbläsare"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // The large price and session moves belong to the price chart, not fundamentals.
        if (financialMetric == null && valuationMetric == null) Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val heroHeadline = if (isCash) {
                formatStockMoney(stockDetail.currentValue, resolvedCurrency)
            } else {
                formatStockQuoteMoney(stockDetail.price, resolvedCurrency, nativeQuoteCurrency)
            }
            val canToggleEvents = !isCash && !incognitoModeEnabled &&
                (stockDetail.history.isNotEmpty() || canChartValuation)
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = if (canToggleEvents) minOf(62.dp, maxWidth * 0.19f) else 0.dp
                if (canToggleEvents) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart).width(side).heightIn(min = 48.dp)
                            .clip(StockShapes.Small).toggleable(
                            value = showChartEvents, role = Role.Switch,
                            onValueChange = { showChartEvents = it }
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        val colors = MaterialTheme.colorScheme
                        Box(
                            Modifier.width(29.dp).height(16.dp)
                                .background(if (showChartEvents) colors.primary else colors.surfaceVariant, CircleShape)
                                .padding(horizontal = 3.dp),
                            contentAlignment = if (showChartEvents) Alignment.CenterEnd else Alignment.CenterStart,
                        ) {
                            Box(Modifier.size(10.dp)
                                .background(if (showChartEvents) colors.onPrimary else colors.onSurfaceVariant, CircleShape))
                        }
                        Text(stockText("Events", "Händelser"), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    text = if (incognitoModeEnabled) "••••••" else heroHeadline,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = side),
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!incognitoModeEnabled && !isCash) {
                StockExtendedQuoteLabel(stockDetail.symbol, onFetchExtendedQuote, perShareQuote = true)
            }

            if (isCash) {
                val interestRate = stockDetail.cashInterestRatePercent?.takeIf { it.isFinite() } ?: 0.0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    if (stockDetail.dividendIncome > 0.0) {
                        val earnedPct = if (stockDetail.buyPrice > 0.0) {
                            (stockDetail.dividendIncome / stockDetail.buyPrice) * 100.0
                        } else {
                            null
                        }
                        val earnedText = buildString {
                            append(formatDetailSignedMoney(stockDetail.dividendIncome, resolvedCurrency))
                            earnedPct?.takeIf { it.isFinite() }?.let { append(" (${formatStockPercentValue(it)})") }
                        }
                        Text(
                            text = mask(earnedText),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (incognitoModeEnabled) MaterialTheme.colorScheme.onSurface else READ_STATE_COLOR
                        )
                        Text(
                            text = "Interest earned",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (interestRate > 0.0) {
                        val cadenceText = if ((stockDetail.cashInterestCadence ?: CashInterestCadence.YEARLY) == CashInterestCadence.MONTHLY) {
                            "month"
                        } else {
                            "year"
                        }
                        val modeText = if (stockDetail.cashInterestCompound) "compound" else "simple"
                        Text(
                            text = mask("${"%.2f".format(Locale.US, interestRate)}% / $cadenceText · $modeText"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = mask("Principal ${formatStockMoney(stockDetail.buyPrice, resolvedCurrency)}"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val deltaColor = when {
                    incognitoModeEnabled -> MaterialTheme.colorScheme.onSurface
                    rangePercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    rangePercent >= 0.0 -> READ_STATE_COLOR
                    else -> UNREAD_STATE_COLOR
                }
                val deltaLabel = if (incognitoModeEnabled) {
                    "••••"
                } else if (rangeTrend != null && rangePercent != null) {
                    "${formatDetailSignedMoney(rangeTrend, resolvedCurrency, nativeQuoteCurrency)} (${formatStockPercentValue(rangePercent)})"
                } else {
                    formatStockPercentValue(rangePercent)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = deltaLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = deltaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = chartRange.localizedLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (chartRange != StockChartRange.DAY && stockDetail.changePercent != null) {
                        val dayPct = stockDetail.changePercent
                        val dayColor = if (incognitoModeEnabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else if (dayPct >= 0.0) {
                            READ_STATE_COLOR
                        } else {
                            UNREAD_STATE_COLOR
                        }
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (incognitoModeEnabled) "${stockText("Today", "Idag")} •••" else "${stockText("Today", "Idag")} ${formatStockPercentValue(dayPct)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = dayColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (!incognitoModeEnabled && (stockDetail.history.isNotEmpty() || canChartValuation || canChartFinancials)) {
            val comparisonTransactions = StockUiPreferencesState.transactionsByHoldingId
            val chartTradeMarkers = remember(computedTransactions, stockDetail.dividendHistory, stockDetail.earningsHistory,
                comparedStocks, portfolioCompareCandidates, comparisonTransactions, showChartEvents) {
                if (!showChartEvents) emptyList() else buildList {
                    addAll(stockDetailChartMarkers(computedTransactions, stockDetail.dividendHistory, stockDetail.earningsHistory))
                    comparedStocks.forEach { item ->
                        val symbol = StockRepository.normalizeSymbol(item.symbol)
                        val transactions = portfolioCompareCandidates
                            .filter { StockRepository.normalizeSymbol(it.holding.symbol) == symbol }
                            .flatMap { candidate ->
                                StockRepository.computeHoldingMetrics(comparisonTransactions[candidate.holding.id].orEmpty()).transactions
                            }
                        stockDetailChartMarkers(transactions, item.snapshot?.dividendHistory.orEmpty(), item.snapshot?.earningsHistory.orEmpty())
                            .forEach { add(it.copy(seriesId = item.symbol, seriesCurrency = item.snapshot?.currency)) }
                    }
                }
            }
            val detailOverlays = remember(comparedStocks, comparedIntradayBySymbol, chartRange, intradayCompareSymbols) {
                comparedStocks.mapIndexedNotNull { idx, item ->
                    val sym = item.symbol.uppercase(Locale.US)
                    if (sym in intradayCompareSymbols && sym !in comparedIntradayBySymbol) return@mapIndexedNotNull null
                    val intra = comparedIntradayBySymbol[sym].orEmpty()
                    val pts = if (
                        intra.size >= 2 &&
                        (chartRange == StockChartRange.DAY || chartRange == StockChartRange.WEEK || chartRange == StockChartRange.MONTH)
                    ) {
                        intra
                    } else {
                        stockHistoryPointsForRange(
                            points = item.snapshot?.history.orEmpty(),
                            range = chartRange,
                            anchorDate = null
                        )
                    }
                    if (pts.size < 2) return@mapIndexedNotNull null
                    StockChartOverlaySeries(
                        id = item.symbol,
                        label = item.displaySymbol,
                        color = STOCK_OVERLAY_PALETTE[idx % STOCK_OVERLAY_PALETTE.size],
                        points = pts,
                    )
                }
            }
            if (comparedStocks.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "detail-compare-primary") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(trendTint.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(trendTint)
                            )
                            Text(
                                text = if (valuationMetric != null || financialMetric != null) stockDetail.displaySymbol
                                    else "${stockDetail.displaySymbol} ${formatStockPercentValue(rangePercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    items(comparedStocks.indices.toList(), key = { idx -> "cmp_${comparedStocks[idx].symbol}" }) { idx ->
                        val item = comparedStocks[idx]
                        val ovColor = STOCK_OVERLAY_PALETTE[idx % STOCK_OVERLAY_PALETTE.size]
                        val ovSeries = detailOverlays.firstOrNull { it.id.equals(item.symbol, ignoreCase = true) }
                        val ovPct = remember(ovSeries, item.snapshot?.changePercent, chartRange) {
                            ovSeries?.let { stockHistoryPercentChange(it.points) }
                                ?: if (chartRange == StockChartRange.DAY) item.snapshot?.changePercent else null
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ovColor.copy(alpha = 0.16f))
                                .clickable { removeComparedStock(item.symbol) }
                                .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ovColor)
                            )
                            Text(
                                text = if (valuationMetric != null || financialMetric != null) {
                                    item.displaySymbol
                                } else if (item.loading) {
                                    "${item.displaySymbol} …"
                                } else {
                                    "${item.displaySymbol} ${formatStockPercentValue(ovPct)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StockGlyph(
                                icon = StockNavIcon.Close,
                                size = 13.dp,
                                description = "Remove ${item.displaySymbol}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item(key = "detail-compare-add-more") {
                        Surface(
                            onClick = { showCompareDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                StockGlyph(
                                    icon = StockNavIcon.Add,
                                    size = 13.dp,
                                    description = "Add stock to compare",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stockText("Add", "Lägg till"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            val activeValuationMetric = valuationMetric
            val activeFinancialMetric = financialMetric.takeIf { canChartFinancials }
            // Keep the scroll target attached when switching between different chart renderers.
            Spacer(Modifier.fillMaxWidth().height(1.dp).bringIntoViewRequester(chartRequester))
            val chartModifier = Modifier.fillMaxWidth()
            if (activeFinancialMetric != null && onFetchFinancialHistory != null) {
                val labels = buildList<FinancialSeriesLabel> {
                    add(FinancialSeriesLabel(stockDetail.symbol, stockDetail.displaySymbol, trendTint))
                    comparedStocks.forEachIndexed { index, stock ->
                        if (none { it.symbol == stock.symbol }) {
                            add(FinancialSeriesLabel(
                                stock.symbol, stock.displaySymbol, STOCK_OVERLAY_PALETTE[index % STOCK_OVERLAY_PALETTE.size]
                            ))
                        }
                    }
                }
                StockFinancialChart(
                    activeFinancialMetric,
                    labels,
                    onFetchFinancialHistory,
                    onShowPrice = { financialMetric = null },
                    modifier = chartModifier,
                )
            } else if (activeValuationMetric != null) {
                val series = buildList {
                    add(StockValuationSeries(stockDetail.symbol, stockDetail.displaySymbol, trendTint, valuationHistory[stockDetail.symbol]?.get(activeValuationMetric).orEmpty()))
                    comparedStocks.forEachIndexed { index, stock ->
                        add(StockValuationSeries(
                            stock.symbol,
                            stock.displaySymbol,
                            STOCK_OVERLAY_PALETTE[index % STOCK_OVERLAY_PALETTE.size],
                            valuationHistory[stock.symbol]?.get(activeValuationMetric).orEmpty(),
                        ))
                    }
                }
                StockValuationChart(
                    metric = activeValuationMetric,
                    series = series,
                    loading = (listOf(stockDetail.symbol) + compareSymbolsKey).any { it !in valuationHistory },
                    chartRange = chartRange,
                    asOf = stockDetail.history.lastOrNull()?.date,
                    tradeMarkers = chartTradeMarkers,
                    seriesCurrency = resolvedCurrency,
                    onShowPrice = { valuationMetric = null },
                    modifier = chartModifier,
                )
            } else if (historyLoading) {
                Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else StockHistoryChart(
                points = rangePoints,
                currency = resolvedCurrency,
                trendTint = trendTint,
                plotBackground = Color.Transparent,
                tradeMarkers = chartTradeMarkers,
                overlays = detailOverlays,
                alignComparisonInteractions = true,
                primarySeriesLabel = stockDetail.displaySymbol,
                nativeQuoteCurrency = nativeQuoteCurrency,
                modifier = chartModifier.height(210.dp)
            )
            if (activeFinancialMetric == null) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
                ) {
                    items(StockChartRange.entries, key = { it.name }) { range ->
                        StockHomeChoice(range.localizedLabel(), range == chartRange) { chartRange = range }
                    }
                }
            }
            if (comparedStocks.isNotEmpty()) {
                StockHomeRule()
                StockKeyMetricsComparisonSection(
                    primaryDetail = stockDetail,
                    primaryCurrency = resolvedCurrency,
                    primaryRangePct = rangePercent,
                    primaryColor = trendTint,
                    comparedStocks = comparedStocks,
                    detailOverlays = detailOverlays,
                    chartRange = chartRange,
                    onRemoveCompared = ::removeComparedStock,
                    onAddMore = { showCompareDialog = true },
                    valuationMetric = valuationMetric,
                    financialChartActive = activeFinancialMetric != null,
                    onSelectValuationMetric = if (canChartValuation || canChartFinancials) ::selectValuationMetric else null,
                )
            }
        } else if (incognitoModeEnabled) {
            Text(
                text = "Chart hidden in incognito mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        StockHomeRule()

        // 3. Position Section (dedicated, separate from performance)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailSectionTitle(title = stockText("Position", "Innehav"))
                when {
                    portfolioWeightPct != null && portfolioWeightPct > 0.0 -> {
                        val ofPortfolio = stockText("of portfolio", "av portföljen")
                        Text(
                            text = if (incognitoModeEnabled) {
                                "•••% $ofPortfolio"
                            } else {
                                "${"%.1f".format(Locale.US, portfolioWeightPct)}% $ofPortfolio"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    isWatchlist -> {
                        Text(
                            text = stockText("Watchlist", "Bevakningslista"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isCash) {
                DetailMetricPair(
                    leftLabel = stockText("Balance", "Saldo"),
                    leftValue = mask(formatStockMoney(stockDetail.currentValue, resolvedCurrency)),
                    rightLabel = stockText("Principal", "Insatt belopp"),
                    rightValue = mask(formatStockMoney(stockDetail.buyPrice, resolvedCurrency))
                )
                DetailMetricPair(
                    leftLabel = stockText("Currency", "Valuta"),
                    leftValue = mask(resolvedCurrency ?: "SEK"),
                    rightLabel = stockText("Interest earned", "Intjänad ränta"),
                    rightValue = mask(formatStockMoney(stockDetail.dividendIncome, resolvedCurrency)),
                    rightColor = if (!incognitoModeEnabled && stockDetail.dividendIncome > 0.0) {
                        READ_STATE_COLOR
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            } else if (isWatchlist) {
                Text(
                    text = if (isFund) {
                        stockText(
                            "Not holding units yet. Record a buy to track position value, weight, and P/L.",
                            "Du äger inga andelar ännu. Registrera ett köp för att följa värde, portföljvikt och resultat."
                        )
                    } else {
                        stockText(
                            "Not holding shares yet. Record a buy to track position value, weight, and P/L.",
                            "Du äger inga aktier ännu. Registrera ett köp för att följa värde, portföljvikt och resultat."
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!incognitoModeEnabled && onSaveStockTransaction != null) {
                    StockInlineTextButton(
                        text = stockText("+ Record buy", "+ Registrera köp"),
                        onClick = { openTransactionDialog(null) },
                    )
                }
            } else {
                if (useValuedPosition && (positionCurrency != resolvedCurrency || positionSettlementCurrency != null)) {
                    val paidInWord = stockText("Paid in", "Betald i")
                    val shownInWord = stockText("Shown in", "Visas i")
                    val fxAdjWord = stockText("FX-adjusted in", "Valutajusterad i")
                    val fxNote = buildString {
                        if (positionSettlementCurrency != null) {
                            append("$paidInWord $positionSettlementCurrency")
                            if (positionCurrency != null && positionCurrency != positionSettlementCurrency) {
                                append(" · $shownInWord $positionCurrency")
                            }
                        } else if (positionCurrency != null) {
                            append("$fxAdjWord $positionCurrency")
                        }
                    }
                    if (fxNote.isNotBlank()) {
                        Text(
                            text = mask(fxNote),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                DetailMetricPair(
                    leftLabel = stockText("Market value", "Marknadsvärde"),
                    leftValue = mask(formatStockMoney(positionCurrentValue, positionCurrency)),
                    rightLabel = if (isFund) stockText("Units", "Andelar") else stockText("Shares", "Antal"),
                    rightValue = mask(formatStockShares(stockDetail.shares))
                )
                DetailMetricPair(
                    leftLabel = stockText("Average cost", "GAV"),
                    leftValue = mask(formatStockMoney(positionAverageCost, positionCurrency)),
                    rightLabel = stockText("Cost basis", "Anskaffningsvärde"),
                    rightValue = mask(formatStockMoney(costBasis, positionCurrency))
                )
            }
        }

        StockHomeRule()

        // 4. Separate Performance (Stocks / Funds) OR Cash Interest (Cash) Section
        if (isCash) {
            val interestRate = stockDetail.cashInterestRatePercent?.takeIf { it.isFinite() } ?: 0.0
            val interestActive = interestRate > 0.0
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DetailSectionTitle(title = stockText("Cash interest", "Ränta"))
                    if (!incognitoModeEnabled && onSaveCashHolding != null) {
                        StockInlineTextButton(
                            text = stockText("Edit", "Redigera"),
                            onClick = { openCashDialog() },
                        )
                    }
                }
                DetailKeyValueRow(
                    label = stockText("Interest", "Ränta"),
                    value = mask(if (interestActive) stockText("Active", "Aktiv") else stockText("Off", "Av")),
                    valueColor = if (!incognitoModeEnabled && interestActive) READ_STATE_COLOR else MaterialTheme.colorScheme.onSurface
                )
                if (interestActive) {
                    val cadenceLabel = if ((stockDetail.cashInterestCadence ?: CashInterestCadence.YEARLY) == CashInterestCadence.MONTHLY) {
                        stockText("Per month", "Per månad")
                    } else {
                        stockText("Per year", "Per år")
                    }
                    StockHomeRule()
                    DetailKeyValueRow(
                        label = stockText("Rate", "Räntesats"),
                        value = mask("${"%.2f".format(Locale.US, interestRate)}%")
                    )
                    StockHomeRule()
                    DetailKeyValueRow(
                        label = stockText("Cadence", "Intervall"),
                        value = mask(cadenceLabel)
                    )
                    StockHomeRule()
                    DetailKeyValueRow(
                        label = stockText("Calculation", "Beräkning"),
                        value = mask(if (stockDetail.cashInterestCompound) stockText("Compound", "Ränta på ränta") else stockText("Simple", "Enkel ränta"))
                    )
                }
                StockHomeRule()
                DetailKeyValueRow(
                    label = stockText("Interest earned", "Intjänad ränta"),
                    value = mask(formatStockMoney(stockDetail.dividendIncome, resolvedCurrency)),
                    valueColor = if (!incognitoModeEnabled && stockDetail.dividendIncome > 0.0) {
                        READ_STATE_COLOR
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        } else {
            val unrealizedColor = when {
                incognitoModeEnabled -> MaterialTheme.colorScheme.onSurface
                positionUnrealizedPnL > 0.0 -> READ_STATE_COLOR
                positionUnrealizedPnL < 0.0 -> UNREAD_STATE_COLOR
                else -> MaterialTheme.colorScheme.onSurface
            }
            val realizedColor = when {
                incognitoModeEnabled -> MaterialTheme.colorScheme.onSurface
                positionRealizedPnL > 0.0 -> READ_STATE_COLOR
                positionRealizedPnL < 0.0 -> UNREAD_STATE_COLOR
                else -> MaterialTheme.colorScheme.onSurface
            }
            val periodColor = when {
                incognitoModeEnabled || rangePercent == null -> MaterialTheme.colorScheme.onSurface
                rangePercent >= 0.0 -> READ_STATE_COLOR
                else -> UNREAD_STATE_COLOR
            }
            val unrealizedDisplay = buildString {
                append(formatDetailSignedMoney(positionUnrealizedPnL, positionCurrency))
                unrealizedPct?.takeIf { it.isFinite() }?.let { append(" (${formatStockPercentValue(it)})") }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailSectionTitle(title = stockText("Performance", "Utveckling"))
                DetailMetricPair(
                    leftLabel = stockText("Unrealized P/L", "Orealiserat resultat"),
                    leftValue = mask(unrealizedDisplay),
                    leftColor = unrealizedColor,
                    rightLabel = stockText("Realized P/L", "Realiserat resultat"),
                    rightValue = mask(formatDetailSignedMoney(positionRealizedPnL, positionCurrency)),
                    rightColor = realizedColor
                )
                DetailMetricPair(
                    leftLabel = stockText("Dividend income", "Utdelningar"),
                    leftValue = mask(formatStockMoney(positionDividendIncome, positionCurrency)),
                    leftColor = if (!incognitoModeEnabled && positionDividendIncome > 0.0) {
                        READ_STATE_COLOR
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    rightLabel = stockText("${chartRange.label} return", "Avkastning (${chartRange.localizedLabel()})"),
                    rightValue = mask(formatStockPercentValue(rangePercent)),
                    rightColor = periodColor
                )

                val divShareLabel = stockText("Dividend / share", "Utdelning / aktie")
                val exDivLabel = stockText("Ex-dividend date", "X-dag utdelning")
                val nextEarnLabel = stockText("Next earnings", "Nästa rapport")
                val incomeEventRows = buildList<Pair<String, String>> {
                    stockDetail.dividendPerShare?.takeIf { it.isFinite() }?.let { div ->
                        val base = formatStockMoney(div, resolvedCurrency)
                        val yieldPart = dividendYieldPct?.let { " (${"%.2f".format(Locale.US, it)}%)" }.orEmpty()
                        add(divShareLabel to "$base$yieldPart")
                    }
                    stockDetail.exDividendDate?.takeIf { it.isNotBlank() }?.let { add(exDivLabel to it) }
                    stockDetail.earningsDate?.takeIf { it.isNotBlank() }?.let { add(nextEarnLabel to it) }
                }
                if (incomeEventRows.isNotEmpty()) {
                    Column(modifier = Modifier.padding(top = 2.dp)) {
                        incomeEventRows.forEachIndexed { idx, (label, value) ->
                            if (idx > 0) StockHomeRule()
                            DetailKeyValueRow(label = label, value = mask(value))
                        }
                    }
                }
            }
        }

        // 5. Company Facts / Fund Facts / Account Facts (readable dense editorial facts)
        StockHomeRule()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DetailSectionTitle(
                title = when {
                    isCash -> stockText("Account facts", "Kontofakta")
                    isFund -> stockText("Fund facts", "Fondfakta")
                    else -> stockText("Company facts", "Bolagsfakta")
                }
            )

            if (isCash) {
                val cashFacts = listOf(
                    Triple(stockText("Source", "Bank / källa"), mask(stockDetail.sourceName?.ifBlank { stockDetail.companyName } ?: stockDetail.companyName), if (!incognitoModeEnabled) ({ onCopyCode(detail.code) }) else null),
                    Triple(stockText("Currency", "Valuta"), mask(resolvedCurrency ?: "SEK"), null),
                    Triple(stockText("Tracked since", "Bevakad sedan"), mask(formatStoredUtcTimestampForDisplay(detail.addedAt)), null)
                )
                Column {
                    cashFacts.forEachIndexed { idx, (label, value, click) ->
                        if (idx > 0) StockHomeRule()
                        DetailKeyValueRow(label = label, value = value, onClick = click)
                    }
                }
                stockDetail.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                    StockHomeRule()
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stockText("Description", "Beskrivning"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = mask(notes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                val ratioItems = listOf(
                    StockValuationMetric.TRAILING_PE to (StockValuationMetric.TRAILING_PE.localizedLabel() to stockDetail.trailingPeRatio),
                    StockValuationMetric.FORWARD_PE to (StockValuationMetric.FORWARD_PE.localizedLabel() to stockDetail.forwardPeRatio),
                    StockValuationMetric.PEG to (StockValuationMetric.PEG.localizedLabel() to stockDetail.pegRatio),
                    StockValuationMetric.PRICE_SALES to (StockValuationMetric.PRICE_SALES.localizedLabel() to stockDetail.psRatio),
                )
                val targetLabel = stockText("1Y analyst target", "Riktkurs 1 år")
                val sectorLabel = stockText("Sector", "Sektor")
                val industryLabel = stockText("Industry", "Bransch")
                val countryLabel = stockText("Country", "Land")
                val exchangeLabel = stockText("Exchange", "Börs")
                val currencyLabel = stockText("Currency", "Valuta")
                val updatedLabel = stockText("Updated", "Uppdaterad")
                val trackedLabel = stockText("Tracked since", "Bevakad sedan")
                val factRows = buildList<DetailFactItem> {
                    for ((metric, labelAndVal) in ratioItems) {
                        val (metricLabel, value) = labelAndVal
                        add(DetailFactItem(
                            label = metricLabel,
                            value = mask(value?.takeIf(Double::isFinite)?.let { "%.2f".format(Locale.US, it) } ?: "-"),
                            valueColor = if (canChartValuation) MaterialTheme.colorScheme.primary else null,
                            onClick = if (canChartValuation) ({ selectValuationMetric(metric) }) else null,
                        ))
                    }
                    stockDetail.analystTargetOneYear?.takeIf { it.isFinite() }?.let { target ->
                        val base = formatStockQuoteMoney(target, resolvedCurrency, nativeQuoteCurrency)
                        val upside = targetUpsidePct?.takeIf { it.isFinite() }?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                        val targetTint = when {
                            incognitoModeEnabled || targetUpsidePct == null -> MaterialTheme.colorScheme.onSurface
                            targetUpsidePct >= 0.0 -> READ_STATE_COLOR
                            else -> UNREAD_STATE_COLOR
                        }
                        add(DetailFactItem(targetLabel, mask("$base$upside"), valueColor = targetTint))
                    }
                    stockDetail.sector?.takeIf { it.isNotBlank() }?.let { add(DetailFactItem(sectorLabel, mask(it))) }
                    stockDetail.industry?.takeIf { it.isNotBlank() }?.let { add(DetailFactItem(industryLabel, mask(it))) }
                    stockDetail.country?.takeIf { it.isNotBlank() }?.let { add(DetailFactItem(countryLabel, mask(it))) }
                    stockDetail.exchange?.takeIf { it.isNotBlank() }?.let { add(DetailFactItem(exchangeLabel, mask(it))) }
                    resolvedCurrency?.takeIf { it.isNotBlank() }?.let { add(DetailFactItem(currencyLabel, mask(it))) }
                    add(
                        DetailFactItem(
                            label = identifierLabel,
                            value = mask(identifierValue),
                            onClick = if (!incognitoModeEnabled) ({ onCopyCode(detail.code) }) else null
                        )
                    )
                    add(
                        DetailFactItem(
                            label = updatedLabel,
                            value = mask(stockDetail.updatedLabel ?: formatStoredUtcTimestampForDisplay(detail.fetchedAt))
                        )
                    )
                    add(
                        DetailFactItem(
                            label = trackedLabel,
                            value = mask(formatStoredUtcTimestampForDisplay(detail.addedAt))
                        )
                    )
                }
                Column {
                    factRows.forEachIndexed { idx, item ->
                        if (idx > 0) StockHomeRule()
                        DetailKeyValueRow(
                            label = item.label,
                            value = item.value,
                            valueColor = item.valueColor ?: MaterialTheme.colorScheme.onSurface,
                            onClick = item.onClick
                        )
                    }
                }
            }
        }

        if (canChartFinancials) {
            StockHomeRule()
            StockFinancialsSection(financialMetric, ::selectFinancialMetric)
        }

        // 6. Inline Transactions Ledger (Stocks & Funds, respects Table vs Cards/Flat layout preference)
        if (!isCash) {
            StockHomeRule()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val txTitleBase = stockText("Transactions", "Transaktioner")
                    DetailSectionTitle(
                        title = if (computedTransactions.isEmpty()) txTitleBase else "$txTitleBase (${computedTransactions.size})"
                    )
                    if (!incognitoModeEnabled && onSaveStockTransaction != null) {
                        StockInlineTextButton(
                            text = stockText("+ Add", "+ Lägg till"),
                            onClick = { openTransactionDialog(null) },
                        )
                    }
                }

                if (computedTransactions.isEmpty()) {
                    Text(
                        text = stockText("No transactions recorded yet.", "Inga transaktioner registrerade ännu."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stockText(
                            "Tap a buy or sell row to edit. Dividend rows are automatic.",
                            "Tryck på ett köp eller sälj för att redigera. Utdelningar läggs till automatiskt."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val visibleRows = if (showAllTransactions) computedTransactions else computedTransactions.take(5)
                    if (StockUiPreferencesState.transactionLayoutMode == StockTransactionLayoutMode.TABLE) {
                        DetailTransactionsTable(
                            rows = visibleRows,
                            currency = resolvedCurrency,
                            isFund = isFund,
                            incognitoModeEnabled = incognitoModeEnabled,
                            onRowClick = if (onSaveStockTransaction != null) {
                                { tx ->
                                    if (!incognitoModeEnabled && tx.type != StockTransactionType.DIVIDEND) {
                                        openTransactionDialog(tx)
                                    }
                                }
                            } else {
                                null
                            }
                        )
                    } else {
                        Column {
                            visibleRows.forEachIndexed { idx, row ->
                                if (idx > 0) StockHomeRule()
                                DetailTransactionRow(
                                    row = row,
                                    currency = resolvedCurrency,
                                    incognitoModeEnabled = incognitoModeEnabled,
                                    onClick = {
                                        if (!incognitoModeEnabled && onSaveStockTransaction != null && row.transaction.type != StockTransactionType.DIVIDEND) {
                                            openTransactionDialog(row.transaction)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (computedTransactions.size > 5) {
                        StockInlineTextButton(
                            text = if (showAllTransactions) {
                                stockText("Show fewer", "Visa färre")
                            } else {
                                stockText("Show all ${computedTransactions.size} transactions", "Visa alla ${computedTransactions.size} transaktioner")
                            },
                            onClick = { showAllTransactions = !showAllTransactions },
                        )
                    }
                }
            }
        }

        // 7. Collection, Rating & Manage Actions
        StockHomeRule()
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val statusColor = stockStatusColor(stockDetail.collectionName)
            val statusChipShape = StockShapes.Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !incognitoModeEnabled) { onToggleReadStatus(detail.code) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stockText("Collection", "Samling"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .clip(statusChipShape)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    AccentPulseOverlay(
                        triggerKey = stockDetail.collectionName,
                        tint = statusColor,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(statusChipShape)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = mask(stockCollectionLabel(stockStatusLabel(stockDetail.collectionName))),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }
            }

            if (!isCash) {
                StockHomeRule()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stockText("Rating", "Betyg"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (incognitoModeEnabled) "•/5" else "${detail.rating}/5",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (index in 1..5) {
                            val filled = index <= detail.rating
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        enabled = !incognitoModeEnabled
                                    ) { onSetRating(detail.code, index) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (filled) "★" else "☆",
                                    modifier = Modifier.privacyObfuscate(
                                        enabled = incognitoModeEnabled,
                                        overlayColor = privacyOverlay
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (filled) RATING_STAR_GOLD else RATING_STAR_MUTED
                                )
                            }
                        }
                        if (detail.rating > 0) {
                            StockInlineTextButton(
                                text = stockText("Reset", "Nollställ"),
                                onClick = { onResetRating(detail.code) },
                                enabled = !incognitoModeEnabled,
                            )
                        }
                    }
                }
            }
        }

        // 8. Bottom Manage Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canEdit = if (isCash) {
                onSaveCashHolding != null
            } else {
                onUpdateStockTicker != null || onPickCustomThumbnail != null || onSaveStockTransaction != null
            }
            if (canEdit) {
                StockTonalButton(
                    text = if (isCash) stockText("Edit cash", "Redigera kontanter") else stockText("Edit holding", "Redigera innehav"),
                    onClick = {
                        if (isCash) {
                            openCashDialog()
                        } else {
                            tickerInput = stockDetail.displaySymbol
                            showEditHoldingDialog = true
                        }
                    },
                    enabled = !incognitoModeEnabled,
                    modifier = Modifier.weight(1f),
                )
            }
            StockOutlinedButton(
                text = stockText("Delete", "Ta bort"),
                onClick = { onDelete(detail.code) },
                enabled = !incognitoModeEnabled,
                destructive = true,
            )
        }
    }

    // Dialog 1: Add / Edit Transaction (Stocks & Funds)
    if (txDialogOpen && !isCash && onSaveStockTransaction != null) {
        val parsedShares = txSharesInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedPrice = txPriceInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedTotal = txTotalInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedFees = txFeesInput.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
        val parsedDate = runCatching { LocalDate.parse(txDateInput.trim()) }.getOrNull()
        val activeSettlement = txSettlementCurrency?.takeIf { resolvedCurrency != null && !it.equals(resolvedCurrency, ignoreCase = true) }
        val inputCurrencyLabel = if (activeSettlement != null && txEnterInSettlement) activeSettlement else resolvedCurrency

        LaunchedEffect(txDialogOpen, activeSettlement, parsedDate, resolvedCurrency) {
            if (activeSettlement == null || resolvedCurrency == null || parsedDate == null) {
                txResolvedFxRate = null
                txFxLoading = false
                return@LaunchedEffect
            }
            val cached = StockCurrencyConverter(
                rawExchangeRates = StockUiPreferencesState.exchangeRates,
                rawHistoricalRates = StockUiPreferencesState.historicalExchangeRates,
            ).resolveRateOnDate(resolvedCurrency, activeSettlement, parsedDate)
            if (cached != null && cached.isFinite() && cached > 0.0) {
                txResolvedFxRate = cached
            }
            if (onResolveHistoricalFxRate != null) {
                txFxLoading = true
                val fetched = onResolveHistoricalFxRate(resolvedCurrency, activeSettlement, parsedDate)
                if (fetched != null && fetched.isFinite() && fetched > 0.0) {
                    txResolvedFxRate = fetched
                }
                txFxLoading = false
            }
        }

        val fxReady = activeSettlement == null || !txEnterInSettlement || (txResolvedFxRate != null && txResolvedFxRate!! > 0.0)
        val valid = parsedShares != null && parsedShares > 0.0 &&
            parsedPrice != null && parsedPrice >= 0.0 &&
            parsedFees >= 0.0 && parsedDate != null && fxReady

        StockDialogShell(
            title = if (txEditingId != null) {
                stockText("Edit transaction", "Redigera transaktion")
            } else {
                stockText("New transaction", "Ny transaktion")
            },
            onDismiss = { txDialogOpen = false },
            maxHeight = 620.dp,
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { txDialogOpen = false },
                )
                StockPrimaryButton(
                    text = if (txEditingId != null) stockText("Save", "Spara") else stockText("Add", "Lägg till"),
                    onClick = {
                        val fxRateForSave = txResolvedFxRate?.takeIf { it.isFinite() && it > 0.0 }
                        val nativePrice = if (activeSettlement != null && txEnterInSettlement && fxRateForSave != null) {
                            (parsedPrice ?: 0.0) / fxRateForSave
                        } else {
                            parsedPrice ?: 0.0
                        }
                        val nativeFees = if (activeSettlement != null && txEnterInSettlement && fxRateForSave != null) {
                            parsedFees / fxRateForSave
                        } else {
                            parsedFees
                        }
                        val err = onSaveStockTransaction(
                            detail.code,
                            txEditingId,
                            StockTransactionDraft(
                                type = txType,
                                shares = parsedShares ?: 0.0,
                                price = nativePrice,
                                date = parsedDate ?: LocalDate.now(),
                                fees = nativeFees,
                                settlementCurrency = activeSettlement,
                                settlementFxRate = if (activeSettlement != null) fxRateForSave else null,
                            )
                        )
                        if (err == null) {
                            txDialogOpen = false
                        } else {
                            txError = err
                        }
                    },
                    enabled = valid && !incognitoModeEnabled,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StockHomeChoice(stockText("Buy", "Köp"), txType == StockTransactionType.BUY) { txType = StockTransactionType.BUY }
                    StockHomeChoice(stockText("Sell", "Sälj"), txType == StockTransactionType.SELL) { txType = StockTransactionType.SELL }
                }
                if (resolvedCurrency != null) {
                    val settlementChoices = remember(resolvedCurrency) {
                        listOf(null to resolvedCurrency) +
                            listOf("SEK", "USD", "EUR", "GBP", "NOK", "DKK")
                                .filterNot { it.equals(resolvedCurrency, ignoreCase = true) }
                                .map { it to it }
                    }
                    Text(
                        text = stockText("Paid in currency", "Betald i valuta"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(settlementChoices, key = { it.first ?: "native" }) { (code, label) ->
                            val selected = txSettlementCurrency == code
                            StockHomeChoice(label, selected) {
                                txSettlementCurrency = code
                                if (code == null) {
                                    txEnterInSettlement = false
                                }
                                txError = null
                            }
                        }
                    }
                    if (activeSettlement != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stockText("Enter price in:", "Ange kurs i:"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StockHomeChoice(resolvedCurrency, !txEnterInSettlement) {
                                txEnterInSettlement = false
                            }
                            StockHomeChoice(activeSettlement, txEnterInSettlement) {
                                txEnterInSettlement = true
                            }
                        }
                        val fxText = when {
                            txFxLoading && txResolvedFxRate == null -> stockText(
                                "Fetching $resolvedCurrency/$activeSettlement rate for $txDateInput...",
                                "Hämtar $resolvedCurrency/$activeSettlement för $txDateInput..."
                            )
                            txResolvedFxRate != null -> {
                                val rate = txResolvedFxRate!!
                                val base = "1 $resolvedCurrency = ${"%.3f".format(Locale.US, rate)} $activeSettlement ($txDateInput)"
                                val preview = if (parsedPrice != null && parsedPrice > 0.0) {
                                    if (txEnterInSettlement) {
                                        " · ≈ ${formatStockMoney(parsedPrice / rate, resolvedCurrency)}"
                                    } else {
                                        " · ≈ ${formatStockMoney(parsedPrice * rate, activeSettlement)}"
                                    }
                                } else {
                                    ""
                                }
                                "$base$preview"
                            }
                            else -> stockText(
                                "FX rate unavailable yet — will apply automatically once loaded.",
                                "Växelkurs saknas ännu — tillämpas automatiskt när den laddats."
                            )
                        }
                        Text(
                            text = fxText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                OutlinedTextField(
                    value = txSharesInput,
                    onValueChange = {
                        txSharesInput = it
                        txError = null
                        if (isFund) {
                            val sharesVal = it.trim().replace(',', '.').toDoubleOrNull()
                            when {
                                sharesVal != null && sharesVal > 0.0 && parsedTotal != null -> {
                                    txPriceInput = "%.4f".format(Locale.US, parsedTotal / sharesVal)
                                }
                                sharesVal != null && sharesVal > 0.0 && parsedPrice != null -> {
                                    txTotalInput = "%.2f".format(Locale.US, sharesVal * parsedPrice)
                                }
                            }
                        }
                    },
                    label = { Text(if (isFund) stockText("Units", "Andelar") else stockText("Shares", "Antal")) },
                    singleLine = true,
                    shape = StockShapes.Control,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isFund) {
                    OutlinedTextField(
                        value = txTotalInput,
                        onValueChange = {
                            txTotalInput = it
                            txError = null
                            val totalVal = it.trim().replace(',', '.').toDoubleOrNull()
                            val sharesVal = txSharesInput.trim().replace(',', '.').toDoubleOrNull()
                            val priceVal = txPriceInput.trim().replace(',', '.').toDoubleOrNull()
                            when {
                                totalVal != null && sharesVal != null && sharesVal > 0.0 -> {
                                    txPriceInput = "%.4f".format(Locale.US, totalVal / sharesVal)
                                }
                                totalVal != null && priceVal != null && priceVal > 0.0 -> {
                                    txSharesInput = formatStockShares(totalVal / priceVal)
                                }
                            }
                        },
                        label = { Text(stockText("Total amount", "Totalt belopp")) },
                        singleLine = true,
                        shape = StockShapes.Control,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = txPriceInput,
                    onValueChange = {
                        txPriceInput = it
                        txError = null
                        if (isFund) {
                            val priceVal = it.trim().replace(',', '.').toDoubleOrNull()
                            when {
                                priceVal != null && priceVal >= 0.0 && parsedShares != null && parsedShares > 0.0 -> {
                                    txTotalInput = "%.2f".format(Locale.US, parsedShares * priceVal)
                                }
                                priceVal != null && priceVal > 0.0 && parsedTotal != null -> {
                                    txSharesInput = formatStockShares(parsedTotal / priceVal)
                                }
                            }
                        }
                    },
                    label = {
                        val base = if (isFund) stockText("Price / unit", "Kurs / andel") else stockText("Price / share", "Kurs / aktie")
                        Text(if (inputCurrencyLabel != null) "$base ($inputCurrencyLabel)" else base)
                    },
                    singleLine = true,
                    shape = StockShapes.Control,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = txDateInput,
                    onValueChange = {},
                    label = { Text(stockText("Date", "Datum")) },
                    readOnly = true,
                    singleLine = true,
                    shape = StockShapes.Control,
                    trailingIcon = {
                        StockInlineTextButton(
                            text = stockText("Pick", "Välj"),
                            onClick = { pickDate(txDateInput) { txDateInput = it } },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { pickDate(txDateInput) { txDateInput = it } }
                )
                OutlinedTextField(
                    value = txFeesInput,
                    onValueChange = {
                        txFeesInput = it
                        txError = null
                    },
                    label = {
                        val base = stockText("Fees / commission", "Courtage / avgifter")
                        Text(if (inputCurrencyLabel != null) "$base ($inputCurrencyLabel)" else base)
                    },
                    singleLine = true,
                    shape = StockShapes.Control,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                txError?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (!valid) {
                    Text(
                        text = stockText(
                            "Use a valid date plus non-negative numbers. Shares must be greater than zero.",
                            "Ange giltigt datum och positiva tal. Antal måste vara större än noll."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (txEditingId != null && (onDeleteStockTransactionMatching != null || onDeleteStockTransaction != null)) {
                    StockInlineTextButton(
                        text = stockText("Delete transaction", "Ta bort transaktion"),
                        destructive = true,
                        onClick = {
                            val err = txEditingOriginal?.let { orig ->
                                onDeleteStockTransactionMatching?.invoke(detail.code, orig)
                            } ?: onDeleteStockTransaction?.invoke(detail.code, txEditingId!!)
                            if (err == null) {
                                txDialogOpen = false
                            } else {
                                txError = err
                            }
                        },
                    )
                }
            }
        }
    }

    // Dialog 2: Edit Stock Holding (Ticker/ISIN + Custom Image)
    if (showEditHoldingDialog && !isCash) {
        val normalizedTicker = tickerInput.trim().uppercase(Locale.US)
        val tickerChanged = normalizedTicker.isNotBlank() &&
            !normalizedTicker.equals(stockDetail.displaySymbol, ignoreCase = true)

        StockDialogShell(
            title = stockText("Edit holding", "Redigera innehav"),
            onDismiss = { showEditHoldingDialog = false },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showEditHoldingDialog = false },
                )
                StockPrimaryButton(
                    text = if (tickerChanged && onUpdateStockTicker != null) {
                        stockText("Save", "Spara")
                    } else {
                        stockText("Done", "Klar")
                    },
                    onClick = {
                        if (tickerChanged && onUpdateStockTicker != null) {
                            onUpdateStockTicker(detail.code, normalizedTicker)
                        }
                        showEditHoldingDialog = false
                    },
                    enabled = (onUpdateStockTicker == null || normalizedTicker.isNotBlank()) && !incognitoModeEnabled,
                )
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onUpdateStockTicker != null) {
                    OutlinedTextField(
                        value = tickerInput,
                        onValueChange = { tickerInput = it },
                        label = { Text("Ticker / ISIN") },
                        singleLine = true,
                        shape = StockShapes.Control,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (onPickCustomThumbnail != null || (!stockDetail.customThumbnailUrl.isNullOrBlank() && onClearCustomThumbnail != null)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onPickCustomThumbnail != null) {
                            StockTonalButton(
                                text = if (stockDetail.customThumbnailUrl.isNullOrBlank()) {
                                    stockText("Choose image", "Välj bild")
                                } else {
                                    stockText("Replace image", "Byt bild")
                                },
                                onClick = { onPickCustomThumbnail(detail.code) },
                                enabled = !incognitoModeEnabled,
                            )
                        }
                        if (!stockDetail.customThumbnailUrl.isNullOrBlank() && onClearCustomThumbnail != null) {
                            StockInlineTextButton(
                                text = stockText("Remove", "Ta bort"),
                                onClick = { onClearCustomThumbnail(detail.code) },
                                enabled = !incognitoModeEnabled,
                                destructive = true,
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog 3: Edit Cash Entry
    if (showEditHoldingDialog && isCash && onSaveCashHolding != null) {
        val parsedAmount = cashAmountInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedRate = cashRateInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedStart = runCatching { LocalDate.parse(cashStartDateInput.trim()) }.getOrNull()
        val cashValid = cashLabelInput.trim().isNotBlank() &&
            cashSourceInput.trim().isNotBlank() &&
            cashCurrencyInput.trim().isNotBlank() &&
            parsedAmount != null && parsedAmount >= 0.0 &&
            parsedStart != null &&
            (!cashInterestEnabled || (parsedRate != null && parsedRate >= 0.0))

        StockDialogShell(
            title = stockText("Edit cash account", "Redigera sparkonto"),
            onDismiss = { showEditHoldingDialog = false },
            maxHeight = 620.dp,
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showEditHoldingDialog = false },
                )
                StockPrimaryButton(
                    text = stockText("Save", "Spara"),
                    onClick = {
                        val err = onSaveCashHolding(
                            detail.code,
                            cashLabelInput,
                            cashSourceInput,
                            cashNotesInput,
                            cashCurrencyInput,
                            parsedAmount ?: 0.0,
                            if (cashInterestEnabled) parsedRate ?: 0.0 else 0.0,
                            cashCadence,
                            cashCompound,
                            parsedStart ?: LocalDate.now()
                        )
                        if (err == null) {
                            showEditHoldingDialog = false
                        } else {
                            cashError = err
                        }
                    },
                    enabled = cashValid && !incognitoModeEnabled,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cashLabelInput,
                    onValueChange = { cashLabelInput = it; cashError = null },
                    label = { Text(stockText("Name", "Namn")) },
                    singleLine = true,
                    shape = StockShapes.Control,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cashSourceInput,
                    onValueChange = { cashSourceInput = it; cashError = null },
                    label = { Text(stockText("Source / bank", "Bank / källa")) },
                    singleLine = true,
                    shape = StockShapes.Control,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cashNotesInput,
                    onValueChange = { cashNotesInput = it; cashError = null },
                    label = { Text(stockText("Description", "Beskrivning")) },
                    minLines = 2,
                    maxLines = 4,
                    shape = StockShapes.Control,
                    modifier = Modifier.fillMaxWidth()
                )
                val currencyOptions = remember {
                    StockDisplayCurrency.entries.mapNotNull { it.currencyCode }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(currencyOptions, key = { it }) { code ->
                        StockHomeChoice(code, cashCurrencyInput.equals(code, ignoreCase = true)) {
                            cashCurrencyInput = code
                            cashError = null
                        }
                    }
                }
                OutlinedTextField(
                    value = cashAmountInput,
                    onValueChange = { cashAmountInput = it; cashError = null },
                    label = { Text(stockText("Principal amount", "Insatt belopp")) },
                    singleLine = true,
                    shape = StockShapes.Control,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                StockSwitchRow(
                    label = stockText("Interest", "Ränta"),
                    checked = cashInterestEnabled,
                    onCheckedChange = { cashInterestEnabled = it; cashError = null },
                )
                if (cashInterestEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StockHomeChoice(stockText("Per year", "Per år"), cashCadence == CashInterestCadence.YEARLY) {
                            cashCadence = CashInterestCadence.YEARLY
                        }
                        StockHomeChoice(stockText("Per month", "Per månad"), cashCadence == CashInterestCadence.MONTHLY) {
                            cashCadence = CashInterestCadence.MONTHLY
                        }
                    }
                    OutlinedTextField(
                        value = cashRateInput,
                        onValueChange = { cashRateInput = it; cashError = null },
                        label = { Text(stockText("Interest %", "Ränta %")) },
                        singleLine = true,
                        shape = StockShapes.Control,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StockHomeChoice(stockText("Compound", "Ränta på ränta"), cashCompound) { cashCompound = true }
                        StockHomeChoice(stockText("Simple", "Enkel ränta"), !cashCompound) { cashCompound = false }
                    }
                }
                OutlinedTextField(
                    value = cashStartDateInput,
                    onValueChange = {},
                    label = { Text(stockText("Started saving", "Startdatum")) },
                    readOnly = true,
                    singleLine = true,
                    shape = StockShapes.Control,
                    trailingIcon = {
                        StockInlineTextButton(
                            text = stockText("Pick", "Välj"),
                            onClick = { pickDate(cashStartDateInput) { cashStartDateInput = it } },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { pickDate(cashStartDateInput) { cashStartDateInput = it } }
                )
                if (onPickCustomThumbnail != null || (!stockDetail.customThumbnailUrl.isNullOrBlank() && onClearCustomThumbnail != null)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onPickCustomThumbnail != null) {
                            StockTonalButton(
                                text = if (stockDetail.customThumbnailUrl.isNullOrBlank()) {
                                    stockText("Choose image", "Välj bild")
                                } else {
                                    stockText("Replace image", "Byt bild")
                                },
                                onClick = { onPickCustomThumbnail(detail.code) },
                                enabled = !incognitoModeEnabled,
                            )
                        }
                        if (!stockDetail.customThumbnailUrl.isNullOrBlank() && onClearCustomThumbnail != null) {
                            StockInlineTextButton(
                                text = stockText("Remove image", "Ta bort bild"),
                                onClick = { onClearCustomThumbnail(detail.code) },
                                enabled = !incognitoModeEnabled,
                                destructive = true,
                            )
                        }
                    }
                }
                cashError?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (!cashValid) {
                    Text(
                        text = stockText(
                            "Enter a name, source, currency, amount, and a valid start date. If interest is on, use a non-negative rate.",
                            "Ange namn, bank, valuta, belopp och giltigt startdatum. Om ränta är på måste räntesatsen vara minst 0."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showCompareDialog) {
        StockComparePickerDialog(
            primaryDisplaySymbol = stockDetail.displaySymbol,
            currentSymbolNorm = currentSymbolNorm,
            portfolioCandidates = portfolioCompareCandidates,
            selectedSymbols = comparedStocks.map { StockRepository.normalizeSymbol(it.symbol).uppercase(Locale.US) }.toSet(),
            comparedStocks = comparedStocks,
            showThumbnails = showThumbnails,
            onSearchMarket = onSearchCompareCandidates,
            onSelectTarget = ::selectCompareTarget,
            onRemoveCompared = ::removeComparedStock,
            onClearAll = {
                comparedStocks = emptyList()
                showCompareDialog = false
            },
            onDismiss = { showCompareDialog = false },
        )
    }
}

private fun stockDetailChartMarkers(
    computedTransactions: List<StockTransactionComputed>,
    dividends: List<com.example.saucetracker.stock.StockDividendEvent>,
    earnings: List<com.example.saucetracker.stock.StockEarningsEvent>,
): List<StockChartTradeMarker> =
    buildList {
        val ownedDivDates = hashSetOf<LocalDate>()
        computedTransactions.forEach { computed ->
            val tx = computed.transaction
            when (tx.type) {
                StockTransactionType.BUY -> add(
                    StockChartTradeMarker(
                        date = tx.date,
                        kind = StockChartMarkerKind.BUY,
                        shares = tx.shares,
                        price = tx.price,
                        totalAmount = stockTransactionTotalAmount(tx),
                    )
                )
                StockTransactionType.SELL -> add(
                    StockChartTradeMarker(
                        date = tx.date,
                        kind = StockChartMarkerKind.SELL,
                        shares = tx.shares,
                        price = tx.price,
                        totalAmount = stockTransactionTotalAmount(tx),
                        realizedGain = computed.realizedGain,
                    )
                )
                StockTransactionType.DIVIDEND -> {
                    ownedDivDates += tx.date
                    add(
                        StockChartTradeMarker(
                            date = tx.date,
                            kind = StockChartMarkerKind.DIVIDEND,
                            shares = tx.shares,
                            price = tx.price,
                            totalAmount = stockTransactionTotalAmount(tx),
                        )
                    )
                }
            }
        }
        dividends.forEach { div ->
            if (div.date !in ownedDivDates) {
                add(
                    StockChartTradeMarker(
                        date = div.date,
                        kind = StockChartMarkerKind.DIVIDEND,
                        shares = 0.0,
                        price = div.amountPerShare,
                        totalAmount = 0.0,
                    )
                )
            }
        }
        earnings.forEach { earn ->
            add(
                StockChartTradeMarker(
                    date = earn.date,
                    kind = StockChartMarkerKind.EARNINGS,
                    fiscalQuarter = earn.fiscalQuarter,
                    epsActual = earn.epsActual,
                    epsEstimate = earn.epsEstimate,
                    surprisePercent = earn.surprisePercent,
                )
            )
        }
    }

private data class DetailFactItem(
    val label: String,
    val value: String,
    val valueColor: Color? = null,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun DetailSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun DetailMetricPair(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    leftColor: Color = MaterialTheme.colorScheme.onSurface,
    rightColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StockMetric(
            label = leftLabel,
            value = leftValue,
            valueColor = leftColor,
            modifier = Modifier.weight(1f)
        )
        StockMetric(
            label = rightLabel,
            value = rightValue,
            valueColor = rightColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.9f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else valueColor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.1f)
        )
    }
}

@Composable
private fun DetailTransactionsTable(
    rows: List<StockTransactionComputed>,
    currency: String?,
    isFund: Boolean,
    incognitoModeEnabled: Boolean,
    onRowClick: ((StockTransaction) -> Unit)?
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailTableHeaderCell(stockText("Date", "Datum"), 96.dp)
            DetailTableHeaderCell(stockText("Type", "Typ"), 72.dp)
            DetailTableHeaderCell(if (isFund) stockText("Units", "Andelar") else stockText("Shares", "Antal"), 68.dp)
            DetailTableHeaderCell(stockText("Price", "Kurs"), 84.dp)
            DetailTableHeaderCell(stockText("Fees", "Courtage"), 70.dp)
            DetailTableHeaderCell(stockText("Total", "Totalt"), 92.dp)
            DetailTableHeaderCell(stockText("Realized", "Realiserat"), 96.dp)
        }
        rows.forEach { computed ->
            StockHomeRule()
            val tx = computed.transaction
            val editable = tx.type != StockTransactionType.DIVIDEND && onRowClick != null
            val typeTint = when (tx.type) {
                StockTransactionType.BUY -> MaterialTheme.colorScheme.primary
                StockTransactionType.SELL -> UNREAD_STATE_COLOR
                StockTransactionType.DIVIDEND -> READ_STATE_COLOR
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = editable && !incognitoModeEnabled) {
                        onRowClick?.invoke(tx)
                    }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailTableValueCell(tx.date.toString(), 96.dp)
                DetailTableValueCell(tx.type.localizedLabel(), 72.dp, color = typeTint)
                DetailTableValueCell(
                    text = if (incognitoModeEnabled) "••••" else formatStockShares(tx.shares),
                    width = 68.dp
                )
                DetailTableValueCell(
                    text = if (incognitoModeEnabled) "••••" else formatStockMoney(tx.price, currency),
                    width = 84.dp
                )
                DetailTableValueCell(
                    text = when {
                        incognitoModeEnabled -> "•••"
                        tx.type == StockTransactionType.DIVIDEND -> "-"
                        else -> formatStockMoney(tx.fees, currency)
                    },
                    width = 70.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DetailTableValueCell(
                    text = if (incognitoModeEnabled) "••••" else formatStockMoney(stockTransactionTotalAmount(tx), currency),
                    width = 92.dp
                )
                DetailTableValueCell(
                    text = when {
                        incognitoModeEnabled -> "•••"
                        computed.realizedGain != null -> formatDetailSignedMoney(computed.realizedGain, currency)
                        tx.type == StockTransactionType.DIVIDEND -> formatStockMoney(stockTransactionTotalAmount(tx), currency)
                        else -> "-"
                    },
                    width = 96.dp,
                    color = when {
                        incognitoModeEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        computed.realizedGain != null -> if (computed.realizedGain >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun DetailTableHeaderCell(text: String, width: Dp) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
    )
}

@Composable
private fun DetailTableValueCell(
    text: String,
    width: Dp,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun DetailTransactionRow(
    row: StockTransactionComputed,
    currency: String?,
    incognitoModeEnabled: Boolean,
    onClick: () -> Unit
) {
    val tx = row.transaction
    val typeTint = when (tx.type) {
        StockTransactionType.BUY -> MaterialTheme.colorScheme.primary
        StockTransactionType.SELL -> UNREAD_STATE_COLOR
        StockTransactionType.DIVIDEND -> READ_STATE_COLOR
    }
    val total = stockTransactionTotalAmount(tx)
    val editable = tx.type != StockTransactionType.DIVIDEND && !incognitoModeEnabled

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = editable, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tx.type.localizedLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = typeTint
                )
                Text(
                    text = tx.date.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                tx.settlementCurrency?.takeIf { it.isNotBlank() && !it.equals(currency, ignoreCase = true) }?.let { paidIn ->
                    Text(
                        text = "· ${stockText("Paid in", "Betald i")} $paidIn",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val metaLine = when {
                incognitoModeEnabled -> "••••"
                tx.type == StockTransactionType.DIVIDEND ->
                    "${stockText("Eligible", "Berättigade")} ${formatStockShares(tx.shares)} × ${formatStockMoney(tx.price, currency)} · ${stockText("Auto", "Auto")}"
                tx.fees > 0.0 ->
                    "${formatStockShares(tx.shares)} × ${formatStockMoney(tx.price, currency)} · ${stockText("fee", "courtage")} ${formatStockMoney(tx.fees, currency)}"
                else ->
                    "${formatStockShares(tx.shares)} × ${formatStockMoney(tx.price, currency)}"
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (incognitoModeEnabled) "••••" else formatStockMoney(total, currency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            row.realizedGain?.let { gain ->
                val gainColor = if (incognitoModeEnabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else if (gain >= 0.0) {
                    READ_STATE_COLOR
                } else {
                    UNREAD_STATE_COLOR
                }
                val pctSuffix = row.realizedGainPercent?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                Text(
                    text = if (incognitoModeEnabled) "•••" else "${formatDetailSignedMoney(gain, currency)}$pctSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = gainColor
                )
            }
        }
    }
}

private fun formatDetailSignedMoney(value: Double, currency: String?, nativeQuoteCurrency: Boolean = false): String {
    if (!value.isFinite()) return "-"
    val sign = when {
        value > 0.0 -> "+"
        value < 0.0 -> "-"
        else -> ""
    }
    return sign + formatStockQuoteMoney(abs(value), currency, nativeQuoteCurrency)
}

private data class StockCompareSelection(
    val symbol: String,
    val displaySymbol: String,
    val companyName: String,
    val snapshot: StockSnapshot?,
    val loading: Boolean = false,
    val error: String? = null,
)

private val stockCompareSaver = listSaver<List<StockCompareSelection>, String>(
    save = { items -> items.flatMap { listOf(it.symbol, it.displaySymbol, it.companyName) } },
    restore = { saved ->
        saved.chunked(3).mapNotNull { item ->
            if (item.size != 3) null else StockCompareSelection(item[0], item[1], item[2], snapshot = null, loading = true)
        }
    },
)

private data class CompareMetricColumn(
    val id: String,
    val ticker: String,
    val color: Color,
    val loading: Boolean,
    val isPrimary: Boolean,
    val priceText: String?,
    val todayPct: Double?,
    val rangePct: Double?,
    val trailingPe: Double?,
    val forwardPe: Double?,
    val pegRatio: Double?,
    val psRatio: Double?,
    val divYieldPct: Double?,
    val targetText: String?,
    val targetUpsidePct: Double?,
    val nextEarnings: String?,
    val sector: String?,
    val currency: String?,
)

private data class CompareMetricCell(
    val text: String,
    val color: Color? = null,
    val bold: Boolean = false,
)

private data class CompareMetricRow(
    val label: String,
    val cells: List<CompareMetricCell>,
    val valuationMetric: StockValuationMetric? = null,
    val isPriceRow: Boolean = false,
)

@Composable
private fun StockKeyMetricsComparisonSection(
    primaryDetail: StockDetailPayload,
    primaryCurrency: String?,
    primaryRangePct: Double?,
    primaryColor: Color,
    comparedStocks: List<StockCompareSelection>,
    detailOverlays: List<StockChartOverlaySeries>,
    chartRange: StockChartRange,
    onRemoveCompared: (String) -> Unit,
    onAddMore: () -> Unit,
    valuationMetric: StockValuationMetric?,
    financialChartActive: Boolean,
    onSelectValuationMetric: ((StockValuationMetric?) -> Unit)?,
) {
    val nativeQuoteCurrency = LocalStockNativeQuoteCurrency.current
    val columns = remember(
        primaryDetail,
        primaryCurrency,
        primaryRangePct,
        primaryColor,
        comparedStocks,
        detailOverlays,
        chartRange,
        nativeQuoteCurrency,
        StockUiPreferencesState.displayCurrency,
        StockUiPreferencesState.exchangeRates,
    ) {
        val primaryDivYield = primaryDetail.dividendPerShare
            ?.takeIf { it.isFinite() && it > 0.0 && primaryDetail.price > 0.0 }
            ?.let { (it / primaryDetail.price) * 100.0 }
        val primaryTargetUpside = primaryDetail.analystTargetOneYear
            ?.takeIf { it.isFinite() && it > 0.0 && primaryDetail.price > 0.0 }
            ?.let { ((it - primaryDetail.price) / primaryDetail.price) * 100.0 }
        val primaryTargetText = primaryDetail.analystTargetOneYear
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { target ->
                val upside = primaryTargetUpside?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                "${formatStockQuoteMoney(target, primaryCurrency, nativeQuoteCurrency)}$upside"
            }

        val list = mutableListOf(
            CompareMetricColumn(
                id = primaryDetail.symbol,
                ticker = primaryDetail.displaySymbol.ifBlank { StockRepository.displayTicker(primaryDetail.symbol) },
                color = primaryColor,
                loading = false,
                isPrimary = true,
                priceText = primaryDetail.price.takeIf { it.isFinite() && it > 0.0 }
                    ?.let { formatStockQuoteMoney(it, primaryCurrency, nativeQuoteCurrency) },
                todayPct = primaryDetail.changePercent?.takeIf { it.isFinite() },
                rangePct = primaryRangePct?.takeIf { it.isFinite() },
                trailingPe = primaryDetail.trailingPeRatio?.takeIf { it.isFinite() },
                forwardPe = primaryDetail.forwardPeRatio?.takeIf { it.isFinite() },
                pegRatio = primaryDetail.pegRatio?.takeIf { it.isFinite() },
                psRatio = primaryDetail.psRatio?.takeIf { it.isFinite() },
                divYieldPct = primaryDivYield,
                targetText = primaryTargetText,
                targetUpsidePct = primaryTargetUpside,
                nextEarnings = primaryDetail.earningsDate?.takeIf { it.isNotBlank() },
                sector = primaryDetail.sector?.takeIf { it.isNotBlank() },
                currency = primaryCurrency?.takeIf { it.isNotBlank() },
            )
        )

        comparedStocks.forEachIndexed { idx, item ->
            val snap = item.snapshot
            val cur = snap?.currency?.takeIf { it.isNotBlank() }
            val price = snap?.price?.takeIf { it.isFinite() && it > 0.0 }
            val ovSeries = detailOverlays.firstOrNull { it.id.equals(item.symbol, ignoreCase = true) }
            val ovRangePct = ovSeries?.let { stockHistoryPercentChange(it.points) }
                ?: if (chartRange == StockChartRange.DAY) snap?.changePercent else null
            val divYield = snap?.dividendPerShare
                ?.takeIf { it.isFinite() && it > 0.0 && price != null && price > 0.0 }
                ?.let { (it / price!!) * 100.0 }
            val targetUpside = snap?.analystTargetOneYear
                ?.takeIf { it.isFinite() && it > 0.0 && price != null && price > 0.0 }
                ?.let { ((it - price!!) / price) * 100.0 }
            val targetText = snap?.analystTargetOneYear
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?.let { target ->
                    val upside = targetUpside?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                    "${formatStockQuoteMoney(target, cur, nativeQuoteCurrency)}$upside"
                }

            list.add(
                CompareMetricColumn(
                    id = item.symbol,
                    ticker = item.displaySymbol.ifBlank { StockRepository.displayTicker(item.symbol) },
                    color = STOCK_OVERLAY_PALETTE[idx % STOCK_OVERLAY_PALETTE.size],
                    loading = item.loading,
                    isPrimary = false,
                    priceText = price?.let { formatStockQuoteMoney(it, cur, nativeQuoteCurrency) },
                    todayPct = snap?.changePercent?.takeIf { it.isFinite() },
                    rangePct = ovRangePct?.takeIf { it.isFinite() },
                    trailingPe = snap?.trailingPeRatio?.takeIf { it.isFinite() },
                    forwardPe = snap?.forwardPeRatio?.takeIf { it.isFinite() },
                    pegRatio = snap?.pegRatio?.takeIf { it.isFinite() },
                    psRatio = snap?.psRatio?.takeIf { it.isFinite() },
                    divYieldPct = divYield,
                    targetText = targetText,
                    targetUpsidePct = targetUpside,
                    nextEarnings = snap?.earningsDate?.toString(),
                    sector = snap?.sector?.takeIf { it.isNotBlank() },
                    currency = cur,
                )
            )
        }
        list
    }

    val priceRowLabel = stockText("Price", "Kurs")
    val rangeRowLabel = stockText("${chartRange.label} ret.", "${chartRange.localizedLabel()} avk.")
    val todayRowLabel = stockText("Today", "Idag")
    val trailingPeRowLabel = StockValuationMetric.TRAILING_PE.localizedComparisonLabel()
    val fwdPeRowLabel = StockValuationMetric.FORWARD_PE.localizedComparisonLabel()
    val pegRowLabel = StockValuationMetric.PEG.localizedComparisonLabel()
    val psRowLabel = StockValuationMetric.PRICE_SALES.localizedComparisonLabel()
    val divYieldRowLabel = stockText("Div yield", "Dir.avk.")
    val targetRowLabel = stockText("1Y target", "Riktkurs 1 år")
    val earningsRowLabel = stockText("Earnings", "Rapport")
    val sectorRowLabel = stockText("Sector", "Sektor")
    val currencyRowLabel = stockText("Currency", "Valuta")

    val rows = remember(
        columns,
        chartRange,
        priceRowLabel,
        rangeRowLabel,
        todayRowLabel,
        trailingPeRowLabel,
        fwdPeRowLabel,
        pegRowLabel,
        psRowLabel,
        divYieldRowLabel,
        targetRowLabel,
        earningsRowLabel,
        sectorRowLabel,
        currencyRowLabel,
    ) {
        fun pctColor(v: Double?): Color? = when {
            v == null -> null
            v > 0.0 -> READ_STATE_COLOR
            v < 0.0 -> UNREAD_STATE_COLOR
            else -> null
        }

        val all = mutableListOf<CompareMetricRow>()

        fun addIfAny(
            label: String,
            valuationMetric: StockValuationMetric? = null,
            isPriceRow: Boolean = false,
            builder: (CompareMetricColumn) -> CompareMetricCell?,
        ) {
            val built = columns.map { col ->
                if (col.loading) CompareMetricCell("…") else builder(col)
            }
            if (valuationMetric != null || built.any { it != null && it.text != "…" }) {
                all.add(
                    CompareMetricRow(
                        label = label,
                        cells = built.map { it ?: CompareMetricCell("-") },
                        valuationMetric = valuationMetric,
                        isPriceRow = isPriceRow,
                    )
                )
            }
        }

        addIfAny(priceRowLabel, isPriceRow = true) { col -> col.priceText?.let { CompareMetricCell(it, bold = true) } }
        addIfAny(rangeRowLabel) { col ->
            col.rangePct?.let { CompareMetricCell(formatStockPercentValue(it), color = pctColor(it), bold = true) }
        }
        addIfAny(todayRowLabel) { col ->
            col.todayPct?.let { CompareMetricCell(formatStockPercentValue(it), color = pctColor(it), bold = true) }
        }
        addIfAny(trailingPeRowLabel, valuationMetric = StockValuationMetric.TRAILING_PE) { col ->
            col.trailingPe?.let { CompareMetricCell("%.2f".format(Locale.US, it)) }
        }
        addIfAny(fwdPeRowLabel, valuationMetric = StockValuationMetric.FORWARD_PE) { col ->
            col.forwardPe?.let { CompareMetricCell("%.2f".format(Locale.US, it)) }
        }
        addIfAny(pegRowLabel, valuationMetric = StockValuationMetric.PEG) { col ->
            col.pegRatio?.let { CompareMetricCell("%.2f".format(Locale.US, it)) }
        }
        addIfAny(psRowLabel, valuationMetric = StockValuationMetric.PRICE_SALES) { col ->
            col.psRatio?.let { CompareMetricCell("%.2f".format(Locale.US, it)) }
        }
        addIfAny(divYieldRowLabel) { col ->
            col.divYieldPct?.let { CompareMetricCell("${"%.2f".format(Locale.US, it)}%") }
        }
        addIfAny(targetRowLabel) { col ->
            col.targetText?.let { CompareMetricCell(it, color = pctColor(col.targetUpsidePct)) }
        }
        addIfAny(earningsRowLabel) { col ->
            col.nextEarnings?.let { CompareMetricCell(it) }
        }
        addIfAny(sectorRowLabel) { col ->
            col.sector?.let { CompareMetricCell(it) }
        }
        addIfAny(currencyRowLabel) { col ->
            col.currency?.let { CompareMetricCell(it) }
        }
        all
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DetailSectionTitle(title = stockText("Key metrics comparison", "Jämför nyckeltal"))
            StockInlineTextButton(
                text = stockText("+ Compare", "+ Jämför"),
                onClick = onAddMore,
            )
        }

        fun metricClick(row: CompareMetricRow): Modifier {
            val select = onSelectValuationMetric ?: return Modifier
            val metric = row.valuationMetric
            if (metric == null && (!row.isPriceRow || (valuationMetric == null && !financialChartActive))) return Modifier
            return Modifier.clip(StockShapes.Small).clickable(role = Role.Button) { select(metric) }
        }
        val metricHeaderLabel = stockText("Metric", "Nyckeltal")
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val useHorizontalScroll = columns.size >= 4 && configuration.screenWidthDp < 96 + 96 * columns.size + 48
        val labelWidth = if (columns.size == 2) 96.dp else 80.dp
        val scrollColWidth = 96.dp
        val hScroll = rememberScrollState()

        if (!useHorizontalScroll) {
            // 2 or 3 stocks fit side-by-side at full screen width with zero wasted space
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = metricHeaderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(labelWidth)
                    )
                    columns.forEach { col ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (!col.isPrimary) {
                                        Modifier
                                            .clip(StockShapes.Small)
                                            .clickable { onRemoveCompared(col.id) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(col.color)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = col.ticker,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                rows.forEach { row ->
                    StockHomeRule()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(metricClick(row))
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (onSelectValuationMetric != null && row.valuationMetric != null)
                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(labelWidth)
                        )
                        row.cells.forEach { cell ->
                            Text(
                                text = cell.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = if (columns.size == 3) 12.sp else 13.sp
                                ),
                                fontWeight = if (cell.bold) FontWeight.SemiBold else FontWeight.Medium,
                                color = cell.color ?: MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // 4+ stocks: pinned left Metric column + horizontally scrollable stock columns
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.width(labelWidth)) {
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = metricHeaderLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    rows.forEach { row ->
                        StockHomeRule()
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .fillMaxWidth()
                                .then(metricClick(row)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (onSelectValuationMetric != null && row.valuationMetric != null)
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                ) {
                    Row(
                        modifier = Modifier.height(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        columns.forEach { col ->
                            Row(
                                modifier = Modifier
                                    .width(scrollColWidth)
                                    .then(
                                        if (!col.isPrimary) {
                                            Modifier
                                                .clip(StockShapes.Small)
                                                .clickable { onRemoveCompared(col.id) }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(col.color)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = col.ticker,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    rows.forEach { row ->
                        StockHomeRule()
                        Row(
                            modifier = Modifier.height(38.dp).then(metricClick(row)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.cells.forEach { cell ->
                                Text(
                                    text = cell.text,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    fontWeight = if (cell.bold) FontWeight.SemiBold else FontWeight.Medium,
                                    color = cell.color ?: MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(scrollColWidth)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockComparePickerDialog(
    primaryDisplaySymbol: String,
    currentSymbolNorm: String,
    portfolioCandidates: List<StockPositionSummary>,
    selectedSymbols: Set<String>,
    comparedStocks: List<StockCompareSelection>,
    showThumbnails: Boolean,
    onSearchMarket: (suspend (String) -> List<StockSearchResult>)?,
    onSelectTarget: (symbol: String, displaySymbol: String, companyName: String, existingSnapshot: StockSnapshot?) -> Unit,
    onRemoveCompared: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var marketResults by remember { mutableStateOf<List<StockSearchResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    val trimmed = query.trim()
    LaunchedEffect(trimmed, onSearchMarket) {
        if (onSearchMarket == null || trimmed.length < 2) {
            marketResults = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(260)
        val raw = runCatching { onSearchMarket(trimmed) }.getOrDefault(emptyList())
        marketResults = raw.take(10)
        searching = false
    }

    val eligiblePortfolio = remember(portfolioCandidates, currentSymbolNorm) {
        portfolioCandidates
            .filter { pos ->
                !isCashSymbol(pos.holding.symbol) &&
                    StockRepository.normalizeSymbol(pos.holding.symbol).uppercase(Locale.US) != currentSymbolNorm
            }
            .distinctBy { StockRepository.normalizeSymbol(it.holding.symbol).uppercase(Locale.US) }
            .sortedByDescending { it.currentValue }
    }

    val filteredPortfolio = remember(eligiblePortfolio, trimmed) {
        if (trimmed.isBlank()) {
            eligiblePortfolio
        } else {
            val q = trimmed.lowercase(Locale.US)
            eligiblePortfolio.filter { pos ->
                val display = StockRepository.displayTicker(pos.holding.symbol).lowercase(Locale.US)
                val sym = pos.holding.symbol.lowercase(Locale.US)
                val name = (pos.snapshot?.name ?: pos.holding.companyName).lowercase(Locale.US)
                display.contains(q) || sym.contains(q) || name.contains(q)
            }
        }
    }

    val portfolioSymbolSet = remember(eligiblePortfolio, currentSymbolNorm) {
        buildSet {
            add(currentSymbolNorm)
            eligiblePortfolio.forEach { pos ->
                add(pos.holding.symbol.trim().uppercase(Locale.US))
                add(StockRepository.normalizeSymbol(pos.holding.symbol).uppercase(Locale.US))
                add(StockRepository.displayTicker(pos.holding.symbol).uppercase(Locale.US))
            }
        }
    }

    val filteredMarket = remember(marketResults, portfolioSymbolSet) {
        marketResults.filter { item ->
            val rawU = item.symbol.trim().uppercase(Locale.US)
            val normU = StockRepository.normalizeSymbol(item.symbol).uppercase(Locale.US)
            rawU !in portfolioSymbolSet && normU !in portfolioSymbolSet
        }
    }

    StockDialogShell(
        title = "${stockText("Compare with", "Jämför med")} $primaryDisplaySymbol",
        subtitle = stockText("Pick from your holdings or search any stock", "Välj bland dina innehav eller sök valfri aktie"),
        onDismiss = onDismiss,
        maxHeight = 620.dp,
    ) {
        if (comparedStocks.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(comparedStocks.indices.toList(), key = { idx -> "dlg_cmp_${comparedStocks[idx].symbol}" }) { idx ->
                        val item = comparedStocks[idx]
                        val c = STOCK_OVERLAY_PALETTE[idx % STOCK_OVERLAY_PALETTE.size]
                        Row(
                            modifier = Modifier
                                .clip(StockShapes.Pill)
                                .background(c.copy(alpha = 0.16f))
                                .clickable { onRemoveCompared(item.symbol) }
                                .padding(start = 9.dp, end = 7.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                            Text(
                                text = item.displaySymbol,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StockGlyph(
                                icon = StockNavIcon.Close,
                                size = 12.dp,
                                description = stockText("Remove", "Ta bort"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                StockInlineTextButton(
                    text = stockText("Clear", "Rensa"),
                    onClick = onClearAll,
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stockText("Search ticker, company or ISIN...", "Sök ticker, bolag eller ISIN...")) },
            singleLine = true,
            leadingIcon = {
                StockGlyph(
                    icon = StockNavIcon.Search,
                    size = 18.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        StockGlyph(
                            icon = StockNavIcon.Close,
                            size = 16.dp,
                            description = stockText("Clear search", "Rensa sökning"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            shape = StockShapes.Control,
            modifier = Modifier.fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = 120.dp, max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filteredPortfolio.isNotEmpty()) {
                Text(
                    text = "${stockText("In your portfolio", "I din portfölj")} (${filteredPortfolio.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                )
                        filteredPortfolio.forEachIndexed { idx, pos ->
                            if (idx > 0) StockHomeRule()
                            val norm = StockRepository.normalizeSymbol(pos.holding.symbol).uppercase(Locale.US)
                            val isSelected = norm in selectedSymbols
                            val displayTicker = pos.snapshot?.displaySymbol?.takeIf { it.isNotBlank() }
                                ?: StockRepository.displayTicker(pos.holding.symbol)
                            val title = pos.snapshot?.name?.takeIf { it.isNotBlank() }
                                ?: pos.holding.companyName.ifBlank { displayTicker }
                            val logo = pos.holding.customThumbnailUrl?.takeIf { it.isNotBlank() }
                                ?: pos.snapshot?.logoUrl.orEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectTarget(
                                            pos.holding.symbol,
                                            displayTicker,
                                            title,
                                            pos.snapshot
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (showThumbnails) {
                                    val accent = stockAllocationColorForSymbol(pos.holding.symbol)
                                    if (logo.isNotBlank()) {
                                        ThumbnailImage(
                                            thumbnailUrl = logo,
                                            backupCode = pos.holding.id,
                                            contentDescription = displayTicker,
                                            obscure = false,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = displayTicker.take(3),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = displayTicker,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        if (pos.holding.shares <= 0.0) {
                                            Text(
                                                text = stockCollectionLabel(pos.holding.collectionName),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(StockShapes.Small)
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    StockGlyph(
                                        icon = if (isSelected) StockNavIcon.Check else StockNavIcon.Add,
                                        size = 16.dp,
                                        description = if (isSelected) stockText("Selected", "Vald") else stockText("Compare", "Jämför"),
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (trimmed.length >= 2 && onSearchMarket != null) {
                        if (filteredPortfolio.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stockText("Market results", "Marknadsträffar"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (searching) {
                                StockLoadingSpinner(size = 14.dp, strokeWidth = 1.8.dp)
                            }
                        }
                        if (!searching && filteredMarket.isEmpty()) {
                            Text(
                                text = stockText(
                                    "No matching market symbols found for \"$trimmed\".",
                                    "Inga matchande aktier hittades för \"$trimmed\"."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            filteredMarket.forEachIndexed { idx, result ->
                                if (idx > 0) StockHomeRule()
                                val norm = StockRepository.normalizeSymbol(result.symbol).uppercase(Locale.US)
                                val isSelected = norm in selectedSymbols
                                val displayTicker = result.displaySymbol.ifBlank { StockRepository.displayTicker(result.symbol) }
                                val sub = result.symbol.takeIf { !it.equals(displayTicker, ignoreCase = true) }.orEmpty()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectTarget(
                                                result.symbol,
                                                displayTicker,
                                                result.name.ifBlank { displayTicker },
                                                null
                                            )
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = displayTicker,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = result.name.ifBlank { result.symbol },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(StockShapes.Small)
                                            .background(
                                                if (isSelected) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        StockGlyph(
                                            icon = if (isSelected) StockNavIcon.Check else StockNavIcon.Add,
                                            size = 16.dp,
                                            description = if (isSelected) stockText("Selected", "Vald") else stockText("Compare", "Jämför"),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else if (filteredPortfolio.isEmpty()) {
                        Text(
                            text = stockText(
                                "Type a ticker or company name above to search stocks to compare.",
                                "Skriv en ticker eller bolagsnamn ovan för att söka aktier att jämföra med."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
        }
    }
}
