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

    @Test fun fundVisibleDateShowsNavOnDayItBecomesVisibleAndDoesNotCarryOver() {
        val tue = LocalDate.of(2026, 12, 1)
        val wed = LocalDate.of(2026, 12, 2)
        val thu = LocalDate.of(2026, 12, 3)

        // T-1 NAV transitioning from Mon (Nov 30) -> Tue (Dec 1) on Wednesday becomes visible on Wednesday.
        assertEquals(wed, resolveFundVisibleDate(LocalDate.of(2026, 11, 30), tue, tue, wed))
        // Still seeing Tue NAV on Thursday must keep Wednesday as visible date (no repeat).
        assertEquals(wed, resolveFundVisibleDate(tue, wed, tue, thu))
        // Missed poll (phone offline Wednesday): seeing Tue NAV for first time on Thursday must NOT claim Thursday!
        assertEquals(tue, resolveFundVisibleDate(LocalDate.of(2026, 11, 30), tue, tue, thu))
        // Undated incoming quote must return null and never borrow an earlier visible date.
        assertNull(resolveFundVisibleDate(tue, wed, null, wed))
        // First-time weekday observation of previous business day NAV (Tue on Wed, Fri on Mon) is visible today.
        assertEquals(wed, resolveFundVisibleDate(null, null, tue, wed))
        val mon = LocalDate.of(2026, 11, 30)
        val fri = LocalDate.of(2026, 11, 27)
        assertEquals(fri, previousBusinessDay(mon))
        assertEquals(mon, resolveFundVisibleDate(null, null, fri, mon))
        // Weekend observation of Friday NAV does not falsely show on Saturday even after a transition.
        val sat = LocalDate.of(2026, 11, 28)
        assertEquals(fri, resolveFundVisibleDate(LocalDate.of(2026, 11, 26), fri, fri, sat))
        // Same-day Swedish fund NAV is visible immediately today, and does not repeat tomorrow.
        assertEquals(wed, resolveFundVisibleDate(tue, wed, wed, wed))
        assertEquals(wed, resolveFundVisibleDate(wed, wed, wed, thu))
    }

    @Test fun todayTotalsIncludeLaggingFundWhenVisibleTodayAndPreferDatedPercent() {
        val zone = ZoneId.of("Europe/Stockholm")
        val wed = LocalDate.of(2026, 12, 2)
        val tue = LocalDate.of(2026, 12, 1)
        val time = wed.atTime(15, 30).atZone(zone).toEpochSecond()
        val visibleTodayFund = WidgetDayPosition(
            shares = 10.0,
            portfolio = false,
            fund = true,
            quote = WidgetRegularQuote(102.0, 2.0, "SEK", time, fundPriceDate = tue, fundVisibleDate = wed),
        )
        val visibleYesterdayFund = WidgetDayPosition(
            shares = 10.0,
            portfolio = false,
            fund = true,
            quote = WidgetRegularQuote(105.0, 5.0, "SEK", time, fundPriceDate = tue, fundVisibleDate = tue),
        )
        val totals = widgetDayTotals(
            listOf(visibleTodayFund, visibleYesterdayFund),
            "SEK",
            StockCurrencyConverter(emptyMap()),
            wed,
            zone,
        )
        assertEquals(20.0, totals.funds!!, 1e-8)
        assertEquals(20.0, totals.savings!!, 1e-8)
        assertEquals(1, totals.covered)

        val missingPct = WidgetRegularQuote(102.0, null, "SEK", 200L, fundPriceDate = tue, fundVisibleDate = wed)
        val withPct = WidgetRegularQuote(102.0, 2.0, "SEK", 100L, fundPriceDate = tue, fundVisibleDate = tue)
        val merged = newestWidgetQuote(withPct, missingPct, fund = true)!!
        assertEquals(2.0, merged.percent!!, 1e-8)
        assertEquals(tue, merged.fundVisibleDate)
    }
}
