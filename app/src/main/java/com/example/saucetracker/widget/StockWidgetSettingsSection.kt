package com.example.saucetracker.widget

import com.roinur.stocktracker.R
import com.roinur.stocktracker.app.*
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

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StockWidgetSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savingBackground by remember { mutableStateOf(false) }
    var hasBackground by remember { mutableStateOf(StockWidgetBackground.exists(context)) }
    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            savingBackground = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching { StockWidgetBackground.save(context, uri) }.isSuccess }
                savingBackground = false
                if (saved) {
                    hasBackground = true
                    StockWidgetProvider.refresh(context)
                } else {
                    val msg = context.stockLocale().stockText("Could not open this image.", "Kunde inte öppna bilden.")
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    var settings by remember { mutableStateOf(stockWidgetSettings(context)) }
    var notification by remember { mutableStateOf(StockOverviewNotification.optedIn(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) {
            notification = true
            StockOverviewNotification.setEnabled(context, true)
        }
    }
    var choosingCurrency by rememberSaveable { mutableStateOf(false) }
    SettingsActionButton(onClick = { StockWidgetProvider.requestPin(context) }, modifier = Modifier.fillMaxWidth()) {
        Text(stockText("Add home screen widget", "Lägg till widget på hemskärmen"))
    }
    SettingsActionButton(onClick = { choosingCurrency = true }, modifier = Modifier.fillMaxWidth()) {
        Text(stockText("Widget currency", "Widgetvaluta") + ": " + settings.currency.widgetLabel())
    }
    SettingsActionButton(onClick = { if (!savingBackground) pickBackground.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
        Text(when {
            savingBackground -> stockText("Saving widget background...", "Sparar widgetbakgrunden...")
            hasBackground -> stockText("Change widget background", "Byt widgetbakgrund")
            else -> stockText("Choose widget background", "Välj widgetbakgrund")
        })
    }
    if (hasBackground && !savingBackground) {
        SettingsActionButton(onClick = {
            StockWidgetBackground.clear(context)
            hasBackground = false
            StockWidgetProvider.refresh(context)
        }, modifier = Modifier.fillMaxWidth()) {
            Text(stockText("Reset widget background", "Återställ widgetbakgrund"))
        }
    }
    StockSwitchRow(
        label = stockText("Match TrackerHub background overlay", "Matcha TrackerHubs bakgrundstoning"),
        subtitle = stockText("Applies to custom background images.", "Gäller egna bakgrundsbilder."),
        checked = settings.matchTrackerHubOverlay,
        onCheckedChange = {
            settings = settings.copy(matchTrackerHubOverlay = it)
            saveStockWidgetSettings(context, settings)
        },
    )
    StockHomeRule()
    Text(stockText("Show only open positions", "Visa bara öppna positioner"), style = MaterialTheme.typography.titleSmall)
    StockSwitchRow(
        label = stockText("Portfolio", "Portfölj"),
        checked = settings.portfolioOpenOnly,
        onCheckedChange = {
            settings = settings.copy(portfolioOpenOnly = it)
            saveStockWidgetSettings(context, settings)
        },
    )
    StockSwitchRow(
        label = stockText("Funds", "Fonder"),
        checked = settings.fundsOpenOnly,
        onCheckedChange = {
            settings = settings.copy(fundsOpenOnly = it)
            saveStockWidgetSettings(context, settings)
        },
    )
    Text(
        text = stockText("Position filters only affect the home screen widget.", "Positionsfiltren gäller bara widgeten."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    StockHomeRule()
    StockSwitchRow(
        label = stockText("Portfolio notification", "Portföljnotis"),
        subtitle = stockText("Silent overview in your notification shade, using widget currency.", "Tyst översikt i notispanelen med widgetens valuta."),
        checked = notification,
        onCheckedChange = { enabled ->
            when {
                !enabled || StockOverviewNotification.allowed(context) -> {
                    notification = enabled
                    StockOverviewNotification.setEnabled(context, enabled)
                }
                Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        },
    )
    if (choosingCurrency) {
        StockDialogShell(
            title = stockText("Widget currency", "Widgetvaluta"),
            onDismiss = { choosingCurrency = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StockDisplayCurrency.entries.forEach { option ->
                    StockDialogOptionRow(
                        label = option.widgetLabel(),
                        selected = settings.currency == option,
                        onClick = {
                            settings = settings.copy(currency = option)
                            saveStockWidgetSettings(context, settings)
                            choosingCurrency = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StockDisplayCurrency.widgetLabel() = if (this == StockDisplayCurrency.AUTO) stockText("Follow app", "Följ appen") else label
