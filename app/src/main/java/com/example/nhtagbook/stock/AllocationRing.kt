package com.example.saucetracker.stock

internal data class AllocationSlice(val id: Int, val start: Double, val end: Double)

// Fractions are measured clockwise from twelve o'clock, for both paint and hit testing.
internal fun allocationSlices(values: List<Pair<Int, Double>>): List<AllocationSlice> {
    val positive = values.filter { it.second.isFinite() && it.second > 0.0 }
    val total = positive.sumOf { it.second }
    if (!total.isFinite() || total <= 0.0) return emptyList()
    var cumulative = 0.0
    return positive.mapIndexed { index, (id, amount) ->
        val start = cumulative / total
        cumulative += amount
        AllocationSlice(id, start, if (index == positive.lastIndex) 1.0 else cumulative / total)
    }
}

internal fun List<AllocationSlice>.holdingAt(fraction: Double): Int? =
    firstOrNull { fraction >= it.start && fraction < it.end }?.id
