package com.example.saucetracker.stock

internal fun List<StockHolding>.indexOfHoldingInCollection(
    symbol: String,
    collection: String,
    collectionOf: (StockHolding) -> String,
): Int {
    val normalized = StockRepository.normalizeSymbol(symbol)
    return indexOfFirst {
        StockRepository.normalizeSymbol(it.symbol) == normalized &&
            collectionOf(it).equals(collection, ignoreCase = true)
    }
}
