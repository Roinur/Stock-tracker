package com.roinur.stocktracker.app

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager

class StockTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureWorkManagerInitialized(this)
        StockWidgetProvider.installObservers(this)
    }
}

internal fun ensureWorkManagerInitialized(application: Application) {
    val alreadyInitialized = runCatching { WorkManager.getInstance(application) }.isSuccess
    if (alreadyInitialized) return
    runCatching {
        WorkManager.initialize(
            application,
            Configuration.Builder().build()
        )
    }
}
