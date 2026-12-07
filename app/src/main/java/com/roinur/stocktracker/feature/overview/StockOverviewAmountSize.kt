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

internal fun fittedOverviewAmountSize(availableWidth: Int, measureWidth: (Float) -> Int): Float {
    val maxSizeSp = 34f
    if (measureWidth(maxSizeSp) <= availableWidth) return maxSizeSp
    var low = 4
    var high = 135
    // Search in quarter-sp increments using measured glyph widths, not character count.
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (measureWidth(mid / 4f) <= availableWidth) low = mid else high = mid - 1
    }
    return low / 4f
}
