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

internal data class AllocationSlice(val id: Int, val start: Double, val end: Double)

// Fractions are measured clockwise from twelve o'clock, for both paint and hit testing.
internal fun allocationSlices(values: List<Pair<Int, Double>>): List<AllocationSlice> {
    val positive = values.filter { it.second.isFinite() && it.second > 0.0 }
    val total = positive.sumOf { it.second }
    if (!total.isFinite() || total <= 0.0) return emptyList()
    var cumulative = 0.0
    return positive.mapIndexed { index, (id, amount) ->
        val start = cumulative / total
        cumulative += amount
        AllocationSlice(id, start, if (index == positive.lastIndex) 1.0 else cumulative / total)
    }
}

internal fun List<AllocationSlice>.holdingAt(fraction: Double): Int? =
    firstOrNull { fraction >= it.start && fraction < it.end }?.id
