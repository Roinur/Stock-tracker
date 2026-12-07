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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal enum class StockSettingsCategory(val title: String, val summary: String, val path: String) {
    APPEARANCE("Appearance", "Theme, thumbnails and holdings layout", "M12,3a9,9 0,1 0,0 18h1a2,2 0,0 0,1.4 -3.4c-.5,-.5 -.1,-1.6 .7,-1.6H17a4,4 0,0 0,4 -4c0,-5 -4,-9 -9,-9z M7,8h2v2H7z M11,6h2v2h-2z M15,8h2v2h-2z M6,12h2v2H6z"),
    LIBRARY("Portfolio", "Collections, display currency and transactions", "M4,3h13v16H4z M7,1h13v16h-2V3H7z M7,6h7v2H7z M7,10h7v2H7z M7,14h5v2H7z"),
    WIDGET("Widget", "Home screen, currency and position filters", "M3,3h8v8H3zM13,3h8v5h-8zM13,10h8v11h-8zM3,13h8v8H3z"),
    BRIDGE("Desktop Bridge", "Local connection and pairing", "M10,3a7,7 0,1 0,0 14a7,7 0,0 0,0 -14z M10,5a5,5 0,1 1,0 10a5,5 0,0 1,0 -10z M15,14l7,7 -1.5,1.5 -7,-7z"),
    BACKUP("Backup & sharing", "Portfolio backup, restore and Yahoo Finance CSV", "M12,3a9,9 0,1 1,-8 5H1l4,-5 4,5H6a7,7 0,1 0,6 -3z M11,8h2v5l4,2 -1,2 -5,-3z"),
    SECURITY("Security", "App lock, PIN and biometrics", "M12,2l8,3v6c0,5 -4,9 -8,11C8,20 4,16 4,11V5z M12,5L7,7v4c0,3 2,6 5,8z"),
    MAINTENANCE("Maintenance", "Refresh market data and manage saved holdings", "M15,3a6,6 0,0 0,-7 8L2,17a3,3 0,0 0,4 4l7,-7a6,6 0,0 0,8 -7l-4,4 -4,-4 4,-4z"),
    ABOUT("About", "Stock Tracker version and build", "M12,2a10,10 0,1 0,0 20a10,10 0,0 0,0 -20z M12,4a8,8 0,1 1,0 16a8,8 0,0 1,0 -16z M11,7h2v2h-2z M11,11h2v6h-2z")
}

@Composable
internal fun StockSettingsCategory.localizedTitle(): String = stockText(title, when (this) {
    StockSettingsCategory.APPEARANCE -> "Utseende"
    StockSettingsCategory.LIBRARY -> "Portfölj"
    StockSettingsCategory.WIDGET -> "Widget"
    StockSettingsCategory.BRIDGE -> "Desktop Bridge"
    StockSettingsCategory.BACKUP -> "Säkerhetskopiering och CSV"
    StockSettingsCategory.SECURITY -> "Säkerhet"
    StockSettingsCategory.MAINTENANCE -> "Underhåll"
    StockSettingsCategory.ABOUT -> "Om appen"
})

@Composable
internal fun StockSettingsCategory.localizedSummary(): String = stockText(summary, when (this) {
    StockSettingsCategory.APPEARANCE -> "Språk, tema, logotyper och layout"
    StockSettingsCategory.LIBRARY -> "Samlingar, valutor, transaktioner och grafer"
    StockSettingsCategory.WIDGET -> "Hemskärm, valuta och positionsfilter"
    StockSettingsCategory.BRIDGE -> "Lokal anslutning och parkoppling"
    StockSettingsCategory.BACKUP -> "Portföljbackup, återställning och Yahoo Finance CSV"
    StockSettingsCategory.SECURITY -> "Applås, PIN-kod och biometri"
    StockSettingsCategory.MAINTENANCE -> "Uppdatera marknadsdata och rensa sparade innehav"
    StockSettingsCategory.ABOUT -> "Version och bygginformation"
})

private fun settingsVector(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black)).build()
private val categoryIcons = StockSettingsCategory.entries.associateWith { settingsVector(it.name, it.path) }

internal fun settingsSearchMatches(query: String, text: String): Boolean {
    val haystack = text.lowercase()
    return query.trim().lowercase().split(Regex("\\s+")).filter(String::isNotBlank).all { it in haystack }
}

@Composable
internal fun SettingsSearchBar(query: String, onQuery: (String) -> Unit, onBack: () -> Unit) {
    var editor by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(query)) }
    var published by remember { mutableStateOf(query) }
    val publish by rememberUpdatedState(onQuery)
    LaunchedEffect(query) {
        if (query != published) {
            published = query
            editor = TextFieldValue(query, TextRange(query.length))
        }
    }
    LaunchedEffect(editor.text) {
        if (editor.text != published) {
            delay(150)
            published = editor.text
            publish(editor.text)
        }
    }
    fun clear() {
        editor = TextFieldValue("")
        published = ""
        onQuery("")
    }
    OutlinedTextField(
        value = editor,
        onValueChange = { editor = it },
        singleLine = true,
        placeholder = { Text(stockText("Search settings", "Sök i inställningar")) },
        modifier = Modifier.fillMaxWidth(),
        shape = StockShapes.Control,
        leadingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (editor.text.isNotBlank()) clear() else onBack() }) {
                    StockGlyph(
                        icon = StockNavIcon.Back,
                        size = 20.dp,
                        description = stockText("Back", "Tillbaka"),
                    )
                }
                StockGlyph(
                    icon = StockNavIcon.Search,
                    size = 20.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        trailingIcon = if (editor.text.isNotBlank()) {
            {
                IconButton(onClick = { clear() }) {
                    StockGlyph(
                        icon = StockNavIcon.Close,
                        size = 18.dp,
                        description = stockText("Clear search", "Rensa sökning"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
internal fun SettingsCategoryRow(category: StockSettingsCategory, onClick: () -> Unit) {
    Surface(shape = StockShapes.Card, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StockShapes.Card)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = categoryIcons.getValue(category),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = category.localizedTitle(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = category.localizedSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StockGlyph(
                icon = StockNavIcon.Chevron,
                size = 18.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
internal fun SettingsOptionSection(
    category: StockSettingsCategory,
    title: String,
    terms: String,
    active: String?,
    query: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val localizedCategory = category.localizedTitle()
    val visible = if (query.isNotBlank()) {
        settingsSearchMatches(query, "${category.title} $localizedCategory $title $terms")
    } else {
        active == category.name
    }
    if (!visible) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = StockShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = categoryIcons.getValue(category),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (query.isNotBlank()) "$localizedCategory · $title" else title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            content()
        }
    }
}
