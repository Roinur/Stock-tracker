package com.example.saucetracker

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.saucetracker.widget.StockWidgetProvider

class SauceTrackerApp : Application() {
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
