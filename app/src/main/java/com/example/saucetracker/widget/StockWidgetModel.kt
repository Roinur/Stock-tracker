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

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

internal enum class StockWidgetPage(val title: String) {
    HOME("Home"), PORTFOLIO("Portfolio"), WATCHLIST("Watchlist"), FUNDS("Funds");

    fun next() = entries[(ordinal + 1) % entries.size]
    fun previous() = entries[(ordinal + entries.lastIndex) % entries.size]
    fun localizedTitle(locale: Locale) = locale.stockText(title, when (this) {
        HOME -> "Översikt"
        PORTFOLIO -> "Portfölj"
        WATCHLIST -> "Bevakningslista"
        FUNDS -> "Fonder"
    })
    fun accepts(collection: String, fund: Boolean, shares: Double): Boolean = when (this) {
        HOME -> shares > 0 && !collection.equals("Watchlist", ignoreCase = true)
        PORTFOLIO -> collection.equals("Portfolio", ignoreCase = true)
        WATCHLIST -> collection.equals("Watchlist", ignoreCase = true)
        FUNDS -> !collection.equals("Watchlist", ignoreCase = true) &&
            (fund || collection.equals("Funds", ignoreCase = true))
    }
}

internal data class StockWidgetSettings(
    val portfolioOpenOnly: Boolean = false,
    val fundsOpenOnly: Boolean = false,
    val currency: StockDisplayCurrency = StockDisplayCurrency.AUTO,
    val matchTrackerHubOverlay: Boolean = false,
) {
    fun currencyCode(appCurrency: StockDisplayCurrency): String? = currency.currencyCode ?: appCurrency.currencyCode
    fun includes(page: StockWidgetPage, shares: Double): Boolean =
        shares > 0 || when (page) {
            StockWidgetPage.PORTFOLIO -> !portfolioOpenOnly
            StockWidgetPage.FUNDS -> !fundsOpenOnly
            else -> true
        }
}

internal data class WidgetSessionQuote(
    val change: Double, val currency: String?, val pre: Boolean, val time: Long, val validUntil: Long
)

internal data class WidgetRegularQuote(
    val price: Double, val percent: Double?, val currency: String?, val time: Long?,
    val fundPriceDate: LocalDate? = null,
    val fundVisibleDate: LocalDate? = null,
) {
    fun changePerUnit(): Double? {
        val pct = percent?.takeIf { it.isFinite() && it > -100 } ?: return null
        return (price * (pct / (100 + pct))).takeIf { it.isFinite() && price > 0 }
    }
}

internal fun newestWidgetQuote(
    current: WidgetRegularQuote?,
    incoming: WidgetRegularQuote?,
    fund: Boolean,
): WidgetRegularQuote? {
    if (current == null || incoming == null) return incoming ?: current
    if (fund && current.fundPriceDate != incoming.fundPriceDate) {
        val currentDate = current.fundPriceDate
        val incomingDate = incoming.fundPriceDate
        return if (incomingDate != null && (currentDate == null || incomingDate > currentDate)) incoming else current
    }
    if (fund) {
        val sharedVisibleDate = listOfNotNull(current.fundVisibleDate, incoming.fundVisibleDate).minOrNull()
        val chosen = when {
            incoming.percent != null && current.percent == null -> incoming
            current.percent != null && incoming.percent == null -> current
            (incoming.time ?: 0L) >= (current.time ?: 0L) -> incoming
            else -> current
        }
        return if (sharedVisibleDate != null && chosen.fundVisibleDate != sharedVisibleDate) {
            chosen.copy(fundVisibleDate = sharedVisibleDate)
        } else {
            chosen
        }
    }
    return if ((incoming.time ?: 0L) >= (current.time ?: 0L)) incoming else current
}

internal data class WidgetDayPosition(
    val shares: Double, val portfolio: Boolean, val fund: Boolean, val quote: WidgetRegularQuote?
)

internal data class WidgetDayTotals(
    val savings: Double?, val portfolio: Double?, val funds: Double?,
    val currency: String?, val covered: Int, val count: Int,
)

internal fun widgetDayTotals(
    positions: List<WidgetDayPosition>,
    currency: String?,
    converter: StockCurrencyConverter,
    date: LocalDate,
    zone: ZoneId,
): WidgetDayTotals {
    val changes = if (currency == null) emptyList() else positions.mapNotNull { position ->
        val quote = position.quote ?: return@mapNotNull null
        val quoteDate = quote.fundVisibleDate
            ?: quote.fundPriceDate
            ?: quote.time?.let { Instant.ofEpochSecond(it).atZone(zone).toLocalDate() }
        val source = quote.currency ?: return@mapNotNull null
        if (quoteDate != date || position.shares <= 0) return@mapNotNull null
        val change = (quote.changePerUnit() ?: return@mapNotNull null) * position.shares
        val converted = converter.convert(change, source, currency)
        if (!converted.converted || !converted.amount.isFinite()) return@mapNotNull null
        position to converted.amount
    }
    fun subtotal(group: List<Pair<WidgetDayPosition, Double>>) =
        if (group.isEmpty()) null else group.sumOf { it.second }
    return WidgetDayTotals(
        savings = subtotal(changes),
        portfolio = subtotal(changes.filter { it.first.portfolio }),
        funds = subtotal(changes.filter { it.first.fund }),
        currency = currency, covered = changes.size, count = positions.size,
    )
}

internal data class WidgetQuotes(val regular: WidgetRegularQuote?, val session: WidgetSessionQuote?, val fetchedAt: Long)

internal data class StockWidgetRow(
    val id: Int,
    val ticker: String,
    val name: String,
    val note: String,
    val value: Double?,
    val change: Double?,
    val percent: Double?,
    val currency: String?,
    val time: Long?,
    val logoUrl: String?,
)

internal data class WidgetSessionPosition(val shares: Double, val quote: WidgetSessionQuote?)
internal data class WidgetSessionTotal(val change: Double, val currency: String, val covered: Int, val time: Long)

internal fun widgetSessionTotal(
    positions: List<WidgetSessionPosition>,
    currency: String?,
    converter: StockCurrencyConverter,
    now: Long,
): WidgetSessionTotal? {
    if (currency == null) return null
    val valid = positions.mapNotNull { (shares, quote) ->
        quote?.takeIf { shares > 0 && it.time <= now && it.validUntil > now }?.let { shares to it }
    }
    // During pre-market, never add yesterday's after-hours movement to today's session.
    val latest = valid.maxByOrNull { it.second.time }?.second ?: return null
    val total = valid.filter { ( _, quote) ->
        quote.pre == latest.pre && quote.validUntil == latest.validUntil
    }.mapNotNull { (shares, quote) ->
        val source = quote.currency ?: return@mapNotNull null
        converter.convert(quote.change * shares, source, currency)
            .takeIf { it.converted && it.amount.isFinite() }?.amount
    }
    if (total.isEmpty()) return null
    return WidgetSessionTotal(total.sum(), currency, total.size, latest.time)
}

internal fun widgetGreeting(now: ZonedDateTime, locale: Locale): String =
    if (locale.language == "sv") {
        when (now.hour) {
            in 5..10 -> "God morgon"
            in 11..16 -> "Hej"
            else -> "God kväll"
        }
    } else {
        when (now.hour) {
            in 5..10 -> "Good morning"
            in 11..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

internal fun widgetMoney(value: Double?, currency: String?, locale: Locale, signed: Boolean = false): String {
    if (value == null || !value.isFinite()) return "—"
    val code = currency ?: return "—"
    val f = java.text.NumberFormat.getCurrencyInstance(locale)
    f.currency = runCatching { java.util.Currency.getInstance(code) }.getOrNull() ?: return "—"
    f.maximumFractionDigits = 2
    f.minimumFractionDigits = 2
    return (if (signed && value > 0) "+" else "") + f.format(value)
}
