package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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

data class UserPreferences(
    val language: AppLanguage = AppLanguage.TR,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val accentTheme: AccentTheme = AccentTheme.GOLD,
    val activePlaylistId: Long = -1L,
    val lastLiveStreamId: Long = -1L
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val ACTIVE_PLAYLIST_ID = longPreferencesKey("active_playlist_id")
        val LAST_LIVE_STREAM_ID = longPreferencesKey("last_live_stream_id")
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
            lastLiveStreamId = prefs[Keys.LAST_LIVE_STREAM_ID] ?: -1L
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
}
