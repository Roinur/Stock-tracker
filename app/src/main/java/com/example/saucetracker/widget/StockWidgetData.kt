package com.example.saucetracker.widget

import com.roinur.stocktracker.R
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
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

internal const val STOCK_WIDGET_PREFS = "stock_widget_runtime"

internal fun Context.stockWidgetPreferences() = getSharedPreferences(STOCK_WIDGET_PREFS, Context.MODE_PRIVATE)

internal fun stockWidgetSettings(context: Context): StockWidgetSettings = context.stockWidgetPreferences().let {
    StockWidgetSettings(
        it.getBoolean("open_portfolio_only", false), it.getBoolean("open_funds_only", false),
        StockDisplayCurrency.entries.firstOrNull { choice -> choice.name == it.getString("widget_currency", null) }
            ?: StockDisplayCurrency.AUTO,
        it.getBoolean("match_trackerhub_overlay", false),
    )
}

internal fun saveStockWidgetSettings(context: Context, settings: StockWidgetSettings) {
    val oldCurrency = stockWidgetSettings(context).currency
    context.stockWidgetPreferences().edit().putBoolean("open_portfolio_only", settings.portfolioOpenOnly)
        .putBoolean("open_funds_only", settings.fundsOpenOnly).putString("widget_currency", settings.currency.name)
        .putBoolean("match_trackerhub_overlay", settings.matchTrackerHubOverlay).apply()
    StockWidgetProvider.refresh(context)
    if (settings.currency != oldCurrency) StockWidgetFxWorker.request(context, replace = true)
}

internal fun stockWidgetFxRates(context: Context): Map<String, Double> {
    val raw = context.stockWidgetPreferences().getString("fx_rates", null) ?: return emptyMap()
    val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
    return buildMap {
        json.keys().forEach { key ->
            json.optDouble(key).takeIf { it.isFinite() && it > 0 }?.let { put(key, it) }
        }
    }
}

internal fun saveStockWidgetFxRates(context: Context, rates: Map<String, Double>) {
    context.stockWidgetPreferences().edit().putString("fx_rates", JSONObject(rates).toString()).apply()
}

internal fun widgetFund(holding: StockHolding): Boolean =
    holding.collectionName.equals("Funds", ignoreCase = true) ||
        StockRepository.looksLikeIsin(holding.symbol) || StockRepository.looksLikeYahooFundTicker(holding.symbol)

internal class StockWidgetData(private val context: Context) {
    private val locale = context.stockLocale()
    private val local = StockLocalStore(context)
    private val holdings = local.loadHoldings().filterNot { isCashSymbol(it.symbol) }
    private val snapshots = local.loadSnapshotCache()
    private val fundObservations = local.loadFundNavObservations()
    private val quotes = loadWidgetQuotes(context)
    private val settings = stockWidgetSettings(context)
    private val converter = StockCurrencyConverter(
        if (settings.currency == StockDisplayCurrency.AUTO) {
            stockWidgetFxRates(context) + local.loadExchangeRates()
        } else {
            local.loadExchangeRates() + stockWidgetFxRates(context)
        }
    )
    private val now = Instant.now().epochSecond
    private val appCurrency = runCatching {
        StockDisplayCurrency.valueOf(stockWidgetAppPrefs(context).getString("stock_display_currency", "AUTO") ?: "AUTO")
    }.getOrDefault(StockDisplayCurrency.AUTO)
    private val forcedCurrency = settings.currencyCode(appCurrency)

    private fun collection(holding: StockHolding) = holding.collectionName.ifBlank {
        if (holding.shares > 0) "Portfolio" else "Watchlist"
    }

    private fun sourceCurrency(holding: StockHolding): String? {
        val symbol = StockRepository.normalizeSymbol(holding.symbol)
        return StockPortfolioValuationEngine.inferCurrency(symbol, snapshots[symbol]?.currency ?: quotes[symbol]?.regular?.currency)
    }

    private val positions by lazy { holdings.filter { StockWidgetPage.HOME.accepts(collection(it), widgetFund(it), it.shares) } }
    private val summaryCurrency by lazy {
        forcedCurrency ?: positions.mapNotNull(::sourceCurrency).groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key
    }

    private fun regularQuote(holding: StockHolding, referenceDate: LocalDate = LocalDate.now()): WidgetRegularQuote? {
        val symbol = StockRepository.normalizeSymbol(holding.symbol)
        val snapshot = snapshots[symbol]
        val fund = widgetFund(holding)
        val obs = if (fund) fundObservations[symbol] else null
        val snapshotDate = if (fund) snapshot?.fundNavDate(referenceDate) else null
        val snapshotVisibleDate = if (fund) {
            resolveFundVisibleDate(obs?.priceDate, obs?.visibleDate, snapshotDate, referenceDate)
        } else {
            null
        }
        val stored = snapshot?.let {
            WidgetRegularQuote(it.price, it.changePercent, it.currency, it.lastUpdateEpochSec, snapshotDate, snapshotVisibleDate)
        }
        val background = quotes[symbol]?.regular?.let { bg ->
            if (!fund) {
                bg
            } else {
                val resolvedVisible = bg.fundVisibleDate
                    ?: resolveFundVisibleDate(obs?.priceDate, obs?.visibleDate, bg.fundPriceDate, referenceDate)
                bg.copy(fundVisibleDate = resolvedVisible)
            }
        }
        return newestWidgetQuote(stored, background, fund)
    }

    fun todaySummary(time: ZonedDateTime): WidgetDayTotals {
        val today = time.toLocalDate()
        val inputs = positions.map { holding ->
            val name = collection(holding)
            val fund = StockWidgetPage.FUNDS.accepts(name, widgetFund(holding), holding.shares)
            val portfolio = !fund && StockWidgetPage.PORTFOLIO.accepts(name, false, holding.shares)
            val quote = regularQuote(holding, today)?.let {
                if (widgetFund(holding) && it.fundPriceDate == null) null
                else it.copy(currency = it.currency ?: sourceCurrency(holding))
            }
            WidgetDayPosition(holding.shares, portfolio, fund, quote)
        }
        return widgetDayTotals(inputs, summaryCurrency, converter, today, time.zone)
    }

    fun sessionSummary(): Pair<WidgetSessionTotal?, Int> {
        val inputs = positions.map { holding ->
            val quote = quotes[StockRepository.normalizeSymbol(holding.symbol)]?.session
            WidgetSessionPosition(holding.shares, quote?.copy(currency = quote.currency ?: sourceCurrency(holding)))
        }
        return widgetSessionTotal(inputs, summaryCurrency, converter, now) to positions.size
    }

    fun rows(page: StockWidgetPage): List<StockWidgetRow> {
        return holdings.asSequence()
        .filter { page.accepts(collection(it), widgetFund(it), it.shares) }
        .filter { settings.includes(page, it.shares) }
        .sortedWith(compareByDescending<StockHolding> { it.pinned }.thenBy { it.symbol }.thenBy { it.id })
        .map { holding ->
            val symbol = StockRepository.normalizeSymbol(holding.symbol)
            val snapshot = snapshots[symbol]
            val quote = regularQuote(holding)
            val percent = quote?.percent?.takeIf { it.isFinite() && it > -100 }
            val nativePrice = quote?.price?.takeIf { it.isFinite() && it > 0 }
            val owned = page != StockWidgetPage.WATCHLIST && holding.shares > 0
            val units = if (owned) holding.shares else 1.0
            val source = quote?.currency ?: sourceCurrency(holding)
            val target = if (source != null) forcedCurrency ?: source else null
            val rate = converter.resolveRate(source, target)
            val value = nativePrice?.times(units)?.times(rate ?: 1.0)
            val delta = quote?.changePerUnit()?.times(units)?.times(rate ?: 1.0)
            val sharesLabel = java.text.NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 4 }.format(holding.shares)
            val collectionLabel = StockWidgetPage.entries.firstOrNull { it.title.equals(collection(holding), ignoreCase = true) }
                ?.localizedTitle(locale) ?: collection(holding)
            StockWidgetRow(
                id = holding.id,
                ticker = snapshot?.displaySymbol ?: StockRepository.displayTicker(symbol),
                name = snapshot?.name?.ifBlank { holding.companyName } ?: holding.companyName,
                note = when {
                    page == StockWidgetPage.WATCHLIST -> page.localizedTitle(locale)
                    owned -> "$sharesLabel ${locale.stockText("sh", "st")} · $collectionLabel"
                    else -> "${locale.stockText("Closed", "Stängd")} · $collectionLabel"
                },
                value = value,
                change = delta,
                percent = percent,
                currency = if (rate != null) target else source,
                time = quote?.time,
                logoUrl = holding.customThumbnailUrl.ifBlank { snapshot?.logoUrl.orEmpty() }.takeIf { it.isNotBlank() },
            )
        }.toList()
    }
}

internal fun loadWidgetQuotes(context: Context): Map<String, WidgetQuotes> {
    val raw = context.stockWidgetPreferences().getString("quotes", null) ?: return emptyMap()
    val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
    return buildMap {
        root.keys().forEach { symbol ->
            val item = root.optJSONObject(symbol) ?: return@forEach
            val regular = item.optJSONObject("regular")?.let {
                WidgetRegularQuote(
                    price = it.optDouble("price"),
                    percent = it.optDouble("percent").takeIf(Double::isFinite),
                    currency = it.optString("currency").ifBlank { null },
                    time = it.optLong("time").takeIf { time -> time > 0 },
                    fundPriceDate = runCatching { LocalDate.parse(it.optString("fundPriceDate")) }.getOrNull(),
                    fundVisibleDate = runCatching { LocalDate.parse(it.optString("fundVisibleDate")) }.getOrNull(),
                )
            }
            val session = item.optJSONObject("session")?.let {
                WidgetSessionQuote(it.optDouble("change"), it.optString("currency").ifBlank { null },
                    it.optBoolean("pre"), it.optLong("time"), it.optLong("validUntil"))
            }
            put(symbol, WidgetQuotes(regular, session, item.optLong("fetchedAt")))
        }
    }
}

internal fun saveWidgetQuotes(context: Context, quotes: Map<String, WidgetQuotes>) {
    val root = JSONObject()
    for ((symbol, quote) in quotes) {
        root.put(symbol, JSONObject().apply {
            put("fetchedAt", quote.fetchedAt)
            quote.regular?.let { item ->
                put("regular", JSONObject().apply {
                    put("price", item.price)
                    put("percent", item.percent)
                    put("currency", item.currency)
                    put("time", item.time)
                    put("fundPriceDate", item.fundPriceDate?.toString())
                    put("fundVisibleDate", item.fundVisibleDate?.toString())
                })
            }
            quote.session?.let { item ->
                put("session", JSONObject().apply {
                    put("change", item.change)
                    put("currency", item.currency)
                    put("pre", item.pre)
                    put("time", item.time)
                    put("validUntil", item.validUntil)
                })
            }
        })
    }
    context.stockWidgetPreferences().edit().putString("quotes", root.toString()).apply()
}
