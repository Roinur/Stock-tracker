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
import org.junit.Test
import kotlin.math.ceil

class StockOverviewAmountSizeTest {
    @Test fun keepsTheOriginalSizeWhenTheAmountFits() {
        assertEquals(34f, fittedOverviewAmountSize(240) { ceil(it * 6).toInt() }, 0f)
    }

    @Test fun usesTheLargestMeasuredSizeThatFits() {
        assertEquals(14.25f, fittedOverviewAmountSize(200) { ceil(it * 14).toInt() }, 0f)
    }
}
