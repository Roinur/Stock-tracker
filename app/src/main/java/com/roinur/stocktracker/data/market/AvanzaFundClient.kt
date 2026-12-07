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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AvanzaFundSearchHit(
    val orderBookId: String,
    val title: String,
    val lastPrice: Double?,
    val currency: String?,
    val isin: String? = null,
)

data class AvanzaFundMetadata(
    val orderBookId: String,
    val isin: String,
    val name: String,
    val nav: Double?,
    val navDate: LocalDate?,
    val currency: String?,
    val changePercent: Double?,
    val fundTypeName: String?,
    val adminCompanyName: String?,
    val adminCompanyCountry: String?,
)

class AvanzaFundClient(
    private val client: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    fun fetchFundSnapshotByIsin(rawIsin: String): StockSnapshot? {
        val isin = rawIsin.trim().uppercase(Locale.US)
        if (!StockRepository.looksLikeIsin(isin)) return null

        val hits = searchFundHits(isin)
        if (hits.isEmpty()) return null

        for (hit in hits.take(MAX_SHARE_CLASS_PROBES)) {
            val metadata = runCatching { fetchFundGuide(hit.orderBookId, expectedIsin = isin) }.getOrNull()
                ?: continue
            val seedNav = metadata.nav?.takeIf { it.isFinite() && it > 0.0 }
                ?: hit.lastPrice?.takeIf { it.isFinite() && it > 0.0 }
            val (rawHistory, scaledByLatestNav) = fetchFundHistory(hit.orderBookId, latestNav = seedNav)
            val resolvedPrice = seedNav
                ?: rawHistory.lastOrNull()?.close?.takeIf { it.isFinite() && it > 0.0 }
                ?: continue
            val history = reconcileFundNavHistory(
                history = rawHistory,
                navDate = metadata.navDate,
                resolvedPrice = resolvedPrice,
                changePercent = metadata.changePercent,
                scaledByLatestNav = scaledByLatestNav,
            )
            val resolvedCurrency = metadata.currency
                ?: hit.currency
                ?: StockPortfolioValuationEngine.inferCurrency(isin, null)
                ?: "SEK"
            val resolvedChangePercent = metadata.changePercent
                ?: if (metadata.navDate == null || history.lastOrNull()?.date == metadata.navDate) {
                    computeHistoryChangePercent(history)
                } else {
                    null
                }

            val resolvedName = metadata.name.ifBlank { hit.title.ifBlank { isin } }
            val resolvedManager = metadata.adminCompanyName?.trim()?.ifBlank { null }
            return StockSnapshot(
                symbol = isin,
                displaySymbol = isin,
                name = resolvedName,
                logoUrl = StockRepository.resolveKnownFundLogoUrl(
                    name = resolvedName,
                    manager = resolvedManager,
                    symbol = isin,
                ),
                price = resolvedPrice,
                changePercent = resolvedChangePercent,
                trailingPeRatio = null,
                forwardPeRatio = null,
                pegRatio = null,
                psRatio = null,
                analystTargetOneYear = null,
                lastUpdateEpochSec = System.currentTimeMillis() / 1000L,
                sector = metadata.fundTypeName?.trim()?.ifBlank { null },
                industry = resolvedManager,
                country = normalizeCountry(metadata.adminCompanyCountry),
                exchange = "Fund",
                currency = resolvedCurrency,
                dividendPerShare = null,
                exDividendDate = null,
                earningsDate = metadata.navDate ?: history.lastOrNull()?.date,
                history = history,
                dividendHistory = emptyList(),
            )
        }
        return null
    }

    fun searchFunds(rawQuery: String, maxResults: Int = 5): List<StockSearchResult> {
        val query = rawQuery.trim()
        if (query.length < 2) return emptyList()
        val hits = runCatching { searchFundHits(query) }.getOrDefault(emptyList())
        if (hits.isEmpty()) return emptyList()
        val resolved = mutableListOf<StockSearchResult>()
        val seenSymbols = linkedSetOf<String>()
        for (hit in hits.take(maxResults)) {
            val directIsin = hit.isin?.takeIf { StockRepository.looksLikeIsin(it) }
            val metadata = if (directIsin == null) {
                runCatching { fetchFundGuide(hit.orderBookId, expectedIsin = null) }.getOrNull()
            } else {
                null
            }
            val isin = directIsin ?: metadata?.isin?.takeIf { StockRepository.looksLikeIsin(it) } ?: continue
            if (!seenSymbols.add(isin)) continue
            val name = metadata?.name?.ifBlank { hit.title } ?: hit.title.ifBlank { isin }
            resolved += StockSearchResult(
                symbol = isin,
                displaySymbol = isin,
                name = name,
            )
        }
        return resolved
    }

    private fun searchFundHits(query: String): List<AvanzaFundSearchHit> {
        val escaped = query.replace("\\", "\\\\").replace("\"", "\\\"")
        val requestBody = """{"query":"$escaped","searchFilter":{"types":["FUND"]},"screenSize":"DESKTOP","originPath":"/start","pagination":{"from":0,"size":10}}"""
        val payload = postJson(SEARCH_URL, requestBody)
        return parseSearchHits(payload)
    }

    private fun fetchFundGuide(orderBookId: String, expectedIsin: String?): AvanzaFundMetadata? {
        val payload = getJson("$FUND_GUIDE_URL/$orderBookId")
        return parseFundGuide(orderBookId = orderBookId, payload = payload, expectedIsin = expectedIsin)
    }

    private fun fetchFundHistory(orderBookId: String, latestNav: Double?): Pair<List<StockHistoricalPoint>, Boolean> {
        if (latestNav != null && latestNav.isFinite() && latestNav > 0.0) {
            val mergedByDate = linkedMapOf<LocalDate, Double>()
            // Fetch long-term weekly series first, then overlay 1-year daily resolution so both 1D/1W/1M and 5Y/All are accurate.
            val longTerm = runCatching {
                val payload = getJson("$FUND_CHART_URL/$orderBookId/five_years")
                parseFundGuideChart(payload, latestNav)
            }.getOrElse {
                runCatching {
                    val payload = getJson("$FUND_CHART_URL/$orderBookId/three_years")
                    parseFundGuideChart(payload, latestNav)
                }.getOrDefault(emptyList())
            }
            longTerm.forEach { pt -> mergedByDate[pt.date] = pt.close }

            val dailyOneYear = runCatching {
                val payload = getJson("$FUND_CHART_URL/$orderBookId/one_year")
                parseFundGuideChart(payload, latestNav)
            }.getOrDefault(emptyList())
            dailyOneYear.forEach { pt -> mergedByDate[pt.date] = pt.close }

            if (mergedByDate.isNotEmpty()) {
                return mergedByDate.entries
                    .sortedBy { it.key }
                    .map { (date, close) -> StockHistoricalPoint(date = date, close = close) } to true
            }
        }

        for (period in CHART_PERIODS) {
            val points = runCatching {
                val payload = getJson("$PRICE_CHART_URL/$orderBookId?timePeriod=$period&resolution=day")
                parsePriceChart(payload)
            }.getOrDefault(emptyList())
            if (points.isNotEmpty()) {
                return points to false
            }
        }
        return emptyList<StockHistoricalPoint>() to false
    }

    private fun getJson(url: String): JsonElement {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Avanza HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) error("Avanza returned an empty body")
            return json.parseToJsonElement(body)
        }
    }

    private fun postJson(url: String, body: String): JsonElement {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Avanza HTTP ${response.code}")
            }
            val responseBody = response.body?.string().orEmpty()
            if (responseBody.isBlank()) error("Avanza returned an empty body")
            return json.parseToJsonElement(responseBody)
        }
    }

    companion object {
        private const val SEARCH_URL = "https://www.avanza.se/_api/search/filtered-search"
        private const val FUND_GUIDE_URL = "https://www.avanza.se/_api/fund-guide/guide"
        private const val FUND_CHART_URL = "https://www.avanza.se/_api/fund-guide/chart"
        private const val PRICE_CHART_URL = "https://www.avanza.se/_api/price-chart/stock"
        private const val USER_AGENT = "Mozilla/5.0 (Android; Mobile) StockTracker/1.5"
        private const val MAX_SHARE_CLASS_PROBES = 5
        private val STOCKHOLM_ZONE: ZoneId = ZoneId.of("Europe/Stockholm")
        private val CHART_PERIODS = listOf("five_years", "three_years", "one_year")

        fun parseSearchHits(payload: JsonElement): List<AvanzaFundSearchHit> {
            val root = payload as? JsonObject ?: return emptyList()
            val hits = root["hits"] as? JsonArray ?: return emptyList()
            return hits.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val type = obj.stringField("type")
                if (type != null && !type.equals("FUND", ignoreCase = true)) return@mapNotNull null
                val orderBookId = obj.stringField("orderBookId")?.trim().orEmpty()
                if (orderBookId.isBlank()) return@mapNotNull null
                val title = obj.stringField("title")?.trim().orEmpty()
                val priceObj = obj["price"] as? JsonObject
                val lastPrice = priceObj?.stringField("last")?.toLocalizedAvanzaDouble()
                    ?: priceObj?.doubleField("last")
                val currency = priceObj?.stringField("currency")
                    ?.trim()
                    ?.uppercase(Locale.US)
                    ?.ifBlank { null }
                val isin = obj.stringField("isin")
                    ?.trim()
                    ?.uppercase(Locale.US)
                    ?.takeIf { it.isNotBlank() }
                AvanzaFundSearchHit(
                    orderBookId = orderBookId,
                    title = title,
                    lastPrice = lastPrice,
                    currency = currency,
                    isin = isin,
                )
            }.distinctBy(AvanzaFundSearchHit::orderBookId)
        }

        fun parseFundGuide(
            orderBookId: String,
            payload: JsonElement,
            expectedIsin: String? = null,
        ): AvanzaFundMetadata? {
            val root = payload as? JsonObject ?: return null
            val isin = root.stringField("isin")?.trim()?.uppercase(Locale.US).orEmpty()
            if (isin.isBlank()) return null
            if (expectedIsin != null && !isin.equals(expectedIsin.trim(), ignoreCase = true)) {
                return null
            }
            val name = root.stringField("name")?.trim().orEmpty().ifBlank { isin }
            val nav = root.doubleField("nav")?.takeIf { it.isFinite() && it > 0.0 }
            val navDate = root.stringField("navDate")
                ?.substringBefore('T')
                ?.let { raw -> runCatching { LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull() }
            val currency = root.stringField("currency")
                ?.trim()
                ?.uppercase(Locale.US)
                ?.ifBlank { null }
            val changePercent = root.doubleField("developmentOneDay")?.takeIf { it.isFinite() }
            val fundTypeName = root.stringField("fundTypeName")?.trim()?.ifBlank { null }
            val adminCompany = root["adminCompany"] as? JsonObject
            val adminCompanyName = adminCompany?.stringField("name")?.trim()?.ifBlank { null }
            val adminCompanyCountry = adminCompany?.stringField("country")?.trim()?.ifBlank { null }
            return AvanzaFundMetadata(
                orderBookId = orderBookId,
                isin = isin,
                name = name,
                nav = nav,
                navDate = navDate,
                currency = currency,
                changePercent = changePercent,
                fundTypeName = fundTypeName,
                adminCompanyName = adminCompanyName,
                adminCompanyCountry = adminCompanyCountry,
            )
        }

        fun parseFundGuideChart(payload: JsonElement, latestNav: Double): List<StockHistoricalPoint> {
            if (!latestNav.isFinite() || latestNav <= 0.0) return emptyList()
            val root = payload as? JsonObject ?: return emptyList()
            val dataSerie = root["dataSerie"] as? JsonArray ?: return emptyList()
            val rawByDate = linkedMapOf<LocalDate, Double>()
            dataSerie.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val timestampMs = obj.longField("x") ?: return@forEach
                val pctReturn = obj.doubleField("y")?.takeIf { it.isFinite() } ?: return@forEach
                val date = Instant.ofEpochMilli(timestampMs).atZone(STOCKHOLM_ZONE).toLocalDate()
                rawByDate[date] = pctReturn
            }
            if (rawByDate.isEmpty()) return emptyList()
            val ordered = rawByDate.entries.sortedBy { it.key }
            val lastPct = ordered.last().value
            val divisor = 1.0 + (lastPct / 100.0)
            if (!divisor.isFinite() || divisor <= 1e-6) return emptyList()
            val baselineNav = latestNav / divisor
            return ordered.mapNotNull { (date, pct) ->
                val nav = baselineNav * (1.0 + (pct / 100.0))
                if (nav.isFinite() && nav > 0.0) {
                    StockHistoricalPoint(date = date, close = nav)
                } else {
                    null
                }
            }
        }

        fun parsePriceChart(payload: JsonElement): List<StockHistoricalPoint> {
            val root = payload as? JsonObject ?: return emptyList()
            val ohlc = root["ohlc"] as? JsonArray ?: return emptyList()
            val byDate = linkedMapOf<LocalDate, Double>()
            ohlc.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val timestampMs = obj.longField("timestamp") ?: return@forEach
                val close = obj.doubleField("close")?.takeIf { it.isFinite() && it > 0.0 } ?: return@forEach
                val date = Instant.ofEpochMilli(timestampMs).atZone(STOCKHOLM_ZONE).toLocalDate()
                byDate[date] = close
            }
            return byDate.entries
                .sortedBy { it.key }
                .map { (date, close) -> StockHistoricalPoint(date = date, close = close) }
        }

        fun reconcileFundNavHistory(
            history: List<StockHistoricalPoint>,
            navDate: LocalDate?,
            resolvedPrice: Double,
            changePercent: Double?,
            scaledByLatestNav: Boolean,
        ): List<StockHistoricalPoint> {
            if (navDate == null || !resolvedPrice.isFinite() || resolvedPrice <= 0.0) return history
            if (history.isEmpty()) return emptyList()
            val ordered = history.sortedBy(StockHistoricalPoint::date)
            val last = ordered.last()
            return when {
                navDate.isAfter(last.date) -> {
                    if (scaledByLatestNav) {
                        if (changePercent == null || !changePercent.isFinite() || changePercent <= -100.0) {
                            // Scaled guide chart already anchored last.close to resolvedPrice; without
                            // an independent prior close, do not append a duplicate point that yields 0%.
                            return ordered
                        }
                        val factor = 1.0 / (1.0 + (changePercent / 100.0))
                        if (!factor.isFinite() || factor <= 0.0) return ordered
                        ordered.map { pt -> pt.copy(close = pt.close * factor) } +
                            StockHistoricalPoint(date = navDate, close = resolvedPrice)
                    } else {
                        ordered + StockHistoricalPoint(date = navDate, close = resolvedPrice)
                    }
                }
                navDate == last.date -> {
                    ordered.dropLast(1) + last.copy(close = resolvedPrice)
                }
                else -> ordered
            }
        }

        private fun normalizeCountry(raw: String?): String {
            val cleaned = raw?.trim().orEmpty()
            return when {
                cleaned.isBlank() -> "Sweden"
                cleaned.equals("Sverige", ignoreCase = true) -> "Sweden"
                else -> cleaned
            }
        }

        private fun computeHistoryChangePercent(history: List<StockHistoricalPoint>): Double? {
            if (history.size < 2) return null
            val previous = history[history.lastIndex - 1].close
            val latest = history.last().close
            if (!previous.isFinite() || previous <= 0.0 || !latest.isFinite()) return null
            return ((latest - previous) / previous) * 100.0
        }

        private fun JsonObject.stringField(key: String): String? {
            val primitive = this[key] as? JsonPrimitive ?: return null
            return if (primitive.isString) primitive.content else primitive.content.takeIf { it != "null" }
        }

        private fun JsonObject.doubleField(key: String): Double? {
            val primitive = this[key] as? JsonPrimitive ?: return null
            return primitive.content.toLocalizedAvanzaDouble()
        }

        private fun JsonObject.longField(key: String): Long? {
            val primitive = this[key] as? JsonPrimitive ?: return null
            return primitive.content.toLongOrNull()
        }

        private fun String.toLocalizedAvanzaDouble(): Double? {
            val cleaned = trim()
                .replace("\u2212", "-")
                .replace("\u00A0", "")
                .replace(" ", "")
                .replace("%", "")
                .replace(",", ".")
            if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true)) return null
            return cleaned.toDoubleOrNull()
        }
    }
}
