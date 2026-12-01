package com.example.saucetracker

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
