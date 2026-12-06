package com.example.saucetracker

import com.example.saucetracker.stock.StockHistoricalPoint
import com.example.saucetracker.stock.StockPortfolioPoint
import kotlin.math.abs

internal data class OverviewChartSeriesState(
    val points: List<StockHistoricalPoint>,
    val periodGainMoney: Double?,
    val useIntraday: Boolean,
    val primarySeriesPending: Boolean,
)

internal fun resolveOverviewChartSeries(
    dailyPortfolioSlice: List<StockPortfolioPoint>,
    intradayRangePoints: List<StockHistoricalPoint>,
    chartRange: StockChartRange,
    windowBack: Int,
    intradaySettled: Boolean,
    percentMode: Boolean,
): OverviewChartSeriesState {
    val dailyPoints = dailyPortfolioSlice.map { pt ->
        StockHistoricalPoint(
            date = pt.date,
            close = if (percentMode) pt.returnIndex else pt.value,
        )
    }
    val dailyGainMoney = if (dailyPortfolioSlice.size < 2) {
        null
    } else {
        val first = dailyPortfolioSlice.first()
        val last = dailyPortfolioSlice.last()
        if (percentMode) {
            (last.value - first.value) - (last.cumulativeNetFlow - first.cumulativeNetFlow)
        } else {
            last.value - first.value
        }
    }
    val hasDailyNetFlow = dailyPortfolioSlice.size >= 2 &&
        abs(dailyPortfolioSlice.last().cumulativeNetFlow - dailyPortfolioSlice.first().cumulativeNetFlow) > 0.01
    val primaryIntradayRange = windowBack == 0 && (
        chartRange == StockChartRange.DAY ||
            chartRange == StockChartRange.WEEK ||
            chartRange == StockChartRange.MONTH
        )
    val preferDailyValueForDeposits = !percentMode &&
        (chartRange == StockChartRange.WEEK || chartRange == StockChartRange.MONTH) &&
        hasDailyNetFlow &&
        dailyPoints.size >= 2
    val primarySeriesPending = primaryIntradayRange && !preferDailyValueForDeposits && !intradaySettled
    val useIntraday = primaryIntradayRange &&
        !preferDailyValueForDeposits &&
        intradaySettled &&
        intradayRangePoints.size >= 2
    val activePoints = if (useIntraday) intradayRangePoints else dailyPoints
    val activeGainMoney = if (useIntraday) stockHistoryTrend(intradayRangePoints) else dailyGainMoney
    return OverviewChartSeriesState(
        points = activePoints,
        periodGainMoney = activeGainMoney,
        useIntraday = useIntraday,
        primarySeriesPending = primarySeriesPending,
    )
}
