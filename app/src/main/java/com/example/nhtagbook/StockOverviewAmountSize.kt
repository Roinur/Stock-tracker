package com.example.saucetracker

internal fun fittedOverviewAmountSize(availableWidth: Int, measureWidth: (Float) -> Int): Float {
    val maxSizeSp = 34f
    if (measureWidth(maxSizeSp) <= availableWidth) return maxSizeSp
    var low = 4
    var high = 135
    // Search in quarter-sp increments using measured glyph widths, not character count.
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (measureWidth(mid / 4f) <= availableWidth) low = mid else high = mid - 1
    }
    return low / 4f
}
