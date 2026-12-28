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
    EN("en", "English"),
    DE("de", "Deutsch"),
    FR("fr", "Français"),
    ES("es", "Español"),
    IT("it", "Italiano"),
    AR("ar", "العربية"),
    RU("ru", "Русский"),
    NL("nl", "Nederlands"),
    AZ("az", "Azərbaycanca")
}

enum class AspectRatioMode(val labelTr: String, val labelEn: String) {
    FIT("16:9 / Orijinal", "16:9 / Fit"),
    FILL("Tam Ekran", "Stretch / Fill"),
    ZOOM("Yakınlaştır", "Zoom"),
    RATIO_4_3("4:3", "4:3")
}

enum class AccentTheme(val labelTr: String, val labelEn: String) {
    GOLD("Altın Sarısı", "Gold"),
    AMBER("Kehribar", "Amber"),
    SUNSET("Gün Batımı", "Sunset Orange"),
    CORAL("Mercan", "Coral"),
    RUBY("Yakut Kırmızısı", "Ruby"),
    ROSE("Gül Pembesi", "Rose Pink"),
    AMETHYST("Mor Ametist", "Amethyst"),
    INDIGO("Çivit Mavisi", "Indigo"),
    SAPPHIRE("Safir Mavisi", "Sapphire"),
    CYAN("Turkuaz", "Cyan"),
    EMERALD("Zümrüt Yeşili", "Emerald"),
    MINT("Nane Yeşili", "Mint Teal")
}

enum class UserAgentProfile(
    val labelTr: String,
    val labelEn: String,
    val userAgentValue: String
) {
    AUTO(
        labelTr = "Otomatik (Varsayılan)",
        labelEn = "Auto (Default)",
        userAgentValue = "TrioTV/3.2 (Linux; Android) ExoPlayerLib/1.5.1"
    ),
    TRIO_TV(
        labelTr = "Trio TV",
        labelEn = "Trio TV",
        userAgentValue = "TrioTV/3.2 (Android; ExoPlayer)"
    ),
    VLC(
        labelTr = "VLC",
        labelEn = "VLC",
        userAgentValue = "VLC/3.0.20 LibVLC/3.0.20"
    ),
    SMART_TV(
        labelTr = "Smart TV",
        labelEn = "Smart TV",
        userAgentValue = "Mozilla/5.0 (SMART-TV; Linux; Tizen 7.0) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/2.2 TV Safari/537.36"
    ),
    CHROME(
        labelTr = "Chrome",
        labelEn = "Chrome",
        userAgentValue = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    ),
    IPTV_SMARTERS(
        labelTr = "IPTV Smarters",
        labelEn = "IPTV Smarters",
        userAgentValue = "IPTVSmartersPro/4.0.4 (Linux; Android)"
    ),
    CUSTOM(
        labelTr = "Özel",
        labelEn = "Custom",
        userAgentValue = ""
    );

    fun resolve(customValue: String): String = when (this) {
        CUSTOM -> customValue.trim().ifBlank { AUTO.userAgentValue }
        else -> userAgentValue
    }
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
    val userAgentProfile: UserAgentProfile = UserAgentProfile.AUTO,
    val customUserAgent: String = "",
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
) {
    val effectiveUserAgent: String
        get() = userAgentProfile.resolve(customUserAgent)
}

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val USER_AGENT_PROFILE = stringPreferencesKey("user_agent_profile")
        val CUSTOM_USER_AGENT = stringPreferencesKey("custom_user_agent")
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
            userAgentProfile = prefs[Keys.USER_AGENT_PROFILE]
                ?.let { name -> runCatching { UserAgentProfile.valueOf(name) }.getOrNull() }
                ?: UserAgentProfile.AUTO,
            customUserAgent = prefs[Keys.CUSTOM_USER_AGENT].orEmpty(),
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

    suspend fun setUserAgentProfile(profile: UserAgentProfile, customValue: String = "") {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_AGENT_PROFILE] = profile.name
            if (profile == UserAgentProfile.CUSTOM) {
                prefs[Keys.CUSTOM_USER_AGENT] = customValue.trim()
            }
        }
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
