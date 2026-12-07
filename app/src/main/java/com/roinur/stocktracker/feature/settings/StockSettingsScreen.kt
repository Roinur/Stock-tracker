package com.roinur.stocktracker.feature.settings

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
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class StockSettingsActions(
    val showLayout: () -> Unit,
    val toggleThumbnails: () -> Unit,
    val showPersonalization: () -> Unit,
    val chooseCurrency: () -> Unit,
    val chooseTransactionCurrency: () -> Unit,
    val chooseTransactionLayout: () -> Unit,
    val chooseBackupFolder: () -> Unit,
    val importCsv: () -> Unit,
    val exportCsv: () -> Unit,
    val restorePortfolio: () -> Unit,
    val restoreRecovery: () -> Unit,
    val exportPortfolio: () -> Unit,
    val toggleThumbnailBackup: () -> Unit,
    val toggleAppLock: () -> Unit,
    val changePin: () -> Unit,
    val refetchAll: () -> Unit,
    val clearAll: () -> Unit
)

@Composable
internal fun StockSettingsScreen(
    vm: StockTrackerViewModel,
    active: StockSettingsCategory?,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onCategory: (StockSettingsCategory) -> Unit,
    actions: StockSettingsActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSearchBar(query, onQuery, onBack)
        if (active == null && query.isBlank()) {
            StockSettingsCategory.entries.forEach { category ->
                SettingsCategoryRow(category) { onCategory(category) }
            }
        }
        val matches = StockSettingsCategory.entries.filter { category ->
            if (query.isBlank()) category == active else settingsSearchMatches(query, category.searchTerms)
        }
        if (query.isNotBlank() && matches.isEmpty()) {
            SettingsNote(stockText("No settings match your search.", "Inga inställningar matchar din sökning."))
        }
        matches.forEach { category ->
            if (category == StockSettingsCategory.ABOUT) {
                StockAboutHeaderCard()
            }
            SettingsOptionSection(category, category.localizedSectionTitle(), category.searchTerms, active?.name, query) {
                when (category) {
                    StockSettingsCategory.APPEARANCE -> {
                        StockLanguageSetting()
                        StockSettingsButton(
                            "${stockText("Theme", "Tema")}: ${vm.themeMode.localizedLabel()}",
                            vm::cycleThemeMode
                        )
                        SettingsNote(stockText(
                            "Hold the theme control in the top bar to change accent color.",
                            "Håll inne temaknappen i toppfältet för att byta accentfärg."
                        ))
                        StockHomeRule()
                        StockSwitchRow(
                            label = stockText("Extra dark", "Extra mörkt tema"),
                            checked = vm.stockExtraDark,
                            onCheckedChange = { if (it != vm.stockExtraDark) vm.toggleStockExtraDark() }
                        )
                        StockSwitchRow(
                            label = stockText("Logos & thumbnails", "Logotyper och bilder"),
                            checked = vm.showThumbnails,
                            onCheckedChange = { if (it != vm.showThumbnails) actions.toggleThumbnails() }
                        )
                        StockHomeRule()
                        StockSettingsButton(
                            "${stockText("Holdings layout", "Innehavslayout")}: ${
                                if (vm.pureGalleryMode) stockText("Grid", "Rutnät") else stockText("List", "Lista")
                            }",
                            actions.showLayout
                        )
                    }

                    StockSettingsCategory.WIDGET -> StockWidgetSettingsSection()

                    StockSettingsCategory.LIBRARY -> {
                        StockSettingsButton(
                            "${stockText("Display currency", "Visningsvaluta")}: ${vm.stockDisplayCurrency.localizedLabel()}",
                            actions.chooseCurrency
                        )
                        StockQuoteCurrencySetting()
                        StockSettingsButton(
                            "${stockText("Transaction currency", "Transaktionsvaluta")}: ${vm.stockTransactionCurrency.localizedLabel(forTransaction = true)}",
                            actions.chooseTransactionCurrency
                        )
                        SettingsNote(stockText(
                            "Calculations run in transaction currency using historical FX on trade dates, then convert to display currency.",
                            "Beräkningar görs i transaktionsvalutan med historisk växelkurs på handelsdagen och konverteras sedan till visningsvalutan."
                        ))
                        StockHomeRule()
                        StockSettingsButton(
                            "${stockText("Transactions", "Transaktioner")}: ${vm.stockTransactionLayoutMode.localizedLabel()}",
                            actions.chooseTransactionLayout
                        )
                        StockFinancialBarLayoutSetting()
                        StockSettingsButton(
                            stockText("Collections & personalization", "Samlingar och anpassning"),
                            actions.showPersonalization
                        )
                        SettingsNote("${stockText("Collections", "Samlingar")}: ${vm.entryReadFilterCycleSummary()}")
                    }

                    StockSettingsCategory.BACKUP -> {
                        val busy = vm.backupProgressState != null || vm.stockBackupBusy
                        val hasAutoFolder = vm.autoBackupTreeUri.isNotBlank()
                        val backupLocale = LocalStockLocale.current
                        val folderLabel = if (hasAutoFolder) {
                            vm.autoBackupFolderLabel()
                        } else {
                            stockText("Not set", "Inte vald")
                        }
                        val lastAutoBackupLabel = remember(vm.lastAutoBackupEpochMs, backupLocale) {
                            val epoch = vm.lastAutoBackupEpochMs
                            if (epoch <= 0L) {
                                null
                            } else {
                                val fmt = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", backupLocale)
                                Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).format(fmt)
                            }
                        }

                        StockSettingsButton(
                            stockText("Set automatic backup folder", "Välj mapp för automatisk backup"),
                            actions.chooseBackupFolder,
                            !busy
                        )
                        SettingsNote("${stockText("Backup folder", "Backupmapp")}: $folderLabel")
                        if (lastAutoBackupLabel != null) {
                            SettingsNote("${stockText("Last automatic backup", "Senaste automatiska backup")}: $lastAutoBackupLabel")
                        }
                        StockSettingsButton(
                            stockText("Back up now", "Säkerhetskopiera nu"),
                            vm::backupNow,
                            !busy && hasAutoFolder
                        )
                        StockSettingsButton(
                            stockText("Restore automatic backup", "Återställ automatisk backup"),
                            vm::previewProceduralStockBackup,
                            !busy && hasAutoFolder
                        )
                        vm.backupProgressState?.let { progress ->
                            val fraction = if (progress.total > 0) {
                                (progress.processed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = progress.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (progress.total > 0) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                Text(
                                    text = if (progress.total > 0) {
                                        stockText(
                                            "Processed ${progress.processed} / ${progress.total} logos",
                                            "Bearbetade ${progress.processed} / ${progress.total} logotyper"
                                        )
                                    } else {
                                        stockText("Preparing backup archive...", "Förbereder säkerhetskopia...")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stockText(
                                        "New or updated: ${progress.written}  ·  Reused: ${progress.reused}  ·  Failed: ${progress.failed}",
                                        "Nya/uppdaterade: ${progress.written}  ·  Återanvända: ${progress.reused}  ·  Misslyckade: ${progress.failed}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StockSwitchRow(
                            label = stockText("Include logos in automatic backup", "Inkludera logotyper i automatisk backup"),
                            checked = vm.backupThumbnailArchiveEnabled,
                            enabled = !busy && hasAutoFolder,
                            onCheckedChange = { if (it != vm.backupThumbnailArchiveEnabled) actions.toggleThumbnailBackup() }
                        )
                        SettingsNote(stockText(
                            "Changes and app exits automatically update a full portfolio backup and CSV copy inside the StockTracker Backup subfolder.",
                            "Ändringar och när du lämnar appen uppdaterar automatiskt en fullständig portföljbackup och CSV-kopia i undermappen StockTracker Backup."
                        ))
                        StockHomeRule()
                        StockSettingsButton(stockText("Export portfolio backup", "Exportera portföljbackup"), actions.exportPortfolio, !busy)
                        StockSettingsButton(stockText("Restore portfolio backup", "Återställ portföljbackup"), actions.restorePortfolio, !busy)
                        if (vm.hasStockBackupRecovery) {
                            StockSettingsButton(stockText("Restore previous portfolio", "Återställ föregående portfölj"), actions.restoreRecovery, !busy)
                        }
                        StockHomeRule()
                        StockSettingsButton(stockText("Import Yahoo Finance CSV", "Importera Yahoo Finance CSV"), actions.importCsv, !busy)
                        StockSettingsButton(stockText("Export Yahoo Finance CSV", "Exportera Yahoo Finance CSV"), actions.exportCsv, !busy)
                    }

                    StockSettingsCategory.BRIDGE -> {
                        StockSettingsButton(
                            if (vm.desktopBridgeRunning) {
                                stockText("Stop Desktop Bridge", "Stoppa Desktop Bridge")
                            } else {
                                stockText("Start Desktop Bridge", "Starta Desktop Bridge")
                            },
                            vm::toggleDesktopBridge,
                            !vm.incognitoModeEnabled || vm.desktopBridgeRunning
                        )
                        if (vm.desktopBridgeRunning) {
                            StockSettingsButton(
                                stockText("Copy Desktop Bridge URL", "Kopiera Desktop Bridge-adress"),
                                vm::copyDesktopBridgeUrlToClipboard
                            )
                            SettingsNote(vm.desktopBridgeUrl)
                            Text(
                                text = "${stockText("Access code", "Åtkomstkod")}: ${vm.desktopBridgeChallengeCode}",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        SettingsNote(stockText(
                            "Desktop Bridge connects over your local network with a read-only portfolio view.",
                            "Desktop Bridge ansluter över ditt lokala nätverk med en skrivskyddad portföljvy."
                        ))
                    }

                    StockSettingsCategory.SECURITY -> {
                        StockSwitchRow(
                            label = stockText("App lock", "Applås"),
                            checked = vm.appLockEnabled,
                            onCheckedChange = { if (it != vm.appLockEnabled) actions.toggleAppLock() }
                        )
                        if (vm.appLockEnabled) {
                            StockSettingsButton(stockText("Change PIN", "Byt PIN-kod"), actions.changePin)
                            StockSwitchRow(
                                label = stockText("Biometric unlock", "Biometrisk upplåsning"),
                                checked = vm.appLockBiometricEnabled,
                                onCheckedChange = { vm.chooseAppLockBiometricEnabled(it) }
                            )
                        }
                    }

                    StockSettingsCategory.MAINTENANCE -> {
                        StockSettingsButton(stockText("Re-fetch all stock data", "Hämta om all aktiedata"), actions.refetchAll)
                        StockSettingsButton(stockText("Clear all holdings", "Rensa alla innehav"), actions.clearAll, destructive = true)
                    }

                    StockSettingsCategory.ABOUT -> {
                        val context = LocalContext.current
                        val (versionName, buildNumber) = remember(context) {
                            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                            val version = packageInfo.versionName.orEmpty().ifBlank { "1.0" }
                            val build = PackageInfoCompat.getLongVersionCode(packageInfo).toString()
                            version to build
                        }
                        StockHomeRule()
                        StockAboutInfoRow(
                            label = stockText("Version", "Version"),
                            value = versionName,
                        )
                        StockAboutInfoRow(
                            label = stockText("Build", "Bygge"),
                            value = buildNumber,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockAboutHeaderCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = StockShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_icon),
                contentDescription = "Stock Tracker",
                modifier = Modifier
                    .size(56.dp)
                    .clip(StockShapes.Control),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Stock Tracker",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stockText(
                        "Your personal portfolio & market tracker.",
                        "Din personliga portfölj- och marknadsspårare."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StockAboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun StockSettingsCategory.localizedSectionTitle(): String = when (this) {
    StockSettingsCategory.APPEARANCE -> stockText("Theme and layout", "Tema och layout")
    StockSettingsCategory.LIBRARY -> stockText("Collections and display", "Samlingar och visning")
    StockSettingsCategory.WIDGET -> stockText("Widget settings", "Widgetinställningar")
    StockSettingsCategory.BACKUP -> stockText("Backups and CSV", "Säkerhetskopior och CSV")
    StockSettingsCategory.BRIDGE -> stockText("Connection", "Anslutning")
    StockSettingsCategory.SECURITY -> stockText("Access", "Åtkomst")
    StockSettingsCategory.MAINTENANCE -> stockText("Market data and storage", "Marknadsdata och lagring")
    StockSettingsCategory.ABOUT -> stockText("App version", "Appversion")
}

private val StockSettingsCategory.searchTerms: String
    get() = "$title $summary " + when (this) {
        StockSettingsCategory.APPEARANCE -> "dark light system accent color grid gallery list language språk svenska english tema mörkt ljust utseende logotyper"
        StockSettingsCategory.WIDGET -> "widget home screen hemskärm currency valuta sek usd portfolio portfölj funds fonder open closed notis notification"
        StockSettingsCategory.LIBRARY -> "Personalization anpassning holdings innehav funds fonder cash kontanter watchlist bevakningslista sorting currency valuta sek usd fx transaction transaktion display showcase financial charts bar layout staplar kursvaluta"
        StockSettingsCategory.BACKUP -> "local files automatic folder mapp thumbnails logotyper images backup säkerhetskopia csv yahoo"
        StockSettingsCategory.BRIDGE -> "pairing parkoppling URL access code åtkomstkod nätverk"
        StockSettingsCategory.SECURITY -> "fingerprint biometrics biometri pin applås säkerhet"
        StockSettingsCategory.MAINTENANCE -> "quotes refetch delete clear rensa hämta om underhåll"
        StockSettingsCategory.ABOUT -> "version build bygge om appen"
    }

@Composable
private fun StockSettingsButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    SettingsActionButton(onClick, Modifier.fillMaxWidth(), enabled, destructive) {
        Text(label)
    }
}

@Composable
private fun StockQuoteCurrencySetting() {
    val context = LocalContext.current
    val native = LocalStockNativeQuoteCurrency.current
    val title = stockText("Share price currency", "Kursvaluta")
    val mode = if (native) stockText("Original", "Original") else stockText("App currency", "Appens valuta")
    StockSettingsButton("$title: $mode", { context.setStockNativeQuoteCurrency(!native) })
    SettingsNote(stockText(
        "Original uses the stock's trading currency for share prices. Position and portfolio totals keep the app currency.",
        "Original visar aktiekursen i handelsvalutan. Innehavets värde och portföljsumman följer appens valuta."
    ))
}

@Composable
private fun StockFinancialBarLayoutSetting() {
    val context = LocalContext.current
    var selected by remember(context) { mutableStateOf(context.stockFinancialBarLayout()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stockText("Financial chart bars", "Staplar för finansiella resultat")
    StockSettingsButton("$title: ${selected.localizedLabel()}", { choosing = true })
    if (choosing) {
        StockDialogShell(
            title = title,
            onDismiss = { choosing = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (layout in StockFinancialBarLayout.entries) {
                    StockDialogOptionRow(
                        label = layout.localizedLabel(),
                        selected = layout == selected,
                        onClick = {
                            context.setStockFinancialBarLayout(layout)
                            selected = layout
                            choosing = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StockLanguageSetting() {
    val context = LocalContext.current
    val locale = LocalStockLocale.current
    val selected = context.selectedStockLanguage()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stockText("Language", "Språk")
    StockSettingsButton("$title: ${selected.label(locale)}", { choosing = true })
    if (choosing) {
        StockDialogShell(
            title = title,
            subtitle = stockText("Applies to Stock Tracker and its widget.", "Gäller Stock Tracker och dess widget."),
            onDismiss = { choosing = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (language in StockLanguage.entries) {
                    StockDialogOptionRow(
                        label = language.label(locale),
                        selected = language == selected,
                        onClick = {
                            context.setStockLanguage(language)
                            choosing = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}
