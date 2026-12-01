package com.example.saucetracker.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StockGitHubDemoDataTest {
    @Test fun demoDatasetContainsDiverseNeutralHoldingsAndRichHistory() {
        val dataset = buildStockGitHubDemoDataset(LocalDate.of(2026, 12, 1))
        assertTrue(dataset.holdings.size >= 8)
        assertTrue(dataset.holdings.any { it.collectionName == "Portfolio" && it.shares > 0.0 })
        assertTrue(dataset.holdings.any { it.collectionName == "Funds" && it.shares > 0.0 })
        assertTrue(dataset.holdings.any { it.collectionName == "Watchlist" && it.shares == 0.0 })
        assertTrue(dataset.holdings.any { it.collectionName == "Cash" })
        assertTrue(dataset.holdings.any { it.collectionName == "Portfolio" && it.shares == 0.0 })

        val repo = StockRepository()
        dataset.holdings.filterNot { isCashSymbol(it.symbol) }.forEach { holding ->
            val key = StockRepository.normalizeSymbol(holding.symbol)
            assertTrue("Missing normalized snapshot for $key", dataset.snapshots.containsKey(key))
        }
        val divByHolding = dataset.holdings.associate {
            it.id to dataset.snapshots[StockRepository.normalizeSymbol(it.symbol)]?.dividendHistory.orEmpty()
        }
        val metrics = repo.buildHoldingMetrics(dataset.transactions, divByHolding)

        // NVDA bought 16 + 10, sold 4 => 22 shares with realized gain & dividends
        val nvda = metrics.getValue(9003)
        assertEquals(22.0, nvda.shares, 1e-6)
        assertTrue(nvda.dividendIncome > 0.0)
        assertTrue(dataset.snapshots.getValue("NVDA.US").history.size > 250)
        assertTrue(dataset.snapshots.getValue("NVDA.US").earningsHistory.size == 4)

        // NFLX closed position => 0 shares
        val nflx = metrics.getValue(9008)
        assertEquals(0.0, nflx.shares, 1e-6)
    }
}
