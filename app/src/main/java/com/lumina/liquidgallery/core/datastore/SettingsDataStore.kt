package com.lumina.liquidgallery.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumina.liquidgallery.core.common.GraphicsMode
import com.lumina.liquidgallery.core.common.GroupMode
import com.lumina.liquidgallery.core.common.SortBy
import com.lumina.liquidgallery.core.common.SortOrder
import com.lumina.liquidgallery.core.common.ThemeMode
import com.lumina.liquidgallery.core.common.UiStyle
import com.lumina.liquidgallery.core.common.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lumina_settings"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val GRAPHICS_MODE = stringPreferencesKey("graphics_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val GROUP_MODE = stringPreferencesKey("group_mode")
        val SORT_BY = stringPreferencesKey("sort_by")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SHOW_VIDEO_DURATION = booleanPreferencesKey("show_video_duration")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val ICON_SCALE = floatPreferencesKey("icon_scale")
        val GLASS_TRANSLUCENCY = floatPreferencesKey("glass_translucency")
        val USER_NAME = stringPreferencesKey("user_name")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            graphicsMode = prefs[Keys.GRAPHICS_MODE]?.let {
                runCatching { GraphicsMode.valueOf(it) }.getOrNull()
            } ?: GraphicsMode.AUTO,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            uiStyle = prefs[Keys.UI_STYLE]?.let {
                runCatching { UiStyle.valueOf(it) }.getOrNull()
            } ?: UiStyle.LIQUID_GLASS,
            groupMode = prefs[Keys.GROUP_MODE]?.let {
                runCatching { GroupMode.valueOf(it) }.getOrNull()
            } ?: GroupMode.DAY,
            sortBy = prefs[Keys.SORT_BY]?.let {
                runCatching { SortBy.valueOf(it) }.getOrNull()
            } ?: SortBy.DATE,
            sortOrder = prefs[Keys.SORT_ORDER]?.let {
                runCatching { SortOrder.valueOf(it) }.getOrNull()
            } ?: SortOrder.DESCENDING,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(2, 5),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            showVideoDuration = prefs[Keys.SHOW_VIDEO_DURATION] ?: true,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.4f),
            iconScale = (prefs[Keys.ICON_SCALE] ?: 1.0f).coerceIn(0.8f, 1.4f),
            glassTranslucency = (prefs[Keys.GLASS_TRANSLUCENCY] ?: 0.55f).coerceIn(0.15f, 0.95f),
            userName = prefs[Keys.USER_NAME].orEmpty()
        )
    }

    suspend fun setGraphicsMode(mode: GraphicsMode) {
        context.settingsDataStore.edit { it[Keys.GRAPHICS_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUiStyle(style: UiStyle) {
        context.settingsDataStore.edit { it[Keys.UI_STYLE] = style.name }
    }

    suspend fun setGroupMode(mode: GroupMode) {
        context.settingsDataStore.edit { it[Keys.GROUP_MODE] = mode.name }
    }

    suspend fun setSort(sortBy: SortBy, sortOrder: SortOrder) {
        context.settingsDataStore.edit {
            it[Keys.SORT_BY] = sortBy.name
            it[Keys.SORT_ORDER] = sortOrder.name
        }
    }

    suspend fun setGridColumns(columns: Int) {
        context.settingsDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(2, 5) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setShowVideoDuration(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_VIDEO_DURATION] = show }
    }

    suspend fun setFontScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.8f, 1.4f) }
    }

    suspend fun setIconScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.ICON_SCALE] = scale.coerceIn(0.8f, 1.4f) }
    }

    suspend fun setGlassTranslucency(value: Float) {
        context.settingsDataStore.edit { it[Keys.GLASS_TRANSLUCENCY] = value.coerceIn(0.15f, 0.95f) }
    }

    suspend fun setUserName(name: String) {
        context.settingsDataStore.edit { it[Keys.USER_NAME] = name.take(24) }
    }
}
