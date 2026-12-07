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


internal fun stockEntryPerformanceContainerColor(base: Color, relativeScore: Double?): Color {
    if (relativeScore == null || !relativeScore.isFinite()) return base
    val clamped = relativeScore.coerceIn(-1.0, 1.0)
    if (kotlin.math.abs(clamped) < 0.001) return base
    val tint = if (clamped >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
    val alpha = (0.05f + (0.17f * kotlin.math.abs(clamped).toFloat())).coerceIn(0.05f, 0.22f)
    return tint.copy(alpha = alpha).compositeOver(base)
}

private fun stockAllocationPalette(): List<Color> = listOf(
    Color(0xFF8FB4FF),
    Color(0xFF7ED4C7),
    Color(0xFFF5B971),
    Color(0xFFE792B8),
    Color(0xFFA7D96A),
    Color(0xFFC4A5FF),
    Color(0xFFFF9E7A),
    Color(0xFF83C9F4),
    Color(0xFFFFD166),
    Color(0xFF06D6A0),
    Color(0xFFEF476F),
    Color(0xFF118AB2),
    Color(0xFFF78C6B),
    Color(0xFF90BE6D),
    Color(0xFF577590),
    Color(0xFFF94144),
)

private fun stockAllocationColorForKey(key: String): Color {
    val palette = stockAllocationPalette()
    val safeHash = key.trim().lowercase(Locale.US).hashCode() and Int.MAX_VALUE
    val safeIndex = ((safeHash * 7L) % palette.size.toLong()).toInt()
    return palette[safeIndex]
}

internal fun stockAllocationColorForSymbol(symbol: String): Color {
    return stockAllocationColorForKey(StockRepository.displayTicker(symbol))
}

internal fun stockAllocationColorMap(positions: List<StockPositionSummary>): Map<Int, Color> {
    val palette = stockAllocationPalette()
    if (positions.isEmpty()) return emptyMap()
    return positions.mapIndexed { index, position ->
        position.holding.id to palette[(index * 5) % palette.size]
    }.toMap()
}

internal fun evaluateStockPortfolioValuation(positions: List<StockPositionSummary>): StockPortfolioValuation {
    return StockPortfolioValuationEngine.evaluatePortfolio(
        positions = positions,
        preferredCurrency = StockUiPreferencesState.displayCurrency.currencyCode,
        converter = StockCurrencyConverter(
            rawExchangeRates = StockUiPreferencesState.exchangeRates,
            rawHistoricalRates = StockUiPreferencesState.historicalExchangeRates,
        ),
        isCashPosition = { isCashSymbol(it.holding.symbol) },
        transactionsByHoldingId = StockUiPreferencesState.transactionsByHoldingId,
        defaultSettlementCurrency = StockUiPreferencesState.transactionCurrency.currencyCode,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StockAllocationBar(
    positions: List<StockPositionSummary>,
    valuation: StockPortfolioValuation,
    selectedHoldingId: Int?,
    onSelectHolding: (Int) -> Unit,
    onOpenAllocation: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalValue = positions.sumOf { valuation.allocationValue(it.holding.id) }.coerceAtLeast(0.0)
    if (positions.isEmpty() || totalValue <= 0.0) return
    val colorMap = remember(positions) { stockAllocationColorMap(positions) }
    fun selectAtFraction(fraction: Float) {
        val normalized = fraction.coerceIn(0f, 0.9999f)
        var cumulative = 0.0
        positions.forEach { position ->
            val share = (valuation.allocationValue(position.holding.id) / totalValue).coerceAtLeast(0.0)
            cumulative += share
            if (normalized <= cumulative.toFloat()) {
                onSelectHolding(position.holding.id)
                return
            }
        }
        positions.lastOrNull()?.let { onSelectHolding(it.holding.id) }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .pointerInput(positions, totalValue) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    selectAtFraction(down.position.x / width)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        pressed.forEach { change ->
                            selectAtFraction(change.position.x / width)
                        }
                    }
                }
            }
    ) {
        positions.forEach { position ->
            val share = (valuation.allocationValue(position.holding.id) / totalValue).coerceAtLeast(0.01)
            val selected = selectedHoldingId == position.holding.id
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(share.toFloat())
                    .clip(RoundedCornerShape(if (selected) 14.dp else 999.dp))
                    .combinedClickable(
                        onClick = { onSelectHolding(position.holding.id) },
                        onLongClick = { onOpenAllocation(position.holding.id) }
                    )
                    .background(colorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol))
                    .border(
                        width = if (selected) 2.dp else 0.dp,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        shape = RoundedCornerShape(if (selected) 14.dp else 999.dp)
                    )
            )
        }
    }
}

@Composable
internal fun StockAllocationPill(
    position: StockPositionSummary,
    valuation: StockPortfolioValuation,
    totalValue: Double,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    val holding = position.holding
    val label = stockIdentifierValue(
        holding.symbol,
        position.snapshot?.displaySymbol ?: StockRepository.displayTicker(holding.symbol),
        holding.companyName,
        holding.sourceName
    )
    val percentage = if (totalValue > 0.0) (valuation.allocationValue(holding.id) / totalValue) * 100.0 else 0.0
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        leadingIcon = { Box(Modifier.size(8.dp).background(color, CircleShape)) },
        label = {
            Text(
                text = "$label ${"%.1f".format(Locale.US, percentage)}%",
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    )
}

@Composable
internal fun StockAllocationLegendRow(
    position: StockPositionSummary,
    valuation: StockPortfolioValuation,
    totalValue: Double,
    selected: Boolean,
    color: Color = stockAllocationColorForSymbol(position.holding.symbol),
    onClick: () -> Unit,
) {
    val label = stockIdentifierValue(
        symbol = position.holding.symbol,
        displaySymbol = position.snapshot?.displaySymbol ?: StockRepository.displayTicker(position.holding.symbol),
        companyName = position.holding.companyName,
        sourceName = position.holding.sourceName
    )
    val allocationValue = valuation.allocationValue(position.holding.id)
    val allocationPercent = if (totalValue > 0.0) {
        (allocationValue / totalValue) * 100.0
    } else {
        0.0
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                } else {
                    Color.Transparent
                }
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${"%.1f".format(Locale.US, allocationPercent)}%",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatStockMoney(allocationValue, valuation.targetCurrency),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun StockAllocationDonutChart(
    positions: List<StockPositionSummary>,
    valuation: StockPortfolioValuation,
    selectedHoldingId: Int?,
    onSelectHolding: ((Int) -> Unit)? = null,
    onInteractionChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val slices = remember(positions, valuation) {
        allocationSlices(positions.map { it.holding.id to valuation.allocationValue(it.holding.id) })
    }
    val totalValue = remember(positions, valuation) {
        positions.sumOf { valuation.allocationValue(it.holding.id).takeIf { v -> v.isFinite() && v > 0.0 } ?: 0.0 }
    }
    if (slices.isEmpty() || totalValue <= 0.0) return

    val localView = LocalView.current
    var chartTouchSize by remember(slices) { mutableStateOf(IntSize.Zero) }
    val colorMap = remember(positions) { stockAllocationColorMap(positions) }
    val positionsById = remember(positions) { positions.associateBy { it.holding.id } }
    val selectedPosition = positionsById[selectedHoldingId]
        ?: positionsById[slices.first().id]
        ?: positions.first()
    val selectedColor = colorMap[selectedPosition.holding.id]
        ?: stockAllocationColorForSymbol(selectedPosition.holding.symbol)
    val centerLabel = stockIdentifierValue(
        symbol = selectedPosition.holding.symbol,
        displaySymbol = selectedPosition.snapshot?.displaySymbol ?: StockRepository.displayTicker(selectedPosition.holding.symbol),
        companyName = selectedPosition.holding.companyName,
        sourceName = selectedPosition.holding.sourceName
    )
    val selectedAllocationValue = valuation.allocationValue(selectedPosition.holding.id)
    val centerPercent = (selectedAllocationValue / totalValue) * 100.0
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val separatorColor = MaterialTheme.colorScheme.background

    fun selectAt(offset: Offset, size: androidx.compose.ui.geometry.Size) {
        val selector = onSelectHolding ?: return
        if (size.minDimension <= 0f) return
        val center = Offset(size.width / 2f, size.height / 2f)
        val dx = offset.x - center.x
        val dy = offset.y - center.y
        val distance = kotlin.math.sqrt((dx * dx) + (dy * dy))
        val strokeWidth = size.minDimension * 0.14f
        val outerRadius = size.minDimension / 2f
        val innerRadius = outerRadius - strokeWidth
        val relaxedOuterRadius = outerRadius + (strokeWidth * 0.35f)
        val relaxedInnerRadius = (innerRadius - (strokeWidth * 1.25f)).coerceAtLeast(0f)
        if (distance > relaxedOuterRadius || distance < relaxedInnerRadius) return
        val rawAngle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble()))
        val normalizedAngle = ((rawAngle + 450.0) % 360.0 + 360.0) % 360.0
        val fraction = (normalizedAngle / 360.0).coerceIn(0.0, 0.999999)
        slices.holdingAt(fraction)?.let(selector)
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                chartTouchSize = coordinates.size
            }
            .pointerInteropFilter { event ->
                val pointerSize = androidx.compose.ui.geometry.Size(
                    chartTouchSize.width.toFloat().coerceAtLeast(1f),
                    chartTouchSize.height.toFloat().coerceAtLeast(1f)
                )
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        localView.parent?.requestDisallowInterceptTouchEvent(true)
                        onInteractionChange?.invoke(true)
                        selectAt(Offset(event.x, event.y), pointerSize)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        localView.parent?.requestDisallowInterceptTouchEvent(true)
                        selectAt(Offset(event.x, event.y), pointerSize)
                        true
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        onInteractionChange?.invoke(false)
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val orderedSlices = remember(slices, selectedPosition.holding.id) {
            slices.sortedBy { it.id == selectedPosition.holding.id }
        }
        val separatorAngles = remember(slices) {
            slices.map { slice ->
                val rad = Math.toRadians(-90.0 + slice.start * 360.0)
                kotlin.math.cos(rad).toFloat() to kotlin.math.sin(rad).toFloat()
            }
        }
        val animatedSelectedColor by animateColorAsState(
            targetValue = selectedColor,
            animationSpec = tween(durationMillis = 180),
            label = "donut-selected-color"
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseStroke = size.minDimension * 0.125f
            val activeStroke = baseStroke * 1.32f
            val diameter = size.minDimension - activeStroke - 4.dp.toPx()
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f
            )
            val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = baseStroke, cap = StrokeCap.Butt)
            )

            orderedSlices.forEach { slice ->
                val position = positionsById[slice.id] ?: return@forEach
                val startAngle = -90f + (slice.start * 360.0).toFloat()
                val sweepAngle = ((slice.end - slice.start) * 360.0).toFloat()
                if (sweepAngle <= 0f) return@forEach
                val isSelected = slice.id == selectedPosition.holding.id
                val sliceColor = colorMap[position.holding.id]
                    ?: stockAllocationColorForSymbol(position.holding.symbol)
                drawArc(
                    color = sliceColor.copy(alpha = if (isSelected) 1f else 0.62f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = if (isSelected) activeStroke else baseStroke,
                        cap = StrokeCap.Butt
                    )
                )
            }

            if (separatorAngles.size > 1) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val rInner = (diameter / 2f) - (activeStroke / 2f) - 1.dp.toPx()
                val rOuter = (diameter / 2f) + (activeStroke / 2f) + 1.dp.toPx()
                separatorAngles.forEach { (cosA, sinA) ->
                    drawLine(
                        color = separatorColor,
                        start = Offset(center.x + rInner * cosA, center.y + rInner * sinA),
                        end = Offset(center.x + rOuter * cosA, center.y + rOuter * sinA),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }

        AnimatedContent(
            targetState = Triple(centerPercent, centerLabel, selectedAllocationValue),
            transitionSpec = {
                fadeIn(tween(140, easing = FastOutSlowInEasing))
                    .togetherWith(fadeOut(tween(80, easing = FastOutLinearInEasing)))
            },
            label = "donut-center-readout",
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .padding(horizontal = 4.dp)
        ) { (pctValue, labelText, allocValue) ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${"%.1f".format(Locale.US, pctValue)}%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(animatedSelectedColor)
                    )
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatStockMoney(allocValue, valuation.targetCurrency),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
@Composable
internal fun StockTagAllocationMiniChart(
    labelKey: String,
    shareFraction: Double,
    modifier: Modifier = Modifier,
) {
    val activeFraction = shareFraction.coerceIn(0.0, 1.0).toFloat()
    val color = stockAllocationColorForKey(labelKey)
    val backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f
        )
        drawArc(
            color = backgroundColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = androidx.compose.ui.geometry.Size(diameter, diameter),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = (360f * activeFraction).coerceAtLeast(if (activeFraction > 0f) 8f else 0f),
            useCenter = false,
            topLeft = topLeft,
            size = androidx.compose.ui.geometry.Size(diameter, diameter),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
    }
}

@Composable
internal fun <T> StockChoiceDropdownField(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(label, selectedLabel, options) { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier
                .fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
        if (expanded) {
            AnimatedOverlayCard(
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.72f)
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        ImmediateActionText(
                            label = "Close",
                            onAction = { expanded = false },
                            textStyle = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "Current: $selectedLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    options.forEach { (value, optionLabel) ->
                        Button(
                            onClick = {
                                expanded = false
                                onSelect(value)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (optionLabel == selectedLabel) {
                                    "$optionLabel (Current)"
                                } else {
                                    optionLabel
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockTransactionHistoryList(
    computedTransactions: List<StockTransactionComputed>,
    currency: String?,
    incognitoModeEnabled: Boolean,
    layoutMode: StockTransactionLayoutMode,
    onTransactionClick: ((StockTransaction) -> Unit)? = null,
) {
    if (computedTransactions.isEmpty()) return
    if (layoutMode == StockTransactionLayoutMode.TABLE) {
        StockTransactionTable(
            computedTransactions = computedTransactions,
            currency = currency,
            incognitoModeEnabled = incognitoModeEnabled,
            onTransactionClick = onTransactionClick,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (computed in computedTransactions) {
                val editable = computed.transaction.type != StockTransactionType.DIVIDEND && onTransactionClick != null
                val cardInteraction = remember { MutableInteractionSource() }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(
                            enabled = editable && !incognitoModeEnabled,
                            interactionSource = cardInteraction,
                            indication = rememberRipple(bounded = true)
                        ) {
                            onTransactionClick?.invoke(computed.transaction)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${computed.transaction.date} • ${stockTransactionTypeLabel(computed.transaction.type)}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (computed.transaction.type == StockTransactionType.DIVIDEND) {
                                "Eligible shares: ${formatStockShares(computed.transaction.shares)} • Dividend / Share: ${formatStockMoney(computed.transaction.price, currency)}"
                            } else {
                                "Shares: ${formatStockShares(computed.transaction.shares)} • Price: ${formatStockMoney(computed.transaction.price, currency)}"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Total: ${formatStockMoney(stockTransactionTotalAmount(computed.transaction), currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (computed.transaction.type == StockTransactionType.DIVIDEND) {
                            Text(
                                text = "Auto-added from dividend history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        computed.realizedGain?.let { gain ->
                            Text(
                                text = "Realized: ${formatStockSignedMoney(gain, currency)}" +
                                    (computed.realizedGainPercent?.let { " (${String.format(Locale.US, "%.2f", it)}%)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gain >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockTransactionTable(
    computedTransactions: List<StockTransactionComputed>,
    currency: String?,
    incognitoModeEnabled: Boolean,
    onTransactionClick: ((StockTransaction) -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StockTableHeaderCell("Date", 104.dp)
            StockTableHeaderCell("Type", 78.dp)
            StockTableHeaderCell("Shares", 72.dp)
            StockTableHeaderCell("Price", 84.dp)
            StockTableHeaderCell("Fees", 72.dp)
            StockTableHeaderCell("Total", 94.dp)
            StockTableHeaderCell("Realized", 100.dp)
        }
        for (computed in computedTransactions) {
            val editable = computed.transaction.type != StockTransactionType.DIVIDEND && onTransactionClick != null
            val rowInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable(
                        enabled = editable && !incognitoModeEnabled,
                        interactionSource = rowInteraction,
                        indication = rememberRipple(bounded = true)
                    ) {
                        onTransactionClick?.invoke(computed.transaction)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StockTableValueCell(computed.transaction.date.toString(), 104.dp)
                StockTableValueCell(stockTransactionTypeLabel(computed.transaction.type), 78.dp)
                StockTableValueCell(formatStockShares(computed.transaction.shares), 72.dp)
                StockTableValueCell(formatStockMoney(computed.transaction.price, currency), 84.dp)
                StockTableValueCell(
                    if (computed.transaction.type == StockTransactionType.DIVIDEND) {
                        "-"
                    } else {
                        formatStockMoney(computed.transaction.fees, currency)
                    },
                    72.dp
                )
                StockTableValueCell(formatStockMoney(stockTransactionTotalAmount(computed.transaction), currency), 94.dp)
                StockTableValueCell(
                    computed.realizedGain?.let { formatStockSignedMoney(it, currency) } ?: if (computed.transaction.type == StockTransactionType.DIVIDEND) {
                        formatStockMoney(stockTransactionTotalAmount(computed.transaction), currency)
                    } else {
                        "-"
                    },
                    100.dp,
                    color = computed.realizedGain?.let { if (it >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR }
                        ?: MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun StockPortfolioHistoryContent(
    rows: List<StockPortfolioActivityRow>,
    incognitoModeEnabled: Boolean,
) {
    if (rows.isEmpty()) return
    if (StockUiPreferencesState.transactionLayoutMode == StockTransactionLayoutMode.TABLE) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StockTableHeaderCell("Date", 104.dp)
                StockTableHeaderCell("Stock", 84.dp)
                StockTableHeaderCell("Type", 78.dp)
                StockTableHeaderCell("Shares", 72.dp)
                StockTableHeaderCell("Price", 84.dp)
                StockTableHeaderCell("Total", 94.dp)
                StockTableHeaderCell("Realized", 100.dp)
            }
            for (row in rows) {
                val computed = row.computed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StockTableValueCell(computed.transaction.date.toString(), 104.dp)
                    StockTableValueCell(row.displaySymbol, 84.dp)
                    StockTableValueCell(stockTransactionTypeLabel(computed.transaction.type), 78.dp)
                    StockTableValueCell(formatStockShares(computed.transaction.shares), 72.dp)
                    StockTableValueCell(formatStockMoney(computed.transaction.price, row.currency), 84.dp)
                    StockTableValueCell(formatStockMoney(stockTransactionTotalAmount(computed.transaction), row.currency), 94.dp)
                    StockTableValueCell(
                        computed.realizedGain?.let { formatStockSignedMoney(it, row.currency) } ?: "-",
                        100.dp,
                        color = computed.realizedGain?.let { if (it >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR }
                            ?: MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in rows) {
                val computed = row.computed
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${row.displaySymbol} • ${computed.transaction.date} • ${stockTransactionTypeLabel(computed.transaction.type)}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = row.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (computed.transaction.type == StockTransactionType.DIVIDEND) {
                                "Eligible shares: ${formatStockShares(computed.transaction.shares)} • Dividend / Share: ${formatStockMoney(computed.transaction.price, row.currency)}"
                            } else {
                                "Shares: ${formatStockShares(computed.transaction.shares)} • Price: ${formatStockMoney(computed.transaction.price, row.currency)}"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Total: ${formatStockMoney(stockTransactionTotalAmount(computed.transaction), row.currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        computed.realizedGain?.let { gain ->
                            Text(
                                text = "Realized: ${formatStockSignedMoney(gain, row.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gain >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockTableHeaderCell(
    text: String,
    width: Dp,
) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun StockTableValueCell(
    text: String,
    width: Dp,
    color: Color? = null,
) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.bodySmall,
        color = color ?: MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
