package com.roinur.stocktracker.data.local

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
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max

class StockLocalStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadHoldings(): List<StockHolding> {
        val raw = prefs.getString(KEY_HOLDINGS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (index in 0 until arr.length()) {
                    val obj = arr.optJSONObject(index) ?: continue
                    val id = obj.optInt("id", -1)
                    val symbol = StockRepository.normalizeSymbol(obj.optString("symbol", ""))
                    val shares = obj.optDouble("shares", Double.NaN)
                    val buyPrice = obj.optDouble("buyPrice", Double.NaN)
                    val collectionName = obj.optString("collectionName", "")
                    val companyName = obj.optString("companyName", "")
                    val sourceName = obj.optString("sourceName", "")
                    val notes = obj.optString("notes", "")
                    val customThumbnailUrl = obj.optString("customThumbnailUrl", "")
                    val cashInterestRatePercent = obj.optDouble("cashInterestRatePercent", 0.0)
                        .takeIf { it.isFinite() } ?: 0.0
                    val cashInterestCadence = obj.optString("cashInterestCadence", CashInterestCadence.YEARLY.name)
                        .uppercase()
                        .let { raw -> CashInterestCadence.entries.firstOrNull { it.name == raw } }
                        ?: CashInterestCadence.YEARLY
                    val cashInterestCompound = obj.optBoolean("cashInterestCompound", true)
                    val rating = obj.optInt("rating", 0).coerceIn(0, 5)
                    val pinned = obj.optBoolean("pinned", false)
                    val addedAt = obj.optString("addedAt", "")
                    if (id > 0 && symbol.isNotBlank() && shares.isFinite() && shares >= 0.0 && buyPrice.isFinite() && buyPrice >= 0.0) {
                        add(
                            StockHolding(
                                id = id,
                                symbol = symbol,
                                shares = shares,
                                buyPrice = buyPrice,
                                collectionName = collectionName,
                                companyName = companyName,
                                sourceName = sourceName,
                                notes = notes,
                                customThumbnailUrl = customThumbnailUrl,
                                cashInterestRatePercent = cashInterestRatePercent.coerceAtLeast(0.0),
                                cashInterestCadence = cashInterestCadence,
                                cashInterestCompound = cashInterestCompound,
                                rating = rating,
                                pinned = pinned,
                                addedAt = addedAt,
                            )
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveHoldings(holdings: List<StockHolding>) {
        prefs.edit().putString(KEY_HOLDINGS, encodeHoldings(holdings)).apply()
    }

    private fun encodeHoldings(holdings: List<StockHolding>): String {
        val array = JSONArray()
        holdings.forEach { holding ->
            array.put(
                JSONObject()
                    .put("id", holding.id)
                    .put("symbol", StockRepository.normalizeSymbol(holding.symbol))
                    .put("shares", holding.shares)
                    .put("buyPrice", holding.buyPrice)
                    .put("collectionName", holding.collectionName)
                    .put("companyName", holding.companyName)
                    .put("sourceName", holding.sourceName)
                    .put("notes", holding.notes)
                    .put("customThumbnailUrl", holding.customThumbnailUrl)
                    .put("cashInterestRatePercent", holding.cashInterestRatePercent.coerceAtLeast(0.0))
                    .put("cashInterestCadence", holding.cashInterestCadence.name)
                    .put("cashInterestCompound", holding.cashInterestCompound)
                    .put("rating", holding.rating.coerceIn(0, 5))
                    .put("pinned", holding.pinned)
                    .put("addedAt", holding.addedAt)
            )
        }
        return array.toString()
    }

    fun loadTransactions(existingHoldings: List<StockHolding>): List<StockTransaction> {
        val raw = prefs.getString(KEY_TRANSACTIONS, null).orEmpty()
        val persisted = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (index in 0 until arr.length()) {
                        val obj = arr.optJSONObject(index) ?: continue
                        val id = obj.optInt("id", -1)
                        val holdingId = obj.optInt("holdingId", -1)
                        val type = obj.optString("type", "").uppercase()
                            .let { rawType -> StockTransactionType.entries.firstOrNull { it.name == rawType } }
                            ?: continue
                        val shares = obj.optDouble("shares", Double.NaN)
                        val price = obj.optDouble("price", Double.NaN)
                        val fees = obj.optDouble("fees", 0.0).takeIf { it.isFinite() } ?: 0.0
                        val date = runCatching {
                            LocalDate.parse(obj.optString("date", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                        }.getOrNull() ?: continue
                        val createdAt = obj.optString("createdAt", "")
                        val settlementCurrency = obj.optString("settlementCurrency", "").trim().uppercase().ifBlank { null }
                        val settlementFxRate = obj.optDoubleOrNull("settlementFxRate")?.takeIf { it.isFinite() && it > 0.0 }
                        if (id > 0 && holdingId > 0 && shares.isFinite() && shares > 0.0 && price.isFinite() && price >= 0.0) {
                            add(
                                StockTransaction(
                                    id = id,
                                    holdingId = holdingId,
                                    type = type,
                                    shares = shares,
                                    price = price,
                                    date = date,
                                    fees = fees.coerceAtLeast(0.0),
                                    createdAt = createdAt,
                                    settlementCurrency = settlementCurrency,
                                    settlementFxRate = settlementFxRate,
                                )
                            )
                        }
                    }
                }
            }.getOrElse { emptyList() }
        }

        val holdingIdsWithTransactions = persisted.mapTo(linkedSetOf(), StockTransaction::holdingId)
        val synthesized = existingHoldings.mapNotNull { holding ->
            if (holding.id in holdingIdsWithTransactions) return@mapNotNull null
            if (holding.shares <= 0.0 || holding.buyPrice <= 0.0) return@mapNotNull null
            val date = parseHoldingDate(holding.addedAt) ?: LocalDate.now()
            StockTransaction(
                id = -holding.id,
                holdingId = holding.id,
                type = StockTransactionType.BUY,
                shares = holding.shares,
                price = holding.buyPrice,
                date = date,
                fees = 0.0,
                createdAt = holding.addedAt,
            )
        }
        return (persisted + synthesized).sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
    }

    fun saveTransactions(transactions: List<StockTransaction>) {
        prefs.edit().putString(KEY_TRANSACTIONS, encodeTransactions(transactions)).apply()
    }

    private fun encodeTransactions(transactions: List<StockTransaction>): String {
        val array = JSONArray()
        transactions
            .filter { it.id > 0 }
            .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
            .forEach { transaction ->
                val obj = JSONObject()
                    .put("id", transaction.id)
                    .put("holdingId", transaction.holdingId)
                    .put("type", transaction.type.name)
                    .put("shares", transaction.shares)
                    .put("price", transaction.price)
                    .put("date", transaction.date.toString())
                    .put("fees", transaction.fees)
                    .put("createdAt", transaction.createdAt)
                transaction.settlementCurrency?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.let {
                    obj.put("settlementCurrency", it)
                }
                transaction.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 }?.let {
                    obj.put("settlementFxRate", it)
                }
                array.put(obj)
            }
        return array.toString()
    }

    internal fun replacePortfolio(holdings: List<StockHolding>, backup: StockPortfolioBackup) {
        val committed = prefs.edit()
            .putString(KEY_HOLDINGS, encodeHoldings(holdings))
            .putString(KEY_TRANSACTIONS, encodeTransactions(backup.transactions))
            .putInt(KEY_NEXT_HOLDING_ID, maxOf(nextHoldingId(holdings), backup.nextHoldingId))
            .putInt(KEY_NEXT_TRANSACTION_ID, maxOf(nextTransactionId(backup.transactions), backup.nextTransactionId))
            .remove(KEY_SELECTED_SYMBOL)
            .commit()
        check(committed) { "Could not save the restored portfolio." }
    }

    fun nextHoldingId(existingHoldings: List<StockHolding>): Int {
        val maxExisting = existingHoldings.maxOfOrNull { it.id } ?: 0
        val persisted = prefs.getInt(KEY_NEXT_HOLDING_ID, maxExisting + 1)
        return max(maxExisting + 1, persisted).coerceAtLeast(1)
    }

    fun saveNextHoldingId(nextId: Int) {
        prefs.edit().putInt(KEY_NEXT_HOLDING_ID, nextId.coerceAtLeast(1)).apply()
    }

    fun nextTransactionId(existingTransactions: List<StockTransaction>): Int {
        val maxExisting = existingTransactions.filter { it.id > 0 }.maxOfOrNull { it.id } ?: 0
        val persisted = prefs.getInt(KEY_NEXT_TRANSACTION_ID, maxExisting + 1)
        return max(maxExisting + 1, persisted).coerceAtLeast(1)
    }

    fun saveNextTransactionId(nextId: Int) {
        prefs.edit().putInt(KEY_NEXT_TRANSACTION_ID, nextId.coerceAtLeast(1)).apply()
    }

    fun loadSelectedSymbol(defaultSymbol: String = "AAPL.US"): String {
        return prefs.getString(KEY_SELECTED_SYMBOL, defaultSymbol)
            ?.let(StockRepository::normalizeSymbol)
            ?: defaultSymbol
    }

    fun saveSelectedSymbol(symbol: String) {
        prefs.edit().putString(KEY_SELECTED_SYMBOL, StockRepository.normalizeSymbol(symbol)).apply()
    }

    fun loadSnapshotCache(): Map<String, StockSnapshot> = synchronized(snapshotCacheLock) {
        val raw = prefs.getString(KEY_SNAPSHOTS_CACHE, null).orEmpty()
        if (raw.isBlank()) return@synchronized emptyMap()
        return@synchronized runCatching {
            val root = JSONObject(raw)
            val out = linkedMapOf<String, StockSnapshot>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = StockRepository.normalizeSymbol(keys.next())
                val obj = root.optJSONObject(key) ?: continue
                val history = mutableListOf<StockHistoricalPoint>()
                val historyArray = obj.optJSONArray("history") ?: JSONArray()
                for (index in 0 until historyArray.length()) {
                    val point = historyArray.optJSONObject(index) ?: continue
                    val date = runCatching {
                        LocalDate.parse(point.optString("date", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                    }.getOrNull() ?: continue
                    val close = point.optDouble("close", Double.NaN)
                    if (!close.isFinite() || close <= 0.0) continue
                    history += StockHistoricalPoint(date = date, close = close)
                }
                val dividendHistory = mutableListOf<StockDividendEvent>()
                val dividendArray = obj.optJSONArray("dividendHistory") ?: JSONArray()
                for (index in 0 until dividendArray.length()) {
                    val point = dividendArray.optJSONObject(index) ?: continue
                    val date = runCatching {
                        LocalDate.parse(point.optString("date", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                    }.getOrNull() ?: continue
                    val amountPerShare = point.optDouble("amountPerShare", Double.NaN)
                    if (!amountPerShare.isFinite() || amountPerShare <= 0.0) continue
                    dividendHistory += StockDividendEvent(date = date, amountPerShare = amountPerShare)
                }
                val earningsHistory = mutableListOf<StockEarningsEvent>()
                val earningsArray = obj.optJSONArray("earningsHistory") ?: JSONArray()
                for (index in 0 until earningsArray.length()) {
                    val point = earningsArray.optJSONObject(index) ?: continue
                    val date = runCatching {
                        LocalDate.parse(point.optString("date", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                    }.getOrNull() ?: continue
                    earningsHistory += StockEarningsEvent(
                        date = date,
                        fiscalQuarter = point.optString("fiscalQuarter", "").ifBlank { null },
                        epsActual = point.optDoubleOrNull("epsActual"),
                        epsEstimate = point.optDoubleOrNull("epsEstimate"),
                        surprisePercent = point.optDoubleOrNull("surprisePercent"),
                    )
                }
                val price = obj.optDouble("price", Double.NaN)
                if (!price.isFinite() || price <= 0.0) continue
                out[key] = StockSnapshot(
                    symbol = key,
                    displaySymbol = obj.optString("displaySymbol", key.substringBefore(".")),
                    name = obj.optString("name", key.substringBefore(".")),
                    logoUrl = obj.optString("logoUrl", "").ifBlank { null },
                    price = price,
                    changePercent = obj.optDoubleOrNull("changePercent"),
                    trailingPeRatio = obj.optDoubleOrNull("trailingPeRatio"),
                    forwardPeRatio = obj.optDoubleOrNull("forwardPeRatio"),
                    pegRatio = obj.optDoubleOrNull("pegRatio"),
                    psRatio = obj.optDoubleOrNull("psRatio"),
                    analystTargetOneYear = obj.optDoubleOrNull("analystTargetOneYear"),
                    lastUpdateEpochSec = obj.optLongOrNull("lastUpdateEpochSec"),
                    sector = obj.optString("sector", "").ifBlank { null },
                    industry = obj.optString("industry", "").ifBlank { null },
                    country = obj.optString("country", "").ifBlank { null },
                    exchange = obj.optString("exchange", "").ifBlank { null },
                    currency = obj.optString("currency", "").ifBlank { null },
                    dividendPerShare = obj.optDoubleOrNull("dividendPerShare"),
                    exDividendDate = obj.optDateOrNull("exDividendDate"),
                    earningsDate = obj.optDateOrNull("earningsDate"),
                    history = history.sortedBy { it.date },
                    dividendHistory = dividendHistory.sortedBy { it.date },
                    earningsHistory = earningsHistory.sortedBy { it.date },
                )
            }
            out
        }.getOrElse { emptyMap() }
    }

    fun saveSnapshotCache(snapshots: Map<String, StockSnapshot>) = synchronized(snapshotCacheLock) {
        val root = JSONObject()
        snapshots.forEach { (symbol, snapshot) ->
            val historyArray = JSONArray()
            snapshot.history.forEach { point ->
                historyArray.put(
                    JSONObject()
                        .put("date", point.date.toString())
                        .put("close", point.close)
                )
            }
            val dividendArray = JSONArray()
            snapshot.dividendHistory.forEach { point ->
                dividendArray.put(
                    JSONObject()
                        .put("date", point.date.toString())
                        .put("amountPerShare", point.amountPerShare)
                )
            }
            val earningsArray = JSONArray()
            snapshot.earningsHistory.forEach { event ->
                earningsArray.put(
                    JSONObject()
                        .put("date", event.date.toString())
                        .put("fiscalQuarter", event.fiscalQuarter)
                        .put("epsActual", event.epsActual)
                        .put("epsEstimate", event.epsEstimate)
                        .put("surprisePercent", event.surprisePercent)
                )
            }
            root.put(
                StockRepository.normalizeSymbol(symbol),
                JSONObject()
                    .put("displaySymbol", snapshot.displaySymbol)
                    .put("name", snapshot.name)
                    .put("logoUrl", snapshot.logoUrl)
                    .put("price", snapshot.price)
                    .put("changePercent", snapshot.changePercent)
                    .put("trailingPeRatio", snapshot.trailingPeRatio)
                    .put("forwardPeRatio", snapshot.forwardPeRatio)
                    .put("pegRatio", snapshot.pegRatio)
                    .put("psRatio", snapshot.psRatio)
                    .put("analystTargetOneYear", snapshot.analystTargetOneYear)
                    .put("lastUpdateEpochSec", snapshot.lastUpdateEpochSec)
                    .put("sector", snapshot.sector)
                    .put("industry", snapshot.industry)
                    .put("country", snapshot.country)
                    .put("exchange", snapshot.exchange)
                    .put("currency", snapshot.currency)
                    .put("dividendPerShare", snapshot.dividendPerShare)
                    .put("exDividendDate", snapshot.exDividendDate?.toString())
                    .put("earningsDate", snapshot.earningsDate?.toString())
                    .put("history", historyArray)
                    .put("dividendHistory", dividendArray)
                    .put("earningsHistory", earningsArray)
            )
        }
        prefs.edit()
            .putString(KEY_SNAPSHOTS_CACHE, root.toString())
            .putLong(KEY_LAST_REFRESH_EPOCH_MS, System.currentTimeMillis())
            .apply()
    }

    internal fun mergeFundSnapshotsIntoCache(
        incomingSnapshots: Map<String, Pair<StockSnapshot, LocalDate?>>,
    ): Boolean = synchronized(snapshotCacheLock) {
        if (incomingSnapshots.isEmpty()) return@synchronized false
        val trackedSymbols = loadHoldings()
            .mapTo(hashSetOf()) { StockRepository.normalizeSymbol(it.symbol) }
        val current = loadSnapshotCache().toMutableMap()
        var changed = false
        incomingSnapshots.forEach { (rawSymbol, pair) ->
            val symbol = StockRepository.normalizeSymbol(rawSymbol)
            if (symbol !in trackedSymbols) return@forEach
            val (incoming, incomingNavDate) = pair
            val existing = current[symbol]
            val merged = mergeUpdatedFundSnapshot(
                existing = existing,
                incoming = incoming,
                incomingNavDate = incomingNavDate ?: incoming.fundNavDate(),
            ) ?: return@forEach
            val onlyTimestampChanged = existing != null &&
                existing.lastUpdateEpochSec != null &&
                merged.copy(lastUpdateEpochSec = existing.lastUpdateEpochSec) == existing
            if (!onlyTimestampChanged && merged != existing) {
                current[symbol] = merged
                changed = true
            }
        }
        if (changed) {
            saveSnapshotCache(current)
        }
        changed
    }

    fun loadExchangeRates(): Map<String, Double> {
        val raw = prefs.getString(KEY_EXCHANGE_RATES, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val rate = root.optDouble(key, Double.NaN)
                    if (rate.isFinite() && rate > 0.0) {
                        put(key, rate)
                    }
                }
            }
        }.getOrElse { emptyMap() }
    }

    fun saveExchangeRates(rates: Map<String, Double>) {
        val root = JSONObject()
        rates.forEach { (key, value) ->
            if (value.isFinite() && value > 0.0) {
                root.put(key, value)
            }
        }
        prefs.edit().putString(KEY_EXCHANGE_RATES, root.toString()).apply()
    }

    fun loadHistoricalExchangeRates(): Map<String, List<StockHistoricalPoint>> {
        val raw = prefs.getString(KEY_HISTORICAL_EXCHANGE_RATES, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = root.optJSONArray(key) ?: continue
                    val points = buildList {
                        for (i in 0 until arr.length()) {
                            val pt = arr.optJSONObject(i) ?: continue
                            val date = runCatching {
                                LocalDate.parse(pt.optString("d", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                            }.getOrNull() ?: continue
                            val close = pt.optDouble("c", Double.NaN)
                            if (close.isFinite() && close > 0.0) {
                                add(StockHistoricalPoint(date = date, close = close))
                            }
                        }
                    }.sortedBy(StockHistoricalPoint::date)
                    if (points.isNotEmpty()) {
                        put(key, points)
                    }
                }
            }
        }.getOrElse { emptyMap() }
    }

    fun saveHistoricalExchangeRates(series: Map<String, List<StockHistoricalPoint>>) {
        val root = JSONObject()
        series.forEach { (key, points) ->
            val arr = JSONArray()
            points
                .filter { it.close.isFinite() && it.close > 0.0 }
                .sortedBy(StockHistoricalPoint::date)
                .forEach { pt ->
                    arr.put(JSONObject().put("d", pt.date.toString()).put("c", pt.close))
                }
            if (arr.length() > 0) {
                root.put(key, arr)
            }
        }
        prefs.edit().putString(KEY_HISTORICAL_EXCHANGE_RATES, root.toString()).apply()
    }

    fun loadSelectedMarketIndexSymbols(): List<String> {
        val raw = prefs.getString(KEY_MARKET_INDICES_SELECTED, null).orEmpty()
        if (raw.isBlank()) return MarketIndexCatalog.DEFAULT_INDICES.map(MarketIndexSpec::symbol)
        val parsed = raw.split(',').map { it.trim() }.filter { it.isNotBlank() }
        return MarketIndexCatalog.resolveSelectedSpecs(parsed).map(MarketIndexSpec::symbol)
    }

    fun saveSelectedMarketIndexSymbols(symbols: List<String>) {
        val resolved = MarketIndexCatalog.resolveSelectedSpecs(symbols).map(MarketIndexSpec::symbol)
        prefs.edit().putString(KEY_MARKET_INDICES_SELECTED, resolved.joinToString(",")).apply()
    }

    fun loadMarketIndicesCache(): List<MarketIndexQuote> {
        val raw = prefs.getString(KEY_MARKET_INDICES_CACHE, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val symbol = obj.optString("symbol", "").trim()
                    val shortName = obj.optString("shortName", "").trim()
                    val subtitle = obj.optString("subtitle", "").trim()
                    val price = obj.optDouble("price", Double.NaN)
                    if (symbol.isBlank() || shortName.isBlank() || !price.isFinite() || price <= 0.0) continue
                    val currency = obj.optString("currency", "").ifBlank { null }
                    val isFx = obj.optBoolean("isFx", false)
                    val history = mutableListOf<StockHistoricalPoint>()
                    val historyArr = obj.optJSONArray("history") ?: JSONArray()
                    for (j in 0 until historyArr.length()) {
                        val pt = historyArr.optJSONObject(j) ?: continue
                        val date = runCatching {
                            LocalDate.parse(pt.optString("date", ""), DateTimeFormatter.ISO_LOCAL_DATE)
                        }.getOrNull() ?: continue
                        val close = pt.optDouble("close", Double.NaN)
                        if (close.isFinite() && close > 0.0) {
                            history += StockHistoricalPoint(date = date, close = close)
                        }
                    }
                    add(
                        MarketIndexQuote(
                            symbol = symbol,
                            shortName = shortName,
                            subtitle = subtitle,
                            price = price,
                            currency = currency,
                            isFx = isFx,
                            history = history.sortedBy(StockHistoricalPoint::date),
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveMarketIndicesCache(quotes: List<MarketIndexQuote>) {
        val arr = JSONArray()
        quotes.forEach { quote ->
            val historyArr = JSONArray()
            quote.history.forEach { pt ->
                historyArr.put(JSONObject().put("date", pt.date.toString()).put("close", pt.close))
            }
            arr.put(
                JSONObject()
                    .put("symbol", quote.symbol)
                    .put("shortName", quote.shortName)
                    .put("subtitle", quote.subtitle)
                    .put("price", quote.price)
                    .put("currency", quote.currency)
                    .put("isFx", quote.isFx)
                    .put("history", historyArr)
            )
        }
        prefs.edit().putString(KEY_MARKET_INDICES_CACHE, arr.toString()).apply()
    }

    internal fun loadFundNavObservations(): Map<String, FundNavObservation> {
        val raw = prefs.getString(KEY_FUND_NAV_OBSERVATIONS, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    val priceDate = obj.optDateOrNull("priceDate") ?: continue
                    val visibleDate = obj.optDateOrNull("visibleDate") ?: priceDate
                    put(StockRepository.normalizeSymbol(key), FundNavObservation(priceDate, visibleDate))
                }
            }
        }.getOrElse { emptyMap() }
    }

    internal fun recordFundNavObservations(
        incomingDates: Map<String, LocalDate>,
        observedToday: LocalDate = LocalDate.now(),
    ): Map<String, FundNavObservation> = synchronized(fundNavObservationLock) {
        val current = loadFundNavObservations().toMutableMap()
        if (incomingDates.isEmpty()) return@synchronized current
        var changed = false
        incomingDates.forEach { (rawSymbol, incomingPriceDate) ->
            val symbol = StockRepository.normalizeSymbol(rawSymbol)
            val existing = current[symbol]
            if (existing != null && incomingPriceDate.isBefore(existing.priceDate)) {
                return@forEach
            }
            val visibleDate = resolveFundVisibleDate(
                previousPriceDate = existing?.priceDate,
                previousVisibleDate = existing?.visibleDate,
                incomingPriceDate = incomingPriceDate,
                observedToday = observedToday,
            ) ?: incomingPriceDate
            val updated = FundNavObservation(priceDate = incomingPriceDate, visibleDate = visibleDate)
            if (updated != existing) {
                current[symbol] = updated
                changed = true
            }
        }
        if (changed) {
            val root = JSONObject()
            current.forEach { (symbol, obs) ->
                root.put(
                    symbol,
                    JSONObject()
                        .put("priceDate", obs.priceDate.toString())
                        .put("visibleDate", obs.visibleDate.toString())
                )
            }
            prefs.edit().putString(KEY_FUND_NAV_OBSERVATIONS, root.toString()).apply()
        }
        current
    }

    companion object {
        private val fundNavObservationLock = Any()
        private val snapshotCacheLock = Any()
        private const val PREFS_NAME = "stock_tracker_backend"
        private const val KEY_HOLDINGS = "holdings"
        private const val KEY_NEXT_HOLDING_ID = "next_holding_id"
        private const val KEY_TRANSACTIONS = "transactions"
        private const val KEY_NEXT_TRANSACTION_ID = "next_transaction_id"
        private const val KEY_SELECTED_SYMBOL = "selected_symbol"
        private const val KEY_SNAPSHOTS_CACHE = "snapshots_cache"
        private const val KEY_LAST_REFRESH_EPOCH_MS = "last_refresh_epoch_ms"
        private const val KEY_EXCHANGE_RATES = "exchange_rates_cache"
        private const val KEY_HISTORICAL_EXCHANGE_RATES = "historical_exchange_rates_cache"
        private const val KEY_MARKET_INDICES_CACHE = "market_indices_cache"
        private const val KEY_MARKET_INDICES_SELECTED = "market_indices_selected_symbols"
        private const val KEY_FUND_NAV_OBSERVATIONS = "fund_nav_observations"
    }
}

private fun JSONObject.optDoubleOrNull(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val value = optDouble(key, Double.NaN)
    return value.takeIf { it.isFinite() }
}

private fun JSONObject.optLongOrNull(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return runCatching { getLong(key) }.getOrNull()
}

private fun JSONObject.optDateOrNull(key: String): LocalDate? {
    if (!has(key) || isNull(key)) return null
    return runCatching {
        LocalDate.parse(optString(key, ""), DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()
}

private fun parseHoldingDate(raw: String): LocalDate? {
    val candidate = raw.trim()
    if (candidate.isBlank()) return null
    return runCatching {
        LocalDate.parse(candidate.substringBefore('T'), DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()
}
