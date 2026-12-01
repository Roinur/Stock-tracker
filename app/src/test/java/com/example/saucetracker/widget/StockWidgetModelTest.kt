package com.example.saucetracker.widget

import com.example.saucetracker.stock.StockCurrencyConverter
import com.example.saucetracker.StockDisplayCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class StockWidgetModelTest {
    @Test fun cyclingSinceHomeWrapsAfterFunds() {
        var page = StockWidgetPage.HOME
        repeat(StockWidgetPage.entries.size) { page = page.next() }
        assertEquals(StockWidgetPage.HOME, page)
        assertTrue(StockWidgetPage.WATCHLIST.accepts("Watchlist", true, 0.0))
        assertFalse(StockWidgetPage.FUNDS.accepts("Watchlist", true, 0.0))
        assertTrue(StockWidgetPage.FUNDS.accepts("Funds", false, 1.0))
        assertFalse(StockWidgetPage.HOME.accepts("Portfolio", false, 0.0))
    }

    @Test fun bothArrowsWrapAndUndoTheOtherDirection() {
        assertEquals(StockWidgetPage.FUNDS, StockWidgetPage.HOME.previous())
        StockWidgetPage.entries.forEach {
            assertEquals(it, it.next().previous())
            assertEquals(it, it.previous().next())
        }
    }

    @Test fun choosingWidgetCurrencyDoesNotDependOnAppCurrency() {
        val euroWidget = StockWidgetSettings(currency = StockDisplayCurrency.EUR)
        assertEquals("EUR", euroWidget.currencyCode(StockDisplayCurrency.SEK))
        assertEquals("USD", StockWidgetSettings().currencyCode(StockDisplayCurrency.USD))
        assertNull(StockWidgetSettings().currencyCode(StockDisplayCurrency.AUTO))
    }

    @Test fun sessionSummaryUsesPositionsFxAndOnlyTheLatestSession() {
        val positions = listOf(
            WidgetSessionPosition(10.0, WidgetSessionQuote(-2.0, "USD", true, 95, 110)),
            WidgetSessionPosition(2.0, WidgetSessionQuote(5.0, "SEK", true, 97, 110)),
            WidgetSessionPosition(8.0, WidgetSessionQuote(25.0, "USD", false, 70, 101)),
            WidgetSessionPosition(4.0, WidgetSessionQuote(3.0, null, true, 96, 110)),
        )
        val fx = StockCurrencyConverter(mapOf("USD->SEK" to 10.0))
        val total = widgetSessionTotal(positions, "SEK", fx, 100)!!
        assertEquals(-190.0, total.change, 0.0)
        assertEquals(2, total.covered)
        assertNull(widgetSessionTotal(positions, "SEK", fx, 111))
    }

    @Test fun greetsInLocalMorning() {
        val morning = ZonedDateTime.parse("2026-11-30T08:00:00+01:00[Europe/Stockholm]")
        assertEquals("God morgon", widgetGreeting(morning, Locale.forLanguageTag("sv-SE")))
        assertEquals("Good morning", widgetGreeting(morning, Locale.US))
        assertEquals("Good evening", widgetGreeting(morning.plusHours(12), Locale.US))
    }

    @Test fun openOnlyFiltersAreIndependentAndDoNotAffectWatchlist() {
        val settings = StockWidgetSettings(portfolioOpenOnly = true)
        assertFalse(settings.includes(StockWidgetPage.PORTFOLIO, 0.0))
        assertTrue(settings.includes(StockWidgetPage.PORTFOLIO, 0.5))
        assertTrue(settings.includes(StockWidgetPage.FUNDS, 0.0))
        assertTrue(settings.copy(fundsOpenOnly = true).includes(StockWidgetPage.WATCHLIST, 0.0))
        assertFalse(settings.copy(fundsOpenOnly = true).includes(StockWidgetPage.FUNDS, 0.0))
    }

    @Test fun todayTotalsGroupRegularMovesAndExcludeOldNav() {
        val zone = ZoneId.of("Europe/Stockholm")
        val date = LocalDate.of(2026, 11, 30)
        val time = date.atTime(16, 0).atZone(zone).toEpochSecond()
        val positions = listOf(
            WidgetDayPosition(10.0, true, false, WidgetRegularQuote(102.0, 2.0, "USD", time)),
            WidgetDayPosition(4.0, false, true, WidgetRegularQuote(99.0, -1.0, "SEK", time, date)),
            WidgetDayPosition(1.0, false, true, WidgetRegularQuote(120.0, 20.0, "SEK", time, date.minusDays(1))),
            WidgetDayPosition(3.0, false, false, WidgetRegularQuote(100.0, 0.0, "SEK", time)),
        )
        val totals = widgetDayTotals(positions, "SEK", StockCurrencyConverter(mapOf("USD->SEK" to 10.0)), date, zone)
        assertEquals(196.0, totals.savings!!, 1e-8)
        assertEquals(200.0, totals.portfolio!!, 1e-8)
        assertEquals(-4.0, totals.funds!!, 1e-8)
        assertEquals(3, totals.covered)
        assertEquals(4, totals.count)
        assertNull(widgetDayTotals(positions, "SEK", StockCurrencyConverter(emptyMap()), date.plusDays(1), zone).savings)
    }

    @Test fun refreshDoesNotReplaceDatedFundPriceWithOlderOrUndatedPrice() {
        val date = LocalDate.of(2026, 11, 30)
        val current = WidgetRegularQuote(150.0, 1.0, "SEK", 100L, date)
        val older = current.copy(price = 140.0, time = 200L, fundPriceDate = date.minusDays(1))
        assertEquals(current, newestWidgetQuote(current, older, fund = true))
        assertEquals(current, newestWidgetQuote(current, older.copy(fundPriceDate = null), fund = true))
        val newer = current.copy(price = 160.0, time = 50L, fundPriceDate = date.plusDays(1))
        assertEquals(newer, newestWidgetQuote(current, newer, fund = true))
    }
}
