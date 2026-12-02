@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.saucetracker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.saucetracker.stock.MarketIndexCatalog
import com.example.saucetracker.stock.MarketIndexQuote
import com.example.saucetracker.stock.StockHistoricalPoint
import com.example.saucetracker.stock.StockPortfolioActivityRow
import com.example.saucetracker.stock.StockPortfolioValuation
import com.example.saucetracker.stock.StockPositionSummary
import com.example.saucetracker.stock.StockRepository
import com.example.saucetracker.stock.StockSearchResult
import com.example.saucetracker.stock.StockTransactionType
import com.example.saucetracker.stock.isCashSymbol
import com.example.saucetracker.stock.previousBusinessDay
import com.example.saucetracker.stock.stockIdentifierValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

internal enum class StockHomeTab(val label: String, val icon: StockNavIcon) {
    OVERVIEW("Overview", StockNavIcon.Overview),
    HOLDINGS("Holdings", StockNavIcon.Holdings),
    ACTIVITY("Activity", StockNavIcon.Activity);

    @Composable
    fun localizedLabel() = stockText(label, when (this) {
        OVERVIEW -> "Översikt"
        HOLDINGS -> "Innehav"
        ACTIVITY -> "Aktivitet"
    })
}

internal data class StockHomeActions(
    val onOpenHoldingDetail: (Int) -> Unit,
    val onCloseHoldingDetail: () -> Unit,
    val onOpenMarketIndex: (MarketIndexQuote) -> Unit,
    val onCloseMarketIndex: () -> Unit,
    val onOpenMarketPreview: (StockMarketPreviewTarget) -> Unit,
    val onCloseMarketPreview: () -> Unit,
    val onOpenAllocationBreakdown: () -> Unit,
    val onChooseCurrency: () -> Unit,
    val onOpenAddCash: () -> Unit,
    val onOpenBatchImport: () -> Unit,
    val onOpenPersonalization: () -> Unit,
    val onOpenLayoutDialog: () -> Unit,
    val onRequestRefetchAll: () -> Unit,
    val onRequestRefetchHolding: (Int) -> Unit,
    val onRequestDeleteHolding: (Int) -> Unit,
    val onPickCustomThumbnail: (Int) -> Unit,
    val onOpenThumbnailPreview: (Int, String, String) -> Unit,
    val onLongPressHoldingCollection: (Int) -> Unit,
    val onDownloadAction: (EntryDetail) -> Unit,
    val onRedownloadAction: (EntryDetail) -> Unit,
)

private sealed interface StockWorkspaceScene {
    data object Home : StockWorkspaceScene
    data class HoldingDetail(val holdingId: Int) : StockWorkspaceScene
    data class MarketIndex(val symbol: String) : StockWorkspaceScene
    data class MarketPreview(val target: StockMarketPreviewTarget) : StockWorkspaceScene
}

@Composable
internal fun StockHomeWorkspace(
    vm: TagBookViewModel,
    activeTab: StockHomeTab,
    onSelectTab: (StockHomeTab) -> Unit,
    detailHoldingId: Int?,
    marketIndexSymbol: String?,
    marketPreviewTarget: StockMarketPreviewTarget?,
    selectedAllocationHoldingId: Int?,
    onSelectAllocationHoldingId: (Int?) -> Unit,
    selectedEntryDownloaded: Boolean,
    actions: StockHomeActions,
    modifier: Modifier = Modifier
) {
    var showAddAssetDialog by rememberSaveable { mutableStateOf(false) }
    var showSectorFilterDialog by rememberSaveable { mutableStateOf(false) }
    var showSortDialog by rememberSaveable { mutableStateOf(false) }
    var showReturnPeriodDialog by rememberSaveable { mutableStateOf(false) }
    var showEditIndicesDialog by rememberSaveable { mutableStateOf(false) }
    var overlaidIndexSymbols by remember { mutableStateOf<List<String>>(emptyList()) }
    var holdingReturnPeriodName by rememberSaveable { mutableStateOf(StockHoldingReturnPeriod.TOTAL.name) }
    val holdingReturnPeriod = runCatching { StockHoldingReturnPeriod.valueOf(holdingReturnPeriodName) }
        .getOrDefault(StockHoldingReturnPeriod.TOTAL)

    val portfolio = vm.stockPortfolioSummary
    val positions = portfolio?.positions.orEmpty()
    val displayCurrency = StockUiPreferencesState.displayCurrency
    val transactionCurrency = StockUiPreferencesState.transactionCurrency
    val exchangeRates = StockUiPreferencesState.exchangeRates
    val historicalExchangeRates = StockUiPreferencesState.historicalExchangeRates
    val transactionsByHoldingId = StockUiPreferencesState.transactionsByHoldingId
    val valuation = remember(
        positions,
        displayCurrency,
        transactionCurrency,
        exchangeRates,
        historicalExchangeRates,
        transactionsByHoldingId,
    ) {
        evaluateStockPortfolioValuation(positions)
    }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        vm.refreshMarketIndices(force = false)
    }

    if (showAddAssetDialog) {
        StockAddAssetDialog(
            onDismiss = { showAddAssetDialog = false },
            onSearchCandidates = vm::searchStockCandidates,
            onAddSecurity = { symbol, shares, price ->
                vm.addStockWithInputs(symbol, shares, price)
            },
            onOpenAddCash = actions.onOpenAddCash,
            onOpenBatchImport = actions.onOpenBatchImport
        )
    }

    if (showSectorFilterDialog) {
        StockSectorFilterDialog(
            tags = vm.tags,
            activeTagFilterIds = vm.activeTagFilterIds.toSet(),
            totalPortfolioValue = valuation.totalValue,
            onToggleTag = vm::toggleTagFilter,
            onClearFilter = vm::clearTagFilter,
            onDismiss = { showSectorFilterDialog = false }
        )
    }

    if (showSortDialog) {
        StockSortDialog(
            currentField = vm.sortField,
            currentDirection = vm.sortDirection,
            onApply = { field, direction -> vm.applyStockSort(field, direction) },
            onDismiss = { showSortDialog = false }
        )
    }

    if (showReturnPeriodDialog) {
        StockReturnPeriodDialog(
            selected = holdingReturnPeriod,
            onSelect = { period ->
                holdingReturnPeriodName = period.name
                period.chartRange?.let { range -> vm.chooseStockEntrySortRange(range) }
            },
            onDismiss = { showReturnPeriodDialog = false }
        )
    }

    if (showEditIndicesDialog) {
        StockMarketIndicesEditDialog(
            initialSelectedSymbols = vm.selectedMarketIndexSymbols,
            onSearch = vm::searchStockMarketIndices,
            onSave = { symbols ->
                vm.updateSelectedMarketIndices(symbols)
                val allowedUpper = symbols.mapTo(hashSetOf()) { it.uppercase(Locale.US) }
                overlaidIndexSymbols = overlaidIndexSymbols.filter { it.uppercase(Locale.US) in allowedUpper }
            },
            onDismiss = { showEditIndicesDialog = false }
        )
    }

    val scene: StockWorkspaceScene = when {
        detailHoldingId != null -> StockWorkspaceScene.HoldingDetail(detailHoldingId)
        marketIndexSymbol != null -> StockWorkspaceScene.MarketIndex(marketIndexSymbol)
        marketPreviewTarget != null -> StockWorkspaceScene.MarketPreview(marketPreviewTarget)
        else -> StockWorkspaceScene.Home
    }

    val pagerState = rememberPagerState(
        initialPage = activeTab.ordinal,
        pageCount = { StockHomeTab.entries.size }
    )
    var dragStartPage by remember { mutableIntStateOf(activeTab.ordinal) }

    LaunchedEffect(activeTab) {
        if (pagerState.currentPage != activeTab.ordinal) {
            pagerState.animateScrollToPage(activeTab.ordinal)
        }
    }

    AnimatedContent(
        targetState = scene,
        transitionSpec = {
            (fadeIn(
                animationSpec = tween(durationMillis = 195, delayMillis = 50, easing = FastOutSlowInEasing)
            ) + scaleIn(
                initialScale = 0.986f,
                animationSpec = tween(durationMillis = 210, delayMillis = 50, easing = FastOutSlowInEasing)
            )).togetherWith(
                fadeOut(
                    animationSpec = tween(durationMillis = 110, easing = FastOutLinearInEasing)
                ) + scaleOut(
                    targetScale = 0.992f,
                    animationSpec = tween(durationMillis = 110, easing = FastOutLinearInEasing)
                )
            )
        },
        contentKey = { target ->
            when (target) {
                StockWorkspaceScene.Home -> "home"
                is StockWorkspaceScene.HoldingDetail -> "holding_${target.holdingId}"
                is StockWorkspaceScene.MarketIndex -> "index_${target.symbol}"
                is StockWorkspaceScene.MarketPreview -> "preview_${target.target.symbol}"
            }
        },
        label = "stock-workspace-scene",
        modifier = modifier.fillMaxSize()
    ) { currentScene ->
        when (currentScene) {
            is StockWorkspaceScene.HoldingDetail -> {
                val detail = vm.selectedDetail?.takeIf { it.code == currentScene.holdingId }
                    ?: vm.getEntryDetail(currentScene.holdingId)
                if (detail == null) {
                    StockTransitionLoadingCanvas(
                        title = stockText("Loading holding...", "Laddar innehav..."),
                        subtitle = vm.stockTickerLabelForCode(currentScene.holdingId)
                    )
                } else {
                    val holdingTxs = remember(detail.code, transactionsByHoldingId) {
                        vm.stockTransactionsForUi(detail.code)
                    }
                    StockHoldingDetailScreen(
                        onFetchExtendedQuote = vm::fetchExtendedStockQuote,
                        onFetchValuationHistory = vm::fetchStockValuationHistory,
                        onFetchFinancialHistory = vm::fetchStockFinancialHistory,
                        detail = detail,
                        valuation = valuation,
                        stockTransactions = holdingTxs,
                        initialChartRange = vm.stockChartRange,
                        showThumbnails = vm.showThumbnails,
                        incognitoModeEnabled = vm.incognitoModeEnabled,
                        isRefreshing = vm.stockRefetchingCode == detail.code,
                        portfolioCompareCandidates = positions,
                        onSearchCompareCandidates = vm::searchStockCandidates,
                        onFetchCompareSnapshot = vm::fetchMarketPreviewSnapshot,
                        onOpenInBrowser = vm::openSelectedInBrowser,
                        onCopyCode = vm::copyCodeToClipboard,
                        onToggleReadStatus = vm::toggleEntryRead,
                        onSetRating = vm::setEntryRating,
                        onResetRating = { code -> vm.setEntryRating(code, 0) },
                        onRefetch = actions.onRequestRefetchHolding,
                        onPullRefresh = vm::refetchCode,
                        onUpdateStockTicker = vm::updateStockTicker,
                        onSaveCashHolding = vm::updateCashHolding,
                        onSaveStockTransaction = vm::saveStockTransaction,
                        onDeleteStockTransaction = vm::deleteStockTransaction,
                        onDeleteStockTransactionMatching = vm::deleteStockTransactionMatching,
                        onPickCustomThumbnail = actions.onPickCustomThumbnail,
                        onClearCustomThumbnail = { code -> vm.updateStockCustomThumbnail(code, null) },
                        onSelectedThumbnailClick = actions.onOpenThumbnailPreview,
                        onDelete = actions.onRequestDeleteHolding,
                        seriesNeighbors = vm.selectedSeriesNeighbors,
                        onOpenSeriesEntry = actions.onOpenHoldingDetail,
                        onResolveHistoricalFxRate = vm::resolveHistoricalFxRate,
                        onFetchIntradayPoints = vm::fetchIntradayChartPoints,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            is StockWorkspaceScene.MarketIndex -> {
                val quote = vm.stockMarketIndices.firstOrNull {
                    it.symbol.equals(currentScene.symbol, ignoreCase = true)
                }
                if (quote == null) {
                    StockTransitionLoadingCanvas(
                        title = currentScene.symbol,
                        subtitle = stockText("Loading benchmark data...", "Laddar indexdata...")
                    )
                } else {
                    StockMarketIndexDetailScreen(
                        initialQuote = quote,
                        initialRange = vm.stockChartRange,
                        onFetchExtendedHistory = vm::fetchMarketIndexFiveYear,
                        onFetchIntradayPoints = vm::fetchIntradayChartPoints,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            is StockWorkspaceScene.MarketPreview -> {
                StockMarketPreviewScreen(
                    target = currentScene.target,
                    initialRange = vm.stockChartRange,
                    showThumbnails = vm.showThumbnails,
                    ownedHoldingId = vm.stockHoldingIdForSymbol(currentScene.target.symbol, watchlist = false),
                    watchlistHoldingId = vm.stockHoldingIdForSymbol(currentScene.target.symbol, watchlist = true),
                    onFetchSnapshot = vm::fetchMarketPreviewSnapshot,
                    onAddSecurity = { sym, shares, price ->
                        if (shares == null) vm.addStockToWatchlist(sym) else vm.addStockWithInputs(sym, shares, price)
                    },
                    onOpenOwnedHolding = { id ->
                        actions.onCloseMarketPreview()
                        actions.onOpenHoldingDetail(id)
                    },
                    onOpenInBrowser = vm::openExternalMarketUrl,
                    onFetchIntradayPoints = vm::fetchIntradayChartPoints,
                    modifier = Modifier.fillMaxSize()
                )
            }

            StockWorkspaceScene.Home -> Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = false,
                    beyondBoundsPageCount = 1,
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (StockHomeTab.entries[page]) {
                        StockHomeTab.OVERVIEW -> StockOverviewTab(
                            vm = vm,
                            positions = positions,
                            valuation = valuation,
                            overlaidIndexSymbols = overlaidIndexSymbols,
                            onToggleOverlayIndex = { quote ->
                                val exists = overlaidIndexSymbols.any { it.equals(quote.symbol, ignoreCase = true) }
                                overlaidIndexSymbols = if (exists) {
                                    overlaidIndexSymbols.filterNot { it.equals(quote.symbol, ignoreCase = true) }
                                } else {
                                    overlaidIndexSymbols + quote.symbol
                                }
                            },
                            onRemoveOverlayIndex = { symbol ->
                                overlaidIndexSymbols = overlaidIndexSymbols.filterNot { it.equals(symbol, ignoreCase = true) }
                            },
                            onEditMarketIndices = { showEditIndicesDialog = true },
                            onOpenHoldingDetail = actions.onOpenHoldingDetail,
                            onOpenMarketIndex = actions.onOpenMarketIndex,
                            onLongPressHolding = actions.onLongPressHoldingCollection,
                            onChooseCurrency = actions.onChooseCurrency,
                            onOpenAddAsset = { showAddAssetDialog = true },
                            onJumpToHoldings = { onSelectTab(StockHomeTab.HOLDINGS) }
                        )

                        StockHomeTab.HOLDINGS -> StockHoldingsTab(
                            vm = vm,
                            positions = positions,
                            valuation = valuation,
                            returnPeriod = holdingReturnPeriod,
                            selectedAllocationHoldingId = selectedAllocationHoldingId,
                            onSelectAllocationHoldingId = onSelectAllocationHoldingId,
                            onOpenHoldingDetail = actions.onOpenHoldingDetail,
                            onOpenMarketPreview = actions.onOpenMarketPreview,
                            onLongPressHolding = actions.onLongPressHoldingCollection,
                            onOpenSectorFilter = { showSectorFilterDialog = true },
                            onOpenSortDialog = { showSortDialog = true },
                            onOpenReturnPeriod = { showReturnPeriodDialog = true },
                            onOpenAllocationBreakdown = actions.onOpenAllocationBreakdown,
                            onOpenLayoutDialog = actions.onOpenLayoutDialog,
                            onRequestRefetchAll = actions.onRequestRefetchAll,
                            onOpenAddAsset = { showAddAssetDialog = true }
                        )

                        StockHomeTab.ACTIVITY -> StockActivityTab(
                            vm = vm,
                            valuation = valuation,
                            onOpenHoldingDetail = actions.onOpenHoldingDetail
                        )
                    }
                }

                AnimatedVisibility(
                    visible = activeTab == StockHomeTab.HOLDINGS && !vm.incognitoModeEnabled,
                    enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.88f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                        scaleOut(targetScale = 0.88f, animationSpec = tween(120, easing = FastOutLinearInEasing)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 74.dp)
                ) {
                    FloatingActionButton(
                        onClick = { showAddAssetDialog = true },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        StockGlyph(StockNavIcon.Add, size = 24.dp, description = "Add holding")
                    }
                }

                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    StockBottomBar(
                        selected = activeTab,
                        pagePosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                        onDragStart = { dragStartPage = pagerState.currentPage },
                        onDrag = { delta -> pagerState.dispatchRawDelta(-delta) },
                        onDragEnd = { velocity ->
                            val maxIndex = StockHomeTab.entries.lastIndex
                            val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, maxIndex.toFloat())
                            val target = when {
                                velocity < -350f -> (dragStartPage + 1).coerceAtMost(maxIndex)
                                velocity > 350f -> (dragStartPage - 1).coerceAtLeast(0)
                                position - dragStartPage >= 0.18f -> (dragStartPage + 1).coerceAtMost(maxIndex)
                                position - dragStartPage <= -0.18f -> (dragStartPage - 1).coerceAtLeast(0)
                                else -> position.roundToInt().coerceIn(0, maxIndex)
                            }
                            val targetTab = StockHomeTab.entries[target]
                            onSelectTab(targetTab)
                            scope.launch { pagerState.animateScrollToPage(target) }
                        },
                        onSelected = { tab -> onSelectTab(tab) }
                    )
                }
            }
        }
    }
}

private data class OverviewOverlayCacheKey(
    val range: StockChartRange,
    val symbolUpper: String,
)

private fun clipOverviewDailyOverlayWithAnchor(
    points: List<StockHistoricalPoint>,
    startDate: LocalDate,
    endDate: LocalDate,
): List<StockHistoricalPoint> {
    val sorted = points
        .filter { it.close.isFinite() && it.close > 0.0 }
        .sortedBy(StockHistoricalPoint::date)
    if (sorted.size < 2) return sorted
    val anchor = sorted.lastOrNull { !it.date.isAfter(startDate) }
    val inWindow = sorted.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
    val combined = when {
        anchor != null && (inWindow.isEmpty() || inWindow.first().date != anchor.date) ->
            listOf(anchor) + inWindow
        else -> inWindow
    }
    return if (combined.size >= 2) combined else sorted
}

@Composable
private fun StockOverviewTab(
    vm: TagBookViewModel,
    positions: List<StockPositionSummary>,
    valuation: StockPortfolioValuation,
    overlaidIndexSymbols: List<String>,
    onToggleOverlayIndex: (MarketIndexQuote) -> Unit,
    onRemoveOverlayIndex: (String) -> Unit,
    onEditMarketIndices: () -> Unit,
    onOpenHoldingDetail: (Int) -> Unit,
    onOpenMarketIndex: (MarketIndexQuote) -> Unit,
    onLongPressHolding: (Int) -> Unit,
    onChooseCurrency: () -> Unit,
    onOpenAddAsset: () -> Unit,
    onJumpToHoldings: () -> Unit
) {
    val listState = rememberLazyListState()
    var overlayFetchedByRange by remember(vm.stockMarketIndices) {
        mutableStateOf<Map<OverviewOverlayCacheKey, List<StockHistoricalPoint>>>(emptyMap())
    }
    val activePositions = remember(positions) {
        positions.filter { it.holding.shares > 0.0 || isCashSymbol(it.holding.symbol) }
    }
    val cashCount = remember(activePositions) { activePositions.count { isCashSymbol(it.holding.symbol) } }
    val hasIntradayEligibleHolding = remember(activePositions) {
        activePositions.any { pos ->
            !isCashSymbol(pos.holding.symbol) &&
                !StockRepository.looksLikeIsin(pos.holding.symbol) &&
                !StockRepository.looksLikeYahooFundTicker(pos.holding.symbol)
        }
    }

    val anchorDate = vm.stockActiveHistoryAnchorDateForUi()
    LaunchedEffect(vm.stockChartRange, vm.activeStockCollection, vm.stockDisplayCurrency, positions) {
        vm.ensurePortfolioIntradayHistory(vm.stockChartRange)
    }
    val sorted = remember(vm.stockPortfolioHistory) { vm.stockPortfolioHistory.sortedBy { it.date } }
    var windowBack by rememberSaveable(vm.stockChartRange, vm.activeStockCollection) { mutableIntStateOf(0) }
    val olderWindow = remember(sorted, vm.stockChartRange, windowBack) {
        sorted.previousChartWindow(vm.stockChartRange, windowBack + 1) { it.date }
    }
    val dailyPortfolioSlice = remember(sorted, vm.stockChartRange, anchorDate, windowBack) {
        if (windowBack > 0) {
            sorted.previousChartWindow(vm.stockChartRange, windowBack) { it.date }
        } else {
            val today = LocalDate.now()
            val aligned = if (
                (vm.stockChartRange == StockChartRange.WEEK || vm.stockChartRange == StockChartRange.MONTH) &&
                sorted.isNotEmpty() &&
                today.dayOfWeek != DayOfWeek.SATURDAY &&
                today.dayOfWeek != DayOfWeek.SUNDAY &&
                sorted.last().date == previousBusinessDay(today)
            ) {
                sorted + sorted.last().copy(date = today)
            } else {
                sorted
            }
            aligned.chartWindow(vm.stockChartRange, anchorDate) { it.date }
        }
    }
    val dailyActiveHistoryPoints = remember(dailyPortfolioSlice) {
        dailyPortfolioSlice.map { StockHistoricalPoint(date = it.date, close = it.returnIndex) }
    }
    val dailyPeriodGainMoney = remember(dailyPortfolioSlice) {
        if (dailyPortfolioSlice.size < 2) {
            null
        } else {
            val first = dailyPortfolioSlice.first()
            val last = dailyPortfolioSlice.last()
            (last.value - first.value) - (last.cumulativeNetFlow - first.cumulativeNetFlow)
        }
    }
    val primaryIntradayRange = windowBack == 0 && (vm.stockChartRange == StockChartRange.DAY ||
        vm.stockChartRange == StockChartRange.WEEK ||
        vm.stockChartRange == StockChartRange.MONTH)
    val intradayRangePoints = vm.stockPortfolioIntradayHistory
    val intradaySettled = vm.isPortfolioIntradaySettledFor(vm.stockChartRange)
    val primarySeriesPending = primaryIntradayRange && !intradaySettled
    val useIntradayRange = primaryIntradayRange &&
        intradaySettled &&
        intradayRangePoints.size >= 2
    val activeHistoryPoints = remember(dailyActiveHistoryPoints, intradayRangePoints, useIntradayRange) {
        if (useIntradayRange) intradayRangePoints else dailyActiveHistoryPoints
    }
    val activePeriodGainMoney = remember(useIntradayRange, intradayRangePoints, dailyPeriodGainMoney) {
        if (useIntradayRange) stockHistoryTrend(intradayRangePoints) else dailyPeriodGainMoney
    }
    val activeHistoryIsIntraday = remember(activeHistoryPoints) {
        activeHistoryPoints.any { it.timestampEpochSec != null }
    }
    val activeHistoryStartDate = activeHistoryPoints.firstOrNull()?.date
    val overlaySymbolsNeedingFetch = remember(
        overlaidIndexSymbols,
        vm.stockMarketIndices,
        overlayFetchedByRange,
        vm.stockChartRange,
        primarySeriesPending,
        windowBack,
        hasIntradayEligibleHolding,
        activeHistoryIsIntraday,
        activeHistoryStartDate,
    ) {
        if (overlaidIndexSymbols.isEmpty()) {
            emptyList()
        } else {
            val currentRange = vm.stockChartRange
            overlaidIndexSymbols.filter { sym ->
                val symUpper = sym.uppercase(Locale.US)
                val key = OverviewOverlayCacheKey(currentRange, symUpper)
                if (key in overlayFetchedByRange) return@filter false
                val quote = vm.stockMarketIndices.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }
                    ?: return@filter false
                when (currentRange) {
                    StockChartRange.DAY, StockChartRange.WEEK ->
                        quote.intradayHistory.count { it.close.isFinite() && it.close > 0.0 } < 2
                    StockChartRange.MONTH ->
                        activeHistoryIsIntraday || (primarySeriesPending && hasIntradayEligibleHolding)
                    StockChartRange.ALL -> {
                        val quoteFirstDate = quote.history
                            .asSequence()
                            .filter { it.close.isFinite() && it.close > 0.0 }
                            .map { it.date }
                            .minOrNull()
                        activeHistoryStartDate != null && (quoteFirstDate == null || quoteFirstDate.isAfter(activeHistoryStartDate))
                    }
                    StockChartRange.YEAR -> false
                }
            }
        }
    }
    for (sym in overlaySymbolsNeedingFetch) {
        val currentRange = vm.stockChartRange
        val symUpper = sym.uppercase(Locale.US)
        key(currentRange, symUpper) {
            LaunchedEffect(currentRange, symUpper, vm.stockMarketIndices) {
                val pts = when (currentRange) {
                    StockChartRange.DAY, StockChartRange.WEEK, StockChartRange.MONTH ->
                        runCatching { vm.fetchIntradayChartPoints(sym, currentRange) }.getOrDefault(emptyList())
                    StockChartRange.ALL ->
                        runCatching { vm.fetchMarketIndexFiveYear(sym)?.history.orEmpty() }.getOrDefault(emptyList())
                    StockChartRange.YEAR -> emptyList()
                }
                ensureActive()
                overlayFetchedByRange = overlayFetchedByRange + (OverviewOverlayCacheKey(currentRange, symUpper) to pts)
            }
        }
    }
    val chartOverlays = remember(
        overlaidIndexSymbols,
        vm.stockMarketIndices,
        overlayFetchedByRange,
        vm.stockChartRange,
        activeHistoryPoints,
        activeHistoryIsIntraday,
        primarySeriesPending,
        windowBack,
    ) {
        if (overlaidIndexSymbols.isEmpty() || activeHistoryPoints.size < 2) {
            emptyList()
        } else {
            val currentRange = vm.stockChartRange
            val daysBack: Long? = when (currentRange) {
                StockChartRange.DAY -> 1L
                StockChartRange.WEEK -> 7L
                StockChartRange.MONTH -> null
                StockChartRange.YEAR -> 365L
                StockChartRange.ALL -> null
            }
            val startDate = activeHistoryPoints.first().date
            val endDate = activeHistoryPoints.last().date
            overlaidIndexSymbols.mapIndexedNotNull { idx, sym ->
                val quote = vm.stockMarketIndices.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }
                    ?: return@mapIndexedNotNull null
                val color = STOCK_OVERLAY_PALETTE[idx % STOCK_OVERLAY_PALETTE.size]
                if (primarySeriesPending) {
                    return@mapIndexedNotNull StockChartOverlaySeries(
                        id = quote.symbol,
                        label = quote.shortName,
                        color = color,
                        points = emptyList(),
                        isLoading = true,
                    )
                }
                val cacheKey = OverviewOverlayCacheKey(currentRange, sym.uppercase(Locale.US))
                val hasSettledFetch = cacheKey in overlayFetchedByRange
                val fetched = overlayFetchedByRange[cacheKey].orEmpty()
                val rawPts: List<StockHistoricalPoint>? = if (windowBack > 0) {
                    val points = quote.history.filter { it.date <= endDate }
                    clipOverviewDailyOverlayWithAnchor(points, startDate, endDate)
                        .takeIf { it.size >= 2 && it.last().date >= startDate }.orEmpty()
                } else when (currentRange) {
                    StockChartRange.DAY, StockChartRange.WEEK -> {
                        val hasQuoteIntraday = quote.intradayHistory.count { it.close.isFinite() && it.close > 0.0 } >= 2
                        when {
                            hasQuoteIntraday ->
                                MarketIndexCatalog.computePeriodMetrics(quote, daysBack).points
                            fetched.size >= 2 -> fetched
                            hasSettledFetch ->
                                MarketIndexCatalog.computePeriodMetrics(quote, daysBack).points
                            else -> null
                        }
                    }
                    StockChartRange.MONTH -> {
                        when {
                            !activeHistoryIsIntraday ->
                                clipOverviewDailyOverlayWithAnchor(quote.history, startDate, endDate)
                            fetched.size >= 2 -> fetched
                            hasSettledFetch ->
                                clipOverviewDailyOverlayWithAnchor(quote.history, startDate, endDate)
                            else -> null
                        }
                    }
                    StockChartRange.YEAR -> {
                        clipOverviewDailyOverlayWithAnchor(quote.history, startDate, endDate)
                    }
                    StockChartRange.ALL -> {
                        val quoteFirstDate = quote.history
                            .asSequence()
                            .filter { it.close.isFinite() && it.close > 0.0 }
                            .map { it.date }
                            .minOrNull()
                        val quoteCoversStart = quoteFirstDate != null && !quoteFirstDate.isAfter(startDate)
                        when {
                            fetched.size >= 2 -> clipOverviewDailyOverlayWithAnchor(fetched, startDate, endDate)
                            quoteCoversStart -> clipOverviewDailyOverlayWithAnchor(quote.history, startDate, endDate)
                            hasSettledFetch -> clipOverviewDailyOverlayWithAnchor(quote.history, startDate, endDate)
                            else -> null
                        }
                    }
                }
                if (rawPts == null) {
                    StockChartOverlaySeries(
                        id = quote.symbol,
                        label = quote.shortName,
                        color = color,
                        points = emptyList(),
                        isLoading = true,
                    )
                } else {
                    if (rawPts.size < 2) return@mapIndexedNotNull null
                    StockChartOverlaySeries(
                        id = quote.symbol,
                        label = quote.shortName,
                        color = color,
                        points = rawPts,
                        isLoading = false,
                    )
                }
            }
        }
    }
    val topPositions = remember(activePositions, valuation) {
        activePositions.sortedByDescending { valuation.allocationValue(it.holding.id) }.take(4)
    }
    val colorMap = remember(positions) { stockAllocationColorMap(positions) }

    StockPullToRefreshBox(
        isRefreshing = vm.stockQuickRefreshing,
        onRefresh = { vm.quickRefreshStockQuotes() }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, top = 2.dp, end = 18.dp, bottom = 86.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item(key = "collections") {
            StockCollectionChipRow(
                collections = vm.stockCollectionCycleOrder,
                activeCollection = vm.activeStockCollection,
                labelFor = vm::stockCollectionLabelForUi,
                onSelect = vm::selectStockCollection
            )
        }

        if (positions.isEmpty()) {
            item(key = "empty-overview") {
                StockHomeSection {
                    Text(
                        text = stockText("No holdings in", "Inga innehav i") + " " + stockCollectionLabel(vm.entryReadFilterLabel()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stockText("Add a ticker, fund ISIN or cash account.", "Lägg till en aktie, fonds ISIN eller ett sparkonto."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StockPrimaryButton(
                        text = stockText("Add first holding", "Lägg till första innehavet"),
                        icon = StockNavIcon.Add,
                        onClick = onOpenAddAsset,
                    )
                }
            }
        } else {
            item(key = "hero-portfolio") {
                StockHeroPortfolioCard(
                    collectionLabel = stockCollectionLabel(vm.entryReadFilterLabel()),
                    valuation = valuation,
                    displayCurrencyLabel = vm.stockDisplayCurrency.localizedLabel(),
                    activeHistoryPoints = activeHistoryPoints,
                    periodGainMoney = activePeriodGainMoney,
                    historyLoading = primarySeriesPending,
                    chartRange = vm.stockChartRange,
                    incognitoModeEnabled = vm.incognitoModeEnabled,
                    onSelectChartRange = vm::chooseStockChartRange,
                    onChooseCurrency = onChooseCurrency,
                    historyWindowLabel = if (windowBack > 0) dailyPortfolioSlice.lastOrNull()?.date?.toString() else null,
                    onPreviousWindow = if (olderWindow.isNotEmpty()) ({ windowBack++ }) else null,
                    onNextWindow = if (windowBack > 0) ({ windowBack-- }) else null,
                    overlays = chartOverlays,
                    onRemoveOverlay = onRemoveOverlayIndex
                )
            }

            item(key = "metric-grid") {
                val summaryCurrency = valuation.targetCurrency
                val realizedColor = if (valuation.totalRealizedPnL >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StockHomeRule()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockMetric(
                            label = stockText("Cost basis", "Anskaffningsvärde"),
                            value = if (vm.incognitoModeEnabled) "••••" else formatStockMoney(valuation.totalCostBasis, summaryCurrency),
                            modifier = Modifier.weight(1f)
                        )
                        StockMetric(
                            label = stockText("Realized P/L", "Realiserat resultat"),
                            value = if (vm.incognitoModeEnabled) "••••" else formatStockSignedMoney(valuation.totalRealizedPnL, summaryCurrency),
                            valueColor = if (vm.incognitoModeEnabled) MaterialTheme.colorScheme.onSurface else realizedColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockMetric(
                            label = stockText("Dividends", "Utdelningar"),
                            value = if (vm.incognitoModeEnabled) "••••" else formatStockMoney(valuation.stockDividendIncome, summaryCurrency),
                            modifier = Modifier.weight(1f)
                        )
                        StockMetric(
                            label = if (cashCount > 0) stockText("Interest", "Ränta") else stockText("Positions", "Innehav"),
                            value = if (cashCount > 0) {
                                if (vm.incognitoModeEnabled) "••••" else formatStockMoney(valuation.cashInterestIncome, summaryCurrency)
                            } else {
                                "${activePositions.size}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    StockHomeRule()
                }
            }
        }

        item(key = "market-indices") {
            StockMarketIndicesCard(
                indices = vm.stockMarketIndices,
                loading = vm.stockMarketIndicesLoading,
                chartRange = vm.stockChartRange,
                onRefresh = { vm.refreshMarketIndices(force = true) },
                onEditIndices = onEditMarketIndices,
                overlaidSymbols = overlaidIndexSymbols,
                onToggleOverlay = onToggleOverlayIndex,
                onSelectIndex = onOpenMarketIndex
            )
        }

        if (positions.isNotEmpty()) {
            item(key = "top-holdings-header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stockText("Top holdings", "Största innehav"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!vm.incognitoModeEnabled) {
                            StockInlineTextButton(
                                text = stockText("+ Add", "+ Lägg till"),
                                onClick = onOpenAddAsset,
                            )
                        }
                        StockInlineTextButton(
                            text = "${stockText("See all", "Visa alla")} (${activePositions.size})",
                            onClick = onJumpToHoldings,
                        )
                    }
                }
            }

            items(topPositions, key = { "top_${it.holding.id}" }) { position ->
                StockHomeRule()
                StockHoldingListCard(
                    onFetchExtendedQuote = vm::fetchExtendedStockQuote,
                    position = position,
                    valuation = valuation,
                    accentColor = colorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol),
                    showThumbnails = vm.showThumbnails,
                    incognitoModeEnabled = vm.incognitoModeEnabled,
                    onClick = { onOpenHoldingDetail(position.holding.id) },
                    onLongClick = { onLongPressHolding(position.holding.id) }
                )
            }
        }

        if (vm.statusMessage.isNotBlank() && vm.statusMessage != "Ready.") {
            item(key = "overview-status") {
                Text(
                    text = vm.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        }
    }
}

@Composable
private fun StockHoldingsTab(
    vm: TagBookViewModel,
    positions: List<StockPositionSummary>,
    valuation: StockPortfolioValuation,
    returnPeriod: StockHoldingReturnPeriod,
    selectedAllocationHoldingId: Int?,
    onSelectAllocationHoldingId: (Int?) -> Unit,
    onOpenHoldingDetail: (Int) -> Unit,
    onOpenMarketPreview: (StockMarketPreviewTarget) -> Unit,
    onLongPressHolding: (Int) -> Unit,
    onOpenSectorFilter: () -> Unit,
    onOpenSortDialog: () -> Unit,
    onOpenReturnPeriod: () -> Unit,
    onOpenAllocationBreakdown: () -> Unit,
    onOpenLayoutDialog: () -> Unit,
    onRequestRefetchAll: () -> Unit,
    onOpenAddAsset: () -> Unit
) {
    val listState = rememberLazyListState()
    val orderedPositions = remember(positions, vm.entries, vm.entrySearch, vm.activeTagFilterIds) {
        val byId = positions.associateBy { it.holding.id }
        val fromEntries = vm.entries.mapNotNull { byId[it.code] }
        if (fromEntries.isNotEmpty() || vm.entrySearch.isNotBlank() || vm.activeTagFilterIds.isNotEmpty()) {
            fromEntries
        } else {
            positions
        }
    }
    val ownedSymbolsNormalized = remember(positions) {
        buildSet {
            positions.forEach { pos ->
                add(pos.holding.symbol.trim().uppercase(Locale.US))
                add(StockRepository.normalizeSymbol(pos.holding.symbol).uppercase(Locale.US))
                add(StockRepository.displayTicker(pos.holding.symbol).uppercase(Locale.US))
            }
        }
    }
    val trimmedQuery = vm.entrySearch.trim()
    var marketSearchResults by remember { mutableStateOf<List<StockSearchResult>>(emptyList()) }
    var marketSearching by remember { mutableStateOf(false) }

    LaunchedEffect(trimmedQuery) {
        if (trimmedQuery.length < 2) {
            marketSearchResults = emptyList()
            marketSearching = false
            return@LaunchedEffect
        }
        marketSearching = true
        delay(280)
        val raw = runCatching { vm.searchStockCandidates(trimmedQuery) }.getOrDefault(emptyList())
        marketSearchResults = raw.take(8)
        marketSearching = false
    }

    val unownedMarketResults = remember(marketSearchResults, ownedSymbolsNormalized) {
        marketSearchResults.filter { candidate ->
            val rawUpper = candidate.symbol.trim().uppercase(Locale.US)
            val normUpper = StockRepository.normalizeSymbol(candidate.symbol).uppercase(Locale.US)
            rawUpper !in ownedSymbolsNormalized && normUpper !in ownedSymbolsNormalized
        }
    }

    val colorMap = remember(positions) { stockAllocationColorMap(positions) }
    var showClosedPositions by rememberSaveable { mutableStateOf(false) }
    var showHoldingsSectionsDialog by rememberSaveable { mutableStateOf(false) }
    val splitClosedPositions = remember(vm.activeStockCollection, trimmedQuery) {
        trimmedQuery.isBlank() && !vm.activeStockCollection.equals("Watchlist", ignoreCase = true)
    }
    val activeOrderedPositions = remember(orderedPositions, splitClosedPositions) {
        if (!splitClosedPositions) {
            orderedPositions
        } else {
            orderedPositions.filter { pos ->
                pos.holding.shares > 0.0 ||
                    isCashSymbol(pos.holding.symbol) ||
                    pos.holding.collectionName.equals("Watchlist", ignoreCase = true)
            }
        }
    }
    val closedOrderedPositions = remember(orderedPositions, splitClosedPositions) {
        if (!splitClosedPositions) {
            emptyList()
        } else {
            orderedPositions.filter { pos ->
                pos.holding.shares <= 0.0 &&
                    !isCashSymbol(pos.holding.symbol) &&
                    !pos.holding.collectionName.equals("Watchlist", ignoreCase = true)
            }
        }
    }
    val allocationRows = remember(positions, valuation) {
        positions
            .filter { valuation.allocationValue(it.holding.id) > 0.0 && it.holding.shares > 0.0 }
            .sortedByDescending { valuation.allocationValue(it.holding.id) }
    }
    val allocationTotal = remember(allocationRows, valuation) {
        allocationRows.sumOf { valuation.allocationValue(it.holding.id) }
    }
    val allocationColorMap = remember(allocationRows) { stockAllocationColorMap(allocationRows) }
    val activeSelectionId = selectedAllocationHoldingId
        ?.takeIf { id -> allocationRows.any { it.holding.id == id } }
        ?: allocationRows.firstOrNull()?.holding?.id

    StockPullToRefreshBox(
        isRefreshing = vm.stockQuickRefreshing,
        onRefresh = { vm.quickRefreshStockQuotes() }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, top = 2.dp, end = 18.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        item(key = "holdings-search") {
            OutlinedTextField(
                value = vm.entrySearch,
                onValueChange = vm::updateEntrySearch,
                placeholder = {
                    Text(
                        stockText(
                            "Search holdings or market (stocks, funds, ISIN)",
                            "Sök innehav eller marknad (aktier, fonder, ISIN)"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { StockGlyph(StockNavIcon.Search, size = 20.dp) },
                trailingIcon = {
                    if (marketSearching) {
                        StockLoadingSpinner(size = 18.dp, strokeWidth = 2.dp)
                    } else if (vm.entrySearch.isNotEmpty()) {
                        IconButton(onClick = { vm.updateEntrySearch("") }) {
                            StockGlyph(StockNavIcon.Close, size = 18.dp, description = stockText("Clear search", "Rensa sökning"))
                        }
                    }
                },
                singleLine = true,
                shape = StockShapes.Control,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "holdings-collections") {
            StockCollectionChipRow(
                collections = vm.stockCollectionCycleOrder,
                activeCollection = vm.activeStockCollection,
                labelFor = vm::stockCollectionLabelForUi,
                onSelect = vm::selectStockCollection
            )
        }

        item(key = "holdings-controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "ctrl-period") {
                        StockHomeChoice(
                            text = returnPeriod.localizedShortLabel(),
                            selected = returnPeriod != StockHoldingReturnPeriod.TOTAL,
                            leadingIcon = StockNavIcon.Clock,
                            onClick = onOpenReturnPeriod,
                        )
                    }
                    item(key = "ctrl-sort") {
                        StockHomeChoice(
                            text = stockText("Sort", "Sortera"),
                            selected = vm.sortField != null,
                            leadingIcon = StockNavIcon.Sort,
                            onClick = onOpenSortDialog,
                            onLongClick = { showHoldingsSectionsDialog = true },
                        )
                    }
                    item(key = "ctrl-sectors") {
                        StockHomeChoice(
                            text = if (vm.activeTagFilterIds.isEmpty()) {
                                stockText("Sectors", "Sektorer")
                            } else {
                                "${stockText("Sectors", "Sektorer")} (${vm.activeTagFilterIds.size})"
                            },
                            selected = vm.activeTagFilterIds.isNotEmpty(),
                            leadingIcon = StockNavIcon.Filter,
                            onClick = onOpenSectorFilter,
                        )
                    }
                }
                IconButton(onClick = onOpenLayoutDialog) {
                    StockGlyph(
                        if (vm.pureGalleryMode) StockNavIcon.ListLayout else StockNavIcon.Grid,
                        size = 20.dp,
                        description = stockText("Switch layout", "Byt layout")
                    )
                }
            }
        }

        val visibleSections = if (trimmedQuery.length >= 2) {
            listOf(StockHoldingsSection.ACTIVE_POSITIONS)
        } else {
            vm.stockHoldingsSectionOrder
        }

        if (trimmedQuery.length < 2 && visibleSections.isEmpty()) {
            item(key = "holdings-sections-all-hidden") {
                StockHomeSection {
                    Text(
                        text = stockText("All sections are hidden", "Alla sektioner är dolda"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stockText(
                            "Long-press Sort anytime to reorder or show sections again.",
                            "Håll in Sortera när som helst för att ändra ordning eller visa sektioner igen."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StockTonalButton(
                        text = stockText("Customize sections", "Anpassa sektioner"),
                        onClick = { showHoldingsSectionsDialog = true }
                    )
                }
            }
        }

        visibleSections.forEach { section ->
            when (section) {
                StockHoldingsSection.ACTIVE_POSITIONS -> {
                    if (activeOrderedPositions.isEmpty() && closedOrderedPositions.isEmpty()) {
                        if (trimmedQuery.length < 2) {
                            item(key = "holdings-empty") {
                                StockHomeSection {
                                    Text(
                                        text = if (vm.entrySearch.isNotBlank() || vm.activeTagFilterIds.isNotEmpty()) {
                                            stockText("No holdings match your filter", "Inga innehav matchar filtret")
                                        } else {
                                            "${stockText("No holdings in", "Inga innehav i")} ${stockCollectionLabel(vm.entryReadFilterLabel())}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (vm.entrySearch.isNotBlank() || vm.activeTagFilterIds.isNotEmpty()) {
                                            stockText("Try clearing the search query or sector filter.", "Prova att rensa sökningen eller sektorfiltret.")
                                        } else {
                                            stockText("Tap + to add a stock, ISIN fund, or cash account.", "Tryck på + för att lägga till en aktie, fond eller ett konto.")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (vm.entrySearch.isNotBlank() || vm.activeTagFilterIds.isNotEmpty()) {
                                            StockTonalButton(
                                                text = stockText("Reset filters", "Återställ filter"),
                                                onClick = {
                                                    vm.updateEntrySearch("")
                                                    vm.clearTagFilter()
                                                }
                                            )
                                        } else {
                                            StockPrimaryButton(
                                                text = stockText("Add holding", "Lägg till innehav"),
                                                icon = StockNavIcon.Add,
                                                onClick = onOpenAddAsset,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (vm.pureGalleryMode) {
                        val columns = vm.galleryColumns.coerceIn(2, 3)
                        val rows = activeOrderedPositions.chunked(columns)
                        items(rows.size, key = { idx -> "grid_row_$idx" }) { rowIndex ->
                            val rowItems = rows[rowIndex]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItemPlacement(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { position ->
                                    StockHoldingGridCard(
                                        onFetchExtendedQuote = vm::fetchExtendedStockQuote,
                                        position = position,
                                        valuation = valuation,
                                        accentColor = colorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol),
                                        showThumbnails = vm.showThumbnails,
                                        incognitoModeEnabled = vm.incognitoModeEnabled,
                                        returnPeriod = returnPeriod,
                                        onClick = { onOpenHoldingDetail(position.holding.id) },
                                        onLongClick = { onLongPressHolding(position.holding.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(activeOrderedPositions, key = { it.holding.id }) { position ->
                            Column(modifier = Modifier.animateItemPlacement()) {
                                StockHomeRule()
                                StockHoldingListCard(
                                    onFetchExtendedQuote = vm::fetchExtendedStockQuote,
                                    position = position,
                                    valuation = valuation,
                                    accentColor = colorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol),
                                    showThumbnails = vm.showThumbnails,
                                    incognitoModeEnabled = vm.incognitoModeEnabled,
                                    returnPeriod = returnPeriod,
                                    onClick = { onOpenHoldingDetail(position.holding.id) },
                                    onLongClick = { onLongPressHolding(position.holding.id) }
                                )
                            }
                        }
                    }
                }

                StockHoldingsSection.CLOSED_POSITIONS -> {
                    if (closedOrderedPositions.isNotEmpty()) {
                        item(key = "closed-positions-toggle") {
                            Spacer(Modifier.height(4.dp))
                            StockHomeRule()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showClosedPositions = !showClosedPositions }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${stockText("Closed positions", "Avslutade positioner")} (${closedOrderedPositions.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stockText(
                                            "Included in historical chart & realized P/L",
                                            "Inkluderade i historisk graf och realiserat resultat"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (showClosedPositions) stockText("Hide", "Dölj") else stockText("Show", "Visa"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (showClosedPositions) {
                            items(closedOrderedPositions, key = { "closed_${it.holding.id}" }) { position ->
                                Column(modifier = Modifier.animateItemPlacement()) {
                                    StockHomeRule()
                                    StockHoldingListCard(
                                        onFetchExtendedQuote = vm::fetchExtendedStockQuote,
                                        position = position,
                                        valuation = valuation,
                                        accentColor = colorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol),
                                        showThumbnails = vm.showThumbnails,
                                        incognitoModeEnabled = vm.incognitoModeEnabled,
                                        returnPeriod = returnPeriod,
                                        onClick = { onOpenHoldingDetail(position.holding.id) },
                                        onLongClick = { onLongPressHolding(position.holding.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                StockHoldingsSection.ALLOCATION -> {
                    if (trimmedQuery.length < 2 && allocationRows.isNotEmpty() && allocationTotal > 0.0 && !vm.incognitoModeEnabled) {
                        item(key = "holdings-allocation") {
                            Spacer(Modifier.height(4.dp))
                            StockHomeSection {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = stockText("Allocation", "Fördelning"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    StockInlineTextButton(
                                        text = stockText("Breakdown", "Detaljer"),
                                        onClick = onOpenAllocationBreakdown,
                                    )
                                }

                                StockAllocationDonutChart(
                                    positions = allocationRows,
                                    valuation = valuation,
                                    selectedHoldingId = activeSelectionId,
                                    onSelectHolding = { holdingId -> onSelectAllocationHoldingId(holdingId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(allocationRows, key = { "alloc_pill_${it.holding.id}" }) { position ->
                                        StockAllocationPill(
                                            position = position,
                                            valuation = valuation,
                                            totalValue = allocationTotal,
                                            selected = activeSelectionId == position.holding.id,
                                            color = allocationColorMap.getValue(position.holding.id),
                                            onClick = {
                                                if (activeSelectionId == position.holding.id) {
                                                    onOpenHoldingDetail(position.holding.id)
                                                } else {
                                                    onSelectAllocationHoldingId(position.holding.id)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (trimmedQuery.length >= 2) {
            item(key = "explore-market-header") {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stockText("Explore market", "Utforska marknaden"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stockText(
                                "Tap any stock or fund to view live price & chart",
                                "Tryck på en aktie eller fond för kurs och graf"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (marketSearching) {
                        StockLoadingSpinner(size = 18.dp, strokeWidth = 2.dp)
                    }
                }
            }

            if (unownedMarketResults.isEmpty() && !marketSearching) {
                item(key = "explore-market-empty") {
                    Text(
                        text = if (orderedPositions.isNotEmpty()) {
                            stockText(
                                "No additional market results for \"$trimmedQuery\".",
                                "Inga fler marknadsträffar för \"$trimmedQuery\"."
                            )
                        } else {
                            stockText(
                                "No stocks or funds found for \"$trimmedQuery\".",
                                "Inga aktier eller fonder hittades för \"$trimmedQuery\"."
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            } else {
                items(
                    items = unownedMarketResults,
                    key = { candidate -> "market_${candidate.symbol}" }
                ) { candidate ->
                    val isFundCandidate = StockRepository.looksLikeIsin(candidate.symbol)
                    val subtitleTag = when {
                        isFundCandidate -> stockText("Fund · ISIN", "Fond · ISIN")
                        candidate.symbol.contains(".") -> candidate.symbol.substringAfter(".")
                        else -> stockText("Market", "Marknad")
                    }
                    Column(modifier = Modifier.animateItemPlacement()) {
                        StockHomeRule()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onOpenMarketPreview(
                                        StockMarketPreviewTarget(
                                            symbol = candidate.symbol,
                                            displaySymbol = candidate.displaySymbol,
                                            name = candidate.name,
                                        )
                                    )
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = candidate.displaySymbol,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = candidate.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = subtitleTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            StockGlyph(
                                icon = StockNavIcon.Chevron,
                                size = 16.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showHoldingsSectionsDialog) {
        StockHoldingsSectionsDialog(
            enabledSections = vm.stockHoldingsSectionOrder,
            onReorder = vm::updateStockHoldingsSectionOrder,
            onRemove = vm::removeStockHoldingsSection,
            onAdd = vm::addStockHoldingsSection,
            onReset = vm::resetStockHoldingsSectionOrder,
            onDismiss = { showHoldingsSectionsDialog = false },
        )
    }
}

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    BUY("Buys"),
    SELL("Sells"),
    DIVIDEND("Dividends");

    @Composable
    fun localizedLabel(): String = when (this) {
        ALL -> stockText("All", "Alla")
        BUY -> stockText("Buys", "Köp")
        SELL -> stockText("Sells", "Sälj")
        DIVIDEND -> stockText("Dividends", "Utdelningar")
    }
}

@Composable
private fun StockActivityTab(
    vm: TagBookViewModel,
    valuation: StockPortfolioValuation,
    onOpenHoldingDetail: (Int) -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(ActivityFilter.ALL) }
    val txMap = StockUiPreferencesState.transactionsByHoldingId
    val allRows = remember(vm.stockPortfolioSummary, vm.activeStockCollection, txMap) {
        vm.stockPortfolioActivityRowsForUi()
    }
    val filteredRows = remember(allRows, selectedFilter) {
        when (selectedFilter) {
            ActivityFilter.ALL -> allRows
            ActivityFilter.BUY -> allRows.filter { it.computed.transaction.type == StockTransactionType.BUY }
            ActivityFilter.SELL -> allRows.filter { it.computed.transaction.type == StockTransactionType.SELL }
            ActivityFilter.DIVIDEND -> allRows.filter { it.computed.transaction.type == StockTransactionType.DIVIDEND }
        }
    }
    val summaryCurrency = valuation.targetCurrency
    val realizedColor = if (valuation.totalRealizedPnL >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 2.dp, end = 18.dp, bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "activity-collections") {
            StockCollectionChipRow(
                collections = vm.stockCollectionCycleOrder,
                activeCollection = vm.activeStockCollection,
                labelFor = vm::stockCollectionLabelForUi,
                onSelect = vm::selectStockCollection
            )
        }

        item(key = "activity-summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockMetric(
                    label = stockText("Realized P/L", "Realiserat resultat"),
                    value = if (vm.incognitoModeEnabled) "••••" else formatStockSignedMoney(valuation.totalRealizedPnL, summaryCurrency),
                    valueColor = if (vm.incognitoModeEnabled) MaterialTheme.colorScheme.onSurface else realizedColor,
                    modifier = Modifier.weight(1f)
                )
                StockMetric(
                    label = stockText("Dividends", "Utdelningar"),
                    value = if (vm.incognitoModeEnabled) "••••" else formatStockMoney(valuation.stockDividendIncome, summaryCurrency),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "activity-filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ActivityFilter.entries, key = { it.name }) { filter ->
                    StockHomeChoice(filter.localizedLabel(), selectedFilter == filter) { selectedFilter = filter }
                }
            }
        }

        if (filteredRows.isEmpty()) {
            item(key = "activity-empty") {
                StockHomeSection {
                    Text(
                        text = stockText("No transactions yet", "Inga transaktioner ännu"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stockText(
                            "Buys, sells and dividends recorded on your holdings will appear here chronologically.",
                            "Köp, försäljningar och utdelningar som registreras på dina innehav visas här i tidsordning."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = filteredRows,
                key = { row -> "${row.holdingId}_${row.computed.transaction.id}_${row.computed.transaction.date}" }
            ) { row ->
                StockHomeRule()
                StockActivityRowCard(
                    row = row,
                    incognitoModeEnabled = vm.incognitoModeEnabled,
                    onClick = { onOpenHoldingDetail(row.holdingId) }
                )
            }
        }
    }
}

@Composable
private fun StockActivityRowCard(
    row: StockPortfolioActivityRow,
    incognitoModeEnabled: Boolean,
    onClick: () -> Unit
) {
    val tx = row.computed.transaction
    val typeTint = when (tx.type) {
        StockTransactionType.BUY -> MaterialTheme.colorScheme.primary
        StockTransactionType.SELL -> UNREAD_STATE_COLOR
        StockTransactionType.DIVIDEND -> READ_STATE_COLOR
    }
    val totalAmount = stockTransactionTotalAmount(tx)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tx.type.localizedLabel(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = typeTint
            )
            Text(
                text = if (incognitoModeEnabled) "••••" else row.displaySymbol,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (incognitoModeEnabled) {
                    tx.date.toString()
                } else {
                    "${tx.date} · ${formatStockShares(tx.shares)} × ${formatStockMoney(tx.price, row.currency)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (incognitoModeEnabled) "••••" else formatStockMoney(totalAmount, row.currency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            row.computed.realizedGain?.let { gain ->
                val gainColor = if (gain >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                Text(
                    text = if (incognitoModeEnabled) "•••" else formatStockSignedMoney(gain, row.currency),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = gainColor
                )
            }
        }
    }
}
