package com.roinur.stocktracker.core.ui

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate

internal data class StockValuationSeries(
    val id: String,
    val label: String,
    val color: Color,
    val points: List<StockHistoricalPoint>,
)

// No backfill before the first published observation, and no interpolation between reports.
internal fun valuationPointsOnTimeline(
    observations: List<StockHistoricalPoint>,
    start: LocalDate,
    end: LocalDate,
): List<StockHistoricalPoint> {
    val sorted = observations.filter { it.close.isFinite() }.sortedBy { it.date }
    var cursor = 0
    var last = Double.NaN
    return generateSequence(start) { day -> day.plusDays(1).takeUnless { it > end } }.map { day ->
        while (cursor < sorted.size && sorted[cursor].date <= day) last = sorted[cursor++].close
        StockHistoricalPoint(day, last)
    }.toList()
}

@Composable
internal fun StockValuationChart(
    metric: StockValuationMetric,
    series: List<StockValuationSeries>,
    loading: Boolean,
    chartRange: StockChartRange,
    asOf: LocalDate?,
    tradeMarkers: List<StockChartTradeMarker>,
    seriesCurrency: String?,
    onShowPrice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = remember(series, chartRange, asOf) {
        val firstPublished = series.mapNotNull { item -> item.points.minOfOrNull { it.date } }.minOrNull()
        val latestPublished = series.mapNotNull { item -> item.points.maxOfOrNull { it.date } }.maxOrNull()
        if (firstPublished == null || latestPublished == null) emptyList() else {
            val end = maxOf(asOf ?: latestPublished, latestPublished)
            val start = if (chartRange == StockChartRange.ALL) firstPublished else chartRange.boundary(end, 1)
            series.map { it.copy(points = valuationPointsOnTimeline(it.points, start, end)) }
                .filter { it.points.any { point -> point.close.isFinite() } }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column {
                Text(metric.localizedLabel(), style = MaterialTheme.typography.titleSmall)
                Text(stockText("Last reported quarterly value", "Senast rapporterade kvartalsvärde"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StockInlineTextButton(
                text = stockText("Price chart", "Kursgraf"),
                onClick = onShowPrice,
            )
        }
        if (loading) {
            Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                StockLoadingSpinner()
            }
        } else {
            val primary = ready.firstOrNull()
            val isPrimary = primary?.id == series.firstOrNull()?.id
            val plottedEvents = if (isPrimary) tradeMarkers else {
                tradeMarkers.filter { it.seriesId != null }.map { event ->
                    if (event.seriesId == primary?.id) event.copy(seriesId = null) else event
                }
            }
            StockHistoryChart(
                points = primary?.points.orEmpty(),
                primarySeriesLabel = primary?.label,
                trendTint = primary?.color,
                currency = if (isPrimary) seriesCurrency else tradeMarkers.firstOrNull { it.seriesId == primary?.id }?.seriesCurrency,
                overlays = ready.drop(1).map { StockChartOverlaySeries(it.id, it.label, it.color, it.points) },
                showMultiples = true,
                tradeMarkers = plottedEvents,
                emptyLabel = stockText("No quarterly history in this range.", "Ingen kvartalshistorik för den här perioden."),
                plotBackground = Color.Transparent,
                modifier = Modifier.fillMaxWidth().height(210.dp),
            )
        }
    }
}
