package com.roinur.stocktracker.data.local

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
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import org.junit.Assert.assertEquals
import org.junit.Test

class StockCollectionMembershipTest {
    private fun holding(id: Int, symbol: String, collection: String, shares: Double = 0.0) =
        StockHolding(id, symbol, shares, 100.0, collection, symbol,
            rating = 0, pinned = false, addedAt = "2025-01-01")

    @Test fun soldHoldingIsNotAnExistingWatchlistEntry() {
        val holdings = listOf(holding(1, "AMD.US", "Portfolio"), holding(2, "PLTR.US", "Portfolio"))
        assertEquals(-1, holdings.indexOfHoldingInCollection("amd", "Watchlist", StockHolding::collectionName))
        assertEquals(-1, holdings.indexOfHoldingInCollection("pltr", "Watchlist", StockHolding::collectionName))
    }

    @Test fun repeatAddUsesTheWatchlistEntryAndNotTheExistingPosition() {
        val holdings = listOf(
            holding(1, "AMD.US", "Portfolio"),
            holding(2, "AMD", "Watchlist"),
        )
        assertEquals(1, holdings.indexOfHoldingInCollection("amd.us", "Watchlist", StockHolding::collectionName))
        assertEquals(0, holdings.indexOfHoldingInCollection("AMD", "Portfolio", StockHolding::collectionName))
    }
}
