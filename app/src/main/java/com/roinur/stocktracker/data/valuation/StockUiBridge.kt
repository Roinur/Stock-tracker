package com.roinur.stocktracker.data.valuation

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
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.absoluteValue

private const val STOCK_SOURCE_PREFIX = "stock://"
private const val CASH_SOURCE_PREFIX = "CASH."
private val STOCK_DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

data class ParsedStockInput(
    val symbol: String,
    val shares: Double?,
    val buyPrice: Double?,
)

data class StockRowPayload(
    val symbol: String,
    val displaySymbol: String,
    val sourceName: String?,
    val shares: Double,
    val collectionName: String,
    val changePercent: Double?,
    val sector: String?,
    val industry: String?,
    val country: String?,
    val exchange: String?,
    val currency: String?,
)

data class StockDetailPayload(
    val symbol: String,
    val displaySymbol: String,
    val companyName: String,
    val sourceName: String?,
    val notes: String?,
    val customThumbnailUrl: String?,
    val price: Double,
    val changePercent: Double?,
    val shares: Double,
    val buyPrice: Double,
    val collectionName: String,
    val currentValue: Double,
    val costBasis: Double,
    val unrealizedPnL: Double,
    val realizedPnL: Double,
    val dividendIncome: Double,
    val trailingPeRatio: Double?,
    val forwardPeRatio: Double?,
    val pegRatio: Double? = null,
    val psRatio: Double?,
    val analystTargetOneYear: Double?,
    val sector: String?,
    val industry: String?,
    val country: String?,
    val exchange: String?,
    val currency: String?,
    val dividendPerShare: Double?,
    val exDividendDate: String?,
    val earningsDate: String?,
    val updatedLabel: String?,
    val cashInterestRatePercent: Double?,
    val cashInterestCadence: CashInterestCadence?,
    val cashInterestCompound: Boolean,
    val history: List<StockHistoricalPoint>,
    val dividendHistory: List<StockDividendEvent> = emptyList(),
    val earningsHistory: List<StockEarningsEvent> = emptyList(),
)

fun stockSourceUrl(symbol: String): String = "$STOCK_SOURCE_PREFIX${StockRepository.normalizeSymbol(symbol)}"

fun isStockSourceUrl(sourceUrl: String): Boolean = sourceUrl.startsWith(STOCK_SOURCE_PREFIX)

fun stockSymbolFromSourceUrl(sourceUrl: String): String? {
    if (!isStockSourceUrl(sourceUrl)) return null
    return sourceUrl.removePrefix(STOCK_SOURCE_PREFIX).trim().takeIf { it.isNotBlank() }
}

fun stockFinanceUrl(symbol: String, exchange: String? = null): String {
    val normalized = StockRepository.normalizeSymbol(symbol)
    if (StockRepository.looksLikeIsin(normalized) || StockRepository.looksLikeYahooFundTicker(normalized) ||
        exchange.equals("Fund", ignoreCase = true)
    ) {
        val query = java.net.URLEncoder.encode(normalized, Charsets.UTF_8.name())
        return "https://www.avanza.se/fonder/lista.html?query=$query"
    }
    val ticker = StockRepository.displayTicker(normalized).uppercase(Locale.US)
    val ex = exchange?.trim()?.uppercase(Locale.US).orEmpty()
    val suffix = normalized.substringAfter('.', "")
    return when {
        ex in setOf("NYSE", "NYQ", "XNYS", "NYS") || ex.contains("NEW YORK") ->
            "https://www.nyse.com/quote/XNYS:$ticker"
        ex in setOf("ASE", "AMEX", "XASE") || ex.contains("NYSE AMERICAN") ->
            "https://www.nyse.com/quote/XASE:$ticker"
        ex in setOf("PCX", "ARCX", "ARCA") || ex.contains("ARCA") ->
            "https://www.nyse.com/quote/ARCX:$ticker"
        suffix == "ST" || ex in setOf("ST", "STO", "XSTO", "OMX", "OMXSTO", "STOCKHOLM") ->
            "https://www.tradingview.com/symbols/OMXSTO-${ticker.replace('-', '_')}/"
        else ->
            "https://www.nasdaq.com/market-activity/stocks/${ticker.lowercase(Locale.US)}/advanced-charting"
    }
}

fun buildCashSymbol(id: Int, currency: String): String {
    val normalizedCurrency = currency.trim().uppercase(Locale.US).ifBlank { "SEK" }
    return "$CASH_SOURCE_PREFIX$normalizedCurrency.$id"
}

fun isCashSymbol(symbol: String): Boolean {
    return symbol.trim().uppercase(Locale.US).startsWith(CASH_SOURCE_PREFIX)
}

fun cashCurrencyFromSymbol(symbol: String): String? {
    if (!isCashSymbol(symbol)) return null
    val remainder = symbol.trim().uppercase(Locale.US).removePrefix(CASH_SOURCE_PREFIX)
    return remainder.substringBefore('.').trim().ifBlank { null }
}

fun stockIdentifierLabel(symbol: String): String {
    val normalized = StockRepository.normalizeSymbol(symbol)
    return when {
        isCashSymbol(normalized) -> "Source"
        StockRepository.looksLikeIsin(normalized) -> "ISIN"
        else -> "Ticker"
    }
}

fun stockIdentifierValue(symbol: String, displaySymbol: String, companyName: String? = null, sourceName: String? = null): String {
    val normalized = StockRepository.normalizeSymbol(symbol)
    return when {
        isCashSymbol(normalized) -> sourceName?.trim().orEmpty().ifBlank {
            companyName?.trim().orEmpty()
        }.ifBlank {
            displaySymbol.trim().ifBlank { "Cash" }
        }
        StockRepository.looksLikeIsin(normalized) -> normalized
        else -> displaySymbol.trim().ifBlank { StockRepository.displayTicker(normalized) }
    }
}

fun stockIdentifierDisplay(symbol: String, displaySymbol: String, companyName: String? = null, sourceName: String? = null): String {
    return "${stockIdentifierLabel(symbol)}: ${stockIdentifierValue(symbol, displaySymbol, companyName, sourceName)}"
}

fun stableStockTagId(type: String, name: String): Long {
    val key = "${type.trim().lowercase(Locale.US)}:${name.trim().lowercase(Locale.US)}"
    return key.hashCode().toLong().absoluteValue.coerceAtLeast(1L)
}

fun parseStockInput(rawInput: String): ParsedStockInput? {
    val sanitized = rawInput.trim().replace(',', ' ')
    if (sanitized.isBlank()) return null
    val parts = sanitized.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (parts.isEmpty()) return null
    val symbol = parts.first()
        .trim()
        .uppercase(Locale.US)
        .removePrefix("$")
        .removeSuffix(",")
    if (symbol.isBlank()) return null

    val shares = parts.getOrNull(1)?.toDoubleOrNull()
    val buyPrice = parts.getOrNull(2)?.toDoubleOrNull()
    return ParsedStockInput(
        symbol = symbol,
        shares = shares,
        buyPrice = buyPrice,
    )
}

fun toStockEntryRow(
    holding: StockHolding,
    snapshot: StockSnapshot?,
): EntryRow {
    val inWatchlist = holding.collectionName.equals("Watchlist", ignoreCase = true)
    val currentName = snapshot?.name?.takeIf { it.isNotBlank() }
        ?: holding.companyName.takeIf { it.isNotBlank() }
        ?: if (isCashSymbol(holding.symbol)) "Cash" else StockRepository.displayTicker(holding.symbol)
    val displaySymbol = snapshot?.displaySymbol?.ifBlank { null }
        ?: when {
            isCashSymbol(holding.symbol) -> holding.companyName.ifBlank { "Cash" }
            StockRepository.looksLikeIsin(holding.symbol) -> StockRepository.normalizeSymbol(holding.symbol)
            else -> StockRepository.displayTicker(holding.symbol)
        }
    val rowPayload = encodeStockRowPayload(
        symbol = holding.symbol,
        displaySymbol = displaySymbol,
        sourceName = holding.sourceName.ifBlank { null },
        shares = holding.shares,
        collectionName = holding.collectionName,
        changePercent = snapshot?.changePercent,
        sector = snapshot?.sector,
        industry = snapshot?.industry,
        country = snapshot?.country,
        exchange = snapshot?.exchange,
        currency = snapshot?.currency,
    )
    return EntryRow(
        code = holding.id,
        title = currentName,
        numPages = holding.shares.coerceAtLeast(0.0).toInt(),
        uploadDate = formatStockPercent(snapshot?.changePercent),
        addedAt = holding.addedAt,
        rating = holding.rating.coerceIn(0, 5),
        isRead = !inWatchlist,
        pinned = holding.pinned,
        fetchedAt = snapshot?.lastUpdateEpochSec?.toString().orEmpty(),
        sourceUrl = stockSourceUrl(holding.symbol),
        thumbnailUrl = snapshot?.logoUrl.orEmpty(),
        tags = rowPayload,
    )
}

fun toStockEntryDetail(
    holding: StockHolding,
    snapshot: StockSnapshot?,
    nowUtc: String,
    realizedPnL: Double = 0.0,
    dividendIncome: Double = 0.0,
): EntryDetail {
    val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
    val inWatchlist = holding.collectionName.equals("Watchlist", ignoreCase = true)
    val resolvedSnapshot = snapshot ?: StockSnapshot(
        symbol = normalizedSymbol,
        displaySymbol = when {
            isCashSymbol(normalizedSymbol) -> holding.companyName.ifBlank { "Cash" }
            StockRepository.looksLikeIsin(normalizedSymbol) -> normalizedSymbol
            else -> StockRepository.displayTicker(normalizedSymbol)
        },
        name = holding.companyName.ifBlank {
            if (isCashSymbol(normalizedSymbol)) "Cash" else StockRepository.displayTicker(normalizedSymbol)
        },
        logoUrl = null,
        price = holding.buyPrice,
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
        currency = cashCurrencyFromSymbol(normalizedSymbol),
        dividendPerShare = null,
        exDividendDate = null,
        earningsDate = null,
        history = emptyList(),
        dividendHistory = emptyList(),
    )
    val currentValue = resolvedSnapshot.price * holding.shares.coerceAtLeast(0.0)
    val costBasis = holding.buyPrice * holding.shares.coerceAtLeast(0.0)
    val updatedLabel = resolvedSnapshot.lastUpdateEpochSec?.let {
        runCatching {
            Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC).toLocalDate().format(STOCK_DAY_FORMAT)
        }.getOrNull()
    }
    return EntryDetail(
        code = holding.id,
        title = resolvedSnapshot.name,
        subtitle = stockIdentifierDisplay(
            symbol = normalizedSymbol,
            displaySymbol = resolvedSnapshot.displaySymbol,
            companyName = resolvedSnapshot.name,
            sourceName = holding.sourceName.ifBlank { null }
        ),
        sourceUrl = stockSourceUrl(normalizedSymbol),
        mediaId = 0L,
        coverExt = "",
        numPages = holding.shares.coerceAtLeast(0.0).toInt(),
        uploadDate = updatedLabel.orEmpty(),
        rating = holding.rating.coerceIn(0, 5),
        isRead = !inWatchlist,
        readAt = if (!inWatchlist) holding.addedAt else "",
        fetchedAt = updatedLabel ?: nowUtc,
        addedAt = holding.addedAt,
        thumbnailUrl = resolvedSnapshot.logoUrl.orEmpty(),
        tagsByType = mapOf(
            "stock_symbol" to listOf(normalizedSymbol),
            "stock_display_symbol" to listOf(resolvedSnapshot.displaySymbol),
            "stock_company" to listOf(resolvedSnapshot.name),
            "stock_source_name" to listOf(holding.sourceName),
            "stock_notes" to listOf(holding.notes),
            "stock_custom_thumbnail" to listOf(holding.customThumbnailUrl),
            "stock_price" to listOf(resolvedSnapshot.price.toString()),
            "stock_change_pct" to listOf((resolvedSnapshot.changePercent ?: Double.NaN).toString()),
            "stock_shares" to listOf(holding.shares.toString()),
            "stock_buy_price" to listOf(holding.buyPrice.toString()),
            "stock_collection_name" to listOf(holding.collectionName),
            "stock_current_value" to listOf(currentValue.toString()),
            "stock_cost_basis" to listOf(costBasis.toString()),
            "stock_unrealized_pnl" to listOf((currentValue - costBasis).toString()),
            "stock_realized_pnl" to listOf(realizedPnL.toString()),
            "stock_dividend_income" to listOf(dividendIncome.toString()),
            "stock_trailing_pe" to listOf((resolvedSnapshot.trailingPeRatio ?: Double.NaN).toString()),
            "stock_forward_pe" to listOf((resolvedSnapshot.forwardPeRatio ?: Double.NaN).toString()),
            "stock_peg_ratio" to listOf((resolvedSnapshot.pegRatio ?: Double.NaN).toString()),
            "stock_ps_ratio" to listOf((resolvedSnapshot.psRatio ?: Double.NaN).toString()),
            "stock_target_price" to listOf((resolvedSnapshot.analystTargetOneYear ?: Double.NaN).toString()),
            "stock_sector" to listOf(resolvedSnapshot.sector.orEmpty()),
            "stock_industry" to listOf(resolvedSnapshot.industry.orEmpty()),
            "stock_country" to listOf(resolvedSnapshot.country.orEmpty()),
            "stock_exchange" to listOf(resolvedSnapshot.exchange.orEmpty()),
            "stock_currency" to listOf(resolvedSnapshot.currency.orEmpty()),
            "stock_dividend_per_share" to listOf((resolvedSnapshot.dividendPerShare ?: Double.NaN).toString()),
            "stock_ex_dividend_date" to listOf(resolvedSnapshot.exDividendDate?.toString().orEmpty()),
            "stock_earnings_date" to listOf(resolvedSnapshot.earningsDate?.toString().orEmpty()),
            "stock_updated_label" to listOf(updatedLabel.orEmpty()),
            "stock_cash_interest_rate_percent" to listOf(holding.cashInterestRatePercent.toString()),
            "stock_cash_interest_cadence" to listOf(holding.cashInterestCadence.name),
            "stock_cash_interest_compound" to listOf(holding.cashInterestCompound.toString()),
            "stock_history" to resolvedSnapshot.history.map { "${it.date}|${it.close}" },
            "stock_dividend_history" to resolvedSnapshot.dividendHistory.map { "${it.date}|${it.amountPerShare}" },
            "stock_earnings_history" to resolvedSnapshot.earningsHistory.map { ev ->
                listOf(
                    ev.date.toString(),
                    ev.fiscalQuarter.orEmpty().replace("|", " "),
                    ev.epsActual?.toString().orEmpty(),
                    ev.epsEstimate?.toString().orEmpty(),
                    ev.surprisePercent?.toString().orEmpty(),
                ).joinToString("|")
            },
        ),
    )
}

fun decodeStockRowPayload(entry: EntryRow): StockRowPayload? {
    if (!isStockSourceUrl(entry.sourceUrl)) return null
    val parts = entry.tags
        .split('|')
        .mapNotNull { chunk ->
            val index = chunk.indexOf('=')
            if (index <= 0) return@mapNotNull null
            chunk.substring(0, index) to chunk.substring(index + 1)
        }
        .toMap()
    return StockRowPayload(
        symbol = parts["symbol"].orEmpty(),
        displaySymbol = parts["ticker"].orEmpty().ifBlank {
            stockSymbolFromSourceUrl(entry.sourceUrl)?.let(StockRepository::displayTicker).orEmpty()
        },
        sourceName = parts["source"]?.ifBlank { null },
        shares = parts["shares"]?.toDoubleOrNull() ?: 0.0,
        collectionName = parts["collection"].orEmpty(),
        changePercent = parts["change"]?.toDoubleOrNull(),
        sector = parts["sector"]?.ifBlank { null },
        industry = parts["industry"]?.ifBlank { null },
        country = parts["country"]?.ifBlank { null },
        exchange = parts["exchange"]?.ifBlank { null },
        currency = parts["currency"]?.ifBlank { null },
    )
}

fun decodeStockDetailPayload(detail: EntryDetail): StockDetailPayload? {
    if (!isStockSourceUrl(detail.sourceUrl)) return null
    val tags = detail.tagsByType
    val history = tags["stock_history"].orEmpty().mapNotNull { raw ->
        val pieces = raw.split('|')
        if (pieces.size != 2) return@mapNotNull null
        val date = runCatching { LocalDate.parse(pieces[0]) }.getOrNull() ?: return@mapNotNull null
        val close = pieces[1].toDoubleOrNull() ?: return@mapNotNull null
        StockHistoricalPoint(date = date, close = close)
    }
    val dividendHistory = tags["stock_dividend_history"].orEmpty().mapNotNull { raw ->
        val pieces = raw.split('|')
        if (pieces.size != 2) return@mapNotNull null
        val date = runCatching { LocalDate.parse(pieces[0]) }.getOrNull() ?: return@mapNotNull null
        val amount = pieces[1].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
        StockDividendEvent(date = date, amountPerShare = amount)
    }
    val earningsHistory = tags["stock_earnings_history"].orEmpty().mapNotNull { raw ->
        val pieces = raw.split('|')
        if (pieces.isEmpty()) return@mapNotNull null
        val date = runCatching { LocalDate.parse(pieces[0]) }.getOrNull() ?: return@mapNotNull null
        StockEarningsEvent(
            date = date,
            fiscalQuarter = pieces.getOrNull(1)?.trim()?.ifBlank { null },
            epsActual = pieces.getOrNull(2)?.toDoubleOrNull()?.takeIf { it.isFinite() },
            epsEstimate = pieces.getOrNull(3)?.toDoubleOrNull()?.takeIf { it.isFinite() },
            surprisePercent = pieces.getOrNull(4)?.toDoubleOrNull()?.takeIf { it.isFinite() },
        )
    }
    return StockDetailPayload(
        symbol = tags.firstValue("stock_symbol") ?: return null,
        displaySymbol = tags.firstValue("stock_display_symbol")
            ?: StockRepository.displayTicker(tags.firstValue("stock_symbol") ?: return null),
        companyName = tags.firstValue("stock_company").orEmpty().ifBlank { detail.title },
        sourceName = tags.firstValue("stock_source_name")?.ifBlank { null },
        notes = tags.firstValue("stock_notes"),
        customThumbnailUrl = tags.firstValue("stock_custom_thumbnail"),
        price = tags.firstDouble("stock_price") ?: 0.0,
        changePercent = tags.firstDouble("stock_change_pct"),
        shares = tags.firstDouble("stock_shares") ?: 0.0,
        buyPrice = tags.firstDouble("stock_buy_price") ?: 0.0,
        collectionName = tags.firstValue("stock_collection_name").orEmpty(),
        currentValue = tags.firstDouble("stock_current_value") ?: 0.0,
        costBasis = tags.firstDouble("stock_cost_basis") ?: 0.0,
        unrealizedPnL = tags.firstDouble("stock_unrealized_pnl") ?: 0.0,
        realizedPnL = tags.firstDouble("stock_realized_pnl") ?: 0.0,
        dividendIncome = tags.firstDouble("stock_dividend_income") ?: 0.0,
        trailingPeRatio = tags.firstDouble("stock_trailing_pe"),
        forwardPeRatio = tags.firstDouble("stock_forward_pe"),
        pegRatio = tags.firstDouble("stock_peg_ratio"),
        psRatio = tags.firstDouble("stock_ps_ratio"),
        analystTargetOneYear = tags.firstDouble("stock_target_price"),
        sector = tags.firstValue("stock_sector")?.ifBlank { null },
        industry = tags.firstValue("stock_industry")?.ifBlank { null },
        country = tags.firstValue("stock_country")?.ifBlank { null },
        exchange = tags.firstValue("stock_exchange")?.ifBlank { null },
        currency = tags.firstValue("stock_currency")?.ifBlank { null },
        dividendPerShare = tags.firstDouble("stock_dividend_per_share"),
        exDividendDate = tags.firstValue("stock_ex_dividend_date")?.ifBlank { null },
        earningsDate = tags.firstValue("stock_earnings_date")?.ifBlank { null },
        updatedLabel = tags.firstValue("stock_updated_label")?.ifBlank { null },
        cashInterestRatePercent = tags.firstDouble("stock_cash_interest_rate_percent"),
        cashInterestCadence = tags.firstValue("stock_cash_interest_cadence")
            ?.uppercase(Locale.US)
            ?.let { raw -> CashInterestCadence.entries.firstOrNull { it.name == raw } },
        cashInterestCompound = tags.firstValue("stock_cash_interest_compound")?.toBooleanStrictOrNull() ?: true,
        history = history.sortedBy { it.date },
        dividendHistory = dividendHistory.sortedBy { it.date },
        earningsHistory = earningsHistory.sortedBy { it.date },
    )
}

private fun encodeStockRowPayload(
    symbol: String,
    displaySymbol: String,
    sourceName: String?,
    shares: Double,
    collectionName: String,
    changePercent: Double?,
    sector: String?,
    industry: String?,
    country: String?,
    exchange: String?,
    currency: String?,
): String {
    return listOf(
        "symbol=${StockRepository.normalizeSymbol(symbol)}",
        "ticker=${displaySymbol.trim()}",
        "source=${sourceName.orEmpty().trim()}",
        "shares=$shares",
        "collection=${collectionName.trim()}",
        "change=${changePercent ?: Double.NaN}",
        "sector=${sector.orEmpty()}",
        "industry=${industry.orEmpty()}",
        "country=${country.orEmpty()}",
        "exchange=${exchange.orEmpty()}",
        "currency=${currency.orEmpty()}",
    ).joinToString("|")
}

private fun formatStockPercent(value: Double?): String {
    if (value == null || !value.isFinite()) return "-"
    val prefix = if (value > 0.0) "+" else ""
    return "$prefix${"%.2f".format(Locale.US, value)}%"
}

private fun Map<String, List<String>>.firstValue(key: String): String? {
    return this[key]?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
}

private fun Map<String, List<String>>.firstDouble(key: String): Double? {
    val value = this[key]?.firstOrNull()?.trim().orEmpty()
    if (value.isBlank()) return null
    val parsed = value.toDoubleOrNull()
    return parsed?.takeIf { it.isFinite() }
}
