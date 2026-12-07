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
import org.junit.Assert.*
import org.junit.Test

class StockFinancialHistoryTest {
    private val statements = """
        <p>Financials in millions USD. Fiscal year is December - November.</p>
        <table>
          <tr><th>Fiscal Quarter</th><th>Q3 2026</th><th>Q2 2026</th></tr>
          <tr><td>Period Ending</td><td><span>Aug '26</span><span>Aug 28, 2026</span></td><td>May 29, 2026</td></tr>
          <tr><td><button>Revenue</button><span>Revenue Growth</span></td><td>6,760</td><td>6,618</td></tr>
          <tr><td>Net Income Net Income Growth</td><td>1,827</td><td>-</td></tr>
          <tr><td>Earnings Per Share EPS Growth</td><td>4.62</td><td>4.25</td></tr>
        </table>
        <table>
          <tr><th>Fiscal Quarter</th><th>Q3 2026</th><th>Q2 2026</th></tr>
          <tr><td>Period Ending</td><td>Aug 28, 2026</td><td>May 29, 2026</td></tr>
          <tr><td>Free Cash Flow Free Cash Flow Growth</td><td>2,438</td><td>-17.5</td></tr>
        </table>
    """.trimIndent()

    @Test fun scalesCashMetricsAndKeepsPerShareValuesUnscaled() {
        val result = requireNotNull(parseReportedFinancials(statements))
        assertEquals("USD", result.currency)
        assertEquals(6.76e9, result.series.getValue(StockFinancialMetric.REVENUE).last().amount, 0.0)
        assertEquals(4.62, result.series.getValue(StockFinancialMetric.EPS).last().amount, 0.0)
        assertEquals(-17.5e6, result.series.getValue(StockFinancialMetric.FREE_CASH_FLOW).first().amount, 0.0)
        assertEquals(1, result.series.getValue(StockFinancialMetric.NET_INCOME).size)
    }

    @Test fun forecastUsesOnlyPublicFutureColumnsAndKeepsArrayPositions() {
        val actual = requireNotNull(parseReportedFinancials(statements))
        val html = """
            <script>data={quarterly:{epsThis:{this:6.3}},
              quarterly:{dates:["2026-05-29","2026-08-28","2026-11-30","2027-02-28","2027-05-31"],
              fiscalQuarter:["Q2","Q3","Q4","Q1","Q2"],fiscalYear:["2026","2026","2026","2027","2027"],
              lastDate:1,revenue:[6618000000,6760000000,6830808560,"[PRO]",7076518030],
              eps:[4.25,4.62,null,5.25,"[PRO]"],adjustedEps:[null,null,6.32,6.76,"[PRO]"],
              freeCashFlow:[-17500000,2438000000,0,"[PRO]","[PRO]"]}}</script>
        """.trimIndent()
        val result = withFinancialEstimates(actual, html)
        val revenue = result.series.getValue(StockFinancialMetric.REVENUE).filter { it.estimate }
        assertEquals(listOf("Q4 2026", "Q2 2027"), revenue.map { it.quarter.label })
        assertEquals(6830808560.0, revenue.first().amount, 0.0)
        val eps = result.series.getValue(StockFinancialMetric.EPS).filter { it.estimate }.single()
        assertEquals(LocalDate.of(2027, 2, 28), eps.quarter.ending)
        assertEquals(5.25, eps.amount, 0.0)
        assertEquals(0.0, result.series.getValue(StockFinancialMetric.FREE_CASH_FLOW).last().amount, 0.0)
        assertTrue(result.series.getValue(StockFinancialMetric.NET_INCOME).none { it.estimate })
    }

    @Test fun incompatibleUnitsOrMalformedArraysNeverReachTheChart() {
        val actual = requireNotNull(parseReportedFinancials(statements))
        val source = """
            quarterly:{dates:["2026-05-29","2026-08-28","2026-11-30","2027-02-28"],
            fiscalQuarter:["Q2","Q3","Q4","Q1"],fiscalYear:["2026","2026","2026","2027"],
            lastDate:1,revenue:[6618,6760,6830,7076],eps:[4.25,4.62,undefined,5.25]}
        """.trimIndent()
        val result = withFinancialEstimates(actual, source)
        assertTrue(result.series.getValue(StockFinancialMetric.REVENUE).none { it.estimate })
        val eps = result.series.getValue(StockFinancialMetric.EPS).filter { it.estimate }
        assertTrue(eps.isEmpty() || eps.single().quarter.label == "Q1 2027")
    }

    @Test fun missingUnitsCannotBeMistakenForDollarValues() {
        assertNull(parseReportedFinancials(statements.substringAfter("</p>")))
    }
}
