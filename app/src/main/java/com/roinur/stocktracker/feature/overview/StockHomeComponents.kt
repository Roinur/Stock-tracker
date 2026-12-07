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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.yield
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import java.util.Locale

internal enum class StockNavIcon(val svg: String) {
    Overview("M3,3h8v8H3zM13,3h8v5h-8zM13,10h8v11h-8zM3,13h8v8H3z"),
    Holdings("M20,6h-4V4c0,-1.11 -0.89,-2 -2,-2h-4c-1.11,0 -2,0.89 -2,2v2H4c-1.11,0 -1.99,0.89 -1.99,2L2,19c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM14,6h-4V4h4v2z"),
    Activity("M13,3a9,9 0,1 1,-8.4 12.2l1.9,-.7A7,7 0,1 0,7 7H10v2H3V2h2v3.8A9,9 0,0 1,13 3zM12,7h2v5.2l3.5,2.1l-1,1.7L12,13z"),
    Add("M11,4h2v7h7v2h-7v7h-2v-7H4v-2h7z"),
    Search("M10,2a8,8 0,1 0,5 14.2L20.8,22L22,20.8l-5.8,-5.8A8,8 0,0 0,10 2zM10,4a6,6 0,1 1,0 12a6,6 0,0 1,0 -12z"),
    Filter("M4,5h16v2l-6,6v6l-4,-2v-4L4,7z"),
    Sort("M3,18h6v-2H3v2zM3,6v2h18V6H3zm0,7h12v-2H3v2z"),
    Grid("M3,3h8v8H3V3zm10,0h8v8h-8V3zM3,13h8v8H3v-8zm10,0h8v8h-8v-8z"),
    ListLayout("M4,6h16v2H4V6zm0,5h16v2H4v-2zm0,5h16v2H4v-2z"),
    Refresh("M17.65,6.35A7.95,7.95 0,0 0,12 4a8,8 0,1 0,7.73 10h-2.08A6,6 0,1 1,12 6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z"),
    Close("M6,4.6L12,10.6l6,-6L19.4,6l-6,6l6,6L18,19.4l-6,-6l-6,6L4.6,18l6,-6l-6,-6z"),
    Back("M20,11H7.8l5.6,-5.6L12,4l-8,8l8,8l1.4,-1.4L7.8,13H20z"),
    Donut("M11,2.05V6.09A6,6 0,1 0,17.91 13h4.04A10,10 0,1 1,11 2.05zM13,2.05A10,10 0,0 1,21.95 11h-4.04A6,6 0,0 0,13 6.09V2.05z"),
    Cash("M2,6h20v12H2V6zm2,2v8h16V8H4zm8,1.5A2.5,2.5 0,1 1,9.5 12A2.5,2.5 0,0 1,12 9.5z"),
    Batch("M4,4h16v2H4V4zm0,5h16v2H4V9zm0,5h10v2H4v-2zm13,0h2v3h3v2h-3v3h-2v-3h-3v-2h3v-3z"),
    Chevron("M9,5l7,7l-7,7l-1.4,-1.4L13.2,12L7.6,6.4z"),
    Pulse("M3,13h4l2.5,-7l4,12l2.5,-5h5v2h-3.8l-3.8,7.6L9.5,11.4L8.2,15H3z"),
    Clock("M12,2a10,10 0,1 0,0 20a10,10 0,0 0,0 -20zM12,4a8,8 0,1 1,0 16a8,8 0,0 1,0 -16zM11,6h2v6l4,2l-1,1.7L11,13z"),
    Edit("M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04a1.0,1.0 0,0 0,0,-1.41l-2.34,-2.34a1.0,1.0 0,0 0,-1.41,0l-1.83,1.83l3.75,3.75l1.83,-1.83z"),
    Check("M9,16.17L4.83,12l-1.42,1.41L9,19L21,7l-1.41,-1.41z"),
    ArrowUp("M7.41,15.41L12,10.83l4.59,4.58L18,14l-6,-6l-6,6z"),
    ArrowDown("M7.41,8.59L12,13.17l4.59,-4.58L18,10l-6,6l-6,-6z"),
    Compare("M9.01,14H2v2h7.01v3L13,15l-3.99,-4v3zM14.99,13v-3H22V8h-7.01V5L11,9l3.99,4z"),
    Sun("M12,7a5,5 0,1 1,0 10a5,5 0,1 1,0 -10zM11,1h2v4h-2zM11,19h2v4h-2zM1,11h4v2H1zM19,11h4v2h-4zM5,3.6l2.8,2.8l-1.4,1.4L3.6,5zM17.6,16.2l2.8,2.8l-1.4,1.4l-2.8,-2.8zM19,3.6l1.4,1.4l-2.8,2.8l-1.4,-1.4zM6.4,16.2l1.4,1.4L5,20.4L3.6,19z"),
    Moon("M10.7,2.2a10,10 0,1 0,11.1 11.1A8.5,8.5 0,0 1,10.7 2.2z"),
    Settings("M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z"),
    OpenInNew("M19,19H5V5h7V3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2v7zM14,3v2h3.59l-9.83,9.83l1.41,1.41L19,6.41V10h2V3h-7z"),
    ChevronLeft("M15.41,7.41L14,6l-6,6l6,6l1.41,-1.41L10.83,12z"),
    ChevronRight("M10,6L8.59,7.41L13.17,12l-4.58,4.59L10,18l6,-6z")
}

internal val STOCK_OVERLAY_PALETTE: List<Color> = listOf(
    Color(0xFF3B82F6), // Sky blue
    Color(0xFFF59E0B), // Amber
    Color(0xFFA855F7), // Violet
    Color(0xFF06B6D4), // Cyan
    Color(0xFFEC4899), // Pink
)

internal enum class StockHoldingReturnPeriod(
    val label: String,
    val shortLabel: String,
    val chartRange: StockChartRange?,
) {
    TOTAL("Total return", "Total", null),
    DAY("1 Day", "1D", StockChartRange.DAY),
    WEEK("1 Week", "1W", StockChartRange.WEEK),
    MONTH("1 Month", "1M", StockChartRange.MONTH),
    YEAR("1 Year", "1Y", StockChartRange.YEAR),
    ALL("All history", "All", StockChartRange.ALL);

    @Composable
    fun localizedLabel(): String = when (this) {
        TOTAL -> stockText("Total return", "Total avkastning")
        DAY -> stockText("1 Day", "1 dag")
        WEEK -> stockText("1 Week", "1 vecka")
        MONTH -> stockText("1 Month", "1 månad")
        YEAR -> stockText("1 Year", "1 år")
        ALL -> stockText("All history", "All historik")
    }

    @Composable
    fun localizedShortLabel(): String = when (this) {
        TOTAL -> stockText("Total", "Totalt")
        DAY -> stockText("1D", "1D")
        WEEK -> stockText("1W", "1V")
        MONTH -> stockText("1M", "1M")
        YEAR -> stockText("1Y", "1Å")
        ALL -> stockText("All", "Alla")
    }
}

private val stockVectors: Map<StockNavIcon, ImageVector> = StockNavIcon.entries.associateWith { icon ->
    ImageVector.Builder(icon.name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(icon.svg).toNodes(), fill = SolidColor(Color.Black))
        .build()
}

@Composable
internal fun StockGlyph(
    icon: StockNavIcon,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    description: String? = null,
    tint: Color = LocalContentColor.current
) {
    Icon(
        imageVector = stockVectors.getValue(icon),
        contentDescription = description,
        modifier = modifier.size(size),
        tint = tint
    )
}

/**
 * Floating pill navigation bar copied from Book Tracker & Tracker Hub's polished segmented bar
 * (HubBottomBar / BookBottomBar) adapted cleanly for Stock Tracker's 3 primary tabs.
 */
@Composable
internal fun StockBottomBar(
    selected: StockHomeTab,
    pagePosition: () -> Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onSelected: (StockHomeTab) -> Unit
) {
    val tabCount = StockHomeTab.entries.size
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(62.dp)
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth(0.84f)
                .height(46.dp)
                .pointerInput(Unit) {
                    val velocity = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            velocity.resetTracking()
                            onDragStart()
                        },
                        onDragCancel = { onDragEnd(0f) },
                        onDragEnd = { onDragEnd(velocity.calculateVelocity().x / density) },
                        onHorizontalDrag = { change, amount ->
                            velocity.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            onDrag(amount)
                        }
                    )
                }
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .padding(3.dp)
        ) {
            val segmentWidth = maxWidth / tabCount
            Box(
                Modifier
                    .graphicsLayer {
                        val clamped = pagePosition().coerceIn(0f, (tabCount - 1).toFloat())
                        translationX = segmentWidth.toPx() * clamped
                    }
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(21.dp))
            )
            Row(Modifier.fillMaxSize()) {
                StockHomeTab.entries.forEach { tab ->
                    val tabLabel = tab.localizedLabel()
                    val active = selected == tab
                    val contentTint by animateColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "bottom-bar-tint-${tab.name}"
                    )
                    Surface(
                        onClick = { onSelected(tab) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(21.dp),
                        color = Color.Transparent
                    ) {
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            StockGlyph(
                                icon = tab.icon,
                                size = 19.dp,
                                description = tabLabel,
                                tint = contentTint
                            )
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = contentTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pullRefreshState = rememberPullToRefreshState()
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentIsRefreshing by rememberUpdatedState(isRefreshing)
    var programmaticStart by remember { mutableStateOf(false) }
    LaunchedEffect(pullRefreshState.isRefreshing) {
        if (pullRefreshState.isRefreshing) {
            if (programmaticStart) {
                programmaticStart = false
                return@LaunchedEffect
            }
            if (!currentIsRefreshing) {
                currentOnRefresh()
                yield()
                if (!currentIsRefreshing && pullRefreshState.isRefreshing) {
                    pullRefreshState.endRefresh()
                }
            }
        }
    }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            if (!pullRefreshState.isRefreshing) {
                programmaticStart = true
                pullRefreshState.startRefresh()
            }
        } else {
            programmaticStart = false
            if (pullRefreshState.isRefreshing) {
                pullRefreshState.endRefresh()
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(pullRefreshState.nestedScrollConnection)
    ) {
        content()
        if (pullRefreshState.progress > 0f || pullRefreshState.isRefreshing) {
            PullToRefreshContainer(
                state = pullRefreshState,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
internal fun StockHomeSection(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
internal fun StockHomeRule() {
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun StockMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

enum class StockHoldingsSection {
    ACTIVE_POSITIONS,
    CLOSED_POSITIONS,
    ALLOCATION;

    fun localizedLabel(locale: Locale): String = when (this) {
        ACTIVE_POSITIONS -> locale.stockText("Active positions", "Aktiva positioner")
        CLOSED_POSITIONS -> locale.stockText("Closed positions", "Avslutade positioner")
        ALLOCATION -> locale.stockText("Allocation", "Fördelning")
    }
}

internal fun defaultStockHoldingsSectionOrder(): List<StockHoldingsSection> = listOf(
    StockHoldingsSection.ACTIVE_POSITIONS,
    StockHoldingsSection.CLOSED_POSITIONS,
    StockHoldingsSection.ALLOCATION,
)

internal fun encodeStockHoldingsSectionOrder(sections: List<StockHoldingsSection>): String {
    val normalized = sections.distinct()
    return if (normalized.isEmpty()) "NONE" else normalized.joinToString(",") { it.name }
}

internal fun decodeStockHoldingsSectionOrder(raw: String?): List<StockHoldingsSection> {
    if (raw == null) return defaultStockHoldingsSectionOrder()
    val trimmed = raw.trim()
    if (trimmed.equals("NONE", ignoreCase = true)) return emptyList()
    if (trimmed.isEmpty()) return defaultStockHoldingsSectionOrder()
    val parsed = trimmed.split(",")
        .mapNotNull { token -> StockHoldingsSection.entries.firstOrNull { it.name == token.trim() } }
        .distinct()
    return if (parsed.isEmpty()) defaultStockHoldingsSectionOrder() else parsed
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StockHomeChoice(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: StockNavIcon? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    if (onLongClick != null) {
        val haptic = LocalHapticFeedback.current
        val containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
        val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        Surface(
            modifier = modifier
                .clip(StockShapes.Pill)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    },
                ),
            shape = StockShapes.Pill,
            color = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    StockGlyph(icon = leadingIcon, size = 15.dp, tint = contentColor)
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
        return
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = StockShapes.Pill,
        border = null,
        leadingIcon = leadingIcon?.let { icon ->
            { StockGlyph(icon = icon, size = 15.dp) }
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        label = {
            Text(text, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
        }
    )
}

@Composable
internal fun StockHoldingsSectionsDialog(
    enabledSections: List<StockHoldingsSection>,
    onReorder: (List<StockHoldingsSection>) -> Unit,
    onRemove: (StockHoldingsSection) -> Unit,
    onAdd: (StockHoldingsSection) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = LocalStockLocale.current
    val shownDesc = stockText("Shown in this order", "Visas i denna ordning")
    val hiddenDesc = stockText("Hidden from Holdings", "Dold under Innehav")
    StockDialogShell(
        title = stockText("Holdings layout", "Sektioner under Innehav"),
        subtitle = stockText(
            "Drag to reorder sections. Tap - to hide a section or + to show it again.",
            "Dra för att ändra ordning. Tryck på - för att gömma en sektion eller + för att visa den igen."
        ),
        onDismiss = onDismiss,
        maxHeight = 560.dp,
        footer = {
            StockInlineTextButton(
                text = stockText("Reset to default", "Återställ standard"),
                onClick = onReset,
            )
            StockPrimaryButton(
                text = stockText("Done", "Klar"),
                onClick = onDismiss,
            )
        }
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReorderableToggleListEditor(
                enabledItems = enabledSections,
                allItems = StockHoldingsSection.entries,
                itemKey = { it.name },
                itemLabel = { it.localizedLabel(locale) },
                enabledDescription = { _, index -> "#${index + 1} · $shownDesc" },
                disabledDescription = { hiddenDesc },
                enabledTitle = stockText("Visible sections", "Synliga sektioner"),
                disabledTitle = stockText("Hidden sections", "Dolda sektioner"),
                minEnabledCount = 0,
                onReorder = onReorder,
                onRemove = onRemove,
                onAdd = onAdd,
            )
        }
    }
}

@Composable
internal fun StockCollectionChipRow(
    collections: List<String>,
    activeCollection: String,
    labelFor: (String) -> String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(collections, key = { it }) { collectionId ->
            StockHomeChoice(stockCollectionLabel(labelFor(collectionId)), collectionId == activeCollection) { onSelect(collectionId) }
        }
    }
}

@Composable
internal fun StockHeroPortfolioCard(
    collectionLabel: String,
    valuation: StockPortfolioValuation,
    displayCurrencyLabel: String,
    activeHistoryPoints: List<StockHistoricalPoint>,
    periodGainMoney: Double?,
    historyLoading: Boolean = false,
    chartRange: StockChartRange,
    percentMode: Boolean = true,
    onTogglePercentMode: () -> Unit = {},
    incognitoModeEnabled: Boolean,
    onSelectChartRange: (StockChartRange) -> Unit,
    onChooseCurrency: () -> Unit,
    historyWindowLabel: String? = null,
    onPreviousWindow: (() -> Unit)? = null,
    onNextWindow: (() -> Unit)? = null,
    overlays: List<StockChartOverlaySeries> = emptyList(),
    onRemoveOverlay: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summaryCurrency = valuation.targetCurrency
    val portfolioRangePct = remember(activeHistoryPoints) { stockHistoryPercentChange(activeHistoryPoints) }
    val unrealizedPct = if (valuation.totalCostBasis > 0.0) {
        (valuation.totalUnrealizedPnL / valuation.totalCostBasis) * 100.0
    } else {
        null
    }
    val usePeriodMetrics = chartRange != StockChartRange.ALL && portfolioRangePct != null && periodGainMoney != null
    val displayedDelta = if (usePeriodMetrics) periodGainMoney!! else valuation.totalUnrealizedPnL
    val displayedPct = if (usePeriodMetrics) portfolioRangePct else unrealizedPct
    val displayedLabel = historyWindowLabel ?: if (usePeriodMetrics) chartRange.localizedLabel() else stockText("Unrealized P/L", "Orealiserat resultat")
    val trendTint = when {
        (displayedPct ?: displayedDelta) > 0.0 -> READ_STATE_COLOR
        (displayedPct ?: displayedDelta) < 0.0 -> UNREAD_STATE_COLOR
        else -> MaterialTheme.colorScheme.primary
    }
    val currencyLabel = summaryCurrency ?: displayCurrencyLabel
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 45.dp), contentAlignment = Alignment.Center) {
                val side = minOf(68.dp, maxWidth * 0.21f)
                if (!incognitoModeEnabled) {
                    val percentToggleDescription = if (percentMode) {
                        stockText("Percent return chart active. Tap for total value chart.", "Procentgraf aktiv. Tryck för totalvärdesgraf.")
                    } else {
                        stockText("Total value chart active. Tap for percent return chart.", "Totalvärdesgraf aktiv. Tryck för procentgraf.")
                    }
                    val toggleContainer by animateColorAsState(
                        targetValue = if (percentMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "overview-percent-toggle-bg"
                    )
                    val toggleContent by animateColorAsState(
                        targetValue = if (percentMode) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "overview-percent-toggle-fg"
                    )
                    Surface(
                        onClick = onTogglePercentMode,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .semantics {
                                contentDescription = percentToggleDescription
                                role = Role.Switch
                                toggleableState = ToggleableState(percentMode)
                            },
                        shape = RoundedCornerShape(999.dp),
                        color = toggleContainer
                    ) {
                        Text(
                            text = "%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = toggleContent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(min = 38.dp)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                val amount = if (incognitoModeEnabled) "••••••" else formatStockMoney(valuation.totalValue, summaryCurrency)
                val amountStyle = LocalTextStyle.current.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val amountWidthPx = (constraints.maxWidth - 2 * with(density) { side.roundToPx() }).coerceAtLeast(0)
                val fittedSize = remember(measurer, amount, amountStyle, amountWidthPx, density) {
                    val text = AnnotatedString(amount)
                    fittedOverviewAmountSize(amountWidthPx) { size ->
                        measurer.measure(text, style = amountStyle.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width
                    }
                }
                Text(
                    text = amount,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = side),
                    style = amountStyle.copy(fontSize = fittedSize.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
                Surface(
                    onClick = onChooseCurrency,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                ) {
                    Text(
                        text = currencyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            AnimatedContent(
                targetState = Triple(displayedDelta, displayedPct, displayedLabel),
                transitionSpec = {
                    fadeIn(tween(150, easing = FastOutSlowInEasing))
                        .togetherWith(fadeOut(tween(80, easing = FastOutLinearInEasing)))
                },
                label = "overview-hero-pnl"
            ) { (deltaVal, pctVal, labelText) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    val pnlColor = if ((pctVal ?: deltaVal) >= 0.0) READ_STATE_COLOR else UNREAD_STATE_COLOR
                    val pnlText = if (incognitoModeEnabled) {
                        "••••"
                    } else {
                        val amount = formatStockSignedMoney(deltaVal, summaryCurrency)
                        val pctSuffix = pctVal?.let { " (${formatStockPercentValue(it)})" }.orEmpty()
                        "$amount$pctSuffix"
                    }
                    Text(
                        text = pnlText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (incognitoModeEnabled) MaterialTheme.colorScheme.onSurface else pnlColor
                    )
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (valuation.unconvertedCurrencies.isNotEmpty()) {
                val missingCur = valuation.unconvertedCurrencies.joinToString(", ")
                Text(
                    text = stockText(
                        "FX rate unavailable for $missingCur (excluded from totals)",
                        "Växelkurs saknas för $missingCur (exkluderas från totalen)"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        if ((historyLoading || activeHistoryPoints.isNotEmpty()) && !incognitoModeEnabled) {
            if (overlays.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "overlay-portfolio-pill") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(trendTint.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(trendTint)
                            )
                            Text(
                                text = "$collectionLabel ${formatStockPercentValue(portfolioRangePct)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    items(overlays, key = { "overlay_${it.id}" }) { overlay ->
                        val overlayPct = remember(activeHistoryPoints, overlay.points, overlay.isLoading) {
                            if (overlay.isLoading || overlay.points.size < 2) {
                                null
                            } else {
                                alignedOverlayPercentChange(activeHistoryPoints, overlay.points)
                                    ?: stockHistoryPercentChange(overlay.points)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(overlay.color.copy(alpha = 0.16f))
                                .clickable { onRemoveOverlay(overlay.id) }
                                .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(overlay.color)
                            )
                            Text(
                                text = if (overlay.isLoading) {
                                    "${overlay.label} …"
                                } else {
                                    "${overlay.label} ${formatStockPercentValue(overlayPct)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StockGlyph(
                                icon = StockNavIcon.Close,
                                size = 13.dp,
                                description = stockText("Remove ${overlay.label}", "Ta bort ${overlay.label}"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) {
                if (historyLoading) {
                    StockLoadingSpinner(Modifier.align(Alignment.Center), size = 24.dp, strokeWidth = 2.2.dp)
                } else StockHistoryChart(
                    points = activeHistoryPoints,
                    currency = summaryCurrency,
                    trendTint = trendTint,
                    plotBackground = Color.Transparent,
                    overlays = overlays,
                    isReturnIndex = percentMode,
                    primarySeriesLabel = collectionLabel,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!incognitoModeEnabled && chartRange != StockChartRange.ALL) {
                    OverviewWindowArrow(
                        label = stockText("Previous chart window", "Föregående period"),
                        backwards = true,
                        action = onPreviousWindow,
                        modifier = Modifier.width(34.dp)
                    )
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
                ) {
                    items(StockChartRange.entries, key = { it.name }) { range ->
                        StockHomeChoice(range.localizedLabel(), range == chartRange) { onSelectChartRange(range) }
                    }
                }
                if (!incognitoModeEnabled && chartRange != StockChartRange.ALL) {
                    OverviewWindowArrow(
                        label = stockText("Next chart window", "Nästa period"),
                        backwards = false,
                        action = onNextWindow,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        } else if (incognitoModeEnabled) {
            Text("Chart hidden in incognito mode.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OverviewWindowArrow(label: String, backwards: Boolean, action: (() -> Unit)?, modifier: Modifier) {
    val shape = MaterialTheme.shapes.medium
    Box(modifier.height(44.dp).clip(shape).clickable(enabled = action != null) { action?.invoke() },
        contentAlignment = Alignment.Center) {
        StockGlyph(
            StockNavIcon.Chevron,
            modifier = Modifier.rotate(if (backwards) 180f else 0f),
            size = 18.dp,
            description = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (action == null) 0.38f else 1f),
        )
    }
}

@Composable
internal fun StockMarketIndicesCard(
    indices: List<MarketIndexQuote>,
    loading: Boolean,
    chartRange: StockChartRange,
    onRefresh: () -> Unit,
    onEditIndices: () -> Unit = {},
    overlaidSymbols: List<String> = emptyList(),
    onToggleOverlay: (MarketIndexQuote) -> Unit = {},
    onSelectIndex: (MarketIndexQuote) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val daysBack: Long? = when (chartRange) {
        StockChartRange.DAY -> 1L
        StockChartRange.WEEK -> 7L
        StockChartRange.MONTH -> null
        StockChartRange.YEAR -> 365L
        StockChartRange.ALL -> null
    }
    StockHomeSection(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        text = stockText("Market indices", "Marknadsindex"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stockText(
                            "${chartRange.label} benchmark performance",
                            "Utveckling (${chartRange.localizedLabel().lowercase(Locale.getDefault())})"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onEditIndices, modifier = Modifier.size(36.dp)) {
                    StockGlyph(StockNavIcon.Edit, size = 18.dp, description = stockText("Edit market indices", "Redigera marknadsindex"))
                }
                if (loading) {
                    Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        StockLoadingSpinner(size = 18.dp, strokeWidth = 2.dp)
                    }
                } else {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                        StockGlyph(StockNavIcon.Refresh, size = 18.dp, description = stockText("Refresh market indices", "Uppdatera marknadsindex"))
                    }
                }
            }
        }

        if (indices.isEmpty()) {
            Text(
                text = if (loading) {
                    stockText("Loading OMXS30, S&P 500, NASDAQ 100...", "Hämtar OMXS30, S&P 500, NASDAQ 100...")
                } else {
                    stockText("Tap refresh to load market benchmarks.", "Tryck på uppdatera för att hämta marknadsindex.")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column {
                indices.forEachIndexed { index, quote ->
                    if (index > 0) StockHomeRule()
                    val period = remember(quote, chartRange, daysBack) {
                        MarketIndexCatalog.computePeriodMetrics(quote, daysBack, calendarMonth = chartRange == StockChartRange.MONTH)
                    }
                    val pct = period.percentChange
                    val positive = (pct ?: 0.0) >= 0.0
                    val tint = if (pct == null) MaterialTheme.colorScheme.primary else if (positive) READ_STATE_COLOR else UNREAD_STATE_COLOR
                    val priceText = if (quote.isFx) {
                        "%.4f %s".format(Locale.US, quote.price, quote.currency.orEmpty()).trimEnd()
                    } else {
                        "%,.1f".format(Locale.US, quote.price)
                    }
                    val overlayIdx = overlaidSymbols.indexOfFirst { it.equals(quote.symbol, ignoreCase = true) }
                    val isOverlaid = overlayIdx >= 0
                    val overlayColor = if (isOverlaid) {
                        STOCK_OVERLAY_PALETTE[overlayIdx % STOCK_OVERLAY_PALETTE.size]
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StockShapes.Control)
                            .clickable { onSelectIndex(quote) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = quote.shortName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stockMarketIndexSubtitle(quote.subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (period.points.size >= 2) {
                            MarketIndexSparkline(
                                points = period.points,
                                tint = tint,
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(28.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(0.95f),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = priceText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = formatStockPercentValue(pct),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tint,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(StockShapes.Pill)
                                .background(
                                    if (isOverlaid) overlayColor.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                                )
                                .clickable { onToggleOverlay(quote) },
                            contentAlignment = Alignment.Center
                        ) {
                            StockGlyph(
                                icon = if (isOverlaid) StockNavIcon.Check else StockNavIcon.Add,
                                size = 16.dp,
                                description = if (isOverlaid) {
                                    stockText("Remove ${quote.shortName} from chart", "Ta bort ${quote.shortName} från grafen")
                                } else {
                                    stockText("Compare ${quote.shortName} on chart", "Jämför ${quote.shortName} i grafen")
                                },
                                tint = if (isOverlaid) overlayColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StockMarketIndicesEditDialog(
    initialSelectedSymbols: List<String>,
    onSearch: suspend (String) -> List<MarketIndexSpec>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedSymbols by remember(initialSelectedSymbols) {
        mutableStateOf(
            MarketIndexCatalog.resolveSelectedSpecs(initialSelectedSymbols).map(MarketIndexSpec::symbol)
        )
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<MarketIndexSpec>>(emptyList()) }
    var seenSpecs by remember { mutableStateOf<Map<String, MarketIndexSpec>>(emptyMap()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        searchResults = emptyList()
        if (query.trim().length < 2) {
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(250)
        val result = onSearch(query.trim())
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        searchResults = result
        seenSpecs = seenSpecs + result.associateBy { it.symbol }
        searching = false
    }
    val selectedSpecs = remember(selectedSymbols, seenSpecs) {
        selectedSymbols.mapNotNull { seenSpecs[it] ?: MarketIndexCatalog.specForSymbol(it) }
    }
    val availableSpecs = remember(selectedSymbols, query, searchResults) {
        val selectedUpper = selectedSymbols.mapTo(hashSetOf()) { it.uppercase(Locale.US) }
        val source = if (query.isBlank()) MarketIndexCatalog.ALL_INDICES else searchResults
        source.filterNot { it.symbol.uppercase(Locale.US) in selectedUpper }
    }
    val atMax = selectedSpecs.size >= MarketIndexCatalog.MAX_SELECTED_INDICES

    StockDialogShell(
        title = stockText("Edit market indices", "Redigera marknadsindex"),
        subtitle = stockText(
            "${selectedSpecs.size} / ${MarketIndexCatalog.MAX_SELECTED_INDICES} selected · reorder or replace",
            "${selectedSpecs.size} / ${MarketIndexCatalog.MAX_SELECTED_INDICES} valda · ändra ordning eller byt ut"
        ),
        onDismiss = onDismiss,
        maxHeight = 620.dp,
        footer = {
            StockInlineTextButton(
                text = stockText("Reset default", "Återställ"),
                onClick = {
                    selectedSymbols = MarketIndexCatalog.DEFAULT_INDICES.map(MarketIndexSpec::symbol)
                },
                modifier = Modifier.weight(1f),
            )
            StockPrimaryButton(
                text = stockText("Save", "Spara"),
                onClick = {
                    onSave(selectedSymbols)
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stockText("Shown on Overview", "Visas på Översikt"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                selectedSpecs.forEachIndexed { idx, spec ->
                    if (idx > 0) StockHomeRule()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.shortName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stockMarketIndexSubtitle(spec.subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val mutable = selectedSymbols.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx - 1, item)
                                    selectedSymbols = mutable
                                }
                            },
                            enabled = idx > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            StockGlyph(StockNavIcon.ArrowUp, size = 18.dp, description = stockText("Move up", "Flytta upp"))
                        }
                        IconButton(
                            onClick = {
                                if (idx < selectedSymbols.lastIndex) {
                                    val mutable = selectedSymbols.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx + 1, item)
                                    selectedSymbols = mutable
                                }
                            },
                            enabled = idx < selectedSymbols.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            StockGlyph(StockNavIcon.ArrowDown, size = 18.dp, description = stockText("Move down", "Flytta ner"))
                        }
                        IconButton(
                            onClick = {
                                if (selectedSymbols.size > 1) {
                                    selectedSymbols = selectedSymbols.filterIndexed { i, _ -> i != idx }
                                }
                            },
                            enabled = selectedSymbols.size > 1,
                            modifier = Modifier.size(32.dp),
                        ) {
                            StockGlyph(StockNavIcon.Close, size = 16.dp, description = stockText("Remove", "Ta bort"))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text(stockText("Search index or currency pair", "Sök index eller valutapar")) },
                placeholder = { Text("KOSPI, JPY / SEK") },
                modifier = Modifier.fillMaxWidth(),
                shape = StockShapes.Control,
            )
            if (query.trim().length >= 2 && availableSpecs.isEmpty()) {
                Text(
                    text = if (searching) {
                        stockText("Searching...", "Söker...")
                    } else {
                        stockText("No additional benchmarks found", "Inga fler index hittades")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (availableSpecs.isNotEmpty()) {
                StockHomeRule()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (atMax) {
                            stockText("Remove one above to add another", "Ta bort ett ovan för att lägga till ett nytt")
                        } else {
                            stockText("Add benchmark", "Lägg till index")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    availableSpecs.forEachIndexed { idx, spec ->
                        if (idx > 0) StockHomeRule()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(StockShapes.Control)
                                .clickable(enabled = !atMax) {
                                    if (!atMax) {
                                        selectedSymbols = selectedSymbols + spec.symbol
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.shortName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (atMax) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = stockMarketIndexSubtitle(spec.subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (atMax) 0.45f else 0.85f),
                                )
                            }
                            StockGlyph(
                                icon = StockNavIcon.Add,
                                size = 18.dp,
                                tint = if (atMax) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketIndexSparkline(
    points: List<StockHistoricalPoint>,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val normalizedY = remember(points) {
        if (points.size < 2) {
            FloatArray(0)
        } else {
            var minVal = Double.POSITIVE_INFINITY
            var maxVal = Double.NEGATIVE_INFINITY
            for (pt in points) {
                if (pt.close < minVal) minVal = pt.close
                if (pt.close > maxVal) maxVal = pt.close
            }
            val span = (maxVal - minVal).takeIf { it > 1e-6 } ?: 1.0
            FloatArray(points.size) { idx ->
                ((points[idx].close - minVal) / span).toFloat().coerceIn(0f, 1f)
            }
        }
    }
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val count = normalizedY.size
        if (count < 2) return@Canvas
        val pad = 2.dp.toPx()
        val w = (size.width - pad * 2).coerceAtLeast(1f)
        val h = (size.height - pad * 2).coerceAtLeast(1f)
        val denom = (count - 1).toFloat()
        path.reset()
        for (idx in 0 until count) {
            val x = pad + (idx / denom) * w
            val y = pad + h - (normalizedY[idx] * h)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private data class HoldingPeriodDisplay(
    val badgeText: String,
    val positive: Boolean,
    val neutral: Boolean = false,
)

private fun computeHoldingPeriodBadge(
    position: StockPositionSummary,
    valuation: StockPortfolioValuation,
    returnPeriod: StockHoldingReturnPeriod,
    realizedLabel: String = "Realized",
    cashLabel: String = "Cash",
): HoldingPeriodDisplay {
    val holding = position.holding
    val snapshot = position.snapshot
    val isCash = isCashSymbol(holding.symbol)
    val isClosed = holding.shares <= 0.0 && !isCash && !holding.collectionName.equals("Watchlist", ignoreCase = true)
    val isWatchlist = holding.shares <= 0.0 && !isCash && !isClosed
    val valued = valuation.valuedPosition(holding.id)
    val displayCurrency = if (valued?.converted == true) valuation.targetCurrency else snapshot?.currency
    val displayValue = if (valued?.converted == true) valued.currentValue else position.currentValue
    val displayUnrealized = if (valued?.converted == true) valued.unrealizedPnL else position.unrealizedPnL
    val displayRealized = if (valued?.converted == true) valued.realizedPnL else position.realizedPnL
    val costBasis = if (valued?.converted == true) valued.costBasis else position.costBasis

    if (isClosed) {
        return HoldingPeriodDisplay(
            badgeText = "$realizedLabel ${formatStockSignedMoney(displayRealized, displayCurrency)}",
            positive = displayRealized >= 0.0,
            neutral = displayRealized == 0.0,
        )
    }

    if (isCash) {
        return if (position.dividendIncome > 0.0) {
            val earned = if (valued?.converted == true) valued.dividendIncome else position.dividendIncome
            HoldingPeriodDisplay("+${formatStockMoney(earned, displayCurrency)}", positive = true, neutral = true)
        } else {
            HoldingPeriodDisplay(snapshot?.currency ?: cashLabel, positive = true, neutral = true)
        }
    }

    val chartRange = returnPeriod.chartRange
    if (chartRange == null) {
        if (isWatchlist) {
            val pct = snapshot?.changePercent
            return HoldingPeriodDisplay(formatStockPercentValue(pct), positive = (pct ?: 0.0) >= 0.0)
        }
        val pnlPct = if (costBasis > 0.0) (displayUnrealized / costBasis) * 100.0 else snapshot?.changePercent
        val amt = formatStockSignedMoney(displayUnrealized, displayCurrency)
        val label = if (pnlPct != null && pnlPct.isFinite()) "$amt (${formatStockPercentValue(pnlPct)})" else amt
        return HoldingPeriodDisplay(label, positive = displayUnrealized >= 0.0)
    }

    val periodPoints = stockHistoryPointsForRange(
        points = snapshot?.history.orEmpty(),
        range = chartRange,
    )
    val pct = stockHistoryPercentChange(periodPoints)
        ?: if (chartRange == StockChartRange.DAY) snapshot?.changePercent else null
    if (pct == null || !pct.isFinite()) {
        return HoldingPeriodDisplay("-", positive = true, neutral = true)
    }
    if (isWatchlist) {
        return HoldingPeriodDisplay(formatStockPercentValue(pct), positive = pct >= 0.0)
    }
    // Derive period monetary change from displayed current value & period % change
    val startVal = if (1.0 + (pct / 100.0) > 1e-6) displayValue / (1.0 + (pct / 100.0)) else displayValue
    val periodDelta = displayValue - startVal
    val label = "${formatStockSignedMoney(periodDelta, displayCurrency)} (${formatStockPercentValue(pct)})"
    return HoldingPeriodDisplay(label, positive = pct >= 0.0)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StockHoldingListCard(
    onFetchExtendedQuote: (suspend (String) -> com.roinur.stocktracker.data.market.StockExtendedQuote?)? = null,
    position: StockPositionSummary,
    valuation: StockPortfolioValuation,
    accentColor: Color,
    showThumbnails: Boolean,
    incognitoModeEnabled: Boolean,
    returnPeriod: StockHoldingReturnPeriod = StockHoldingReturnPeriod.TOTAL,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val holding = position.holding
    val snapshot = position.snapshot
    val isCash = isCashSymbol(holding.symbol)
    val isWatchlist = holding.shares <= 0.0 && !isCash
    val primaryLabel = stockIdentifierValue(
        symbol = holding.symbol,
        displaySymbol = snapshot?.displaySymbol ?: StockRepository.displayTicker(holding.symbol),
        companyName = holding.companyName,
        sourceName = holding.sourceName
    )
    val locale = LocalStockLocale.current
    val realizedWord = locale.stockText("Realized", "Realiserat")
    val cashWord = locale.stockText("Cash", "Kontanter")
    val secondaryName = when {
        isCash -> holding.companyName.ifBlank { stockText("Cash balance", "Saldo") }
        else -> snapshot?.name?.ifBlank { holding.companyName } ?: holding.companyName.ifBlank { primaryLabel }
    }
    val valued = valuation.valuedPosition(holding.id)
    val displayCurrency = if (valued?.converted == true) valuation.targetCurrency else snapshot?.currency
    val displayValue = if (valued?.converted == true) valued.currentValue else position.currentValue
    val periodDisplay = remember(position, valuation, returnPeriod, realizedWord, cashWord) {
        computeHoldingPeriodBadge(position, valuation, returnPeriod, realizedWord, cashWord)
    }
    val badgeColor = when {
        periodDisplay.neutral -> MaterialTheme.colorScheme.primary
        periodDisplay.positive -> READ_STATE_COLOR
        else -> UNREAD_STATE_COLOR
    }
    val thumbnailUrl = holding.customThumbnailUrl.ifBlank { snapshot?.logoUrl.orEmpty() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showThumbnails) {
            val fallbackIcon = when {
                isCash -> StockNavIcon.Cash
                holding.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) ||
                    StockRepository.looksLikeIsin(holding.symbol) -> StockNavIcon.Donut
                else -> StockNavIcon.Holdings
            }
            val fallbackBadge: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    StockGlyph(
                        icon = fallbackIcon,
                        size = 20.dp,
                        tint = accentColor
                    )
                }
            }
            if (thumbnailUrl.isNotBlank()) {
                ThumbnailImage(
                    thumbnailUrl = thumbnailUrl,
                    backupCode = holding.id,
                    contentDescription = primaryLabel,
                    obscure = incognitoModeEnabled,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    fallback = fallbackBadge
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    fallbackBadge()
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (incognitoModeEnabled) "••••" else primaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (holding.pinned) {
                    Text(
                        text = "★",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = if (incognitoModeEnabled) "••••••" else secondaryName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val localizedCollection = stockCollectionLabel(holding.collectionName)
            val metaText = when {
                isCash -> {
                    val ratePart = if (holding.cashInterestRatePercent > 0.0) {
                        " · ${"%.2f".format(Locale.US, holding.cashInterestRatePercent)}%"
                    } else {
                        ""
                    }
                    "$localizedCollection$ratePart"
                }
                isWatchlist -> if (holding.collectionName.equals("Watchlist", ignoreCase = true)) {
                    localizedCollection
                } else {
                    "${stockText("Closed", "Stängd")} · $localizedCollection"
                }
                else -> "${formatStockShares(holding.shares)} ${stockText("sh", "st")} · $localizedCollection"
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val rightPrimary = if (incognitoModeEnabled) {
                "••••"
            } else if (isWatchlist) {
                formatStockQuoteMoney(snapshot?.price ?: holding.buyPrice, snapshot?.currency, LocalStockNativeQuoteCurrency.current)
            } else {
                formatStockMoney(displayValue, displayCurrency)
            }
            Text(
                text = rightPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = if (incognitoModeEnabled) "•••" else periodDisplay.badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (incognitoModeEnabled) MaterialTheme.colorScheme.onSurfaceVariant else badgeColor,
                maxLines = 1
            )
            if (!incognitoModeEnabled && !isCash) {
                StockExtendedQuoteLabel(
                    holding.symbol, onFetchExtendedQuote, compact = true,
                    shares = if (isWatchlist) 1.0 else holding.shares,
                    perShareQuote = isWatchlist,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StockHoldingGridCard(
    onFetchExtendedQuote: (suspend (String) -> com.roinur.stocktracker.data.market.StockExtendedQuote?)? = null,
    position: StockPositionSummary,
    valuation: StockPortfolioValuation,
    accentColor: Color,
    showThumbnails: Boolean,
    incognitoModeEnabled: Boolean,
    returnPeriod: StockHoldingReturnPeriod = StockHoldingReturnPeriod.TOTAL,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val holding = position.holding
    val snapshot = position.snapshot
    val isCash = isCashSymbol(holding.symbol)
    val isWatchlist = holding.shares <= 0.0 && !isCash
    val primaryLabel = stockIdentifierValue(
        symbol = holding.symbol,
        displaySymbol = snapshot?.displaySymbol ?: StockRepository.displayTicker(holding.symbol),
        companyName = holding.companyName,
        sourceName = holding.sourceName
    )
    val locale = LocalStockLocale.current
    val realizedWord = locale.stockText("Realized", "Realiserat")
    val cashWord = locale.stockText("Cash", "Kontanter")
    val valued = valuation.valuedPosition(holding.id)
    val displayCurrency = if (valued?.converted == true) valuation.targetCurrency else snapshot?.currency
    val displayValue = if (valued?.converted == true) valued.currentValue else position.currentValue
    val periodDisplay = remember(position, valuation, returnPeriod, realizedWord, cashWord) {
        computeHoldingPeriodBadge(position, valuation, returnPeriod, realizedWord, cashWord)
    }
    val badgeColor = when {
        periodDisplay.neutral -> MaterialTheme.colorScheme.primary
        periodDisplay.positive -> READ_STATE_COLOR
        else -> UNREAD_STATE_COLOR
    }
    val thumbnailUrl = holding.customThumbnailUrl.ifBlank { snapshot?.logoUrl.orEmpty() }
    val shape = StockShapes.Card

    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showThumbnails) {
                val fallbackIcon = when {
                    isCash -> StockNavIcon.Cash
                    holding.collectionName.equals(STOCK_COLLECTION_FUNDS, ignoreCase = true) ||
                        StockRepository.looksLikeIsin(holding.symbol) -> StockNavIcon.Donut
                    else -> StockNavIcon.Holdings
                }
                val fallbackBadge: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        StockGlyph(
                            icon = fallbackIcon,
                            size = 18.dp,
                            tint = accentColor
                        )
                    }
                }
                if (thumbnailUrl.isNotBlank()) {
                    ThumbnailImage(
                        thumbnailUrl = thumbnailUrl,
                        backupCode = holding.id,
                        contentDescription = primaryLabel,
                        obscure = incognitoModeEnabled,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        fallback = fallbackBadge
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        fallbackBadge()
                    }
                }
            }
            Text(
                text = stockCollectionLabel(holding.collectionName),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (incognitoModeEnabled) "••••" else primaryLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (incognitoModeEnabled) "••••" else if (isWatchlist) {
                formatStockQuoteMoney(snapshot?.price ?: holding.buyPrice, snapshot?.currency, LocalStockNativeQuoteCurrency.current)
            } else {
                formatStockMoney(displayValue, displayCurrency)
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = if (incognitoModeEnabled) "•••" else periodDisplay.badgeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = badgeColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!incognitoModeEnabled && !isCash) {
            StockExtendedQuoteLabel(
                holding.symbol, onFetchExtendedQuote, compact = true,
                shares = if (isWatchlist) 1.0 else holding.shares,
                perShareQuote = isWatchlist,
            )
        }
    }
}

@Composable
internal fun StockSortDialog(
    currentField: EntrySortField?,
    currentDirection: SortDirection,
    onApply: (EntrySortField, SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    val stockSortOptions = listOf(
        EntrySortField.PAGES to stockText("Position value", "Innehavsvärde"),
        EntrySortField.UPLOAD to stockText("Performance %", "Utveckling %"),
        EntrySortField.TITLE to stockText("Name / Ticker", "Namn / Ticker"),
        EntrySortField.ADDED to stockText("Last updated", "Senast uppdaterad"),
        EntrySortField.READ to stockText("Held first", "Ägda först"),
        EntrySortField.RATING to stockText("Rating", "Betyg"),
    )
    var selectedField by remember(currentField) { mutableStateOf(currentField ?: EntrySortField.PAGES) }
    var selectedDirection by remember(currentDirection) { mutableStateOf(currentDirection) }

    StockDialogShell(
        title = stockText("Sort holdings", "Sortera innehav"),
        onDismiss = onDismiss,
        footer = {
            StockPrimaryButton(
                text = stockText("Apply sort", "Tillämpa sortering"),
                onClick = {
                    onApply(selectedField, selectedDirection)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            stockSortOptions.forEach { (field, label) ->
                StockDialogOptionRow(
                    label = label,
                    selected = selectedField == field,
                    onClick = { selectedField = field },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StockHomeChoice(
                text = stockText("High → Low", "Högst → Lägst"),
                selected = selectedDirection == SortDirection.DESC,
                modifier = Modifier.weight(1f),
                onClick = { selectedDirection = SortDirection.DESC },
            )
            StockHomeChoice(
                text = stockText("Low → High", "Lägst → Högst"),
                selected = selectedDirection == SortDirection.ASC,
                modifier = Modifier.weight(1f),
                onClick = { selectedDirection = SortDirection.ASC },
            )
        }
    }
}

@Composable
internal fun StockReturnPeriodDialog(
    selected: StockHoldingReturnPeriod,
    onSelect: (StockHoldingReturnPeriod) -> Unit,
    onDismiss: () -> Unit
) {
    StockDialogShell(
        title = stockText("Return period", "Avkastningsperiod"),
        subtitle = stockText(
            "Choose which return period to display on holding cards and use for performance sorting.",
            "Välj vilken tidsperiod som ska visas på innehavskorten och användas vid sortering."
        ),
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StockHoldingReturnPeriod.entries.forEach { option ->
                val active = option == selected
                StockDialogOptionRow(
                    label = option.localizedLabel(),
                    selected = active,
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                    trailing = {
                        Text(
                            text = option.localizedShortLabel(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
        }
    }
}

@Composable
internal fun StockAddAssetDialog(
    onDismiss: () -> Unit,
    onSearchCandidates: suspend (String) -> List<StockSearchResult>,
    onAddSecurity: (symbol: String, shares: Double?, buyPrice: Double?) -> Unit,
    onOpenAddCash: () -> Unit,
    onOpenBatchImport: () -> Unit,
) {
    val locale = LocalStockLocale.current
    var query by remember { mutableStateOf("") }
    var sharesInput by remember { mutableStateOf("") }
    var priceInput by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<StockSearchResult>>(emptyList()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        val cleaned = query.trim()
        if (cleaned.length < 2) {
            suggestions = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(280)
        suggestions = runCatching { onSearchCandidates(cleaned) }.getOrDefault(emptyList()).take(6)
        searching = false
    }

    fun submit(rawSymbol: String) {
        val cleaned = rawSymbol.trim()
        if (cleaned.isBlank()) {
            validationError = locale.stockText(
                "Enter a ticker or ISIN (e.g. AAPL, MSFT, SE0005188836).",
                "Ange en ticker eller ISIN (t.ex. AAPL, VOLV-B.ST, SE0005188836)."
            )
            return
        }
        val parsedShares = sharesInput.trim().replace(',', '.').takeIf { it.isNotBlank() }?.toDoubleOrNull()
        val parsedPrice = priceInput.trim().replace(',', '.').takeIf { it.isNotBlank() }?.toDoubleOrNull()
        if (sharesInput.isNotBlank() && (parsedShares == null || parsedShares < 0.0)) {
            validationError = locale.stockText("Shares must be a valid number.", "Antal måste vara ett giltigt tal.")
            return
        }
        if (priceInput.isNotBlank() && (parsedPrice == null || parsedPrice < 0.0)) {
            validationError = locale.stockText("Buy price must be a valid number.", "Inköpskurs måste vara ett giltigt tal.")
            return
        }
        validationError = null
        onAddSecurity(cleaned, parsedShares, parsedPrice)
        onDismiss()
    }

    StockDialogShell(
        title = stockText("Add to portfolio", "Lägg till i portfölj"),
        onDismiss = onDismiss,
        maxHeight = 620.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    validationError = null
                },
                label = { Text(stockText("Ticker or fund ISIN", "Ticker eller fond-ISIN")) },
                placeholder = { Text("AAPL, VOLV-B.ST, SE0005188836") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit(query) }),
                trailingIcon = {
                    if (searching) {
                        StockLoadingSpinner(size = 18.dp, strokeWidth = 2.dp)
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            StockGlyph(StockNavIcon.Close, size = 18.dp, description = stockText("Clear", "Rensa"))
                        }
                    }
                },
                shape = StockShapes.Control,
                modifier = Modifier.fillMaxWidth()
            )

            if (suggestions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StockShapes.Control)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    suggestions.forEach { result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(StockShapes.Small)
                                .clickable {
                                    query = result.symbol
                                    suggestions = emptyList()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.displaySymbol,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = result.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = result.symbol,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sharesInput,
                    onValueChange = { sharesInput = it },
                    label = { Text(stockText("Shares (opt.)", "Antal (valfritt)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = StockShapes.Control,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = { Text(stockText("Buy price (opt.)", "Kurs (valfritt)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = StockShapes.Control,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = stockText(
                    "Leave shares empty to track on Watchlist, or fill in shares & price to record a buy.",
                    "Lämna antal tomt för att lägga på bevakningslistan, eller fyll i antal och kurs för att registrera ett köp."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            StockPrimaryButton(
                text = stockText("Add / Update Security", "Lägg till / Uppdatera"),
                onClick = { submit(query) },
                modifier = Modifier.fillMaxWidth(),
            )

            StockHomeRule()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StockTonalButton(
                    text = stockText("Add Cash", "Lägg till konto"),
                    icon = StockNavIcon.Cash,
                    onClick = {
                        onDismiss()
                        onOpenAddCash()
                    },
                    modifier = Modifier.weight(1f),
                )
                StockOutlinedButton(
                    text = stockText("Batch File", "Importera fil"),
                    icon = StockNavIcon.Batch,
                    onClick = {
                        onDismiss()
                        onOpenBatchImport()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun StockSectorFilterDialog(
    tags: List<TagCountRow>,
    activeTagFilterIds: Set<Long>,
    totalPortfolioValue: Double,
    onToggleTag: (Long) -> Unit,
    onClearFilter: () -> Unit,
    onDismiss: () -> Unit
) {
    StockDialogShell(
        title = stockText("Sectors & Industries", "Sektorer & branscher"),
        onDismiss = onDismiss,
        maxHeight = 560.dp,
        headerAction = if (activeTagFilterIds.isNotEmpty()) {
            {
                StockInlineTextButton(
                    text = stockText("Reset", "Återställ"),
                    onClick = onClearFilter,
                )
            }
        } else {
            null
        },
    ) {
        if (tags.isEmpty()) {
            Text(
                text = stockText("No sector or industry metadata loaded yet.", "Ingen sektor- eller branschdata har hämtats ännu."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tags.forEach { tag ->
                    val selected = tag.id in activeTagFilterIds
                    val share = if (totalPortfolioValue > 0.0) {
                        (tag.portfolioShare / totalPortfolioValue).coerceIn(0.0, 1.0)
                    } else {
                        0.0
                    }
                    val typeLabel = when (tag.type.lowercase(Locale.US)) {
                        "sector" -> stockText("Sector", "Sektor")
                        "industry" -> stockText("Industry", "Bransch")
                        "country" -> stockText("Country", "Land")
                        else -> tag.type.replaceFirstChar { it.uppercase(Locale.US) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StockShapes.Control)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable { onToggleTag(tag.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StockTagAllocationMiniChart(
                            labelKey = "${tag.type}:${tag.name}",
                            shareFraction = share,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$typeLabel · ${tag.count} ${stockText(if (tag.count == 1) "holding" else "holdings", "innehav")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${"%.1f".format(Locale.US, share * 100.0)}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
