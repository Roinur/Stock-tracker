package com.example.saucetracker.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class StockCollectionSwitchTest {
    @Test fun revisitingCollectionReusesHistoryButEditingSharesInvalidatesIt() {
        val cache = StockPortfolioComputationCache()
        val repo = StockRepository()
        val holding = StockHolding(1, "MSFT", 1.0, 100.0, "Portfolio", "Microsoft",
            rating = 0, pinned = false, addedAt = "2025-01-01")
        var holdings = listOf(holding)
        fun select(name: String) = cache.getOrComputeCollectionPortfolio(
            repo, holdings, emptyList(), emptyMap(), name,
            if (name == "Funds") emptyList() else holdings,
            "USD", emptyMap(), emptyMap(), resolveSnapshots = { emptyMap() }
        )
        val first = select("Portfolio")
        assertEquals(0, select("Funds").summary.positions.size)
        assertSame(first, select("Portfolio"))
        holdings = listOf(holding.copy(shares = 2.0))
        val edited = select("Portfolio")
        assertNotSame(first, edited)
        assertEquals(2.0, edited.summary.positions.single().holding.shares, 0.0)
    }
}
