package com.roinur.stocktracker.feature.overview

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
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.settings.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class StockMarketPreviewTarget(
    val symbol: String,
    val displaySymbol: String,
    val name: String,
)

@Composable
internal fun StockTransitionLoadingCanvas(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 2.8.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun StockMarketIndexDetailScreen(
    initialQuote: MarketIndexQuote,
    initialRange: StockChartRange,
    onFetchExtendedHistory: suspend (String) -> MarketIndexQuote?,
    onFetchIntradayPoints: (suspend (String, StockChartRange) -> List<com.roinur.stocktracker.data.local.StockHistoricalPoint>)? = null,
    modifier: Modifier = Modifier,
) {
    var quote by remember(initialQuote.symbol) { mutableStateOf(initialQuote) }
    var selectedRangeName by rememberSaveable(initialQuote.symbol) { mutableStateOf(initialRange.name) }
    val selectedRange = runCatching { StockChartRange.valueOf(selectedRangeName) }
        .getOrDefault(StockChartRange.YEAR)
    var upgradingHistory by remember(initialQuote.symbol) { mutableStateOf(false) }
    var highResPoints by remember(initialQuote.symbol, selectedRange) {
        mutableStateOf<List<com.roinur.stocktracker.data.local.StockHistoricalPoint>>(emptyList())
    }

    LaunchedEffect(initialQuote.symbol) {
        quote = initialQuote
        upgradingHistory = true
        val upgraded = runCatching { onFetchExtendedHistory(initialQuote.symbol) }.getOrNull()
        if (upgraded != null && upgraded.history.size >= quote.history.size) {
            quote = upgraded.copy(
                intradayHistory = upgraded.intradayHistory.ifEmpty { quote.intradayHistory }
            )
        }
        upgradingHistory = false
    }

    LaunchedEffect(initialQuote.symbol, selectedRange, onFetchIntradayPoints) {
        if (
            onFetchIntradayPoints != null &&
            (selectedRange == StockChartRange.DAY || selectedRange == StockChartRange.WEEK || selectedRange == StockChartRange.MONTH)
        ) {
            val loaded = runCatching { onFetchIntradayPoints(initialQuote.symbol, selectedRange) }
                .getOrDefault(emptyList())
            highResPoints = loaded
        } else {
            highResPoints = emptyList()
        }
    }

    val daysBack: Long? = when (selectedRange) {
        StockChartRange.DAY -> 1L
        StockChartRange.WEEK -> 7L
        StockChartRange.MONTH -> null
        StockChartRange.YEAR -> 365L
        StockChartRange.ALL -> null
    }

    val basePeriod = remember(quote, selectedRange, daysBack) {
        MarketIndexCatalog.computePeriodMetrics(quote, daysBack, calendarMonth = selectedRange == StockChartRange.MONTH)
    }
    val period = remember(basePeriod, highResPoints, selectedRange) {
        if (
            highResPoints.size >= 2 &&
            (selectedRange == StockChartRange.DAY || selectedRange == StockChartRange.WEEK || selectedRange == StockChartRange.MONTH)
        ) {
            val first = highResPoints.first().close
            val last = highResPoints.last().close
            val delta = if (first.isFinite() && first > 0.0 && last.isFinite()) last - first else basePeriod.delta
            val pct = if (first.isFinite() && first > 0.0 && last.isFinite()) ((last - first) / first) * 100.0 else basePeriod.percentChange
            basePeriod.copy(points = highResPoints, delta = delta, percentChange = pct)
        } else {
            basePeriod
        }
    }
    val oneYearMetrics = remember(quote) {
        MarketIndexCatalog.computePeriodMetrics(quote, 365L)
    }
    val periodHigh = remember(period.points) { period.points.maxOfOrNull { it.close } }
    val periodLow = remember(period.points) { period.points.minOfOrNull { it.close } }
    val periodStart = period.points.firstOrNull()?.close
    val high52W = remember(oneYearMetrics.points) { oneYearMetrics.points.maxOfOrNull { it.close } }
    val low52W = remember(oneYearMetrics.points) { oneYearMetrics.points.minOfOrNull { it.close } }

    val pct = period.percentChange
    val delta = period.delta
    val positive = (pct ?: 0.0) >= 0.0
    val trendTint = when {
        pct == null -> MaterialTheme.colorScheme.primary
        positive -> READ_STATE_COLOR
        else -> UNREAD_STATE_COLOR
    }
    val locale = LocalStockLocale.current
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM d, yyyy", locale) }

    fun formatIndexValue(value: Double?): String {
        if (value == null || !value.isFinite()) return "-"
        return if (quote.isFx) {
            "%.4f %s".format(Locale.US, value, quote.currency.orEmpty()).trimEnd()
        } else {
            "%,.2f".format(Locale.US, value)
        }
    }

    fun formatIndexSignedDelta(value: Double?): String {
        if (value == null || !value.isFinite()) return "-"
        val sign = if (value >= 0.0) "+" else ""
        return if (quote.isFx) {
            "$sign%.4f %s".format(Locale.US, value, quote.currency.orEmpty()).trimEnd()
        } else {
            "$sign%,.2f".format(Locale.US, value)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 6.dp, end = 18.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "index-hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stockMarketIndexSubtitle(quote.subtitle),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (quote.isFx) {
                        formatIndexValue(quote.price)
                    } else {
                        "%,.2f".format(Locale.US, quote.price)
                    },
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatIndexSignedDelta(delta)} (${formatStockPercentValue(pct)})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = trendTint,
                    )
                    Text(
                        text = selectedRange.localizedLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "index-chart") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StockHistoryChart(
                    points = period.points,
                    currency = quote.currency,
                    emptyLabel = stockText("Loading market history...", "Hämtar marknadshistorik..."),
                    trendTint = trendTint,
                    plotBackground = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp),
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    items(StockChartRange.entries, key = { it.name }) { range ->
                        StockHomeChoice(
                            text = range.localizedLabel(),
                            selected = range == selectedRange,
                            onClick = { selectedRangeName = range.name },
                        )
                    }
                }
            }
        }

        item(key = "index-metrics") {
            val rangeLabel = selectedRange.localizedLabel()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StockHomeRule()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StockMetric(
                        label = stockText("$rangeLabel high", "$rangeLabel högst"),
                        value = formatIndexValue(periodHigh),
                        modifier = Modifier.weight(1f),
                    )
                    StockMetric(
                        label = stockText("$rangeLabel low", "$rangeLabel lägst"),
                        value = formatIndexValue(periodLow),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StockMetric(
                        label = stockText("Period open", "Startvärde"),
                        value = formatIndexValue(periodStart),
                        modifier = Modifier.weight(1f),
                    )
                    StockMetric(
                        label = stockText("Period return", "Avkastning"),
                        value = formatStockPercentValue(pct),
                        valueColor = trendTint,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (high52W != null && low52W != null && selectedRange != StockChartRange.YEAR) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StockMetric(
                            label = stockText("52W high", "52V högst"),
                            value = formatIndexValue(high52W),
                            modifier = Modifier.weight(1f),
                        )
                        StockMetric(
                            label = stockText("52W low", "52V lägst"),
                            value = formatIndexValue(low52W),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                StockHomeRule()
            }
        }

        item(key = "index-facts") {
            val latestDate = quote.history.lastOrNull()?.date?.format(dateFormatter) ?: "-"
            val earliestDate = quote.history.firstOrNull()?.date?.format(dateFormatter)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stockText("Benchmark details", "Indexdetaljer"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                MarketFactRow(stockText("Symbol", "Symbol"), quote.symbol)
                StockHomeRule()
                MarketFactRow(stockText("Market", "Marknad"), stockMarketIndexSubtitle(quote.subtitle))
                StockHomeRule()
                MarketFactRow(stockText("Currency", "Valuta"), quote.currency ?: "-")
                StockHomeRule()
                MarketFactRow(stockText("Latest close", "Senaste stängning"), latestDate)
                if (earliestDate != null) {
                    StockHomeRule()
                    MarketFactRow(
                        label = stockText("History loaded", "Laddad historik"),
                        value = if (upgradingHistory) {
                            stockText("Updating 5Y...", "Uppdaterar 5 år...")
                        } else {
                            "$earliestDate – $latestDate (${quote.history.size} ${stockText("pts", "p")})"
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun StockMarketPreviewScreen(
    target: StockMarketPreviewTarget,
    initialRange: StockChartRange,
    showThumbnails: Boolean,
    ownedHoldingId: Int?,
    watchlistHoldingId: Int?,
    onFetchSnapshot: suspend (String) -> Result<StockSnapshot>,
    onAddSecurity: (symbol: String, shares: Double?, buyPrice: Double?) -> Unit,
    onOpenOwnedHolding: (Int) -> Unit,
    onOpenInBrowser: (symbol: String, exchange: String?) -> Unit,
    onFetchIntradayPoints: (suspend (String, StockChartRange) -> List<com.roinur.stocktracker.data.local.StockHistoricalPoint>)? = null,
    modifier: Modifier = Modifier,
) {
    var snapshot by remember(target.symbol) { mutableStateOf<StockSnapshot?>(null) }
    var loading by remember(target.symbol) { mutableStateOf(true) }
    var errorMessage by remember(target.symbol) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(target.symbol) { mutableIntStateOf(0) }
    var selectedRangeName by rememberSaveable(target.symbol) { mutableStateOf(initialRange.name) }
    val selectedRange = runCatching { StockChartRange.valueOf(selectedRangeName) }
        .getOrDefault(StockChartRange.YEAR)
    var showQuickAddDialog by rememberSaveable(target.symbol) { mutableStateOf(false) }

    LaunchedEffect(target.symbol, reloadNonce) {
        loading = true
        errorMessage = null
        val result = onFetchSnapshot(target.symbol)
        result.fold(
            onSuccess = { loaded ->
                snapshot = loaded
                errorMessage = null
            },
            onFailure = { err ->
                errorMessage = err.message ?: "Could not load market quote."
            },
        )
        loading = false
    }

    if (showQuickAddDialog) {
        QuickAddPreviewAssetDialog(
            symbol = snapshot?.symbol ?: target.symbol,
            displaySymbol = snapshot?.displaySymbol ?: target.displaySymbol,
            name = snapshot?.name ?: target.name,
            latestPrice = snapshot?.price,
            currency = snapshot?.currency,
            onDismiss = { showQuickAddDialog = false },
            onConfirm = { shares, price ->
                onAddSecurity(snapshot?.symbol ?: target.symbol, shares, price)
                showQuickAddDialog = false
            },
        )
    }

    val viewState = when {
        loading && snapshot == null -> 0
        snapshot != null -> 1
        else -> 2
    }

    AnimatedContent(
        targetState = viewState,
        transitionSpec = {
            (fadeIn(tween(210, delayMillis = 45, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.985f, animationSpec = tween(210, delayMillis = 45, easing = FastOutSlowInEasing)))
                .togetherWith(fadeOut(tween(115, easing = FastOutLinearInEasing)))
        },
        label = "market-preview-load-state",
        modifier = modifier.fillMaxSize(),
    ) { state ->
        when (state) {
            0 -> StockTransitionLoadingCanvas(
                title = target.name.ifBlank { target.displaySymbol },
                subtitle = stockText(
                    "Loading live quote & chart for ${target.displaySymbol}...",
                    "Hämtar kurs och graf för ${target.displaySymbol}..."
                ),
            )

            2 -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = target.name.ifBlank { target.displaySymbol },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = errorMessage ?: stockText("Quote unavailable right now.", "Kursen kunde inte hämtas just nu."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StockPrimaryButton(
                            text = stockText("Retry", "Försök igen"),
                            onClick = { reloadNonce += 1 },
                        )
                        StockTonalButton(
                            text = stockText("Open in browser", "Öppna i webbläsare"),
                            onClick = { onOpenInBrowser(target.symbol, null) },
                        )
                    }
                }
            }

            else -> {
                val loaded = snapshot ?: return@AnimatedContent
                val isFund = StockRepository.looksLikeIsin(loaded.symbol) ||
                    loaded.exchange.equals("Fund", ignoreCase = true)
                val accentColor = remember(loaded.symbol) { stockAllocationColorForSymbol(loaded.symbol) }
                var previewIntraday by remember(loaded.symbol, selectedRange) {
                    mutableStateOf<List<com.roinur.stocktracker.data.local.StockHistoricalPoint>>(emptyList())
                }
                LaunchedEffect(loaded.symbol, selectedRange, isFund, onFetchIntradayPoints) {
                    if (
                        onFetchIntradayPoints != null &&
                        !isFund &&
                        (selectedRange == StockChartRange.DAY || selectedRange == StockChartRange.WEEK || selectedRange == StockChartRange.MONTH)
                    ) {
                        previewIntraday = runCatching { onFetchIntradayPoints(loaded.symbol, selectedRange) }
                            .getOrDefault(emptyList())
                    } else {
                        previewIntraday = emptyList()
                    }
                }
                val dailyPreviewPoints = remember(loaded.history, selectedRange) {
                    stockHistoryPointsForRange(points = loaded.history, range = selectedRange)
                }
                val activeHistoryPoints = remember(dailyPreviewPoints, previewIntraday, selectedRange) {
                    if (
                        previewIntraday.size >= 2 &&
                        (selectedRange == StockChartRange.DAY || selectedRange == StockChartRange.WEEK || selectedRange == StockChartRange.MONTH)
                    ) {
                        previewIntraday
                    } else {
                        dailyPreviewPoints
                    }
                }
                val periodPct = remember(activeHistoryPoints, selectedRange, loaded.changePercent) {
                    stockHistoryPercentChange(activeHistoryPoints)
                        ?: if (selectedRange == StockChartRange.DAY) loaded.changePercent else null
                }
                val positive = (periodPct ?: 0.0) >= 0.0
                val trendTint = when {
                    periodPct == null -> MaterialTheme.colorScheme.primary
                    positive -> READ_STATE_COLOR
                    else -> UNREAD_STATE_COLOR
                }
                val oneMonthPct = remember(loaded.history) {
                    stockHistoryPercentChange(stockHistoryPointsForRange(loaded.history, StockChartRange.MONTH))
                }
                val oneYearPct = remember(loaded.history) {
                    stockHistoryPercentChange(stockHistoryPointsForRange(loaded.history, StockChartRange.YEAR))
                }
                val targetUpsidePct = loaded.analystTargetOneYear
                    ?.takeIf { it.isFinite() && it > 0.0 && loaded.price > 0.0 }
                    ?.let { ((it - loaded.price) / loaded.price) * 100.0 }
                val dividendYieldPct = loaded.dividendPerShare
                    ?.takeIf { it.isFinite() && it > 0.0 && loaded.price > 0.0 }
                    ?.let { (it / loaded.price) * 100.0 }
                val locale = LocalStockLocale.current
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM d, yyyy", locale) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, top = 6.dp, end = 18.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "preview-hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (showThumbnails) {
                                val fallbackIcon = if (isFund) StockNavIcon.Donut else StockNavIcon.Holdings
                                val fallbackBadge: @Composable () -> Unit = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        StockGlyph(icon = fallbackIcon, size = 24.dp, tint = accentColor)
                                    }
                                }
                                if (!loaded.logoUrl.isNullOrBlank()) {
                                    ThumbnailImage(
                                        thumbnailUrl = loaded.logoUrl,
                                        backupCode = null,
                                        contentDescription = loaded.name,
                                        obscure = false,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        fallback = fallbackBadge,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        fallbackBadge()
                                    }
                                }
                            }
                            Text(
                                text = loaded.name.ifBlank { loaded.displaySymbol },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(
                                    loaded.displaySymbol,
                                    loaded.exchange?.takeIf { it.isNotBlank() },
                                    loaded.currency?.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = formatStockQuoteMoney(loaded.price, loaded.currency, LocalStockNativeQuoteCurrency.current),
                                fontSize = 36.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatStockPercentValue(periodPct),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = trendTint,
                                )
                                    Text(
                                        text = if (selectedRange == StockChartRange.DAY) stockText("Today", "Idag") else selectedRange.localizedLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        item(key = "preview-chart") {
                            val previewMarkers = remember(loaded.dividendHistory, loaded.earningsHistory) {
                                buildList {
                                    loaded.dividendHistory.forEach { div ->
                                        add(
                                            StockChartTradeMarker(
                                                date = div.date,
                                                kind = StockChartMarkerKind.DIVIDEND,
                                                price = div.amountPerShare,
                                            )
                                        )
                                    }
                                    loaded.earningsHistory.forEach { earn ->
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
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StockHistoryChart(
                                    points = activeHistoryPoints,
                                    currency = loaded.currency,
                                    emptyLabel = stockText("No chart history available yet.", "Ingen grafhistorik tillgänglig ännu."),
                                    trendTint = trendTint,
                                    plotBackground = Color.Transparent,
                                    tradeMarkers = previewMarkers,
                                    nativeQuoteCurrency = LocalStockNativeQuoteCurrency.current,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                ) {
                                    items(StockChartRange.entries, key = { it.name }) { range ->
                                        StockHomeChoice(
                                            text = range.localizedLabel(),
                                            selected = range == selectedRange,
                                            onClick = { selectedRangeName = range.name },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "preview-actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StockPrimaryButton(
                                    text = if (ownedHoldingId != null) {
                                        stockText("Open holding", "Öppna innehav")
                                    } else {
                                        stockText("Add holding", "Lägg till innehav")
                                    },
                                    onClick = {
                                        if (ownedHoldingId != null) onOpenOwnedHolding(ownedHoldingId)
                                        else showQuickAddDialog = true
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StockTonalButton(
                                    text = if (watchlistHoldingId != null) {
                                        stockText("Open watchlist", "Öppna bevakning")
                                    } else {
                                        stockText("Watchlist", "Bevaka")
                                    },
                                    onClick = {
                                        if (watchlistHoldingId != null) onOpenOwnedHolding(watchlistHoldingId)
                                        else onAddSecurity(loaded.symbol, null, null)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        item(key = "preview-metrics") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StockHomeRule()
                                if (isFund) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockMetric(
                                            label = stockText("1M return", "1M avkastning"),
                                            value = formatStockPercentValue(oneMonthPct),
                                            valueColor = when {
                                                oneMonthPct == null -> MaterialTheme.colorScheme.onSurface
                                                oneMonthPct >= 0.0 -> READ_STATE_COLOR
                                                else -> UNREAD_STATE_COLOR
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        StockMetric(
                                            label = stockText("1Y return", "1Å avkastning"),
                                            value = formatStockPercentValue(oneYearPct),
                                            valueColor = when {
                                                oneYearPct == null -> MaterialTheme.colorScheme.onSurface
                                                oneYearPct >= 0.0 -> READ_STATE_COLOR
                                                else -> UNREAD_STATE_COLOR
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockMetric(
                                            label = stockText("Latest NAV", "Senaste NAV"),
                                            value = formatStockQuoteMoney(loaded.price, loaded.currency, LocalStockNativeQuoteCurrency.current),
                                            modifier = Modifier.weight(1f),
                                        )
                                        StockMetric(
                                            label = stockText("NAV date", "NAV-datum"),
                                            value = loaded.earningsDate?.format(dateFormatter)
                                                ?: loaded.history.lastOrNull()?.date?.format(dateFormatter)
                                                ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockMetric(
                                            label = stockText("Trailing P/E", "P/E (TTM)"),
                                            value = loaded.trailingPeRatio?.let { "%.1f".format(Locale.US, it) } ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                        StockMetric(
                                            label = stockText("Forward P/E", "P/E (framåt)"),
                                            value = loaded.forwardPeRatio?.let { "%.1f".format(Locale.US, it) } ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockMetric(
                                            label = stockText("Price / Sales", "P/S"),
                                            value = loaded.psRatio?.let { "%.2f".format(Locale.US, it) } ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                        StockMetric(
                                            label = stockText("1Y target", "Riktkurs 1 år"),
                                            value = loaded.analystTargetOneYear?.let { targetPrice ->
                                                val money = formatStockMoney(targetPrice, loaded.currency)
                                                val suffix = targetUpsidePct?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                                                "$money$suffix"
                                            } ?: "-",
                                            valueColor = when {
                                                targetUpsidePct == null -> MaterialTheme.colorScheme.onSurface
                                                targetUpsidePct >= 0.0 -> READ_STATE_COLOR
                                                else -> UNREAD_STATE_COLOR
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StockMetric(
                                            label = stockText("Dividend / sh", "Utdelning / aktie"),
                                            value = loaded.dividendPerShare?.takeIf { it > 0.0 }?.let { div ->
                                                val money = formatStockMoney(div, loaded.currency)
                                                val yieldPart = dividendYieldPct?.let { " (${"%.2f".format(Locale.US, it)}%)" }.orEmpty()
                                                "$money$yieldPart"
                                            } ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                        StockMetric(
                                            label = stockText("Next earnings", "Nästa rapport"),
                                            value = loaded.earningsDate?.format(dateFormatter) ?: "-",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                StockHomeRule()
                            }
                        }

                        item(key = "preview-facts") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = if (isFund) stockText("Fund profile", "Fondfakta") else stockText("Security profile", "Bolagsfakta"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                MarketFactRow(if (isFund) "ISIN" else stockText("Symbol", "Symbol"), loaded.symbol)
                                loaded.exchange?.takeIf { it.isNotBlank() }?.let { ex ->
                                    StockHomeRule()
                                    MarketFactRow(stockText("Exchange", "Börs"), ex)
                                }
                                loaded.currency?.takeIf { it.isNotBlank() }?.let { cur ->
                                    StockHomeRule()
                                    MarketFactRow(stockText("Currency", "Valuta"), cur)
                                }
                                loaded.sector?.takeIf { it.isNotBlank() }?.let { sec ->
                                    StockHomeRule()
                                    MarketFactRow(if (isFund) stockText("Category", "Kategori") else stockText("Sector", "Sektor"), sec)
                                }
                                loaded.industry?.takeIf { it.isNotBlank() }?.let { ind ->
                                    StockHomeRule()
                                    MarketFactRow(if (isFund) stockText("Manager", "Förvaltare") else stockText("Industry", "Bransch"), ind)
                                }
                                loaded.country?.takeIf { it.isNotBlank() }?.let { ctry ->
                                    StockHomeRule()
                                    MarketFactRow(stockText("Country", "Land"), ctry)
                                }
                                loaded.exDividendDate?.let { exDiv ->
                                    StockHomeRule()
                                    MarketFactRow(stockText("Ex-dividend date", "X-dag utdelning"), exDiv.format(dateFormatter))
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    StockInlineTextButton(
                                        text = stockText("Open in browser", "Öppna i webbläsare"),
                                        onClick = { onOpenInBrowser(loaded.symbol, loaded.exchange) },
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
private fun MarketFactRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
private fun QuickAddPreviewAssetDialog(
    symbol: String,
    displaySymbol: String,
    name: String,
    latestPrice: Double?,
    currency: String?,
    onDismiss: () -> Unit,
    onConfirm: (shares: Double?, buyPrice: Double?) -> Unit,
) {
    val locale = LocalStockLocale.current
    var sharesInput by remember { mutableStateOf("") }
    var priceInput by remember {
        mutableStateOf(
            latestPrice?.takeIf { it.isFinite() && it > 0.0 }?.let { "%.2f".format(Locale.US, it) }.orEmpty()
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    StockDialogShell(
        title = "${stockText("Add", "Lägg till")} $displaySymbol",
        subtitle = name,
        onDismiss = onDismiss,
        footer = {
            StockPrimaryButton(
                text = if (sharesInput.isBlank()) {
                    stockText("Add to Watchlist", "Lägg till i bevakningslista")
                } else {
                    stockText("Add to portfolio", "Lägg till i portfölj")
                },
                onClick = {
                    val shares = sharesInput.trim().replace(',', '.').takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    val price = priceInput.trim().replace(',', '.').takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    if (sharesInput.isNotBlank() && (shares == null || shares < 0.0)) {
                        error = locale.stockText("Enter a valid number of shares.", "Ange ett giltigt antal aktier.")
                        return@StockPrimaryButton
                    }
                    if (priceInput.isNotBlank() && (price == null || price < 0.0)) {
                        error = locale.stockText("Enter a valid price.", "Ange en giltig kurs.")
                        return@StockPrimaryButton
                    }
                    onConfirm(shares, price)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = sharesInput,
                onValueChange = {
                    sharesInput = it
                    error = null
                },
                label = { Text(stockText("Shares", "Antal")) },
                placeholder = { Text(stockText("e.g. 10", "t.ex. 10")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = StockShapes.Control,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = priceInput,
                onValueChange = {
                    priceInput = it
                    error = null
                },
                label = {
                    Text(
                        currency?.let { "${stockText("Price", "Kurs")} ($it)" }
                            ?: stockText("Buy price", "Inköpskurs")
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = StockShapes.Control,
                modifier = Modifier.weight(1f),
            )
        }

        error?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
