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
