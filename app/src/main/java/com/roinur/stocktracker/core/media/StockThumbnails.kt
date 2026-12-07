package com.roinur.stocktracker.core.media

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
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


internal object ThumbnailBitmapCache {
    private val maxItems = run {
        val maxMemMb = (Runtime.getRuntime().maxMemory() / (1024 * 1024)).toInt()
        when {
            maxMemMb >= 512 -> 320
            maxMemMb >= 384 -> 280
            maxMemMb >= 256 -> 240
            else -> 180
        }
    }
    private val map = object : LinkedHashMap<String, ImageBitmap>(maxItems, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
            return size > maxItems
        }
    }

    @Synchronized
    fun get(url: String): ImageBitmap? = map[url]

    @Synchronized
    fun put(url: String, bitmap: ImageBitmap) {
        if (url.isBlank()) return
        map[url] = bitmap
    }

    @Synchronized
    fun clear() {
        map.clear()
    }
}

internal fun stockWidgetCachedLogo(context: Context, url: String): Bitmap? {
    val effectiveUrl = appStockLogoUrl(url)
    return (bundledAlphabetWordmark(context, effectiveUrl) ?: ThumbnailBitmapCache.get(effectiveUrl)?.asAndroidBitmap())?.let {
        val scale = minOf(1f, 80f / max(it.width, it.height))
        Bitmap.createScaledBitmap(it, max(1, (it.width * scale).roundToInt()),
            max(1, (it.height * scale).roundToInt()), true)
    }
}


internal val thumbnailHttpClient: OkHttpClient by lazy {
    val requestDispatcher = okhttp3.Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 12
    }
    OkHttpClient.Builder()
        .dispatcher(requestDispatcher)
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()
}


@Composable
internal fun ThumbnailImage(
    thumbnailUrl: String,
    backupCode: Int? = null,
    contentDescription: String,
    obscure: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
    fallback: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val displayUrl = remember(thumbnailUrl) { appStockLogoUrl(thumbnailUrl) }
    val hasOriginalWordmark = displayUrl != thumbnailUrl
    val resolvedContentScale = remember(thumbnailUrl, contentScale) {
        if (contentScale == ContentScale.Crop && isStockLogoThumbnailUrl(thumbnailUrl)) {
            ContentScale.Fit
        } else {
            contentScale
        }
    }
    val initialBitmap = remember(displayUrl) {
        if (displayUrl.isBlank()) null else ThumbnailBitmapCache.get(displayUrl)
    }
    var loadedBitmap by remember(thumbnailUrl, backupCode) { mutableStateOf(initialBitmap) }
    var loadDone by remember(thumbnailUrl, backupCode) {
        mutableStateOf(initialBitmap != null || thumbnailUrl.isBlank())
    }
    if (loadedBitmap == null && !loadDone) {
        LaunchedEffect(thumbnailUrl, backupCode) {
            val cached = ThumbnailBitmapCache.get(displayUrl)
            if (cached != null) {
                loadedBitmap = cached
                loadDone = true
                return@LaunchedEffect
            }
            val fetched = withContext(Dispatchers.IO) {
                bundledAlphabetWordmark(context, displayUrl)?.asImageBitmap() ?: fetchThumbnailBitmap(
                    context = context.applicationContext,
                    url = displayUrl,
                    backupCode = if (hasOriginalWordmark) null else backupCode
                )
            }
            if (fetched != null) {
                ThumbnailBitmapCache.put(displayUrl, fetched)
            }
            loadedBitmap = fetched ?: if (hasOriginalWordmark) withContext(Dispatchers.IO) {
                ThumbnailBitmapCache.get(thumbnailUrl)
                    ?: fetchThumbnailBitmap(context.applicationContext, thumbnailUrl, backupCode)
            } else null
            loadDone = true
        }
    }
    val isLogo = isStockLogoThumbnailUrl(thumbnailUrl)
    val cleanLogoMatte = isLogo && !hasOriginalWordmark
    var appLogo by remember(loadedBitmap, isLogo) { mutableStateOf<ImageBitmap?>(null) }
    if (loadedBitmap != null && cleanLogoMatte) {
        LaunchedEffect(loadedBitmap) {
            val source = loadedBitmap ?: return@LaunchedEffect
            appLogo = withContext(Dispatchers.Default) {
                runCatching { stockLogoForApp(source.asAndroidBitmap()).asImageBitmap() }.getOrDefault(source)
            }
        }
    }
    val thumbnailState = (if (cleanLogoMatte) appLogo else loadedBitmap) to
        (loadDone && (!cleanLogoMatte || loadedBitmap == null || appLogo != null))
    val backdrop = MaterialTheme.colorScheme.surfaceVariant
    val logoBackdrop = remember(thumbnailState.first, thumbnailUrl, backdrop, obscure) {
        val bitmap = thumbnailState.first
        if (bitmap == null || obscure || !isStockLogoThumbnailUrl(thumbnailUrl)) backdrop
        else runCatching { stockLogoBackdrop(bitmap.asAndroidBitmap(), backdrop) }.getOrDefault(backdrop)
    }

    val boxModifier = modifier
        .clip(MaterialTheme.shapes.small)
        .background(logoBackdrop)
        .privacyObfuscate(
            enabled = obscure,
            overlayColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = INCOGNITO_OVERLAY_ALPHA)
        )
        .let { base ->
            if (onClick != null) {
                base.clickable(onClick = onClick)
            } else {
                base
            }
        }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center
    ) {
        val imageBitmap = thumbnailState.first
        val loadFinished = thumbnailState.second
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = resolvedContentScale,
                filterQuality = if (isStockLogoThumbnailUrl(thumbnailUrl)) FilterQuality.Medium else FilterQuality.High
            )
        } else if (!loadFinished) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 1.75.dp
            )
        } else if (fallback != null) {
            fallback()
        } else {
            Text(
                text = "No preview",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


@Composable
internal fun ThumbnailPreviewDialog(
    thumbnailUrl: String,
    contentDescription: String,
    obscure: Boolean,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.86f)
        .coerceIn(260.dp, 860.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThumbnailImage(
                        thumbnailUrl = thumbnailUrl,
                        contentDescription = contentDescription,
                        obscure = obscure,
                        onClick = onOpenInBrowser,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = maxHeight)
                    )
                }
            }
        }
    }
}

internal fun buildThumbnailCandidateUrls(url: String): List<String> {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return emptyList()
    val pattern = Regex("(?i)^(https?://[^/]+/galleries/\\d+/cover)\\.([a-z0-9]+)(\\?.*)?$")
    val match = pattern.matchEntire(trimmed) ?: return listOf(trimmed)
    val base = match.groupValues.getOrNull(1).orEmpty()
    val ext = match.groupValues.getOrNull(2).orEmpty().lowercase(Locale.US)
    val suffix = match.groupValues.getOrNull(3).orEmpty()
    val extOrder = buildList {
        if (ext.isNotBlank()) add(ext)
        addAll(listOf("jpg", "jpeg", "png", "webp", "gif"))
    }.distinct()
    return extOrder.map { "$base.$it$suffix" }
}

internal fun fetchThumbnailBitmapRawOnce(url: String): Bitmap? {
    val requestBuilder = Request.Builder()
        .url(url)
        .header(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
        )
        .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
    thumbnailRefererForUrl(url)?.let { referer ->
        requestBuilder.header("Referer", referer)
    }
    val request = requestBuilder.build()

    return thumbnailHttpClient.newCall(request).execute().use { rsp ->
        if (!rsp.isSuccessful) return null
        val bytes = rsp.body?.bytes() ?: return null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = if (isStockLogoThumbnailUrl(url)) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { bitmap ->
            prepareThumbnailBitmap(url, bitmap)
        }
    }
}

private fun thumbnailRefererForUrl(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return null
    val lower = trimmed.lowercase(Locale.US)
    return when {
        "cdn.tickerlogos.com/" in lower -> "https://www.allinvestview.com/tools/ticker-logos/"
        "/galleries/" in lower -> null
        else -> null
    }
}

internal fun isStockLogoThumbnailUrl(url: String): Boolean {
    val lower = url.trim().lowercase(Locale.US)
    if (lower.isBlank()) return false
    return "cdn.tickerlogos.com/" in lower ||
        "companieslogo.com/img/orig/" in lower ||
        "lansforsakringar.se/" in lower ||
        "google.com/s2/favicons" in lower
}

internal fun fetchThumbnailBitmapRaw(url: String): Bitmap? {
    if (url.isBlank()) return null
    val candidates = buildThumbnailCandidateUrls(url)
    if (candidates.isEmpty()) return null
    candidates.forEach { candidateUrl ->
        repeat(2) { attempt ->
            val fetched = runCatching { fetchThumbnailBitmapRawOnce(candidateUrl) }.getOrNull()
            if (fetched != null) {
                return fetched
            }
            if (attempt == 0) {
                Thread.sleep(65)
            }
        }
    }
    return null
}

private fun fetchThumbnailBitmapRawFromContentUri(context: Context, rawUrl: String): Bitmap? {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return null
    return context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return@use null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmap ->
            prepareThumbnailBitmap(rawUrl, bitmap)
        }
    }
}

internal fun fetchThumbnailBitmapRawForBackup(context: Context, url: String): Bitmap? {
    if (url.startsWith("file://", ignoreCase = true)) {
        val file = stockBackupImageFile(context, Uri.parse(url)) ?: return null
        return decodeFromStockBackupImage(file.path)
    }
    return if (url.startsWith("content://", ignoreCase = true)) {
        fetchThumbnailBitmapRawFromContentUri(context, url)
    } else {
        fetchThumbnailBitmapRaw(url)
    }
}

private fun decodeFromStockBackupImage(path: String): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    val longest = maxOf(options.outWidth, options.outHeight)
    while (longest / options.inSampleSize > 1024) {
        options.inSampleSize *= 2
    }
    return BitmapFactory.decodeFile(path, options)
}

internal fun fetchThumbnailBitmapFromContentUri(context: Context, rawUrl: String): ImageBitmap? {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return null
    return context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return@use null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
        prepareThumbnailBitmap(rawUrl, bitmap).asImageBitmap()
    }
}

internal fun fetchThumbnailBitmapOnce(url: String): ImageBitmap? {
    val bitmap = fetchThumbnailBitmapRawOnce(url) ?: return null
    return bitmap.asImageBitmap()
}


internal fun fetchThumbnailBitmap(context: Context, url: String, backupCode: Int? = null): ImageBitmap? {
    if (url.isBlank()) return null
    if (url.startsWith("file://", ignoreCase = true)) {
        val file = stockBackupImageFile(context, Uri.parse(url)) ?: return null
        return decodeFromStockBackupImage(file.path)?.let { prepareThumbnailBitmap(url, it).asImageBitmap() }
    }
    if (url.startsWith("content://", ignoreCase = true)) {
        return fetchThumbnailBitmapFromContentUri(context, url)
    }
    if (backupCode != null && backupCode > 0) {
        readBackupThumbnailBitmapForCode(context, backupCode)?.let { bitmap ->
            return bitmap.asImageBitmap()
        }
    }
    val candidates = buildThumbnailCandidateUrls(url)
    if (candidates.isEmpty()) return null

    candidates.forEach { candidateUrl ->
        repeat(2) { attempt ->
            val fetched = runCatching { fetchThumbnailBitmapOnce(candidateUrl) }.getOrNull()
            if (fetched != null) {
                return fetched
            }
            if (attempt == 0) {
                Thread.sleep(65)
            }
        }
    }
    return null
}

internal fun prepareThumbnailBitmap(url: String, bitmap: Bitmap): Bitmap {
    if (!isStockLogoThumbnailUrl(url)) {
        return bitmap
    }
    val sourceWidth = bitmap.width.coerceAtLeast(1)
    val sourceHeight = bitmap.height.coerceAtLeast(1)
    val targetWidth = max(sourceWidth * 2, 320)
    val targetHeight = max(sourceHeight * 2, 180)
    val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(output)
    val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.TRANSPARENT
    }
    canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), backgroundPaint)
    val paddingX = targetWidth * 0.12f
    val paddingY = targetHeight * 0.18f
    val usableWidth = (targetWidth - (paddingX * 2f)).coerceAtLeast(1f)
    val usableHeight = (targetHeight - (paddingY * 2f)).coerceAtLeast(1f)
    val sourceRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
    val targetRatio = usableWidth / usableHeight
    val drawWidth: Float
    val drawHeight: Float
    if (sourceRatio >= targetRatio) {
        drawWidth = usableWidth
        drawHeight = usableWidth / sourceRatio
    } else {
        drawHeight = usableHeight
        drawWidth = usableHeight * sourceRatio
    }
    val left = (targetWidth - drawWidth) / 2f
    val top = (targetHeight - drawHeight) / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawWidth, top + drawHeight), paint)
    return output
}


internal fun Modifier.privacyObfuscate(
    enabled: Boolean,
    overlayColor: Color,
    blurRadius: Dp = 7.dp,
    expandHorizontal: Dp = 2.dp,
    expandVertical: Dp = 1.dp,
    cornerRadius: Dp = 12.dp
): Modifier {
    if (!enabled) return this
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .padding(horizontal = expandHorizontal, vertical = expandVertical)
        .clip(shape)
        .blur(blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
        .drawWithContent {
            drawContent()
            val radius = cornerRadius.toPx()
            drawRoundRect(
                color = overlayColor,
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRoundRect(
                color = overlayColor.copy(alpha = (overlayColor.alpha + 0.16f).coerceAtMost(1f)),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        .clip(shape)
}

