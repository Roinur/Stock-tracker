package com.roinur.stocktracker.feature.detail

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
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

internal data class FinancialSeriesLabel(val symbol: String, val ticker: String, val tint: Color)
internal val StockHoldingActionShape = StockShapes.Control

@Composable
internal fun StockFinancialsSection(selected: StockFinancialMetric?, onSelect: (StockFinancialMetric) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stockText("Financials", "Finansiella resultat"), style = MaterialTheme.typography.titleMedium)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth >= 520.dp) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (metrics in StockFinancialMetric.entries.chunked(perRow)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (metric in metrics) {
                            val shape = StockHoldingActionShape
                            Surface(
                                modifier = Modifier.weight(1f).clip(shape).selectable(
                                    selected = metric == selected, role = Role.Tab, onClick = { onSelect(metric) }
                                ),
                                shape = shape,
                                color = if (metric == selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Box(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        metric.displayTitle(), style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center,
                                        color = if (metric == selected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StockFinancialChart(
    metric: StockFinancialMetric,
    series: List<FinancialSeriesLabel>,
    fetch: suspend (String) -> StockFinancialHistory?,
    onShowPrice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("nhtagbook_prefs", android.content.Context.MODE_PRIVATE) }
    var layout by remember(context) { mutableStateOf(context.stockFinancialBarLayout()) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            layout = context.stockFinancialBarLayout()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val symbols = series.map { it.symbol }.distinct()
    var history by remember(symbols.first()) { mutableStateOf<Map<String, StockFinancialHistory?>>(emptyMap()) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(symbols, fetch, attempt) {
        val missing = symbols.filterNot(history::containsKey)
        coroutineScope {
            for (symbol in missing) launch {
                val data = fetch(symbol)
                history = history + (symbol to data)
            }
        }
    }
    val loading = symbols.any { it !in history }
    val currencies = series.mapNotNull { item ->
        history[item.symbol]?.takeIf { it.series[metric].orEmpty().isNotEmpty() }?.currency
    }.distinct()
    var selectedCurrency by rememberSaveable(symbols.first()) { mutableStateOf<String?>(null) }
    val currency = selectedCurrency?.takeIf { it in currencies } ?: currencies.firstOrNull()
    val shownSeries = series.filter { item ->
        history[item.symbol]?.let { it.currency == currency && it.series[metric].orEmpty().isNotEmpty() } == true
    }
    var quarterLimit by rememberSaveable { mutableStateOf(8) }
    val effectiveLayout = if (metric == StockFinancialMetric.EPS) StockFinancialBarLayout.GROUPED else layout
    val quarters = remember(shownSeries, history, metric, effectiveLayout, quarterLimit) {
        financialBarQuarters(shownSeries.map { history[it.symbol]?.series?.get(metric).orEmpty() }, effectiveLayout)
            .let { if (quarterLimit <= 0) it else it.takeLast(quarterLimit) }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(metric.displayTitle(), style = MaterialTheme.typography.titleSmall)
                Text(
                    stockText("Quarterly financials", "Finansiella kvartalsresultat"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StockInlineTextButton(
                text = stockText("Price chart", "Kursgraf"),
                onClick = onShowPrice,
            )
        }
        if (currencies.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(currencies, key = { it }) { code ->
                    StockHomeChoice(code, code == currency) { selectedCurrency = code }
                }
            }
            Text(stockText("Currencies are shown separately.", "Valutorna visas separat."), style = MaterialTheme.typography.labelSmall)
        }
        when {
            loading && quarters.isEmpty() -> Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                StockLoadingSpinner()
            }
            currency == null || quarters.isEmpty() -> Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                Text(stockText("No quarterly data available.", "Inga kvartalsdata tillgängliga."))
            }
            else -> FinancialBarPlot(metric, quarters, shownSeries, currency, effectiveLayout,
                shownSeries.map { history[it.symbol]?.series?.get(metric).orEmpty() })
        }
        if (loading && quarters.isNotEmpty()) {
            Text(stockText("Loading comparisons...", "Hämtar jämförelser..."), style = MaterialTheme.typography.labelSmall)
        } else if (!loading) {
            val missing = series.filter { history[it.symbol]?.series?.get(metric).isNullOrEmpty() }.map { it.ticker }
            if (missing.isNotEmpty() && shownSeries.isNotEmpty()) {
                Text(stockText("No data:", "Data saknas:") + " " + missing.joinToString(), style = MaterialTheme.typography.labelSmall)
            }
            if (metric == StockFinancialMetric.EPS && layout == StockFinancialBarLayout.STACKED && series.size > 1) {
                Text(stockText("EPS is shown side by side; per-share values cannot be added.", "EPS visas sida vid sida; värden per aktie kan inte summeras."),
                    style = MaterialTheme.typography.labelSmall)
            }
            val retry = symbols.filter { history[it] == null || history[it]?.forecastLookupFailed == true }
            if (retry.isNotEmpty()) {
                TextButton(onClick = { history = history - retry.toSet(); attempt++ }) {
                    Text(stockText("Retry missing data", "Försök hämta saknade data igen"))
                }
            }
        }
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            items(listOf(4, 8, 12, 0), key = { it }) { limit ->
                val label = if (limit == 0) stockText("All", "Alla") else stockText("${limit}Q", "$limit kv.")
                StockHomeChoice(label, quarterLimit == limit) { quarterLimit = limit }
            }
        }
    }
}

@Composable
private fun FinancialBarPlot(
    metric: StockFinancialMetric,
    quarters: List<FinancialBarQuarter>,
    series: List<FinancialSeriesLabel>,
    currency: String,
    layout: StockFinancialBarLayout,
    fullHistory: List<List<FinancialPoint>>,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val locale = LocalStockLocale.current
    val latest = quarters.indexOfLast { quarter -> quarter.bars.any { !it.point.estimate } }.coerceAtLeast(0)
    var selectedLabel by remember(metric, currency) { mutableStateOf<String?>(null) }
    var selectedSymbol by remember(metric, currency) { mutableStateOf<String?>(null) }
    val selected = quarters.indexOfFirst { it.label == selectedLabel }.takeIf { it >= 0 } ?: latest
    val quarter = quarters[selected]
    val focused = quarter.bars.firstOrNull { series[it.seriesIndex].symbol == selectedSymbol }
    val high = quarters.maxOf { q -> q.bars.maxOf { maxOf(it.base, it.tip) } }.coerceAtLeast(0.0)
    val low = quarters.minOf { q -> q.bars.minOf { minOf(it.base, it.tip) } }.coerceAtMost(0.0)
    val range = (high - low).coerceAtLeast(1e-10)
    val formatter = remember(locale, metric) {
        java.text.NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = if (metric == StockFinancialMetric.EPS) 2 else 0
        }
    }
    fun format(value: Double): String {
        val (divisor, suffix) = when {
            metric == StockFinancialMetric.EPS -> 1.0 to ""
            abs(value) >= 1e9 -> 1e9 to "B"
            abs(value) >= 1e6 -> 1e6 to "M"
            abs(value) >= 1e3 -> 1e3 to "K"
            else -> 1.0 to ""
        }
        return formatter.format(value / divisor) + suffix + " " + currency
    }
    fun select(x: Float, width: Int) {
        if (width > 0) {
            selectedLabel = quarters[(x / width * quarters.size).toInt().coerceIn(quarters.indices)].label
        }
    }
    fun y(value: Double, height: Float, inset: Float) =
        ((high - value) / range * (height - inset * 2)).toFloat() + inset
    fun spaceFor(step: Float) =
        if (layout == StockFinancialBarLayout.STACKED) step * 0.8f else step * 0.8f / series.size
    fun barX(index: Int, step: Float, bar: FinancialBar) =
        step * (index + 0.1f) + if (layout == StockFinancialBarLayout.STACKED) 0f else bar.seriesIndex * spaceFor(step)
    fun selectBar(x: Float, tapY: Float, width: Int, height: Int, inset: Float) {
        if (width <= 0) return
        val index = (x / width * quarters.size).toInt().coerceIn(quarters.indices)
        val step = width.toFloat() / quarters.size
        val hit = quarters[index].bars.firstOrNull { bar ->
            val left = barX(index, step, bar)
            val y1 = y(bar.base, height.toFloat(), inset)
            val y2 = y(bar.tip, height.toFloat(), inset)
            x >= left && x <= left + spaceFor(step) && tapY >= minOf(y1, y2) && tapY <= maxOf(y1, y2)
        }
        selectedLabel = quarters[index].label
        selectedSymbol = hit?.let { series[it.seriesIndex].symbol }
    }
    val chartDescription = stockText("Quarterly financial bar chart", "Stapeldiagram för finansiella kvartalsresultat")
    Canvas(
        Modifier.fillMaxWidth().height(210.dp)
            .semantics { contentDescription = chartDescription }
            .pointerInput(quarters, layout, series) {
                detectTapGestures { tap -> selectBar(tap.x, tap.y, size.width, size.height, 4.dp.toPx()) }
            }
            .pointerInput(quarters) {
                detectHorizontalDragGestures(
                    onDragStart = { select(it.x, size.width) },
                    onHorizontalDrag = { change, _ -> select(change.position.x, size.width) },
                )
            }
    ) {
        val step = size.width / quarters.size
        val inset = 4.dp.toPx()
        val zero = y(0.0, size.height, inset)
        repeat(5) { line ->
            val gy = inset + line * (size.height - inset * 2) / 4
            drawLine(grid.copy(alpha = 0.6f), Offset(0f, gy), Offset(size.width, gy))
        }
        val columnWidth = spaceFor(step)
        quarters.forEachIndexed { index, bucket ->
            if (index == selected) drawRect(grid.copy(alpha = 0.25f), Offset(index * step, 0f), Size(step, size.height))
            bucket.bars.forEach { bar ->
                val x = barX(index, step, bar)
                val tip = y(bar.tip, size.height, inset)
                val base = y(bar.base, size.height, inset)
                val top = minOf(tip, base)
                val extent = abs(tip - base)
                if (extent > 0f) {
                    val opacity = if (index == selected && (focused == null || focused == bar)) 1f else 0.72f
                    val tint = series[bar.seriesIndex].tint
                    val box = Size((columnWidth - if (layout == StockFinancialBarLayout.STACKED) 0f else 1.dp.toPx()).coerceAtLeast(1f), extent)
                    if (bar.point.estimate) {
                        drawRect(tint.copy(alpha = opacity * 0.23f), Offset(x, top), box)
                        drawRect(tint.copy(alpha = opacity), Offset(x, top), box, style = Stroke(1.dp.toPx()))
                    } else drawRect(tint.copy(alpha = opacity), Offset(x, top), box)
                }
            }
        }
        drawLine(grid, Offset(0f, zero), Offset(size.width, zero))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(quarters.first().label, style = MaterialTheme.typography.labelSmall)
        Text(quarters.last().label, style = MaterialTheme.typography.labelSmall)
    }
    val previousLabel = stockText("Previous quarter", "Föregående kvartal")
    val nextLabel = stockText("Next quarter", "Nästa kvartal")
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton(
            onClick = { selectedLabel = quarters[selected - 1].label },
            enabled = selected > 0,
            shape = StockShapes.Control,
            modifier = Modifier.semantics { contentDescription = previousLabel },
        ) { StockGlyph(StockNavIcon.ChevronLeft, size = 18.dp, description = previousLabel) }
        Text(quarter.label + " · " + stockText("Calendar quarter", "Kalenderkvartal"),
            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        TextButton(
            onClick = { selectedLabel = quarters[selected + 1].label },
            enabled = selected < quarters.lastIndex,
            shape = StockShapes.Control,
            modifier = Modifier.semantics { contentDescription = nextLabel },
        ) { StockGlyph(StockNavIcon.ChevronRight, size = 18.dp, description = nextLabel) }
    }
    quarter.bars.forEach { bar ->
        val item = series[bar.seriesIndex]
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                .selectable(selected = focused == bar) { selectedSymbol = if (focused == bar) null else item.symbol }
                .padding(vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(item.tint))
            Text(item.ticker + " · " + bar.point.quarter.label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text(
                format(bar.point.amount) + if (bar.point.estimate) " " + stockText("(est.)", "(est.)") else "",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
    if (focused != null) {
        val breakdown = fullHistory[focused.seriesIndex]
        val percent = remember(locale) { java.text.NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 } }
        fun change(quarters: Int): String {
            val value = financialQuarterChange(focused.point, breakdown, quarters) ?: return "-"
            return (if (value > 0.0) "+" else "") + percent.format(value)
        }
        val name = series[focused.seriesIndex].ticker
        Text(
            "$name · " + if (focused.point.estimate) stockText("Estimate", "Estimat") else stockText("Reported", "Rapporterat"),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(stockText("Vs previous quarter", "Mot föregående kvartal") + ": " + change(1),
            style = MaterialTheme.typography.labelMedium)
        Text(stockText("Vs same quarter last year", "Mot samma kvartal förra året") + ": " + change(4),
            style = MaterialTheme.typography.labelMedium)
    }
    if (quarters.any { bucket -> bucket.bars.any { it.point.estimate } }) {
        Text(stockText("Solid: reported · Outlined: estimates", "Fylld: rapporterat · Kontur: estimat"),
            style = MaterialTheme.typography.labelSmall)
        Text(
            stockText(
                "Analyst consensus: Stock Analysis / S&P Global. Not company guidance.",
                "Analytikerkonsensus: Stock Analysis / S&P Global. Inte bolagets guidning.",
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StockFinancialMetric.displayTitle() = stockText(title, when (this) {
    StockFinancialMetric.REVENUE -> "Omsättning"
    StockFinancialMetric.NET_INCOME -> "Nettoresultat"
    StockFinancialMetric.EPS -> "EPS"
    StockFinancialMetric.FREE_CASH_FLOW -> "Fritt kassaflöde"
})
