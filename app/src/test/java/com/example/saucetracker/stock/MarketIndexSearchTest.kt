package com.example.saucetracker.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MarketIndexSearchTest {
    @Test fun recognizesYenAndSwedishKronaInEitherOrder() {
        assertEquals("JPYSEK=X", marketFxSymbol("yen to sek"))
        assertEquals("SEKJPY=X", marketFxSymbol("Swedish krona / Japanese yen"))
        assertEquals("JPYSEK=X", marketFxSymbol("JPY till krona"))
        assertNull(marketFxSymbol("not a rate"))
    }

    @Test fun retainsSavedSearchResultsWithoutAddingThemToDefaults() {
        val symbols = listOf("^KS11", "JPYSEK=X", "^GSPC")
        val specs = MarketIndexCatalog.resolveSelectedSpecs(symbols)
        assertEquals(symbols, specs.map { it.symbol })
        assertEquals("KOSPI", specs.first().shortName)
        assertFalse(MarketIndexCatalog.DEFAULT_INDICES.any { it.symbol == "^KS11" })
    }
}
