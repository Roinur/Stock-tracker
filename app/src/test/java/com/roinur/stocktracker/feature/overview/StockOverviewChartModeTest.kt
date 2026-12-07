package com.roinur.stocktracker.feature.overview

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
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.settings.*

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StockOverviewChartModeTest {

    @Test
    fun percentModeOn_usesTwrReturnIndexAndDepositNeutralGain() {
        // Nov: 40k -> 52k (+30%, +12k); later deposit +150k -> 202k; Oct: 202k -> 298.96k (+48%, +96.96k)
        val slice = listOf(
            StockPortfolioPoint(LocalDate.of(2025, 11, 1), value = 40_000.0, returnIndex = 100.0, cumulativeNetFlow = 40_000.0),
            StockPortfolioPoint(LocalDate.of(2025, 11, 30), value = 52_000.0, returnIndex = 130.0, cumulativeNetFlow = 40_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 9, 30), value = 202_000.0, returnIndex = 130.0, cumulativeNetFlow = 190_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 10, 31), value = 298_960.0, returnIndex = 192.4, cumulativeNetFlow = 190_000.0),
        )

        val state = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = emptyList(),
            chartRange = StockChartRange.YEAR,
            windowBack = 0,
            intradaySettled = true,
            percentMode = true,
        )

        assertFalse(state.useIntraday)
        assertFalse(state.primarySeriesPending)
        assertEquals(listOf(100.0, 130.0, 130.0, 192.4), state.points.map { it.close })
        // Pure market gain excludes the +150k deposit: (298960 - 40000) - (190000 - 40000) = 108960
        assertEquals(108_960.0, state.periodGainMoney!!, 0.01)
    }

    @Test
    fun percentModeOff_usesTotalValueIncludingDepositsSoLargerCapitalGainIsMuchTaller() {
        val slice = listOf(
            StockPortfolioPoint(LocalDate.of(2025, 11, 1), value = 40_000.0, returnIndex = 100.0, cumulativeNetFlow = 40_000.0),
            StockPortfolioPoint(LocalDate.of(2025, 11, 30), value = 52_000.0, returnIndex = 130.0, cumulativeNetFlow = 40_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 9, 30), value = 202_000.0, returnIndex = 130.0, cumulativeNetFlow = 190_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 10, 31), value = 298_960.0, returnIndex = 192.4, cumulativeNetFlow = 190_000.0),
        )

        val state = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = emptyList(),
            chartRange = StockChartRange.YEAR,
            windowBack = 0,
            intradaySettled = true,
            percentMode = false,
        )

        assertFalse(state.useIntraday)
        assertEquals(listOf(40_000.0, 52_000.0, 202_000.0, 298_960.0), state.points.map { it.close })
        val novRise = state.points[1].close - state.points[0].close // 12,000
        val octRise = state.points[3].close - state.points[2].close // 96,960
        assertTrue(octRise > novRise * 7.0)
        // Total value delta includes the +150k deposit: 298960 - 40000 = 258960
        assertEquals(258_960.0, state.periodGainMoney!!, 0.01)
    }

    @Test
    fun percentModeOff_onMonthWithDeposit_prefersDailyValueCurveOverStaticShareIntraday() {
        val slice = listOf(
            StockPortfolioPoint(LocalDate.of(2026, 11, 10), value = 100_000.0, returnIndex = 100.0, cumulativeNetFlow = 100_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 11, 20), value = 152_000.0, returnIndex = 102.0, cumulativeNetFlow = 150_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 12, 4), value = 160_000.0, returnIndex = 107.37, cumulativeNetFlow = 150_000.0),
        )
        val intraday = listOf(
            StockHistoricalPoint(LocalDate.of(2026, 11, 10), close = 150_000.0, timestampEpochSec = 1000L),
            StockHistoricalPoint(LocalDate.of(2026, 12, 4), close = 160_000.0, timestampEpochSec = 2000L),
        )

        val valueState = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = intraday,
            chartRange = StockChartRange.MONTH,
            windowBack = 0,
            intradaySettled = true,
            percentMode = false,
        )
        assertFalse(valueState.useIntraday)
        assertFalse(valueState.primarySeriesPending)
        assertEquals(listOf(100_000.0, 152_000.0, 160_000.0), valueState.points.map { it.close })
        assertEquals(60_000.0, valueState.periodGainMoney!!, 0.01)

        // When percentMode is ON, intraday is still used cleanly as before.
        val pctState = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = intraday,
            chartRange = StockChartRange.MONTH,
            windowBack = 0,
            intradaySettled = true,
            percentMode = true,
        )
        assertTrue(pctState.useIntraday)
        assertEquals(intraday, pctState.points)
    }

    @Test
    fun percentModeOff_onMonthWithoutDeposits_keepsIntradaySeries() {
        val slice = listOf(
            StockPortfolioPoint(LocalDate.of(2026, 11, 10), value = 100_000.0, returnIndex = 100.0, cumulativeNetFlow = 100_000.0),
            StockPortfolioPoint(LocalDate.of(2026, 12, 4), value = 108_000.0, returnIndex = 108.0, cumulativeNetFlow = 100_000.0),
        )
        val intraday = listOf(
            StockHistoricalPoint(LocalDate.of(2026, 11, 10), close = 100_000.0, timestampEpochSec = 1000L),
            StockHistoricalPoint(LocalDate.of(2026, 12, 4), close = 108_000.0, timestampEpochSec = 2000L),
        )

        val state = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = intraday,
            chartRange = StockChartRange.MONTH,
            windowBack = 0,
            intradaySettled = true,
            percentMode = false,
        )
        assertTrue(state.useIntraday)
        assertEquals(intraday, state.points)
        assertEquals(8_000.0, state.periodGainMoney!!, 0.01)
    }

    @Test
    fun singlePointSlice_returnsNullPeriodGainMoney() {
        val slice = listOf(
            StockPortfolioPoint(LocalDate.of(2026, 12, 4), value = 50_000.0, returnIndex = 100.0, cumulativeNetFlow = 50_000.0),
        )
        val state = resolveOverviewChartSeries(
            dailyPortfolioSlice = slice,
            intradayRangePoints = emptyList(),
            chartRange = StockChartRange.ALL,
            windowBack = 0,
            intradaySettled = true,
            percentMode = false,
        )
        assertNull(state.periodGainMoney)
        assertEquals(listOf(50_000.0), state.points.map { it.close })
    }
}
