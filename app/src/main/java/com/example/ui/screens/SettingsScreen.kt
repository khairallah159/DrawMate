package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.GridStyle
import com.example.data.local.UserPreferences
import com.example.ui.theme.StatusComplete
import com.example.ui.theme.StatusCompleteContainer
import com.example.ui.viewmodel.formatBytes
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    storageBytes: Long,
    onSetThemeMode: (String) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetDefaultOpacity: (Float) -> Unit,
    onSetGridEnabled: (Boolean) -> Unit,
    onSetGridRows: (Int) -> Unit,
    onSetGridCols: (Int) -> Unit,
    onSetGridThickness: (Float) -> Unit,
    onSetGridOpacity: (Float) -> Unit,
    onSetGridStyle: (GridStyle) -> Unit,
    onSetShowGridCoords: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Privacy Guarantee Banner
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = StatusCompleteContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Private Offline",
                    tint = StatusComplete,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Private & Offline Only",
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusComplete
                    )
                    Text(
                        text = "No account, no cloud uploads, no ads, and no tracking. Everything stays inside your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Appearance Card
        SettingsCard(icon = Icons.Filled.Palette, title = "Appearance") {
            Text(
                text = "Studio Theme",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("DARK" to "Dark Studio", "LIGHT" to "Paper Light", "SYSTEM" to "System").forEach { (key, label) ->
                    FilterChip(
                        selected = prefs.themeMode == key,
                        onClick = { onSetThemeMode(key) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("theme_chip_${key.lowercase()}")
                    )
                }
            }
        }

        // Camera Tracing Preferences
        SettingsCard(icon = Icons.Filled.Smartphone, title = "Camera & Drawing Feel") {
            SettingToggleRow(
                title = "Keep Screen Awake",
                subtitle = "Prevents screen timeout while tracing on paper",
                checked = prefs.keepScreenAwake,
                onCheckedChange = onSetKeepScreenAwake
            )
            SettingToggleRow(
                title = "Haptic Feedback",
                subtitle = "Subtle vibration when locking or resetting overlay",
                checked = prefs.hapticsEnabled,
                onCheckedChange = onSetHapticsEnabled
            )
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Default Overlay Opacity", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${(prefs.defaultOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = prefs.defaultOpacity,
                    onValueChange = onSetDefaultOpacity,
                    valueRange = 0.1f..1.0f
                )
            }
        }

        // Default Grid System Card
        SettingsCard(icon = Icons.Filled.Grid4x4, title = "Default Grid System") {
            SettingToggleRow(
                title = "Show Grid on Launch",
                subtitle = "Overlay matching reference grid inside camera",
                checked = prefs.gridEnabled,
                onCheckedChange = onSetGridEnabled
            )
            SettingToggleRow(
                title = "Coordinate Labels (A1, B2…)",
                subtitle = "Print column and row guides along edges",
                checked = prefs.showGridCoordinates,
                onCheckedChange = onSetShowGridCoords
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridStyle.entries.forEach { st ->
                    FilterChip(
                        selected = prefs.gridStyle == st,
                        onClick = { onSetGridStyle(st) },
                        label = { Text(st.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GridDimensionControl("Rows", prefs.gridRows, { onSetGridRows(prefs.gridRows - 1) }, { onSetGridRows(prefs.gridRows + 1) })
                GridDimensionControl("Cols", prefs.gridCols, { onSetGridCols(prefs.gridCols - 1) }, { onSetGridCols(prefs.gridCols + 1) })
            }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Grid Opacity", style = MaterialTheme.typography.titleSmall)
                    Text("${(prefs.gridOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = prefs.gridOpacity, onValueChange = onSetGridOpacity, valueRange = 0.1f..1.0f)
            }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Line Thickness", style = MaterialTheme.typography.titleSmall)
                    Text("${String.format("%.1f", prefs.gridThickness)} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = prefs.gridThickness, onValueChange = onSetGridThickness, valueRange = 0.5f..4.5f)
            }
        }

        // Local Storage Management
        SettingsCard(icon = Icons.Filled.CleaningServices, title = "Local Storage") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Stored Drawings & Cache", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = formatBytes(storageBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = onClearCache,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("clear_cache_button")
                ) {
                    Text("Clear Temp")
                }
            }
            Text(
                text = "DrawMate v1.0 · Optimized for Android CameraX",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GridDimensionControl(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = onDec) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        IconButton(onClick = onInc) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $label")
        }
    }
}
