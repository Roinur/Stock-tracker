package com.example.saucetracker.stock

internal fun tradePriceOnAxis(price: Double, comparisonBase: Double?): Double =
    if (comparisonBase != null && comparisonBase.isFinite() && comparisonBase > 0) {
        (price - comparisonBase) / comparisonBase * 100
    } else price

internal fun ClosedFloatingPointRange<Double>.includeTradePrices(
    prices: List<Double>,
    comparisonBase: Double? = null,
): ClosedFloatingPointRange<Double> {
    var low = start
    var high = endInclusive
    for (price in prices) {
        val value = tradePriceOnAxis(price, comparisonBase)
        if (value.isFinite()) {
            low = minOf(low, value)
            high = maxOf(high, value)
        }
    }
    return low..high
}
