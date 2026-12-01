package com.example.saucetracker.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockTradeChartScaleTest {
    @Test fun pricesOutsideTheLineExtendBothEndsOfTheAxis() {
        val axis = (240.0..260.0).includeTradePrices(listOf(215.0, 270.0, Double.NaN))
        assertEquals(215.0, axis.start, 0.0)
        assertEquals(270.0, axis.endInclusive, 0.0)
        assertTrue(tradePriceOnAxis(215.0, null) < tradePriceOnAxis(240.0, null))
    }

    @Test fun comparisonUsesTheSameBaseForTradesAndPriceLine() {
        val axis = (0.0..8.0).includeTradePrices(listOf(215.0), 240.0)
        assertEquals(-25.0 / 240 * 100, axis.start, 1e-9)
        assertEquals(8.0, axis.endInclusive, 0.0)
    }
}
