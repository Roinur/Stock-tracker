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
