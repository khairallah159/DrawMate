package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "drawmate_prefs")

data class UserPreferences(
    val themeMode: String = "DARK",
    val keepScreenAwake: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultOpacity: Float = 0.55f,
    val gridEnabled: Boolean = false,
    val gridRows: Int = 4,
    val gridCols: Int = 4,
    val gridThickness: Float = 1.5f,
    val gridOpacity: Float = 0.55f,
    val gridStyle: GridStyle = GridStyle.STANDARD,
    val showGridCoordinates: Boolean = true,
    val lastDrawingId: Long = -1L,
    val sampleSeeded: Boolean = false
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DEFAULT_OPACITY = floatPreferencesKey("default_opacity")
        val GRID_ENABLED = booleanPreferencesKey("grid_enabled")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val GRID_COLS = intPreferencesKey("grid_cols")
        val GRID_THICKNESS = floatPreferencesKey("grid_thickness")
        val GRID_OPACITY = floatPreferencesKey("grid_opacity")
        val GRID_STYLE = stringPreferencesKey("grid_style")
        val SHOW_GRID_COORDS = booleanPreferencesKey("show_grid_coords")
        val LAST_DRAWING_ID = longPreferencesKey("last_drawing_id")
        val SAMPLE_SEEDED = booleanPreferencesKey("sample_seeded")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            defaultOpacity = prefs[Keys.DEFAULT_OPACITY] ?: 0.55f,
            gridEnabled = prefs[Keys.GRID_ENABLED] ?: false,
            gridRows = (prefs[Keys.GRID_ROWS] ?: 4).coerceIn(2, 16),
            gridCols = (prefs[Keys.GRID_COLS] ?: 4).coerceIn(2, 16),
            gridThickness = (prefs[Keys.GRID_THICKNESS] ?: 1.5f).coerceIn(0.5f, 5.0f),
            gridOpacity = (prefs[Keys.GRID_OPACITY] ?: 0.55f).coerceIn(0.1f, 1.0f),
            gridStyle = runCatching {
                GridStyle.valueOf(prefs[Keys.GRID_STYLE] ?: GridStyle.STANDARD.name)
            }.getOrDefault(GridStyle.STANDARD),
            showGridCoordinates = prefs[Keys.SHOW_GRID_COORDS] ?: true,
            lastDrawingId = prefs[Keys.LAST_DRAWING_ID] ?: -1L,
            sampleSeeded = prefs[Keys.SAMPLE_SEEDED] ?: false
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDefaultOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_OPACITY] = opacity.coerceIn(0.0f, 1.0f) }
    }

    suspend fun setGridEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GRID_ENABLED] = enabled }
    }

    suspend fun setGridRows(rows: Int) {
        context.dataStore.edit { it[Keys.GRID_ROWS] = rows.coerceIn(2, 16) }
    }

    suspend fun setGridCols(cols: Int) {
        context.dataStore.edit { it[Keys.GRID_COLS] = cols.coerceIn(2, 16) }
    }

    suspend fun setGridThickness(thickness: Float) {
        context.dataStore.edit { it[Keys.GRID_THICKNESS] = thickness.coerceIn(0.5f, 5.0f) }
    }

    suspend fun setGridOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.GRID_OPACITY] = opacity.coerceIn(0.1f, 1.0f) }
    }

    suspend fun setGridStyle(style: GridStyle) {
        context.dataStore.edit { it[Keys.GRID_STYLE] = style.name }
    }

    suspend fun setShowGridCoordinates(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_GRID_COORDS] = show }
    }

    suspend fun setLastDrawingId(id: Long) {
        context.dataStore.edit { it[Keys.LAST_DRAWING_ID] = id }
    }

    suspend fun markSampleSeeded() {
        context.dataStore.edit { it[Keys.SAMPLE_SEEDED] = true }
    }
}
