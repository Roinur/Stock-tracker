package com.roinur.stocktracker.app

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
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


private data class EntrySortPreset(
    val label: String,
    val field: EntrySortField?,
    val direction: SortDirection
)


internal fun entrySortLabel(field: EntrySortField): String {
    return when (field) {
        EntrySortField.CODE -> "Ticker"
        EntrySortField.TITLE -> "Name"
        EntrySortField.PAGES -> "Value"
        EntrySortField.UPLOAD -> "Performance"
        EntrySortField.ADDED -> "Quote Updated"
        EntrySortField.READ -> "Held First"
        EntrySortField.RATING -> "Rating"
    }
}

internal fun describeEntrySort(field: EntrySortField?, direction: SortDirection): String {
    if (field == null) return "Default"
    val dirLabel = if (direction == SortDirection.ASC) "Asc" else "Desc"
    return "${entrySortLabel(field)} ($dirLabel)"
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockTrackerAppRoot(vm: StockTrackerViewModel) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (vm.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val useIncognitoPalette = vm.incognitoModeEnabled

    val fallbackScheme = if (useDark) {
        darkColorScheme(
            primary = Color(0xFF8BC1FF),
            onPrimary = Color(0xFF002B52),
            secondary = Color(0xFF8CC8A8),
            background = Color(0xFF1D2127),
            onBackground = Color(0xFFE9EDF2),
            surface = Color(0xFF292E36),
            onSurface = Color(0xFFE9EDF2),
            onSurfaceVariant = Color(0xFFB4BEC8),
            error = Color(0xFFFF8A8A)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1F63D8),
            onPrimary = Color.White,
            secondary = Color(0xFF0D8F4F),
            background = Color(0xFFF6F8FB),
            onBackground = Color(0xFF1F2935),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1F2935),
            onSurfaceVariant = Color(0xFF5C6470),
            error = Color(0xFFB00020)
        )
    }

    val incognitoScheme = darkColorScheme(
        primary = Color(0xFF9EA9FF),
        onPrimary = Color(0xFF161A33),
        secondary = Color(0xFFC2A8FF),
        onSecondary = Color(0xFF24183E),
        tertiary = Color(0xFF88B7FF),
        onTertiary = Color(0xFF10213B),
        background = Color(0xFF141B2C),
        onBackground = Color(0xFFE8ECFA),
        surface = Color(0xFF1C2438),
        onSurface = Color(0xFFE8ECFA),
        surfaceVariant = Color(0xFF27324D),
        onSurfaceVariant = Color(0xFFC0C9EC),
        outline = Color(0xFF7C88B8),
        error = Color(0xFFFF97A8)
    )

    val colorScheme = when {
        useIncognitoPalette -> incognitoScheme
        else -> {
            val baseScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                fallbackScheme
            }
            applyAccentMode(applyExtraDarkMode(baseScheme, useDark, vm.stockExtraDark), vm.accentMode, useDark)
        }
    }

    MaterialTheme(colorScheme = colorScheme) {
        run {
            key(
                vm.themeMode.takeUnless { vm.isStockMode },
                vm.accentMode.takeUnless { vm.isStockMode },
                useDark.takeUnless { vm.isStockMode },
                vm.incognitoModeEnabled
            ) {
                ApplySystemBars(
                    darkContent = if (useIncognitoPalette) false else !useDark,
                    barColor = colorScheme.background.toArgb()
                )
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        StockTrackerScreen(vm)
                    }
                    if (vm.appLockEnabled && vm.appLocked) {
                        AppLockOverlay(vm = vm)
                    }
                    if (vm.desktopBridgeRunning && vm.desktopBridgeScreenBlackout) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun StockTrackerScreen(vm: StockTrackerViewModel) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRefetchConfirm by remember { mutableStateOf(false) }
    var pendingRefetchCode by remember { mutableStateOf<Int?>(null) }
    var showClearAllPrompt by remember { mutableStateOf(false) }
    var showClearUnsafePrompt by remember { mutableStateOf(false) }
    var showRefetchAllPrompt by remember { mutableStateOf(false) }
    var pendingClearAfterExport by remember { mutableStateOf(false) }
    var showSettingsTab by remember { mutableStateOf(false) }
    var stockActiveTab by rememberSaveable { mutableStateOf(StockHomeTab.OVERVIEW) }
    var stockDetailHoldingId by rememberSaveable { mutableStateOf<Int?>(null) }
    var stockMarketIndexSymbol by rememberSaveable { mutableStateOf<String?>(null) }
    var stockMarketPreviewTarget by remember { mutableStateOf<StockMarketPreviewTarget?>(null) }
    var stockSettingsCategory by remember { mutableStateOf<StockSettingsCategory?>(null) }
    var stockSettingsQuery by remember { mutableStateOf("") }
    fun backFromStockSettings() {
        when {
            stockSettingsQuery.isNotBlank() -> stockSettingsQuery = ""
            stockSettingsCategory != null -> stockSettingsCategory = null
            else -> showSettingsTab = false
        }
    }
    var showPersonalizationDialog by remember { mutableStateOf(false) }
    var showEntryModeCycleDialog by remember { mutableStateOf(false) }
    var showStockCurrencyDialog by remember { mutableStateOf(false) }
    var showStockTransactionCurrencyDialog by remember { mutableStateOf(false) }
    var showStockTransactionLayoutDialog by remember { mutableStateOf(false) }
    var showStockAllocationDialog by remember { mutableStateOf(false) }
    var showCreateCashDialog by remember { mutableStateOf(false) }
    var createCashLabel by remember(showCreateCashDialog) { mutableStateOf("") }
    var createCashSource by remember(showCreateCashDialog) { mutableStateOf("") }
    var createCashDescription by remember(showCreateCashDialog) { mutableStateOf("") }
    var createCashCurrency by remember(showCreateCashDialog) {
        mutableStateOf(vm.stockDisplayCurrency.currencyCode ?: "SEK")
    }
    var createCashAmount by remember(showCreateCashDialog) { mutableStateOf("") }
    var createCashInterestRateInput by remember(showCreateCashDialog) { mutableStateOf("0") }
    var createCashInterestCadence by remember(showCreateCashDialog) { mutableStateOf(CashInterestCadence.YEARLY) }
    var createCashInterestCompound by remember(showCreateCashDialog) { mutableStateOf(true) }
    var createCashInterestEnabled by remember(showCreateCashDialog) { mutableStateOf(false) }
    var createCashStartDateInput by remember(showCreateCashDialog) { mutableStateOf(LocalDate.now().toString()) }
    var createCashError by remember(showCreateCashDialog) { mutableStateOf<String?>(null) }
    var pendingCustomThumbnailCode by remember { mutableStateOf<Int?>(null) }
    var selectedStockAllocationHoldingId by remember { mutableStateOf<Int?>(null) }
    var showDefaultSortDialog by remember { mutableStateOf(false) }
    var showEntryLayoutDialog by remember { mutableStateOf(false) }
    var pendingEntryLayoutApplyMode by remember { mutableStateOf<Boolean?>(null) }
    var pendingEntryLayoutApplyColumns by remember { mutableStateOf(2) }
    var showBackupThumbnailArchiveWarning by remember { mutableStateOf(false) }
    var thumbnailPreview by remember { mutableStateOf<ThumbnailPreviewState?>(null) }
    var showEnableAppLockDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDisableAppLockPrompt by remember { mutableStateOf(false) }
    var showEnableGalleryNeedsThumbnailsPrompt by remember { mutableStateOf(false) }
    var showDisableThumbnailsForGalleryPrompt by remember { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    val screenScope = rememberCoroutineScope()
    val rootListState = rememberLazyListState()
    val isAnyListScrolling: () -> Boolean = { rootListState.isScrollInProgress }
    fun stopActiveScrolls() {
        screenScope.launch {
            if (rootListState.isScrollInProgress) {
                rootListState.scrollToItem(rootListState.firstVisibleItemIndex, rootListState.firstVisibleItemScrollOffset)
            }
        }
    }

    if (showPersonalizationDialog) {
        StockDialogShell(
            title = stockText("Collections & personalization", "Samlingar och anpassning"),
            onDismiss = { showPersonalizationDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.82f
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stockText(
                        "Default stock view uses the first enabled collection in your cycle.",
                        "Standardvyn använder den första aktiverade samlingen i din lista."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = vm.entryReadFilterCycleSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StockTonalButton(
                    text = stockText("Customize collections", "Anpassa samlingar"),
                    onClick = { showEntryModeCycleDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                StockOutlinedButton(
                    text = "${stockText("Display currency", "Visningsvaluta")}: ${vm.stockDisplayCurrency.localizedLabel(forTransaction = false)}",
                    onClick = { showStockCurrencyDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                StockOutlinedButton(
                    text = "${stockText("Transaction view", "Transaktionsvy")}: ${vm.stockTransactionLayoutMode.localizedLabel()}",
                    onClick = { showStockTransactionLayoutDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                StockOutlinedButton(
                    text = "${stockText("Default sort", "Standardsortering")}: ${describeEntrySort(vm.defaultEntrySortField, vm.defaultEntrySortDirection)}",
                    onClick = { showDefaultSortDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDefaultSortDialog) {
        val entryPresets = listOf(
            EntrySortPreset("Default (Ticker Z-A)", null, SortDirection.DESC),
            EntrySortPreset("Ticker (A-Z)", EntrySortField.CODE, SortDirection.ASC),
            EntrySortPreset("Ticker (Z-A)", EntrySortField.CODE, SortDirection.DESC),
            EntrySortPreset("Name (A-Z)", EntrySortField.TITLE, SortDirection.ASC),
            EntrySortPreset("Name (Z-A)", EntrySortField.TITLE, SortDirection.DESC),
            EntrySortPreset("Value (High-Low)", EntrySortField.PAGES, SortDirection.DESC),
            EntrySortPreset("Value (Low-High)", EntrySortField.PAGES, SortDirection.ASC),
            EntrySortPreset("Performance (High-Low)", EntrySortField.UPLOAD, SortDirection.DESC),
            EntrySortPreset("Performance (Low-High)", EntrySortField.UPLOAD, SortDirection.ASC),
            EntrySortPreset("Held First", EntrySortField.READ, SortDirection.DESC),
            EntrySortPreset("Watchlist First", EntrySortField.READ, SortDirection.ASC),
            EntrySortPreset("Rating (High-Low)", EntrySortField.RATING, SortDirection.DESC),
            EntrySortPreset("Rating (Low-High)", EntrySortField.RATING, SortDirection.ASC),
            EntrySortPreset("Quote Updated (Newest First)", EntrySortField.ADDED, SortDirection.DESC),
            EntrySortPreset("Quote Updated (Oldest First)", EntrySortField.ADDED, SortDirection.ASC),
        )
        SelectionDialog(
            title = stockText("Default Holdings Sort", "Standardsortering"),
            options = entryPresets,
            selectedKey = "${vm.defaultEntrySortField?.name ?: "NONE"}:${vm.defaultEntrySortDirection.name}",
            optionKey = { "${it.field?.name ?: "NONE"}:${it.direction.name}" },
            optionLabel = { it.label },
            onSelect = { preset ->
                vm.setDefaultEntrySort(preset.field, preset.direction)
                showDefaultSortDialog = false
            },
            onReset = {
                vm.resetDefaultEntrySort()
                showDefaultSortDialog = false
            },
            onDismiss = { showDefaultSortDialog = false }
        )
    }

    if (showStockCurrencyDialog) {
        StockDialogShell(
            title = stockText("Display currency", "Visningsvaluta"),
            subtitle = stockText(
                "Used for portfolio totals, holding values, P/L, and charts.",
                "Används för portföljvärde, innehavsvärden, resultat och grafer."
            ),
            onDismiss = { showStockCurrencyDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.72f
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockDisplayCurrency.entries.forEach { option ->
                    StockDialogOptionRow(
                        label = option.localizedLabel(forTransaction = false),
                        selected = option == vm.stockDisplayCurrency,
                        onClick = {
                            vm.chooseStockDisplayCurrency(option)
                            showStockCurrencyDialog = false
                        }
                    )
                }
            }
        }
    }

    if (showStockTransactionCurrencyDialog) {
        StockDialogShell(
            title = stockText("Transaction currency", "Transaktionsvaluta"),
            subtitle = stockText(
                "Currency you normally pay with. Cost basis and P/L use historical FX on each trade date.",
                "Valutan du normalt betalar i. Anskaffningsvärde och resultat räknas med historisk valutakurs."
            ),
            onDismiss = { showStockTransactionCurrencyDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.72f
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockDisplayCurrency.entries.forEach { option ->
                    StockDialogOptionRow(
                        label = option.localizedLabel(forTransaction = true),
                        selected = option == vm.stockTransactionCurrency,
                        onClick = {
                            vm.chooseStockTransactionCurrency(option)
                            showStockTransactionCurrencyDialog = false
                        }
                    )
                }
            }
        }
    }

    vm.pendingYahooCsvImportPrompt?.let { importPrompt ->
        var selectedCurrency by remember(importPrompt) {
            mutableStateOf<String?>(importPrompt.suggestedCurrency ?: "SEK")
        }
        val options = listOf(
            "SEK" to stockText("SEK (Swedish krona)", "SEK (svensk krona)"),
            "USD" to stockText("USD (US dollar)", "USD (amerikansk dollar)"),
            "EUR" to stockText("EUR (Euro)", "EUR (euro)"),
            "GBP" to stockText("GBP (British pound)", "GBP (brittiskt pund)"),
            "NOK" to stockText("NOK (Norwegian krone)", "NOK (norsk krona)"),
            "DKK" to stockText("DKK (Danish krone)", "DKK (dansk krona)"),
            null to stockText("Stock's native currency (no FX adjustment)", "Aktiens egen valuta (ingen valutaomräkning)")
        )
        StockDialogShell(
            title = stockText("Purchase currency", "Köpvaluta"),
            subtitle = stockText(
                "Currency for ${importPrompt.rowCount} trade(s) across ${importPrompt.symbolCount} holding(s). Historical FX rates are applied automatically.",
                "Valuta för ${importPrompt.rowCount} transaktion(er) i ${importPrompt.symbolCount} innehav. Historiska valutakurser tillämpas automatiskt."
            ),
            onDismiss = { vm.dismissYahooCsvImportPrompt() },
            maxHeight = configuration.screenHeightDp.dp * 0.76f,
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { vm.dismissYahooCsvImportPrompt() }
                )
                StockPrimaryButton(
                    text = stockText("Import", "Importera"),
                    onClick = { vm.confirmYahooCsvImportCurrency(selectedCurrency) }
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (code, label) ->
                    StockDialogOptionRow(
                        label = label,
                        selected = selectedCurrency == code,
                        onClick = { selectedCurrency = code }
                    )
                }
            }
        }
    }

    if (showStockTransactionLayoutDialog) {
        StockDialogShell(
            title = stockText("Transaction view", "Transaktionsvy"),
            subtitle = stockText(
                "Choose between cards or a compact table for stock transactions.",
                "Välj mellan kortvy eller en kompakt tabell för transaktioner."
            ),
            onDismiss = { showStockTransactionLayoutDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.72f
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockTransactionLayoutMode.entries.forEach { option ->
                    StockDialogOptionRow(
                        label = option.localizedLabel(),
                        selected = option == vm.stockTransactionLayoutMode,
                        onClick = {
                            vm.chooseStockTransactionLayoutMode(option)
                            showStockTransactionLayoutDialog = false
                        }
                    )
                }
            }
        }
    }

    if (showStockAllocationDialog) {
        val portfolio = vm.stockPortfolioSummary
        val allocationValuation = evaluateStockPortfolioValuation(portfolio?.positions.orEmpty())
        val allocationPositions = portfolio?.positions
            ?.filter { allocationValuation.allocationValue(it.holding.id) > 0.0 && it.holding.shares > 0.0 }
            ?.sortedByDescending { allocationValuation.allocationValue(it.holding.id) }
            .orEmpty()
        val allocationTotal = allocationPositions.sumOf { allocationValuation.allocationValue(it.holding.id) }
        val allocationColorMap = stockAllocationColorMap(allocationPositions)
        StockDialogShell(
            title = stockText("Allocation", "Fördelning"),
            onDismiss = { showStockAllocationDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.88f
        ) {
            if (allocationPositions.isEmpty() || portfolio == null || allocationTotal <= 0.0) {
                Text(
                    text = stockText("No portfolio allocation yet.", "Ingen portföljfördelning ännu."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (allocationValuation.unconvertedCurrencies.isNotEmpty()) {
                    Text(
                        text = stockText(
                            "FX rate unavailable for ${allocationValuation.unconvertedCurrencies.joinToString(", ")} (excluded from allocation).",
                            "Valutakurs saknas för ${allocationValuation.unconvertedCurrencies.joinToString(", ")} (uteslutna från fördelning)."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StockAllocationDonutChart(
                    positions = allocationPositions,
                    valuation = allocationValuation,
                    selectedHoldingId = selectedStockAllocationHoldingId ?: vm.selectedCode,
                    onSelectHolding = { holdingId ->
                        selectedStockAllocationHoldingId = holdingId
                        vm.selectEntry(holdingId)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((configuration.screenHeightDp.dp * 0.34f).coerceIn(240.dp, 360.dp))
                )
                val allocationLegendScrollState = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (configuration.screenHeightDp.dp * 0.28f).coerceIn(120.dp, 260.dp))
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(allocationLegendScrollState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allocationPositions.forEach { position ->
                            StockAllocationLegendRow(
                                position = position,
                                valuation = allocationValuation,
                                totalValue = allocationTotal,
                                selected = (selectedStockAllocationHoldingId ?: vm.selectedCode) == position.holding.id,
                                color = allocationColorMap[position.holding.id] ?: stockAllocationColorForSymbol(position.holding.symbol),
                                onClick = {
                                    selectedStockAllocationHoldingId = position.holding.id
                                    vm.selectEntry(position.holding.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateCashDialog) {
        val parsedCashAmount = createCashAmount.trim().replace(',', '.').toDoubleOrNull()
        val parsedCashInterestRate = createCashInterestRateInput.trim().replace(',', '.').toDoubleOrNull()
        val parsedCashStartDate = runCatching { LocalDate.parse(createCashStartDateInput.trim()) }.getOrNull()
        val createCashValid = createCashLabel.trim().isNotBlank() &&
            createCashSource.trim().isNotBlank() &&
            createCashCurrency.trim().isNotBlank() &&
            parsedCashAmount != null &&
            parsedCashAmount >= 0.0 &&
            parsedCashStartDate != null &&
            (
                !createCashInterestEnabled ||
                    (parsedCashInterestRate != null && parsedCashInterestRate >= 0.0)
            )
        StockDialogShell(
            title = stockText("Add cash account", "Lägg till kontantkonto"),
            onDismiss = { showCreateCashDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.85f,
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showCreateCashDialog = false }
                )
                StockPrimaryButton(
                    text = stockText("Add cash", "Lägg till"),
                    enabled = createCashValid,
                    onClick = {
                        val error = vm.addCashHolding(
                            label = createCashLabel,
                            source = createCashSource,
                            notes = createCashDescription,
                            amount = parsedCashAmount ?: 0.0,
                            rawCurrency = createCashCurrency,
                            interestRatePercent = if (createCashInterestEnabled) parsedCashInterestRate ?: 0.0 else 0.0,
                            interestCadence = createCashInterestCadence,
                            interestCompound = createCashInterestCompound,
                            startDate = parsedCashStartDate ?: LocalDate.now(),
                        )
                        if (error == null) {
                            showCreateCashDialog = false
                        } else {
                            createCashError = error
                        }
                    }
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = createCashLabel,
                    onValueChange = {
                        createCashLabel = it
                        createCashError = null
                    },
                    label = { Text(stockText("Name", "Namn")) },
                    shape = StockShapes.Control,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = createCashSource,
                    onValueChange = {
                        createCashSource = it
                        createCashError = null
                    },
                    label = { Text(stockText("Bank or source", "Bank eller källa")) },
                    shape = StockShapes.Control,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = createCashDescription,
                    onValueChange = {
                        createCashDescription = it
                        createCashError = null
                    },
                    label = { Text(stockText("Description", "Beskrivning")) },
                    shape = StockShapes.Control,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                StockChoiceDropdownField(
                    label = stockText("Currency", "Valuta"),
                    selectedLabel = createCashCurrency,
                    options = StockDisplayCurrency.entries
                        .mapNotNull { option -> option.currencyCode?.let { code -> code to code } },
                    onSelect = {
                        createCashCurrency = it
                        createCashError = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = createCashAmount,
                    onValueChange = {
                        createCashAmount = it
                        createCashError = null
                    },
                    label = { Text(stockText("Principal amount", "Startbelopp")) },
                    shape = StockShapes.Control,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                StockSwitchRow(
                    label = stockText("Interest", "Ränta"),
                    checked = createCashInterestEnabled,
                    onCheckedChange = {
                        createCashInterestEnabled = it
                        createCashError = null
                    }
                )
                if (createCashInterestEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockHomeChoice(
                            text = stockText("Per month", "Per månad"),
                            selected = createCashInterestCadence == CashInterestCadence.MONTHLY,
                            onClick = {
                                createCashInterestCadence = CashInterestCadence.MONTHLY
                                createCashError = null
                            }
                        )
                        StockHomeChoice(
                            text = stockText("Per year", "Per år"),
                            selected = createCashInterestCadence == CashInterestCadence.YEARLY,
                            onClick = {
                                createCashInterestCadence = CashInterestCadence.YEARLY
                                createCashError = null
                            }
                        )
                    }
                    OutlinedTextField(
                        value = createCashInterestRateInput,
                        onValueChange = {
                            createCashInterestRateInput = it
                            createCashError = null
                        },
                        label = { Text(stockText("Interest %", "Ränta %")) },
                        shape = StockShapes.Control,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockHomeChoice(
                            text = stockText("Compound", "Ränta på ränta"),
                            selected = createCashInterestCompound,
                            onClick = {
                                createCashInterestCompound = true
                                createCashError = null
                            }
                        )
                        StockHomeChoice(
                            text = stockText("Simple", "Enkel ränta"),
                            selected = !createCashInterestCompound,
                            onClick = {
                                createCashInterestCompound = false
                                createCashError = null
                            }
                        )
                    }
                    Text(
                        text = if (createCashInterestCompound) {
                            stockText(
                                "Compound interest grows on earlier interest too.",
                                "Ränta på ränta räknas även på tidigare intjänad ränta."
                            )
                        } else {
                            stockText(
                                "Simple interest grows only on the original amount.",
                                "Enkel ränta räknas bara på det ursprungliga beloppet."
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val openCashDatePicker = {
                    val initialDate = parsedCashStartDate ?: LocalDate.now()
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            createCashStartDateInput = LocalDate.of(year, month + 1, dayOfMonth).toString()
                        },
                        initialDate.year,
                        initialDate.monthValue - 1,
                        initialDate.dayOfMonth
                    ).show()
                }
                OutlinedTextField(
                    value = createCashStartDateInput,
                    onValueChange = {},
                    label = { Text(stockText("Started saving", "Startdatum")) },
                    shape = StockShapes.Control,
                    readOnly = true,
                    singleLine = true,
                    trailingIcon = {
                        StockInlineTextButton(
                            text = stockText("Pick", "Välj"),
                            onClick = openCashDatePicker
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = openCashDatePicker
                        )
                )
                createCashError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!createCashValid) {
                    Text(
                        text = stockText(
                            "Enter a name, source, currency, amount, and a valid start date.",
                            "Fyll i namn, källa, valuta, belopp och ett giltigt startdatum."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showEntryModeCycleDialog) {
        var newStockCollectionName by remember(showEntryModeCycleDialog) { mutableStateOf("") }
        val defaultStartViewText = stockText("Default start view", "Standardvy")
        val togglesInOrderText = stockText("Shown in tab bar", "Visas i flikraden")
        val hiddenToggleText = stockText("Hidden from tab bar", "Dold i flikraden")
        val showAllLabelText = stockCollectionLabel(STOCK_COLLECTION_SHOW_ALL)
        StockDialogShell(
            title = if (vm.isStockMode) {
                stockText("Customize collections", "Anpassa samlingar")
            } else {
                "Customize Enabled Cycle"
            },
            subtitle = if (vm.isStockMode) {
                stockText(
                    "Drag to reorder collections. Remove with -, restore with + below.",
                    "Dra för att ändra ordning. Ta bort med -, lägg tillbaka med + nedan."
                )
            } else {
                "Drag the handle to set the toggle order. Remove with -, restore with + below."
            },
            onDismiss = { showEntryModeCycleDialog = false },
            maxHeight = configuration.screenHeightDp.dp * 0.82f,
            footer = {
                StockInlineTextButton(
                    text = stockText("Reset to default", "Återställ standard"),
                    onClick = vm::resetEntryReadFilterCycleOrder
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val locale = LocalStockLocale.current
                ReorderableToggleListEditor(
                    enabledItems = vm.stockCollectionCycleOrder,
                    allItems = vm.stockCollectionCycleCandidates(),
                    itemKey = { it },
                    itemLabel = {
                        when (it) {
                            STOCK_COLLECTION_SHOW_ALL -> showAllLabelText
                            STOCK_COLLECTION_PORTFOLIO -> locale.stockText("Portfolio", "Portfölj")
                            STOCK_COLLECTION_WATCHLIST -> locale.stockText("Watchlist", "Bevakningslista")
                            STOCK_COLLECTION_FUNDS -> locale.stockText("Funds", "Fonder")
                            STOCK_COLLECTION_CASH -> locale.stockText("Cash", "Kontanter")
                            else -> it
                        }
                    },
                    enabledDescription = { _, index ->
                        if (index == 0) defaultStartViewText else togglesInOrderText
                    },
                    disabledDescription = { hiddenToggleText },
                    enabledTitle = stockText("Enabled collections", "Aktiva samlingar"),
                    disabledTitle = stockText("Hidden collections", "Dolda samlingar"),
                    minEnabledCount = 1,
                    onReorder = vm::updateStockCollectionCycleOrder,
                    onRemove = vm::removeStockCollectionFromCycle,
                    onAdd = vm::addStockCollectionToCycle
                )
                OutlinedTextField(
                    value = newStockCollectionName,
                    onValueChange = { newStockCollectionName = it },
                    label = { Text(stockText("Create collection", "Skapa samling")) },
                    shape = StockShapes.Control,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    StockTonalButton(
                        text = stockText("Add collection", "Lägg till samling"),
                        enabled = newStockCollectionName.trim().isNotEmpty(),
                        onClick = {
                            val error = vm.ensureStockCollection(newStockCollectionName)
                            if (error == null) {
                                newStockCollectionName = ""
                            } else {
                                vm.setStatus(error)
                            }
                        }
                    )
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importFromUri(uri)
        }
    }

    val stockBackupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.previewStockBackup(uri)
    }
    val stockBackupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(StockBackupFormat.ARCHIVE_MIME_TYPE)
    ) { uri ->
        val clearAfter = pendingClearAfterExport
        pendingClearAfterExport = false
        if (uri != null) {
            vm.exportStockBackup(uri, clearAfterExport = clearAfter)
        } else if (clearAfter) {
            vm.onExportCancelled(clearAfterExport = true)
        }
    }
    if (vm.stockBackupBusy) {
        StockDialogShell(
            title = stockText("Portfolio backup", "Säkerhetskopia"),
            onDismiss = {},
            dismissible = false
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StockLoadingSpinner(size = 20.dp)
                Text(
                    text = stockText("Working with your portfolio backup...", "Arbetar med din säkerhetskopia..."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        vm.stockBackupPreview?.let { preview ->
            StockDialogShell(
                title = stockText("Restore portfolio backup?", "Återställ säkerhetskopia?"),
                onDismiss = vm::dismissStockBackupPreview,
                footer = {
                    StockInlineTextButton(
                        text = stockText("Cancel", "Avbryt"),
                        onClick = vm::dismissStockBackupPreview
                    )
                    StockPrimaryButton(
                        text = stockText("Restore", "Återställ"),
                        onClick = vm::restoreStockBackup
                    )
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stockText(
                            "Holdings: ${preview.holdings}  ·  Transactions: ${preview.transactions}  ·  Images: ${preview.images}",
                            "Innehav: ${preview.holdings}  ·  Transaktioner: ${preview.transactions}  ·  Bilder: ${preview.images}"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stockText(
                            "Restoring replaces your current portfolio and display preferences.",
                            "Återställning ersätter din nuvarande portfölj och dina visningsinställningar."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (preview.willReplaceHoldings) {
                        Text(
                            text = stockText(
                                "A local recovery copy is saved automatically before replacing your data.",
                                "En lokal återställningskopia sparas automatiskt innan dina data ersätts."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val stockCustomImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetCode = pendingCustomThumbnailCode
        pendingCustomThumbnailCode = null
        if (targetCode == null) return@rememberLauncherForActivityResult
        if (uri == null) {
            vm.setStatus("Image selection cancelled.")
            return@rememberLauncherForActivityResult
        }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        vm.updateStockCustomThumbnail(targetCode, uri.toString())
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val clearAfter = pendingClearAfterExport
        pendingClearAfterExport = false
        if (uri != null) {
            vm.exportToUri(uri, clearAfterExport = clearAfter)
        } else {
            vm.onExportCancelled(clearAfter)
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            vm.exportCsvToUri(uri)
        } else {
            vm.setStatus("CSV export cancelled.")
        }
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }.isSuccess
            vm.setAutoBackupFolder(uri)
            if (!persisted) {
                vm.setStatus("Folder picked, but persistent permission was not granted by Android. Backup may fail after app restarts.")
            }
        } else {
            vm.setStatus("Backup folder selection cancelled.")
        }
    }

    BackHandler(
        enabled = thumbnailPreview != null ||
            showRefetchAllPrompt ||
            showClearUnsafePrompt ||
            showClearAllPrompt ||
            showDeleteConfirm ||
            showRefetchConfirm ||
            showEnableGalleryNeedsThumbnailsPrompt ||
            showDisableThumbnailsForGalleryPrompt ||
            showEntryLayoutDialog ||
            showDefaultSortDialog ||
            showEntryModeCycleDialog ||
            showStockCurrencyDialog ||
            showStockTransactionCurrencyDialog ||
            showStockTransactionLayoutDialog ||
            showStockAllocationDialog ||
            showCreateCashDialog ||
            showPersonalizationDialog ||
            vm.stockCollectionPromptState != null ||
            showSettingsTab ||
            stockDetailHoldingId != null ||
            stockMarketIndexSymbol != null ||
            stockMarketPreviewTarget != null ||
            stockActiveTab != StockHomeTab.OVERVIEW
    ) {
        when {
            thumbnailPreview != null -> thumbnailPreview = null
            showRefetchAllPrompt -> {
                showRefetchAllPrompt = false
                vm.setStatus("Re-fetch all cancelled.")
            }
            showClearUnsafePrompt -> {
                showClearUnsafePrompt = false
                vm.setStatus("Clear all cancelled.")
            }
            showClearAllPrompt -> {
                showClearAllPrompt = false
                vm.setStatus("Clear all cancelled.")
            }
            showDeleteConfirm -> showDeleteConfirm = false
            showRefetchConfirm -> {
                showRefetchConfirm = false
                pendingRefetchCode = null
            }
            showEnableGalleryNeedsThumbnailsPrompt -> {
                showEnableGalleryNeedsThumbnailsPrompt = false
                pendingEntryLayoutApplyMode = null
            }
            showDisableThumbnailsForGalleryPrompt -> showDisableThumbnailsForGalleryPrompt = false
            showEntryLayoutDialog -> showEntryLayoutDialog = false
            showDefaultSortDialog -> showDefaultSortDialog = false
            showEntryModeCycleDialog -> showEntryModeCycleDialog = false
            showStockCurrencyDialog -> showStockCurrencyDialog = false
            showStockTransactionCurrencyDialog -> showStockTransactionCurrencyDialog = false
            showStockTransactionLayoutDialog -> showStockTransactionLayoutDialog = false
            showStockAllocationDialog -> showStockAllocationDialog = false
            showCreateCashDialog -> showCreateCashDialog = false
            showPersonalizationDialog -> showPersonalizationDialog = false
            vm.stockCollectionPromptState != null -> vm.dismissStockCollectionPrompt()
            showSettingsTab -> backFromStockSettings()
            stockDetailHoldingId != null -> stockDetailHoldingId = null
            stockMarketIndexSymbol != null -> stockMarketIndexSymbol = null
            stockMarketPreviewTarget != null -> stockMarketPreviewTarget = null
            stockActiveTab != StockHomeTab.OVERVIEW -> stockActiveTab = StockHomeTab.OVERVIEW
        }
    }

    if (showBackupThumbnailArchiveWarning) {
        val archiveEstimate by produceState<BackupThumbnailStorageEstimate?>(initialValue = null, vm.autoBackupTreeUri) {
            value = withContext(Dispatchers.IO) {
                runCatching { vm.calculateBackupThumbnailArchiveEstimate() }.getOrNull()
            }
        }
        StockDialogShell(
            title = stockText("Include logos in automatic backup?", "Inkludera logotyper i automatisk backup?"),
            onDismiss = { showBackupThumbnailArchiveWarning = false },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showBackupThumbnailArchiveWarning = false }
                )
                StockPrimaryButton(
                    text = stockText("Enable", "Aktivera"),
                    enabled = archiveEstimate != null,
                    onClick = {
                        vm.updateBackupThumbnailArchiveEnabled(true)
                        showBackupThumbnailArchiveWarning = false
                    }
                )
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stockText(
                        "Mirrors cached holding logos into your automatic backup folder so they stay available offline.",
                        "Speglar sparade bolagslogotyper i din automatiska backupmapp så att de finns kvar offline."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when (val estimate = archiveEstimate) {
                        null -> stockText("Calculating storage requirement...", "Beräknar lagringsutrymme...")
                        else -> stockText(
                            "Estimated size for ${estimate.entryCount} holdings: ${formatStorageSize(estimate.estimatedTotalBytes)}.",
                            "Uppskattad storlek för ${estimate.entryCount} innehav: ${formatStorageSize(estimate.estimatedTotalBytes)}."
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                archiveEstimate?.let { estimate ->
                    if (estimate.storedCount > 0) {
                        Text(
                            text = stockText(
                                "${estimate.storedCount} logo backups are already stored in this folder.",
                                "${estimate.storedCount} logotyper finns redan sparade i denna mapp."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    thumbnailPreview?.let { preview ->
        ThumbnailPreviewDialog(
            thumbnailUrl = preview.thumbnailUrl,
            contentDescription = preview.contentDescription,
            obscure = vm.incognitoModeEnabled,
            onOpenInBrowser = {
                vm.openThumbnailPreviewInBrowser(preview.code)
                screenScope.launch {
                    delay(220L)
                    if (thumbnailPreview?.code == preview.code) {
                        thumbnailPreview = null
                    }
                }
            },
            onDismiss = { thumbnailPreview = null }
        )
    }

    if (vm.errorDialogMessage != null) {
        AlertDialog(
            onDismissRequest = vm::dismissErrorDialog,
            title = { Text("Error") },
            text = { Text(vm.errorDialogMessage.orEmpty()) },
            confirmButton = {
                TextButton(onClick = vm::dismissErrorDialog) {
                    Text("OK")
                }
            }
        )
    }

    if (vm.infoDialogMessage != null) {
        AlertDialog(
            onDismissRequest = vm::dismissInfoDialog,
            title = { Text("Info") },
            text = { Text(vm.infoDialogMessage.orEmpty()) },
            confirmButton = {
                TextButton(onClick = vm::dismissInfoDialog) {
                    Text("OK")
                }
            }
        )
    }

    if (showEnableGalleryNeedsThumbnailsPrompt) {
        AlertDialog(
            onDismissRequest = { showEnableGalleryNeedsThumbnailsPrompt = false },
            title = { Text("Enable thumbnails first?") },
            text = {
                Text("To use Pure Gallery Mode you must turn on thumbnails. Do you wish to proceed?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEnableGalleryNeedsThumbnailsPrompt = false
                        if (!vm.showThumbnails) {
                            vm.toggleThumbnailsEnabled()
                        }
                        val pendingMode = pendingEntryLayoutApplyMode
                        if (pendingMode != null) {
                            vm.applyEntryLayout(
                                modeGallery = pendingMode,
                                columns = pendingEntryLayoutApplyColumns
                            )
                            pendingEntryLayoutApplyMode = null
                        } else if (!vm.pureGalleryMode) {
                            vm.togglePureGalleryMode()
                        }
                    }
                ) {
                    Text("Yes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEnableGalleryNeedsThumbnailsPrompt = false
                        pendingEntryLayoutApplyMode = null
                    }
                ) {
                    Text("No")
                }
            }
        )
    }

    if (showDisableThumbnailsForGalleryPrompt) {
        AlertDialog(
            onDismissRequest = { showDisableThumbnailsForGalleryPrompt = false },
            title = { Text("Disable gallery mode too?") },
            text = {
                Text("Pure Gallery Mode requires thumbnails. Turning thumbnails off will also turn off Pure Gallery Mode. Do you want to proceed?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisableThumbnailsForGalleryPrompt = false
                        if (vm.pureGalleryMode) {
                            vm.togglePureGalleryMode()
                        }
                        if (vm.showThumbnails) {
                            vm.toggleThumbnailsEnabled()
                        }
                    }
                ) {
                    Text("Yes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableThumbnailsForGalleryPrompt = false }) {
                    Text("No")
                }
            }
        )
    }

    if (showEntryLayoutDialog) {
        var draftModeGallery by remember(showEntryLayoutDialog) { mutableStateOf(vm.pureGalleryMode) }
        var draftColumnsFloat by remember(showEntryLayoutDialog) { mutableStateOf(vm.galleryColumns.toFloat()) }
        val draftColumns = draftColumnsFloat.roundToInt().coerceIn(1, 10)
        val modeLabel = if (draftModeGallery) stockText("Grid", "Rutnät") else stockText("List", "Lista")

        StockDialogShell(
            title = stockText("Holdings layout", "Innehavslayout"),
            onDismiss = { showEntryLayoutDialog = false },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showEntryLayoutDialog = false }
                )
                StockPrimaryButton(
                    text = stockText("Apply", "Använd"),
                    onClick = {
                        if (draftModeGallery && !vm.showThumbnails) {
                            pendingEntryLayoutApplyMode = true
                            pendingEntryLayoutApplyColumns = draftColumns
                            showEntryLayoutDialog = false
                            showEnableGalleryNeedsThumbnailsPrompt = true
                        } else {
                            vm.applyEntryLayout(
                                modeGallery = draftModeGallery,
                                columns = draftColumns
                            )
                            showEntryLayoutDialog = false
                        }
                    }
                )
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stockText("Mode", "Läge"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StockHomeChoice(
                        text = stockText("List", "Lista"),
                        selected = !draftModeGallery,
                        onClick = { draftModeGallery = false }
                    )
                    StockHomeChoice(
                        text = stockText("Grid", "Rutnät"),
                        selected = draftModeGallery,
                        onClick = { draftModeGallery = true }
                    )
                }

                Text(
                    text = "${stockText("Preview", "Förhandsvisning")} ($modeLabel)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                val previewEntries = vm.entryLayoutPreviewSamples
                if (previewEntries.isEmpty()) {
                    Text(
                        text = stockText("No saved holdings to preview.", "Inga sparade innehav att förhandsvisa."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val clampedColumns = draftColumns.coerceAtLeast(1)
                    val shownEntries = previewEntries.take(minOf(previewEntries.size, clampedColumns))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        shownEntries.forEach { sample ->
                            Card(
                                shape = StockShapes.Small,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (draftModeGallery) {
                                    ThumbnailImage(
                                        thumbnailUrl = sample.thumbnailUrl,
                                        backupCode = sample.code,
                                        contentDescription = sample.title,
                                        obscure = vm.incognitoModeEnabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(74.dp)
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = sample.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = vm.stockTickerLabelForCode(sample.code),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (shownEntries.size < clampedColumns) {
                            repeat(clampedColumns - shownEntries.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Text(
                    text = stockText("Columns: $draftColumns", "Kolumner: $draftColumns"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = draftColumnsFloat,
                    onValueChange = { draftColumnsFloat = it.coerceIn(1f, 10f) },
                    valueRange = 1f..10f
                )
            }
        }
    }

    if (showEnableAppLockDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        var useBiometric by remember { mutableStateOf(true) }
        var validationMessage by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEnableAppLockDialog = false },
            title = { Text("Enable App Lock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(20) },
                        label = { Text("PIN (max 20 digits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it.filter { ch -> ch.isDigit() }.take(20) },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Biometric unlock",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { useBiometric = !useBiometric }) {
                            Text(if (useBiometric) "On" else "Off")
                        }
                    }
                    Text(
                        text = "Unlock opens immediately once the full correct PIN is entered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    validationMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinInput != confirmInput) {
                            validationMessage = "PIN values do not match."
                            return@TextButton
                        }
                        val error = vm.setOrChangeAppLockPin(pinInput, enableIfDisabled = true)
                        if (error != null) {
                            validationMessage = error
                            return@TextButton
                        }
                        vm.chooseAppLockBiometricEnabled(useBiometric)
                        showEnableAppLockDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableAppLockDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showChangePinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        var validationMessage by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Change App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(20) },
                        label = { Text("New PIN (max 20 digits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it.filter { ch -> ch.isDigit() }.take(20) },
                        label = { Text("Confirm new PIN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    validationMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinInput != confirmInput) {
                            validationMessage = "PIN values do not match."
                            return@TextButton
                        }
                        val error = vm.setOrChangeAppLockPin(pinInput, enableIfDisabled = false)
                        if (error != null) {
                            validationMessage = error
                            return@TextButton
                        }
                        showChangePinDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDisableAppLockPrompt) {
        AlertDialog(
            onDismissRequest = { showDisableAppLockPrompt = false },
            title = { Text("Disable App Lock?") },
            text = {
                Text("This removes PIN and biometric protection until you set it up again.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.disableAppLock()
                        showDisableAppLockPrompt = false
                    }
                ) {
                    Text("Disable")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableAppLockPrompt = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRefetchAllPrompt) {
        StockDialogShell(
            title = stockText("Refresh all holdings", "Uppdatera alla innehav"),
            onDismiss = {
                showRefetchAllPrompt = false
                vm.setStatus("Re-fetch all cancelled.")
            },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = {
                        showRefetchAllPrompt = false
                        vm.setStatus("Re-fetch all cancelled.")
                    }
                )
                StockPrimaryButton(
                    text = stockText("Start", "Starta"),
                    onClick = {
                        showRefetchAllPrompt = false
                        vm.refetchAllEntries()
                    }
                )
            }
        ) {
            Text(
                text = stockText(
                    "This re-fetches quotes, history, and company details for every saved holding. It may take a moment with a large portfolio.",
                    "Detta hämtar nya kurser, historik och bolagsdata för alla sparade innehav. Det kan ta en liten stund med många innehav."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    vm.stockCollectionPromptState?.let { prompt ->
        var newCollectionName by remember(prompt.code, prompt.currentCollection) { mutableStateOf("") }
        StockDialogShell(
            title = stockText("Choose collection", "Välj samling"),
            subtitle = stockText(
                "Move ${vm.stockTickerLabelForCode(prompt.code)} into one of your collections.",
                "Flytta ${vm.stockTickerLabelForCode(prompt.code)} till en av dina samlingar."
            ),
            onDismiss = vm::dismissStockCollectionPrompt,
            maxHeight = configuration.screenHeightDp.dp * 0.72f
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vm.stockCollectionChoices().forEach { collectionName ->
                    StockDialogOptionRow(
                        label = stockCollectionLabel(collectionName),
                        selected = collectionName == prompt.currentCollection,
                        onClick = { vm.assignStockToCollection(prompt.code, collectionName) }
                    )
                }
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text(stockText("New collection", "Ny samling")) },
                    shape = StockShapes.Control,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    StockTonalButton(
                        text = stockText("Create & move", "Skapa och flytta"),
                        enabled = newCollectionName.trim().isNotEmpty(),
                        onClick = {
                            val error = vm.ensureStockCollection(newCollectionName)
                            if (error == null) {
                                vm.assignStockToCollection(prompt.code, newCollectionName)
                                newCollectionName = ""
                            } else {
                                vm.setStatus(error)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        StockDialogShell(
            title = stockText("Delete holding", "Ta bort innehav"),
            onDismiss = { showDeleteConfirm = false },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = { showDeleteConfirm = false }
                )
                StockOutlinedButton(
                    text = stockText("Delete", "Ta bort"),
                    destructive = true,
                    onClick = {
                        showDeleteConfirm = false
                        vm.deleteSelected()
                    }
                )
            }
        ) {
            Text(
                text = vm.selectedCode?.let {
                    val stockLabel = vm.stockTickerLabelForCode(it)
                    stockText(
                        "Delete $stockLabel and its saved transactions from your portfolio?",
                        "Ta bort $stockLabel och dess sparade transaktioner från din portfölj?"
                    )
                } ?: stockText("Select a holding first.", "Välj ett innehav först."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showRefetchConfirm) {
        val code = pendingRefetchCode
        val tickerLabel = code?.let(vm::stockTickerLabelForCode)
        StockDialogShell(
            title = stockText("Refresh holding", "Uppdatera innehav"),
            onDismiss = {
                showRefetchConfirm = false
                pendingRefetchCode = null
            },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = {
                        showRefetchConfirm = false
                        pendingRefetchCode = null
                    }
                )
                StockPrimaryButton(
                    text = stockText("Refresh", "Uppdatera"),
                    enabled = code != null,
                    onClick = {
                        val current = pendingRefetchCode
                        showRefetchConfirm = false
                        pendingRefetchCode = null
                        if (current != null) {
                            vm.refetchCode(current)
                        }
                    }
                )
            }
        ) {
            Text(
                text = tickerLabel?.let {
                    stockText("Refresh quote, history, and company info for $it?", "Hämta ny kurs, historik och bolagsdata för $it?")
                } ?: stockText("No holding selected.", "Inget innehav valt."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showClearAllPrompt) {
        StockDialogShell(
            title = stockText("Clear all holdings", "Rensa alla innehav"),
            onDismiss = {
                showClearAllPrompt = false
                vm.setStatus("Clear all cancelled.")
            }
        ) {
            Text(
                text = stockText(
                    "Do you want to export a copy before clearing all saved holdings?",
                    "Vill du exportera en kopia innan du rensar alla sparade innehav?"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockPrimaryButton(
                    text = stockText("Export first, then clear", "Exportera först och rensa"),
                    onClick = {
                        showClearAllPrompt = false
                        pendingClearAfterExport = true
                        stockBackupExportLauncher.launch(StockBackupFormat.defaultBackupFilename())
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                StockOutlinedButton(
                    text = stockText("Clear without exporting", "Rensa utan export"),
                    destructive = true,
                    onClick = {
                        showClearAllPrompt = false
                        showClearUnsafePrompt = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = {
                        showClearAllPrompt = false
                        vm.setStatus("Clear all cancelled.")
                    },
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }

    if (showClearUnsafePrompt) {
        StockDialogShell(
            title = stockText("Proceed without export?", "Fortsätt utan export?"),
            onDismiss = {
                showClearUnsafePrompt = false
                vm.setStatus("Clear all cancelled.")
            },
            footer = {
                StockInlineTextButton(
                    text = stockText("Cancel", "Avbryt"),
                    onClick = {
                        showClearUnsafePrompt = false
                        vm.setStatus("Clear all cancelled.")
                    }
                )
                StockOutlinedButton(
                    text = stockText("Clear all", "Rensa allt"),
                    destructive = true,
                    onClick = {
                        showClearUnsafePrompt = false
                        vm.clearAllWithoutExport()
                    }
                )
            }
        ) {
            Text(
                text = stockText(
                    "Clearing without exporting will permanently remove your current holdings and cannot be undone.",
                    "Att rensa utan export tar bort dina nuvarande innehav permanent och kan inte ångras."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CenterAlignedTopAppBar(
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground
            ),
            title = {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .pointerInput(showSettingsTab, vm.incognitoModeEnabled) {
                            detectTapGestures(
                                onPress = {
                                    screenScope.launch {
                                        rootListState.scrollToItem(0)
                                    }
                                    tryAwaitRelease()
                                },
                                onDoubleTap = {
                                    vm.onHeaderTitleDoubleTap()
                                }
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val topBarTitleText = when {
                        showSettingsTab -> stockText("Settings", "Inställningar")
                        stockDetailHoldingId != null ->
                            if (vm.incognitoModeEnabled) "••••" else vm.stockTickerLabelForCode(stockDetailHoldingId!!)
                        stockMarketIndexSymbol != null ->
                            vm.stockMarketIndices.firstOrNull {
                                it.symbol.equals(stockMarketIndexSymbol, ignoreCase = true)
                            }?.shortName ?: stockMarketIndexSymbol!!
                        stockMarketPreviewTarget != null ->
                            stockMarketPreviewTarget!!.displaySymbol
                        else -> APP_TITLE
                    }
                    AnimatedContent(
                        targetState = topBarTitleText,
                        transitionSpec = {
                            fadeIn(tween(160, delayMillis = 35, easing = FastOutSlowInEasing))
                                .togetherWith(fadeOut(tween(90, easing = FastOutLinearInEasing)))
                        },
                        label = "top-bar-title"
                    ) { titleText ->
                        Text(
                            text = titleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                val showBackArrow = !showSettingsTab && (
                    stockDetailHoldingId != null ||
                        stockMarketIndexSymbol != null ||
                        stockMarketPreviewTarget != null
                    )
                AnimatedContent(
                    targetState = showBackArrow,
                    transitionSpec = {
                        fadeIn(tween(150, delayMillis = 30))
                            .togetherWith(fadeOut(tween(90)))
                    },
                    label = "top-bar-nav-icon"
                ) { isBack ->
                    if (isBack) {
                        IconButton(
                            onClick = {
                                when {
                                    stockDetailHoldingId != null -> stockDetailHoldingId = null
                                    stockMarketIndexSymbol != null -> stockMarketIndexSymbol = null
                                    stockMarketPreviewTarget != null -> stockMarketPreviewTarget = null
                                }
                            },
                            modifier = Modifier.padding(start = 8.dp)
                        ) {
                            StockGlyph(StockNavIcon.Back, description = stockText("Back", "Tillbaka"))
                        }
                    } else {
                        ThemeToggleWithAccentPicker(
                            themeMode = vm.themeMode,
                            accentMode = vm.accentMode,
                            incognitoModeEnabled = vm.incognitoModeEnabled,
                            onCycleThemeMode = vm::cycleThemeMode,
                            onAccentModeSelected = vm::chooseAccentMode,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            },
            actions = {
                val settingsActionDesc = if (showSettingsTab) {
                    stockText("Close settings", "Stäng inställningar")
                } else {
                    stockText("Open settings", "Öppna inställningar")
                }
                IconButton(
                    onClick = {
                        val next = !showSettingsTab
                        showSettingsTab = next
                        if (next) {
                            stockSettingsCategory = null
                            stockSettingsQuery = ""
                        }
                    },
                    modifier = Modifier.padding(end = 8.dp).semantics {
                        contentDescription = settingsActionDesc
                    }
                ) {
                    StockGlyph(
                        icon = if (showSettingsTab) StockNavIcon.Close else StockNavIcon.Settings,
                        size = 22.dp,
                        description = settingsActionDesc
                    )
                }
            }
        )

        AnimatedContent(
            targetState = showSettingsTab,
            transitionSpec = {
                (fadeIn(tween(195, delayMillis = 50, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.986f, animationSpec = tween(210, delayMillis = 50, easing = FastOutSlowInEasing)))
                    .togetherWith(
                        fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                            scaleOut(targetScale = 0.992f, animationSpec = tween(110, easing = FastOutLinearInEasing))
                    )
            },
            label = "stock-root-scene",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { inSettings ->
            if (!inSettings) {
                StockHomeWorkspace(
                    vm = vm,
                    activeTab = stockActiveTab,
                    onSelectTab = { stockActiveTab = it },
                    detailHoldingId = stockDetailHoldingId,
                    marketIndexSymbol = stockMarketIndexSymbol,
                    marketPreviewTarget = stockMarketPreviewTarget,
                    selectedAllocationHoldingId = selectedStockAllocationHoldingId,
                    onSelectAllocationHoldingId = { selectedStockAllocationHoldingId = it },
                    selectedEntryDownloaded = false,
                    actions = StockHomeActions(
                        onOpenHoldingDetail = { holdingId ->
                            vm.selectEntry(holdingId)
                            stockMarketIndexSymbol = null
                            stockMarketPreviewTarget = null
                            stockDetailHoldingId = holdingId
                        },
                        onCloseHoldingDetail = { stockDetailHoldingId = null },
                        onOpenMarketIndex = { quote ->
                            stockDetailHoldingId = null
                            stockMarketPreviewTarget = null
                            stockMarketIndexSymbol = quote.symbol
                        },
                        onCloseMarketIndex = { stockMarketIndexSymbol = null },
                        onOpenMarketPreview = { target ->
                            stockDetailHoldingId = null
                            stockMarketIndexSymbol = null
                            stockMarketPreviewTarget = target
                        },
                        onCloseMarketPreview = { stockMarketPreviewTarget = null },
                        onOpenAllocationBreakdown = { showStockAllocationDialog = true },
                        onChooseCurrency = { showStockCurrencyDialog = true },
                        onOpenAddCash = {
                            createCashCurrency = vm.stockDisplayCurrency.currencyCode ?: createCashCurrency.ifBlank { "SEK" }
                            createCashLabel = ""
                            createCashSource = ""
                            createCashDescription = ""
                            createCashAmount = ""
                            createCashInterestEnabled = false
                            createCashInterestRateInput = "0"
                            createCashInterestCadence = CashInterestCadence.YEARLY
                            createCashInterestCompound = true
                            createCashStartDateInput = LocalDate.now().toString()
                            createCashError = null
                            showCreateCashDialog = true
                        },
                        onOpenBatchImport = {
                            importLauncher.launch(arrayOf("text/csv", "application/csv", "text/plain", "*/*"))
                        },
                        onOpenPersonalization = { showPersonalizationDialog = true },
                        onOpenLayoutDialog = {
                            vm.loadEntryLayoutPreviewSamples()
                            showEntryLayoutDialog = true
                        },
                        onRequestRefetchAll = { showRefetchAllPrompt = true },
                        onRequestRefetchHolding = { code ->
                            pendingRefetchCode = code
                            showRefetchConfirm = true
                        },
                        onRequestDeleteHolding = { code ->
                            if (vm.selectedCode != code) {
                                vm.selectEntry(code)
                            }
                            showDeleteConfirm = true
                        },
                        onPickCustomThumbnail = { code ->
                            pendingCustomThumbnailCode = code
                            stockCustomImageLauncher.launch(arrayOf("image/*"))
                        },
                        onOpenThumbnailPreview = { code, url, description ->
                            thumbnailPreview = ThumbnailPreviewState(
                                code = code,
                                thumbnailUrl = url,
                                contentDescription = description
                            )
                        },
                        onLongPressHoldingCollection = { code ->
                            vm.requestStockCollectionPickerForUi(code)
                        },
                        onDownloadAction = {},
                        onRedownloadAction = {}
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = rootListState,
                    contentPadding = PaddingValues(horizontal = StockSpacing.ScreenHorizontal, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "stock-settings") {
                        StockSettingsScreen(
                            vm = vm,
                            active = stockSettingsCategory,
                            query = stockSettingsQuery,
                            onQuery = { stockSettingsQuery = it },
                            onBack = ::backFromStockSettings,
                            onCategory = {
                                stockSettingsCategory = it
                                screenScope.launch { rootListState.scrollToItem(0) }
                            },
                            actions = StockSettingsActions(
                                showLayout = {
                                    vm.loadEntryLayoutPreviewSamples()
                                    showEntryLayoutDialog = true
                                },
                                toggleThumbnails = {
                                    if (vm.showThumbnails && vm.pureGalleryMode) {
                                        showDisableThumbnailsForGalleryPrompt = true
                                    } else {
                                        vm.toggleThumbnailsEnabled()
                                    }
                                },
                                showPersonalization = { showPersonalizationDialog = true },
                                chooseCurrency = { showStockCurrencyDialog = true },
                                chooseTransactionCurrency = { showStockTransactionCurrencyDialog = true },
                                chooseTransactionLayout = { showStockTransactionLayoutDialog = true },
                                chooseBackupFolder = { backupFolderLauncher.launch(null) },
                                importCsv = {
                                    importLauncher.launch(arrayOf("text/csv", "application/csv", "text/plain", "*/*"))
                                },
                                exportCsv = { csvExportLauncher.launch(vm.defaultCsvExportFilename()) },
                                restorePortfolio = {
                                    stockBackupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                },
                                restoreRecovery = { vm.previewStockBackup(null) },
                                exportPortfolio = {
                                    stockBackupExportLauncher.launch(StockBackupFormat.defaultBackupFilename())
                                },
                                toggleThumbnailBackup = {
                                    if (vm.backupThumbnailArchiveEnabled) {
                                        vm.updateBackupThumbnailArchiveEnabled(false)
                                    } else {
                                        showBackupThumbnailArchiveWarning = true
                                    }
                                },
                                toggleAppLock = {
                                    if (vm.appLockEnabled) showDisableAppLockPrompt = true
                                    else showEnableAppLockDialog = true
                                },
                                changePin = { showChangePinDialog = true },
                                refetchAll = { showRefetchAllPrompt = true },
                                clearAll = { showClearAllPrompt = true }
                            )
                        )
                    }
                }
            }
        }
    }
}

