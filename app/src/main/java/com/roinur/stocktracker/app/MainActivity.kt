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

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider

class MainActivity : FragmentActivity() {
    private lateinit var activityVm: StockTrackerViewModel
    private val recentsMonitorHandler = Handler(Looper.getMainLooper())
    private var recentsMonitorRunnable: Runnable? = null
    private var hostVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activityVm = ViewModelProvider(this)[StockTrackerViewModel::class.java]


        window.attributes = window.attributes.apply {
            preferredRefreshRate = 120f
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            ProvideStockLanguage { ProvideStockQuoteCurrency { StockTrackerAppRoot(activityVm) } }
        }

        handleIncomingShareIntent(intent)
        handleIncomingImportIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
        handleIncomingImportIntent(intent)
    }

    override fun onDestroy() {
        stopRecentsMonitor()

        super.onDestroy()
    }

    override fun onStop() {
        hostVisible = false
        if (!isChangingConfigurations && ::activityVm.isInitialized) {
            activityVm.onHostStopped()
        }
        startRecentsMonitor()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        hostVisible = true
        stopRecentsMonitor()
        if (::activityVm.isInitialized) {
            activityVm.onHostResumed()
        }
    }

    private fun stopRecentsMonitor() {
        recentsMonitorRunnable?.let { recentsMonitorHandler.removeCallbacks(it) }
        recentsMonitorRunnable = null
    }

    private fun startRecentsMonitor() {
        stopRecentsMonitor()
        if (isChangingConfigurations || !::activityVm.isInitialized) return
        val currentTaskId = taskId
        val watcher = object : Runnable {
            override fun run() {
                if (hostVisible || isChangingConfigurations || !::activityVm.isInitialized) {
                    return
                }
                val manager = getSystemService(Activity.ACTIVITY_SERVICE) as? ActivityManager
                val taskStillExists = manager?.appTasks?.any { it.taskInfo?.id == currentTaskId } ?: true
                if (!taskStillExists) {
                    if (activityVm.desktopBridgeRunning) {
                        activityVm.stopDesktopBridge(reportStatus = false)
                    }
                    return
                }
                recentsMonitorHandler.postDelayed(this, 1_500L)
            }
        }
        recentsMonitorRunnable = watcher
        recentsMonitorHandler.postDelayed(watcher, 1_000L)
    }

    private fun handleIncomingImportIntent(incoming: Intent?) {
        if (!::activityVm.isInitialized) return
        val raw = incoming?.getStringExtra(EXTRA_BROWSER_IMPORT_INPUT)?.trim().orEmpty()
        if (raw.isBlank()) return
        activityVm.importFromBrowserClipboard(raw)
        incoming?.removeExtra(EXTRA_BROWSER_IMPORT_INPUT)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (!::activityVm.isInitialized) return
        val intent = incoming ?: return
        if (!Intent.ACTION_SEND.equals(intent.action, ignoreCase = true)) return

        val sharedText = buildList {
            val direct = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (direct.isNotBlank()) add(direct)
            val clipText = runCatching {
                intent.clipData
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(this@MainActivity)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
            }.getOrDefault("")
            if (clipText.isNotBlank()) add(clipText)
        }.firstOrNull { it.isNotBlank() }.orEmpty()

        if (sharedText.isBlank()) return
        activityVm.queueIncomingShareText(sharedText)

        intent.removeExtra(Intent.EXTRA_TEXT)
    }
}
