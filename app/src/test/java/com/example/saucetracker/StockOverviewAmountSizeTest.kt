package com.example.saucetracker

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
