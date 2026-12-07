package com.roinur.stocktracker.feature.detail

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
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FinancialBarQuartersTest {
    private fun point(label: String, date: String, amount: Double, estimate: Boolean = false) =
        FinancialPoint(FinancialQuarter(label, LocalDate.parse(date)), amount, estimate)

    @Test fun fiscalLabelsAreAlignedByCalendarDateAndNegativeAmountsStackBelowZero() {
        val rows = listOf(
            listOf(point("Q1 2027", "2026-03-15", 10.0)),
            listOf(point("Q1 2026", "2026-03-31", -4.0)),
            listOf(point("Q3 2026", "2026-02-28", -3.0)),
            listOf(point("Q4 2025", "2026-01-21", 8.0)),
        )
        val quarter = financialBarQuarters(rows, StockFinancialBarLayout.STACKED).single()
        assertEquals("Q1 2026", quarter.label)
        assertEquals(listOf(0.0, 0.0, -4.0, 10.0), quarter.bars.map { it.base })
        assertEquals(listOf(10.0, -4.0, -7.0, 18.0), quarter.bars.map { it.tip })
    }

    @Test fun groupedBarsStartAtZeroAndPreferReportsOverDuplicateEstimates() {
        val report = point("Q1 2027", "2026-03-15", 10.0)
        val duplicate = point("Q1 2027", "2026-03-31", 999.0, estimate = true)
        val rows = listOf(listOf(duplicate, report), listOf(point("Q1 2026", "2026-03-31", 5.0)))
        val bars = financialBarQuarters(rows, StockFinancialBarLayout.GROUPED).single().bars
        assertEquals(listOf(0.0, 0.0), bars.map { it.base })
        assertEquals(listOf(10.0, 5.0), bars.map { it.tip })
        assertFalse(bars.first().point.estimate)
    }

    @Test fun distinctFiscalReportsInTheSameCalendarQuarterBothRemainVisible() {
        val rows = listOf(
            listOf(point("Q2 2026", "2026-07-01", 2.0), point("Q3 2026", "2026-09-30", 3.0)),
            listOf(point("Q3 2026", "2026-09-29", 7.0)),
        )
        val buckets = financialBarQuarters(rows, StockFinancialBarLayout.STACKED)
        assertEquals(listOf("Q3 2026 (1/2)", "Q3 2026 (2/2)"), buckets.map { it.label })
        assertEquals(listOf(2.0, 3.0, 7.0), buckets.flatMap { it.bars.map { bar -> bar.point.amount } })
    }

    @Test fun changeUsesExactFiscalQuartersAndOnlyComparableReportedBaselines() {
        val selected = point("Q1 2027", "2026-03-15", 150.0, estimate = true)
        val prior = point("Q4 2026", "2025-12-15", 100.0)
        val sameQuarterLastYear = point("Q1 2026", "2025-03-15", 125.0)
        assertEquals(0.5, requireNotNull(financialQuarterChange(selected, listOf(prior), 1)), 0.00001)
        assertEquals(0.2, requireNotNull(financialQuarterChange(selected, listOf(sameQuarterLastYear), 4)), 0.00001)
        assertNull(financialQuarterChange(selected, listOf(sameQuarterLastYear), 1))
        assertNull(financialQuarterChange(selected, listOf(prior.copy(estimate = true)), 1))
        assertNull(financialQuarterChange(selected, listOf(prior.copy(amount = -100.0)), 1))
    }
}
