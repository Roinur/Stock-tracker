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
import org.junit.Assert.assertTrue
import org.junit.Test

class StockValuationTimelineTest {
    @Test fun historicalRatiosOnlyChangeOnAnObservationDate() {
        val first = LocalDate.of(2026, 6, 30)
        val second = first.plusDays(2)
        val observations = listOf(StockHistoricalPoint(second, 12.0), StockHistoricalPoint(first, -4.0))
        val plot = valuationPointsOnTimeline(observations, first.minusDays(1), second.plusDays(1))
        assertTrue(plot.first().close.isNaN())
        assertEquals(listOf(-4.0, -4.0, 12.0, 12.0), plot.drop(1).map { it.close })
    }

    @Test fun shortRangeStartsWithTheLastReportedValue() {
        val reported = LocalDate.of(2026, 9, 30)
        val start = LocalDate.of(2026, 11, 24)
        val end = start.plusWeeks(1)
        val result = valuationPointsOnTimeline(listOf(StockHistoricalPoint(reported, 4.5)), start, end)
        assertEquals(start, result.first().date)
        assertEquals(end, result.last().date)
        assertEquals(List(8) { 4.5 }, result.map { it.close })
    }
}
