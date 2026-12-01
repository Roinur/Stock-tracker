package com.example.saucetracker

import com.example.saucetracker.stock.StockHistoricalPoint
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StockOverlayAlignmentTest {
    private fun point(day: Int, price: Double) =
        StockHistoricalPoint(LocalDate.of(2026, 11, day), price)

    @Test fun legendUsesChartWindowNotFullBenchmarkHistory() {
        val main = (10..14).map { point(it, 100.0) }
        val index = listOf(point(1, 25.0), point(9, 100.0), point(13, 105.0), point(15, 120.0))
        assertEquals(5.0, alignedOverlayPercentChange(main, index)!!, 1e-9)
    }

    @Test fun loadingOverlayHasNoInventedPercentage() {
        assertNull(alignedOverlayPercentChange(listOf(point(1, 10.0), point(2, 11.0)), emptyList()))
    }
}
