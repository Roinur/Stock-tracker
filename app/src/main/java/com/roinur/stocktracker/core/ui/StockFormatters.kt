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


internal data class StockBackupRestorePreview(
    val holdings: Int,
    val transactions: Int,
    val images: Int,
    val willReplaceHoldings: Boolean
)
internal const val STOCK_COLLECTION_SHOW_ALL = "__show_all__"
internal const val STOCK_COLLECTION_PORTFOLIO = "Portfolio"
internal const val STOCK_COLLECTION_WATCHLIST = "Watchlist"
internal const val STOCK_COLLECTION_FUNDS = "Funds"
internal const val STOCK_COLLECTION_CASH = "Cash"

internal const val INCOGNITO_OVERLAY_ALPHA = 0.82f

internal val READ_STATE_COLOR = Color(0xFF22C55E)
internal val UNREAD_STATE_COLOR = Color(0xFFEF4444)

internal val UTC_TIMESTAMP_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class EntrySortField {
    CODE,
    TITLE,
    PAGES,
    UPLOAD,
    ADDED,
    READ,
    RATING
}


enum class StockDisplayCurrency(val label: String, val currencyCode: String?) {
    AUTO("Auto", null),
    USD("USD", "USD"),
    SEK("SEK", "SEK"),
    EUR("EUR", "EUR"),
    GBP("GBP", "GBP"),
    JPY("JPY", "JPY"),
}

enum class StockTransactionLayoutMode(val label: String) {
    CARDS("Cards"),
    TABLE("Table"),
}

enum class StockTagBreakdownMode(val label: String) {
    SECTOR_INDUSTRY("Sectors / Industries"),
}

enum class StockChartRange(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All"),
}

internal object StockUiPreferencesState {
    var displayCurrency by mutableStateOf(StockDisplayCurrency.AUTO)
    var transactionCurrency by mutableStateOf(StockDisplayCurrency.AUTO)
    var transactionLayoutMode by mutableStateOf(StockTransactionLayoutMode.CARDS)
    var tagBreakdownMode by mutableStateOf(StockTagBreakdownMode.SECTOR_INDUSTRY)
    var chartRange by mutableStateOf(StockChartRange.MONTH)
    var exchangeRates by mutableStateOf<Map<String, Double>>(emptyMap())
    var historicalExchangeRates by mutableStateOf<Map<String, List<StockHistoricalPoint>>>(emptyMap())
    var transactionsByHoldingId by mutableStateOf<Map<Int, List<StockTransaction>>>(emptyMap())
    val computationCache: StockPortfolioComputationCache = StockPortfolioComputationCache()
}

data class PendingYahooCsvImportPrompt(
    val rowCount: Int,
    val symbolCount: Int,
    val suggestedCurrency: String?,
)

data class StockCollectionPromptState(
    val code: Int,
    val currentCollection: String,
)


enum class SortDirection {
    ASC,
    DESC
}


data class GalleryTag(val name: String, val type: String)


data class EntryRow(
    val code: Int,
    val title: String,
    val numPages: Int,
    val uploadDate: String,
    val addedAt: String,
    val rating: Int,
    val isRead: Boolean,
    val pinned: Boolean,
    val fetchedAt: String,
    val sourceUrl: String,
    val thumbnailUrl: String,
    val tags: String
)

data class TagCountRow(
    val id: Long,
    val name: String,
    val type: String,
    val count: Int,
    val portfolioShare: Double = 0.0,
)


data class EntryDetail(
    val code: Int,
    val title: String,
    val subtitle: String,
    val sourceUrl: String,
    val mediaId: Long,
    val coverExt: String,
    val numPages: Int,
    val uploadDate: String,
    val rating: Int,
    val isRead: Boolean,
    val readAt: String,
    val fetchedAt: String,
    val addedAt: String,
    val thumbnailUrl: String,
    val tagsByType: Map<String, List<String>>
)


data class SeriesEntryPreview(
    val code: Int,
    val title: String,
    val sequence: Int?,
    val score: Float
)


data class SeriesNeighbors(
    val previous: SeriesEntryPreview? = null,
    val next: SeriesEntryPreview? = null
)


data class SavedStats(
    val entries: Int,
    val artists: Int,
    val groups: Int,
    val readEntries: Int
)


data class PinTogglePromptState(
    val code: Int,
    val targetPinned: Boolean
)


data class BatchProgressState(
    val total: Int,
    val processed: Int,
    val saved: Int,
    val notFound: Int,
    val failed: Int,
    val currentCode: Int?
)


data class BackupProgressState(
    val label: String,
    val processed: Int,
    val total: Int,
    val written: Int,
    val reused: Int,
    val failed: Int
)


data class ThumbnailPreviewState(
    val code: Int,
    val thumbnailUrl: String,
    val contentDescription: String
)


internal fun stockTransactionTypeLabel(type: StockTransactionType): String {
    return when (type) {
        StockTransactionType.BUY -> "Buy"
        StockTransactionType.SELL -> "Sell"
        StockTransactionType.DIVIDEND -> "Dividend"
    }
}

internal fun stockTransactionTotalAmount(transaction: StockTransaction): Double {
    return when (transaction.type) {
        StockTransactionType.BUY -> (transaction.shares * transaction.price) + transaction.fees
        StockTransactionType.SELL -> (transaction.shares * transaction.price) - transaction.fees
        StockTransactionType.DIVIDEND -> transaction.shares * transaction.price
    }
}

internal fun stockHistoricalPointSortKey(point: StockHistoricalPoint): Long {
    return point.timestampEpochSec ?: point.date.atStartOfDay(java.time.ZoneOffset.UTC).toEpochSecond()
}

internal fun ensureSortedHistoricalPoints(points: List<StockHistoricalPoint>): List<StockHistoricalPoint> {
    if (points.size <= 1) return points
    var prev = stockHistoricalPointSortKey(points[0])
    for (i in 1 until points.size) {
        val cur = stockHistoricalPointSortKey(points[i])
        if (cur < prev) {
            return points.sortedBy(::stockHistoricalPointSortKey)
        }
        prev = cur
    }
    return points
}

internal fun stockHistoryPointsForRange(
    points: List<StockHistoricalPoint>,
    range: StockChartRange,
    anchorDate: LocalDate? = null,
): List<StockHistoricalPoint> {
    return ensureSortedHistoricalPoints(points).chartWindow(range, anchorDate) { it.date }
}

internal fun stockHistoryTrend(points: List<StockHistoricalPoint>): Double? {
    val normalized = ensureSortedHistoricalPoints(points)
    if (normalized.size < 2) return null
    return normalized.last().close - normalized.first().close
}

internal fun stockHistoryPercentChange(points: List<StockHistoricalPoint>): Double? {
    val normalized = ensureSortedHistoricalPoints(points)
    if (normalized.size < 2) return null
    val first = normalized.first().close
    val last = normalized.last().close
    if (!first.isFinite() || first <= 0.0 || !last.isFinite()) return null
    return ((last - first) / first) * 100.0
}

internal fun formatStockPercentValue(value: Double?): String {
    if (value == null || !value.isFinite()) return "-"
    val sign = if (value > 0.0) "+" else ""
    return "$sign${"%.2f".format(Locale.US, value)}%"
}


internal fun formatStockShares(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = "%.2f".format(Locale.US, value)
    return rounded.trimEnd('0').trimEnd('.')
}

internal fun resolveDisplayedStockMoney(value: Double, currency: String?): Pair<Double, String?> {
    val converted = StockCurrencyConverter(StockUiPreferencesState.exchangeRates).convert(
        amount = value,
        fromCurrency = currency,
        targetCurrency = StockUiPreferencesState.displayCurrency.currencyCode,
    )
    return converted.amount to converted.currency
}

internal fun formatStockMoney(value: Double, currency: String?): String {
    if (!value.isFinite()) return "-"
    val (displayValue, displayCurrency) = resolveDisplayedStockMoney(value, currency)
    return formatStockMoneyInCurrency(displayValue, displayCurrency)
}

internal fun formatStockQuoteMoney(value: Double, currency: String?, native: Boolean): String =
    if (native && !currency.isNullOrBlank()) formatStockMoneyInCurrency(value, currency) else formatStockMoney(value, currency)

private fun formatStockMoneyInCurrency(value: Double, currency: String?): String {
    if (!value.isFinite()) return "-"
    val prefix = when (val code = currency?.trim()?.uppercase(Locale.US)) {
        "USD" -> "$"
        "SEK" -> "kr "
        "EUR" -> "EUR "
        "GBP" -> "GBP "
        "JPY" -> "JPY "
        null, "" -> "$"
        else -> "$code "
    }
    return prefix + "%.2f".format(Locale.US, value)
}

internal fun formatStockSignedMoney(value: Double, currency: String?): String {
    if (!value.isFinite()) return "-"
    val sign = when {
        value > 0.0 -> "+"
        value < 0.0 -> "-"
        else -> ""
    }
    return sign + formatStockMoney(kotlin.math.abs(value), currency)
}

internal fun stockStatusLabel(collectionName: String): String {
    val normalized = collectionName.trim()
    return when {
        normalized.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) -> STOCK_COLLECTION_WATCHLIST
        normalized.equals(STOCK_COLLECTION_PORTFOLIO, ignoreCase = true) -> STOCK_COLLECTION_PORTFOLIO
        normalized.isBlank() -> STOCK_COLLECTION_WATCHLIST
        else -> normalized
    }
}

internal fun stockStatusColor(collectionName: String): Color {
    return if (collectionName.trim().equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true)) {
        UNREAD_STATE_COLOR
    } else {
        READ_STATE_COLOR
    }
}

private fun stockRowSecondaryText(payload: StockRowPayload?): String {
    if (payload == null) return "-"
    return listOfNotNull(payload.sector, payload.industry, payload.country, payload.exchange)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" • ")
        .ifBlank { "-" }
}

internal fun utcNowString(): String {
    return LocalDateTime.now(ZoneOffset.UTC).format(UTC_TIMESTAMP_FORMAT)
}

internal fun formatStoredUtcTimestampForDisplay(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return "-"
    val parsed = runCatching { LocalDateTime.parse(value, UTC_TIMESTAMP_FORMAT) }.getOrNull()
        ?: return value
    return parsed
        .atZone(ZoneOffset.UTC)
        .withZoneSameInstant(ZoneId.systemDefault())
        .toLocalDateTime()
        .format(UTC_TIMESTAMP_FORMAT)
}

private fun formatStoredUtcDateForDisplay(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return "-"
    val parsed = runCatching { LocalDateTime.parse(value, UTC_TIMESTAMP_FORMAT) }.getOrNull()
        ?: return value.take(10)
    return parsed
        .atZone(ZoneOffset.UTC)
        .withZoneSameInstant(ZoneId.systemDefault())
        .toLocalDate()
        .toString()
}

internal fun csvEscape(value: Any?): String {
    val raw = value?.toString().orEmpty()
    val escaped = raw.replace("\"", "\"\"")
    return "\"$escaped\""
}


internal fun decodeStrict(bytes: ByteArray, charset: java.nio.charset.Charset): String? {
    return try {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }
}

