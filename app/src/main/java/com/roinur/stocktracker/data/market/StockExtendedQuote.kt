package com.roinur.stocktracker.data.market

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
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.contentOrNull

internal data class StockExtendedQuote(
    val preMarket: Boolean,
    val price: Double,
    val changeAmount: Double,
    val changePercent: Double,
    val currency: String?,
    val epochSeconds: Long,
    val validUntilEpochSeconds: Long,
) {
    fun changeForShares(shares: Double): Double = changeAmount * shares
}

internal fun parseStockExtendedQuote(payload: JsonElement, now: Long): StockExtendedQuote? {
    val result = payload.jsonObject["chart"]?.jsonObject?.get("result")?.jsonArray?.firstOrNull()?.jsonObject
        ?: return null
    val meta = result["meta"]?.jsonObject ?: return null
    val periods = meta["currentTradingPeriod"]?.jsonObject ?: return null
    fun boundary(session: String, field: String) = periods[session]?.jsonObject?.get(field)?.jsonPrimitive?.longOrNull
    val regularStart = boundary("regular", "start") ?: return null
    val regularEnd = boundary("regular", "end") ?: return null
    val pre = now < regularStart
    val start = boundary(if (pre) "pre" else "post", "start") ?: return null
    val end = boundary(if (pre) "pre" else "post", "end") ?: return null
    val validUntil = if (pre) end else end + 12 * 3600L
    if (now !in start until validUntil) return null
    val regularTimestamp = meta["regularMarketTime"]?.jsonPrimitive?.longOrNull ?: return null
    // Yahoo sometimes stamps the regular closing print one second after the session ends.
    if (regularTimestamp > now ||
        (pre && regularTimestamp >= start) ||
        (!pre && regularTimestamp !in regularStart..(regularEnd + 1))
    ) return null
    val reference = meta["regularMarketPrice"]?.jsonPrimitive?.doubleOrNull
        ?.takeIf { it.isFinite() && it > 0 } ?: return null
    val point = MarketIndexClient.parseYahooIntradayPoints(payload).lastOrNull {
        val ts = it.timestampEpochSec ?: return@lastOrNull false
        ts >= start && ts < end && ts <= now && it.close.isFinite() && it.close > 0
    } ?: return null
    val changeAmount = point.close - reference
    return StockExtendedQuote(pre, point.close, changeAmount, changeAmount / reference * 100,
        meta["currency"]?.jsonPrimitive?.contentOrNull, point.timestampEpochSec ?: return null, validUntil)
}
