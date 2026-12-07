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
