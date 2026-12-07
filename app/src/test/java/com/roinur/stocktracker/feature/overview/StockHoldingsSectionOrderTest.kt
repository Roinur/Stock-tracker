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

class StockHoldingsSectionOrderTest {
    @Test fun defaultOrderIncludesAllThreeHoldingsSections() {
        assertEquals(
            listOf(
                StockHoldingsSection.ACTIVE_POSITIONS,
                StockHoldingsSection.CLOSED_POSITIONS,
                StockHoldingsSection.ALLOCATION,
            ),
            decodeStockHoldingsSectionOrder(null)
        )
    }

    @Test fun customOrderAndPartialHideRoundTripCleanly() {
        val custom = listOf(
            StockHoldingsSection.ALLOCATION,
            StockHoldingsSection.ACTIVE_POSITIONS,
        )
        val encoded = encodeStockHoldingsSectionOrder(custom)
        assertEquals("ALLOCATION,ACTIVE_POSITIONS", encoded)
        assertEquals(custom, decodeStockHoldingsSectionOrder(encoded))
    }

    @Test fun hidingAllSectionsPersistsExplicitNoneSentinel() {
        val encoded = encodeStockHoldingsSectionOrder(emptyList())
        assertEquals("NONE", encoded)
        assertEquals(emptyList<StockHoldingsSection>(), decodeStockHoldingsSectionOrder(encoded))
    }

    @Test fun unknownTokensAreIgnoredAndInvalidInputFallsBackToDefault() {
        assertEquals(
            listOf(StockHoldingsSection.CLOSED_POSITIONS),
            decodeStockHoldingsSectionOrder("CLOSED_POSITIONS,BOGUS,CLOSED_POSITIONS")
        )
        assertEquals(defaultStockHoldingsSectionOrder(), decodeStockHoldingsSectionOrder("BOGUS"))
    }
}
