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


@Composable
internal fun <T> ReorderableToggleListEditor(
    enabledItems: List<T>,
    allItems: List<T>,
    itemKey: (T) -> String,
    itemLabel: (T) -> String,
    enabledDescription: (T, Int) -> String,
    disabledDescription: (T) -> String,
    enabledTitle: String,
    disabledTitle: String,
    minEnabledCount: Int,
    onReorder: (List<T>) -> Unit,
    onRemove: (T) -> Unit,
    onAdd: (T) -> Unit
) {
    val normalizedEnabled = enabledItems.distinct()
    var draftItems by remember { mutableStateOf(normalizedEnabled) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingStartIndex by remember { mutableStateOf<Int?>(null) }
    var draggingTargetIndex by remember { mutableStateOf<Int?>(null) }
    var rawDragOffsetY by remember { mutableStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val reorderRowHeight = 78.dp
    val fallbackRowHeightPx = with(density) { reorderRowHeight.toPx() }
    val dragElevationPx = with(density) { 12.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val disabledItems = allItems.filterNot { it in draftItems }

    fun resetDrag() {
        draggingKey = null
        draggingStartIndex = null
        draggingTargetIndex = null
        rawDragOffsetY = 0f
    }

    fun itemHeightPx(index: Int, items: List<T> = draftItems): Float {
        return if (index in items.indices) fallbackRowHeightPx else fallbackRowHeightPx
    }

    fun moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex == toIndex) return items
        return items.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
    }

    fun removeItem(item: T) {
        if (draftItems.size <= minEnabledCount) return
        draftItems = draftItems.filterNot { itemKey(it) == itemKey(item) }
        onRemove(item)
    }

    fun addItem(item: T) {
        if (draftItems.any { itemKey(it) == itemKey(item) }) return
        draftItems = draftItems + item
        onAdd(item)
    }

    fun resolveTargetIndex(startIndex: Int, dragOffsetY: Float): Int {
        var targetIndex = startIndex
        if (dragOffsetY > 0f) {
            var crossedDistancePx = 0f
            while (targetIndex < draftItems.lastIndex) {
                val nextHeightPx = itemHeightPx(targetIndex + 1)
                if (dragOffsetY <= crossedDistancePx + (nextHeightPx / 2f)) break
                crossedDistancePx += nextHeightPx
                targetIndex += 1
            }
        } else if (dragOffsetY < 0f) {
            var crossedDistancePx = 0f
            while (targetIndex > 0) {
                val previousHeightPx = itemHeightPx(targetIndex - 1)
                if (-dragOffsetY <= crossedDistancePx + (previousHeightPx / 2f)) break
                crossedDistancePx += previousHeightPx
                targetIndex -= 1
            }
        }
        return targetIndex
    }

    LaunchedEffect(normalizedEnabled) {
        draftItems = normalizedEnabled
        draggingKey?.let { activeKey ->
            val nextIndex = normalizedEnabled.indexOfFirst { itemKey(it) == activeKey }
            if (nextIndex >= 0) {
                draggingStartIndex = nextIndex
                draggingTargetIndex = nextIndex
            } else {
                resetDrag()
            }
        }
    }

    val previewItems = if (draggingStartIndex != null && draggingTargetIndex != null) {
        moveItem(draftItems, draggingStartIndex!!, draggingTargetIndex!!)
    } else {
        draftItems
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = enabledTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (draftItems.isEmpty()) {
            Text(
                text = "Nothing visible.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val rowSpacingDp = 10.dp
            val rowSpacingPx = with(density) { rowSpacingDp.toPx() }
            fun slotOffsetPx(items: List<T>, endExclusive: Int): Float {
                var total = 0f
                for (i in 0 until endExclusive) {
                    total += itemHeightPx(i, items)
                    total += rowSpacingPx
                }
                return total
            }
            fun totalHeightPx(items: List<T>): Float {
                if (items.isEmpty()) return 0f
                var total = 0f
                items.forEachIndexed { index, _ ->
                    total += itemHeightPx(index, items)
                    if (index < items.lastIndex) {
                        total += rowSpacingPx
                    }
                }
                return total
            }
            val overlayItem = draggingKey?.let { activeKey ->
                draftItems.firstOrNull { itemKey(it) == activeKey }
            }
            val overlayStartIndex = draggingStartIndex
            val overlayTargetIndex = draggingTargetIndex ?: overlayStartIndex
            val overlayBaseOffsetPx = overlayStartIndex?.let { slotOffsetPx(draftItems, it) } ?: 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { totalHeightPx(previewItems).toDp() })
            ) {
                previewItems.forEachIndexed { index, item ->
                    val key = itemKey(item)
                    key(key) {
                        val isDraggedPlaceholder = draggingKey == key
                        val slotOffset = slotOffsetPx(previewItems, index)
                        val animatedSlotOffsetY by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = slotOffset,
                            animationSpec = androidx.compose.animation.core.spring(
                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                            ),
                            label = "reorderablePlacement"
                        )
                        val displaySlotOffsetY = if (draggingKey != null) {
                            animatedSlotOffsetY
                        } else {
                            slotOffset
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDraggedPlaceholder) {
                                    Color.Transparent
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isDraggedPlaceholder) {
                                    Color.Transparent
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                }
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(reorderRowHeight)
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = displaySlotOffsetY.roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    alpha = if (isDraggedPlaceholder) 0f else 1f
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .pointerInput(draftItems, key) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    val startIndex = draftItems.indexOfFirst { itemKey(it) == key }
                                                        .takeIf { it >= 0 }
                                                        ?: return@detectDragGestures
                                                    draggingKey = key
                                                    draggingStartIndex = startIndex
                                                    draggingTargetIndex = startIndex
                                                    rawDragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val startIndex = draggingStartIndex ?: return@detectDragGestures
                                                    val previousTargetIndex = draggingTargetIndex ?: startIndex
                                                    val startSlotOffset = slotOffsetPx(draftItems, startIndex)
                                                    val maxOffsetUp = -startSlotOffset
                                                    val maxOffsetDown =
                                                        (totalHeightPx(draftItems) - itemHeightPx(startIndex, draftItems) - startSlotOffset)
                                                            .coerceAtLeast(0f)
                                                    rawDragOffsetY = (rawDragOffsetY + dragAmount.y)
                                                        .coerceIn(maxOffsetUp, maxOffsetDown)
                                                    val nextTargetIndex = resolveTargetIndex(startIndex, rawDragOffsetY)
                                                    if (nextTargetIndex != previousTargetIndex) {
                                                        draggingTargetIndex = nextTargetIndex
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                },
                                                onDragEnd = {
                                                    val startIndex = draggingStartIndex
                                                    val targetIndex = draggingTargetIndex
                                                    if (startIndex != null && targetIndex != null && startIndex != targetIndex) {
                                                        val nextItems = moveItem(draftItems, startIndex, targetIndex)
                                                        draftItems = nextItems
                                                        onReorder(nextItems)
                                                    }
                                                    resetDrag()
                                                },
                                                onDragCancel = { resetDrag() }
                                            )
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "⋮⋮",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = itemLabel(item),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = enabledDescription(item, index),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { removeItem(item) },
                                    enabled = draftItems.size > minEnabledCount,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                ) {
                                    Text("-")
                                }
                            }
                        }
                    }
                }

                if (overlayItem != null && overlayStartIndex != null) {
                    val overlayOffsetY by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = overlayBaseOffsetPx + rawDragOffsetY,
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 0),
                        label = "reorderableOverlay"
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(reorderRowHeight)
                            .offset {
                                IntOffset(
                                    x = 0,
                                    y = overlayOffsetY.roundToInt()
                                )
                            }
                            .graphicsLayer {
                                shadowElevation = dragElevationPx
                                scaleX = 1.01f
                                scaleY = 1.01f
                            }
                            .zIndex(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⋮⋮",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = itemLabel(overlayItem),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = enabledDescription(overlayItem, overlayTargetIndex ?: overlayStartIndex),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { removeItem(overlayItem) },
                                enabled = draftItems.size > minEnabledCount,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text("-")
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
            thickness = 1.dp
        )

        Text(
            text = disabledTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        if (disabledItems.isEmpty()) {
            Text(
                text = "Nothing hidden.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            disabledItems.forEach { item ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(reorderRowHeight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Spacer(
                            modifier = Modifier
                                .width(40.dp)
                                .fillMaxHeight()
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = itemLabel(item),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = disabledDescription(item),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { addItem(item) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text("+")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AnimatedOverlayCard(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 640.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    ),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val dismissInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    var entered by remember { mutableStateOf(false) }
    val progress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "overlayCardProgress"
    )
    val scrimAlpha = 0.68f * progress
    val cardScale = 0.96f + (0.04f * progress)

    LaunchedEffect(Unit) {
        entered = true
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = dismissInteraction,
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth)
                    .graphicsLayer {
                        alpha = progress
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = containerColor
                ),
                border = border
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    verticalArrangement = verticalArrangement,
                    content = content
                )
            }
        }
    }
}


@Composable
internal fun <T> SelectionDialog(
    title: String,
    options: List<T>,
    selectedKey: String,
    optionKey: (T) -> String,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedOverlayCard(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    ImmediateActionText(
                        label = "Close",
                        onAction = onDismiss,
                        textStyle = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                options.forEach { option: T ->
                    val selected = optionKey(option) == selectedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                            .clickable { onSelect(option) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = optionLabel(option),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (selected) {
                            Text(
                                text = "Selected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onReset) {
                        Text("Set To Default")
                    }
                }
        }
    }
}

@Composable
internal fun ImmediateActionText(
    label: String,
    onAction: () -> Unit,
    enabled: Boolean = true,
    onPressStart: () -> Unit = {},
    runOnPressWhen: () -> Boolean = { false },
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelLarge,
    fontWeight: FontWeight? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
) {
    var firedOnPress by remember { mutableStateOf(false) }
    val actionScope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = {
            if (!enabled) return@TextButton
            if (firedOnPress) {
                firedOnPress = false
            } else {
                onAction()
            }
        },
        enabled = enabled,
        interactionSource = interactionSource,
        contentPadding = contentPadding,
        modifier = modifier.pointerInput(enabled, onPressStart, runOnPressWhen) {
            awaitEachGesture {
                if (!enabled) return@awaitEachGesture
                firedOnPress = false
                val down = awaitFirstDown(requireUnconsumed = false)
                val shouldRunOnPress = runOnPressWhen()
                onPressStart()

                if (shouldRunOnPress) {
                    firedOnPress = true
                    val press = PressInteraction.Press(down.position)
                    actionScope.launch {
                        interactionSource.emit(press)
                    }
                    actionScope.launch {
                        // Keep a short delay so the press animation is visible.
                        delay(32)
                        onAction()
                    }
                    val up = waitForUpOrCancellation()
                    actionScope.launch {
                        if (up == null) {
                            interactionSource.emit(PressInteraction.Cancel(press))
                        } else {
                            interactionSource.emit(PressInteraction.Release(press))
                        }
                    }
                } else {
                    waitForUpOrCancellation()
                }
            }
        }
    ) {
        Text(
            text = label,
            style = textStyle,
            fontWeight = fontWeight
        )
    }
}

@Composable
internal fun EntrySortChip(
    label: String,
    selected: Boolean,
    activeDirection: SortDirection? = null,
    onClick: () -> Unit,
    onPressStart: () -> Unit = {},
    runOnPressWhen: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    var firedOnPress by remember { mutableStateOf(false) }
    val actionScope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val descAccent = Color(0xFF22C55E)
    val ascAccent = Color(0xFFEF4444)
    val selectedAccent = when (activeDirection) {
        SortDirection.DESC -> descAccent
        SortDirection.ASC -> ascAccent
        null -> MaterialTheme.colorScheme.primary
    }
    val selectedContainer = selectedAccent.copy(alpha = 0.20f)
    val inactiveBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val inactiveLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
    val chipBorder = if (selected) {
        BorderStroke(1.3.dp, selectedAccent.copy(alpha = 0.90f))
    } else {
        BorderStroke(1.2.dp, inactiveBorderColor)
    }
    FilterChip(
        modifier = modifier.pointerInput(onPressStart, runOnPressWhen) {
            awaitEachGesture {
                firedOnPress = false
                val down = awaitFirstDown(requireUnconsumed = false)
                val shouldRunOnPress = runOnPressWhen()
                onPressStart()

                if (shouldRunOnPress) {
                    firedOnPress = true
                    val press = PressInteraction.Press(down.position)
                    actionScope.launch {
                        interactionSource.emit(press)
                    }
                    actionScope.launch {
                        delay(32)
                        onClick()
                    }
                    val up = waitForUpOrCancellation()
                    actionScope.launch {
                        if (up == null) {
                            interactionSource.emit(PressInteraction.Cancel(press))
                        } else {
                            interactionSource.emit(PressInteraction.Release(press))
                        }
                    }
                } else {
                    waitForUpOrCancellation()
                }
            }
        },
        selected = selected,
        onClick = {
            if (firedOnPress) {
                firedOnPress = false
            } else {
                onClick()
            }
        },
        interactionSource = interactionSource,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = inactiveLabelColor,
            selectedContainerColor = selectedContainer,
            selectedLabelColor = selectedAccent
        ),
        border = chipBorder,
        label = { Text(label) }
    )
}

@Composable
internal fun ThemeToggleWithAccentPicker(
    themeMode: ThemeMode,
    accentMode: AccentMode,
    incognitoModeEnabled: Boolean,
    onCycleThemeMode: () -> Unit,
    onAccentModeSelected: (AccentMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = ACCENT_PICKER_OPTIONS
    var pickerVisible by remember { mutableStateOf(false) }
    var highlightedIndex by remember { mutableStateOf<Int?>(null) }

    val iconSize = 40.dp
    val chipSize = 22.dp
    val chipSpacing = 8.dp
    val pillPadding = 10.dp
    val pillGap = 8.dp
    val pillHeight = 34.dp
    val pillWidth =
        (pillPadding * 2) + (chipSize * options.size) + (chipSpacing * (options.size - 1))
    val expandedWidth = iconSize + pillGap + pillWidth

    val density = androidx.compose.ui.platform.LocalDensity.current
    fun indexForX(x: Float): Int? {
        val iconPx = with(density) { iconSize.toPx() }
        val gapPx = with(density) { pillGap.toPx() }
        val paddingPx = with(density) { pillPadding.toPx() }
        val chipPx = with(density) { chipSize.toPx() }
        val slotPx = with(density) { (chipSize + chipSpacing).toPx() }

        val start = iconPx + gapPx + paddingPx
        val end = start + ((options.size - 1) * slotPx) + chipPx
        if (x < start || x > end) return null
        val idx = ((x - start) / slotPx).toInt()
        return idx.coerceIn(0, options.lastIndex)
    }

    Box(
        modifier = modifier
            .width(if (pickerVisible && !incognitoModeEnabled) expandedWidth else iconSize)
            .height(iconSize)
            .pointerInput(incognitoModeEnabled, accentMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (incognitoModeEnabled) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }

                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress == null) {
                        onCycleThemeMode()
                        return@awaitEachGesture
                    }

                    pickerVisible = true
                    highlightedIndex = indexForX(longPress.position.x)
                        ?: options.indexOfFirst { it.mode == accentMode }.takeIf { it >= 0 }

                    var released = false
                    while (!released) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null) {
                            released = true
                        } else if (!change.pressed) {
                            released = true
                        } else {
                            highlightedIndex = indexForX(change.position.x) ?: highlightedIndex
                        }
                    }

                    val picked = highlightedIndex
                    if (picked != null && picked in options.indices) {
                        onAccentModeSelected(options[picked].mode)
                    }
                    pickerVisible = false
                    highlightedIndex = null
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {

        if (pickerVisible && !incognitoModeEnabled) {
            Box(
                modifier = Modifier
                    .offset(x = iconSize + pillGap)
                    .height(pillHeight)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = pillPadding),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(chipSpacing)
                ) {
                    options.forEachIndexed { index, option ->
                        val selected = accentMode == option.mode
                        val hovered = highlightedIndex == index
                        val ringColor = when {
                            hovered -> MaterialTheme.colorScheme.primary
                            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                        if (option.color == null) {
                            val autoCircleColor = if (hovered || selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            }
                            Canvas(
                                modifier = Modifier
                                    .size(chipSize)
                                    .padding(1.dp)
                            ) {
                                val stroke = if (hovered || selected) 3f else 2f
                                val radius = (size.minDimension / 2f) - stroke
                                drawCircle(
                                    color = autoCircleColor,
                                    radius = radius,
                                    style = Stroke(width = stroke)
                                )
                                drawLine(
                                    color = autoCircleColor,
                                    start = Offset(size.width * 0.72f, size.height * 0.18f),
                                    end = Offset(size.width * 0.28f, size.height * 0.82f),
                                    strokeWidth = stroke
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(chipSize)
                                    .clip(CircleShape)
                                    .background(option.color)
                                    .border(
                                        width = if (hovered || selected) 2.2.dp else 1.2.dp,
                                        color = ringColor,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(CircleShape)
                .background(Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (incognitoModeEnabled) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_incognito_24),
                    contentDescription = "Incognito mode enabled",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Text(
                    text = themeModeSymbol(themeMode),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

internal fun themeModeSymbol(mode: ThemeMode): String {
    return when (mode) {
        ThemeMode.LIGHT -> "☀"
        ThemeMode.DARK -> "☾"
        ThemeMode.SYSTEM -> "◐"
    }
}

internal data class AccentPickerOption(
    val mode: AccentMode,
    val color: Color?
)

internal val ACCENT_PICKER_OPTIONS = listOf(
    AccentPickerOption(AccentMode.AUTO, null),
    AccentPickerOption(AccentMode.RED, Color(0xFFE53935)),
    AccentPickerOption(AccentMode.ORANGE, Color(0xFFFB8C00)),
    AccentPickerOption(AccentMode.AMBER, Color(0xFFF9A825)),
    AccentPickerOption(AccentMode.GREEN, Color(0xFF43A047)),
    AccentPickerOption(AccentMode.TEAL, Color(0xFF00897B)),
    AccentPickerOption(AccentMode.BLUE, Color(0xFF1E88E5)),
    AccentPickerOption(AccentMode.INDIGO, Color(0xFF5E35B1)),
    AccentPickerOption(AccentMode.PINK, Color(0xFFD81B60))
)

internal fun accentColorForMode(mode: AccentMode): Color? {
    return ACCENT_PICKER_OPTIONS.firstOrNull { it.mode == mode }?.color
}

internal fun preferredOnAccent(color: Color): Color {
    val lum = (0.299f * color.red) + (0.587f * color.green) + (0.114f * color.blue)
    return if (lum >= 0.62f) Color(0xFF111111) else Color.White
}

internal fun applyAccentMode(
    baseScheme: ColorScheme,
    accentMode: AccentMode,
    isDark: Boolean
): ColorScheme {
    val accent = accentColorForMode(accentMode) ?: return baseScheme
    val onAccent = preferredOnAccent(accent)
    val container = accent.copy(alpha = if (isDark) 0.34f else 0.22f)
    return baseScheme.copy(
        primary = accent,
        onPrimary = onAccent,
        secondary = accent,
        tertiary = accent,
        primaryContainer = container,
        secondaryContainer = container,
        tertiaryContainer = container
    )
}

