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

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.DatePickerDialog
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.text.Html
import android.util.Base64
import android.view.MotionEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentEnforcement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.roundToInt


internal enum class StockChartMarkerKind(
    val badge: String,
    val legendLabel: String,
) {
    BUY("BUY", "Buy"),
    SELL("SELL", "Sell"),
    DIVIDEND("DIVIDEND", "Div"),
    EARNINGS("EARNINGS", "Earnings");

    @Composable
    fun localizedBadge(): String = when (this) {
        BUY -> stockText("BUY", "KÖP")
        SELL -> stockText("SELL", "SÄLJ")
        DIVIDEND -> stockText("DIVIDEND", "UTDELNING")
        EARNINGS -> stockText("EARNINGS", "RAPPORT")
    }

    @Composable
    fun localizedLegendLabel(): String = when (this) {
        BUY -> stockText("Buy", "Köp")
        SELL -> stockText("Sell", "Sälj")
        DIVIDEND -> stockText("Div", "Utd.")
        EARNINGS -> stockText("Earnings", "Rapport")
    }
}

private val DIVIDEND_MARKER_COLOR = Color(0xFFA855F7)
private val EARNINGS_MARKER_COLOR = Color(0xFF3B82F6)

private fun stockChartMarkerColor(kind: StockChartMarkerKind): Color = when (kind) {
    StockChartMarkerKind.BUY -> READ_STATE_COLOR
    StockChartMarkerKind.SELL -> UNREAD_STATE_COLOR
    StockChartMarkerKind.DIVIDEND -> DIVIDEND_MARKER_COLOR
    StockChartMarkerKind.EARNINGS -> EARNINGS_MARKER_COLOR
}

internal data class StockChartTradeMarker(
    val date: LocalDate,
    val kind: StockChartMarkerKind,
    val shares: Double = 0.0,
    val price: Double = 0.0,
    val totalAmount: Double = 0.0,
    val realizedGain: Double? = null,
    val fiscalQuarter: String? = null,
    val epsActual: Double? = null,
    val epsEstimate: Double? = null,
    val surprisePercent: Double? = null,
    val seriesId: String? = null,
    val seriesCurrency: String? = null,
)

internal data class StockChartOverlaySeries(
    val id: String,
    val label: String,
    val color: Color,
    val points: List<StockHistoricalPoint>,
    val isLoading: Boolean = false,
)

private data class PreparedChartOverlay(
    val id: String,
    val label: String,
    val color: Color,
    val pctAtMainIndex: DoubleArray,
    val rawPointsPct: DoubleArray?,
    val baseClose: Double,
)

private fun binarySearchLatestIndexAtOrBefore(keys: LongArray, target: Long): Int {
    if (keys.isEmpty()) return -1
    var lo = 0
    var hi = keys.lastIndex
    var ans = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (keys[mid] <= target) {
            ans = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return ans
}

internal fun alignedOverlayPercentChange(primary: List<StockHistoricalPoint>, overlay: List<StockHistoricalPoint>): Double? {
    if (primary.size < 2 || overlay.size < 2) return null
    val points = ensureSortedHistoricalPoints(overlay)
    if (primary.size <= 3 && points.size >= 4) return stockHistoryPercentChange(points)
    val useEpoch = primary.any { it.timestampEpochSec != null } && points.any { it.timestampEpochSec != null }
    fun key(p: StockHistoricalPoint) = if (useEpoch) stockHistoricalPointSortKey(p) else p.date.toEpochDay()
    val keys = LongArray(points.size) { key(points[it]) }
    val start = points[binarySearchLatestIndexAtOrBefore(keys, key(primary.first()))].close
    val end = points[binarySearchLatestIndexAtOrBefore(keys, key(primary.last()))].close
    return if (start > 0 && start.isFinite() && end.isFinite()) (end - start) / start * 100 else null
}

private data class PlottedTradeMarker(
    val key: String,
    val pointIndex: Int,
    val date: LocalDate,
    val kind: StockChartMarkerKind,
    val events: List<StockChartTradeMarker>,
    val yOffsetSlots: Float,
    val tradePrice: Double?,
)

@Composable
internal fun StockHistoryChart(
    points: List<StockHistoricalPoint>,
    currency: String? = null,
    emptyLabel: String = stockText("No chart data yet.", "Ingen grafdata ännu."),
    trendTint: Color? = null,
    modifier: Modifier = Modifier,
    plotBackground: Color? = null,
    tradeMarkers: List<StockChartTradeMarker> = emptyList(),
    overlays: List<StockChartOverlaySeries> = emptyList(),
    isReturnIndex: Boolean = false,
    primarySeriesLabel: String? = null,
    showMultiples: Boolean = false,
    alignComparisonInteractions: Boolean = false,
    nativeQuoteCurrency: Boolean = false,
) {
    fun formatChartValue(value: Double) = if (showMultiples) {
        if (value.isFinite()) "%.2f\u00d7".format(Locale.US, value) else "-"
    } else formatStockQuoteMoney(value, currency, nativeQuoteCurrency)
    val normalized = remember(points) { ensureSortedHistoricalPoints(points) }
    val isIntradaySeries = remember(normalized) { normalized.any { it.timestampEpochSec != null } }
    val priceBounds = remember(normalized, showMultiples) {
        if (normalized.isEmpty()) {
            0.0 to 0.0
        } else {
            var lo = Double.POSITIVE_INFINITY
            var hi = Double.NEGATIVE_INFINITY
            for (pt in normalized) {
                if (pt.close < lo) lo = pt.close
                if (pt.close > hi) hi = pt.close
            }
            if (showMultiples && lo == hi && lo.isFinite()) {
                val pad = (abs(lo) * 0.05).coerceAtLeast(0.1)
                (lo - pad) to (hi + pad)
            } else lo to hi
        }
    }

    val overlayComparison = remember(normalized, overlays, showMultiples, alignComparisonInteractions) {
        if (overlays.isEmpty() || normalized.size < 2 || (!showMultiples && normalized.first().close <= 0.0)) {
            null
        } else {
            val mainBase = normalized.first().close
            val mainPcts = DoubleArray(normalized.size) { i ->
                if (showMultiples) normalized[i].close else ((normalized[i].close - mainBase) / mainBase) * 100.0
            }
            var minPct = if (showMultiples) Double.POSITIVE_INFINITY else 0.0
            var maxPct = if (showMultiples) Double.NEGATIVE_INFINITY else 0.0
            for (p in mainPcts) {
                if (p < minPct) minPct = p
                if (p > maxPct) maxPct = p
            }
            val mainIsIntraday = normalized.any { it.timestampEpochSec != null }
            val prepared = overlays.mapNotNull { ov ->
                val sortedOv = ensureSortedHistoricalPoints(ov.points)
                if (sortedOv.size < 2) return@mapNotNull null
                val ovIsIntraday = sortedOv.any { it.timestampEpochSec != null }
                val useEpoch = mainIsIntraday && ovIsIntraday
                val ovKeys = LongArray(sortedOv.size) { i ->
                    if (useEpoch) stockHistoricalPointSortKey(sortedOv[i]) else sortedOv[i].date.toEpochDay()
                }
                val startTarget = if (useEpoch) {
                    stockHistoricalPointSortKey(normalized.first())
                } else {
                    normalized.first().date.toEpochDay()
                }
                val startIdx = binarySearchLatestIndexAtOrBefore(ovKeys, startTarget).coerceIn(0, sortedOv.lastIndex)
                val baseClose = sortedOv[startIdx].close
                if (!showMultiples && (!baseClose.isFinite() || baseClose <= 0.0)) return@mapNotNull null

                val pctAtMain = DoubleArray(normalized.size) { i ->
                    val target = if (useEpoch) {
                        stockHistoricalPointSortKey(normalized[i])
                    } else {
                        normalized[i].date.toEpochDay()
                    }
                    val idx = binarySearchLatestIndexAtOrBefore(ovKeys, target).coerceIn(0, sortedOv.lastIndex)
                    if (showMultiples) sortedOv[idx].close else {
                        val pct = ((sortedOv[idx].close - baseClose) / baseClose) * 100.0
                        if (pct.isFinite()) pct else 0.0
                    }
                }
                // If main series is very coarse (e.g. 2-point daily fund on Day view) while overlay is dense intraday,
                // keep the overlay's own high-res curve for smooth rendering.
                val rawPct = if (!alignComparisonInteractions && !showMultiples && normalized.size <= 3 && sortedOv.size >= 4) {
                    val ovFirst = sortedOv.first().close.takeIf { it.isFinite() && it > 0.0 } ?: baseClose
                    DoubleArray(sortedOv.size) { i ->
                        val pct = ((sortedOv[i].close - ovFirst) / ovFirst) * 100.0
                        if (pct.isFinite()) pct else 0.0
                    }
                } else {
                    null
                }
                val scanArr = rawPct ?: pctAtMain
                for (p in scanArr) {
                    if (p < minPct) minPct = p
                    if (p > maxPct) maxPct = p
                }
                PreparedChartOverlay(
                    id = ov.id,
                    label = ov.label,
                    color = ov.color,
                    pctAtMainIndex = pctAtMain,
                    rawPointsPct = rawPct,
                    baseClose = baseClose,
                )
            }
            if (prepared.isEmpty()) {
                null
            } else {
                if (showMultiples && minPct == maxPct && minPct.isFinite()) {
                    val pad = (abs(minPct) * 0.05).coerceAtLeast(0.1)
                    minPct -= pad
                    maxPct += pad
                }
                Triple(mainPcts, prepared, minPct to maxPct)
            }
        }
    }
    val hasOverlays = overlayComparison != null
    val mainPcts = overlayComparison?.first
    val preparedOverlays = overlayComparison?.second.orEmpty()

    val density = androidx.compose.ui.platform.LocalDensity.current
    val horizontalPaddingPx = with(density) { 10.dp.toPx() }
    val verticalPaddingPx = with(density) { 12.dp.toPx() }
    val markerHitRadiusPx = with(density) { 28.dp.toPx() }
    val markerOffsetPx = with(density) { 7.dp.toPx() }
    val chartLocale = LocalStockLocale.current
    val tooltipDateFormatter = remember(chartLocale) { DateTimeFormatter.ofPattern("d MMM yyyy", chartLocale) }
    val tooltipTimeFormatter = remember(chartLocale) { DateTimeFormatter.ofPattern("d MMM, HH:mm", chartLocale) }
    val baselineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }
    var highlightedIndex by remember(normalized) { mutableStateOf<Int?>(null) }
    val highlightedPoint = highlightedIndex?.let(normalized::getOrNull)

    val plottedMarkers = remember(normalized, tradeMarkers, isReturnIndex, showMultiples, preparedOverlays) {
        if (normalized.size < 2 || tradeMarkers.isEmpty()) {
            emptyList()
        } else {
            val firstDate = normalized.first().date
            val lastDate = normalized.last().date
            val visible = tradeMarkers.filter { marker ->
                (marker.seriesId == null || preparedOverlays.any { it.id == marker.seriesId }) &&
                    !marker.date.isBefore(firstDate) &&
                    !marker.date.isAfter(if (showMultiples) lastDate else lastDate.plusDays(4))
            }
            val snapped = visible.map { marker ->
                val idx = normalized.indexOfLast { !it.date.isAfter(marker.date) }
                    .let { if (it >= 0) it else 0 }
                idx to marker
            }.filter { (idx, marker) ->
                !showMultiples || (preparedOverlays.firstOrNull { it.id == marker.seriesId }
                    ?.pctAtMainIndex?.get(idx) ?: normalized[idx].close).isFinite()
            }
            val kindsAtIndex = snapped.groupBy({ it.first }, { it.second.kind })
                .mapValues { (_, kinds) -> kinds.distinct().sortedBy { it.ordinal } }
            snapped
                .groupBy { (idx, marker) ->
                    val price = marker.price.takeIf {
                        !isReturnIndex && !showMultiples && it.isFinite() && it > 0 &&
                            (marker.kind == StockChartMarkerKind.BUY || marker.kind == StockChartMarkerKind.SELL)
                    }
                    Triple(idx, marker.kind, marker.seriesId to price)
                }
                .entries
                .sortedWith(compareBy({ it.key.first }, { it.key.second.ordinal }, { it.key.third.first }, { it.key.third.second }))
                .map { (key, entries) ->
                    val (idx, kind, seriesAndPrice) = key
                    val (seriesId, price) = seriesAndPrice
                    val events = entries.map { it.second }.sortedBy { it.date }
                    val kinds = kindsAtIndex[idx].orEmpty()
                    val offsetSlots = kinds.indexOf(kind) - (kinds.size - 1) / 2f
                    PlottedTradeMarker(
                        key = "${idx}_${kind.name}_${seriesId}_$price",
                        pointIndex = idx,
                        date = events.last().date,
                        kind = kind,
                        events = events,
                        yOffsetSlots = offsetSlots,
                        tradePrice = price,
                    )
                }
        }
    }
    val tradePrices = remember(plottedMarkers) { plottedMarkers.mapNotNull { it.tradePrice } }
    val coincidentTradeOffsets = remember(plottedMarkers) {
        buildMap {
            plottedMarkers.filter { it.tradePrice != null }.groupBy { it.pointIndex to it.tradePrice }
                .values.filter { it.size > 1 }.forEach { group ->
                    group.forEachIndexed { index, marker ->
                        put(marker.key, index - (group.lastIndex / 2f))
                    }
                }
        }
    }
    val comparisonBase = normalized.firstOrNull()?.close
    val priceRangeWithTrades = (priceBounds.first..priceBounds.second).includeTradePrices(tradePrices)
    val minPrice = priceRangeWithTrades.start
    val maxPrice = priceRangeWithTrades.endInclusive
    fun markerAxisValue(marker: PlottedTradeMarker): Double? {
        val price = marker.tradePrice ?: return null
        val seriesId = marker.events.first().seriesId
        val base = if (seriesId == null) comparisonBase else preparedOverlays.firstOrNull { it.id == seriesId }?.baseClose
        return base?.let { tradePriceOnAxis(price, it) }
    }
    val pctRangeWithTrades = ((overlayComparison?.third?.first ?: 0.0)..(overlayComparison?.third?.second ?: 0.0))
        .includeTradePrices(plottedMarkers.mapNotNull(::markerAxisValue))
    val minPct = pctRangeWithTrades.start
    val maxPct = pctRangeWithTrades.endInclusive
    val visibleKinds = remember(plottedMarkers) {
        StockChartMarkerKind.entries.filter { kind -> plottedMarkers.any { it.kind == kind } }
    }
    var selectedMarkerKey by remember(normalized, plottedMarkers) { mutableStateOf<String?>(null) }
    val selectedMarker = plottedMarkers.firstOrNull { it.key == selectedMarkerKey }

    fun xForIndex(index: Int, width: Float): Float {
        if (normalized.size <= 1) return horizontalPaddingPx
        val usableWidth = (width - (horizontalPaddingPx * 2f)).coerceAtLeast(1f)
        val fraction = index.toFloat() / normalized.lastIndex.toFloat()
        return horizontalPaddingPx + (usableWidth * fraction)
    }

    fun xForMarker(marker: PlottedTradeMarker, width: Float): Float =
        xForIndex(marker.pointIndex, width) + (coincidentTradeOffsets[marker.key] ?: 0f) * markerOffsetPx * 2

    fun yForValue(value: Double, height: Float): Float {
        val usableHeight = (height - (verticalPaddingPx * 2f)).coerceAtLeast(1f)
        val priceRange = (maxPrice - minPrice).takeIf { it > 0.0 } ?: 1.0
        val yFraction = ((value - minPrice) / priceRange).toFloat().coerceIn(0f, 1f)
        return (height - verticalPaddingPx) - (usableHeight * yFraction)
    }

    fun yForPct(pct: Double, height: Float): Float {
        val usableHeight = (height - (verticalPaddingPx * 2f)).coerceAtLeast(1f)
        val pctRange = (maxPct - minPct).takeIf { it > 0.0001 } ?: 1.0
        val yFraction = ((pct - minPct) / pctRange).toFloat().coerceIn(0f, 1f)
        return (height - verticalPaddingPx) - (usableHeight * yFraction)
    }

    fun yForMainIndex(index: Int, height: Float): Float {
        return if (hasOverlays && mainPcts != null) {
            yForPct(mainPcts[index], height)
        } else {
            yForValue(normalized[index].close, height)
        }
    }

    fun yForMarker(marker: PlottedTradeMarker, height: Float): Float {
        val price = marker.tradePrice
        if (price != null) return if (hasOverlays) {
            yForPct(markerAxisValue(marker) ?: 0.0, height)
        } else yForValue(price, height)
        val series = preparedOverlays.firstOrNull { it.id == marker.events.first().seriesId }
        val value = series?.pctAtMainIndex?.get(marker.pointIndex)
        val y = if (value != null) yForPct(value, height) else yForMainIndex(marker.pointIndex, height)
        return (y + marker.yOffsetSlots * markerOffsetPx)
            .coerceIn(verticalPaddingPx, height - verticalPaddingPx)
    }

    fun indexForX(x: Float, width: Float): Int {
        if (normalized.size <= 1) return 0
        val usableWidth = (width - (horizontalPaddingPx * 2f)).coerceAtLeast(1f)
        val fraction = ((x - horizontalPaddingPx) / usableWidth).coerceIn(0f, 1f)
        return (fraction * normalized.lastIndex.toFloat()).roundToInt().coerceIn(0, normalized.lastIndex)
    }

    val targetLineColor = trendTint ?: MaterialTheme.colorScheme.primary
    val lineColor by animateColorAsState(
        targetValue = targetLineColor,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "history-chart-line-color"
    )

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = plotBackground ?: lineColor.copy(alpha = 0.08f)
                .compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        if (normalized.size < 2 || (!showMultiples && maxPrice <= 0.0)) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emptyLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val surfaceColor = MaterialTheme.colorScheme.surface
            val cachedPath = remember { Path() }
            val cachedOverlayPaths = remember { mutableListOf<Path>() }
            val pathCacheState = remember(minPrice, maxPrice, minPct, maxPct, density) { floatArrayOf(-1f, -1f) }
            var cachedPointsRef by remember { mutableStateOf<List<StockHistoricalPoint>?>(null) }
            var cachedComparisonRef by remember { mutableStateOf<Any?>(null) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(plottedMarkers, normalized, overlayComparison) {
                        if (plottedMarkers.isEmpty()) return@pointerInput
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val nearby = plottedMarkers.mapNotNull { marker ->
                                val mx = xForMarker(marker, w)
                                val my = yForMarker(marker, h)
                                val dx = tapOffset.x - mx
                                val dy = tapOffset.y - my
                                val distSq = (dx * dx) + (dy * dy)
                                if (distSq <= markerHitRadiusPx * markerHitRadiusPx) marker to distSq else null
                            }
                            val closest = nearby.minOfOrNull { it.second }
                            val overlapping = if (closest == null) emptyList() else nearby
                                .filter { (_, distance) -> kotlin.math.sqrt(distance) <= kotlin.math.sqrt(closest) + markerOffsetPx }
                                .sortedBy { it.second }.map { it.first }
                            val selected = overlapping.indexOfFirst { it.key == selectedMarkerKey }
                            selectedMarkerKey = when {
                                overlapping.isEmpty() -> null
                                overlapping.size == 1 && selected == 0 -> null
                                else -> overlapping[(selected + 1) % overlapping.size].key
                            }
                        }
                    }
                    .pointerInput(normalized) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                            selectedMarkerKey = null
                            highlightedIndex = indexForX(longPress.position.x, size.width.toFloat())

                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    released = true
                                } else {
                                    val nextIdx = indexForX(change.position.x, size.width.toFloat())
                                    if (nextIdx != highlightedIndex) {
                                        highlightedIndex = nextIdx
                                    }
                                    change.consume()
                                }
                            }

                            highlightedIndex = null
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (
                        cachedPointsRef !== normalized ||
                        cachedComparisonRef !== overlayComparison ||
                        pathCacheState[0] != size.width ||
                        pathCacheState[1] != size.height
                    ) {
                        cachedPath.reset()
                        var mainStarted = false
                        var previousY = 0f
                        for (index in normalized.indices) {
                            if (!normalized[index].close.isFinite()) {
                                mainStarted = false
                                continue
                            }
                            val x = xForIndex(index, size.width)
                            val y = yForMainIndex(index, size.height)
                            if (!mainStarted) {
                                cachedPath.moveTo(x, y)
                            } else {
                                if (showMultiples) cachedPath.lineTo(x, previousY)
                                cachedPath.lineTo(x, y)
                            }
                            mainStarted = true
                            previousY = y
                        }
                        while (cachedOverlayPaths.size < preparedOverlays.size) {
                            cachedOverlayPaths.add(Path())
                        }
                        val usableWidth = (size.width - (horizontalPaddingPx * 2f)).coerceAtLeast(1f)
                        preparedOverlays.forEachIndexed { ovIdx, ov ->
                            val ovPath = cachedOverlayPaths[ovIdx]
                            ovPath.reset()
                            val raw = ov.rawPointsPct
                            if (raw != null && raw.size >= 2) {
                                val lastIdx = raw.lastIndex.toFloat()
                                for (i in raw.indices) {
                                    val x = horizontalPaddingPx + (usableWidth * (i.toFloat() / lastIdx))
                                    val y = yForPct(raw[i], size.height)
                                    if (i == 0) ovPath.moveTo(x, y) else ovPath.lineTo(x, y)
                                }
                            } else {
                                val pcts = ov.pctAtMainIndex
                                var started = false
                                var previousOverlayY = 0f
                                for (i in pcts.indices) {
                                    if (!pcts[i].isFinite()) {
                                        started = false
                                        continue
                                    }
                                    val x = xForIndex(i, size.width)
                                    val y = yForPct(pcts[i], size.height)
                                    if (!started) ovPath.moveTo(x, y) else {
                                        if (showMultiples) ovPath.lineTo(x, previousOverlayY)
                                        ovPath.lineTo(x, y)
                                    }
                                    started = true
                                    previousOverlayY = y
                                }
                            }
                        }
                        pathCacheState[0] = size.width
                        pathCacheState[1] = size.height
                        cachedPointsRef = normalized
                        cachedComparisonRef = overlayComparison
                    }
                    if (!showMultiples && (hasOverlays || isIntradaySeries) && normalized.isNotEmpty()) {
                        val baselineY = if (hasOverlays) {
                            yForPct(0.0, size.height)
                        } else {
                            yForValue(normalized.first().close, size.height)
                        }
                        drawLine(
                            color = baselineColor,
                            start = Offset(horizontalPaddingPx, baselineY),
                            end = Offset(size.width - horizontalPaddingPx, baselineY),
                            strokeWidth = 2f,
                            pathEffect = dashEffect
                        )
                    }
                    if (hasOverlays) {
                        val overlayStroke = Stroke(
                            width = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                        val endDotRadius = 3.5.dp.toPx()
                        val endX = xForIndex(normalized.lastIndex, size.width)
                        preparedOverlays.forEachIndexed { ovIdx, ov ->
                            drawPath(
                                path = cachedOverlayPaths[ovIdx],
                                color = ov.color,
                                style = overlayStroke
                            )
                            val endPct = ov.rawPointsPct?.lastOrNull() ?: ov.pctAtMainIndex.lastOrNull()
                            if (endPct?.isFinite() == true && highlightedPoint == null) {
                                drawCircle(
                                    color = ov.color,
                                    radius = endDotRadius,
                                    center = Offset(endX, yForPct(endPct, size.height))
                                )
                            }
                        }
                    }
                    drawPath(
                        path = cachedPath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.1.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    )
                    if ((hasOverlays || showMultiples) && normalized.last().close.isFinite() && highlightedPoint == null) {
                        val endX = xForIndex(normalized.lastIndex, size.width)
                        val endY = yForMainIndex(normalized.lastIndex, size.height)
                        drawCircle(
                            color = lineColor,
                            radius = 3.8.dp.toPx(),
                            center = Offset(endX, endY)
                        )
                    }
                    if (plottedMarkers.isNotEmpty()) {
                        val haloRadius = 11.dp.toPx()
                        val outerRingRadius = 6.0.dp.toPx()
                        val fillRadius = 4.5.dp.toPx()
                        val innerDotRadius = 1.5.dp.toPx()
                        for (marker in plottedMarkers) {
                            val mx = xForMarker(marker, size.width)
                            val my = yForMarker(marker, size.height)
                            val markerColor = stockChartMarkerColor(marker.kind)
                            val isSelected = marker.key == selectedMarkerKey
                            if (isSelected) {
                                drawLine(
                                    color = markerColor.copy(alpha = 0.35f),
                                    start = Offset(mx, verticalPaddingPx),
                                    end = Offset(mx, size.height - verticalPaddingPx),
                                    strokeWidth = 2f
                                )
                                drawCircle(
                                    color = markerColor.copy(alpha = 0.24f),
                                    radius = haloRadius,
                                    center = Offset(mx, my)
                                )
                            }
                            drawCircle(
                                color = surfaceColor,
                                radius = if (isSelected) outerRingRadius * 1.18f else outerRingRadius,
                                center = Offset(mx, my)
                            )
                            drawCircle(
                                color = markerColor,
                                radius = if (isSelected) fillRadius * 1.18f else fillRadius,
                                center = Offset(mx, my)
                            )
                            drawCircle(
                                color = surfaceColor,
                                radius = innerDotRadius,
                                center = Offset(mx, my)
                            )
                        }
                    }
                    highlightedPoint?.let {
                        val selectedIndex = highlightedIndex ?: 0
                        val x = xForIndex(selectedIndex, size.width)
                        val y = yForMainIndex(selectedIndex, size.height)
                        drawLine(
                            color = lineColor.copy(alpha = 0.28f),
                            start = Offset(x, verticalPaddingPx),
                            end = Offset(x, size.height - verticalPaddingPx),
                            strokeWidth = 2f
                        )
                        if (hasOverlays) {
                            for (ov in preparedOverlays) {
                                if (!ov.pctAtMainIndex[selectedIndex].isFinite()) continue
                                val ovY = yForPct(ov.pctAtMainIndex[selectedIndex], size.height)
                                drawCircle(
                                    color = ov.color,
                                    radius = 7f,
                                    center = Offset(x, ovY)
                                )
                                drawCircle(
                                    color = surfaceColor,
                                    radius = 3.2f,
                                    center = Offset(x, ovY)
                                )
                            }
                        }
                        if (normalized[selectedIndex].close.isFinite()) {
                            drawCircle(color = lineColor, radius = 8f, center = Offset(x, y))
                            drawCircle(color = surfaceColor, radius = 4f, center = Offset(x, y))
                        }
                    }
                }
                if (visibleKinds.isNotEmpty() && highlightedPoint == null && selectedMarker == null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleKinds.forEach { kind ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(stockChartMarkerColor(kind))
                                )
                                Text(
                                    text = kind.localizedLegendLabel(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
                highlightedPoint?.let { point ->
                    val selectedIndex = highlightedIndex ?: 0
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = StockShapes.Control,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val pointDateLabel = point.timestampEpochSec?.let { epoch ->
                                java.time.Instant.ofEpochSecond(epoch)
                                    .atZone(java.time.ZoneId.systemDefault())
                                    .format(tooltipTimeFormatter)
                            } ?: point.date.format(tooltipDateFormatter)
                            Text(
                                text = pointDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val scrubMainPct = normalized.firstOrNull()?.close?.takeIf { it.isFinite() && it > 0.0 }?.let { base ->
                                ((point.close - base) / base) * 100.0
                            }
                            if (hasOverlays && mainPcts != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(lineColor)
                                    )
                                    val mainText = if (isReturnIndex) {
                                        val prefix = primarySeriesLabel?.takeIf { it.isNotBlank() }?.let { "$it  " }.orEmpty()
                                        "$prefix${formatStockPercentValue(mainPcts[selectedIndex])}"
                                    } else {
                                        val prefix = primarySeriesLabel?.takeIf { it.isNotBlank() }?.let { "$it  " }.orEmpty()
                                        if (showMultiples) "$prefix${formatChartValue(point.close)}"
                                        else "$prefix${formatChartValue(point.close)} (${formatStockPercentValue(mainPcts[selectedIndex])})"
                                    }
                                    Text(
                                        text = mainText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                preparedOverlays.forEach { ov ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(ov.color)
                                        )
                                        Text(
                                            text = "${ov.label}  ${if (showMultiples) formatChartValue(ov.pctAtMainIndex[selectedIndex]) else formatStockPercentValue(ov.pctAtMainIndex[selectedIndex])}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            } else if (isReturnIndex) {
                                val pctColor = when {
                                    scrubMainPct == null -> MaterialTheme.colorScheme.onSurface
                                    scrubMainPct >= 0.0 -> READ_STATE_COLOR
                                    else -> UNREAD_STATE_COLOR
                                }
                                Text(
                                    text = formatStockPercentValue(scrubMainPct),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pctColor
                                )
                            } else {
                                Text(
                                    text = formatChartValue(point.close),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                if (highlightedPoint == null && selectedMarker != null) {
                    val badgeColor = stockChartMarkerColor(selectedMarker.kind)
                    val onRightHalf = normalized.size > 1 && selectedMarker.pointIndex > normalized.lastIndex / 2
                    val sharesUnit = stockText("sh", "st")
                    Card(
                        modifier = Modifier
                            .align(if (onRightHalf) Alignment.TopStart else Alignment.TopEnd)
                            .padding(8.dp)
                            .clickable { selectedMarkerKey = null },
                        shape = StockShapes.Control,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                                Text(
                                    text = listOfNotNull(
                                        selectedMarker.events.first().seriesId?.let { id -> overlays.firstOrNull { it.id == id }?.label }
                                            ?: primarySeriesLabel,
                                        selectedMarker.kind.localizedBadge()
                                    ).joinToString(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                                Text(
                                    text = selectedMarker.date.format(tooltipDateFormatter),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            selectedMarker.events.take(4).forEach { ev ->
                                val currency = if (ev.seriesId != null) ev.seriesCurrency else currency
                                when (selectedMarker.kind) {
                                    StockChartMarkerKind.BUY -> {
                                        Text(
                                            text = "${formatStockShares(ev.shares)} $sharesUnit @ ${formatStockMoney(ev.price, currency)} · ${formatStockMoney(ev.totalAmount, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    StockChartMarkerKind.SELL -> {
                                        Text(
                                            text = "${formatStockShares(ev.shares)} $sharesUnit @ ${formatStockMoney(ev.price, currency)} · ${formatStockMoney(ev.totalAmount, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        ev.realizedGain?.let { gain ->
                                            Text(
                                                text = "${stockText("Realized", "Realiserat")} ${formatStockSignedMoney(gain, currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (gain >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                                            )
                                        }
                                    }
                                    StockChartMarkerKind.DIVIDEND -> {
                                        Text(
                                            text = "${formatStockMoney(ev.price, currency)} ${stockText("/ share", "/ aktie")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (ev.shares > 0.0 && ev.totalAmount > 0.0) {
                                            Text(
                                                text = "${formatStockShares(ev.shares)} $sharesUnit · ${stockText("Payout", "Utbetalning")} ${formatStockMoney(ev.totalAmount, currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = DIVIDEND_MARKER_COLOR
                                            )
                                        }
                                    }
                                    StockChartMarkerKind.EARNINGS -> {
                                        ev.fiscalQuarter?.let { qtr ->
                                            Text(
                                                text = "${stockText("Quarter ended", "Kvartal slut")} $qtr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val estSuffix = stockText("est", "est.")
                                        val epsLine = buildString {
                                            ev.epsActual?.let { append("EPS ${formatStockMoney(it, currency)}") }
                                            ev.epsEstimate?.let { est ->
                                                if (isNotEmpty()) append(" vs ")
                                                append("${formatStockMoney(est, currency)} $estSuffix")
                                            }
                                        }.ifBlank { stockText("Earnings report", "Delårsrapport") }
                                        Text(
                                            text = epsLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        ev.surprisePercent?.let { surprise ->
                                            val beat = surprise >= 0.0
                                            Text(
                                                text = "${if (beat) stockText("Beat", "Över estimat") else stockText("Miss", "Under estimat")} ${formatStockPercentValue(surprise)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (beat) READ_STATE_COLOR else UNREAD_STATE_COLOR
                                            )
                                        }
                                    }
                                }
                            }
                            if (selectedMarker.events.size > 4) {
                                Text(
                                    text = stockText(
                                        "+${selectedMarker.events.size - 4} more event(s)",
                                        "+${selectedMarker.events.size - 4} fler händelser"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
internal fun StockChartRangeSelector(
    currentRange: StockChartRange,
    onSelect: (StockChartRange) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(StockChartRange.entries, key = { it.name }) { range ->
            EntrySortChip(
                label = range.label,
                selected = currentRange == range,
                activeDirection = null,
                onClick = { onSelect(range) },
                onPressStart = {},
                runOnPressWhen = { false }
            )
        }
    }
}

