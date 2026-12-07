package com.roinur.stocktracker.core.ui

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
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

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StockChartWindowTest {
    private val end = LocalDate.of(2026, 11, 27)
    private val dates = listOf(400L, 365L, 30L, 7L, 7L, 1L, 0L).map { end.minusDays(it) }

    @Test fun includesBothPointsOnTheBoundary() {
        assertEquals(dates.drop(3), dates.chartWindow(StockChartRange.WEEK, null) { it })
        assertSame(dates, dates.chartWindow(StockChartRange.ALL, null) { it })
    }

    @Test fun futureAnchorStillProducesTwoPointsWhenAvailable() {
        assertEquals(dates.takeLast(2), dates.chartWindow(StockChartRange.ALL, end.plusDays(2)) { it })
        val single = listOf(end)
        assertSame(single, single.chartWindow(StockChartRange.DAY, null) { it })
    }

    @Test fun switchingPeriodsDoesNotScanTheWholeHistory() {
        val history = (8191 downTo 0).map { end.minusDays(it.toLong()) }
        var reads = 0
        val week = history.chartWindow(StockChartRange.WEEK, null) { reads++; it }
        assertEquals(8, week.size)
        org.junit.Assert.assertTrue("read $reads dates", reads <= 15)
    }

    @Test fun monthUsesCalendarBoundariesAndPagesFromTheSameAnchor() {
        val feb27 = LocalDate.of(2026, 2, 27)
        val mar31 = LocalDate.of(2026, 3, 31)
        val history = listOf(LocalDate.of(2026, 1, 30), feb27, feb27.plusDays(3), mar31)
        assertEquals(LocalDate.of(2026, 2, 28), StockChartRange.MONTH.boundary(mar31, 1))
        assertEquals(listOf(feb27, feb27.plusDays(3), mar31), history.chartWindow(StockChartRange.MONTH, null) { it })
        assertEquals(history.take(2), history.previousChartWindow(StockChartRange.MONTH, 1) { it })
        assertEquals(emptyList<LocalDate>(), history.previousChartWindow(StockChartRange.MONTH, 2) { it })
    }

    @Test fun dayPagingSkipsNonTradingDates() {
        val monday = LocalDate.of(2026, 11, 30)
        val history = listOf(monday.minusDays(4), monday.minusDays(3), monday)
        assertEquals(history.take(2), history.previousChartWindow(StockChartRange.DAY, 1) { it })
    }
}
