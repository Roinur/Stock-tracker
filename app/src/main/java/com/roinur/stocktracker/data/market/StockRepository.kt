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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class StockRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
    private val avanzaFundClient = AvanzaFundClient(client = client, json = json)
    private val marketIndexClient = MarketIndexClient(client = client, json = json)
    private val valuationHistoryCache = java.util.concurrent.ConcurrentHashMap<String, Map<StockValuationMetric, List<StockHistoricalPoint>>>()
    private val financialHistoryCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, StockFinancialHistory>>()

    internal suspend fun fetchFinancialHistory(rawSymbol: String): StockFinancialHistory? =
        withContext(Dispatchers.IO) {
            val symbol = normalizeSymbol(rawSymbol)
            val now = System.currentTimeMillis()
            financialHistoryCache[symbol]?.takeIf { now - it.first < 60 * 60 * 1000L }?.let { return@withContext it.second }
            val path = stockAnalysisPath(symbol) ?: return@withContext null
            val reported = runCatching {
                parseReportedFinancials(fetchFinancialPage("https://stockanalysis.com/$path/financials/?p=quarterly"))
            }.getOrNull()
            ensureActive()
            if (reported == null) return@withContext null
            val result = runCatching {
                withFinancialEstimates(reported, fetchFinancialPage("https://stockanalysis.com/$path/forecast/"))
            }.getOrElse { reported.copy(forecastLookupFailed = true) }
            ensureActive()
            if (!result.forecastLookupFailed && (financialHistoryCache.size < 60 || symbol in financialHistoryCache.keys)) {
                financialHistoryCache[symbol] = now to result
            }
            result
        }

    private suspend fun fetchFinancialPage(url: String): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/1.0")
            .header("Accept", "text/html").build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(e))
            }
            override fun onResponse(call: Call, response: Response) {
                continuation.resumeWith(runCatching {
                    response.use {
                        if (!it.isSuccessful) throw IOException("Financial source: HTTP " + it.code)
                        it.body?.string().orEmpty()
                    }
                })
            }
        })
    }

    internal suspend fun fetchValuationHistory(rawSymbol: String): Map<StockValuationMetric, List<StockHistoricalPoint>> =
        withContext(Dispatchers.IO) {
            val symbol = normalizeSymbol(rawSymbol)
            valuationHistoryCache[symbol]?.let { return@withContext it }
            val path = stockAnalysisPath(symbol) ?: return@withContext emptyMap()
            val result = runCatching {
                parseStockValuationHistory(getText("https://stockanalysis.com/$path/financials/ratios/?p=quarterly"))
            }.getOrDefault(emptyMap())
            if (result.isNotEmpty() && valuationHistoryCache.size < 60) valuationHistoryCache[symbol] = result
            result
        }

    private fun stockAnalysisPath(symbol: String): String? {
        val yahoo = yahooSymbolForCandidate(symbol)
        val ticker = yahoo.substringBeforeLast(".ST", yahoo).replace('-', '.')
        if (!ticker.matches(Regex("[A-Z0-9.]{1,20}"))) return null
        return when {
            yahoo.endsWith(".ST") -> "quote/sto/$ticker"
            symbol.substringAfterLast('.') in US_EXCHANGE_CODES -> "stocks/${ticker.lowercase(Locale.US)}"
            else -> null
        }
    }

    suspend fun searchMarketIndices(raw: String): List<MarketIndexSpec> = withContext(Dispatchers.IO) {
        val query = raw.trim()
        if (query.length !in 2..80) return@withContext emptyList()
        val matching = MarketIndexCatalog.ALL_INDICES.filter {
            "${it.shortName} ${it.symbol} ${it.subtitle}".contains(query, ignoreCase = true)
        }
        val direct = (marketFxSymbol(query) ?: query.takeIf { it.startsWith("^") || it.endsWith("=X", true) })
            ?.let(MarketIndexCatalog::specForSymbol)
        if (direct != null) {
            val quote = fetchMarketIndexDetail(direct.symbol, range = "5d")
            return@withContext (matching + listOfNotNull(quote?.let { direct.copy(shortName = it.shortName) }))
                .distinctBy { it.symbol }
        }
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val root = runCatching { getJson("https://query1.finance.yahoo.com/v1/finance/search?q=$encoded") as? JsonObject }.getOrNull()
        val remote = (root?.get("quotes") as? JsonArray).orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val type = obj.stringAt("quoteType")?.uppercase(Locale.US)
            if (type != "INDEX" && type != "CURRENCY") return@mapNotNull null
            val spec = obj.stringAt("symbol")?.let(MarketIndexCatalog::specForSymbol) ?: return@mapNotNull null
            if (spec.shortName == spec.symbol) spec.copy(shortName = obj.stringAt("shortname", "longname") ?: spec.shortName) else spec
        }
        (matching + remote).distinctBy { it.symbol }.take(12)
    }

    suspend fun fetchMarketIndices(
        specs: List<MarketIndexSpec> = MarketIndexCatalog.DEFAULT_INDICES,
    ): List<MarketIndexQuote> = withContext(Dispatchers.IO) {
        marketIndexClient.fetchAllParallel(specs)
    }

    suspend fun fetchMarketIndexDetail(
        symbol: String,
        range: String = "5y",
    ): MarketIndexQuote? = withContext(Dispatchers.IO) {
        val spec = MarketIndexCatalog.specForSymbol(symbol) ?: MarketIndexSpec(
            symbol = symbol.trim(),
            shortName = symbol.trim(),
            subtitle = "Market Index",
            isFx = symbol.trim().endsWith("=X", ignoreCase = true),
        )
        runCatching { marketIndexClient.fetchSingle(spec, range = range) }.getOrNull()
    }

    data class StockQuickQuote(
        val symbol: String,
        val price: Double,
        val changePercent: Double?,
        val lastUpdateEpochSec: Long?,
        val latestPoint: StockHistoricalPoint?,
        val currency: String? = null,
        val intraday5mPoints: List<StockHistoricalPoint> = emptyList(),
        val fundPriceDate: LocalDate? = null,
        val fundSnapshot: StockSnapshot? = null,
    )

    private data class YahooChartSnapshot(
        val price: Double?,
        val changePercent: Double?,
        val lastUpdateEpochSec: Long?,
        val exchange: String?,
        val currency: String?,
        val longName: String?,
        val history: List<StockHistoricalPoint>,
    )

    private data class StockAnalysisSnapshot(
        val name: String?,
        val exchange: String?,
        val sector: String?,
        val industry: String?,
        val trailingPeRatio: Double?,
        val forwardPeRatio: Double?,
        val pegRatio: Double?,
        val psRatio: Double?,
        val analystTargetOneYear: Double?,
        val dividendPerShare: Double?,
        val exDividendDate: LocalDate?,
        val earningsDate: LocalDate?,
    )

    private data class SnapshotFetchBundle(
        val fundamentals: JsonObject?,
        val yahooSummary: JsonObject?,
        val yahooChart: YahooChartSnapshot?,
        val dividendHistory: List<StockDividendEvent>,
        val earningsHistory: List<StockEarningsEvent>,
        val stockAnalysis: StockAnalysisSnapshot?,
        val quote: JsonObject?,
        val eodHistory: List<StockHistoricalPoint>,
    )

    suspend fun search(rawQuery: String): Result<List<StockSearchResult>> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return@withContext Result.success(emptyList())
        }
        if (looksLikeIsin(query)) {
            runCatching { fetchDirectFundSnapshotByIsin(query) }
                .getOrNull()
                ?.let { snapshot ->
                    return@withContext Result.success(
                        listOf(
                            StockSearchResult(
                                symbol = snapshot.symbol,
                                displaySymbol = snapshot.displaySymbol,
                                name = snapshot.name
                            )
                        )
                    )
                }
        }

        runCatching {
            val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
            val endpoint = "$BASE_URL/search/$encoded?api_token=$TOKEN&fmt=json"
            coroutineScope {
                val eodDeferred = async {
                    runCatching {
                        val payload = getJson(endpoint)
                        val array = payload as? JsonArray ?: JsonArray(emptyList())
                        array.mapNotNull { item ->
                            val obj = item as? JsonObject ?: return@mapNotNull null
                            val code = obj.stringAt("Code") ?: obj.stringAt("code") ?: return@mapNotNull null
                            val exchange = obj.stringAt("Exchange") ?: obj.stringAt("exchange")
                            val name = obj.stringAt("Name") ?: obj.stringAt("name") ?: code
                            val symbol = buildCanonicalSymbol(code, exchange)
                            StockSearchResult(
                                symbol = symbol,
                                displaySymbol = code.uppercase(Locale.US),
                                name = name.trim().ifBlank { code.uppercase(Locale.US) },
                            )
                        }
                    }.getOrDefault(emptyList())
                }
                val yahooDeferred = async {
                    runCatching { fetchYahooLookupResults(query) }.getOrDefault(emptyList())
                }
                val avanzaFundDeferred = async {
                    runCatching { avanzaFundClient.searchFunds(query, maxResults = 5) }.getOrDefault(emptyList())
                }
                val openFigiDeferred = async {
                    if (looksLikeIsin(query)) {
                        runCatching { fetchOpenFigiLookupResults(query) }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
                val rows = (
                    yahooDeferred.await() +
                        avanzaFundDeferred.await() +
                        eodDeferred.await() +
                        openFigiDeferred.await()
                    ).distinctBy { it.symbol.uppercase(Locale.US) }

                if (rows.isNotEmpty()) {
                    Result.success(rows)
                } else {
                    Result.success(fallbackSearchResults(query))
                }
            }
        }.getOrElse {
            Result.success(fallbackSearchResults(query))
        }
    }

    suspend fun fetchIntradayPoints(
        rawSymbol: String,
        interval: String = "5m",
        range: String = "5d",
    ): List<StockHistoricalPoint> = withContext(Dispatchers.IO) {
        val cleaned = rawSymbol.trim()
        if (cleaned.isBlank() || looksLikeIsin(cleaned) || looksLikeYahooFundTicker(cleaned)) {
            return@withContext emptyList()
        }
        val yahooTicker = if (cleaned.startsWith("^") || cleaned.endsWith("=X", ignoreCase = true)) {
            cleaned.uppercase(Locale.US)
        } else {
            yahooSymbolForCandidate(normalizeSymbol(cleaned))
        }
        runCatching {
            marketIndexClient.fetchIntradaySeries(yahooTicker, interval = interval, range = range)
        }.getOrDefault(emptyList())
    }

    private val extendedLocks = Array(8) { kotlinx.coroutines.sync.Mutex() }
    private val extendedCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, StockExtendedQuote?>>()

    internal suspend fun fetchExtendedQuote(rawSymbol: String): StockExtendedQuote? = withContext(Dispatchers.IO) {
        val symbol = normalizeSymbol(rawSymbol)
        val ticker = yahooSymbolForCandidate(symbol)
        if (isCashSymbol(symbol) || looksLikeIsin(symbol) || looksLikeYahooFundTicker(symbol) ||
            !ticker.matches(Regex("[A-Z][A-Z0-9-]{0,11}"))
        ) return@withContext null
        val lock = extendedLocks[(ticker.hashCode() and Int.MAX_VALUE) % extendedLocks.size]
        lock.lock()
        try {
            val now = System.currentTimeMillis() / 1000
            val cached = extendedCache[ticker]
            if (cached != null && now - cached.first in 0..59 &&
                (cached.second?.validUntilEpochSeconds ?: Long.MAX_VALUE) > now
            ) return@withContext cached.second
            val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$ticker?interval=5m&range=5d&includePrePost=true"
            val quote = try {
                parseStockExtendedQuote(getJson(endpoint), System.currentTimeMillis() / 1000)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (extendedCache.size >= 128) extendedCache.entries.removeIf { now - it.value.first >= 60 }
            if (extendedCache.size < 128) extendedCache[ticker] = now to quote
            quote
        } finally {
            lock.unlock()
        }
    }

    suspend fun fetchQuickQuote(rawSymbol: String): StockQuickQuote? = withContext(Dispatchers.IO) {
        val normalized = normalizeSymbol(rawSymbol)
        if (looksLikeIsin(normalized)) {
            val snap = runCatching { fetchDirectFundSnapshotByIsin(normalized) }.getOrNull()
                ?: try {
                    fetchSnapshot(normalized).getOrNull()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                ?: return@withContext null
            val navDate = snap.fundNavDate()
            val nowEpoch = snap.lastUpdateEpochSec ?: (System.currentTimeMillis() / 1000L)
            val normalizedSnap = snap.copy(symbol = normalized, lastUpdateEpochSec = nowEpoch)
            return@withContext StockQuickQuote(
                symbol = normalized,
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
        if (looksLikeYahooFundTicker(normalized)) {
            val snap = runCatching { fetchDirectFundSnapshotByYahooTicker(normalized) }.getOrNull()
                ?: try {
                    fetchSnapshot(normalized).getOrNull()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                ?: return@withContext null
            val navDate = snap.fundNavDate()
            val nowEpoch = snap.lastUpdateEpochSec ?: (System.currentTimeMillis() / 1000L)
            val normalizedSnap = snap.copy(symbol = normalized, lastUpdateEpochSec = nowEpoch)
            return@withContext StockQuickQuote(
                symbol = normalized,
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
        val yahooTicker = yahooSymbolForCandidate(normalized)
        val encodedTicker = URLEncoder.encode(yahooTicker, Charsets.UTF_8.name())
        val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$encodedTicker?interval=5m&range=5d"
        val root = runCatching { getJson(endpoint) as? JsonObject }.getOrNull() ?: return@withContext null
        val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject ?: return@withContext null
        val meta = result["meta"] as? JsonObject ?: return@withContext null
        val intradayPts = MarketIndexClient.parseYahooIntradayPoints(root)
        val lastPoint = intradayPts.lastOrNull()
        val livePrice = meta.doubleAt("regularMarketPrice")?.takeIf { it.isFinite() && it > 0.0 }
            ?: lastPoint?.close
            ?: return@withContext null
        val latestDate = lastPoint?.date
        val prevDayClose = if (latestDate != null) {
            intradayPts.lastOrNull { it.date.isBefore(latestDate) }?.close
        } else {
            null
        }
        val prevClose = meta.doubleAt("regularMarketPreviousClose")?.takeIf { it.isFinite() && it > 0.0 }
            ?: prevDayClose
            ?: meta.doubleAt("previousClose")?.takeIf { it.isFinite() && it > 0.0 }
            ?: meta.doubleAt("chartPreviousClose")?.takeIf { it.isFinite() && it > 0.0 }
        val changePct = if (prevClose != null && prevClose > 0.0) {
            ((livePrice - prevClose) / prevClose) * 100.0
        } else {
            null
        }
        val marketTime = meta.longAt("regularMarketTime") ?: (System.currentTimeMillis() / 1000L)
        val todayUtc = LocalDate.ofEpochDay(marketTime / 86_400L)
        StockQuickQuote(
            symbol = normalized,
            price = livePrice,
            changePercent = changePct,
            lastUpdateEpochSec = marketTime,
            latestPoint = StockHistoricalPoint(date = todayUtc, close = livePrice),
            currency = meta.stringAt("currency"),
            intraday5mPoints = intradayPts,
        )
    }

    suspend fun fetchSnapshot(rawSymbol: String): Result<StockSnapshot> = withContext(Dispatchers.IO) {
        val directFundSnapshot = when {
            looksLikeIsin(rawSymbol) -> runCatching { fetchDirectFundSnapshotByIsin(rawSymbol) }.getOrNull()
            looksLikeYahooFundTicker(rawSymbol) -> runCatching { fetchDirectFundSnapshotByYahooTicker(rawSymbol) }.getOrNull()
            else -> null
        }
        if (directFundSnapshot != null && directFundSnapshot.history.size >= 2) {
            return@withContext Result.success(directFundSnapshot)
        }
        val candidates = resolveSnapshotCandidates(rawSymbol)
        if (candidates.isEmpty()) {
            if (directFundSnapshot != null) {
                return@withContext Result.success(directFundSnapshot)
            }
            return@withContext Result.failure(
                IllegalStateException(
                    if (looksLikeIsin(rawSymbol)) {
                        "Could not resolve ISIN ${rawSymbol.trim()}."
                    } else {
                        "No candidate symbol resolved for $rawSymbol"
                    }
                )
            )
        }
        var lastError: Throwable? = null

        for (candidate in candidates) {
            try {
                val encodedSymbol = URLEncoder.encode(candidate, Charsets.UTF_8.name())
                val yahooSymbol = yahooSymbolForCandidate(candidate)
                val today = LocalDate.now(ZoneOffset.UTC)
                val from = today.minusYears(5)
                val (fundamentals, yahooSummary, yahooChart, dividendHistory, nasdaqEarnings, stockAnalysis, quote, eodHistory) = coroutineScope {
                    val fundamentalsDef = async {
                        runCatching {
                            getJson("$BASE_URL/fundamentals/$encodedSymbol?api_token=$TOKEN&fmt=json") as? JsonObject
                        }.getOrNull()
                    }
                    val yahooSummaryDef = async {
                        runCatching { fetchYahooQuoteSummary(yahooSymbol) }.getOrNull()
                    }
                    val yahooChartDef = async {
                        runCatching { fetchYahooChart(yahooSymbol) }.getOrNull()
                    }
                    val dividendHistoryDef = async {
                        runCatching { fetchYahooDividendHistory(yahooSymbol) }.getOrDefault(emptyList())
                    }
                    val earningsHistoryDef = async {
                        runCatching { fetchNasdaqEarningsHistory(yahooSymbol) }.getOrDefault(emptyList())
                    }
                    val stockAnalysisDef = async {
                        runCatching { fetchStockAnalysisSnapshot(yahooSymbol) }.getOrNull()
                    }
                    val quoteDef = async {
                        runCatching {
                            getJson("$BASE_URL/real-time/$encodedSymbol?api_token=$TOKEN&fmt=json") as? JsonObject
                        }.getOrNull()
                    }
                    val eodHistoryDef = async {
                        runCatching {
                            parseHistory(
                                getJson("$BASE_URL/eod/$encodedSymbol?api_token=$TOKEN&fmt=json&period=d&from=$from&to=$today")
                            )
                        }.getOrDefault(emptyList())
                    }
                    SnapshotFetchBundle(
                        fundamentals = fundamentalsDef.await(),
                        yahooSummary = yahooSummaryDef.await(),
                        yahooChart = yahooChartDef.await(),
                        dividendHistory = dividendHistoryDef.await(),
                        earningsHistory = earningsHistoryDef.await(),
                        stockAnalysis = stockAnalysisDef.await(),
                        quote = quoteDef.await(),
                        eodHistory = eodHistoryDef.await(),
                    )
                }
                val earningsHistory = mergeEarningsHistory(
                    primary = nasdaqEarnings,
                    secondary = parseEodEarningsHistory(fundamentals),
                )

                val yahooHistory = yahooChart?.history.orEmpty()
                val history = if (yahooHistory.size >= eodHistory.size && yahooHistory.isNotEmpty()) {
                    yahooHistory
                } else {
                    eodHistory.ifEmpty { yahooHistory }
                }

                val price = yahooChart?.price?.takeIf { it.isFinite() && it > 0.0 }
                    ?: quote?.doubleAt("close")
                    ?: quote?.doubleAt("adjusted_close")
                    ?: history.lastOrNull()?.close
                    ?: error("Missing quote close price")

                val resolvedSymbol = quote?.stringAt("code")
                    ?: quote?.stringAt("symbol")
                    ?: candidate
                val displaySymbol = resolvedSymbol.substringBefore(".").uppercase(Locale.US)
                val displayName = fundamentals?.stringAt("General", "Name")
                    ?: yahooSummary?.stringAt("price", "longName")
                    ?: yahooSummary?.stringAt("price", "shortName")
                    ?: yahooChart?.longName
                    ?: stockAnalysis?.name
                    ?: fundamentals?.stringAt("General", "Code")
                    ?: displaySymbol
                val logoUrl = resolveLogoUrl(
                    displaySymbol = displaySymbol,
                    candidateSymbol = candidate,
                    resolvedSymbol = resolvedSymbol,
                    companyName = displayName,
                    fundamentals = fundamentals,
                    yahooSummary = yahooSummary
                )
                val sector = fundamentals?.stringAt("General", "Sector")?.trim().orEmpty().ifBlank { null }
                    ?: yahooSummary?.stringAt("assetProfile", "sector")?.trim().orEmpty().ifBlank { null }
                    ?: stockAnalysis?.sector
                val industry = fundamentals?.stringAt("General", "Industry")?.trim().orEmpty().ifBlank { null }
                    ?: yahooSummary?.stringAt("assetProfile", "industry")?.trim().orEmpty().ifBlank { null }
                    ?: stockAnalysis?.industry
                val country = fundamentals?.stringAt("General", "CountryName")?.trim().orEmpty().ifBlank { null }
                    ?: fundamentals?.stringAt("General", "Country")?.trim().orEmpty().ifBlank { null }
                    ?: if (isSwedishCandidate(candidate, exchange = null)) "Sweden" else null
                val exchange = fundamentals?.stringAt("General", "Exchange")?.trim().orEmpty()
                    .ifBlank {
                        yahooSummary?.stringAt("price", "exchangeName")?.trim().orEmpty()
                            .ifBlank {
                                yahooChart?.exchange?.trim().orEmpty()
                                    .ifBlank {
                                        stockAnalysis?.exchange?.trim().orEmpty()
                                            .ifBlank { quote?.stringAt("exchange")?.trim().orEmpty().ifBlank { null } }
                                    }
                            }
                    }
                    ?.ifBlank { null }
                    ?.let { resolvedExchange ->
                        when {
                            resolvedExchange.equals("Stockholm", ignoreCase = true) ||
                                resolvedExchange.equals("Stockholm Exchange", ignoreCase = true) ||
                                resolvedExchange.equals("OMX Stockholm", ignoreCase = true) ||
                                resolvedExchange.equals("XSTO", ignoreCase = true) -> "ST"
                            else -> resolvedExchange
                        }
                    }
                val currency = fundamentals?.stringAt("General", "CurrencyCode")?.trim().orEmpty()
                    .ifBlank {
                        yahooSummary?.stringAt("price", "currency")?.trim().orEmpty()
                            .ifBlank {
                                yahooChart?.currency?.trim().orEmpty()
                                    .ifBlank { fundamentals?.stringAt("General", "CurrencyName")?.trim().orEmpty().ifBlank { null } }
                            }
                    }

                val snapshot = StockSnapshot(
                    symbol = normalizeSymbol(resolvedSymbol),
                    displaySymbol = displaySymbol,
                    name = displayName,
                    logoUrl = logoUrl,
                    price = price,
                    changePercent = yahooChart?.changePercent ?: quote?.doubleAt("change_p") ?: historyChangePercent(history),
                    trailingPeRatio = fundamentals?.doubleAt("Valuation", "TrailingPE")
                        ?: fundamentals?.doubleAt("Highlights", "PERatio")
                        ?: stockAnalysis?.trailingPeRatio,
                    forwardPeRatio = fundamentals?.doubleAt("Valuation", "ForwardPE")
                        ?: stockAnalysis?.forwardPeRatio,
                    pegRatio = parseEodPegRatio(fundamentals)
                        ?: stockAnalysis?.pegRatio,
                    psRatio = fundamentals?.doubleAt("Valuation", "PriceSalesTTM")
                        ?: stockAnalysis?.psRatio,
                    analystTargetOneYear = fundamentals?.doubleAt("AnalystRatings", "TargetPrice")
                        ?: stockAnalysis?.analystTargetOneYear,
                    lastUpdateEpochSec = yahooChart?.lastUpdateEpochSec ?: quote?.longAt("timestamp"),
                    sector = sector,
                    industry = industry,
                    country = country,
                    exchange = exchange,
                    currency = currency,
                    dividendPerShare = fundamentals?.doubleAt("SplitsDividends", "ForwardAnnualDividendRate")
                        ?: fundamentals?.doubleAt("Highlights", "DividendShare")
                        ?: stockAnalysis?.dividendPerShare,
                    exDividendDate = fundamentals?.stringAt("SplitsDividends", "ExDividendDate")?.toLocalDateCompat()
                        ?: stockAnalysis?.exDividendDate,
                    earningsDate = fundamentals?.stringAt("Earnings", "NextEarningsDate")?.toLocalDateCompat()
                        ?: fundamentals?.stringAt("UpcomingEvents", "EarningsDate")?.toLocalDateCompat()
                        ?: stockAnalysis?.earningsDate,
                    history = history,
                    dividendHistory = dividendHistory,
                    earningsHistory = earningsHistory,
                )
                val finalSnapshot = if (directFundSnapshot != null && looksLikeIsin(rawSymbol)) {
                    snapshot.copy(
                        symbol = directFundSnapshot.symbol,
                        displaySymbol = directFundSnapshot.displaySymbol,
                        name = directFundSnapshot.name.ifBlank { snapshot.name },
                        price = directFundSnapshot.price.takeIf { it > 0.0 } ?: snapshot.price,
                        changePercent = directFundSnapshot.changePercent ?: snapshot.changePercent,
                        sector = directFundSnapshot.sector ?: snapshot.sector,
                        industry = directFundSnapshot.industry ?: snapshot.industry,
                        country = directFundSnapshot.country ?: snapshot.country,
                        exchange = directFundSnapshot.exchange ?: snapshot.exchange,
                        currency = directFundSnapshot.currency ?: snapshot.currency,
                        earningsDate = directFundSnapshot.earningsDate ?: snapshot.earningsDate,
                        history = directFundSnapshot.history.ifEmpty { snapshot.history },
                    )
                } else {
                    snapshot
                }
                return@withContext Result.success(finalSnapshot)
            } catch (t: Throwable) {
                lastError = t
            }
        }

        if (directFundSnapshot != null) {
            return@withContext Result.success(directFundSnapshot)
        }

        if (!looksLikeIsin(rawSymbol)) {
            runCatching {
                fetchFromStooq(candidates.first().substringBefore("."))
            }.onSuccess {
                return@withContext Result.success(it)
            }.onFailure {
                lastError = it
            }
        }

        Result.failure(lastError ?: IllegalStateException("No candidate symbol resolved for $rawSymbol"))
    }

    private suspend fun resolveSnapshotCandidates(rawSymbol: String): List<String> {
        val cleaned = rawSymbol.trim().uppercase(Locale.US)
        if (!looksLikeIsin(cleaned)) {
            return symbolCandidates(cleaned)
        }
        val resolved = buildList {
            add("$cleaned.EUFUND")
            addAll(
                runCatching { fetchOpenFigiLookupResults(cleaned) }
                    .getOrDefault(emptyList())
                    .map { it.symbol }
            )
            addAll(
                runCatching { search(cleaned).getOrDefault(emptyList()) }
                    .getOrDefault(emptyList())
                    .map { it.symbol }
            )
        }.filter { candidate ->
            val display = displayTicker(candidate)
            display.isNotBlank() && !display.equals(cleaned, ignoreCase = true)
        }.flatMap(::symbolCandidates)
            .distinct()
        return resolved
    }

    private fun fetchYahooLookupResults(rawQuery: String): List<StockSearchResult> {
        val query = rawQuery.trim()
        if (query.isBlank()) return emptyList()
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val root = getJson("https://query1.finance.yahoo.com/v1/finance/search?q=$encoded") as? JsonObject
            ?: return emptyList()
        val quotes = root["quotes"] as? JsonArray ?: return emptyList()
        return quotes.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val quoteType = obj.stringAt("quoteType")?.trim()?.uppercase(Locale.US)
            if (quoteType != null && quoteType !in setOf("EQUITY", "ETF", "MUTUALFUND", "INDEX")) {
                return@mapNotNull null
            }
            val symbol = obj.stringAt("symbol")?.trim().orEmpty()
            if (symbol.isBlank()) return@mapNotNull null
            val exchange = obj.stringAt("exchange") ?: obj.stringAt("exchDisp")
            val canonical = buildCanonicalSymbol(symbol, exchange)
            val displayName = resolveYahooLookupDisplayName(
                symbol = symbol,
                canonical = canonical,
                quoteType = quoteType,
                shortName = obj.stringAt("shortname"),
                longName = obj.stringAt("longname"),
                fallbackName = obj.stringAt("name"),
            )
            StockSearchResult(
                symbol = canonical,
                displaySymbol = displayTicker(canonical),
                name = displayName,
            )
        }.distinctBy { it.symbol }
    }

    private fun fetchOpenFigiLookupResults(rawIsin: String): List<StockSearchResult> {
        val isin = rawIsin.trim().uppercase(Locale.US)
        if (!looksLikeIsin(isin)) return emptyList()
        val payload = postJson(
            url = "https://api.openfigi.com/v3/mapping",
            body = """[{"idType":"ID_ISIN","idValue":"$isin"}]"""
        ) as? JsonArray ?: return emptyList()
        val mapping = payload.firstOrNull() as? JsonObject ?: return emptyList()
        val data = mapping["data"] as? JsonArray ?: return emptyList()
        return data.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val ticker = obj.stringAt("ticker")?.trim().orEmpty()
            if (ticker.isBlank()) return@mapNotNull null
            val exchange = obj.stringAt("exchCode")
                ?: obj.stringAt("micCode")
                ?: if (isin.startsWith("SE", ignoreCase = true)) "ST" else null
            val canonical = buildCanonicalSymbol(ticker, exchange)
            val display = displayTicker(canonical)
            if (display.isBlank()) return@mapNotNull null
            val name = obj.stringAt("name")
                ?: obj.stringAt("securityDescription")
                ?: display
            StockSearchResult(
                symbol = canonical,
                displaySymbol = display,
                name = name.trim().ifBlank { display }
            )
        }.distinctBy { it.symbol }
    }

    private fun fetchDirectFundSnapshotByIsin(rawIsin: String): StockSnapshot? {
        val avanzaSnapshot = runCatching { avanzaFundClient.fetchFundSnapshotByIsin(rawIsin) }.getOrNull()
        val today = LocalDate.now()
        val avanzaNavDate = avanzaSnapshot?.fundNavDate(today)
        val avanzaCompleteAndCurrent = avanzaSnapshot != null &&
            avanzaSnapshot.history.size >= 2 &&
            avanzaSnapshot.changePercent != null &&
            avanzaNavDate != null &&
            !avanzaNavDate.isBefore(today)
        if (avanzaCompleteAndCurrent) {
            return avanzaSnapshot
        }
        val lfSnapshot = runCatching { fetchLfFundSnapshotByIsin(rawIsin) }.getOrNull()
        return mergeFundSnapshots(primary = avanzaSnapshot, fallback = lfSnapshot)
    }

    private fun fetchDirectFundSnapshotByYahooTicker(rawSymbol: String): StockSnapshot? {
        val normalized = normalizeSymbol(rawSymbol)
        val display = displayTicker(normalized)
        fun isUsableFundName(candidate: String?): Boolean {
            val cleaned = candidate?.trim().orEmpty()
            return cleaned.isNotBlank() &&
                !cleaned.equals(normalized, ignoreCase = true) &&
                !cleaned.equals(display, ignoreCase = true)
        }
        val lookupHits = runCatching { fetchYahooLookupResults(normalized) }.getOrDefault(emptyList())
        val exactHit = lookupHits.firstOrNull {
            it.symbol.equals(normalized, ignoreCase = true) && isUsableFundName(it.name)
        }
        val resolvedName = (exactHit ?: lookupHits.firstOrNull { isUsableFundName(it.name) })?.name
            ?: runCatching { fetchYahooChart(normalized)?.longName }.getOrNull()?.takeIf(::isUsableFundName)
            ?: return null
        val fundMatches = runCatching { avanzaFundClient.searchFunds(resolvedName, maxResults = 4) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.name.equals(resolvedName, ignoreCase = true) }
        for (match in fundMatches) {
            if (!looksLikeIsin(match.symbol)) continue
            val snap = fetchDirectFundSnapshotByIsin(match.symbol)
            if (snap != null) {
                return snap.copy(symbol = normalized)
            }
        }
        return null
    }

    internal fun mergeFundSnapshots(
        primary: StockSnapshot?,
        fallback: StockSnapshot?,
    ): StockSnapshot? {
        if (primary == null) return fallback
        if (fallback == null) return primary
        val primaryDate = primary.fundNavDate()
        val fallbackDate = fallback.fundNavDate()
        val fallbackFresher = fallbackDate != null &&
            fallback.price.isFinite() &&
            fallback.price > 0.0 &&
            (primaryDate == null || fallbackDate.isAfter(primaryDate))
        val preferred = if (fallbackFresher) fallback else primary
        val secondary = if (fallbackFresher) primary else fallback
        val preferredDate = if (fallbackFresher) fallbackDate else primaryDate
        val secondaryDate = if (fallbackFresher) primaryDate else fallbackDate
        val sameCurrency = preferred.currency == null ||
            secondary.currency == null ||
            preferred.currency.equals(secondary.currency, ignoreCase = true)
        val mergedHistory = if (sameCurrency) {
            mergeFundHistoryByDate(
                base = secondary.history,
                overlay = preferred.history,
            )
        } else {
            preferred.history.ifEmpty { secondary.history }
        }
        val derivedFromHistory = if (
            sameCurrency &&
            preferredDate != null &&
            mergedHistory.lastOrNull()?.date == preferredDate
        ) {
            historyChangePercent(mergedHistory)
        } else {
            null
        }
        val secondaryChangeIfCompatible = if (sameCurrency && preferredDate == secondaryDate) {
            secondary.changePercent
        } else {
            null
        }
        val resolvedChangePercent = preferred.changePercent
            ?: derivedFromHistory
            ?: secondaryChangeIfCompatible
        return preferred.copy(
            symbol = primary.symbol,
            displaySymbol = primary.displaySymbol.ifBlank { fallback.displaySymbol },
            name = primary.name.ifBlank { fallback.name },
            logoUrl = primary.logoUrl?.takeIf { it.isNotBlank() }
                ?: fallback.logoUrl?.takeIf { it.isNotBlank() }
                ?: resolveKnownFundLogoUrl(
                    name = primary.name.ifBlank { fallback.name },
                    manager = primary.industry ?: fallback.industry,
                    symbol = primary.symbol,
                ),
            price = preferred.price.takeIf { it.isFinite() && it > 0.0 } ?: secondary.price,
            changePercent = resolvedChangePercent,
            lastUpdateEpochSec = listOfNotNull(preferred.lastUpdateEpochSec, secondary.lastUpdateEpochSec).maxOrNull(),
            sector = primary.sector ?: fallback.sector,
            industry = primary.industry ?: fallback.industry,
            country = primary.country ?: fallback.country,
            exchange = primary.exchange ?: fallback.exchange,
            currency = preferred.currency ?: secondary.currency,
            earningsDate = preferredDate ?: secondaryDate,
            history = mergedHistory,
        )
    }

    private fun mergeFundHistoryByDate(
        base: List<StockHistoricalPoint>,
        overlay: List<StockHistoricalPoint>,
    ): List<StockHistoricalPoint> {
        if (base.isEmpty()) return overlay
        if (overlay.isEmpty()) return base
        val byDate = linkedMapOf<LocalDate, StockHistoricalPoint>()
        base.forEach { byDate[it.date] = it }
        overlay.forEach { byDate[it.date] = it }
        return byDate.values.sortedBy(StockHistoricalPoint::date)
    }

    private fun fetchLfFundSnapshotByIsin(rawIsin: String): StockSnapshot? {
        val isin = rawIsin.trim().uppercase(Locale.US)
        if (!looksLikeIsin(isin)) return null
        val (rawHistory, seriesCurrency) = runCatching { fetchLfFundHistoryWithCurrency(isin) }
            .getOrDefault(emptyList<StockHistoricalPoint>() to null)
        val html = runCatching { getText("https://lf.fondlista.se/sv/1/details/$isin") }.getOrDefault("")
        val lines = if (html.isNotBlank()) htmlToPlainLines(html) else emptyList()
        val rawTitle = if (html.isNotBlank()) extractHtmlTitle(html) else null
        val name = rawTitle
            ?.takeUnless { it.equals("Fondlistan", ignoreCase = true) || it.isBlank() }
            ?: lines.firstOrNull {
                it.isNotBlank() &&
                    !it.equals("Tillbaka till fondlistan", ignoreCase = true) &&
                    !it.equals("Fondlistan", ignoreCase = true)
            }
            ?: if (rawHistory.isNotEmpty()) isin else return null
        val price = lines.valueAfterLabel("Kurs")
            ?.toLocalizedDouble()
            ?: rawHistory.lastOrNull()?.close
            ?: return null
        val currency = lines.valueAfterLabel("Basvaluta")
            ?.trim()
            ?.uppercase(Locale.US)
            ?.ifBlank { null }
            ?: seriesCurrency
            ?: historyCurrencyFromLfHistory(rawHistory)
            ?: "SEK"
        val fundType = lines.valueAfterLabel("Fondtyp")
        val managerValue = lines.valueAfterLabel("Förvaltare")
        val asOfDate = lines.valueAfterLabel("Datum")?.toLocalDateCompat()
            ?: rawHistory.lastOrNull()?.date
        val history = AvanzaFundClient.reconcileFundNavHistory(
            history = rawHistory,
            navDate = asOfDate,
            resolvedPrice = price,
            changePercent = null,
            scaledByLatestNav = false,
        )
        return StockSnapshot(
            symbol = isin,
            displaySymbol = isin,
            name = name.trim(),
            logoUrl = resolveKnownFundLogoUrl(
                name = name.trim(),
                manager = managerValue?.trim(),
                symbol = isin,
            ) ?: LF_FUND_LOGO_URL,
            price = price,
            changePercent = historyChangePercent(history),
            trailingPeRatio = null,
            forwardPeRatio = null,
            pegRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = System.currentTimeMillis() / 1000L,
            sector = fundType?.trim(),
            industry = managerValue?.trim(),
            country = "Sweden",
            exchange = "Fund",
            currency = currency,
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = asOfDate ?: history.lastOrNull()?.date,
            history = history,
            dividendHistory = emptyList(),
        )
    }

    private fun fetchLfFundHistoryWithCurrency(isin: String): Pair<List<StockHistoricalPoint>, String?> {
        val root = getJson(
            url = "$LF_BACKEND_URL/api/universe/time-series?isin=$isin&dateId=maxSinceInception&webId=1&startDate=&endDate=",
            headers = lfBackendHeaders()
        ) as? JsonObject ?: return emptyList<StockHistoricalPoint>() to null
        val rows = root["timeSeries"] as? JsonArray ?: return emptyList<StockHistoricalPoint>() to null
        var detectedCurrency: String? = null
        val points = rows.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            if (detectedCurrency == null) {
                detectedCurrency = obj.stringAt("currency")?.trim()?.uppercase(Locale.US)?.ifBlank { null }
            }
            val date = obj.stringAt("endDate")
                ?.substringBefore("T")
                ?.toLocalDateCompat()
                ?: return@mapNotNull null
            val close = obj.doubleAt("price") ?: return@mapNotNull null
            if (close.isFinite() && close > 0.0) {
                StockHistoricalPoint(date = date, close = close)
            } else {
                null
            }
        }.sortedBy(StockHistoricalPoint::date)
        return points to detectedCurrency
    }

    private fun historyCurrencyFromLfHistory(history: List<StockHistoricalPoint>): String? {
        return if (history.isEmpty()) null else "SEK"
    }

    private fun lfBackendHeaders(): Map<String, String> {
        return mapOf(
            "Content-Type" to "application/json",
            "Accept" to "application/json, text/plain, */*",
            "Accept-Language" to "sv",
            "X-Domain" to "https://lf.fondlista.se",
            "Referer" to "https://lf.fondlista.se/"
        )
    }

    fun buildPortfolioSummary(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        transactions: List<StockTransaction> = emptyList(),
    ): StockPortfolioSummary {
        val dividendHistoryByHoldingId = holdings.associate { holding ->
            holding.id to snapshots[normalizeSymbol(holding.symbol)]?.dividendHistory.orEmpty()
        }
        val metricsByHoldingId = buildHoldingMetrics(transactions, dividendHistoryByHoldingId)
        return buildPortfolioSummaryFromMetrics(
            holdings = holdings,
            snapshots = snapshots,
            metricsByHoldingId = metricsByHoldingId,
        )
    }

    internal fun buildPortfolioSummaryFromMetrics(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        metricsByHoldingId: Map<Int, StockHoldingMetrics>,
    ): StockPortfolioSummary {
        val positions = holdings.map { holding ->
            val normalized = normalizeSymbol(holding.symbol)
            val snapshot = snapshots[normalized]
            val metrics = metricsByHoldingId[holding.id]
            val resolvedShares = metrics?.shares ?: holding.shares
            val resolvedAverageCost = metrics?.averageCost ?: holding.buyPrice
            val currentPrice = snapshot?.price ?: resolvedAverageCost
            val currentValue = currentPrice * resolvedShares
            val costBasis = (metrics?.costBasis ?: (resolvedAverageCost * resolvedShares)).coerceAtLeast(0.0)
            StockPositionSummary(
                holding = holding.copy(
                    shares = resolvedShares,
                    buyPrice = resolvedAverageCost
                ),
                snapshot = snapshot,
                currentValue = currentValue,
                costBasis = costBasis,
                unrealizedPnL = currentValue - costBasis,
                realizedPnL = metrics?.realizedPnL ?: 0.0,
                dividendIncome = metrics?.dividendIncome ?: 0.0,
            )
        }
        return StockPortfolioSummary(
            positions = positions,
            totalValue = positions.sumOf { it.currentValue },
            totalCostBasis = positions.sumOf { it.costBasis },
            totalUnrealizedPnL = positions.sumOf { it.unrealizedPnL },
            totalRealizedPnL = positions.sumOf { it.realizedPnL },
            totalDividendIncome = positions.sumOf { it.dividendIncome },
        )
    }

    fun buildPortfolioHistory(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        transactions: List<StockTransaction> = emptyList(),
        preferredCurrency: String? = null,
        exchangeRates: Map<String, Double> = emptyMap(),
        historicalExchangeRates: Map<String, List<StockHistoricalPoint>> = emptyMap(),
    ): List<StockPortfolioPoint> {
        return StockPortfolioValuationEngine.buildPortfolioReturnHistory(
            holdings = holdings,
            snapshots = snapshots,
            transactions = transactions,
            preferredCurrency = preferredCurrency,
            converter = StockCurrencyConverter(exchangeRates, historicalExchangeRates),
        )
    }

    private fun fetchFromStooq(baseTicker: String): StockSnapshot {
        val base = baseTicker.uppercase(Locale.US).ifBlank { "AAPL" }
        val query = base.lowercase(Locale.US)

        val quoteCsv = getText("https://stooq.com/q/l/?s=$query.us&f=sd2t2ohlcv&h&e=csv")
        val historyCsv = getText("https://stooq.com/q/d/l/?s=$query.us&i=d")

        val quote = parseStooqQuote(quoteCsv) ?: error("Stooq quote unavailable for $base")
        val history = parseStooqHistory(historyCsv).takeLast(160)

        val changePct = if (history.size >= 2) {
            val prev = history[history.lastIndex - 1].close
            if (prev > 0.0) ((quote.close - prev) / prev) * 100.0 else null
        } else {
            null
        }

        return StockSnapshot(
            symbol = "$base.US",
            displaySymbol = base,
            name = base,
            logoUrl = resolveLogoUrl(
                displaySymbol = base,
                candidateSymbol = "$base.US",
                resolvedSymbol = "$base.US",
                companyName = base,
                fundamentals = null,
                yahooSummary = null
            ),
            price = quote.close,
            changePercent = changePct,
            trailingPeRatio = null,
            forwardPeRatio = null,
            pegRatio = null,
            psRatio = null,
            analystTargetOneYear = null,
            lastUpdateEpochSec = null,
            sector = null,
            industry = null,
            country = null,
            exchange = "US",
            currency = "USD",
            dividendPerShare = null,
            exDividendDate = null,
            earningsDate = null,
            history = history,
            dividendHistory = emptyList(),
        )
    }

    fun buildHoldingMetrics(
        transactions: List<StockTransaction>,
        dividendHistoryByHoldingId: Map<Int, List<StockDividendEvent>> = emptyMap(),
    ): Map<Int, StockHoldingMetrics> {
        if (transactions.isEmpty()) return emptyMap()
        return transactions
            .groupBy(StockTransaction::holdingId)
            .mapValues { (holdingId, holdingTransactions) ->
                computeHoldingMetrics(
                    transactions = holdingTransactions,
                    dividendHistory = dividendHistoryByHoldingId[holdingId].orEmpty(),
                )
            }
    }

    fun augmentTransactionsWithDividends(
        transactions: List<StockTransaction>,
        dividendHistory: List<StockDividendEvent>,
    ): List<StockTransaction> = StockRepository.augmentTransactionsWithDividends(transactions, dividendHistory)

    fun computeHoldingMetrics(
        transactions: List<StockTransaction>,
        dividendHistory: List<StockDividendEvent> = emptyList(),
    ): StockHoldingMetrics = StockRepository.computeHoldingMetrics(transactions, dividendHistory)

    fun buildPortfolioActivityRows(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        transactions: List<StockTransaction>,
    ): List<StockPortfolioActivityRow> {
        if (holdings.isEmpty() || transactions.isEmpty()) return emptyList()
        val transactionsByHoldingId = transactions.groupBy(StockTransaction::holdingId)
        val metricsByHoldingId = buildMap<Int, StockHoldingMetrics>(holdings.size) {
            holdings.forEach { holding ->
                val holdingTx = transactionsByHoldingId[holding.id].orEmpty()
                if (holdingTx.isEmpty()) return@forEach
                val snapshot = snapshots[normalizeSymbol(holding.symbol)]
                put(
                    holding.id,
                    computeHoldingMetrics(
                        transactions = holdingTx,
                        dividendHistory = snapshot?.dividendHistory.orEmpty(),
                    )
                )
            }
        }
        return buildPortfolioActivityRowsFromMetrics(
            holdings = holdings,
            snapshots = snapshots,
            metricsByHoldingId = metricsByHoldingId,
        )
    }

    internal fun buildPortfolioActivityRowsFromMetrics(
        holdings: List<StockHolding>,
        snapshots: Map<String, StockSnapshot>,
        metricsByHoldingId: Map<Int, StockHoldingMetrics>,
    ): List<StockPortfolioActivityRow> {
        if (holdings.isEmpty() || metricsByHoldingId.isEmpty()) return emptyList()
        return holdings.flatMap { holding ->
            val metrics = metricsByHoldingId[holding.id] ?: return@flatMap emptyList()
            if (metrics.transactions.isEmpty()) return@flatMap emptyList()
            val snapshot = snapshots[normalizeSymbol(holding.symbol)]
            val displaySymbol = snapshot?.displaySymbol ?: displayTicker(holding.symbol)
            val companyName = snapshot?.name?.ifBlank { holding.companyName }
                ?: holding.companyName.ifBlank { displayTicker(holding.symbol) }
            val currency = snapshot?.currency
            metrics.transactions.map { computed ->
                StockPortfolioActivityRow(
                    holdingId = holding.id,
                    displaySymbol = displaySymbol,
                    companyName = companyName,
                    currency = currency,
                    computed = computed,
                )
            }
        }.sortedWith(
            compareByDescending<StockPortfolioActivityRow> { it.computed.transaction.date }
                .thenByDescending { kotlin.math.abs(it.computed.transaction.id) }
        )
    }

    private data class StooqQuote(
        val close: Double,
    )

    private fun parseStooqQuote(csv: String): StooqQuote? {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) return null
        val cols = splitCsvLine(lines[1])
        if (cols.size < 7) return null
        val close = cols[6].toDoubleOrNull() ?: return null
        return StooqQuote(close = close)
    }

    private fun parseStooqHistory(csv: String): List<StockHistoricalPoint> {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) return emptyList()
        return lines.drop(1).mapNotNull { line ->
            val cols = splitCsvLine(line)
            if (cols.size < 5) return@mapNotNull null
            val date = runCatching { LocalDate.parse(cols[0], DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
                ?: return@mapNotNull null
            val close = cols[4].toDoubleOrNull() ?: return@mapNotNull null
            StockHistoricalPoint(date = date, close = close)
        }.sortedBy { it.date }
    }

    private fun splitCsvLine(line: String): List<String> {
        return line.split(",").map { it.trim().trim('"') }
    }

    private fun parseHistory(historyElement: JsonElement): List<StockHistoricalPoint> {
        val historyArray = when (historyElement) {
            is JsonArray -> historyElement
            is JsonObject -> historyElement["value"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return historyArray.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val date = obj.stringAt("date") ?: return@mapNotNull null
            val close = obj.doubleAt("close") ?: return@mapNotNull null
            runCatching {
                StockHistoricalPoint(LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE), close)
            }.getOrNull()
        }.sortedBy { it.date }
    }

    private fun resolveLogoUrl(
        displaySymbol: String,
        candidateSymbol: String,
        resolvedSymbol: String,
        companyName: String,
        fundamentals: JsonObject?,
        yahooSummary: JsonObject?
    ): String? {
        val companiesLogoUrl = runCatching {
            resolveCompaniesLogoUrl(companyName)
        }.getOrNull()
        if (companiesLogoUrl != null) {
            return companiesLogoUrl
        }

        val directDomain = listOf(
            fundamentals?.stringAt("General", "WebURL"),
            fundamentals?.stringAt("General", "Website"),
            fundamentals?.stringAt("General", "URL"),
            yahooSummary?.stringAt("assetProfile", "website"),
        ).mapNotNull(::extractWebsiteDomain).firstOrNull()
        if (directDomain != null) {
            return tickerLogoUrlForDomain(directDomain)
        }

        val preferredSymbols = setOf(
            normalizeSymbol(candidateSymbol),
            normalizeSymbol(resolvedSymbol),
        )
        val fallbackQueries = listOf(
            displaySymbol,
            resolvedSymbol.substringBefore("."),
            candidateSymbol.substringBefore("."),
            companyName
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()

        fallbackQueries.forEach { query ->
            val domain = runCatching {
                lookupAllInvestViewDomain(
                    query = query,
                    preferredSymbols = preferredSymbols
                )
            }.getOrNull()
            if (domain != null) {
                return tickerLogoUrlForDomain(domain)
            }
        }
        return null
    }

    private fun resolveCompaniesLogoUrl(companyName: String): String? {
        val slugCandidates = companySlugCandidates(companyName)
        if (slugCandidates.isEmpty()) return null
        slugCandidates.forEach { slug ->
            val html = runCatching { getText("https://companieslogo.com/$slug/logo/") }.getOrNull() ?: return@forEach
            val imageUrl = html.matchString("""(https://companieslogo\.com/img/orig/[^"' ]+_BIG[^"' ]+\.png(?:\?[^"' ]+)?)""")
                ?: html.matchString("""((?:https://companieslogo\.com/)?img/orig/[^"' ]+_BIG[^"' ]+\.png(?:\?[^"' ]+)?)""")
            if (!imageUrl.isNullOrBlank()) {
                return if (imageUrl.startsWith("http")) imageUrl else "https://companieslogo.com/$imageUrl"
            }
        }
        return null
    }

    private fun lookupAllInvestViewDomain(
        query: String,
        preferredSymbols: Set<String>
    ): String? {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val root = getJson("$TICKER_LOGO_SEARCH_URL?q=$encoded") as? JsonObject ?: return null
        val results = root["results"] as? JsonArray ?: return null

        data class LogoSearchRow(
            val normalizedSymbol: String,
            val displaySymbol: String,
            val website: String
        )

        val rows = results.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val symbol = obj.stringAt("symbol")?.trim().orEmpty()
            val website = obj.stringAt("website")?.trim().orEmpty()
            if (symbol.isBlank() || website.isBlank()) return@mapNotNull null
            LogoSearchRow(
                normalizedSymbol = normalizeSymbol(symbol),
                displaySymbol = displayTicker(symbol),
                website = website
            )
        }
        if (rows.isEmpty()) return null

        val preferredTickers = preferredSymbols.map(::displayTicker).toSet()
        val bestWebsite = rows.firstOrNull { it.normalizedSymbol in preferredSymbols }?.website
            ?: rows.firstOrNull { it.displaySymbol in preferredTickers }?.website
            ?: rows.firstOrNull()?.website

        return extractWebsiteDomain(bestWebsite)
    }

    private fun getText(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): String {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/1.0")
            .header("Accept", "text/plain,*/*")
        headers.forEach { (key, value) ->
            requestBuilder.header(key, value)
        }
        val request = requestBuilder.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} from fallback source")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun getJson(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): JsonElement {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/1.0")
            .header("Accept", "application/json")
        headers.forEach { (key, value) ->
            requestBuilder.header(key, value)
        }
        val request = requestBuilder.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} from ${response.request.url.host}")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) {
                error("HTTP source returned an empty body")
            }
            return json.parseToJsonElement(body)
        }
    }

    private fun postJson(url: String, body: String): JsonElement {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) StockTracker/1.0")
            .header("Accept", "application/json")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} from ${response.request.url.host}")
            }
            val responseBody = response.body?.string().orEmpty()
            if (responseBody.isBlank()) {
                error("HTTP source returned an empty body")
            }
            return json.parseToJsonElement(responseBody)
        }
    }

    private fun fetchYahooQuoteSummary(baseTicker: String): JsonObject? {
        val ticker = baseTicker.trim().uppercase(Locale.US).ifBlank { return null }
        val endpoint = "https://query1.finance.yahoo.com/v10/finance/quoteSummary/$ticker?modules=assetProfile,price"
        val root = getJson(endpoint) as? JsonObject ?: return null
        val result = (((root["quoteSummary"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject
        return result
    }

    private fun fetchYahooChart(baseTicker: String): YahooChartSnapshot? {
        val ticker = baseTicker.trim().uppercase(Locale.US).ifBlank { return null }
        val encodedTicker = URLEncoder.encode(ticker, Charsets.UTF_8.name())
        val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$encodedTicker?interval=1d&range=5y"
        val root = getJson(endpoint) as? JsonObject ?: return null
        val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject ?: return null
        val meta = result["meta"] as? JsonObject
        val timestamps = result["timestamp"] as? JsonArray ?: JsonArray(emptyList())
        val closeSeries = ((((result["indicators"] as? JsonObject)?.get("quote")) as? JsonArray)
            ?.firstOrNull() as? JsonObject)
            ?.get("close") as? JsonArray ?: JsonArray(emptyList())

        val history = buildList {
            val count = minOf(timestamps.size, closeSeries.size)
            for (index in 0 until count) {
                val epoch = timestamps[index].toLongCompat() ?: continue
                val close = closeSeries[index].toDoubleCompat() ?: continue
                if (close <= 0.0) continue
                add(
                    StockHistoricalPoint(
                        date = LocalDate.ofEpochDay(epoch / 86_400L),
                        close = close,
                    )
                )
            }
        }.sortedBy { it.date }

        val livePrice = meta?.doubleAt("regularMarketPrice")?.takeIf { it.isFinite() && it > 0.0 }
        val prevClose = meta?.doubleAt("regularMarketPreviousClose")?.takeIf { it.isFinite() && it > 0.0 }
            ?: meta?.doubleAt("previousClose")?.takeIf { it.isFinite() && it > 0.0 }
            ?: if (history.size >= 2) history[history.lastIndex - 1].close else null
        val changePct = if (livePrice != null && prevClose != null && prevClose > 0.0) {
            ((livePrice - prevClose) / prevClose) * 100.0
        } else {
            null
        }

        return YahooChartSnapshot(
            price = livePrice,
            changePercent = changePct,
            lastUpdateEpochSec = meta?.longAt("regularMarketTime"),
            exchange = meta?.stringAt("fullExchangeName") ?: meta?.stringAt("exchangeName"),
            currency = meta?.stringAt("currency"),
            longName = meta?.stringAt("longName") ?: meta?.stringAt("shortName"),
            history = history,
        )
    }

    private fun fetchNasdaqEarningsHistory(baseTicker: String): List<StockEarningsEvent> {
        val ticker = baseTicker.trim().uppercase(Locale.US)
        if (ticker.isBlank() || ticker.contains(".") || looksLikeIsin(ticker)) return emptyList()
        val encoded = URLEncoder.encode(ticker, Charsets.UTF_8.name())
        val payload = getJson(
            url = "https://api.nasdaq.com/api/company/$encoded/earnings-surprise",
            headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                "Accept" to "application/json, text/plain, */*",
                "Accept-Language" to "en-US,en;q=0.9",
                "Origin" to "https://www.nasdaq.com",
                "Referer" to "https://www.nasdaq.com/",
            )
        )
        return parseNasdaqEarningsSurprise(payload)
    }

    private fun parseEodEarningsHistory(fundamentals: JsonObject?): List<StockEarningsEvent> {
        val historyObj = ((fundamentals?.get("Earnings") as? JsonObject)?.get("History")) as? JsonObject
            ?: return emptyList()
        return historyObj.values.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val date = (obj.stringAt("reportDate") ?: obj.stringAt("date"))?.toLocalDateCompat()
                ?: return@mapNotNull null
            val epsActual = obj.doubleAt("epsActual")
            val epsEstimate = obj.doubleAt("epsEstimate")
            val surprisePct = obj.doubleAt("surprisePercent")
            if (epsActual == null && epsEstimate == null) return@mapNotNull null
            StockEarningsEvent(
                date = date,
                fiscalQuarter = obj.stringAt("date")?.take(7),
                epsActual = epsActual,
                epsEstimate = epsEstimate,
                surprisePercent = surprisePct,
            )
        }.sortedBy { it.date }
    }

    private fun mergeEarningsHistory(
        primary: List<StockEarningsEvent>,
        secondary: List<StockEarningsEvent>,
    ): List<StockEarningsEvent> {
        if (primary.isEmpty()) return secondary.sortedBy { it.date }
        if (secondary.isEmpty()) return primary.sortedBy { it.date }
        val byDate = linkedMapOf<LocalDate, StockEarningsEvent>()
        secondary.forEach { byDate[it.date] = it }
        primary.forEach { byDate[it.date] = it }
        return byDate.values.sortedBy { it.date }
    }

    private fun fetchYahooDividendHistory(baseTicker: String): List<StockDividendEvent> {
        val ticker = baseTicker.trim().uppercase(Locale.US).ifBlank { return emptyList() }
        val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$ticker?interval=1mo&range=10y&events=div"
        val root = getJson(endpoint) as? JsonObject ?: return emptyList()
        val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject ?: return emptyList()
        val dividends = ((result["events"] as? JsonObject)?.get("dividends")) as? JsonObject ?: return emptyList()
        return dividends.values.mapNotNull { entry ->
            val dividend = entry as? JsonObject ?: return@mapNotNull null
            val epoch = dividend.longAt("date") ?: return@mapNotNull null
            val amount = dividend.doubleAt("amount") ?: return@mapNotNull null
            if (!amount.isFinite() || amount <= 0.0) return@mapNotNull null
            StockDividendEvent(
                date = epoch.toLocalDateUtc(),
                amountPerShare = amount,
            )
        }.sortedBy { it.date }
    }

    suspend fun fetchExchangeRate(fromCurrency: String, toCurrency: String): Result<Double> = withContext(Dispatchers.IO) {
        val from = fromCurrency.trim().uppercase(Locale.US)
        val to = toCurrency.trim().uppercase(Locale.US)
        if (from.isBlank() || to.isBlank()) return@withContext Result.failure(IllegalArgumentException("Missing currency"))
        if (from == to) return@withContext Result.success(1.0)

        runCatching {
            fetchYahooFxRate(from, to)
                ?: fetchYahooFxRate(to, from)?.takeIf { it > 0.0 }?.let { 1.0 / it }
                ?: error("FX rate unavailable for $from/$to")
        }
    }

    private fun fetchYahooFxRate(fromCurrency: String, toCurrency: String): Double? {
        val pair = "${fromCurrency.uppercase(Locale.US)}${toCurrency.uppercase(Locale.US)}=X"
        val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$pair?interval=1d&range=5d"
        val root = getJson(endpoint) as? JsonObject ?: return null
        val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject ?: return null
        val meta = result["meta"] as? JsonObject
        val closeSeries = ((((result["indicators"] as? JsonObject)?.get("quote")) as? JsonArray)
            ?.firstOrNull() as? JsonObject)
            ?.get("close") as? JsonArray
        val lastClose = closeSeries
            ?.mapNotNull { it.toDoubleCompat() }
            ?.lastOrNull { it > 0.0 }
        return meta?.doubleAt("regularMarketPrice")
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?: lastClose
    }

    suspend fun fetchHistoricalExchangeRates(
        fromCurrency: String,
        toCurrency: String,
    ): Result<List<StockHistoricalPoint>> = withContext(Dispatchers.IO) {
        val from = fromCurrency.trim().uppercase(Locale.US)
        val to = toCurrency.trim().uppercase(Locale.US)
        if (from.isBlank() || to.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing currency"))
        }
        if (from == to) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val direct = fetchYahooFxHistory(from, to)
            if (direct.isNotEmpty()) {
                direct
            } else {
                val inverse = fetchYahooFxHistory(to, from)
                    .mapNotNull { pt ->
                        if (pt.close.isFinite() && pt.close > 0.0) {
                            StockHistoricalPoint(date = pt.date, close = 1.0 / pt.close)
                        } else {
                            null
                        }
                    }
                if (inverse.isNotEmpty()) {
                    inverse
                } else {
                    error("Historical FX unavailable for $from/$to")
                }
            }
        }
    }

    private fun fetchYahooFxHistory(fromCurrency: String, toCurrency: String): List<StockHistoricalPoint> {
        val pair = "${fromCurrency.uppercase(Locale.US)}${toCurrency.uppercase(Locale.US)}=X"
        val endpoint = "https://query1.finance.yahoo.com/v8/finance/chart/$pair?interval=1d&range=10y"
        val root = runCatching { getJson(endpoint) as? JsonObject }.getOrNull() ?: return emptyList()
        val result = (((root["chart"] as? JsonObject)?.get("result")) as? JsonArray)
            ?.firstOrNull() as? JsonObject ?: return emptyList()
        val timestamps = result["timestamp"] as? JsonArray ?: return emptyList()
        val closeSeries = ((((result["indicators"] as? JsonObject)?.get("quote")) as? JsonArray)
            ?.firstOrNull() as? JsonObject)
            ?.get("close") as? JsonArray ?: return emptyList()
        val byDate = linkedMapOf<LocalDate, Double>()
        val count = minOf(timestamps.size, closeSeries.size)
        for (index in 0 until count) {
            val epochSec = timestamps[index].toLongCompat() ?: continue
            val close = closeSeries[index].toDoubleCompat() ?: continue
            if (close.isFinite() && close > 0.0) {
                byDate[epochSec.toLocalDateUtc()] = close
            }
        }
        return byDate.entries
            .sortedBy { it.key }
            .map { (date, close) -> StockHistoricalPoint(date = date, close = close) }
    }

    private fun fetchStockAnalysisSnapshot(baseTicker: String): StockAnalysisSnapshot? {
        val ticker = baseTicker.trim().lowercase(Locale.US).ifBlank { return null }
        val homeHtml = getText("https://stockanalysis.com/stocks/$ticker/")
        val statsHtml = getText("https://stockanalysis.com/stocks/$ticker/statistics/")
        return StockAnalysisSnapshot(
            name = homeHtml.matchString("""nameFull:"([^"]+)"""") ?: homeHtml.matchString("""titleName:"([^"]+)""""),
            exchange = homeHtml.matchString("""exchange:"([^"]+)""""),
            sector = homeHtml.matchInfoTableValue("Sector"),
            industry = homeHtml.matchInfoTableValue("Industry"),
            trailingPeRatio = statsHtml.matchStatNumber("pe"),
            forwardPeRatio = statsHtml.matchStatNumber("peForward"),
            pegRatio = parseStockAnalysisPegRatio(statsHtml),
            psRatio = statsHtml.matchStatNumber("ps"),
            analystTargetOneYear = statsHtml.matchMoneyNumber("priceTarget"),
            dividendPerShare = statsHtml.matchMoneyNumber("dps"),
            exDividendDate = statsHtml.matchStatDate("exdivdate"),
            earningsDate = statsHtml.matchStatDate("earningsdate"),
        )
    }

    companion object {
        private const val BASE_URL = "https://eodhd.com/api"
        private const val TOKEN = "demo"
        private const val TICKER_LOGO_CDN_URL = "https://cdn.tickerlogos.com"
        private const val TICKER_LOGO_SEARCH_URL = "https://www.allinvestview.com/api/logo-search/"
        internal const val LF_FUND_LOGO_URL = "https://www.lansforsakringar.se/apple-touch-icon.png"

        private fun companionTxSortOrder(tx: StockTransaction): Int = when (tx.type) {
            StockTransactionType.BUY -> 0
            StockTransactionType.DIVIDEND -> 1
            StockTransactionType.SELL -> 2
        }

        private fun isTransactionsSorted(transactions: List<StockTransaction>): Boolean {
            for (i in 1 until transactions.size) {
                val prev = transactions[i - 1]
                val curr = transactions[i]
                val dateCmp = prev.date.compareTo(curr.date)
                if (dateCmp > 0) return false
                if (dateCmp == 0) {
                    val typeCmp = companionTxSortOrder(prev).compareTo(companionTxSortOrder(curr))
                    if (typeCmp > 0) return false
                    if (typeCmp == 0 && prev.id > curr.id) return false
                }
            }
            return true
        }

        private fun cleanAndSortDividends(dividendHistory: List<StockDividendEvent>): List<StockDividendEvent> {
            if (dividendHistory.isEmpty()) return emptyList()
            var prevDate: LocalDate? = null
            var cleanAndSorted = true
            for (i in dividendHistory.indices) {
                val div = dividendHistory[i]
                if (!div.amountPerShare.isFinite() || div.amountPerShare <= 0.0) {
                    cleanAndSorted = false
                    break
                }
                if (prevDate != null && div.date.isBefore(prevDate)) {
                    cleanAndSorted = false
                    break
                }
                prevDate = div.date
            }
            if (cleanAndSorted) return dividendHistory
            return dividendHistory
                .filter { it.amountPerShare.isFinite() && it.amountPerShare > 0.0 }
                .sortedBy { it.date }
        }

        fun augmentTransactionsWithDividends(
            transactions: List<StockTransaction>,
            dividendHistory: List<StockDividendEvent>,
        ): List<StockTransaction> {
            if (transactions.isEmpty()) return emptyList()
            val manualTransactions = if (isTransactionsSorted(transactions)) {
                transactions
            } else {
                transactions.sortedWith(
                    compareBy<StockTransaction> { it.date }
                        .thenBy(::companionTxSortOrder)
                        .thenBy { it.id }
                )
            }
            if (dividendHistory.isEmpty()) {
                return manualTransactions
            }

            val holdingId = manualTransactions.firstOrNull()?.holdingId ?: return emptyList()
            val dividends = cleanAndSortDividends(dividendHistory)
            if (dividends.isEmpty()) return manualTransactions

            var manualIndex = 0
            var dividendIndex = 0
            var sharesHeld = 0.0
            var syntheticId = -1
            val combined = mutableListOf<StockTransaction>()

            while (manualIndex < manualTransactions.size || dividendIndex < dividends.size) {
                val nextManual = manualTransactions.getOrNull(manualIndex)
                val nextDividend = dividends.getOrNull(dividendIndex)
                val shouldUseDividend = when {
                    nextDividend == null -> false
                    nextManual == null -> true
                    nextDividend.date < nextManual.date -> true
                    nextDividend.date > nextManual.date -> false
                    else -> true
                }

                if (shouldUseDividend) {
                    val dividend = nextDividend!!
                    if (sharesHeld > 0.000001) {
                        combined += StockTransaction(
                            id = syntheticId--,
                            holdingId = holdingId,
                            type = StockTransactionType.DIVIDEND,
                            shares = sharesHeld,
                            price = dividend.amountPerShare,
                            date = dividend.date,
                            fees = 0.0,
                            createdAt = "auto-dividend:${dividend.date}",
                        )
                    }
                    dividendIndex += 1
                } else {
                    val transaction = nextManual!!
                    combined += transaction
                    when (transaction.type) {
                        StockTransactionType.BUY -> sharesHeld += transaction.shares
                        StockTransactionType.SELL -> sharesHeld = (sharesHeld - transaction.shares).coerceAtLeast(0.0)
                        StockTransactionType.DIVIDEND -> Unit
                    }
                    manualIndex += 1
                }
            }

            return combined
        }

        fun computeHoldingMetrics(
            transactions: List<StockTransaction>,
            dividendHistory: List<StockDividendEvent> = emptyList(),
        ): StockHoldingMetrics {
            val ordered = augmentTransactionsWithDividends(transactions, dividendHistory)
            var sharesHeld = 0.0
            var totalCost = 0.0
            var realizedPnL = 0.0
            var dividendIncome = 0.0
            val computed = mutableListOf<StockTransactionComputed>()

            ordered.forEach { transaction ->
                when (transaction.type) {
                    StockTransactionType.BUY -> {
                        totalCost += (transaction.shares * transaction.price) + transaction.fees
                        sharesHeld += transaction.shares
                        computed += StockTransactionComputed(
                            transaction = transaction,
                            sharesAfter = sharesHeld,
                            averageCostAfter = if (sharesHeld > 0.0) totalCost / sharesHeld else 0.0,
                            realizedGain = null,
                            realizedGainPercent = null,
                            totalCost = totalCost,
                        )
                    }
                    StockTransactionType.SELL -> {
                        val averageCostBeforeSell = if (sharesHeld > 0.0) totalCost / sharesHeld else 0.0
                        val proceeds = (transaction.shares * transaction.price) - transaction.fees
                        val costRemoved = averageCostBeforeSell * transaction.shares
                        val gain = proceeds - costRemoved
                        realizedPnL += gain
                        sharesHeld = (sharesHeld - transaction.shares).coerceAtLeast(0.0)
                        totalCost = (totalCost - costRemoved).coerceAtLeast(0.0)
                        if (sharesHeld <= 0.0000001) {
                            sharesHeld = 0.0
                            totalCost = 0.0
                        }
                        computed += StockTransactionComputed(
                            transaction = transaction,
                            sharesAfter = sharesHeld,
                            averageCostAfter = if (sharesHeld > 0.0) totalCost / sharesHeld else 0.0,
                            realizedGain = gain,
                            realizedGainPercent = if (costRemoved > 0.0) (gain / costRemoved) * 100.0 else null,
                            totalCost = totalCost,
                        )
                    }
                    StockTransactionType.DIVIDEND -> {
                        val dividendCash = (transaction.shares * transaction.price).coerceAtLeast(0.0)
                        realizedPnL += dividendCash
                        dividendIncome += dividendCash
                        computed += StockTransactionComputed(
                            transaction = transaction,
                            sharesAfter = sharesHeld,
                            averageCostAfter = if (sharesHeld > 0.0) totalCost / sharesHeld else 0.0,
                            realizedGain = dividendCash,
                            realizedGainPercent = null,
                            totalCost = totalCost,
                        )
                    }
                }
            }

            return StockHoldingMetrics(
                shares = sharesHeld,
                averageCost = if (sharesHeld > 0.0) totalCost / sharesHeld else 0.0,
                costBasis = totalCost,
                realizedPnL = realizedPnL,
                dividendIncome = dividendIncome,
                transactions = computed,
            )
        }

        fun resolveKnownFundLogoUrl(
            name: String?,
            manager: String?,
            symbol: String,
        ): String? {
            val haystack = listOfNotNull(name, manager)
                .joinToString(" ")
                .trim()
                .lowercase(Locale.ROOT)
            if (haystack.isBlank()) return null
            return when {
                "länsförsäkringar" in haystack ||
                    "lansforsakringar" in haystack ||
                    haystack.startsWith("lf ") -> LF_FUND_LOGO_URL
                "avanza" in haystack -> "https://www.google.com/s2/favicons?domain=avanza.se&sz=128"
                "spiltan" in haystack -> "https://www.google.com/s2/favicons?domain=spiltanfonder.se&sz=128"
                "swedbank robur" in haystack || "robur" in haystack -> "https://www.google.com/s2/favicons?domain=swedbankrobur.se&sz=128"
                "handelsbanken" in haystack -> "https://www.google.com/s2/favicons?domain=handelsbanken.se&sz=128"
                "seb " in haystack || haystack.startsWith("seb ") -> "https://www.google.com/s2/favicons?domain=seb.se&sz=128"
                "nordea" in haystack -> "https://www.google.com/s2/favicons?domain=nordea.se&sz=128"
                "dnb " in haystack || haystack.startsWith("dnb ") -> "https://www.google.com/s2/favicons?domain=dnb.no&sz=128"
                else -> null
            }
        }
        private const val LF_BACKEND_URL = "https://lf-be.fondlista.se"

        fun normalizeSymbol(input: String): String {
            val cleaned = input.trim().uppercase(Locale.US)
            if (cleaned.isBlank()) return "AAPL.US"
            if (looksLikeIsin(cleaned)) return cleaned
            if (cleaned.contains(".")) return cleaned
            return when {
                cleaned.startsWith("0P") -> "$cleaned.ST"
                else -> "$cleaned.US"
            }
        }

        fun displayTicker(symbol: String): String {
            val normalized = normalizeSymbol(symbol)
            return if (looksLikeIsin(normalized)) normalized else normalized.substringBefore(".")
        }

        fun looksLikeIsin(input: String): Boolean {
            val cleaned = input.trim().uppercase(Locale.US)
            if (cleaned.length != 12) return false
            if (cleaned[0] !in 'A'..'Z' || cleaned[1] !in 'A'..'Z') return false
            for (index in 2..10) {
                val c = cleaned[index]
                if (c !in 'A'..'Z' && c !in '0'..'9') return false
            }
            return cleaned[11] in '0'..'9'
        }

        fun looksLikeYahooFundTicker(rawSymbol: String): Boolean {
            val base = rawSymbol.trim().uppercase(Locale.US).substringBefore(".")
            return base.startsWith("0P") && base.length >= 8
        }

        internal fun resolveYahooLookupDisplayName(
            symbol: String,
            canonical: String,
            quoteType: String?,
            shortName: String?,
            longName: String?,
            fallbackName: String?,
        ): String {
            val ticker = displayTicker(canonical)
            val ordered = if (quoteType.equals("MUTUALFUND", ignoreCase = true)) {
                listOf(longName, shortName, fallbackName)
            } else {
                listOf(shortName, longName, fallbackName)
            }
            val cleaned = ordered.mapNotNull { it?.trim()?.ifBlank { null } }
            return cleaned.firstOrNull { candidate ->
                !candidate.equals(symbol.trim(), ignoreCase = true) &&
                    !candidate.equals(canonical, ignoreCase = true) &&
                    !candidate.equals(ticker, ignoreCase = true)
            } ?: cleaned.firstOrNull()
                ?: ticker.ifBlank { symbol.trim() }
        }

        internal fun parseEodPegRatio(fundamentals: JsonObject?): Double? {
            return fundamentals?.doubleAt("Highlights", "PEGRatio")
                ?.takeIf { it.isFinite() && it != 0.0 }
                ?: fundamentals?.doubleAt("Valuation", "PEGRatio")
                    ?.takeIf { it.isFinite() && it != 0.0 }
        }

        internal fun parseStockAnalysisPegRatio(statsHtml: String): Double? {
            return statsHtml.matchStatNumber("pegRatio")
                ?.takeIf { it.isFinite() && it != 0.0 }
        }

        fun parseNasdaqEarningsSurprise(payload: JsonElement): List<StockEarningsEvent> {
            val root = payload as? JsonObject ?: return emptyList()
            val rows = (((root["data"] as? JsonObject)?.get("earningsSurpriseTable") as? JsonObject)
                ?.get("rows")) as? JsonArray ?: return emptyList()
            val usDateFormats = listOf(
                DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US),
                DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US),
                DateTimeFormatter.ISO_LOCAL_DATE,
            )
            return rows.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                val rawDate = (obj["dateReported"] as? JsonPrimitive)?.content?.trim().orEmpty()
                val date = usDateFormats.firstNotNullOfOrNull { fmt ->
                    runCatching { LocalDate.parse(rawDate, fmt) }.getOrNull()
                } ?: return@mapNotNull null
                val quarter = (obj["fiscalQtrEnd"] as? JsonPrimitive)?.content?.trim()?.ifBlank { null }
                val epsActual = (obj["eps"] as? JsonPrimitive)?.content?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() }
                val epsEstimate = (obj["consensusForecast"] as? JsonPrimitive)?.content?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() }
                val surprisePct = (obj["percentageSurprise"] as? JsonPrimitive)?.content?.replace("%", "")?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() }
                StockEarningsEvent(
                    date = date,
                    fiscalQuarter = quarter,
                    epsActual = epsActual,
                    epsEstimate = epsEstimate,
                    surprisePercent = surprisePct,
                )
            }.sortedBy { it.date }
        }

        private val US_EXCHANGE_CODES = setOf(
            "US", "USA", "NYSE", "NASDAQ", "NMS", "NGM", "NCM", "NAS", "NSDQ", "XNAS",
            "NYQ", "XNYS", "NYS", "ASE", "AMEX", "PCX", "ARCX", "ARCA", "BTS", "BATS",
            "PNK", "OTC", "OTCMKTS", "YHD", "OPR",
        )

        fun symbolCandidates(rawSymbol: String): List<String> {
            val cleaned = rawSymbol.trim().uppercase(Locale.US)
            val base = cleaned.substringBefore(".").ifBlank { "AAPL" }
            return if (cleaned.contains(".")) {
                val yahooSym = yahooSymbolForCandidate(cleaned)
                val suffix = cleaned.substringAfter('.', "")
                buildList {
                    if (suffix in US_EXCHANGE_CODES) {
                        add("$base.US")
                        add(base)
                    } else {
                        add(cleaned)
                        if (yahooSym != cleaned) add(yahooSym)
                    }
                }.distinct()
            } else {
                listOf(
                    "$base.US",
                    "$base.ST",
                    base,
                ).distinct()
            }
        }

        internal fun buildCanonicalSymbol(code: String, exchange: String?): String {
            val base = code.trim().uppercase(Locale.US)
            if (base.contains(".")) {
                val symBase = base.substringBefore(".")
                val symSuffix = base.substringAfter(".")
                return when {
                    symSuffix in US_EXCHANGE_CODES -> "$symBase.US"
                    symSuffix in setOf("STO", "XSTO", "OMX", "OMXSTO") -> "$symBase.ST"
                    else -> base
                }
            }
            val ex = exchange?.trim()?.uppercase(Locale.US).orEmpty()
            val suffix = when {
                ex.isBlank() -> if (base.startsWith("0P")) "ST" else "US"
                ex in US_EXCHANGE_CODES -> "US"
                ex in setOf("ST", "STO", "SS", "SE", "SW", "XSTO", "OMX", "OMXSTO", "OME", "STOCKHOLM", "STOCKHOLM EXCHANGE") -> "ST"
                ex == "LSE" -> "L"
                ex == "GER" || ex == "XETRA" -> "DE"
                ex == "FRA" -> "F"
                ex == "PAR" -> "PA"
                ex == "AMS" -> "AS"
                ex == "HEL" -> "HE"
                ex == "CPH" -> "CO"
                ex == "OSL" -> "OL"
                ex == "TOR" -> "TO"
                else -> ex
            }
            return "$base.$suffix"
        }

        internal fun yahooSymbolForCandidate(symbol: String): String {
            val normalized = symbol.trim().uppercase(Locale.US)
            val base = normalized.substringBefore(".")
            val suffix = normalized.substringAfter('.', "")
            return when {
                suffix.isBlank() || suffix in US_EXCHANGE_CODES -> base
                suffix in setOf("STO", "XSTO", "OMX", "OMXSTO", "OME") -> "$base.ST"
                suffix == "LSE" -> "$base.L"
                suffix == "GER" || suffix == "XETRA" -> "$base.DE"
                suffix == "FRA" -> "$base.F"
                suffix == "PAR" -> "$base.PA"
                suffix == "AMS" -> "$base.AS"
                suffix == "HEL" -> "$base.HE"
                suffix == "CPH" -> "$base.CO"
                suffix == "OSL" -> "$base.OL"
                suffix == "TOR" -> "$base.TO"
                else -> "$base.$suffix"
            }
        }

        private fun isSwedishCandidate(symbol: String, exchange: String?): Boolean {
            val normalized = symbol.trim().uppercase(Locale.US)
            val normalizedExchange = exchange?.trim()?.uppercase(Locale.US).orEmpty()
            return normalized.endsWith(".ST") ||
                normalized.endsWith(".STO") ||
                normalizedExchange in setOf("ST", "STO", "XSTO", "OMX", "OMXSTO", "STOCKHOLM", "STOCKHOLM EXCHANGE")
        }

        private fun fallbackSearchResults(query: String): List<StockSearchResult> {
            if (looksLikeIsin(query)) return emptyList()
            val normalized = normalizeSymbol(query)
            val display = displayTicker(normalized)
            return listOf(
                StockSearchResult(
                    symbol = normalized,
                    displaySymbol = display,
                    name = display,
                )
            )
        }

        private fun extractWebsiteDomain(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isBlank()) return null
            val normalized = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            val host = runCatching { URI(normalized).host }.getOrNull()
                ?.trim()
                ?.trim('.')
                ?.lowercase(Locale.US)
                ?.removePrefix("www.")
            return host?.takeIf { it.isNotBlank() }
        }

        private fun htmlToPlainLines(html: String): List<String> {
            val plain = html
                .replace(Regex("(?is)<script.*?</script>"), " ")
                .replace(Regex("(?is)<style.*?</style>"), " ")
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</(div|p|section|article|li|ul|ol|table|tr|td|th|h1|h2|h3|h4|h5|h6)>"), "\n")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&aring;", "å")
                .replace("&Aring;", "Å")
                .replace("&auml;", "ä")
                .replace("&Auml;", "Ä")
                .replace("&ouml;", "ö")
                .replace("&Ouml;", "Ö")
            return plain.lines()
                .map { it.replace(Regex("\\s+"), " ").trim() }
                .filter { it.isNotBlank() }
        }

        private fun extractHtmlTitle(html: String): String? {
            return Regex("(?is)<h1[^>]*>(.*?)</h1>")
                .find(html)
                ?.groupValues
                ?.getOrNull(1)
                ?.replace(Regex("<[^>]+>"), " ")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }

        private fun List<String>.valueAfterLabel(label: String): String? {
            val index = indexOfFirst { it.equals(label, ignoreCase = true) }
            if (index < 0) return null
            return getOrNull(index + 1)?.trim()?.takeIf { it.isNotBlank() }
        }

        private fun String.toLocalizedDouble(): Double? {
            return replace("%", "")
                .replace(" ", "")
                .replace("\u00A0", "")
                .replace(",", ".")
                .toDoubleOrNull()
        }

        private fun tickerLogoUrlForDomain(domain: String): String {
            return "$TICKER_LOGO_CDN_URL/$domain"
        }
    }

    private fun transactionTypeSortOrder(transaction: StockTransaction): Int {
        return when (transaction.type) {
            StockTransactionType.DIVIDEND -> 0
            StockTransactionType.BUY -> 1
            StockTransactionType.SELL -> 2
        }
    }
}

private fun historyChangePercent(history: List<StockHistoricalPoint>): Double? {
    if (history.size < 2) return null
    val previous = history[history.lastIndex - 1].close
    val latest = history.last().close
    if (previous <= 0.0) return null
    return ((latest - previous) / previous) * 100.0
}

private fun Long.toLocalDateUtc(): LocalDate {
    return java.time.Instant.ofEpochSecond(this).atZone(ZoneOffset.UTC).toLocalDate()
}

private fun String.toLocalDateCompat(): LocalDate? {
    val trimmed = trim()
    if (trimmed.isBlank()) return null
    return listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US),
        DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US),
    ).firstNotNullOfOrNull { formatter ->
        runCatching { LocalDate.parse(trimmed.substringBefore('T'), formatter) }.getOrNull()
    }
}

private fun String.matchString(pattern: String): String? {
    return Regex(pattern).find(this)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
}

private fun String.matchStatValue(statId: String): String? {
    val hoverPattern = Regex("""id:"$statId"[^}]*hover:"([^"]+)"""")
    hoverPattern.find(this)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    val valuePattern = Regex("""id:"$statId"[^}]*value:"([^"]+)"""")
    return valuePattern.find(this)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
}

private fun String.matchInfoTableValue(title: String): String? {
    val escapedTitle = Regex.escape(title)
    val pattern = Regex("""\{t:"$escapedTitle",v:"([^"]+)"""")
    return pattern.find(this)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
}

private fun String.matchStatNumber(statId: String): Double? {
    val raw = matchStatValue(statId)?.replace(",", "") ?: return null
    return raw.toDoubleOrNull()
}

private fun String.matchMoneyNumber(statId: String): Double? {
    val raw = matchStatValue(statId)
        ?.replace("$", "")
        ?.replace(",", "")
        ?: return null
    return raw.toDoubleOrNull()
}

private fun String.matchStatDate(statId: String): LocalDate? {
    return matchStatValue(statId)?.toLocalDateCompat()
}

private fun companySlugCandidates(companyName: String): List<String> {
    val cleaned = companyName
        .replace("&", " and ")
        .replace(Regex("""\b(class|series)\s+[a-z0-9]+\b""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\b(incorporated|inc|corp|corporation|company|co|plc|limited|ltd|holdings|holding|group|sa|nv|ag|se|spa|s\.a\.)\b\.?""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""[^a-zA-Z0-9\s-]"""), " ")
        .lowercase(Locale.US)
        .replace(Regex("""\s+"""), " ")
        .trim()
    if (cleaned.isBlank()) return emptyList()
    val tokens = cleaned.split(' ').filter { it.isNotBlank() }
    val variants = linkedSetOf<String>()
    variants += tokens.joinToString("-")
    if (tokens.size >= 2) {
        variants += tokens.take(2).joinToString("-")
    }
    if (tokens.isNotEmpty()) {
        variants += tokens.first()
    }
    return variants.toList()
}

private fun JsonObject.doubleAt(vararg keys: String): Double? {
    var current: JsonElement = this
    keys.forEach { key ->
        current = (current as? JsonObject)?.get(key) ?: return null
    }
    return current.toDoubleCompat()
}

private fun JsonObject.longAt(vararg keys: String): Long? {
    var current: JsonElement = this
    keys.forEach { key ->
        current = (current as? JsonObject)?.get(key) ?: return null
    }
    return current.toLongCompat()
}

private fun JsonObject.stringAt(vararg keys: String): String? {
    var current: JsonElement = this
    keys.forEach { key ->
        current = (current as? JsonObject)?.get(key) ?: return null
    }
    return (current as? JsonPrimitive)?.content
}

private fun JsonElement.toDoubleCompat(): Double? {
    val primitive = this as? JsonPrimitive ?: return null
    return primitive.content.toDoubleOrNull()
}

private fun JsonElement.toLongCompat(): Long? {
    val primitive = this as? JsonPrimitive ?: return null
    return primitive.content.toLongOrNull()
}
