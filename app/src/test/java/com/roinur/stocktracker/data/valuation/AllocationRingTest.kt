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
import org.junit.Assert.assertNull
import org.junit.Test

class AllocationRingTest {
    @Test fun smallHoldingsKeepTheirTrueArcsAndHitTargets() {
        val slices = allocationSlices(listOf(7 to 998.0, 5 to 1.0, 9 to 1.0))
        assertEquals(0.998, slices[0].end, 1e-12)
        assertEquals(0.999, slices[1].end, 1e-12)
        assertEquals(1.0, slices.last().end, 0.0)
        assertEquals(7, slices.holdingAt(0.0))
        assertEquals(5, slices.holdingAt(slices[0].end))
        assertEquals(9, slices.holdingAt(0.9999))
    }

    @Test fun unavailableOrZeroValuesHaveNoSlice() {
        val slices = allocationSlices(listOf(1 to Double.NaN, 2 to 0.0, 3 to 12.0))
        assertEquals(listOf(AllocationSlice(3, 0.0, 1.0)), slices)
        assertNull(allocationSlices(emptyList()).holdingAt(0.5))
    }
}
