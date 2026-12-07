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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Currency
import java.util.Locale

data class MarketIndexSpec(
    val symbol: String,
    val shortName: String,
    val subtitle: String,
    val isFx: Boolean = false,
)

data class MarketIndexQuote(
    val symbol: String,
    val shortName: String,
    val subtitle: String,
    val price: Double,
    val currency: String?,
    val isFx: Boolean = false,
    val history: List<StockHistoricalPoint> = emptyList(),
    val intradayHistory: List<StockHistoricalPoint> = emptyList(),
)

data class MarketIndexPeriodMetrics(
    val points: List<StockHistoricalPoint>,
    val delta: Double?,
    val percentChange: Double?,
)

object MarketIndexCatalog {
    const val MAX_SELECTED_INDICES = 5

    val DEFAULT_INDICES: List<MarketIndexSpec> = listOf(
        MarketIndexSpec(symbol = "^OMX", shortName = "OMXS30", subtitle = "Stockholm"),
        MarketIndexSpec(symbol = "^OMXSPI", shortName = "OMXSPI", subtitle = "Stockholm All-Share"),
        MarketIndexSpec(symbol = "^GSPC", shortName = "S&P 500", subtitle = "United States"),
        MarketIndexSpec(symbol = "^NDX", shortName = "NASDAQ 100", subtitle = "US Tech"),
        MarketIndexSpec(symbol = "USDSEK=X", shortName = "USD / SEK", subtitle = "FX Rate", isFx = true),
    )

    val ALL_INDICES: List<MarketIndexSpec> = DEFAULT_INDICES + listOf(
        MarketIndexSpec(symbol = "EURSEK=X", shortName = "EUR / SEK", subtitle = "FX Rate", isFx = true),
        MarketIndexSpec(symbol = "^DJI", shortName = "Dow Jones", subtitle = "US Industrials"),
        MarketIndexSpec(symbol = "^GDAXI", shortName = "DAX", subtitle = "Germany"),
        MarketIndexSpec(symbol = "^FTSE", shortName = "FTSE 100", subtitle = "United Kingdom"),
        MarketIndexSpec(symbol = "^N225", shortName = "Nikkei 225", subtitle = "Japan"),
        MarketIndexSpec(symbol = "^KS11", shortName = "KOSPI", subtitle = "South Korea"),
        MarketIndexSpec(symbol = "^STOXX50E", shortName = "Euro Stoxx 50", subtitle = "Europe"),
        MarketIndexSpec(symbol = "GC=F", shortName = "Gold", subtitle = "Commodity"),
        MarketIndexSpec(symbol = "BTC-USD", shortName = "Bitcoin", subtitle = "Crypto"),
    )

    fun specForSymbol(symbol: String): MarketIndexSpec? {
        val cleaned = symbol.trim().uppercase(Locale.US)
        return ALL_INDICES.firstOrNull { it.symbol == cleaned } ?: when {
            cleaned.matches(Regex("\\^[A-Z0-9._-]{1,20}")) ->
                MarketIndexSpec(cleaned, cleaned, "Market index")
            cleaned.matches(Regex("[A-Z]{3}(?:[A-Z]{3})?=X")) ->
                MarketIndexSpec(cleaned, cleaned.removeSuffix("=X").chunked(3).joinToString(" / "), "FX Rate", true)
            else -> null
        }
    }

    fun resolveSelectedSpecs(symbols: List<String>?): List<MarketIndexSpec> {
        if (symbols.isNullOrEmpty()) return DEFAULT_INDICES
        val resolved = symbols.mapNotNull(::specForSymbol)
            .distinctBy { it.symbol.uppercase() }
            .take(MAX_SELECTED_INDICES)
        return resolved.ifEmpty { DEFAULT_INDICES }
    }

    fun computePeriodMetrics(
        quote: MarketIndexQuote,
        daysBack: Long?,
        calendarMonth: Boolean = false,
    ): MarketIndexPeriodMetrics {
        if (daysBack != null && daysBack <= 7L && quote.intradayHistory.size >= 2) {
            val intradaySorted = quote.intradayHistory
                .filter { it.close.isFinite() && it.close > 0.0 }
                .sortedBy { it.timestampEpochSec ?: it.date.atStartOfDay(ZoneOffset.UTC).toEpochSecond() }
            if (intradaySorted.size >= 2) {
                val filtered = if (daysBack <= 1L) {
                    val latestDate = intradaySorted.last().date
                    val todayPts = intradaySorted.filter { it.date == latestDate }
                    val prevClosePt = intradaySorted.lastOrNull { it.date.isBefore(latestDate) }
                    val combined = if (prevClosePt != null) listOf(prevClosePt) + todayPts else todayPts
                    if (combined.size >= 2) combined else intradaySorted.takeLast(minOf(24, intradaySorted.size))
                } else {
                    intradaySorted
                }
                if (filtered.size >= 2) {
                    val first = filtered.first().close
                    val last = filtered.last().close
                    if (first.isFinite() && first > 0.0 && last.isFinite()) {
                        val delta = last - first
                        val pct = (delta / first) * 100.0
                        return MarketIndexPeriodMetrics(points = filtered, delta = delta, percentChange = pct)
                    }
                }
            }
        }
        val sorted = quote.history
            .filter { it.close.isFinite() && it.close > 0.0 }
            .sortedBy(StockHistoricalPoint::date)
        if (sorted.isEmpty()) {
            return MarketIndexPeriodMetrics(emptyList(), null, null)
        }
        val latestDate = sorted.last().date
        val filtered = if (daysBack == null && !calendarMonth) {
            sorted
        } else {
            val cutoff = if (calendarMonth) latestDate.minusMonths(1) else latestDate.minusDays(daysBack ?: 0L)
            val slice = sorted.filter { !it.date.isBefore(cutoff) }
            if (slice.size >= 2) slice else sorted.takeLast(minOf(2, sorted.size))
        }
        if (filtered.size < 2) {
            return MarketIndexPeriodMetrics(filtered, null, null)
        }
        val first = filtered.first().close
        val last = filtered.last().close
        if (!first.isFinite() || first <= 0.0 || !last.isFinite()) {
            return MarketIndexPeriodMetrics(filtered, null, null)
        }
        val delta = last - first
        val pct = (delta / first) * 100.0
        return MarketIndexPeriodMetrics(
            points = filtered,
            delta = delta,
            percentChange = pct,
        )
    }
}

internal fun marketFxSymbol(query: String): String? {
    val cleaned = query.uppercase(Locale.US)
        .replace("JAPANESE YEN", "JPY").replace(Regex("\\bYEN\\b"), "JPY")
        .replace("SWEDISH KRONA", "SEK").replace(Regex("\\b(?:KRONA|KRONOR|KR)\\b"), "SEK")
        .replace(Regex("\\s+(TO|TILL)\\s+"), "/")
        .trim().removeSuffix("=X").replace(Regex("[/ :\\-]"), "")
    if (!cleaned.matches(Regex("[A-Z]{6}"))) return null
    val codes = cleaned.chunked(3)
    if (codes[0] == codes[1] || codes.any { runCatching { Currency.getInstance(it) }.isFailure }) return null
    return "$cleaned=X"
}

class MarketIndexClient(
    private val client: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun fetchAllParallel(specs: List<MarketIndexSpec> = MarketIndexCatalog.DEFAULT_INDICES): List<MarketIndexQuote> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                specs.map { spec ->
                    async {
                        runCatching { fetchSingleParallel(spec) }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
        }

    fun fetchAll(specs: List<MarketIndexSpec> = MarketIndexCatalog.DEFAULT_INDICES): List<MarketIndexQuote> {
        return specs.mapNotNull { spec ->
            runCatching { fetchSingle(spec) }.getOrNull()
        }
    }

    private suspend fun fetchSingleParallel(spec: MarketIndexSpec, range: String = "1y"): MarketIndexQuote? =
        coroutineScope {
            val encoded = URLEncoder.encode(spec.symbol, Charsets.UTF_8.name())
            val safeRange = range.trim().ifBlank { "1y" }
            val dailyDef = async(Dispatchers.IO) {
                val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=$safeRange"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/2.0")
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    parseYahooIndexChart(spec, json.parseToJsonElement(body))
                }
            }
            val intradayDef = async(Dispatchers.IO) {
                runCatching { fetchIntradaySeries(spec.symbol, interval = "5m", range = "5d") }
                    .getOrDefault(emptyList())
            }
            val daily = dailyDef.await() ?: return@coroutineScope null
            daily.copy(intradayHistory = intradayDef.await())
        }

    fun fetchSingle(spec: MarketIndexSpec, range: String = "1y"): MarketIndexQuote? {
        val encoded = URLEncoder.encode(spec.symbol, Charsets.UTF_8.name())
        val safeRange = range.trim().ifBlank { "1y" }
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=$safeRange"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/2.0")
            .header("Accept", "application/json")
            .build()
        val dailyQuote = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            parseYahooIndexChart(spec, json.parseToJsonElement(body))
        } ?: return null
        val intraday = runCatching { fetchIntradaySeries(spec.symbol, interval = "5m", range = "5d") }
            .getOrDefault(emptyList())
        return dailyQuote.copy(intradayHistory = intraday)
    }

    fun fetchIntradaySeries(symbol: String, interval: String = "5m", range: String = "5d"): List<StockHistoricalPoint> {
        val encoded = URLEncoder.encode(symbol.trim(), Charsets.UTF_8.name())
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=$interval&range=$range"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/2.0")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()
            return parseYahooIntradayPoints(json.parseToJsonElement(body))
        }
    }

    companion object {
        fun parseYahooIndexChart(spec: MarketIndexSpec, payload: JsonElement): MarketIndexQuote? {
            val root = payload as? JsonObject ?: return null
            val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
                ?.firstOrNull() as? JsonObject ?: return null
            val meta = result["meta"] as? JsonObject
            val timestamps = result["timestamp"] as? JsonArray ?: JsonArray(emptyList())
            val closes = ((((result["indicators"] as? JsonObject)?.get("quote")) as? JsonArray)
                ?.firstOrNull() as? JsonObject)
                ?.get("close") as? JsonArray ?: JsonArray(emptyList())

            val byDate = linkedMapOf<LocalDate, Double>()
            val count = minOf(timestamps.size, closes.size)
            for (i in 0 until count) {
                val epoch = (timestamps[i] as? JsonPrimitive)?.content?.toLongOrNull() ?: continue
                val close = (closes[i] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: continue
                if (!close.isFinite() || close <= 0.0) continue
                val date = Instant.ofEpochSecond(epoch).atZone(ZoneOffset.UTC).toLocalDate()
                byDate[date] = close
            }
            val history = byDate.entries
                .sortedBy { it.key }
                .map { (date, close) -> StockHistoricalPoint(date = date, close = close) }

            val price = (meta?.get("regularMarketPrice") as? JsonPrimitive)?.content?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?: history.lastOrNull()?.close
                ?: return null
            val currency = (meta?.get("currency") as? JsonPrimitive)?.content
                ?.trim()
                ?.takeIf { it.isNotBlank() && it != "null" }

            return MarketIndexQuote(
                symbol = spec.symbol,
                shortName = if (spec.shortName == spec.symbol) {
                    (meta?.get("shortName") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: spec.shortName
                } else spec.shortName,
                subtitle = spec.subtitle,
                price = price,
                currency = currency,
                isFx = spec.isFx,
                history = history,
            )
        }

        fun parseYahooIntradayPoints(payload: JsonElement): List<StockHistoricalPoint> {
            val root = payload as? JsonObject ?: return emptyList()
            val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
                ?.firstOrNull() as? JsonObject ?: return emptyList()
            val timestamps = result["timestamp"] as? JsonArray ?: return emptyList()
            val closes = ((((result["indicators"] as? JsonObject)?.get("quote")) as? JsonArray)
                ?.firstOrNull() as? JsonObject)
                ?.get("close") as? JsonArray ?: return emptyList()
            val count = minOf(timestamps.size, closes.size)
            val points = ArrayList<StockHistoricalPoint>(count)
            for (i in 0 until count) {
                val epoch = (timestamps[i] as? JsonPrimitive)?.content?.toLongOrNull() ?: continue
                val close = (closes[i] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: continue
                if (!close.isFinite() || close <= 0.0) continue
                val date = Instant.ofEpochSecond(epoch).atZone(ZoneOffset.UTC).toLocalDate()
                points += StockHistoricalPoint(
                    date = date,
                    close = close,
                    timestampEpochSec = epoch,
                )
            }
            return points.sortedBy { it.timestampEpochSec ?: 0L }
        }
    }
}
