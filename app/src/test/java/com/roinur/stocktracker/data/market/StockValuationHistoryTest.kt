package com.roinur.stocktracker.data.market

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
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StockValuationHistoryTest {
    @Test fun parsesQuarterlyRatiosWithoutShiftingMissingCells() {
        val history = parseStockValuationHistory(
            """<table>
                <tr><th>Period Ending</th><th><span>Sep '26</span><span>Sep 30, 2026</span></th><th>Jun 30, 2026</th><th>Mar 31, 2026</th></tr>
                <tr><td><a>PE Ratio</a></td><td>32.90</td><td>-</td><td>29.63</td></tr>
                <tr><td>Forward PE</td><td>30.02</td><td>n/a</td><td>25.04</td></tr>
                <tr><td>PEG Ratio</td><td>-1.02</td><td>1.23</td><td></td></tr>
                <tr><td>PS Ratio</td><td>4.21</td><td>&nbsp;</td><td>3.32</td></tr>
            </table>"""
        )
        val march = LocalDate.of(2026, 3, 31)
        val september = LocalDate.of(2026, 9, 30)
        assertEquals(listOf(march, september), history.getValue(StockValuationMetric.TRAILING_PE).map { it.date })
        assertEquals(listOf(25.04, 30.02), history.getValue(StockValuationMetric.FORWARD_PE).map { it.close })
        assertEquals(listOf(1.23, -1.02), history.getValue(StockValuationMetric.PEG).map { it.close })
        assertEquals(listOf(3.32, 4.21), history.getValue(StockValuationMetric.PRICE_SALES).map { it.close })
    }

    @Test fun omitsMetricsWithoutUsableHistoricalPoints() {
        val history = parseStockValuationHistory(
            "<tr><th>Period Ending</th><th>Sep 30, 2026</th></tr><tr><td>PEG Ratio</td><td>-</td></tr>"
        )
        assertFalse(StockValuationMetric.PEG in history)
    }
}
