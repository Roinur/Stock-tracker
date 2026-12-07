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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val extendedTimeFormat = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("America/New_York"))

@Composable
internal fun StockExtendedQuoteLabel(
    symbol: String,
    fetch: (suspend (String) -> StockExtendedQuote?)?,
    compact: Boolean = false,
    shares: Double = 1.0,
    perShareQuote: Boolean = false,
) {
    if (fetch == null) return
    val lifecycle = (LocalContext.current as? LifecycleOwner)?.lifecycle
    var quote by remember(symbol) { mutableStateOf<StockExtendedQuote?>(null) }
    LaunchedEffect(symbol, lifecycle) {
        if (lifecycle == null) {
            quote = fetch(symbol)
        } else lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val result = fetch(symbol)
                quote = result
                val boundaryMs = result?.validUntilEpochSeconds?.times(1000)
                val untilBoundaryMs = boundaryMs?.minus(System.currentTimeMillis())
                delay(untilBoundaryMs?.coerceIn(1L, 60_000L) ?: 60_000L)
                if (boundaryMs != null && System.currentTimeMillis() >= boundaryMs) quote = null
            }
        }
    }
    val current = quote ?: return
    val session = if (current.preMarket) {
        stockText("Pre-market", "Förhandel")
    } else {
        stockText("After hours", "Efterhandel")
    }
    val time = extendedTimeFormat.format(Instant.ofEpochSecond(current.epochSeconds))
    val changeAmount = current.changeForShares(shares)
    val sign = when {
        changeAmount < 0 -> "-"
        changeAmount > 0 -> "+"
        else -> ""
    }
    val amount = sign + formatStockQuoteMoney(
        kotlin.math.abs(changeAmount), current.currency, perShareQuote && LocalStockNativeQuoteCurrency.current
    )
    val change = formatStockPercentValue(current.changePercent)
    Row(
        modifier = if (compact) Modifier.widthIn(max = 148.dp) else Modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StockGlyph(
            icon = if (current.preMarket) StockNavIcon.Sun else StockNavIcon.Moon,
            size = 12.dp,
            description = session,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (compact) "$amount ($change)" else "$amount ($change) \u00b7 $time ET",
            style = MaterialTheme.typography.labelSmall,
            color = when {
                current.changePercent > 0 -> READ_STATE_COLOR
                current.changePercent < 0 -> UNREAD_STATE_COLOR
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
