package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "trio_tv_prefs")

enum class AppLanguage(val code: String, val displayName: String) {
    TR("tr", "Türkçe"),
    EN("en", "English")
}

enum class AspectRatioMode(val labelTr: String, val labelEn: String) {
    FIT("16:9 / Orijinal", "16:9 / Fit"),
    FILL("Tam Ekran", "Stretch / Fill"),
    ZOOM("Yakınlaştır", "Zoom"),
    RATIO_4_3("4:3", "4:3")
}

enum class AccentTheme(val labelTr: String, val labelEn: String) {
    GOLD("Altın Sarısı", "Gold"),
    EMERALD("Zümrüt Yeşili", "Emerald"),
    SAPPHIRE("Safir Mavisi", "Sapphire"),
    RUBY("Yakut Kırmızısı", "Ruby"),
    AMETHYST("Mor Ametist", "Amethyst")
}

enum class ContentViewMode {
    LIST,
    GRID_3
}

enum class SortMode(val shortLabel: String) {
    DEFAULT("↕"),
    AZ("AZ"),
    ZA("ZA");

    fun next(): SortMode = when (this) {
        DEFAULT -> AZ
        AZ -> ZA
        ZA -> DEFAULT
    }
}

data class UserPreferences(
    val language: AppLanguage = AppLanguage.TR,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val accentTheme: AccentTheme = AccentTheme.GOLD,
    val activePlaylistId: Long = -1L,
    val lastLiveStreamId: Long = -1L,
    val liveViewMode: ContentViewMode = ContentViewMode.LIST,
    val vodViewMode: ContentViewMode = ContentViewMode.GRID_3,
    val seriesViewMode: ContentViewMode = ContentViewMode.GRID_3,
    val categoriesCompact: Boolean = false,
    val liveSortMode: SortMode = SortMode.DEFAULT,
    val vodSortMode: SortMode = SortMode.AZ,
    val seriesSortMode: SortMode = SortMode.AZ,
    val categoryConfigsJson: String = ""
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val ACTIVE_PLAYLIST_ID = longPreferencesKey("active_playlist_id")
        val LAST_LIVE_STREAM_ID = longPreferencesKey("last_live_stream_id")
        val LIVE_VIEW_MODE = stringPreferencesKey("live_view_mode")
        val VOD_VIEW_MODE = stringPreferencesKey("vod_view_mode")
        val SERIES_VIEW_MODE = stringPreferencesKey("series_view_mode")
        val CATEGORIES_COMPACT = booleanPreferencesKey("categories_compact")
        val LIVE_SORT_ALPHA = booleanPreferencesKey("live_sort_alpha")
        val VOD_SORT_ALPHA = booleanPreferencesKey("vod_sort_alpha")
        val SERIES_SORT_ALPHA = booleanPreferencesKey("series_sort_alpha")
        val LIVE_SORT_MODE = stringPreferencesKey("live_sort_mode")
        val VOD_SORT_MODE = stringPreferencesKey("vod_sort_mode")
        val SERIES_SORT_MODE = stringPreferencesKey("series_sort_mode")
        val CATEGORY_CONFIGS_JSON = stringPreferencesKey("category_configs_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            language = prefs[Keys.LANGUAGE]
                ?.let { code -> runCatching { AppLanguage.valueOf(code) }.getOrNull() }
                ?: AppLanguage.TR,
            aspectRatio = prefs[Keys.ASPECT_RATIO]
                ?.let { name -> runCatching { AspectRatioMode.valueOf(name) }.getOrNull() }
                ?: AspectRatioMode.FIT,
            accentTheme = prefs[Keys.ACCENT_THEME]
                ?.let { name -> runCatching { AccentTheme.valueOf(name) }.getOrNull() }
                ?: AccentTheme.GOLD,
            activePlaylistId = prefs[Keys.ACTIVE_PLAYLIST_ID] ?: -1L,
            lastLiveStreamId = prefs[Keys.LAST_LIVE_STREAM_ID] ?: -1L,
            liveViewMode = prefs[Keys.LIVE_VIEW_MODE]
                ?.let { runCatching { ContentViewMode.valueOf(it) }.getOrNull() }
                ?: ContentViewMode.LIST,
            vodViewMode = prefs[Keys.VOD_VIEW_MODE]
                ?.let { runCatching { ContentViewMode.valueOf(it) }.getOrNull() }
                ?: ContentViewMode.GRID_3,
            seriesViewMode = prefs[Keys.SERIES_VIEW_MODE]
                ?.let { runCatching { ContentViewMode.valueOf(it) }.getOrNull() }
                ?: ContentViewMode.GRID_3,
            categoriesCompact = prefs[Keys.CATEGORIES_COMPACT] ?: false,
            liveSortMode = prefs[Keys.LIVE_SORT_MODE]
                ?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (prefs[Keys.LIVE_SORT_ALPHA] == true) SortMode.AZ else SortMode.DEFAULT,
            vodSortMode = prefs[Keys.VOD_SORT_MODE]
                ?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (prefs[Keys.VOD_SORT_ALPHA] == false) SortMode.DEFAULT else SortMode.AZ,
            seriesSortMode = prefs[Keys.SERIES_SORT_MODE]
                ?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (prefs[Keys.SERIES_SORT_ALPHA] == false) SortMode.DEFAULT else SortMode.AZ,
            categoryConfigsJson = prefs[Keys.CATEGORY_CONFIGS_JSON].orEmpty()
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setAspectRatio(mode: AspectRatioMode) {
        context.dataStore.edit { it[Keys.ASPECT_RATIO] = mode.name }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = theme.name }
    }

    suspend fun setActivePlaylistId(id: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_PLAYLIST_ID] = id }
    }

    suspend fun setLastLiveStreamId(id: Long) {
        context.dataStore.edit { it[Keys.LAST_LIVE_STREAM_ID] = id }
    }

    suspend fun setViewMode(type: StreamType, mode: ContentViewMode) {
        val key = when (type) {
            StreamType.LIVE -> Keys.LIVE_VIEW_MODE
            StreamType.VOD -> Keys.VOD_VIEW_MODE
            StreamType.SERIES -> Keys.SERIES_VIEW_MODE
        }
        context.dataStore.edit { it[key] = mode.name }
    }

    suspend fun setCategoriesCompact(compact: Boolean) {
        context.dataStore.edit { it[Keys.CATEGORIES_COMPACT] = compact }
    }

    suspend fun setSortMode(type: StreamType, mode: SortMode) {
        val key = when (type) {
            StreamType.LIVE -> Keys.LIVE_SORT_MODE
            StreamType.VOD -> Keys.VOD_SORT_MODE
            StreamType.SERIES -> Keys.SERIES_SORT_MODE
        }
        context.dataStore.edit { it[key] = mode.name }
    }

    suspend fun updateCategoryConfig(
        playlistId: Long,
        streamType: StreamType,
        transform: (CategoryConfig) -> CategoryConfig
    ) {
        if (playlistId <= 0L) return
        context.dataStore.edit { prefs ->
            val currentJson = prefs[Keys.CATEGORY_CONFIGS_JSON].orEmpty()
            prefs[Keys.CATEGORY_CONFIGS_JSON] =
                CategoryConfigStore.updateConfig(currentJson, playlistId, streamType, transform)
        }
    }
}
