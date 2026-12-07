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


data class TagRouteRef(
    val name: String,
    val type: String
)

data class LocalDuplicateSeed(
    val code: Int,
    val titleKey: String,
    val numPages: Int,
    val uploadDate: String,
    val mediaId: Long,
    val creatorKeys: Set<String>,
    val tagKeys: Set<String>,
    val artistKeys: Set<String> = emptySet(),
    val groupKeys: Set<String> = emptySet(),
    val thumbnailUrl: String = ""
)


private fun normalizeDuplicateTitleKey(raw: String): String {
    return raw
        .trim()
        .lowercase(Locale.US)
        .replace("&", " and ")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}



class StockTrackerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val stockRepository = StockRepository()

    internal suspend fun fetchExtendedStockQuote(symbol: String) = stockRepository.fetchExtendedQuote(symbol)

    internal suspend fun fetchStockValuationHistory(symbol: String) = stockRepository.fetchValuationHistory(symbol)

    internal suspend fun fetchStockFinancialHistory(symbol: String) = stockRepository.fetchFinancialHistory(symbol)

    private val stockLocalStore = StockLocalStore(application)

    private val stockBackupArchive = StockBackupFiles(application, stockLocalStore)

    private var pendingStockBackup: StockPortfolioBackup? = null

    private var stockPortfolioGeneration = 0L

    internal var stockBackupBusy by mutableStateOf(false)
        private set

    internal var stockBackupPreview by mutableStateOf<StockBackupRestorePreview?>(null)
        private set

    internal var hasStockBackupRecovery by mutableStateOf(stockBackupArchive.hasRecoveryCopy())
        private set

    val isStockMode = true


    var themeMode by mutableStateOf(loadThemeMode())
        private set

    var stockExtraDark by mutableStateOf(prefs.getBoolean(KEY_STOCK_EXTRA_DARK, false))
        private set

    var accentMode by mutableStateOf(loadAccentMode())
        private set

    var showThumbnails by mutableStateOf(loadShowThumbnails())
        private set

    var pureGalleryMode by mutableStateOf(loadPureGalleryMode())
        private set

    var galleryColumns by mutableStateOf(loadGalleryColumns())
        private set

    var stockDisplayCurrency by mutableStateOf(loadStockDisplayCurrency())
        private set

    var stockTransactionCurrency by mutableStateOf(loadStockTransactionCurrency())
        private set

    var stockTransactionLayoutMode by mutableStateOf(loadStockTransactionLayoutMode())
        private set

    var stockTagBreakdownMode by mutableStateOf(loadStockTagBreakdownMode())
        private set

    var stockChartRange by mutableStateOf(loadStockChartRange())
        private set

    var stockOverviewPercentMode by mutableStateOf(loadStockOverviewPercentMode())
        private set

    var stockEntrySortRange by mutableStateOf(loadStockEntrySortRange())
        private set

    var stockMarketIndices by mutableStateOf<List<MarketIndexQuote>>(emptyList())
        private set

    var stockMarketIndicesLoading by mutableStateOf(false)
        private set

    var selectedMarketIndexSymbols by mutableStateOf(
        com.roinur.stocktracker.data.market.MarketIndexCatalog.DEFAULT_INDICES.map { it.symbol }
    )
        private set

    private var marketIndicesRequestGeneration = 0L

    var stockQuickRefreshing by mutableStateOf(false)
        private set

    var stockRefetchingCode by mutableStateOf<Int?>(null)
        private set

    var stockPortfolioIntradayHistory by mutableStateOf<List<StockHistoricalPoint>>(emptyList())
        private set

    var stockPortfolioIntradayRange by mutableStateOf<StockChartRange?>(null)
        private set

    private var lastStockQuickRefreshEpochMs: Long = 0L

    private data class CachedIntradaySeries(val fetchedAtMs: Long, val points: List<StockHistoricalPoint>)

    private val intraday5mCache = java.util.concurrent.ConcurrentHashMap<String, CachedIntradaySeries>()

    private val intraday15mCache = java.util.concurrent.ConcurrentHashMap<String, CachedIntradaySeries>()

    private val intraday1hCache = java.util.concurrent.ConcurrentHashMap<String, CachedIntradaySeries>()

    private var portfolioIntradayJob: Job? = null

    private var marketIndicesLoadedOnce = false

    var pendingYahooCsvImportPrompt by mutableStateOf<PendingYahooCsvImportPrompt?>(null)
        private set

    private var pendingYahooCsvImportPayload: Pair<YahooPortfolioCsvPayload, Long>? = null

    private var stockCustomCollections by mutableStateOf(loadStockCustomCollections())

    var stockCollectionCycleOrder by mutableStateOf(defaultStockCollectionCycle())
        private set

    var activeStockCollection by mutableStateOf(STOCK_COLLECTION_SHOW_ALL)
        private set

    var autoBackupTreeUri by mutableStateOf(loadAutoBackupTreeUri())
        private set

    var lastAutoBackupEpochMs by mutableStateOf(loadLastAutoBackupEpochMs())
        private set

    var backupThumbnailArchiveEnabled by mutableStateOf(loadBackupThumbnailArchiveEnabled())
        private set

    var desktopBridgeEnabled by mutableStateOf(loadDesktopBridgeEnabled())
        private set

    var desktopBridgePort by mutableStateOf(loadDesktopBridgePort())
        private set

    var desktopBridgeRunning by mutableStateOf(false)
        private set

    var desktopBridgeUrl by mutableStateOf("")
        private set

    var desktopBridgeChallengeCode by mutableStateOf("--")
        private set

    var desktopBridgeScreenBlackout by mutableStateOf(false)
        private set

    var incognitoModeEnabled by mutableStateOf(loadIncognitoMode())
        private set

    var appLockEnabled by mutableStateOf(loadAppLockEnabled())
        private set

    var appLockBiometricEnabled by mutableStateOf(loadAppLockBiometricEnabled())
        private set

    var appLocked by mutableStateOf(false)
        private set

    var appLockNonce by mutableStateOf(0L)
        private set

    var incognitoToggleAuthPending by mutableStateOf(false)
        private set

    var incognitoToggleAuthNonce by mutableStateOf(0L)
        private set

    private var appLockPinHash: String = loadAppLockPinHash()

    private var appLockPinSalt: String = loadAppLockPinSalt()

    private var appLockGraceUntilMs: Long = loadAppLockGraceUntilMs()


    var codeInput by mutableStateOf("")
        private set

    var entrySearch by mutableStateOf("")
        private set

    var statusMessage by mutableStateOf("Ready.")
        private set


    var entries by mutableStateOf<List<EntryRow>>(emptyList())
        private set

    var stockPortfolioSummary by mutableStateOf<StockPortfolioSummary?>(null)
        private set

    var stockPortfolioHistory by mutableStateOf<List<StockPortfolioPoint>>(emptyList())
        private set

    var suggestedEntriesCollapsed by mutableStateOf(true)
        private set

    var tags by mutableStateOf<List<TagCountRow>>(emptyList())
        private set

    var entryLayoutPreviewSamples by mutableStateOf<List<EntryRow>>(emptyList())
        private set

    var savedStats by mutableStateOf(SavedStats(0, 0, 0, 0))
        private set

    val activeTagFilterIds = mutableStateListOf<Long>()

    var selectedCode by mutableStateOf<Int?>(null)
        private set

    var selectedDetail by mutableStateOf<EntryDetail?>(null)
        private set

    var stockCollectionPromptState by mutableStateOf<StockCollectionPromptState?>(null)
        private set

    var selectedSeriesNeighbors by mutableStateOf(SeriesNeighbors())
        private set

    var stockHoldingsSectionOrder by mutableStateOf(loadStockHoldingsSectionOrder())
        private set

    var defaultEntrySortField by mutableStateOf(loadDefaultEntrySortField())
        private set

    var defaultEntrySortDirection by mutableStateOf(loadDefaultEntrySortDirection(defaultEntrySortField))
        private set

    var sortField by mutableStateOf<EntrySortField?>(defaultEntrySortField)
        private set

    var sortDirection by mutableStateOf(defaultEntrySortDirection)
        private set

    var defaultTagSortField by mutableStateOf(loadDefaultTagSortField())
        private set

    var defaultTagSortDirection by mutableStateOf(loadDefaultTagSortDirection(defaultTagSortField))
        private set

    var tagSortField by mutableStateOf(defaultTagSortField)
        private set

    var tagSortDirection by mutableStateOf(defaultTagSortDirection)
        private set

    var entryPinPriorityEnabled by mutableStateOf(loadEntryPinPriorityEnabled())
        private set


    var entriesCardCollapsed by mutableStateOf(true)
        private set

    var infoDialogMessage by mutableStateOf<String?>(null)
        private set

    var errorDialogMessage by mutableStateOf<String?>(null)
        private set

    var backupProgressState by mutableStateOf<BackupProgressState?>(null)
        private set

    private val tagNameCache = linkedMapOf<Long, String>()

    private val tagRouteCache = linkedMapOf<Long, TagRouteRef>()

    var githubDemoModeEnabled by mutableStateOf(false)
        private set

    private var stashedRealHoldings: List<StockHolding>? = null

    private var stashedRealTransactions: List<StockTransaction>? = null

    private var stashedRealSnapshots: Map<String, StockSnapshot>? = null

    private var stashedRealActiveCollection: String? = null

    private var stashedRealDisplayCurrency: StockDisplayCurrency? = null

    private var stockHoldings by mutableStateOf<List<StockHolding>>(emptyList())

    private var stockSnapshots: Map<String, StockSnapshot> = emptyMap()

    private var stockTransactions: List<StockTransaction> = emptyList()

    private var stockSnapshotBackfillJob: Job? = null

    private val stockSnapshotBackfillAttempted = mutableSetOf<String>()

    private val autoBackupInFlight = AtomicBoolean(false)

    private val autoBackupPendingWhileInFlight = AtomicBoolean(false)

    private var continuousAutoBackupJob: Job? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private var lastAutoBackupAttemptMs: Long = 0L

    private val desktopBridgeServer by lazy {
        val context = getApplication<Application>().applicationContext
        val bridgeProvider = LocalStockBridgeDataProvider(
            appContext = context,
            repository = stockRepository,
            snapshotInputProvider = {
                val holdingsSnapshot = stockHoldings
                StockBridgeSnapshotInput(
                    holdings = holdingsSnapshot,
                    transactions = stockTransactions,
                    snapshots = resolvedStockSnapshotsForHoldings(holdingsSnapshot),
                    activeCollection = activeStockCollection,
                    availableCollections = stockCollectionCycleOrder,
                    preferredCurrency = stockDisplayCurrency.currencyCode,
                    exchangeRates = StockUiPreferencesState.exchangeRates,
                    cashInterestForHolding = ::cashInterestEarned,
                )
            }
        )
        DesktopBridgeServer(
            appContext = context,
            stockDataProvider = bridgeProvider,
            onScreenBlackoutChanged = { enabled ->
                mainHandler.post { desktopBridgeScreenBlackout = enabled }
            },
            onAccentModeChanged = { modeName ->
                mainHandler.post { chooseAccentModeFromBridge(modeName) }
            },
            onChallengeCodeChanged = { code ->
                mainHandler.post { desktopBridgeChallengeCode = code.ifBlank { "--" } }
            },
            currentAccentMode = { accentMode.name }
        )
    }

    private var pendingIncomingShareText: String? = null
    // Session-scoped "NEW" markers (in-memory only; reset on process restart).

    init {
        if (appLockEnabled && !isAppLockConfigured()) {
            appLockEnabled = false
            appLocked = false
            prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, false).apply()
        }
        if (pureGalleryMode && !showThumbnails) {
            showThumbnails = true
            prefs.edit().putBoolean(KEY_SHOW_THUMBNAILS, true).apply()
        }
        if (galleryColumns !in 1..10) {
            galleryColumns = galleryColumns.coerceIn(1, 10)
            prefs.edit().putInt(KEY_GALLERY_COLUMNS, galleryColumns).apply()
        }
        loadStockViewPreferences()
        applyStockUiPreferences()
        if (appLockEnabled && isAppLockConfigured()) {
            appLocked = System.currentTimeMillis() >= appLockGraceUntilMs
        } else {
            appLocked = false
        }
        refreshAll(null)
        // Always start a fresh app process with desktop bridge disabled.
        // Users must explicitly enable it each session.
        desktopBridgeEnabled = false
        desktopBridgeRunning = false
        desktopBridgeUrl = ""
        desktopBridgeChallengeCode = "--"
        desktopBridgeScreenBlackout = false
        prefs.edit().putBoolean(KEY_DESKTOP_BRIDGE_ENABLED, false).apply()
    }

    fun updateUnifiedInput(value: String) {
        val changed = codeInput != value || entrySearch != value
        codeInput = value
        entrySearch = value
        if (!changed) return
        loadEntries(selectedCode)
        loadTags()
    }


    fun updateEntrySearch(value: String) {
        if (isStockMode && value.trim().equals("github", ignoreCase = true)) {
            updateUnifiedInput("")
            toggleGitHubDemoMode()
            return
        }
        updateUnifiedInput(value)
    }


    fun toggleGitHubDemoMode() {
        if (!isStockMode) return
        if (!githubDemoModeEnabled) {
            stashedRealHoldings = stockHoldings
            stashedRealTransactions = stockTransactions
            stashedRealSnapshots = stockSnapshots
            stashedRealActiveCollection = activeStockCollection
            stashedRealDisplayCurrency = stockDisplayCurrency

            val demo = buildStockGitHubDemoDataset()
            githubDemoModeEnabled = true
            stockHoldings = demo.holdings
            stockTransactions = demo.transactions
            stockSnapshots = demo.snapshots
            activeStockCollection = STOCK_COLLECTION_SHOW_ALL
            stockDisplayCurrency = StockDisplayCurrency.USD
            StockUiPreferencesState.displayCurrency = StockDisplayCurrency.USD
            stockChartRange = StockChartRange.YEAR
            selectedCode = null
            selectedDetail = null
            activeTagFilterIds.clear()
            synchronizeHoldingsFromTransactions(persist = false)
            refreshStockCollections(selectCode = null, reload = false)
            setStatus("GitHub showcase mode enabled. Search 'github' again to restore your portfolio.")
        } else {
            val realHoldings = stashedRealHoldings
            val realTransactions = stashedRealTransactions
            val realSnapshots = stashedRealSnapshots
            val realCollection = stashedRealActiveCollection
            val realCurrency = stashedRealDisplayCurrency
            stashedRealHoldings = null
            stashedRealTransactions = null
            stashedRealSnapshots = null
            stashedRealActiveCollection = null
            stashedRealDisplayCurrency = null

            githubDemoModeEnabled = false
            if (realHoldings != null) stockHoldings = realHoldings
            if (realTransactions != null) stockTransactions = realTransactions
            if (realSnapshots != null) stockSnapshots = realSnapshots
            if (realCollection != null) activeStockCollection = realCollection
            if (realCurrency != null) {
                stockDisplayCurrency = realCurrency
                StockUiPreferencesState.displayCurrency = realCurrency
            }
            selectedCode = null
            selectedDetail = null
            activeTagFilterIds.clear()
            refreshStockCollections(selectCode = null, reload = realHoldings == null)
            setStatus("GitHub showcase mode disabled. Your portfolio has been restored.")
        }
    }


    fun setStatus(message: String) {
        statusMessage = message
    }


    private fun stockHoldingForCode(code: Int): StockHolding? {
        if (code <= 0) return null
        return stockHoldings.firstOrNull { it.id == code }
    }


    private fun stockSymbolForCode(code: Int): String? {
        return stockHoldingForCode(code)?.symbol
    }


    private fun isCashHolding(holding: StockHolding): Boolean {
        return isCashSymbol(holding.symbol)
    }


    private fun parseStoredUtcTimestamp(raw: String): LocalDateTime? {
        val value = raw.trim()
        if (value.isBlank()) return null
        return runCatching { LocalDateTime.parse(value, UTC_TIMESTAMP_FORMAT) }.getOrNull()
    }


    private fun cashAccruedAmountAt(holding: StockHolding, evaluationTime: LocalDateTime): Double {
        val principal = holding.buyPrice.coerceAtLeast(0.0)
        val ratePercent = holding.cashInterestRatePercent.coerceAtLeast(0.0)
        if (!isCashHolding(holding) || principal <= 0.0 || ratePercent <= 0.0) {
            return principal
        }
        val createdAt = parseStoredUtcTimestamp(holding.addedAt) ?: return principal
        if (!evaluationTime.isAfter(createdAt)) return principal
        val elapsedDays = java.time.Duration.between(createdAt, evaluationTime).toDays().coerceAtLeast(0L).toDouble()
        if (elapsedDays <= 0.0) return principal
        val annualRate = ratePercent / 100.0
        return when (holding.cashInterestCadence) {
            CashInterestCadence.MONTHLY -> {
                val elapsedMonths = elapsedDays / (365.25 / 12.0)
                if (holding.cashInterestCompound) {
                    principal * (1.0 + (annualRate / 12.0)).pow(elapsedMonths)
                } else {
                    principal * (1.0 + annualRate * (elapsedMonths / 12.0))
                }
            }
            CashInterestCadence.YEARLY -> {
                val elapsedYears = elapsedDays / 365.25
                if (holding.cashInterestCompound) {
                    principal * (1.0 + annualRate).pow(elapsedYears)
                } else {
                    principal * (1.0 + annualRate * elapsedYears)
                }
            }
        }.coerceAtLeast(0.0)
    }


    private fun cashAccruedAmount(holding: StockHolding): Double {
        return cashAccruedAmountAt(holding, LocalDateTime.now(ZoneOffset.UTC))
    }


    private fun cashInterestEarned(holding: StockHolding): Double {
        return (cashAccruedAmount(holding) - holding.buyPrice.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    }


    private fun buildCashHistory(holding: StockHolding, amount: Double): List<StockHistoricalPoint> {
        if (!isCashHolding(holding) || holding.cashInterestRatePercent <= 0.0) return emptyList()
        val start = parseStoredUtcTimestamp(holding.addedAt)?.toLocalDate() ?: LocalDate.now()
        val end = LocalDate.now(ZoneOffset.UTC)
        if (end.isBefore(start)) return emptyList()
        val points = mutableListOf<StockHistoricalPoint>()
        var cursor = start
        var index = 0
        val spanDays = java.time.temporal.ChronoUnit.DAYS.between(start, end)
        while (!cursor.isAfter(end)) {
            val value = if (cursor == end) {
                amount
            } else {
                cashAccruedAmountAt(holding, cursor.atTime(23, 59, 59))
            }
            points += StockHistoricalPoint(date = cursor, close = value.coerceAtLeast(0.0))
            cursor = when {
                spanDays > 730 -> cursor.plusMonths(1)
                else -> cursor.plusDays(1)
            }
            index += 1
            if (index > 1000) break
        }
        if (points.lastOrNull()?.date != end) {
            points += StockHistoricalPoint(date = end, close = amount.coerceAtLeast(0.0))
        }
        return points.distinctBy { it.date }.sortedBy { it.date }
    }


    private fun buildCashSnapshot(
        symbol: String,
        label: String,
        amount: Double,
        currency: String,
        history: List<StockHistoricalPoint> = emptyList(),
    ): StockSnapshot {
        return StockSnapshot(
            symbol = symbol,
            displaySymbol = label.ifBlank { "Cash" },
            name = label.ifBlank { "Cash" },
            logoUrl = null,
            price = amount.coerceAtLeast(0.0),
            changePercent = null,
            trailingPeRatio = null,
            forwardPeRatio = null,
            pegRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = null,
            sector = null,
            industry = null,
            country = null,
            exchange = null,
            currency = currency.trim().uppercase(Locale.US).ifBlank { "SEK" },
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = null,
            history = history,
            dividendHistory = emptyList(),
        )
    }


    private fun fallbackSnapshotForHolding(holding: StockHolding, baseSnapshot: StockSnapshot?): StockSnapshot {
        val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
        val currency = cashCurrencyFromSymbol(normalizedSymbol)
            ?: baseSnapshot?.currency
            ?: stockDisplayCurrency.currencyCode
            ?: "SEK"
        val price = when {
            isCashHolding(holding) -> cashAccruedAmount(holding)
            baseSnapshot != null -> baseSnapshot.price
            else -> holding.buyPrice.coerceAtLeast(0.0)
        }
        return StockSnapshot(
            symbol = normalizedSymbol,
            displaySymbol = when {
                isCashSymbol(normalizedSymbol) -> holding.companyName.ifBlank { "Cash" }
                StockRepository.looksLikeIsin(normalizedSymbol) -> normalizedSymbol
                else -> StockRepository.displayTicker(normalizedSymbol)
            },
            name = holding.companyName.ifBlank {
                if (isCashSymbol(normalizedSymbol)) "Cash" else StockRepository.displayTicker(normalizedSymbol)
            },
            logoUrl = holding.customThumbnailUrl.ifBlank {
                baseSnapshot?.logoUrl?.takeIf { it.isNotBlank() }
                    ?: StockRepository.resolveKnownFundLogoUrl(
                        name = baseSnapshot?.name ?: holding.companyName,
                        manager = baseSnapshot?.industry,
                        symbol = normalizedSymbol,
                    )
            },
            price = price,
            changePercent = baseSnapshot?.changePercent,
            trailingPeRatio = baseSnapshot?.trailingPeRatio,
            forwardPeRatio = baseSnapshot?.forwardPeRatio,
            pegRatio = baseSnapshot?.pegRatio,
            psRatio = baseSnapshot?.psRatio,
            analystTargetOneYear = baseSnapshot?.analystTargetOneYear,
            lastUpdateEpochSec = baseSnapshot?.lastUpdateEpochSec,
            sector = baseSnapshot?.sector,
            industry = baseSnapshot?.industry,
            country = baseSnapshot?.country,
            exchange = baseSnapshot?.exchange,
            currency = if (isCashHolding(holding)) currency else baseSnapshot?.currency,
            dividendPerShare = baseSnapshot?.dividendPerShare,
            exDividendDate = baseSnapshot?.exDividendDate,
            earningsDate = baseSnapshot?.earningsDate,
            history = baseSnapshot?.history.orEmpty(),
            dividendHistory = baseSnapshot?.dividendHistory.orEmpty(),
            earningsHistory = baseSnapshot?.earningsHistory.orEmpty(),
        )
    }


    private fun resolvedStockSnapshotForHolding(holding: StockHolding): StockSnapshot? {
        val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
        val baseSnapshot = stockSnapshots[normalizedSymbol]
        if (baseSnapshot == null && holding.customThumbnailUrl.isBlank() && !isCashHolding(holding)) {
            return null
        }
        if (isCashHolding(holding)) {
            val currency = cashCurrencyFromSymbol(holding.symbol)
                ?: baseSnapshot?.currency
                ?: stockDisplayCurrency.currencyCode
                ?: "SEK"
            return fallbackSnapshotForHolding(
                holding = holding,
                baseSnapshot = buildCashSnapshot(
                    symbol = holding.symbol,
                    label = holding.companyName,
                    amount = cashAccruedAmount(holding),
                    currency = currency,
                    history = buildCashHistory(holding, cashAccruedAmount(holding)),
                ).copy(
                    logoUrl = holding.customThumbnailUrl.ifBlank { baseSnapshot?.logoUrl }
                )
            )
        }
        return fallbackSnapshotForHolding(holding, baseSnapshot)
    }


    private fun resolvedStockSnapshotsForHoldings(holdings: List<StockHolding>): Map<String, StockSnapshot> {
        return holdings.mapNotNull { holding ->
            resolvedStockSnapshotForHolding(holding)?.let { snapshot ->
                StockRepository.normalizeSymbol(holding.symbol) to snapshot
            }
        }.toMap()
    }


    private fun targetCollectionForAddedSecurity(sharesInput: Double?): String {
        val positiveShares = (sharesInput ?: 0.0) > 0.0
        return when (activeStockCollection) {
            STOCK_COLLECTION_SHOW_ALL ->
                if (positiveShares) STOCK_COLLECTION_PORTFOLIO else STOCK_COLLECTION_WATCHLIST
            STOCK_COLLECTION_CASH ->
                if (positiveShares) STOCK_COLLECTION_PORTFOLIO else STOCK_COLLECTION_WATCHLIST
            else -> activeStockCollection
        }
    }


    fun stockTickerLabelForCode(code: Int): String {
        val holding = stockHoldingForCode(code)
        if (holding != null) {
            if (isCashHolding(holding)) {
                return holding.sourceName.ifBlank { holding.companyName.ifBlank { "Cash" } }
            }
            return stockSnapshotForCode(code)?.displaySymbol ?: StockRepository.displayTicker(holding.symbol)
        }
        return "stock $code"
    }


    private fun stockCollectionDisplayLabel(collectionId: String): String {
        return when (collectionId) {
            STOCK_COLLECTION_SHOW_ALL -> "Show All"
            STOCK_COLLECTION_PORTFOLIO -> STOCK_COLLECTION_PORTFOLIO
            STOCK_COLLECTION_WATCHLIST -> STOCK_COLLECTION_WATCHLIST
            STOCK_COLLECTION_FUNDS -> STOCK_COLLECTION_FUNDS
            STOCK_COLLECTION_CASH -> STOCK_COLLECTION_CASH
            else -> collectionId
        }
    }


    private fun isBuiltInStockCollection(collectionName: String): Boolean {
        return when (collectionName.trim()) {
            STOCK_COLLECTION_PORTFOLIO,
            STOCK_COLLECTION_WATCHLIST,
            STOCK_COLLECTION_FUNDS,
            STOCK_COLLECTION_CASH -> true
            else -> false
        }
    }


    private fun holdingMatchesActiveStockCollection(holding: StockHolding): Boolean {
        return activeStockCollection == STOCK_COLLECTION_SHOW_ALL ||
            normalizedHoldingCollectionName(holding) == activeStockCollection
    }


    private fun activeStockHoldings(): List<StockHolding> {
        return stockHoldings.filter(::holdingMatchesActiveStockCollection)
    }


    private fun activeStockTransactions(): List<StockTransaction> {
        val activeIds = activeStockHoldings().mapTo(linkedSetOf(), StockHolding::id)
        return stockTransactions.filter { it.holdingId in activeIds }
    }


    private fun activeStockHistoryAnchorDate(): LocalDate? {
        val activeIds = activeStockHoldings().mapTo(linkedSetOf(), StockHolding::id)
        return stockTransactions
            .asSequence()
            .filter { it.holdingId in activeIds }
            .map(StockTransaction::date)
            .minOrNull()
    }


    private fun recomputeStockPortfolioState() {
        val state = StockUiPreferencesState.computationCache.getOrComputeCollectionPortfolio(
            repository = stockRepository,
            allHoldings = stockHoldings,
            allTransactions = stockTransactions,
            rawSnapshots = stockSnapshots,
            collectionId = activeStockCollection,
            filteredHoldings = activeStockHoldings(),
            preferredCurrency = stockDisplayCurrency.currencyCode,
            exchangeRates = StockUiPreferencesState.exchangeRates,
            historicalExchangeRates = StockUiPreferencesState.historicalExchangeRates,
            isCashHolding = ::isCashHolding,
            cashAccruedAmount = ::cashAccruedAmount,
            cashInterestEarned = ::cashInterestEarned,
            resolveSnapshots = ::resolvedStockSnapshotsForHoldings,
        )
        stockPortfolioSummary = state.summary
        StockUiPreferencesState.transactionsByHoldingId = state.transactionsByHoldingId
        stockPortfolioHistory = state.history
    }


    private fun isFundHoldingOrSymbol(symbol: String, snapshot: StockSnapshot?): Boolean {
        return StockRepository.looksLikeIsin(symbol) ||
            StockRepository.looksLikeYahooFundTicker(symbol) ||
            snapshot?.exchange.equals("Fund", ignoreCase = true)
    }


    private fun normalizePersistedStockCollections() {
        val holdingIdsWithRealTrades = stockTransactions
            .asSequence()
            .filter { it.type == StockTransactionType.BUY || it.type == StockTransactionType.SELL }
            .mapTo(hashSetOf(), StockTransaction::holdingId)
        val normalizedHoldings = stockHoldings.map { holding ->
            val currentCollection = normalizedHoldingCollectionName(holding)
            val resolvedCollection = if (
                currentCollection == STOCK_COLLECTION_WATCHLIST &&
                holding.id in holdingIdsWithRealTrades
            ) {
                val snap = stockSnapshots[StockRepository.normalizeSymbol(holding.symbol)]
                if (isFundHoldingOrSymbol(holding.symbol, snap)) STOCK_COLLECTION_FUNDS else STOCK_COLLECTION_PORTFOLIO
            } else {
                currentCollection
            }
            holding.copy(collectionName = resolvedCollection)
        }
        val normalizedCustom = stockCustomCollections
            .mapNotNull(::normalizeStockCollectionName)
            .filterNot(::isBuiltInStockCollection)
            .distinct()
        val availableIds = buildList {
            add(STOCK_COLLECTION_SHOW_ALL)
            add(STOCK_COLLECTION_PORTFOLIO)
            add(STOCK_COLLECTION_WATCHLIST)
            add(STOCK_COLLECTION_FUNDS)
            add(STOCK_COLLECTION_CASH)
            addAll(normalizedCustom)
            addAll(normalizedHoldings.map(StockHolding::collectionName))
        }.distinct()
        val normalizedCycle = stockCollectionCycleOrder
            .mapNotNull {
                when {
                    it.equals(STOCK_COLLECTION_SHOW_ALL, ignoreCase = true) -> STOCK_COLLECTION_SHOW_ALL
                    it.equals(STOCK_COLLECTION_PORTFOLIO, ignoreCase = true) -> STOCK_COLLECTION_PORTFOLIO
                    it.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) -> STOCK_COLLECTION_WATCHLIST
                    it.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) -> STOCK_COLLECTION_FUNDS
                    it.equals(STOCK_COLLECTION_CASH, ignoreCase = true) -> STOCK_COLLECTION_CASH
                    else -> normalizeStockCollectionName(it)
                }
            }
            .filter { it in availableIds }
            .distinct()
            .ifEmpty { defaultStockCollectionCycle() }
        val normalizedActive = when {
            activeStockCollection in availableIds -> activeStockCollection
            else -> normalizedCycle.first()
        }

        if (normalizedHoldings != stockHoldings) {
            stockHoldings = normalizedHoldings
            stockLocalStore.saveHoldings(stockHoldings)
        }
        if (normalizedCustom != stockCustomCollections) {
            stockCustomCollections = normalizedCustom
            saveStockCustomCollections()
        }
        if (normalizedCycle != stockCollectionCycleOrder) {
            stockCollectionCycleOrder = normalizedCycle
            saveStockCollectionCycleOrder()
        }
        if (normalizedActive != activeStockCollection) {
            activeStockCollection = normalizedActive
            saveActiveStockCollection()
        }
    }


    private fun requestStockCollectionPicker(code: Int) {
        val holding = stockHoldingForCode(code) ?: return
        stockCollectionPromptState = StockCollectionPromptState(
            code = code,
            currentCollection = normalizedHoldingCollectionName(holding)
        )
    }


    fun dismissStockCollectionPrompt() {
        stockCollectionPromptState = null
    }


    fun assignStockToCollection(code: Int, rawCollectionName: String): String? {
        if (!isStockMode || code <= 0) return "Stock not found."
        val holding = stockHoldingForCode(code) ?: return "Stock not found."
        val collectionName = normalizeStockCollectionName(rawCollectionName)
            ?: return "Choose a valid collection."
        val nextHoldings = stockHoldings.map { current ->
            if (current.id == code) current.copy(collectionName = collectionName) else current
        }
        if (!isBuiltInStockCollection(collectionName)) {
            stockCustomCollections = (stockCustomCollections + collectionName).distinct()
            saveStockCustomCollections()
        }
        persistStockHoldings(nextHoldings)
        normalizePersistedStockCollections()
        refreshStockCollections(code)
        stockCollectionPromptState = null
        setStatus("Moved ${StockRepository.displayTicker(holding.symbol)} to ${stockCollectionDisplayLabel(collectionName)}.")
        return null
    }


    fun ensureStockCollection(rawCollectionName: String): String? {
        val collectionName = normalizeStockCollectionName(rawCollectionName)
            ?: return "Collection name cannot be empty."
        if (isBuiltInStockCollection(collectionName)) {
            return null
        }
        if (collectionName in stockCustomCollections) return null
        stockCustomCollections = (stockCustomCollections + collectionName).distinct()
        saveStockCustomCollections()
        stockCollectionCycleOrder = normalizedStockCollectionCycle(stockCollectionCycleOrder + collectionName)
        saveStockCollectionCycleOrder()
        setStatus("Created ${stockCollectionDisplayLabel(collectionName)}.")
        return null
    }


    private fun stockSnapshotForCode(code: Int): StockSnapshot? {
        val holding = stockHoldingForCode(code) ?: return null
        return resolvedStockSnapshotForHolding(holding)
    }


    private fun stockTransactionsForCode(code: Int): List<StockTransaction> {
        if (code <= 0) return emptyList()
        return stockTransactions
            .filter { it.holdingId == code }
            .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
    }


    private fun stockHoldingMetricsForCode(code: Int): StockHoldingMetrics? {
        val snapshot = stockSnapshotForCode(code)
        return stockRepository.computeHoldingMetrics(
            transactions = stockTransactionsForCode(code),
            dividendHistory = snapshot?.dividendHistory.orEmpty(),
        )
    }


    fun stockTransactionsForUi(code: Int): List<StockTransaction> {
        val snapshot = stockSnapshotForCode(code)
        return stockRepository.augmentTransactionsWithDividends(
            transactions = stockTransactionsForCode(code),
            dividendHistory = snapshot?.dividendHistory.orEmpty(),
        )
    }


    private fun stockHoldingRangePerformance(holding: StockHolding, snapshot: StockSnapshot?): Double? {
        if (snapshot == null) return null
        val historyPoints = stockHistoryPointsForRange(
            points = snapshot.history,
            range = stockEntrySortRange,
            anchorDate = stockTransactionsForCode(holding.id).minOfOrNull(StockTransaction::date)
        )
        return stockHistoryPercentChange(historyPoints)
            ?: if (stockEntrySortRange == StockChartRange.DAY) snapshot.changePercent else null
    }


    fun stockPortfolioActivityRowsForUi(): List<StockPortfolioActivityRow> {
        val activeHoldings = activeStockHoldings()
        return stockRepository.buildPortfolioActivityRows(
            holdings = activeHoldings,
            snapshots = resolvedStockSnapshotsForHoldings(activeHoldings),
            transactions = activeStockTransactions(),
        )
    }


    fun stockActiveHistoryAnchorDateForUi(): LocalDate? {
        return activeStockHistoryAnchorDate()
    }


    private fun stockDetailForCode(code: Int): EntryDetail? {
        val holding = stockHoldingForCode(code) ?: return null
        val metrics = stockHoldingMetricsForCode(code)
        val resolvedDividendIncome = if (isCashHolding(holding)) {
            cashInterestEarned(holding)
        } else {
            metrics?.dividendIncome ?: 0.0
        }
        val resolvedRealizedPnL = if (isCashHolding(holding)) {
            cashInterestEarned(holding)
        } else {
            metrics?.realizedPnL ?: 0.0
        }
        return toStockEntryDetail(
            holding = if (metrics != null) {
                holding.copy(
                    shares = metrics.shares,
                    buyPrice = metrics.averageCost
                )
            } else {
                holding
            },
            snapshot = stockSnapshotForCode(code),
            nowUtc = utcNowString(),
            realizedPnL = resolvedRealizedPnL,
            dividendIncome = resolvedDividendIncome,
        )
    }


    private fun persistStockHoldings(nextHoldings: List<StockHolding>) {
        stockHoldings = nextHoldings.sortedBy { it.id }
        if (githubDemoModeEnabled) return
        stockLocalStore.saveHoldings(stockHoldings)
        scheduleContinuousProceduralBackup()
    }


    private fun persistStockTransactions(nextTransactions: List<StockTransaction>) {
        stockTransactions = nextTransactions.sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
        if (githubDemoModeEnabled) return
        stockLocalStore.saveTransactions(stockTransactions)
        scheduleContinuousProceduralBackup()
    }


    private fun scheduleContinuousProceduralBackup() {
        if (!isStockMode || githubDemoModeEnabled || autoBackupTreeUri.isBlank() || stockBackupBusy) return
        continuousAutoBackupJob?.cancel()
        continuousAutoBackupJob = viewModelScope.launch {
            delay(2_500L)
            triggerProceduralBackup(ignoreThrottle = false, reportStatus = false)
        }
    }


    private fun persistStockSnapshots(nextSnapshots: Map<String, StockSnapshot>) {
        stockSnapshots = nextSnapshots
        if (githubDemoModeEnabled) return
        val fundCollectionSymbols = stockHoldings
            .filter { it.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) }
            .mapTo(hashSetOf()) { StockRepository.normalizeSymbol(it.symbol) }
        val fundDates = buildMap<String, LocalDate> {
            nextSnapshots.forEach { (symbol, snapshot) ->
                val normalized = StockRepository.normalizeSymbol(symbol)
                if (normalized in fundCollectionSymbols || isFundHoldingOrSymbol(normalized, snapshot)) {
                    snapshot.fundNavDate()?.let { put(normalized, it) }
                }
            }
        }
        if (fundDates.isNotEmpty()) {
            stockLocalStore.recordFundNavObservations(fundDates)
        }
        stockLocalStore.saveSnapshotCache(stockSnapshots)
    }


    private fun stockBackupPreferences(): Map<String, String> {
        return mapOf(
            KEY_THEME_MODE to themeMode.name,
            KEY_ACCENT_MODE to accentMode.name,
            KEY_STOCK_EXTRA_DARK to stockExtraDark.toString(),
            KEY_SHOW_THUMBNAILS to showThumbnails.toString(),
            KEY_PURE_GALLERY_MODE to pureGalleryMode.toString(),
            KEY_GALLERY_COLUMNS to galleryColumns.toString(),
            KEY_ENTRY_PIN_PRIORITY to entryPinPriorityEnabled.toString(),
            KEY_STOCK_DISPLAY_CURRENCY to stockDisplayCurrency.name,
            KEY_STOCK_TRANSACTION_CURRENCY to stockTransactionCurrency.name,
            KEY_STOCK_TRANSACTION_LAYOUT_MODE to stockTransactionLayoutMode.name,
            KEY_STOCK_COLLECTION_CYCLE_ORDER to encodeStringListPref(stockCollectionCycleOrder),
            KEY_STOCK_ACTIVE_COLLECTION to activeStockCollection,
            KEY_STOCK_CUSTOM_COLLECTIONS to encodeStringListPref(stockCustomCollections),
            KEY_STOCK_CHART_RANGE to stockChartRange.name,
            KEY_STOCK_OVERVIEW_PERCENT_MODE to stockOverviewPercentMode.toString(),
            KEY_STOCK_ENTRY_SORT_RANGE to stockEntrySortRange.name,
            KEY_STOCK_HOLDINGS_SECTION_ORDER to encodeStockHoldingsSectionOrder(stockHoldingsSectionOrder),
            KEY_DEFAULT_ENTRY_SORT_FIELD to (defaultEntrySortField?.name ?: "NONE"),
            KEY_DEFAULT_ENTRY_SORT_DIRECTION to defaultEntrySortDirection.name,
            KEY_DEFAULT_TAG_SORT_FIELD to defaultTagSortField.name,
            KEY_DEFAULT_TAG_SORT_DIRECTION to defaultTagSortDirection.name
        ) + prefs.getString(KEY_HOME_SECTION_ORDER, null)?.let { mapOf(KEY_HOME_SECTION_ORDER to it) }.orEmpty()
    }


    private fun restoreStockBackupPreferences(values: Map<String, String>) {
        prefs.edit().apply {
            STOCK_BACKUP_STRING_PREFERENCES.forEach { key ->
                values[key]?.let { putString(key, it) }
            }
            STOCK_BACKUP_BOOLEAN_PREFERENCES.forEach { key ->
                values[key]?.toBooleanStrictOrNull()?.let { putBoolean(key, it) }
            }
            values[KEY_GALLERY_COLUMNS]?.toIntOrNull()?.let { putInt(KEY_GALLERY_COLUMNS, it.coerceIn(1, 10)) }
        }.apply()

        themeMode = loadThemeMode()
        accentMode = loadAccentMode()
        stockExtraDark = prefs.getBoolean(KEY_STOCK_EXTRA_DARK, false)
        pureGalleryMode = loadPureGalleryMode()
        showThumbnails = loadShowThumbnails() || pureGalleryMode
        galleryColumns = loadGalleryColumns()
        entryPinPriorityEnabled = loadEntryPinPriorityEnabled()
        stockDisplayCurrency = loadStockDisplayCurrency()
        stockTransactionCurrency = loadStockTransactionCurrency()
        stockTransactionLayoutMode = loadStockTransactionLayoutMode()
        stockChartRange = loadStockChartRange()
        stockOverviewPercentMode = loadStockOverviewPercentMode()
        stockEntrySortRange = loadStockEntrySortRange()
        defaultEntrySortField = loadDefaultEntrySortField()
        defaultEntrySortDirection = loadDefaultEntrySortDirection(defaultEntrySortField)
        sortField = defaultEntrySortField
        sortDirection = defaultEntrySortDirection
        defaultTagSortField = loadDefaultTagSortField()
        defaultTagSortDirection = loadDefaultTagSortDirection(defaultTagSortField)
        tagSortField = defaultTagSortField
        tagSortDirection = defaultTagSortDirection
    }


    private fun loadStockViewPreferences() {
        stockCustomCollections = loadStockCustomCollections()
        stockCollectionCycleOrder = loadStockCollectionCycleOrder()
        activeStockCollection = loadStockActiveCollection().takeIf { it in stockCollectionCycleOrder }
            ?: stockCollectionCycleOrder.firstOrNull()
            ?: STOCK_COLLECTION_SHOW_ALL
        stockHoldingsSectionOrder = loadStockHoldingsSectionOrder()
    }


    private fun synchronizeHoldingsFromTransactions(persist: Boolean) {
        if (stockHoldings.isEmpty()) return
        val dividendHistoryByHoldingId = stockHoldings.associate { holding ->
            holding.id to resolvedStockSnapshotForHolding(holding)?.dividendHistory.orEmpty()
        }
        val metricsByHoldingId = stockRepository.buildHoldingMetrics(stockTransactions, dividendHistoryByHoldingId)
        val holdingIdsWithTransactions = stockTransactions.mapTo(linkedSetOf(), StockTransaction::holdingId)
        val synced = stockHoldings.map { holding ->
            val metrics = metricsByHoldingId[holding.id]
            when {
                isCashHolding(holding) -> holding.copy(collectionName = STOCK_COLLECTION_CASH)
                metrics != null -> holding.copy(
                    shares = metrics.shares,
                    buyPrice = metrics.averageCost
                )
                holding.id in holdingIdsWithTransactions -> holding.copy(
                    shares = 0.0,
                    buyPrice = 0.0
                )
                holding.shares > 0.0 -> holding.copy(
                    shares = 0.0,
                    buyPrice = 0.0
                )
                else -> holding.copy(
                    collectionName = normalizedHoldingCollectionName(holding)
                )
            }
        }
        if (persist || synced != stockHoldings) {
            persistStockHoldings(synced)
        } else {
            stockHoldings = synced
        }
    }


    private fun backupThumbnailSeeds(): List<LocalDuplicateSeed> {
        return stockHoldings.mapNotNull { holding ->
            val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
            val snapshot = resolvedStockSnapshotForHolding(holding)
            val thumbnailUrl = snapshot?.logoUrl?.trim().orEmpty()
            if (holding.id <= 0 || thumbnailUrl.isBlank()) return@mapNotNull null

            val title = snapshot?.name?.takeIf { it.isNotBlank() }
                ?: holding.companyName.takeIf { it.isNotBlank() }
                ?: StockRepository.displayTicker(normalizedSymbol)
            val creatorKeys = setOf(StockRepository.displayTicker(normalizedSymbol).lowercase(Locale.US))
            val tagKeys = buildSet {
                snapshot?.sector?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }?.let(::add)
                snapshot?.industry?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }?.let(::add)
            }

            LocalDuplicateSeed(
                code = holding.id,
                titleKey = normalizeDuplicateTitleKey(title),
                numPages = holding.shares.coerceAtLeast(0.0).toInt(),
                uploadDate = snapshot?.lastUpdateEpochSec?.toString().orEmpty(),
                mediaId = 0L,
                creatorKeys = creatorKeys,
                tagKeys = tagKeys,
                thumbnailUrl = thumbnailUrl
            )
        }
    }

    private fun reloadStockState() {
        if (githubDemoModeEnabled) return
        stockHoldings = stockLocalStore.loadHoldings().sortedBy { it.id }
        val cachedSnapshots = stockLocalStore.loadSnapshotCache()
        val cachedRates = stockLocalStore.loadExchangeRates()
        if (cachedRates.isNotEmpty() && StockUiPreferencesState.exchangeRates.isEmpty()) {
            StockUiPreferencesState.exchangeRates = cachedRates
        }
        val cachedHistoricalRates = stockLocalStore.loadHistoricalExchangeRates()
        if (cachedHistoricalRates.isNotEmpty() && StockUiPreferencesState.historicalExchangeRates.isEmpty()) {
            StockUiPreferencesState.historicalExchangeRates = cachedHistoricalRates
        }
        selectedMarketIndexSymbols = stockLocalStore.loadSelectedMarketIndexSymbols()
        val selectedSpecs = com.roinur.stocktracker.data.market.MarketIndexCatalog.resolveSelectedSpecs(selectedMarketIndexSymbols)
        if (stockMarketIndices.isEmpty()) {
            val cachedBySymbol = stockLocalStore.loadMarketIndicesCache()
                .associateBy { it.symbol.uppercase(Locale.US) }
            stockMarketIndices = selectedSpecs.mapNotNull { spec ->
                cachedBySymbol[spec.symbol.uppercase(Locale.US)]
            }
        }
        stockTransactions = stockLocalStore.loadTransactions(stockHoldings)
        val trackedSymbols = stockHoldings
            .asSequence()
            .map { StockRepository.normalizeSymbol(it.symbol) }
            .toSet()
        stockSnapshots = cachedSnapshots.filterKeys { it in trackedSymbols }
        synchronizeHoldingsFromTransactions(persist = false)
        normalizePersistedStockCollections()
        applyStockUiPreferences()
        recomputeStockPortfolioState()
        refreshStockDisplayExchangeRates()
        backfillMissingStockSnapshots()
    }


    private fun applyStockUiPreferences() {
        StockUiPreferencesState.displayCurrency = stockDisplayCurrency
        StockUiPreferencesState.transactionCurrency = stockTransactionCurrency
        StockUiPreferencesState.transactionLayoutMode = stockTransactionLayoutMode
        StockUiPreferencesState.tagBreakdownMode = stockTagBreakdownMode
        StockUiPreferencesState.chartRange = stockChartRange
    }


    private fun refreshStockDisplayExchangeRates() {
        val allPositions = stockPortfolioSummary?.positions.orEmpty()
        val targetCurrency = stockDisplayCurrency.currencyCode
            ?: StockPortfolioValuationEngine.resolveTargetCurrency(allPositions, null)
            ?: return
        val holdingCurrencyById = stockHoldings.associate { holding ->
            val snap = stockSnapshots[StockRepository.normalizeSymbol(holding.symbol)]
            holding.id to StockPortfolioValuationEngine.inferCurrency(holding.symbol, snap?.currency)
        }
        val neededPairs = linkedSetOf<Pair<String, String>>()
        buildSet {
            stockSnapshots.values.forEach { snapshot ->
                StockCurrencyConverter.normalizeCurrencyCode(snapshot.currency)?.let(::add)
            }
            resolvedStockSnapshotsForHoldings(stockHoldings).values.forEach { snapshot ->
                StockCurrencyConverter.normalizeCurrencyCode(snapshot.currency)?.let(::add)
            }
            holdingCurrencyById.values.filterNotNull().forEach(::add)
        }.forEach { source ->
            if (source != targetCurrency) {
                neededPairs += source to targetCurrency
            }
        }
        val defaultSettlement = stockTransactionCurrency.currencyCode
        if (defaultSettlement != null) {
            holdingCurrencyById.values.filterNotNull().forEach { native ->
                if (native != defaultSettlement) {
                    neededPairs += native to defaultSettlement
                }
            }
            if (defaultSettlement != targetCurrency) {
                neededPairs += defaultSettlement to targetCurrency
            }
        }
        stockTransactions.forEach { tx ->
            val settlement = StockCurrencyConverter.normalizeCurrencyCode(tx.settlementCurrency) ?: return@forEach
            val native = holdingCurrencyById[tx.holdingId]
            if (native != null && native != settlement) {
                neededPairs += native to settlement
            }
            if (settlement != targetCurrency) {
                neededPairs += settlement to targetCurrency
            }
        }
        if (neededPairs.isEmpty()) {
            recomputeStockPortfolioState()
            buildStockTagRows()
            return
        }

        val existingHistorical = StockUiPreferencesState.historicalExchangeRates
        viewModelScope.launch {
            val (fetchedSpot, fetchedHistorical) = withContext(Dispatchers.IO) {
                val results = coroutineScope {
                    neededPairs.map { (from, to) ->
                        async {
                            val pairKey = "$from->$to"
                            val inverseKey = "$to->$from"
                            val spotDeferred = async {
                                stockRepository.fetchExchangeRate(from, to).getOrNull()
                            }
                            val histDeferred = if (!existingHistorical.containsKey(pairKey) && !existingHistorical.containsKey(inverseKey)) {
                                async {
                                    stockRepository.fetchHistoricalExchangeRates(from, to).getOrNull().orEmpty()
                                }
                            } else {
                                null
                            }
                            Triple(pairKey, spotDeferred.await(), histDeferred?.await().orEmpty())
                        }
                    }.awaitAll()
                }
                val spotMap = linkedMapOf<String, Double>()
                val histMap = linkedMapOf<String, List<StockHistoricalPoint>>()
                results.forEach { (pairKey, rate, series) ->
                    if (rate != null && rate.isFinite() && rate > 0.0) {
                        spotMap[pairKey] = rate
                    }
                    if (series.isNotEmpty()) {
                        histMap[pairKey] = series
                    }
                }
                spotMap to histMap
            }
            var changed = false
            var spotToSave: Map<String, Double>? = null
            var histToSave: Map<String, List<StockHistoricalPoint>>? = null
            if (fetchedSpot.isNotEmpty()) {
                val mergedSpot = StockUiPreferencesState.exchangeRates + fetchedSpot
                StockUiPreferencesState.exchangeRates = mergedSpot
                spotToSave = mergedSpot
                changed = true
            }
            if (fetchedHistorical.isNotEmpty()) {
                val mergedHist = StockUiPreferencesState.historicalExchangeRates + fetchedHistorical
                StockUiPreferencesState.historicalExchangeRates = mergedHist
                histToSave = mergedHist
                changed = true
            }
            if (spotToSave != null || histToSave != null) {
                withContext(Dispatchers.IO) {
                    spotToSave?.let(stockLocalStore::saveExchangeRates)
                    histToSave?.let(stockLocalStore::saveHistoricalExchangeRates)
                }
            }
            if (changed) {
                recomputeStockPortfolioState()
                buildStockTagRows()
            }
        }
    }


    suspend fun resolveHistoricalFxRate(
        fromCurrency: String?,
        toCurrency: String?,
        date: LocalDate,
    ): Double? {
        val from = StockCurrencyConverter.normalizeCurrencyCode(fromCurrency) ?: return null
        val to = StockCurrencyConverter.normalizeCurrencyCode(toCurrency) ?: return null
        if (from == to) return 1.0
        val currentConverter = StockCurrencyConverter(
            rawExchangeRates = StockUiPreferencesState.exchangeRates,
            rawHistoricalRates = StockUiPreferencesState.historicalExchangeRates,
        )
        if (currentConverter.hasHistoricalRate(from, to)) {
            return currentConverter.resolveRateOnDate(from, to, date)
        }
        val fetched = withContext(Dispatchers.IO) {
            stockRepository.fetchHistoricalExchangeRates(from, to).getOrNull().orEmpty()
        }
        if (fetched.isNotEmpty()) {
            val merged = StockUiPreferencesState.historicalExchangeRates + ("$from->$to" to fetched)
            StockUiPreferencesState.historicalExchangeRates = merged
            withContext(Dispatchers.IO) {
                stockLocalStore.saveHistoricalExchangeRates(merged)
            }
            return StockCurrencyConverter(
                rawExchangeRates = StockUiPreferencesState.exchangeRates,
                rawHistoricalRates = merged,
            ).resolveRateOnDate(from, to, date)
        }
        val spot = withContext(Dispatchers.IO) {
            stockRepository.fetchExchangeRate(from, to).getOrNull()
        }
        if (spot != null && spot.isFinite() && spot > 0.0) {
            val mergedSpot = StockUiPreferencesState.exchangeRates + ("$from->$to" to spot)
            StockUiPreferencesState.exchangeRates = mergedSpot
            withContext(Dispatchers.IO) {
                stockLocalStore.saveExchangeRates(mergedSpot)
            }
            return spot
        }
        return currentConverter.resolveRateOnDate(from, to, date)
    }


    private fun backfillMissingStockSnapshots() {
        if (!isStockMode) return
        if (stockSnapshotBackfillJob?.isActive == true) return
        val generation = stockPortfolioGeneration
        val missingSymbols = stockHoldings
            .filterNot(::isCashHolding)
            .map { StockRepository.normalizeSymbol(it.symbol) }
            .distinct()
            .filter { symbol ->
                val snapshot = stockSnapshots[symbol]
                val historySpanDays = snapshot?.history?.let { h ->
                    if (h.size >= 2) java.time.temporal.ChronoUnit.DAYS.between(h.first().date, h.last().date) else 0L
                } ?: 0L
                val isFundSym = StockRepository.looksLikeIsin(symbol) || StockRepository.looksLikeYahooFundTicker(symbol)
                val needsRefresh = snapshot == null ||
                    snapshot.history.isEmpty() ||
                    historySpanDays < 365L * 4L ||
                    snapshot.logoUrl.isNullOrBlank() ||
                    (!isFundSym && (snapshot.dividendHistory.isEmpty() || snapshot.earningsHistory.isEmpty()))
                needsRefresh && stockSnapshotBackfillAttempted.add(symbol)
            }
            .sortedByDescending { StockRepository.looksLikeIsin(it) || StockRepository.looksLikeYahooFundTicker(it) }
        if (missingSymbols.isEmpty()) return

        stockSnapshotBackfillJob = viewModelScope.launch {
            missingSymbols.chunked(4).forEach { chunk ->
                if (generation != stockPortfolioGeneration) return@launch
                val refreshed = withContext(Dispatchers.IO) {
                    coroutineScope {
                        chunk.map { symbol ->
                            async {
                                symbol to stockRepository.fetchSnapshot(symbol).getOrNull()
                            }
                        }.mapNotNull { deferred ->
                            val (symbol, snap) = deferred.await()
                            snap?.let { symbol to it.copy(symbol = symbol) }
                        }.toMap()
                    }
                }
                if (generation != stockPortfolioGeneration) return@launch
                if (refreshed.isEmpty()) return@forEach
                val currentSymbols = stockHoldings.mapTo(hashSetOf()) { StockRepository.normalizeSymbol(it.symbol) }
                val eligible = refreshed.filterKeys { it in currentSymbols }.mapValues { (symbol, snapshot) ->
                    val cached = stockSnapshots[symbol]
                    if (cached != null && cached.currency == snapshot.currency) {
                        snapshot.copy(
                            pegRatio = snapshot.pegRatio ?: cached.pegRatio,
                            history = if (snapshot.history.size >= cached.history.size) snapshot.history else cached.history,
                            dividendHistory = snapshot.dividendHistory.ifEmpty { cached.dividendHistory },
                            earningsHistory = snapshot.earningsHistory.ifEmpty { cached.earningsHistory },
                            logoUrl = snapshot.logoUrl?.takeIf { it.isNotBlank() } ?: cached.logoUrl,
                        )
                    } else {
                        snapshot
                    }
                }
                if (eligible.isNotEmpty()) {
                    persistStockSnapshots(stockSnapshots + eligible)
                    refreshStockCollections(selectedCode, autoSelectFirst = false)
                }
            }
        }
    }


    private fun stockHoldingMatchesTextFilter(holding: StockHolding, snapshot: StockSnapshot?, textFilter: String): Boolean {
        val query = textFilter.trim().lowercase(Locale.US)
        if (query.isBlank()) return true
        val symbol = StockRepository.displayTicker(holding.symbol).lowercase(Locale.US)
        val company = (snapshot?.name ?: holding.companyName).lowercase(Locale.US)
        val exchange = snapshot?.exchange?.lowercase(Locale.US).orEmpty()
        val sector = snapshot?.sector?.lowercase(Locale.US).orEmpty()
        val industry = snapshot?.industry?.lowercase(Locale.US).orEmpty()
        val country = snapshot?.country?.lowercase(Locale.US).orEmpty()
        return symbol.contains(query) ||
            company.contains(query) ||
            exchange.contains(query) ||
            sector.contains(query) ||
            industry.contains(query) ||
            country.contains(query)
    }


    private fun stockHoldingMatchesTagFilter(holding: StockHolding, snapshot: StockSnapshot?): Boolean {
        if (activeTagFilterIds.isEmpty()) return true
        val tagKeys = buildSet {
            snapshot?.sector?.trim()?.takeIf { it.isNotBlank() }?.let { add("sector:${it.lowercase(Locale.US)}") }
            snapshot?.industry?.trim()?.takeIf { it.isNotBlank() }?.let { add("industry:${it.lowercase(Locale.US)}") }
            snapshot?.country?.trim()?.takeIf { it.isNotBlank() }?.let { add("country:${it.lowercase(Locale.US)}") }
        }
        if (tagKeys.isEmpty()) return false
        return activeTagFilterIds.all { tagId ->
            val ref = tagRouteCache[tagId] ?: return@all false
            tagKeys.contains("${ref.type.lowercase(Locale.US)}:${ref.name.lowercase(Locale.US)}")
        }
    }


    private fun stockEntrySortValue(holding: StockHolding, snapshot: StockSnapshot?): Comparable<*> {
        return when (sortField) {
            null, EntrySortField.CODE -> StockRepository.displayTicker(holding.symbol)
            EntrySortField.TITLE -> (snapshot?.name ?: holding.companyName).lowercase(Locale.US)
            EntrySortField.PAGES -> (snapshot?.price ?: holding.buyPrice) * holding.shares.coerceAtLeast(0.0)
            EntrySortField.UPLOAD -> stockHoldingRangePerformance(holding, snapshot) ?: Double.NEGATIVE_INFINITY
            EntrySortField.ADDED -> snapshot?.lastUpdateEpochSec ?: Long.MIN_VALUE
            EntrySortField.READ -> if (holding.shares > 0.0) 1 else 0
            EntrySortField.RATING -> holding.rating
        }
    }


    private fun buildStockTagRows() {
        val rows = linkedMapOf<Long, TagCountRow>()
        val valuation = evaluateStockPortfolioValuation(stockPortfolioSummary?.positions.orEmpty())
        val totalPortfolioValue = valuation.totalValue
        val visibleBySearch = activeStockHoldings().filter { holding ->
            stockHoldingMatchesTextFilter(
                holding = holding,
                snapshot = resolvedStockSnapshotForHolding(holding),
                textFilter = entrySearch
            )
        }

        visibleBySearch.forEach { holding ->
            val snapshot = resolvedStockSnapshotForHolding(holding)
            val currentValue = if (holding.shares > 0.0 && totalPortfolioValue > 0.0) {
                valuation.allocationValue(holding.id)
            } else {
                0.0
            }
            val rowsForMode = listOf(
                "sector" to snapshot?.sector,
                "industry" to snapshot?.industry,
            )
            rowsForMode.forEach { (type, rawName) ->
                val name = rawName?.trim().orEmpty()
                if (name.isBlank()) return@forEach
                val id = stableStockTagId(type, name)
                val current = rows[id]
                rows[id] = if (current == null) {
                    TagCountRow(
                        id = id,
                        name = name,
                        type = type,
                        count = 1,
                        portfolioShare = currentValue
                    )
                } else {
                    current.copy(
                        count = current.count + 1,
                        portfolioShare = current.portfolioShare + currentValue
                    )
                }
                tagNameCache[id] = name
                tagRouteCache[id] = TagRouteRef(name = name, type = type)
            }
        }

        val sorted = rows.values.sortedWith { left, right ->
            val base = when (tagSortField) {
                TagSortField.NAME -> left.name.compareTo(right.name, ignoreCase = true)
                TagSortField.TYPE -> left.type.compareTo(right.type, ignoreCase = true)
                TagSortField.COUNT -> left.count.compareTo(right.count)
            }
            val directed = if (tagSortDirection == SortDirection.DESC) -base else base
            if (directed != 0) directed else left.name.compareTo(right.name, ignoreCase = true)
        }
        tags = sorted

        val validIds = tags.map { it.id }.toSet()
        if (activeTagFilterIds.any { it !in validIds }) {
            activeTagFilterIds.retainAll(validIds)
        }
    }


    private fun refreshStockCollections(selectCode: Int?, autoSelectFirst: Boolean = true, reload: Boolean = true) {
        if (reload) reloadStockState()
        recomputeStockPortfolioState()
        buildStockTagRows()

        val filteredHoldings = activeStockHoldings()
            .filter { holding ->
                val snapshot = resolvedStockSnapshotForHolding(holding)
                stockHoldingMatchesTextFilter(holding, snapshot, entrySearch) &&
                    stockHoldingMatchesTagFilter(holding, snapshot)
            }
            .sortedWith { left, right ->
                val leftPinned = if (entryPinPriorityEnabled && left.pinned) 1 else 0
                val rightPinned = if (entryPinPriorityEnabled && right.pinned) 1 else 0
                if (leftPinned != rightPinned) {
                    return@sortedWith rightPinned.compareTo(leftPinned)
                }
                val leftSnapshot = resolvedStockSnapshotForHolding(left)
                val rightSnapshot = resolvedStockSnapshotForHolding(right)
                val leftValue = stockEntrySortValue(left, leftSnapshot)
                val rightValue = stockEntrySortValue(right, rightSnapshot)
                @Suppress("UNCHECKED_CAST")
                val base = when {
                    leftValue is Double && rightValue is Double -> leftValue.compareTo(rightValue)
                    leftValue is Long && rightValue is Long -> leftValue.compareTo(rightValue)
                    leftValue is Int && rightValue is Int -> leftValue.compareTo(rightValue)
                    else -> leftValue.toString().compareTo(rightValue.toString(), ignoreCase = true)
                }
                if (sortDirection == SortDirection.DESC) -base else base
            }

        entries = filteredHoldings.map { holding ->
            val snapshot = resolvedStockSnapshotForHolding(holding)
            toStockEntryRow(holding, snapshot)
        }

        val targetCode = when {
            selectCode != null && entries.any { it.code == selectCode } -> selectCode
            selectedCode != null && entries.any { it.code == selectedCode } -> selectedCode
            autoSelectFirst && entries.size == 1 -> entries.first().code
            else -> null
        }
        selectedCode = targetCode
        selectedDetail = targetCode?.let(::stockDetailForCode)
        selectedSeriesNeighbors = SeriesNeighbors()
    }


    fun queueIncomingShareText(sharedText: String) {
        val normalized = sharedText.trim()
        if (normalized.isBlank()) return
        pendingIncomingShareText = normalized
        enforceLockIfRequiredNow()
        consumePendingShareTextIfUnlocked()
    }


    private fun isLockRequiredNow(): Boolean {
        if (!appLockEnabled || !isAppLockConfigured()) return false
        return System.currentTimeMillis() >= appLockGraceUntilMs
    }


    private fun enforceLockIfRequiredNow() {
        if (!isLockRequiredNow()) return
        if (!appLocked) {
            appLocked = true
            appLockNonce = System.currentTimeMillis()
        }
    }


    private fun consumePendingShareTextIfUnlocked() {
        enforceLockIfRequiredNow()
        if (appLockEnabled && appLocked) {
            setStatus("Shared text queued. Unlock to paste.")
            return
        }
        val pending = pendingIncomingShareText ?: return
        pendingIncomingShareText = null
        updateUnifiedInput(pending)
        setStatus("Pasted shared text into Search everything.")
    }


    fun dismissInfoDialog() {
        infoDialogMessage = null
    }


    fun dismissErrorDialog() {
        errorDialogMessage = null
    }


    fun cycleThemeMode() {
        themeMode = when (themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        prefs.edit().putString(KEY_THEME_MODE, themeMode.name).apply()
        if (isStockMode) return
        setStatus("Theme mode set to ${themeMode.label}.")
    }


    fun toggleStockExtraDark() {
        stockExtraDark = !stockExtraDark
        prefs.edit().putBoolean(KEY_STOCK_EXTRA_DARK, stockExtraDark).apply()
    }


    fun chooseAccentMode(mode: AccentMode) {
        if (accentMode == mode) return
        accentMode = mode
        prefs.edit().putString(KEY_ACCENT_MODE, mode.name).apply()
        if (isStockMode) return
        setStatus(
            if (mode == AccentMode.AUTO) {
                "Accent color set to wallpaper/system."
            } else {
                "Accent color set to ${mode.label.lowercase(Locale.US)}."
            }
        )
    }


    private fun chooseAccentModeFromBridge(modeName: String) {
        val resolved = AccentMode.entries.firstOrNull { it.name.equals(modeName.trim(), ignoreCase = true) } ?: return
        if (accentMode == resolved) return
        accentMode = resolved
        prefs.edit().putString(KEY_ACCENT_MODE, resolved.name).apply()
        setStatus("Accent mode synced from desktop bridge.")
    }


    fun chooseAppLockBiometricEnabled(enabled: Boolean) {
        if (appLockBiometricEnabled == enabled) return
        appLockBiometricEnabled = enabled
        prefs.edit().putBoolean(KEY_APP_LOCK_BIOMETRIC_ENABLED, enabled).apply()
        setStatus(
            if (enabled) {
                "Biometric unlock enabled."
            } else {
                "Biometric unlock disabled."
            }
        )
    }


    fun scheduleAppLockAfterClose() {
        if (!appLockEnabled || !isAppLockConfigured()) return
        if (appLocked) {
            // If the app is already locked, do not grant a new grace window on close/reopen.
            setAppLockGraceUntil(0L)
            return
        }
        val now = System.currentTimeMillis()
        setAppLockGraceUntil(now + APP_LOCK_GRACE_MS)
        appLocked = false
    }


    fun refreshAppLockOnResume() {
        if (!appLockEnabled || !isAppLockConfigured()) {
            appLocked = false
            return
        }
        val now = System.currentTimeMillis()
        val shouldLock = now >= appLockGraceUntilMs
        val changed = appLocked != shouldLock
        appLocked = shouldLock
        if (shouldLock && changed) {
            appLockNonce = now
        }
    }


    fun unlockAppFromBiometric() {
        if (!appLockEnabled) return
        val now = System.currentTimeMillis()
        setAppLockGraceUntil(now + APP_LOCK_GRACE_MS)
        appLocked = false
        appLockNonce = now
        consumePendingShareTextIfUnlocked()
        if (!completePendingIncognitoToggleIfAny()) {
            setStatus("Unlocked.")
        }
    }


    fun tryUnlockWithPin(pinInput: String): Boolean {
        if (!appLockEnabled || !isAppLockConfigured()) return false
        val normalized = normalizePinInput(pinInput)
        if (normalized.isBlank()) return false
        val expected = hashPin(normalized, appLockPinSalt)
        if (expected != appLockPinHash) return false
        val now = System.currentTimeMillis()
        setAppLockGraceUntil(now + APP_LOCK_GRACE_MS)
        appLocked = false
        appLockNonce = now
        consumePendingShareTextIfUnlocked()
        if (!completePendingIncognitoToggleIfAny()) {
            setStatus("Unlocked.")
        }
        return true
    }


    private fun applyIncognitoModeToggle() {
        incognitoModeEnabled = !incognitoModeEnabled
        prefs.edit().putBoolean(KEY_INCOGNITO_MODE_ENABLED, incognitoModeEnabled).apply()
        val bridgeWasRunning = desktopBridgeRunning
        if (incognitoModeEnabled && bridgeWasRunning) {
            stopDesktopBridge(reportStatus = false)
        }
        setStatus(
            if (incognitoModeEnabled) {
                if (bridgeWasRunning) {
                    "Incognito privacy mode enabled. Desktop bridge stopped."
                } else {
                    "Incognito privacy mode enabled."
                }
            } else {
                "Incognito privacy mode disabled."
            }
        )
    }


    private fun completePendingIncognitoToggleIfAny(): Boolean {
        if (!incognitoToggleAuthPending) return false
        incognitoToggleAuthPending = false
        applyIncognitoModeToggle()
        return true
    }


    fun cancelIncognitoToggleAuth() {
        if (!incognitoToggleAuthPending) return
        incognitoToggleAuthPending = false
        val now = System.currentTimeMillis()
        setAppLockGraceUntil(now + APP_LOCK_GRACE_MS)
        appLocked = false
        appLockNonce = now
        consumePendingShareTextIfUnlocked()
        setStatus("Incognito mode change cancelled.")
    }


    fun toggleIncognitoMode() {
        if (!appLockEnabled || !isAppLockConfigured()) {
            applyIncognitoModeToggle()
            return
        }
        incognitoToggleAuthPending = true
        val now = System.currentTimeMillis()
        incognitoToggleAuthNonce = now
        appLocked = true
        appLockNonce = now
        setStatus("Unlock to toggle incognito mode.")
    }


    fun onHeaderTitleDoubleTap() {
        toggleIncognitoMode()
    }


    fun toggleThumbnailsEnabled() {
        showThumbnails = !showThumbnails
        prefs.edit().putBoolean(KEY_SHOW_THUMBNAILS, showThumbnails).apply()
        setStatus(
            if (showThumbnails) {
                "Stock thumbnails enabled."
            } else {
                "Stock thumbnails disabled for better performance."
            }
        )
    }


    fun chooseStockDisplayCurrency(currency: StockDisplayCurrency) {
        if (stockDisplayCurrency == currency) return
        stockDisplayCurrency = currency
        prefs.edit().putString(KEY_STOCK_DISPLAY_CURRENCY, currency.name).apply()
        applyStockUiPreferences()
        recomputeStockPortfolioState()
        buildStockTagRows()
        refreshStockDisplayExchangeRates()
        setStatus(
            if (currency == StockDisplayCurrency.AUTO) {
                "Display currency set to automatic."
            } else {
                "Display currency set to ${currency.label}."
            }
        )
    }


    fun chooseStockTransactionCurrency(currency: StockDisplayCurrency) {
        if (stockTransactionCurrency == currency) return
        stockTransactionCurrency = currency
        prefs.edit().putString(KEY_STOCK_TRANSACTION_CURRENCY, currency.name).apply()
        applyStockUiPreferences()
        recomputeStockPortfolioState()
        buildStockTagRows()
        refreshStockDisplayExchangeRates()
        setStatus(
            if (currency == StockDisplayCurrency.AUTO) {
                "Transaction currency set to asset native currency."
            } else {
                "Transaction currency set to ${currency.label}."
            }
        )
    }


    fun chooseStockTransactionLayoutMode(mode: StockTransactionLayoutMode) {
        if (stockTransactionLayoutMode == mode) return
        stockTransactionLayoutMode = mode
        prefs.edit().putString(KEY_STOCK_TRANSACTION_LAYOUT_MODE, mode.name).apply()
        applyStockUiPreferences()
        setStatus("Transaction view set to ${mode.label.lowercase(Locale.US)} mode.")
    }


    fun applyEntryLayout(modeGallery: Boolean, columns: Int) {
        val safeColumns = columns.coerceIn(1, 10)
        pureGalleryMode = modeGallery
        galleryColumns = safeColumns
        entriesCardCollapsed = false
        prefs.edit()
            .putBoolean(KEY_PURE_GALLERY_MODE, pureGalleryMode)
            .putInt(KEY_GALLERY_COLUMNS, galleryColumns)
            .apply()
        loadEntries(selectedCode)
        setStatus(
            if (pureGalleryMode) {
                "Gallery layout enabled ($galleryColumns across)."
            } else {
                "Normal stock layout enabled."
            }
        )
    }


    fun loadEntryLayoutPreviewSamples() {
        if (stockHoldings.isEmpty()) {
            reloadStockState()
        }
        val all = stockHoldings.mapNotNull { holding ->
            val snapshot = resolvedStockSnapshotForHolding(holding)
            toStockEntryRow(holding, snapshot)
        }
        if (all.isEmpty()) {
            entryLayoutPreviewSamples = emptyList()
            return
        }
        val base = all.shuffled().take(10)
        entryLayoutPreviewSamples = if (base.size >= 10) base else buildList {
            addAll(base)
            var idx = 0
            while (size < minOf(10, all.size)) {
                add(all[idx % all.size])
                idx++
            }
        }
    }

    fun setAutoBackupFolder(uri: Uri?) {
        val normalized = uri?.toString().orEmpty()
        autoBackupTreeUri = normalized
        prefs.edit().putString(KEY_AUTO_BACKUP_TREE_URI, normalized).apply()
        setStatus(
            if (normalized.isBlank()) {
                "Procedural backup folder cleared."
            } else {
                "Procedural backup folder set."
            }
        )
        if (normalized.isNotBlank()) {
            triggerProceduralBackup(ignoreThrottle = true, reportStatus = true)
        }
    }


    fun updateBackupThumbnailArchiveEnabled(enabled: Boolean) {
        if (backupThumbnailArchiveEnabled == enabled) return
        backupThumbnailArchiveEnabled = enabled
        prefs.edit().putBoolean(KEY_BACKUP_THUMBNAIL_ARCHIVE_ENABLED, enabled).apply()
        if (enabled) {
            setStatus("Backup thumbnail archive enabled.")
            triggerProceduralBackup(ignoreThrottle = true, reportStatus = true)
        } else {
            setStatus("Backup thumbnail archive disabled.")
        }
    }


    fun calculateBackupThumbnailArchiveEstimate(): BackupThumbnailStorageEstimate {
        val appContext = getApplication<Application>().applicationContext
        return computeBackupThumbnailArchiveEstimate(
            context = appContext,
            treeUriString = autoBackupTreeUri,
            seeds = backupThumbnailSeeds()
        )
    }


    private fun postBackupProgress(label: String, progress: BackupThumbnailSyncProgress) {
        mainHandler.post {
            backupProgressState = BackupProgressState(
                label = label,
                processed = progress.processedCount,
                total = progress.totalCount,
                written = progress.writtenCount,
                reused = progress.reusedCount,
                failed = progress.failedCount
            )
        }
    }


    private fun clearBackupProgress() {
        mainHandler.post {
            backupProgressState = null
        }
    }


    private fun syncBackupThumbnailArchiveWithProgress(
        treeUriString: String,
        label: String
    ): BackupThumbnailSyncResult? {
        if (!backupThumbnailArchiveEnabled || treeUriString.isBlank()) return null
        val appContext = getApplication<Application>().applicationContext
        return syncBackupThumbnailArchive(
            context = appContext,
            treeUriString = treeUriString,
            seeds = backupThumbnailSeeds(),
            fetchBitmap = { url -> fetchThumbnailBitmapRawForBackup(appContext, url) },
            onProgress = { progress ->
                postBackupProgress(label, progress)
            }
        )
    }


    fun autoBackupFolderLabel(): String {
        if (autoBackupTreeUri.isBlank()) return "Not set"
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(Uri.parse(autoBackupTreeUri))
            if (treeId.isBlank()) "Selected folder" else treeId
        }.getOrDefault("Selected folder")
    }


    fun onHostStopped() {
        continuousAutoBackupJob?.cancel()
        continuousAutoBackupJob = null
        triggerProceduralBackup(ignoreThrottle = false, reportStatus = false)
        scheduleAppLockAfterClose()
    }


    fun onHostResumed() {
        incognitoModeEnabled = loadIncognitoMode()
        refreshAppLockOnResume()
        consumePendingShareTextIfUnlocked()
        refreshAll(selectedCode)
        if (!appLocked && (System.currentTimeMillis() - lastStockQuickRefreshEpochMs) > 90_000L) {
            quickRefreshStockQuotes(silent = true)
        }
    }

    fun backupNow() {
        continuousAutoBackupJob?.cancel()
        continuousAutoBackupJob = null
        triggerProceduralBackup(ignoreThrottle = true, reportStatus = true)
    }


    internal fun previewProceduralStockBackup() {
        if (!isStockMode || stockBackupBusy) return
        val treeUriValue = autoBackupTreeUri.trim()
        if (treeUriValue.isBlank()) {
            setStatus("Set automatic backup folder first.")
            return
        }
        runStockBackup("Could not open automatic backup") {
            val archiveUri = withContext(Dispatchers.IO) {
                findExistingProceduralBackupFileUri(
                    treeUri = Uri.parse(treeUriValue),
                    displayName = PROCEDURAL_BACKUP_ARCHIVE_FILENAME
                )
            } ?: error("No automatic portfolio backup found in the selected folder yet. Tap Back up now first.")
            val backup = withContext(Dispatchers.IO) { stockBackupArchive.read(archiveUri) }
            pendingStockBackup = backup
            stockBackupPreview = StockBackupRestorePreview(
                holdings = backup.holdings.size,
                transactions = backup.transactions.size,
                images = backup.customImages.size,
                willReplaceHoldings = stockHoldings.isNotEmpty()
            )
        }
    }


    fun toggleDesktopBridge() {
        if (!desktopBridgeRunning && incognitoModeEnabled) {
            setStatus("Desktop bridge is disabled in incognito mode.")
            return
        }
        if (desktopBridgeRunning) {
            stopDesktopBridge(reportStatus = true)
        } else {
            startDesktopBridge(reportStatus = true)
        }
    }


    fun startDesktopBridge(reportStatus: Boolean = true) {
        if (incognitoModeEnabled) {
            if (reportStatus) {
                setStatus("Desktop bridge is disabled in incognito mode.")
            }
            return
        }
        val result = desktopBridgeServer.start(desktopBridgePort)
        val state = desktopBridgeServer.state()
        desktopBridgeRunning = state.running
        desktopBridgeUrl = state.baseUrl
        desktopBridgeChallengeCode = state.challengeCode.ifBlank { "--" }
        desktopBridgeScreenBlackout = false
        if (state.port in 1024..65535) {
            desktopBridgePort = state.port
        }

        if (state.running) {
            desktopBridgeEnabled = true
            prefs.edit()
                .putBoolean(KEY_DESKTOP_BRIDGE_ENABLED, true)
                .putInt(KEY_DESKTOP_BRIDGE_PORT, desktopBridgePort)
                .apply()
        } else {
            desktopBridgeRunning = false
            desktopBridgeUrl = ""
        }

        if (reportStatus) {
            setStatus(result.message)
        }
    }


    fun stopDesktopBridge(reportStatus: Boolean = true) {
        desktopBridgeServer.stop()
        desktopBridgeRunning = false
        desktopBridgeUrl = ""
        desktopBridgeChallengeCode = "--"
        desktopBridgeScreenBlackout = false
        desktopBridgeEnabled = false
        prefs.edit().putBoolean(KEY_DESKTOP_BRIDGE_ENABLED, false).apply()
        if (reportStatus) {
            setStatus("Desktop bridge stopped.")
        }
    }


    fun copyDesktopBridgeUrlToClipboard() {
        val url = desktopBridgeUrl.trim()
        if (!desktopBridgeRunning || url.isBlank()) {
            setStatus("Desktop bridge is not running.")
            return
        }
        val app = getApplication<Application>()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            setStatus("Clipboard unavailable.")
            return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Stock Tracker Desktop Bridge", url))
        setStatus("Desktop bridge URL copied.")
    }


    private fun triggerProceduralBackup(ignoreThrottle: Boolean, reportStatus: Boolean) {
        if (githubDemoModeEnabled) {
            if (reportStatus) {
                setStatus("Exit GitHub showcase mode before backing up.")
            }
            return
        }
        if (autoBackupTreeUri.isBlank()) {
            if (reportStatus) {
                setStatus("Set automatic backup folder first.")
            }
            return
        }
        val now = System.currentTimeMillis()
        if (!ignoreThrottle && now - lastAutoBackupAttemptMs < 5000L) return
        if (!autoBackupInFlight.compareAndSet(false, true)) {
            autoBackupPendingWhileInFlight.set(true)
            return
        }

        lastAutoBackupAttemptMs = now
        autoBackupPendingWhileInFlight.set(false)
        val treeUriValue = autoBackupTreeUri
        val stockHoldingsSnapshot = stockHoldings.toList()
        val stockTransactionsSnapshot = stockTransactions.toList()
        val stockSnapshotsCopy = stockSnapshots.toMap()
        val stockPrefsSnapshot = stockBackupPreferences()
        Thread {
            val result = runCatching {
                val treeUri = Uri.parse(treeUriValue)
                val archiveUri = resolveOrCreateProceduralBackupFileUri(
                    treeUri = treeUri,
                    displayName = PROCEDURAL_BACKUP_ARCHIVE_FILENAME,
                    mimeType = StockBackupFormat.ARCHIVE_MIME_TYPE
                )
                val persistedTransactions = stockTransactionsSnapshot.filter { it.id > 0 }
                stockBackupArchive.export(
                    uri = archiveUri,
                    holdings = stockHoldingsSnapshot,
                    transactions = persistedTransactions,
                    preferences = stockPrefsSnapshot,
                    allowSkippedImages = true
                )
                val csvUri = resolveOrCreateProceduralBackupUri(treeUri)
                val csvText = buildYahooPortfolioCsvText(
                    buildOpenStockExportRows(
                        holdings = stockHoldingsSnapshot,
                        snapshots = stockSnapshotsCopy,
                        transactions = stockTransactionsSnapshot,
                    )
                )
                writeTextToUri(csvUri, csvText)
                val thumbnailSyncResult = if (backupThumbnailArchiveEnabled) {
                    syncBackupThumbnailArchiveWithProgress(
                        treeUriString = treeUriValue,
                        label = "Updating backup logo archive..."
                    )
                } else {
                    null
                }
                val completedAt = System.currentTimeMillis()
                prefs.edit().putLong(KEY_LAST_AUTO_BACKUP_EPOCH_MS, completedAt).apply()
                mainHandler.post { lastAutoBackupEpochMs = completedAt }
                arrayOf(
                    stockHoldingsSnapshot.size,
                    persistedTransactions.size,
                    thumbnailSyncResult?.syncedCount ?: 0,
                    thumbnailSyncResult?.totalBytes ?: 0L,
                )
            }
            autoBackupInFlight.set(false)
            clearBackupProgress()
            if (autoBackupPendingWhileInFlight.compareAndSet(true, false)) {
                mainHandler.post { scheduleContinuousProceduralBackup() }
            }
            if (reportStatus) {
                result.onSuccess { counts ->
                    mainHandler.post {
                        val stockCount = counts.getOrNull(0) as? Int ?: 0
                        val transactionCount = counts.getOrNull(1) as? Int ?: 0
                        val thumbCount = counts.getOrNull(2) as? Int ?: 0
                        val thumbBytes = counts.getOrNull(3) as? Long ?: 0L
                        setStatus(
                            if (backupThumbnailArchiveEnabled) {
                                "StockTracker backup updated ($stockCount stocks, $transactionCount transactions, $thumbCount thumbnail backups, ${formatStorageSize(thumbBytes)} thumbnail archive)."
                            } else {
                                "StockTracker backup updated ($stockCount stocks, $transactionCount transactions)."
                            }
                        )
                    }
                }.onFailure { exc ->
                    mainHandler.post {
                        setStatus("Procedural backup failed: ${exc.message ?: "unknown error"}")
                    }
                }
            }
        }.apply {
            name = "ProceduralBackupWriter"
            isDaemon = true
            start()
        }
    }

    fun clearTagFilter() {
        activeTagFilterIds.clear()
        loadEntries(null)
        setStatus("Tag filter cleared.")
    }


    fun toggleTagFilter(tagId: Long) {
        if (tagId <= 0L) return
        if (incognitoModeEnabled) {
            setStatus("Tag filter selection is disabled in incognito mode.")
            return
        }
        if (activeTagFilterIds.contains(tagId)) {
            activeTagFilterIds.remove(tagId)
        } else {
            activeTagFilterIds.add(tagId)
        }
        loadEntries(null)
        if (activeTagFilterIds.isEmpty()) {
            setStatus("Tag filter cleared.")
        } else {
            setStatus("Applied ${activeTagFilterIds.size} tag filters.")
        }
    }


    fun applyStockSort(field: EntrySortField, direction: SortDirection) {
        if (!isStockMode) return
        sortField = field
        sortDirection = direction
        loadEntries(selectedCode, autoSelectFirst = false)
        val order = if (direction == SortDirection.ASC) "ascending" else "descending"
        setStatus("Sorted holdings by ${entrySortLabel(field)} ($order).")
    }


    fun chooseStockEntrySortRange(range: StockChartRange, forcePerformanceSort: Boolean = false) {
        if (!isStockMode) return
        stockEntrySortRange = range
        prefs.edit().putString(KEY_STOCK_ENTRY_SORT_RANGE, stockEntrySortRange.name).apply()
        if (forcePerformanceSort) {
            sortField = EntrySortField.UPLOAD
            sortDirection = SortDirection.DESC
        }
        if (sortField == EntrySortField.UPLOAD) {
            loadEntries(selectedCode, autoSelectFirst = false)
        }
        setStatus("Return period set to ${stockEntrySortRange.label}.")
    }


    fun quickRefreshStockQuotes(silent: Boolean = false) {
        if (!isStockMode || githubDemoModeEnabled) return
        if (stockQuickRefreshing) return
        val generation = stockPortfolioGeneration
        val relevantHoldings = (activeStockHoldings() + stockHoldings.filter { it.shares > 0.0 })
            .filterNot(::isCashHolding)
            .filter { holding ->
                holding.shares > 0.0 ||
                    holding.collectionName.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) ||
                    holding.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true)
            }
        val fundSymbols = relevantHoldings
            .filter { holding ->
                holding.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) ||
                    isFundHoldingOrSymbol(holding.symbol, stockSnapshots[StockRepository.normalizeSymbol(holding.symbol)])
            }
            .mapTo(hashSetOf()) { StockRepository.normalizeSymbol(it.symbol) }
        val candidates = relevantHoldings
            .map { StockRepository.normalizeSymbol(it.symbol) }
            .distinct()
        if (candidates.isEmpty()) {
            refreshMarketIndices(force = !silent)
            return
        }
        stockQuickRefreshing = true
        lastStockQuickRefreshEpochMs = System.currentTimeMillis()
        if (!silent) {
            setStatus("Refreshing live prices...")
        }
        viewModelScope.launch {
            try {
                val (quickQuotes, fetchedIndices) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val quoteJobs = candidates.map { sym ->
                            async {
                                val quick = try {
                                    stockRepository.fetchQuickQuote(sym)
                                        ?: if (sym in fundSymbols) {
                                            stockRepository.fetchSnapshot(sym).getOrNull()?.let { snap ->
                                                val navDate = snap.fundNavDate()
                                                val nowEpoch = snap.lastUpdateEpochSec ?: (System.currentTimeMillis() / 1000L)
                                                val normalizedSnap = snap.copy(symbol = sym, lastUpdateEpochSec = nowEpoch)
                                                StockRepository.StockQuickQuote(
                                                    symbol = sym,
                                                    price = normalizedSnap.price,
                                                    changePercent = normalizedSnap.changePercent,
                                                    lastUpdateEpochSec = nowEpoch,
                                                    latestPoint = navDate?.let { StockHistoricalPoint(date = it, close = normalizedSnap.price) }
                                                        ?: normalizedSnap.history.lastOrNull(),
                                                    currency = normalizedSnap.currency,
                                                    fundPriceDate = navDate,
                                                    fundSnapshot = normalizedSnap,
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Throwable) {
                                    null
                                }
                                sym to quick
                            }
                        }
                        val selectedSpecs = com.roinur.stocktracker.data.market.MarketIndexCatalog.resolveSelectedSpecs(selectedMarketIndexSymbols)
                        val indicesJob = async {
                            if (!silent || !marketIndicesLoadedOnce) {
                                runCatching { stockRepository.fetchMarketIndices(selectedSpecs) }.getOrDefault(emptyList())
                            } else {
                                emptyList()
                            }
                        }
                        val quotesMap = quoteJobs.mapNotNull { def ->
                            val (sym, q) = def.await()
                            q?.let { sym to it }
                        }.toMap()
                        quotesMap to indicesJob.await()
                    }
                }
                if (generation != stockPortfolioGeneration) return@launch

                if (fetchedIndices.isNotEmpty()) {
                    stockMarketIndices = fetchedIndices
                    marketIndicesLoadedOnce = true
                    withContext(Dispatchers.IO) {
                        stockLocalStore.saveMarketIndicesCache(fetchedIndices)
                    }
                }

                if (quickQuotes.isNotEmpty()) {
                    val updatedSnapshots = stockSnapshots.toMutableMap()
                    var updatedCount = 0
                    val cacheNow = System.currentTimeMillis()
                    quickQuotes.forEach { (sym, quick) ->
                        if (quick.intraday5mPoints.size >= 2) {
                            intraday5mCache[sym] = CachedIntradaySeries(cacheNow, quick.intraday5mPoints)
                        }
                        val existing = updatedSnapshots[sym]
                        val freshFundSnapshot = quick.fundSnapshot
                        if (freshFundSnapshot != null) {
                            val mergedFund = mergeUpdatedFundSnapshot(
                                existing = existing,
                                incoming = freshFundSnapshot,
                                incomingNavDate = quick.fundPriceDate ?: freshFundSnapshot.fundNavDate(),
                                incomingPrice = quick.price,
                                incomingChangePercent = quick.changePercent,
                                incomingCurrency = quick.currency,
                                incomingLastUpdateEpochSec = quick.lastUpdateEpochSec,
                            )
                            if (mergedFund != null && mergedFund != existing) {
                                updatedSnapshots[sym] = mergedFund
                                updatedCount += 1
                            }
                        } else if (existing != null) {
                            val nextHistory = if (quick.latestPoint != null) {
                                val byDate = existing.history.associateByTo(linkedMapOf()) { it.date }
                                byDate[quick.latestPoint.date] = quick.latestPoint
                                byDate.values.sortedBy { it.date }
                            } else {
                                existing.history
                            }
                            updatedSnapshots[sym] = existing.copy(
                                price = quick.price,
                                changePercent = quick.changePercent ?: existing.changePercent,
                                lastUpdateEpochSec = quick.lastUpdateEpochSec ?: existing.lastUpdateEpochSec,
                                history = nextHistory,
                                currency = existing.currency ?: quick.currency,
                            )
                            updatedCount += 1
                        }
                    }
                    if (updatedCount > 0) {
                        persistStockSnapshots(updatedSnapshots)
                        refreshStockCollections(selectedCode, autoSelectFirst = false)
                        refreshStockDisplayExchangeRates()
                        if (stockChartRange == StockChartRange.DAY || stockChartRange == StockChartRange.WEEK || stockChartRange == StockChartRange.MONTH) {
                            ensurePortfolioIntradayHistory(stockChartRange, forceRefresh = false)
                        }
                    }
                    if (!silent) {
                        setStatus("Updated live prices for $updatedCount holding${if (updatedCount == 1) "" else "s"}.")
                    }
                } else if (!silent) {
                    setStatus("Prices are up to date.")
                }
            } catch (_: Throwable) {
                if (!silent) {
                    setStatus("Could not refresh prices right now.")
                }
            } finally {
                stockQuickRefreshing = false
            }
        }
    }


    private fun sliceIntradayForRange(
        points: List<StockHistoricalPoint>,
        range: StockChartRange,
    ): List<StockHistoricalPoint> {
        if (points.size < 2) return points
        val sorted = points.sortedBy { it.timestampEpochSec ?: it.date.atStartOfDay(java.time.ZoneOffset.UTC).toEpochSecond() }
        if (range == StockChartRange.WEEK || range == StockChartRange.MONTH) {
            return sorted.chartWindow(range, null) { it.date }
        }
        if (range != StockChartRange.DAY) return sorted
        val latestDate = sorted.last().date
        val todayPts = sorted.filter { it.date == latestDate }
        val prevClosePt = sorted.lastOrNull { it.date.isBefore(latestDate) }
        val combined = if (prevClosePt != null) listOf(prevClosePt) + todayPts else todayPts
        return if (combined.size >= 2) combined else sorted.takeLast(minOf(30, sorted.size))
    }


    suspend fun fetchIntradayChartPoints(symbol: String, range: StockChartRange): List<StockHistoricalPoint> {
        val cleaned = symbol.trim()
        if (cleaned.isBlank() || StockRepository.looksLikeIsin(cleaned) || StockRepository.looksLikeYahooFundTicker(cleaned)) {
            return emptyList()
        }
        val key = if (cleaned.startsWith("^") || cleaned.endsWith("=X", ignoreCase = true)) {
            cleaned.uppercase(Locale.US)
        } else {
            StockRepository.normalizeSymbol(cleaned).uppercase(Locale.US)
        }
        val now = System.currentTimeMillis()
        return when (range) {
            StockChartRange.DAY -> {
                val cached = intraday5mCache[key]
                val series = if (cached != null && (now - cached.fetchedAtMs) < 90_000L && cached.points.size >= 2) {
                    cached.points
                } else {
                    val fetched = stockRepository.fetchIntradayPoints(cleaned, interval = "5m", range = "5d")
                    if (fetched.size >= 2) {
                        intraday5mCache[key] = CachedIntradaySeries(now, fetched)
                    }
                    fetched
                }
                sliceIntradayForRange(series, range)
            }
            StockChartRange.WEEK -> {
                val cached = intraday15mCache[key]
                val series = if (cached != null && (now - cached.fetchedAtMs) < 180_000L && cached.points.size >= 2) {
                    cached.points
                } else {
                    val fetched = stockRepository.fetchIntradayPoints(cleaned, interval = "15m", range = "1mo")
                    if (fetched.size >= 2) {
                        intraday15mCache[key] = CachedIntradaySeries(now, fetched)
                    }
                    fetched
                }
                sliceIntradayForRange(series, range)
            }
            StockChartRange.MONTH -> {
                val cached = intraday1hCache[key]
                val series = if (cached != null && (now - cached.fetchedAtMs) < 300_000L && cached.points.size >= 2) {
                    cached.points
                } else {
                    val fetched = stockRepository.fetchIntradayPoints(cleaned, interval = "1h", range = "3mo")
                    if (fetched.size >= 2) {
                        intraday1hCache[key] = CachedIntradaySeries(now, fetched)
                    }
                    fetched
                }
                sliceIntradayForRange(series, range)
            }
            else -> emptyList()
        }
    }


    private var settledIntradayCollection by mutableStateOf<String?>(null)

    private var settledIntradayCurrency by mutableStateOf<StockDisplayCurrency?>(null)

    private var settledIntradayHoldings by mutableStateOf<List<StockHolding>>(emptyList())


    fun isPortfolioIntradaySettledFor(range: StockChartRange) =
        stockPortfolioIntradayRange == range && settledIntradayCollection == activeStockCollection &&
            settledIntradayCurrency == stockDisplayCurrency &&
            settledIntradayHoldings == activeStockHoldings().filter { it.shares > 0.0 || isCashHolding(it) }


    fun ensurePortfolioIntradayHistory(range: StockChartRange, forceRefresh: Boolean = false) {
        if (!isStockMode) return
        portfolioIntradayJob?.cancel()
        val collection = activeStockCollection
        val displayCurrency = stockDisplayCurrency
        if (range != StockChartRange.DAY && range != StockChartRange.WEEK && range != StockChartRange.MONTH) {
            stockPortfolioIntradayHistory = emptyList()
            stockPortfolioIntradayRange = null
            return
        }
        val activeHoldings = activeStockHoldings().filter { it.shares > 0.0 || isCashHolding(it) }
        val stockSymbols = activeHoldings
            .filterNot(::isCashHolding)
            .map { StockRepository.normalizeSymbol(it.symbol) }
            .filterNot { StockRepository.looksLikeIsin(it) || StockRepository.looksLikeYahooFundTicker(it) }
            .distinct()
        if (stockSymbols.isEmpty()) {
            stockPortfolioIntradayHistory = emptyList()
            stockPortfolioIntradayRange = range
            settledIntradayCollection = collection
            settledIntradayCurrency = displayCurrency
            settledIntradayHoldings = activeHoldings
            return
        }
        val generation = stockPortfolioGeneration
        val targetCurrency = stockDisplayCurrency.currencyCode
        val snapshotsCopy = resolvedStockSnapshotsForHoldings(activeHoldings)
        val converter = StockCurrencyConverter(
            rawExchangeRates = StockUiPreferencesState.exchangeRates,
            rawHistoricalRates = StockUiPreferencesState.historicalExchangeRates,
        )
        portfolioIntradayJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val intradayMap = withContext(Dispatchers.IO) {
                coroutineScope {
                    stockSymbols.map { sym ->
                        async {
                            val key = sym.uppercase(Locale.US)
                            val series = when (range) {
                                StockChartRange.DAY -> {
                                    val cached = intraday5mCache[key]
                                    if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < 90_000L && cached.points.size >= 2) {
                                        cached.points
                                    } else {
                                        val fetched = stockRepository.fetchIntradayPoints(sym, interval = "5m", range = "5d")
                                        if (fetched.size >= 2) {
                                            intraday5mCache[key] = CachedIntradaySeries(now, fetched)
                                        }
                                        fetched
                                    }
                                }
                                StockChartRange.WEEK -> {
                                    val cached = intraday15mCache[key]
                                    if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < 180_000L && cached.points.size >= 2) {
                                        cached.points
                                    } else {
                                        val fetched = stockRepository.fetchIntradayPoints(sym, interval = "15m", range = "1mo")
                                        if (fetched.size >= 2) {
                                            intraday15mCache[key] = CachedIntradaySeries(now, fetched)
                                        }
                                        fetched
                                    }
                                }
                                StockChartRange.MONTH -> {
                                    val cached = intraday1hCache[key]
                                    if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < 300_000L && cached.points.size >= 2) {
                                        cached.points
                                    } else {
                                        val fetched = stockRepository.fetchIntradayPoints(sym, interval = "1h", range = "3mo")
                                        if (fetched.size >= 2) {
                                            intraday1hCache[key] = CachedIntradaySeries(now, fetched)
                                        }
                                        fetched
                                    }
                                }
                                else -> emptyList()
                            }
                            sym to if (range == StockChartRange.WEEK || range == StockChartRange.MONTH) {
                                sliceIntradayForRange(series, range)
                            } else {
                                series
                            }
                        }
                    }.associate { it.await() }
                }
            }
            if (generation != stockPortfolioGeneration) return@launch
            val built = StockPortfolioValuationEngine.buildIntradayPortfolioHistory(
                holdings = activeHoldings,
                snapshots = snapshotsCopy,
                intradayBySymbol = intradayMap,
                preferredCurrency = targetCurrency,
                converter = converter,
                dayOnly = range == StockChartRange.DAY,
                fundNavObservations = stockLocalStore.loadFundNavObservations(),
            )
            stockPortfolioIntradayHistory = built
            stockPortfolioIntradayRange = range
            settledIntradayCollection = collection
            settledIntradayCurrency = displayCurrency
            settledIntradayHoldings = activeHoldings
        }
    }


    fun refreshMarketIndices(force: Boolean = false) {
        if (!isStockMode) return
        if (stockMarketIndicesLoading && !force) return
        val selectedSpecs = com.roinur.stocktracker.data.market.MarketIndexCatalog.resolveSelectedSpecs(selectedMarketIndexSymbols)
        if (!force && marketIndicesLoadedOnce && stockMarketIndices.size == selectedSpecs.size) return
        marketIndicesLoadedOnce = true
        stockMarketIndicesLoading = true
        val reqGen = ++marketIndicesRequestGeneration
        viewModelScope.launch {
            try {
                val fetched = withContext(Dispatchers.IO) {
                    stockRepository.fetchMarketIndices(selectedSpecs)
                }
                if (reqGen != marketIndicesRequestGeneration) return@launch
                if (fetched.isNotEmpty()) {
                    stockMarketIndices = fetched
                    withContext(Dispatchers.IO) {
                        stockLocalStore.saveMarketIndicesCache(fetched)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                if (reqGen == marketIndicesRequestGeneration) {
                    stockMarketIndicesLoading = false
                }
            }
        }
    }


    fun updateSelectedMarketIndices(symbols: List<String>) {
        if (!isStockMode) return
        val resolvedSpecs = com.roinur.stocktracker.data.market.MarketIndexCatalog.resolveSelectedSpecs(symbols)
        val resolvedSymbols = resolvedSpecs.map { it.symbol }
        selectedMarketIndexSymbols = resolvedSymbols
        val existingBySymbol = stockMarketIndices.associateBy { it.symbol.uppercase(Locale.US) }
        val reordered = resolvedSpecs.mapNotNull { spec ->
            existingBySymbol[spec.symbol.uppercase(Locale.US)]
        }
        stockMarketIndices = reordered
        viewModelScope.launch(Dispatchers.IO) {
            stockLocalStore.saveSelectedMarketIndexSymbols(resolvedSymbols)
            if (reordered.isNotEmpty()) {
                stockLocalStore.saveMarketIndicesCache(reordered)
            }
        }
        val missingAny = resolvedSpecs.any { spec ->
            !existingBySymbol.containsKey(spec.symbol.uppercase(Locale.US))
        }
        if (missingAny || reordered.size != resolvedSpecs.size) {
            marketIndicesLoadedOnce = false
            refreshMarketIndices(force = true)
        }
    }


    fun entryReadFilterLabel(): String = stockCollectionLabel(activeStockCollection)

    fun stockCollectionLabelForUi(collectionId: String): String {
        return stockCollectionDisplayLabel(collectionId)
    }


    fun selectStockCollection(collectionId: String) {
        if (!isStockMode) return
        val cycle = normalizedStockCollectionCycle(stockCollectionCycleOrder)
        val resolved = if (collectionId in cycle) collectionId else cycle.first()
        if (activeStockCollection == resolved) return
        activeStockCollection = resolved
        saveActiveStockCollection()
        refreshStockCollections(selectedCode, reload = false)
        setStatus("Showing ${stockCollectionDisplayLabel(activeStockCollection)}.")
    }


    private val marketPreviewSnapshotCache = java.util.concurrent.ConcurrentHashMap<String, StockSnapshot>()

    private val marketIndexExtendedCache = java.util.concurrent.ConcurrentHashMap<String, MarketIndexQuote>()


    suspend fun searchStockCandidates(query: String): List<StockSearchResult> {
        return stockRepository.search(query).getOrDefault(emptyList())
    }


    suspend fun searchStockMarketIndices(query: String) = stockRepository.searchMarketIndices(query)


    suspend fun fetchMarketPreviewSnapshot(symbol: String): Result<StockSnapshot> {
        val cleaned = symbol.trim()
        val key = StockRepository.normalizeSymbol(cleaned).uppercase(Locale.US)
        marketPreviewSnapshotCache[key]?.let { cached ->
            return Result.success(cached)
        }
        val result = withContext(Dispatchers.IO) {
            stockRepository.fetchSnapshot(cleaned)
        }
        result.getOrNull()?.let { snap ->
            marketPreviewSnapshotCache[key] = snap
            marketPreviewSnapshotCache[StockRepository.normalizeSymbol(snap.symbol).uppercase(Locale.US)] = snap
        }
        return result
    }


    suspend fun fetchMarketIndexFiveYear(symbol: String): MarketIndexQuote? {
        val key = symbol.trim().uppercase(Locale.US)
        marketIndexExtendedCache[key]?.let { return it }
        val fetched = withContext(Dispatchers.IO) {
            stockRepository.fetchMarketIndexDetail(symbol, range = "5y")
        }
        if (fetched != null) {
            marketIndexExtendedCache[key] = fetched
            val updated = stockMarketIndices.map { existing ->
                if (existing.symbol.equals(fetched.symbol, ignoreCase = true) && fetched.history.size >= existing.history.size) {
                    fetched
                } else {
                    existing
                }
            }
            if (updated != stockMarketIndices) {
                stockMarketIndices = updated
            }
        }
        return fetched
    }


    fun openExternalMarketUrl(symbol: String, exchange: String? = null) {
        val resolvedExchange = exchange
            ?: stockSnapshots[StockRepository.normalizeSymbol(symbol)]?.exchange
        val app = getApplication<Application>()
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(stockFinanceUrl(symbol, resolvedExchange))).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onSuccess {
            setStatus("Opened ${StockRepository.displayTicker(symbol)} in browser.")
        }.onFailure { exc ->
            errorDialogMessage = "Could not open page:\n${exc.message ?: "unknown error"}"
            setStatus("Could not open stock page.")
        }
    }


    fun addStockWithInputs(symbol: String, shares: Double?, buyPrice: Double?) {
        val cleaned = symbol.trim()
        if (cleaned.isBlank()) return
        val raw = buildString {
            append(cleaned)
            if (shares != null) {
                append(' ')
                append(shares)
                if (buyPrice != null) {
                    append(' ')
                    append(buyPrice)
                }
            }
        }
        addOrUpdateRawInput(raw)
    }


    fun addStockToWatchlist(symbol: String) {
        addOrUpdateRawInput(symbol.trim(), targetStockCollection = STOCK_COLLECTION_WATCHLIST)
    }


    fun stockHoldingIdForSymbol(symbol: String, watchlist: Boolean): Int? {
        val normalized = StockRepository.normalizeSymbol(symbol)
        return stockHoldings.firstOrNull {
            StockRepository.normalizeSymbol(it.symbol) == normalized &&
                (normalizedHoldingCollectionName(it) == STOCK_COLLECTION_WATCHLIST) == watchlist
        }?.id
    }


    fun requestStockCollectionPickerForUi(code: Int) {
        requestStockCollectionPicker(code)
    }


    fun entryReadFilterCycleSummary(): String {
        return normalizedStockCollectionCycle(stockCollectionCycleOrder)
            .joinToString(" → ") { stockCollectionDisplayLabel(it) }
    }


    fun resetEntryReadFilterCycleOrder() {
        stockCollectionCycleOrder = defaultStockCollectionCycle()
        saveStockCollectionCycleOrder()
        if (activeStockCollection !in stockCollectionCycleOrder) {
            activeStockCollection = stockCollectionCycleOrder.first()
            saveActiveStockCollection()
        }
        loadEntries(selectedCode)
        setStatus("Stock collection cycle reset.")
    }


    fun updateStockCollectionCycleOrder(order: List<String>) {
        val normalized = normalizedStockCollectionCycle(order)
        stockCollectionCycleOrder = normalized
        saveStockCollectionCycleOrder()
        if (activeStockCollection !in normalized) {
            activeStockCollection = normalized.firstOrNull() ?: STOCK_COLLECTION_SHOW_ALL
            saveActiveStockCollection()
        }
        loadEntries(selectedCode)
        setStatus("Stock collections updated.")
    }


    fun removeStockCollectionFromCycle(collectionId: String) {
        val current = normalizedStockCollectionCycle(stockCollectionCycleOrder)
        if (current.size <= 1) {
            setStatus("At least one stock collection must stay enabled.")
            return
        }
        updateStockCollectionCycleOrder(current.filterNot { it == collectionId })
    }


    fun addStockCollectionToCycle(collectionId: String) {
        val normalizedCollection = when (collectionId) {
            STOCK_COLLECTION_SHOW_ALL -> STOCK_COLLECTION_SHOW_ALL
            STOCK_COLLECTION_PORTFOLIO -> STOCK_COLLECTION_PORTFOLIO
            STOCK_COLLECTION_WATCHLIST -> STOCK_COLLECTION_WATCHLIST
            STOCK_COLLECTION_FUNDS -> STOCK_COLLECTION_FUNDS
            STOCK_COLLECTION_CASH -> STOCK_COLLECTION_CASH
            else -> normalizeStockCollectionName(collectionId) ?: return
        }
        if (!isBuiltInStockCollection(normalizedCollection) && normalizedCollection !in stockAvailableCollectionIds()) return
        if (normalizedCollection in stockCollectionCycleOrder) return
        updateStockCollectionCycleOrder(stockCollectionCycleOrder + normalizedCollection)
    }


    fun stockCollectionChoices(): List<String> {
        return stockAvailableCollectionIds().filter { it != STOCK_COLLECTION_SHOW_ALL }
    }


    fun stockCollectionCycleCandidates(): List<String> {
        return stockAvailableCollectionIds()
    }


    fun stockCollectionLabel(collectionId: String): String {
        return stockCollectionDisplayLabel(collectionId)
    }


    fun chooseStockChartRange(range: StockChartRange) {
        if (stockChartRange == range) return
        stockChartRange = range
        prefs.edit().putString(KEY_STOCK_CHART_RANGE, range.name).apply()
        applyStockUiPreferences()
        setStatus("Stock chart range: ${range.label}.")
    }


    fun toggleStockOverviewPercentMode() {
        val next = !stockOverviewPercentMode
        stockOverviewPercentMode = next
        prefs.edit().putBoolean(KEY_STOCK_OVERVIEW_PERCENT_MODE, next).apply()
    }


    private fun loadStockEntrySortRange(): StockChartRange {
        val raw = prefs.getString(KEY_STOCK_ENTRY_SORT_RANGE, StockChartRange.DAY.name).orEmpty()
        return StockChartRange.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: StockChartRange.DAY
    }


    fun updateStockHoldingsSectionOrder(order: List<StockHoldingsSection>) {
        val normalized = order.distinct()
        stockHoldingsSectionOrder = normalized
        prefs.edit()
            .putString(KEY_STOCK_HOLDINGS_SECTION_ORDER, encodeStockHoldingsSectionOrder(normalized))
            .apply()
        scheduleContinuousProceduralBackup()
    }


    fun removeStockHoldingsSection(section: StockHoldingsSection) {
        updateStockHoldingsSectionOrder(stockHoldingsSectionOrder.filterNot { it == section })
    }


    fun addStockHoldingsSection(section: StockHoldingsSection) {
        if (section in stockHoldingsSectionOrder) return
        updateStockHoldingsSectionOrder(stockHoldingsSectionOrder + section)
    }


    fun resetStockHoldingsSectionOrder() {
        updateStockHoldingsSectionOrder(defaultStockHoldingsSectionOrder())
    }


    private fun loadStockHoldingsSectionOrder(): List<StockHoldingsSection> {
        return decodeStockHoldingsSectionOrder(prefs.getString(KEY_STOCK_HOLDINGS_SECTION_ORDER, null))
    }


    fun setDefaultEntrySort(field: EntrySortField?, direction: SortDirection) {
        defaultEntrySortField = field
        defaultEntrySortDirection = direction
        prefs.edit()
            .putString(KEY_DEFAULT_ENTRY_SORT_FIELD, field?.name ?: "NONE")
            .putString(KEY_DEFAULT_ENTRY_SORT_DIRECTION, direction.name)
            .apply()
        sortField = field
        sortDirection = direction
        loadEntries(selectedCode, autoSelectFirst = false)
        setStatus("Default entry sort set to ${describeEntrySort(field, direction)}.")
    }


    fun resetDefaultEntrySort() {
        setDefaultEntrySort(field = null, direction = SortDirection.DESC)
    }


    fun selectEntry(code: Int?) {
        selectedCode = code
        selectedDetail = code?.let(::stockDetailForCode)
        selectedSeriesNeighbors = SeriesNeighbors()
    }

    fun openThumbnailPreviewInBrowser(code: Int) {
        if (code <= 0) return
        val symbol = stockSymbolForCode(code)
        if (symbol == null) {
            infoDialogMessage = "Select a stock first."
            return
        }
        val app = getApplication<Application>()
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(stockFinanceUrl(symbol))).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onSuccess {
            setStatus("Opened ${StockRepository.displayTicker(symbol)} in browser.")
        }.onFailure { exc ->
            errorDialogMessage = "Could not open stock page:\n${exc.message ?: "unknown error"}"
            setStatus("Could not open stock page.")
        }
    }

    fun importFromBrowserClipboard(rawInput: String) {
        val candidate = resolveBrowserClipboardCandidate(rawInput)
        if (candidate.isNullOrBlank()) {
            setStatus("Copied text was not recognized as code/artist/group input.")
            return
        }
        addOrUpdateRawInput(candidate.trim())
    }


    fun togglePureGalleryMode() {
        pureGalleryMode = !pureGalleryMode
        prefs.edit()
            .putBoolean(KEY_PURE_GALLERY_MODE, pureGalleryMode)
            .putInt(KEY_GALLERY_COLUMNS, galleryColumns)
            .apply()
        loadEntries(selectedCode)
        setStatus(
            if (pureGalleryMode) {
                "Pure Gallery Mode enabled ($galleryColumns across)."
            } else {
                "Pure Gallery Mode disabled (standard stocks layout)."
            }
        )
    }


    fun setOrChangeAppLockPin(pinInput: String, enableIfDisabled: Boolean = true): String? {
        val normalized = normalizePinInput(pinInput)
        if (normalized.isBlank()) {
            return "PIN cannot be empty."
        }
        if (normalized.length > 20) {
            return "PIN cannot be longer than 20 digits."
        }

        val salt = generatePinSalt()
        val hash = hashPin(normalized, salt)
        appLockPinSalt = salt
        appLockPinHash = hash
        val editor = prefs.edit()
            .putString(KEY_APP_LOCK_PIN_SALT, salt)
            .putString(KEY_APP_LOCK_PIN_HASH, hash)

        if (enableIfDisabled && !appLockEnabled) {
            appLockEnabled = true
            editor.putBoolean(KEY_APP_LOCK_ENABLED, true)
            setStatus("App lock enabled.")
        } else {
            setStatus("App lock PIN updated.")
        }
        editor.apply()
        if (!appLockEnabled) {
            appLocked = false
        }
        val now = System.currentTimeMillis()
        setAppLockGraceUntil(now + APP_LOCK_GRACE_MS)
        appLocked = false
        appLockNonce = System.currentTimeMillis()
        return null
    }

    fun disableAppLock() {
        appLockEnabled = false
        appLocked = false
        incognitoToggleAuthPending = false
        appLockPinHash = ""
        appLockPinSalt = ""
        appLockNonce = System.currentTimeMillis()
        setAppLockGraceUntil(0L)
        prefs.edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, false)
            .putString(KEY_APP_LOCK_PIN_HASH, "")
            .putString(KEY_APP_LOCK_PIN_SALT, "")
            .apply()
        setStatus("App lock disabled.")
    }

    private fun resolveBrowserClipboardCandidate(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        val firstLine = trimmed.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        if (parseStockInput(firstLine) != null) return firstLine
        if (parseStockInput(trimmed) != null) return trimmed
        if (firstLine.isNotBlank() && firstLine.length <= 80) {
            val tokenCount = firstLine.split(Regex("\\s+")).count { it.isNotBlank() }
            if (tokenCount in 1..6) return firstLine
        }
        return null
    }


    fun openSelectedInBrowser() {
        val detail = selectedDetail
        if (detail == null) {
            infoDialogMessage = "Select a stock first."
            return
        }
        if (isStockMode) {
            val symbol = stockSymbolFromSourceUrl(detail.sourceUrl)
            if (symbol == null) {
                infoDialogMessage = "Selected stock details unavailable."
                return
            }
            val resolvedExchange = stockSnapshots[StockRepository.normalizeSymbol(symbol)]?.exchange
                ?: decodeStockDetailPayload(detail)?.exchange
            val app = getApplication<Application>()
            runCatching {
                app.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(stockFinanceUrl(symbol, resolvedExchange))).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.onSuccess {
                setStatus("Opened ${StockRepository.displayTicker(symbol)} in browser.")
            }.onFailure { exc ->
                errorDialogMessage = "Could not open stock page:\n${exc.message ?: "unknown error"}"
                setStatus("Could not open stock page.")
            }
            return
        }
        openGalleryCodeBrowser(
            initialCode = detail.code,
            initialQuery = "",
            blockedTags = emptyList(),
            successStatus = "Opened code ${detail.code} preview in gallery browser."
        )
    }


    private fun openGalleryCodeBrowser(
        initialCode: Int? = null,
        initialQuery: String = "",
        initialCreatorType: String? = null,
        initialCreatorName: String? = null,
        incognitoModeEnabled: Boolean = this.incognitoModeEnabled,
        blockedTags: List<String> = emptyList(),
        successStatus: String
    ): Boolean = false


    fun getEntryDetail(code: Int): EntryDetail? = stockDetailForCode(code)

    private fun addOrUpdateRawInput(rawInput: String, targetStockCollection: String? = null) {
        val parsed = parseStockInput(rawInput)
        if (parsed == null) {
            errorDialogMessage = "Enter a ticker or ISIN, optionally followed by shares and buy price. Example: AAPL 5 180"
            return
        }
        addOrUpdateStock(parsed, targetStockCollection ?: targetCollectionForAddedSecurity(parsed.shares))
    }

    fun refetchCode(code: Int) {
        if (code <= 0) return
        if (stockBackupBusy || stockRefetchingCode == code) return
        val generation = stockPortfolioGeneration
        val holding = stockHoldingForCode(code) ?: return
        if (isCashHolding(holding)) {
            setStatus("Cash entries are local only and do not need re-fetch.")
            return
        }
        stockRefetchingCode = code
        viewModelScope.launch {
            try {
                setStatus("Refreshing ${StockRepository.displayTicker(holding.symbol)}...")
                val result = withContext(Dispatchers.IO) {
                    stockRepository.fetchSnapshot(holding.symbol)
                }
                if (generation != stockPortfolioGeneration || stockHoldingForCode(code)?.symbol != holding.symbol) return@launch
                result.onSuccess { snapshot ->
                    val holdingKey = StockRepository.normalizeSymbol(holding.symbol)
                    val snapKey = StockRepository.normalizeSymbol(snapshot.symbol)
                    val updates = buildMap {
                        put(snapKey, snapshot)
                        put(holdingKey, snapshot.copy(symbol = holdingKey))
                    }
                    persistStockSnapshots(stockSnapshots + updates)
                    persistStockHoldings(
                        stockHoldings.map { existing ->
                            if (existing.id == holding.id) {
                                existing.copy(companyName = snapshot.name.ifBlank { existing.companyName })
                            } else {
                                existing
                            }
                        }
                    )
                    refreshStockCollections(code)
                    setStatus("Refreshed ${snapshot.displaySymbol}.")
                }.onFailure { exc ->
                    errorDialogMessage = exc.message ?: "Could not refresh stock data."
                    setStatus("Stock refresh failed.")
                }
            } finally {
                if (stockRefetchingCode == code) {
                    stockRefetchingCode = null
                }
            }
        }
    }

    fun deleteSelected(removeLocalDownload: Boolean = false) {
        val code = selectedCode
        if (code == null) {
            infoDialogMessage = "Select a stock first."
            return
        }
        val holding = stockHoldingForCode(code)
        if (holding == null) {
            infoDialogMessage = "Select a stock first."
            return
        }
        persistStockTransactions(stockTransactions.filterNot { it.holdingId == code })
        persistStockHoldings(stockHoldings.filterNot { it.id == code })
        val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
        val symbolStillTracked = stockHoldings.any { it.id != code && StockRepository.normalizeSymbol(it.symbol) == normalizedSymbol }
        if (!symbolStillTracked) {
            persistStockSnapshots(stockSnapshots - normalizedSymbol)
        }
        refreshStockCollections(null)
        setStatus("Deleted ${StockRepository.displayTicker(holding.symbol)}.")
    }

    private fun replaceHoldingTransactionsWithPosition(
        code: Int,
        shares: Double,
        buyPrice: Double,
        date: LocalDate = LocalDate.now()
    ) {
        val holding = stockHoldingForCode(code) ?: return
        val preserved = stockTransactions.filter { it.holdingId != code }
        if (shares <= 0.0 || buyPrice < 0.0) {
            persistStockTransactions(preserved)
            persistStockHoldings(
                stockHoldings.map { existing ->
                    if (existing.id == code) existing.copy(shares = 0.0, buyPrice = buyPrice.coerceAtLeast(0.0)) else existing
                }
            )
            return
        }
        val nextTransactionId = stockLocalStore.nextTransactionId(stockTransactions)
        val replacement = StockTransaction(
            id = nextTransactionId,
            holdingId = code,
            type = StockTransactionType.BUY,
            shares = shares,
            price = buyPrice,
            date = date,
            fees = 0.0,
            createdAt = holding.addedAt.ifBlank { utcNowString() },
        )
        stockLocalStore.saveNextTransactionId(nextTransactionId + 1)
        persistStockTransactions(preserved + replacement)
        synchronizeHoldingsFromTransactions(persist = true)
    }


    private fun validateHoldingTransactions(holdingId: Int, transactions: List<StockTransaction>): String? {
        if (transactions.any { it.holdingId != holdingId }) return "Transaction list mismatch."
        if (transactions.any { it.shares <= 0.0 }) return "Shares must be greater than zero."
        if (transactions.any { it.price < 0.0 }) return "Price cannot be negative."
        if (transactions.any { it.fees < 0.0 }) return "Fees cannot be negative."
        var sharesHeld = 0.0
        transactions.sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id }).forEach { transaction ->
            when (transaction.type) {
                StockTransactionType.BUY -> sharesHeld += transaction.shares
                StockTransactionType.SELL -> {
                    if (transaction.shares > sharesHeld + 0.000001) {
                        return "A sell transaction cannot exceed the shares held at that point."
                    }
                    sharesHeld -= transaction.shares
                }
                StockTransactionType.DIVIDEND -> Unit
            }
        }
        return null
    }


    fun saveStockTransaction(code: Int, transactionId: Int?, draft: StockTransactionDraft): String? {
        if (!isStockMode || code <= 0) return "Stock mode is not active."
        val holding = stockHoldingForCode(code) ?: return "Stock not found."
        val currentTransactions = stockTransactionsForCode(code)
        val nextTransactionsForHolding = currentTransactions.toMutableList()
        val cleanedDraft = draft.copy(
            shares = draft.shares.coerceAtLeast(0.0),
            price = draft.price.coerceAtLeast(0.0),
            fees = draft.fees.coerceAtLeast(0.0),
        )
        if (cleanedDraft.shares <= 0.0) return "Shares must be greater than zero."

        val normalizedSettlement = StockCurrencyConverter.normalizeCurrencyCode(cleanedDraft.settlementCurrency)
        val normalizedFxRate = cleanedDraft.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 }
        val nextItem = if (transactionId != null && transactionId > 0) {
            val current = currentTransactions.firstOrNull { it.id == transactionId } ?: return "Transaction not found."
            current.copy(
                type = cleanedDraft.type,
                shares = cleanedDraft.shares,
                price = cleanedDraft.price,
                date = cleanedDraft.date,
                fees = cleanedDraft.fees,
                settlementCurrency = normalizedSettlement,
                settlementFxRate = normalizedFxRate,
            )
        } else {
            val nextId = stockLocalStore.nextTransactionId(stockTransactions)
            stockLocalStore.saveNextTransactionId(nextId + 1)
            StockTransaction(
                id = nextId,
                holdingId = code,
                type = cleanedDraft.type,
                shares = cleanedDraft.shares,
                price = cleanedDraft.price,
                date = cleanedDraft.date,
                fees = cleanedDraft.fees,
                createdAt = utcNowString(),
                settlementCurrency = normalizedSettlement,
                settlementFxRate = normalizedFxRate,
            )
        }

        val replaceIndex = nextTransactionsForHolding.indexOfFirst { it.id == nextItem.id }
        if (replaceIndex >= 0) {
            nextTransactionsForHolding[replaceIndex] = nextItem
        } else {
            nextTransactionsForHolding += nextItem
        }
        val validationError = validateHoldingTransactions(code, nextTransactionsForHolding)
        if (validationError != null) return validationError

        persistStockTransactions(
            stockTransactions.filter { it.holdingId != code } + nextTransactionsForHolding
        )
        synchronizeHoldingsFromTransactions(persist = true)
        refreshStockCollections(code)
        if (normalizedSettlement != null) {
            refreshStockDisplayExchangeRates()
        }
        setStatus("Updated transactions for ${StockRepository.displayTicker(holding.symbol)}.")
        return null
    }


    fun deleteStockTransaction(code: Int, transactionId: Int): String? {
        if (!isStockMode || code <= 0 || transactionId <= 0) return "Transaction not found."
        val holding = stockHoldingForCode(code) ?: return "Stock not found."
        val existing = stockTransactionsForCode(code)
        if (existing.none { it.id == transactionId }) return "Transaction not found."
        persistStockTransactions(
            stockTransactions.filterNot { it.id == transactionId && it.holdingId == code }
        )
        synchronizeHoldingsFromTransactions(persist = true)
        refreshStockCollections(code)
        setStatus("Removed a transaction from ${StockRepository.displayTicker(holding.symbol)}.")
        return null
    }


    fun deleteStockTransactionMatching(code: Int, transaction: StockTransaction): String? {
        if (!isStockMode || code <= 0) return "Transaction not found."
        val existing = stockTransactionsForCode(code)
        val resolved = existing.firstOrNull { it.id == transaction.id }
            ?: existing.firstOrNull {
                it.type == transaction.type &&
                    it.date == transaction.date &&
                    kotlin.math.abs(it.shares - transaction.shares) <= 0.000001 &&
                    kotlin.math.abs(it.price - transaction.price) <= 0.000001 &&
                    kotlin.math.abs(it.fees - transaction.fees) <= 0.000001
            }
            ?: return "Transaction not found."
        return deleteStockTransaction(code, resolved.id)
    }


    private fun addOrUpdateStock(parsed: ParsedStockInput, targetCollection: String) {
        if (stockBackupBusy) return
        val generation = stockPortfolioGeneration
        viewModelScope.launch {
            setStatus("Fetching ${parsed.symbol.uppercase(Locale.US)}...")
            val result = withContext(Dispatchers.IO) {
                stockRepository.fetchSnapshot(parsed.symbol)
            }
            if (generation != stockPortfolioGeneration) return@launch
            result.onSuccess { snapshot ->
                reloadStockState()
                val normalizedSymbol = StockRepository.normalizeSymbol(snapshot.symbol)
                val currentHoldings = stockHoldings.toMutableList()
                val existingIndex = currentHoldings.indexOfHoldingInCollection(
                    normalizedSymbol, targetCollection, ::normalizedHoldingCollectionName
                )
                var selectedId: Int
                val sharesInput = parsed.shares?.coerceAtLeast(0.0)
                val costInput = parsed.buyPrice?.coerceAtLeast(0.0)
                if (existingIndex >= 0) {
                    val current = currentHoldings[existingIndex]
                    val nextHolding = current.copy(
                        symbol = normalizedSymbol,
                        collectionName = targetCollection,
                        companyName = snapshot.name.ifBlank { current.companyName }
                    )
                    currentHoldings[existingIndex] = nextHolding
                    selectedId = nextHolding.id
                    persistStockHoldings(currentHoldings)
                    persistStockSnapshots(stockSnapshots + (normalizedSymbol to snapshot))
                    if ((sharesInput != null || costInput != null) &&
                        !(targetCollection == STOCK_COLLECTION_WATCHLIST && (sharesInput ?: 0.0) <= 0.0)
                    ) {
                        replaceHoldingTransactionsWithPosition(
                            code = selectedId,
                            shares = sharesInput ?: current.shares,
                            buyPrice = costInput ?: current.buyPrice,
                        )
                    }
                    refreshStockCollections(selectedId)
                    setStatus("Updated ${snapshot.displaySymbol}.")
                } else {
                    val nextId = stockLocalStore.nextHoldingId(currentHoldings)
                    val newHolding = StockHolding(
                        id = nextId,
                        symbol = normalizedSymbol,
                        shares = sharesInput ?: 0.0,
                        buyPrice = costInput ?: snapshot.price,
                        collectionName = targetCollection,
                        companyName = snapshot.name,
                        rating = 0,
                        pinned = false,
                        addedAt = utcNowString()
                    )
                    currentHoldings += newHolding
                    stockLocalStore.saveNextHoldingId(nextId + 1)
                    selectedId = nextId
                    persistStockHoldings(currentHoldings)
                    persistStockSnapshots(stockSnapshots + (normalizedSymbol to snapshot))
                    if ((sharesInput ?: 0.0) > 0.0) {
                        replaceHoldingTransactionsWithPosition(
                            code = selectedId,
                            shares = sharesInput ?: 0.0,
                            buyPrice = costInput ?: snapshot.price,
                        )
                    }
                    refreshStockCollections(selectedId)
                    setStatus("Added ${snapshot.displaySymbol} to ${stockCollectionDisplayLabel(targetCollection)}.")
                }
            }.onFailure { exc ->
                errorDialogMessage = exc.message ?: "Could not fetch stock data."
                setStatus("Stock lookup failed.")
            }
        }
    }


    fun addCashHolding(
        label: String,
        source: String,
        notes: String,
        amount: Double,
        rawCurrency: String,
        interestRatePercent: Double,
        interestCadence: CashInterestCadence,
        interestCompound: Boolean,
        startDate: LocalDate,
    ): String? {
        if (!isStockMode) return "Stock mode is not active."
        val normalizedLabel = label.trim()
        if (normalizedLabel.isBlank()) return "Cash name cannot be empty."
        val normalizedSource = source.trim()
        if (normalizedSource.isBlank()) return "Cash source cannot be empty."
        val safeAmount = amount.coerceAtLeast(0.0)
        val currency = rawCurrency.trim().uppercase(Locale.US).ifBlank {
            stockDisplayCurrency.currencyCode ?: "SEK"
        }
        val nextId = stockLocalStore.nextHoldingId(stockHoldings)
        val symbol = buildCashSymbol(nextId, currency)
        val newHolding = StockHolding(
            id = nextId,
            symbol = symbol,
            shares = 1.0,
            buyPrice = safeAmount,
            collectionName = STOCK_COLLECTION_CASH,
            companyName = normalizedLabel,
            sourceName = normalizedSource,
            notes = notes.trim(),
            cashInterestRatePercent = interestRatePercent.coerceAtLeast(0.0),
            cashInterestCadence = interestCadence,
            cashInterestCompound = interestCompound,
            rating = 0,
            pinned = false,
            addedAt = startDate.atStartOfDay().format(UTC_TIMESTAMP_FORMAT),
        )
        stockLocalStore.saveNextHoldingId(nextId + 1)
        persistStockHoldings(stockHoldings + newHolding)
        persistStockSnapshots(
            stockSnapshots + (StockRepository.normalizeSymbol(symbol) to buildCashSnapshot(symbol, normalizedLabel, safeAmount, currency))
        )
        refreshStockCollections(nextId)
        setStatus("Added cash entry '$normalizedLabel'.")
        return null
    }


    fun updateCashHolding(
        code: Int,
        label: String,
        source: String,
        notes: String,
        rawCurrency: String,
        amount: Double,
        interestRatePercent: Double,
        interestCadence: CashInterestCadence,
        interestCompound: Boolean,
        startDate: LocalDate,
    ): String? {
        if (!isStockMode || code <= 0) return "Cash entry not found."
        val holding = stockHoldingForCode(code) ?: return "Cash entry not found."
        if (!isCashHolding(holding)) return "Cash entry not found."
        val normalizedLabel = label.trim()
        if (normalizedLabel.isBlank()) return "Cash name cannot be empty."
        val normalizedSource = source.trim()
        if (normalizedSource.isBlank()) return "Cash source cannot be empty."
        val safeAmount = amount.coerceAtLeast(0.0)
        val currency = rawCurrency.trim().uppercase(Locale.US).ifBlank {
            cashCurrencyFromSymbol(holding.symbol) ?: stockDisplayCurrency.currencyCode ?: "SEK"
        }
        val oldSymbol = StockRepository.normalizeSymbol(holding.symbol)
        val newSymbol = buildCashSymbol(code, currency)
        persistStockHoldings(
            stockHoldings.map { current ->
                if (current.id == code) {
                    current.copy(
                        symbol = newSymbol,
                        shares = 1.0,
                        buyPrice = safeAmount,
                        collectionName = STOCK_COLLECTION_CASH,
                        companyName = normalizedLabel,
                        sourceName = normalizedSource,
                        notes = notes.trim(),
                        cashInterestRatePercent = interestRatePercent.coerceAtLeast(0.0),
                        cashInterestCadence = interestCadence,
                        cashInterestCompound = interestCompound,
                        addedAt = startDate.atStartOfDay().format(UTC_TIMESTAMP_FORMAT),
                    )
                } else {
                    current
                }
            }
        )
        val nextSnapshots = stockSnapshots.toMutableMap().apply {
            remove(oldSymbol)
            put(StockRepository.normalizeSymbol(newSymbol), buildCashSnapshot(newSymbol, normalizedLabel, safeAmount, currency))
        }
        persistStockSnapshots(nextSnapshots)
        refreshStockCollections(code)
        setStatus("Updated cash entry '$normalizedLabel'.")
        return null
    }


    fun updateStockCustomThumbnail(code: Int, customThumbnailUrl: String?): String? {
        if (!isStockMode || code <= 0) return "Entry not found."
        val holding = stockHoldingForCode(code) ?: return "Entry not found."
        val normalizedUrl = customThumbnailUrl?.trim().orEmpty()
        persistStockHoldings(
            stockHoldings.map { current ->
                if (current.id == holding.id) {
                    current.copy(customThumbnailUrl = normalizedUrl)
                } else {
                    current
                }
            }
        )
        refreshStockCollections(code, autoSelectFirst = false)
        setStatus(
            if (normalizedUrl.isBlank()) {
                "Removed custom image for ${stockTickerLabelForCode(code)}."
            } else {
                "Updated custom image for ${stockTickerLabelForCode(code)}."
            }
        )
        return null
    }


    fun updateStockTicker(code: Int, rawSymbol: String) {
        if (!isStockMode || code <= 0 || stockBackupBusy) return
        val generation = stockPortfolioGeneration
        val holding = stockHoldingForCode(code) ?: return
        val input = rawSymbol.trim().uppercase(Locale.US)
        if (input.isBlank()) {
            errorDialogMessage = "Ticker cannot be empty."
            return
        }
        viewModelScope.launch {
            setStatus("Updating ${StockRepository.displayTicker(holding.symbol)} to $input...")
            val result = withContext(Dispatchers.IO) {
                stockRepository.fetchSnapshot(input)
            }
            if (generation != stockPortfolioGeneration || stockHoldingForCode(code)?.symbol != holding.symbol) return@launch
            result.onSuccess { snapshot ->
                val normalizedSymbol = StockRepository.normalizeSymbol(snapshot.symbol)
                val duplicate = stockHoldings.firstOrNull {
                    it.id != code && StockRepository.normalizeSymbol(it.symbol) == normalizedSymbol
                }
                if (duplicate != null) {
                    errorDialogMessage = "${snapshot.displaySymbol} is already being tracked."
                    return@onSuccess
                }
                val oldSymbol = StockRepository.normalizeSymbol(holding.symbol)
                val updatedHoldings = stockHoldings.map { current ->
                    if (current.id == code) {
                        current.copy(
                            symbol = normalizedSymbol,
                            companyName = snapshot.name.ifBlank { current.companyName }
                        )
                    } else {
                        current
                    }
                }
                persistStockHoldings(updatedHoldings)
                val nextSnapshots = buildMap {
                    stockSnapshots.forEach { (symbol, currentSnapshot) ->
                        if (symbol != oldSymbol || stockHoldings.any { it.id != code && StockRepository.normalizeSymbol(it.symbol) == oldSymbol }) {
                            put(symbol, currentSnapshot)
                        }
                    }
                    put(normalizedSymbol, snapshot)
                }
                persistStockSnapshots(nextSnapshots)
                refreshStockCollections(code)
                setStatus("Updated ticker to ${snapshot.displaySymbol}.")
            }.onFailure { exc ->
                errorDialogMessage = exc.message ?: "Could not update ticker."
                setStatus("Ticker update failed.")
            }
        }
    }


    fun clearAllWithoutExport() {
        persistStockHoldings(emptyList())
        persistStockTransactions(emptyList())
        persistStockSnapshots(emptyMap())
        stockCustomCollections = emptyList()
        saveStockCustomCollections()
        stockCollectionCycleOrder = defaultStockCollectionCycle()
        saveStockCollectionCycleOrder()
        activeStockCollection = STOCK_COLLECTION_SHOW_ALL
        saveActiveStockCollection()
        stockLocalStore.saveNextHoldingId(1)
        stockLocalStore.saveNextTransactionId(1)
        refreshStockCollections(null)
        infoDialogMessage = "Cleared all tracked stocks."
        setStatus("Cleared all tracked stocks.")
    }

    fun setEntryRating(code: Int, rating: Int) {
        val safe = rating.coerceIn(0, 5)
        val next = stockHoldings.map { holding ->
            if (holding.id == code) holding.copy(rating = safe) else holding
        }
        persistStockHoldings(next)
        refreshStockCollections(code)
        val symbol = stockSymbolForCode(code)?.let(StockRepository::displayTicker) ?: "stock"
        setStatus("Set rating for $symbol to $safe/5.")
    }

    fun toggleEntryRead(code: Int) {
        if (incognitoModeEnabled) {
            setStatus("Read/unread toggle is disabled in incognito mode.")
            return
        }
        requestStockCollectionPicker(code)
    }

    fun copyCodeToClipboard(code: Int) {
        if (code <= 0) return
        val app = getApplication<Application>()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            setStatus("Could not access clipboard.")
            return
        }
        if (isStockMode) {
            val symbol = stockSymbolForCode(code)
            if (symbol == null) return
            val ticker = StockRepository.displayTicker(symbol)
            clipboard.setPrimaryClip(
                ClipData.newPlainText("Stock ticker", ticker)
            )
            setStatus("Copied $ticker to clipboard.")
            return
        }
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Stock Tracker code", code.toString())
        )
        setStatus("Copied code $code to clipboard.")
    }


    fun exportToUri(uri: Uri, clearAfterExport: Boolean) {
        val generation = stockPortfolioGeneration
        viewModelScope.launch {
            val exportRows = buildOpenStockExportRows(
                holdings = stockHoldings,
                snapshots = stockSnapshots,
                transactions = stockTransactions,
            )
            val exportText = buildYahooPortfolioCsvText(exportRows)
            val exportResult = runCatching {
                withContext(Dispatchers.IO) {
                    writeTextToUri(uri, exportText)
                    if (backupThumbnailArchiveEnabled && autoBackupTreeUri.isNotBlank()) {
                        syncBackupThumbnailArchiveWithProgress(
                            treeUriString = autoBackupTreeUri,
                            label = "Syncing backup thumbnails for export..."
                        )
                    } else {
                        null
                    }
                }
            }
            clearBackupProgress()
            exportResult.onFailure { exc ->
                errorDialogMessage = "Export failed:\n${exc.message ?: "unknown error"}"
                return@launch
            }
            val thumbnailSyncResult = exportResult.getOrNull()
            val stockCount = exportRows.map { it.symbol }.distinct().size
            val thumbCount = thumbnailSyncResult?.syncedCount ?: 0
            val thumbBytes = thumbnailSyncResult?.totalBytes ?: 0L
            if (clearAfterExport && generation != stockPortfolioGeneration) return@launch
            if (clearAfterExport) {
                persistStockHoldings(emptyList())
                persistStockTransactions(emptyList())
                persistStockSnapshots(emptyMap())
                stockCustomCollections = emptyList()
                saveStockCustomCollections()
                refreshStockCollections(null)
                infoDialogMessage =
                    if (backupThumbnailArchiveEnabled && autoBackupTreeUri.isNotBlank()) {
                        "Exported Yahoo Finance CSV with ${exportRows.size} transaction row(s) across $stockCount stocks, synced $thumbCount backup thumbnails (${formatStorageSize(thumbBytes)}), and cleared tracked stocks."
                    } else {
                        "Exported Yahoo Finance CSV with ${exportRows.size} transaction row(s) across $stockCount stocks, then cleared tracked stocks."
                    }
                setStatus("Exported stock data and cleared tracked stocks.")
            } else {
                infoDialogMessage =
                    if (backupThumbnailArchiveEnabled && autoBackupTreeUri.isNotBlank()) {
                        "Exported Yahoo Finance CSV with ${exportRows.size} transaction row(s) across $stockCount stocks and synced $thumbCount backup thumbnails (${formatStorageSize(thumbBytes)})."
                    } else {
                        "Exported Yahoo Finance CSV with ${exportRows.size} transaction row(s) across $stockCount stocks."
                    }
                setStatus("Yahoo Finance CSV export completed.")
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val exportRows = buildOpenStockExportRows(
                holdings = stockHoldings,
                snapshots = stockSnapshots,
                transactions = stockTransactions,
            )
            val exportResult = runCatching {
                withContext(Dispatchers.IO) {
                    writeTextToUri(uri, buildYahooPortfolioCsvText(exportRows))
                }
            }
            exportResult.onFailure { exc ->
                errorDialogMessage = "CSV export failed:\n${exc.message ?: "unknown error"}"
                return@launch
            }
            val stockCount = exportRows.map { it.symbol }.distinct().size
            infoDialogMessage =
                "Exported Yahoo Finance CSV with ${exportRows.size} transaction row(s) across $stockCount stocks."
            setStatus("Yahoo Finance CSV export completed.")
        }
    }

    internal fun exportStockBackup(uri: Uri, clearAfterExport: Boolean = false) {
        if (!isStockMode || stockBackupBusy) return
        val generation = stockPortfolioGeneration
        val holdings = stockHoldings
        val transactions = stockTransactions.filter { it.id > 0 }
        val preferences = stockBackupPreferences()
        runStockBackup("Export failed") {
            withContext(Dispatchers.IO) {
                stockBackupArchive.export(uri, holdings, transactions, preferences)
            }
            if (clearAfterExport) {
                if (generation != stockPortfolioGeneration) return@runStockBackup
                persistStockHoldings(emptyList())
                persistStockTransactions(emptyList())
                persistStockSnapshots(emptyMap())
                stockCustomCollections = emptyList()
                saveStockCustomCollections()
                stockCollectionCycleOrder = defaultStockCollectionCycle()
                saveStockCollectionCycleOrder()
                activeStockCollection = STOCK_COLLECTION_SHOW_ALL
                saveActiveStockCollection()
                stockLocalStore.saveNextHoldingId(1)
                stockLocalStore.saveNextTransactionId(1)
                refreshStockCollections(null)
                setStatus("Portfolio backup exported and tracked stocks cleared.")
                infoDialogMessage = "Saved ${holdings.size} holdings and ${transactions.size} transactions to the portfolio backup, then cleared tracked stocks."
            } else {
                setStatus("Portfolio backup exported.")
                infoDialogMessage = "Saved ${holdings.size} holdings and ${transactions.size} transactions to the portfolio backup."
            }
        }
    }


    internal fun previewStockBackup(uri: Uri?) {
        if (!isStockMode || stockBackupBusy) return
        runStockBackup("Could not open the portfolio backup") {
            val backup = withContext(Dispatchers.IO) { stockBackupArchive.read(uri) }
            pendingStockBackup = backup
            stockBackupPreview = StockBackupRestorePreview(
                holdings = backup.holdings.size,
                transactions = backup.transactions.size,
                images = backup.customImages.size,
                willReplaceHoldings = stockHoldings.isNotEmpty()
            )
        }
    }


    internal fun dismissStockBackupPreview() {
        if (stockBackupBusy) return
        pendingStockBackup = null
        stockBackupPreview = null
    }


    internal fun restoreStockBackup() {
        val backup = pendingStockBackup ?: return
        if (stockBackupBusy) return
        val previousHoldings = stockHoldings
        val previousTransactions = stockTransactions.filter { it.id > 0 }
        val previousPreferences = stockBackupPreferences()
        dismissStockBackupPreview()
        stockPortfolioGeneration += 1
        runStockBackup("Restore failed") {
            stockSnapshotBackfillJob?.cancel()
            stockSnapshotBackfillJob = null
            stockSnapshotBackfillAttempted.clear()
            withContext(Dispatchers.IO) {
                if (previousHoldings.isNotEmpty()) {
                    stockBackupArchive.saveRecoveryCopy(previousHoldings, previousTransactions, previousPreferences)
                }
                val holdings = stockBackupArchive.restoreImages(backup)
                stockLocalStore.replacePortfolio(holdings, backup)
            }
            hasStockBackupRecovery = stockBackupArchive.hasRecoveryCopy()
            restoreStockBackupPreferences(backup.portablePreferences)
            loadStockViewPreferences()
            selectedCode = null
            selectedDetail = null
            activeTagFilterIds.clear()
            codeInput = ""
            entrySearch = ""
            refreshStockCollections(null)
            setStatus("Portfolio backup restored.")
            infoDialogMessage = "Restored ${backup.holdings.size} holdings and ${backup.transactions.size} transactions."
        }
    }


    private fun runStockBackup(errorLabel: String, action: suspend () -> Unit) {
        stockBackupBusy = true
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errorDialogMessage = "$errorLabel: ${error.message ?: "Unexpected error."}"
            } finally {
                stockBackupBusy = false
            }
        }
    }


    fun refetchAllEntries() {
        if (stockBackupBusy) return
        val generation = stockPortfolioGeneration
        viewModelScope.launch {
            val holdings = stockHoldings.filterNot(::isCashHolding)
            if (holdings.isEmpty()) {
                infoDialogMessage = "No saved stocks to re-fetch."
                setStatus("Re-fetch all skipped: no saved stocks.")
                return@launch
            }
            setStatus("Refreshing ${holdings.size} tracked stocks. This can take a while.")
            holdings.forEachIndexed { index, holding ->
                val result = withContext(Dispatchers.IO) {
                    stockRepository.fetchSnapshot(holding.symbol)
                }
                if (generation != stockPortfolioGeneration) return@launch
                if (stockHoldingForCode(holding.id)?.symbol != holding.symbol) return@forEachIndexed
                result.onSuccess { snapshot ->
                    val holdingKey = StockRepository.normalizeSymbol(holding.symbol)
                    val snapKey = StockRepository.normalizeSymbol(snapshot.symbol)
                    val updates = buildMap {
                        put(snapKey, snapshot)
                        put(holdingKey, snapshot.copy(symbol = holdingKey))
                    }
                    persistStockSnapshots(stockSnapshots + updates)
                    persistStockHoldings(
                        stockHoldings.map { current ->
                            if (current.id == holding.id) {
                                current.copy(companyName = snapshot.name.ifBlank { current.companyName })
                            } else {
                                current
                            }
                        }
                    )
                    setStatus("Refreshed ${snapshot.displaySymbol} (${index + 1}/${holdings.size}).")
                }.onFailure { exc ->
                    errorDialogMessage = exc.message ?: "Could not refresh stock data."
                }
            }
            refreshStockCollections(selectedCode)
            setStatus("Re-fetched ${holdings.size} tracked stocks.")
        }
    }

    fun onExportCancelled(clearAfterExport: Boolean) {
        if (clearAfterExport) {
            setStatus("Clear all cancelled (export not completed).")
        } else {
            setStatus("Export cancelled.")
        }
    }


    fun importFromUri(uri: Uri) {
        if (stockBackupBusy) return
        val generation = stockPortfolioGeneration
        viewModelScope.launch {
            val textResult = runCatching { readTextFromUri(uri) }
            textResult.onFailure { exc ->
                errorDialogMessage = "Import failed:\nCould not read file:\n${exc.message ?: "unknown error"}"
                return@launch
            }

            val text = textResult.getOrNull().orEmpty()
            val csvPayload = try {
                parseYahooPortfolioCsv(text)
            } catch (exc: Exception) {
                errorDialogMessage = "Import failed:\n${exc.message ?: "Invalid Yahoo Finance CSV."}"
                return@launch
            }

            if (!csvPayload.hasExplicitCurrencyColumn) {
                pendingYahooCsvImportPayload = csvPayload to generation
                val uniqueSymbols = csvPayload.rows.map { StockRepository.normalizeSymbol(it.symbol) }.distinct().size
                pendingYahooCsvImportPrompt = PendingYahooCsvImportPrompt(
                    rowCount = csvPayload.rows.size,
                    symbolCount = uniqueSymbols,
                    suggestedCurrency = stockTransactionCurrency.currencyCode ?: stockDisplayCurrency.currencyCode ?: "SEK",
                )
                return@launch
            }

            completeYahooCsvImport(csvPayload, generation, overrideSettlementCurrency = null)
        }
    }

    fun defaultExportFilename(): String {
        return "sauce_export_${LocalDateTime.now().format(EXPORT_FILENAME_FORMAT)}.txt"
    }


    fun defaultCsvExportFilename(): String {
        if (isStockMode) {
            return "yahoo_portfolio_${LocalDateTime.now().format(EXPORT_FILENAME_FORMAT)}.csv"
        }
        return "sauce_export_${LocalDateTime.now().format(EXPORT_FILENAME_FORMAT)}.csv"
    }


    fun dismissYahooCsvImportPrompt() {
        pendingYahooCsvImportPrompt = null
        pendingYahooCsvImportPayload = null
    }


    fun confirmYahooCsvImportCurrency(settlementCurrency: String?) {
        val pending = pendingYahooCsvImportPayload ?: run {
            pendingYahooCsvImportPrompt = null
            return
        }
        pendingYahooCsvImportPrompt = null
        pendingYahooCsvImportPayload = null
        viewModelScope.launch {
            completeYahooCsvImport(
                csvPayload = pending.first,
                generation = pending.second,
                overrideSettlementCurrency = StockCurrencyConverter.normalizeCurrencyCode(settlementCurrency),
            )
        }
    }


    private suspend fun completeYahooCsvImport(
        csvPayload: YahooPortfolioCsvPayload,
        generation: Long,
        overrideSettlementCurrency: String?,
    ) {
        val csvResult = runCatching {
            importYahooPortfolioCsv(csvPayload, generation, overrideSettlementCurrency)
        }
        if (generation != stockPortfolioGeneration) return
        csvResult.onFailure { exc ->
            errorDialogMessage = "Import failed:\n${exc.message ?: "unknown error"}"
            return
        }
        val imported = csvResult.getOrNull() ?: return
        refreshStockCollections(imported.selectedCode, autoSelectFirst = imported.selectedCode == null)
        refreshStockDisplayExchangeRates()
        infoDialogMessage = buildString {
            appendLine("Yahoo Finance CSV import complete")
            appendLine()
            appendLine("Rows processed: ${imported.processedRows}")
            appendLine("Rows imported: ${imported.importedRows}")
            appendLine("Rows skipped: ${imported.skippedRows}")
            appendLine("Stocks added: ${imported.addedStocks}")
            appendLine("Stocks updated: ${imported.updatedStocks}")
            appendLine("Snapshots refreshed: ${imported.refreshedSnapshots}")
            if (overrideSettlementCurrency != null) {
                appendLine("Purchase currency: $overrideSettlementCurrency (historical FX applied)")
            }
            append("Imported transaction history replaced the app's tracked transaction history for those stocks.")
        }
        setStatus(
            "Imported ${imported.importedRows} Yahoo Finance row(s) across ${imported.addedStocks + imported.updatedStocks} stock(s)."
        )
    }


    private suspend fun importYahooPortfolioCsv(
        payload: YahooPortfolioCsvPayload,
        generation: Long,
        overrideSettlementCurrency: String? = null,
    ): YahooPortfolioImportResult {
        val importedSymbols = payload.rows
            .map { StockRepository.normalizeSymbol(it.symbol) }
            .distinct()
        if (importedSymbols.isEmpty()) {
            return YahooPortfolioImportResult(
                processedRows = payload.rows.size,
                importedRows = 0,
                skippedRows = payload.skippedRows,
                addedStocks = 0,
                updatedStocks = 0,
                refreshedSnapshots = 0,
                preservedSellTransactions = 0,
                droppedSellTransactions = 0,
                selectedCode = null,
            )
        }

        data class HoldingImportPlan(
            val holding: StockHolding,
            val transactions: List<StockTransaction>,
            val snapshot: StockSnapshot?,
            val added: Boolean,
        )

        val existingBySymbol = stockHoldings.groupBy { StockRepository.normalizeSymbol(it.symbol) }
        var nextHoldingId = stockLocalStore.nextHoldingId(stockHoldings)
        var nextTransactionId = stockLocalStore.nextTransactionId(stockTransactions)
        val nowUtc = utcNowString()

        val plans = withContext(Dispatchers.IO) {
            payload.rows
                .groupBy { StockRepository.normalizeSymbol(it.symbol) }
                .toSortedMap()
                .map { (normalizedSymbol, rows) ->
                    val isWatchlistImport = rows.all { it.quantity <= 0.0 }
                    val existing = existingBySymbol[normalizedSymbol].orEmpty().firstOrNull {
                        (normalizedHoldingCollectionName(it) == STOCK_COLLECTION_WATCHLIST) == isWatchlistImport
                    }
                    val holdingId = existing?.id ?: nextHoldingId++
                    val snapshot = stockRepository.fetchSnapshot(normalizedSymbol).getOrNull()
                        ?: stockSnapshots[normalizedSymbol]
                    val displayName = snapshot?.name
                        ?: existing?.companyName?.takeIf { it.isNotBlank() }
                        ?: rows.firstNotNullOfOrNull { row -> row.comment?.trim()?.takeIf { it.isNotBlank() } }
                        ?: normalizedSymbol.substringBefore(".")
                    val trackedSince = existing?.addedAt?.takeIf { it.isNotBlank() }
                        ?: rows.minOf { it.tradeDate }
                            .atStartOfDay()
                            .format(UTC_TIMESTAMP_FORMAT)
                    val nativeCurrency = StockPortfolioValuationEngine.inferCurrency(normalizedSymbol, snapshot?.currency)
                    val fetchedHistoricalFx = linkedMapOf<String, List<StockHistoricalPoint>>()
                    val existingHistoricalFx = StockUiPreferencesState.historicalExchangeRates
                    val importedTransactions = rows
                        .sortedWith(compareBy<YahooPortfolioCsvRow> { it.tradeDate }.thenBy { it.symbol })
                        .map { row ->
                            val effectiveSettlement = StockCurrencyConverter.normalizeCurrencyCode(
                                row.settlementCurrency ?: overrideSettlementCurrency
                            )
                            val resolvedSettlement = if (effectiveSettlement != null && nativeCurrency != null && effectiveSettlement != nativeCurrency) {
                                effectiveSettlement
                            } else {
                                null
                            }
                            val resolvedFxRate = if (resolvedSettlement != null && nativeCurrency != null) {
                                row.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 } ?: run {
                                    val pairKey = "$nativeCurrency->$resolvedSettlement"
                                    val inverseKey = "$resolvedSettlement->$nativeCurrency"
                                    if (!existingHistoricalFx.containsKey(pairKey) &&
                                        !existingHistoricalFx.containsKey(inverseKey) &&
                                        !fetchedHistoricalFx.containsKey(pairKey)
                                    ) {
                                        val series = stockRepository.fetchHistoricalExchangeRates(nativeCurrency, resolvedSettlement)
                                            .getOrNull()
                                            .orEmpty()
                                        if (series.isNotEmpty()) {
                                            fetchedHistoricalFx[pairKey] = series
                                        }
                                    }
                                    val converter = StockCurrencyConverter(
                                        rawExchangeRates = StockUiPreferencesState.exchangeRates,
                                        rawHistoricalRates = existingHistoricalFx + fetchedHistoricalFx,
                                    )
                                    converter.resolveRateOnDate(nativeCurrency, resolvedSettlement, row.tradeDate)
                                }
                            } else {
                                null
                            }
                            StockTransaction(
                                id = nextTransactionId++,
                                holdingId = holdingId,
                                type = row.transactionType,
                                shares = row.quantity,
                                price = row.purchasePrice,
                                date = row.tradeDate,
                                fees = row.commission.coerceAtLeast(0.0),
                                createdAt = nowUtc,
                                settlementCurrency = resolvedSettlement,
                                settlementFxRate = resolvedFxRate,
                            )
                        }
                    if (fetchedHistoricalFx.isNotEmpty()) {
                        val merged = StockUiPreferencesState.historicalExchangeRates + fetchedHistoricalFx
                        StockUiPreferencesState.historicalExchangeRates = merged
                        stockLocalStore.saveHistoricalExchangeRates(merged)
                    }
                    val validationError = validateHoldingTransactions(holdingId, importedTransactions)
                    if (validationError != null) {
                        throw IllegalArgumentException(
                            "Yahoo Finance CSV has invalid transaction order for ${StockRepository.displayTicker(normalizedSymbol)}: $validationError"
                        )
                    }
                    val metrics = stockRepository.computeHoldingMetrics(importedTransactions)
                    HoldingImportPlan(
                        holding = StockHolding(
                            id = holdingId,
                            symbol = normalizedSymbol,
                            shares = metrics.shares.coerceAtLeast(0.0),
                            buyPrice = metrics.averageCost.coerceAtLeast(0.0),
                            collectionName = run {
                                val isFund = isFundHoldingOrSymbol(normalizedSymbol, snapshot)
                                val hasRealTrades = importedTransactions.any {
                                    it.type == StockTransactionType.BUY || it.type == StockTransactionType.SELL
                                }
                                val fallbackCollection = when {
                                    isFund && (metrics.shares > 0.0 || hasRealTrades) -> STOCK_COLLECTION_FUNDS
                                    metrics.shares > 0.0 || hasRealTrades -> STOCK_COLLECTION_PORTFOLIO
                                    else -> STOCK_COLLECTION_WATCHLIST
                                }
                                existing?.collectionName
                                    ?.takeIf { it.isNotBlank() && (!hasRealTrades || !it.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true)) }
                                    ?: fallbackCollection
                            },
                            companyName = displayName,
                            notes = existing?.notes.orEmpty(),
                            customThumbnailUrl = existing?.customThumbnailUrl.orEmpty(),
                            cashInterestRatePercent = existing?.cashInterestRatePercent ?: 0.0,
                            cashInterestCadence = existing?.cashInterestCadence ?: CashInterestCadence.YEARLY,
                            cashInterestCompound = existing?.cashInterestCompound ?: true,
                            rating = existing?.rating ?: 0,
                            pinned = existing?.pinned ?: false,
                            addedAt = trackedSince,
                        ),
                        transactions = importedTransactions,
                        snapshot = snapshot,
                        added = existing == null,
                    )
                }
        }

        if (generation != stockPortfolioGeneration) throw CancellationException("Portfolio was restored during import.")
        val importedHoldingIds = plans.map { it.holding.id }.toSet()
        val nextHoldings = stockHoldings
            .filterNot { it.id in importedHoldingIds }
            .toMutableList()
            .apply { addAll(plans.map(HoldingImportPlan::holding)) }
            .sortedBy { it.id }
        val nextTransactions = stockTransactions
            .filterNot { it.holdingId in importedHoldingIds }
            .toMutableList()
            .apply { plans.forEach { addAll(it.transactions) } }
            .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
        val nextSnapshots = stockSnapshots.toMutableMap().apply {
            plans.forEach { plan ->
                plan.snapshot?.let { put(StockRepository.normalizeSymbol(it.symbol), it) }
            }
        }

        stockLocalStore.saveNextHoldingId(nextHoldingId)
        stockLocalStore.saveNextTransactionId(nextTransactionId)
        persistStockHoldings(nextHoldings)
        persistStockTransactions(nextTransactions)
        persistStockSnapshots(nextSnapshots)
        synchronizeHoldingsFromTransactions(persist = true)

        return YahooPortfolioImportResult(
            processedRows = payload.rows.size + payload.skippedRows,
            importedRows = payload.rows.size,
            skippedRows = payload.skippedRows,
            addedStocks = plans.count { it.added },
            updatedStocks = plans.count { !it.added },
            refreshedSnapshots = plans.count { it.snapshot != null },
            preservedSellTransactions = 0,
            droppedSellTransactions = 0,
            selectedCode = plans.firstOrNull()?.holding?.id,
        )
    }


    private fun refreshAll(selectCode: Int?) {
        refreshStockCollections(selectCode)
        loadSavedStats()
    }

    private fun loadEntries(selectCode: Int?, autoSelectFirst: Boolean = true) {
        refreshStockCollections(selectCode, autoSelectFirst = autoSelectFirst)
    }

    private fun loadTags() {
        buildStockTagRows()
    }

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }


    private fun loadAccentMode(): AccentMode {
        val raw = prefs.getString(KEY_ACCENT_MODE, AccentMode.AUTO.name)
        return AccentMode.entries.firstOrNull { it.name == raw } ?: AccentMode.AUTO
    }


    private fun loadShowThumbnails(): Boolean {
        return prefs.getBoolean(KEY_SHOW_THUMBNAILS, true)
    }


    private fun loadPureGalleryMode(): Boolean {
        return prefs.getBoolean(KEY_PURE_GALLERY_MODE, true)
    }


    private fun loadGalleryColumns(): Int {
        return prefs.getInt(KEY_GALLERY_COLUMNS, 2).coerceIn(1, 10)
    }


    private fun loadStockDisplayCurrency(): StockDisplayCurrency {
        val raw = prefs.getString(KEY_STOCK_DISPLAY_CURRENCY, StockDisplayCurrency.AUTO.name).orEmpty()
        return StockDisplayCurrency.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: StockDisplayCurrency.AUTO
    }


    private fun loadStockTransactionCurrency(): StockDisplayCurrency {
        val raw = prefs.getString(KEY_STOCK_TRANSACTION_CURRENCY, StockDisplayCurrency.AUTO.name).orEmpty()
        return StockDisplayCurrency.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: StockDisplayCurrency.AUTO
    }


    private fun loadStockTransactionLayoutMode(): StockTransactionLayoutMode {
        val raw = prefs.getString(KEY_STOCK_TRANSACTION_LAYOUT_MODE, StockTransactionLayoutMode.CARDS.name).orEmpty()
        return StockTransactionLayoutMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: StockTransactionLayoutMode.CARDS
    }


    private fun loadStockChartRange(): StockChartRange {
        val raw = prefs.getString(KEY_STOCK_CHART_RANGE, StockChartRange.MONTH.name).orEmpty()
        return StockChartRange.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: StockChartRange.MONTH
    }


    private fun loadStockOverviewPercentMode(): Boolean {
        return prefs.getBoolean(KEY_STOCK_OVERVIEW_PERCENT_MODE, true)
    }


    private fun loadStockTagBreakdownMode(): StockTagBreakdownMode {
        return StockTagBreakdownMode.SECTOR_INDUSTRY
    }






    private fun normalizeStockCollectionName(raw: String?): String? {
        val cleaned = raw
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            .orEmpty()
        if (cleaned.isBlank()) return null
        return when {
            cleaned.equals(STOCK_COLLECTION_PORTFOLIO, ignoreCase = true) -> STOCK_COLLECTION_PORTFOLIO
            cleaned.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) -> STOCK_COLLECTION_WATCHLIST
            cleaned.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) -> STOCK_COLLECTION_FUNDS
            cleaned.equals(STOCK_COLLECTION_CASH, ignoreCase = true) -> STOCK_COLLECTION_CASH
            cleaned.equals("Show All", ignoreCase = true) -> null
            cleaned.equals(STOCK_COLLECTION_SHOW_ALL, ignoreCase = true) -> null
            else -> cleaned
        }
    }


    private fun normalizedHoldingCollectionName(holding: StockHolding): String {
        if (isCashHolding(holding)) return STOCK_COLLECTION_CASH
        return normalizeStockCollectionName(holding.collectionName)
            ?: if (holding.shares > 0.0) STOCK_COLLECTION_PORTFOLIO else STOCK_COLLECTION_WATCHLIST
    }


    private fun stockAvailableCollectionIds(): List<String> {
        val custom = stockCustomCollections.mapNotNull(::normalizeStockCollectionName)
        val fromHoldings = stockHoldings.map(::normalizedHoldingCollectionName)
        return buildList {
            add(STOCK_COLLECTION_SHOW_ALL)
            add(STOCK_COLLECTION_PORTFOLIO)
            add(STOCK_COLLECTION_WATCHLIST)
            add(STOCK_COLLECTION_FUNDS)
            add(STOCK_COLLECTION_CASH)
            addAll(custom)
            addAll(fromHoldings)
        }.distinct()
    }


    private fun defaultStockCollectionCycle(): List<String> {
        return listOf(
            STOCK_COLLECTION_SHOW_ALL,
            STOCK_COLLECTION_PORTFOLIO,
            STOCK_COLLECTION_WATCHLIST,
            STOCK_COLLECTION_FUNDS,
            STOCK_COLLECTION_CASH,
        )
    }


    private fun normalizedStockCollectionCycle(order: List<String>): List<String> {
        val allowed = stockAvailableCollectionIds().toSet()
        val normalized = order.mapNotNull { item ->
            when {
                item.equals(STOCK_COLLECTION_SHOW_ALL, ignoreCase = true) -> STOCK_COLLECTION_SHOW_ALL
                item.equals(STOCK_COLLECTION_PORTFOLIO, ignoreCase = true) -> STOCK_COLLECTION_PORTFOLIO
                item.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) -> STOCK_COLLECTION_WATCHLIST
                item.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) -> STOCK_COLLECTION_FUNDS
                item.equals(STOCK_COLLECTION_CASH, ignoreCase = true) -> STOCK_COLLECTION_CASH
                else -> normalizeStockCollectionName(item)
            }
        }.filter { it in allowed }.distinct()
        return if (normalized.isEmpty()) defaultStockCollectionCycle() else normalized
    }


    private fun loadStockCustomCollections(): List<String> {
        return decodeStringListPref(prefs.getString(KEY_STOCK_CUSTOM_COLLECTIONS, null))
            .mapNotNull(::normalizeStockCollectionName)
            .filterNot(::isBuiltInStockCollection)
            .distinct()
    }


    private fun loadStockCollectionCycleOrder(): List<String> {
        return normalizedStockCollectionCycle(
            decodeStringListPref(prefs.getString(KEY_STOCK_COLLECTION_CYCLE_ORDER, null))
        )
    }


    private fun loadStockActiveCollection(): String {
        val raw = prefs.getString(KEY_STOCK_ACTIVE_COLLECTION, STOCK_COLLECTION_SHOW_ALL).orEmpty()
        return when {
            raw.equals(STOCK_COLLECTION_SHOW_ALL, ignoreCase = true) -> STOCK_COLLECTION_SHOW_ALL
            raw.equals(STOCK_COLLECTION_PORTFOLIO, ignoreCase = true) -> STOCK_COLLECTION_PORTFOLIO
            raw.equals(STOCK_COLLECTION_WATCHLIST, ignoreCase = true) -> STOCK_COLLECTION_WATCHLIST
            raw.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) -> STOCK_COLLECTION_FUNDS
            raw.equals(STOCK_COLLECTION_CASH, ignoreCase = true) -> STOCK_COLLECTION_CASH
            else -> normalizeStockCollectionName(raw) ?: STOCK_COLLECTION_SHOW_ALL
        }
    }


    private fun saveStockCustomCollections() {
        prefs.edit()
            .putString(KEY_STOCK_CUSTOM_COLLECTIONS, encodeStringListPref(stockCustomCollections))
            .apply()
    }


    private fun saveStockCollectionCycleOrder() {
        prefs.edit()
            .putString(KEY_STOCK_COLLECTION_CYCLE_ORDER, encodeStringListPref(stockCollectionCycleOrder))
            .apply()
    }


    private fun saveActiveStockCollection() {
        prefs.edit()
            .putString(KEY_STOCK_ACTIVE_COLLECTION, activeStockCollection)
            .apply()
    }


    private fun loadEntryPinPriorityEnabled(): Boolean {
        return prefs.getBoolean(KEY_ENTRY_PIN_PRIORITY, true)
    }


    private fun defaultDirectionForEntrySortField(field: EntrySortField?): SortDirection {
        return when (field) {
            EntrySortField.TITLE -> SortDirection.ASC
            else -> SortDirection.DESC
        }
    }


    private fun loadDefaultEntrySortField(): EntrySortField? {
        val raw = prefs.getString(KEY_DEFAULT_ENTRY_SORT_FIELD, "NONE").orEmpty()
        if (raw.equals("NONE", ignoreCase = true)) return null
        return EntrySortField.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }


    private fun loadDefaultEntrySortDirection(field: EntrySortField?): SortDirection {
        val fallback = defaultDirectionForEntrySortField(field)
        val raw = prefs.getString(KEY_DEFAULT_ENTRY_SORT_DIRECTION, fallback.name).orEmpty()
        return SortDirection.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }


    private fun defaultDirectionForTagSortField(field: TagSortField): SortDirection {
        return when (field) {
            TagSortField.COUNT -> SortDirection.DESC
            TagSortField.NAME -> SortDirection.ASC
            TagSortField.TYPE -> SortDirection.ASC
        }
    }


    private fun loadDefaultTagSortField(): TagSortField {
        val raw = prefs.getString(KEY_DEFAULT_TAG_SORT_FIELD, TagSortField.COUNT.name).orEmpty()
        return TagSortField.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TagSortField.COUNT
    }


    private fun loadDefaultTagSortDirection(field: TagSortField): SortDirection {
        val fallback = defaultDirectionForTagSortField(field)
        val raw = prefs.getString(KEY_DEFAULT_TAG_SORT_DIRECTION, fallback.name).orEmpty()
        return SortDirection.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }


    private fun loadIncognitoMode(): Boolean {
        return prefs.getBoolean(KEY_INCOGNITO_MODE_ENABLED, false)
    }


    private fun loadAutoBackupTreeUri(): String {
        return prefs.getString(KEY_AUTO_BACKUP_TREE_URI, "").orEmpty()
    }


    private fun loadLastAutoBackupEpochMs(): Long {
        return prefs.getLong(KEY_LAST_AUTO_BACKUP_EPOCH_MS, 0L).coerceAtLeast(0L)
    }


    private fun loadBackupThumbnailArchiveEnabled(): Boolean {
        return prefs.getBoolean(KEY_BACKUP_THUMBNAIL_ARCHIVE_ENABLED, false)
    }


    private fun loadDesktopBridgeEnabled(): Boolean {
        return prefs.getBoolean(KEY_DESKTOP_BRIDGE_ENABLED, false)
    }


    private fun loadDesktopBridgePort(): Int {
        return prefs.getInt(KEY_DESKTOP_BRIDGE_PORT, DESKTOP_BRIDGE_DEFAULT_PORT)
            .coerceIn(1024, 65535)
    }


    private fun loadAppLockEnabled(): Boolean {
        return prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
    }


    private fun loadAppLockBiometricEnabled(): Boolean {
        return prefs.getBoolean(KEY_APP_LOCK_BIOMETRIC_ENABLED, true)
    }


    private fun loadAppLockPinHash(): String {
        return prefs.getString(KEY_APP_LOCK_PIN_HASH, "").orEmpty()
    }


    private fun loadAppLockPinSalt(): String {
        return prefs.getString(KEY_APP_LOCK_PIN_SALT, "").orEmpty()
    }


    private fun loadAppLockGraceUntilMs(): Long {
        return prefs.getLong(KEY_APP_LOCK_GRACE_UNTIL, 0L)
    }


    private fun setAppLockGraceUntil(untilMs: Long) {
        appLockGraceUntilMs = untilMs.coerceAtLeast(0L)
        prefs.edit().putLong(KEY_APP_LOCK_GRACE_UNTIL, appLockGraceUntilMs).apply()
    }




    private fun isAppLockConfigured(): Boolean {
        return appLockPinHash.isNotBlank() && appLockPinSalt.isNotBlank()
    }




    private fun loadSavedStats() {
        val sectors = stockSnapshots.values.mapNotNull { it.sector?.trim()?.takeIf { name -> name.isNotBlank() } }.distinct().size
        val industries = stockSnapshots.values.mapNotNull { it.industry?.trim()?.takeIf { name -> name.isNotBlank() } }.distinct().size
        val portfolioCount = stockHoldings.count { it.shares > 0.0 }
        savedStats = SavedStats(
            entries = stockHoldings.size,
            artists = sectors,
            groups = industries,
            readEntries = portfolioCount
        )
    }

    private fun resolveOrCreateProceduralBackupUri(treeUri: Uri): Uri {
        return resolveOrCreateProceduralBackupFileUri(
            treeUri = treeUri,
            displayName = PROCEDURAL_BACKUP_FILENAME,
            mimeType = "text/plain"
        )
    }


    private fun findExistingProceduralBackupFileUri(treeUri: Uri, displayName: String): Uri? {
        val resolver = getApplication<Application>().contentResolver
        val backupRootUri = resolveOrCreateBackupContainerUri(
            context = getApplication<Application>().applicationContext,
            treeUri = treeUri
        )
        val backupDocId = DocumentsContract.getDocumentId(backupRootUri)
        if (backupDocId.isBlank()) {
            throw IOException("Invalid backup folder URI.")
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, backupDocId)
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idIdx >= 0 && nameIdx >= 0) {
                while (cursor.moveToNext()) {
                    val foundName = cursor.getString(nameIdx).orEmpty()
                    if (foundName == displayName) {
                        val docId = cursor.getString(idIdx).orEmpty()
                        if (docId.isNotBlank()) {
                            return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        }
                    }
                }
            }
        }
        return null
    }


    private fun resolveOrCreateProceduralBackupFileUri(
        treeUri: Uri,
        displayName: String,
        mimeType: String
    ): Uri {
        findExistingProceduralBackupFileUri(treeUri, displayName)?.let { return it }
        val resolver = getApplication<Application>().contentResolver
        val backupRootUri = resolveOrCreateBackupContainerUri(
            context = getApplication<Application>().applicationContext,
            treeUri = treeUri
        )
        return DocumentsContract.createDocument(
            resolver,
            backupRootUri,
            mimeType,
            displayName
        ) ?: throw IOException("Could not create $displayName in backup folder.")
    }


    private fun readTextFromUri(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Could not open selected file.")

        if (rawBytes.size >= 3 &&
            rawBytes[0] == 0xEF.toByte() &&
            rawBytes[1] == 0xBB.toByte() &&
            rawBytes[2] == 0xBF.toByte()
        ) {
            return rawBytes.copyOfRange(3, rawBytes.size).toString(Charsets.UTF_8)
        }

        val utf8 = decodeStrict(rawBytes, Charsets.UTF_8)
        if (utf8 != null) return utf8

        val cp1252 = decodeStrict(rawBytes, Charset.forName("windows-1252"))
        if (cp1252 != null) return cp1252

        val latin1 = decodeStrict(rawBytes, Charsets.ISO_8859_1)
        if (latin1 != null) return latin1

        return rawBytes.toString(Charsets.UTF_8)
    }


    private fun writeTextToUri(uri: Uri, text: String) {
        val resolver = getApplication<Application>().contentResolver
        val out = resolver.openOutputStream(uri, "wt")
            ?: resolver.openOutputStream(uri, "w")
            ?: throw IOException("Could not open destination file.")
        out.use {
            it.write(text.toByteArray(Charsets.UTF_8))
            it.flush()
        }
    }

    override fun onCleared() {
        super.onCleared()
        desktopBridgeServer.stop()
    }
}
