package com.example.saucetracker

import com.example.saucetracker.stock.StockHistoricalPoint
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
