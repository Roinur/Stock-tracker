package com.example.saucetracker

import org.junit.Assert.assertEquals
import org.junit.Test

class StockQuoteCurrencyTest {
    @Test fun nativeQuoteUsesTheUnconvertedPriceAndTradingCurrency() {
        assertEquals("\$157.47", formatStockQuoteMoney(157.47, "usd", native = true))
        assertEquals("kr 245.12", formatStockQuoteMoney(245.12, "SEK", native = true))
        assertEquals("JPY 1234.50", formatStockQuoteMoney(1234.5, "JPY", native = true))
    }

    @Test fun disabledOptionUsesTheExistingAppCurrencyFormatter() {
        assertEquals(formatStockMoney(157.47, "USD"), formatStockQuoteMoney(157.47, "USD", native = false))
    }

    @Test fun signedMoneyIncludesPlusAndMinusSigns() {
        assertEquals("+${formatStockMoney(42.5, "SEK")}", formatStockSignedMoney(42.5, "SEK"))
        assertEquals("-${formatStockMoney(42.5, "SEK")}", formatStockSignedMoney(-42.5, "SEK"))
        assertEquals(formatStockMoney(0.0, "USD"), formatStockSignedMoney(0.0, "USD"))
        assertEquals("-", formatStockSignedMoney(Double.NaN, "USD"))
    }
}
