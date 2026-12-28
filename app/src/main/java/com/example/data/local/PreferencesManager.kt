package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
    BLUE_DEFAULT("Mavi (Varsayılan)", "Blue (Default)"),
    GOLD("Altın Sarısı", "Gold"),
    BROWN_MINT("Kahverengi + Nane yeşili", "Brown + Mint"),
    BROWN_BEIGE("Kahverengi + Bej", "Brown + Beige"),
    BURGUNDY_GOLD("Bordo + Altın", "Burgundy + Gold"),
    BURGUNDY_PINK("Bordo + Pembe", "Burgundy + Pink"),
    TEAL_LAVENDER("Mavi-yeşil + Lavanta", "Teal + Lavender"),
    TEAL_AQUA("Mavi-yeşil + Akuamarin", "Teal + Aquamarine"),
    DARK_TEAL_PEACH("Koyu mavi-yeşil + Şeftali", "Dark Teal + Peach"),
    DARK_TEAL_CYAN("Koyu mavi-yeşil + Turkuaz", "Dark Teal + Cyan"),
    BLUE_ORANGE("Mavi + Turuncu", "Blue + Orange"),
    BLUE_SKY("Mavi + Gök mavisi", "Blue + Sky"),
    NAVY_CYAN("Lacivert + Turkuaz", "Navy + Cyan"),
    NAVY_BLUE("Lacivert + Mavi", "Navy + Blue"),
    INDIGO_LIME("Çivit mavisi + Limon yeşili", "Indigo + Lime"),
    INDIGO_LILAC("Çivit mavisi + Leylak", "Indigo + Lilac"),
    NAVY_PURPLE("Lacivert + Mor", "Navy + Purple"),
    NAVY_LAVENDER("Lacivert + Lavanta", "Navy + Lavender"),
    PURPLE_LIME("Mor + Limon yeşili", "Purple + Lime"),
    PURPLE_VIOLET("Mor + Menekşe", "Purple + Violet"),
    BLACK_CYAN("Siyah + Turkuaz", "Black + Cyan"),
    BLACK_GOLD("Siyah + Altın", "Black + Gold"),
    EMERALD("Zümrüt Yeşili", "Emerald"),
    SAPPHIRE("Safir Mavisi", "Sapphire"),
    RUBY("Yakut Kırmızısı", "Ruby"),
    AMETHYST("Mor Ametist", "Amethyst")
}

enum class UserAgentProfile(
    val labelTr: String,
    val labelEn: String,
    val userAgentValue: String
) {
    AUTO("Otomatik (Varsayılan)", "Auto (Default)", "TrioTV/3.2 (Linux; Android) ExoPlayerLib/1.5.1"),
    TRIO_TV("Trio TV", "Trio TV", "TrioTV/3.2 (Android; ExoPlayer)"),
    VLC("VLC", "VLC", "VLC/3.0.20 LibVLC/3.0.20"),
    SMART_TV("Smart TV", "Smart TV", "Mozilla/5.0 (SMART-TV; Linux; Tizen 7.0) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/2.2 TV Safari/537.36"),
    CHROME("Chrome", "Chrome", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"),
    IPTV_SMARTERS("IPTV Smarters", "IPTV Smarters", "IPTVSmartersPro/4.0.4 (Linux; Android)"),
    CUSTOM("Özel", "Custom", "");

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
    val accentTheme: AccentTheme = AccentTheme.BLUE_DEFAULT,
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
    val categoryConfigsJson: String = "",
    // General & Appearance
    val clockFormat: ClockFormatMode = ClockFormatMode.HOUR_24,
    val startupScreen: StartupScreenMode = StartupScreenMode.LIVE,
    val askAccountOnStart: Boolean = false,
    val weatherCityId: String = "istanbul",
    val uiScalePercent: Int = 100,
    val fontScalePercent: Int = 100,
    val showChannelNumbers: Boolean = true,
    val showStreamInfoBadge: Boolean = true,
    // Auto refresh & EPG
    val autoRefreshInterval: AutoRefreshInterval = AutoRefreshInterval.H12,
    val epgOffsetHours: Int = 0,
    val epgRetention: EpgRetentionDays = EpgRetentionDays.D7,
    // Live TV
    val backupStreamEnabled: Boolean = true,
    val liveRewindMinutes: Int = 60,
    val reconnectDelaySeconds: Int = 15,
    val reconnectRetries: Int = 6,
    val liveBufferPreset: BufferPreset = BufferPreset.MEDIUM,
    val invertChannelKeys: Boolean = false,
    // Playback & Phone
    val autoNextEpisode: Boolean = true,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.CONTINUE,
    val seekStepSeconds: Int = 15,
    val vodBufferPreset: BufferPreset = BufferPreset.MEDIUM,
    val useExternalPlayer: Boolean = false,
    val swipeGesturesEnabled: Boolean = true,
    val swipeSensitivityPercent: Int = 100,
    val autoPipOnLeave: Boolean = false,
    val allowCellularData: Boolean = true,
    val cellularMaxQuality: VideoQualityLimit = VideoQualityLimit.SD_576,
    // Video & Audio & Decoding
    val maxVideoQuality: VideoQualityLimit = VideoQualityLimit.AUTO,
    val videoDecoderMode: DecoderMode = DecoderMode.HARDWARE,
    val deinterlaceEnabled: Boolean = false,
    val audioDecoderMode: DecoderMode = DecoderMode.SOFTWARE,
    val preferMultichannelAudio: Boolean = true,
    val audioPassthrough: Boolean = false,
    val volumeBoostPercent: Int = 100,
    val normalizeVolume: Boolean = false,
    val nightAudioMode: Boolean = false,
    val audioDelayMs: Int = 0,
    val preferredAudioLang: String = "tr",
    val preferredSubtitleLang: String = "tr",
    val subtitleSizePercent: Int = 100,
    val subtitleColor: SubtitleColorOption = SubtitleColorOption.WHITE,
    // Parental control
    val parentalEnabled: Boolean = false,
    val parentalPin: String = "",
    // Last watched stream (auto-resume in fullscreen on reopen)
    val lastPlayedStreamId: Long = -1L,
    val lastPlayedTitle: String = "",
    val lastPlayedUrl: String = "",
    val lastPlayedIsLive: Boolean = true,
    val lastPlayedUserAgent: String = "",
    val lastPlayedReferrer: String = ""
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
        // Extended
        val CLOCK_FORMAT = stringPreferencesKey("clock_format")
        val STARTUP_SCREEN = stringPreferencesKey("startup_screen")
        val ASK_ACCOUNT = booleanPreferencesKey("ask_account_on_start")
        val WEATHER_CITY = stringPreferencesKey("weather_city_id")
        val UI_SCALE = intPreferencesKey("ui_scale_percent")
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val SHOW_CHANNEL_NUMBERS = booleanPreferencesKey("show_channel_numbers")
        val SHOW_STREAM_INFO = booleanPreferencesKey("show_stream_info_badge")
        val AUTO_REFRESH = stringPreferencesKey("auto_refresh_interval")
        val EPG_OFFSET = intPreferencesKey("epg_offset_hours")
        val EPG_RETENTION = stringPreferencesKey("epg_retention_days")
        val BACKUP_STREAM = booleanPreferencesKey("backup_stream_enabled")
        val LIVE_REWIND_MIN = intPreferencesKey("live_rewind_minutes")
        val RECONNECT_DELAY = intPreferencesKey("reconnect_delay_sec")
        val RECONNECT_RETRIES = intPreferencesKey("reconnect_retries")
        val LIVE_BUFFER = stringPreferencesKey("live_buffer_preset")
        val INVERT_CH_KEYS = booleanPreferencesKey("invert_channel_keys")
        val AUTO_NEXT_EP = booleanPreferencesKey("auto_next_episode")
        val RESUME_BEHAVIOR = stringPreferencesKey("resume_behavior")
        val SEEK_STEP = intPreferencesKey("seek_step_seconds")
        val VOD_BUFFER = stringPreferencesKey("vod_buffer_preset")
        val USE_EXTERNAL_PLAYER = booleanPreferencesKey("use_external_player")
        val SWIPE_GESTURES = booleanPreferencesKey("swipe_gestures_enabled")
        val SWIPE_SENSITIVITY = intPreferencesKey("swipe_sensitivity_percent")
        val AUTO_PIP = booleanPreferencesKey("auto_pip_on_leave")
        val ALLOW_CELLULAR = booleanPreferencesKey("allow_cellular_data")
        val CELLULAR_MAX_Q = stringPreferencesKey("cellular_max_quality")
        val MAX_VIDEO_Q = stringPreferencesKey("max_video_quality")
        val VIDEO_DECODER = stringPreferencesKey("video_decoder_mode")
        val DEINTERLACE = booleanPreferencesKey("deinterlace_enabled")
        val AUDIO_DECODER = stringPreferencesKey("audio_decoder_mode")
        val PREFER_MULTICH = booleanPreferencesKey("prefer_multichannel_audio")
        val AUDIO_PASSTHROUGH = booleanPreferencesKey("audio_passthrough")
        val VOL_BOOST = intPreferencesKey("volume_boost_percent")
        val NORMALIZE_VOL = booleanPreferencesKey("normalize_volume")
        val NIGHT_AUDIO = booleanPreferencesKey("night_audio_mode")
        val AUDIO_DELAY = intPreferencesKey("audio_delay_ms")
        val PREF_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")
        val PREF_SUB_LANG = stringPreferencesKey("preferred_subtitle_lang")
        val SUB_SIZE = intPreferencesKey("subtitle_size_percent")
        val SUB_COLOR = stringPreferencesKey("subtitle_color")
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN = stringPreferencesKey("parental_pin")
        val LAST_PLAYED_STREAM_ID = longPreferencesKey("last_played_stream_id")
        val LAST_PLAYED_TITLE = stringPreferencesKey("last_played_title")
        val LAST_PLAYED_URL = stringPreferencesKey("last_played_url")
        val LAST_PLAYED_IS_LIVE = booleanPreferencesKey("last_played_is_live")
        val LAST_PLAYED_UA = stringPreferencesKey("last_played_ua")
        val LAST_PLAYED_REF = stringPreferencesKey("last_played_ref")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            language = enumOr(p[Keys.LANGUAGE], AppLanguage.TR),
            aspectRatio = enumOr(p[Keys.ASPECT_RATIO], AspectRatioMode.FIT),
            accentTheme = enumOr(p[Keys.ACCENT_THEME], AccentTheme.BLUE_DEFAULT),
            userAgentProfile = enumOr(p[Keys.USER_AGENT_PROFILE], UserAgentProfile.AUTO),
            customUserAgent = p[Keys.CUSTOM_USER_AGENT].orEmpty(),
            activePlaylistId = p[Keys.ACTIVE_PLAYLIST_ID] ?: -1L,
            lastLiveStreamId = p[Keys.LAST_LIVE_STREAM_ID] ?: -1L,
            liveViewMode = enumOr(p[Keys.LIVE_VIEW_MODE], ContentViewMode.LIST),
            vodViewMode = enumOr(p[Keys.VOD_VIEW_MODE], ContentViewMode.GRID_3),
            seriesViewMode = enumOr(p[Keys.SERIES_VIEW_MODE], ContentViewMode.GRID_3),
            categoriesCompact = p[Keys.CATEGORIES_COMPACT] ?: false,
            liveSortMode = p[Keys.LIVE_SORT_MODE]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (p[Keys.LIVE_SORT_ALPHA] == true) SortMode.AZ else SortMode.DEFAULT,
            vodSortMode = p[Keys.VOD_SORT_MODE]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (p[Keys.VOD_SORT_ALPHA] == false) SortMode.DEFAULT else SortMode.AZ,
            seriesSortMode = p[Keys.SERIES_SORT_MODE]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: if (p[Keys.SERIES_SORT_ALPHA] == false) SortMode.DEFAULT else SortMode.AZ,
            categoryConfigsJson = p[Keys.CATEGORY_CONFIGS_JSON].orEmpty(),
            clockFormat = enumOr(p[Keys.CLOCK_FORMAT], ClockFormatMode.HOUR_24),
            startupScreen = enumOr(p[Keys.STARTUP_SCREEN], StartupScreenMode.LIVE),
            askAccountOnStart = p[Keys.ASK_ACCOUNT] ?: false,
            weatherCityId = p[Keys.WEATHER_CITY] ?: "istanbul",
            uiScalePercent = p[Keys.UI_SCALE] ?: 100,
            fontScalePercent = p[Keys.FONT_SCALE] ?: 100,
            showChannelNumbers = p[Keys.SHOW_CHANNEL_NUMBERS] ?: true,
            showStreamInfoBadge = p[Keys.SHOW_STREAM_INFO] ?: true,
            autoRefreshInterval = enumOr(p[Keys.AUTO_REFRESH], AutoRefreshInterval.H12),
            epgOffsetHours = p[Keys.EPG_OFFSET] ?: 0,
            epgRetention = enumOr(p[Keys.EPG_RETENTION], EpgRetentionDays.D7),
            backupStreamEnabled = p[Keys.BACKUP_STREAM] ?: true,
            liveRewindMinutes = p[Keys.LIVE_REWIND_MIN] ?: 60,
            reconnectDelaySeconds = p[Keys.RECONNECT_DELAY] ?: 15,
            reconnectRetries = p[Keys.RECONNECT_RETRIES] ?: 6,
            liveBufferPreset = enumOr(p[Keys.LIVE_BUFFER], BufferPreset.MEDIUM),
            invertChannelKeys = p[Keys.INVERT_CH_KEYS] ?: false,
            autoNextEpisode = p[Keys.AUTO_NEXT_EP] ?: true,
            resumeBehavior = enumOr(p[Keys.RESUME_BEHAVIOR], ResumeBehavior.CONTINUE),
            seekStepSeconds = p[Keys.SEEK_STEP] ?: 15,
            vodBufferPreset = enumOr(p[Keys.VOD_BUFFER], BufferPreset.MEDIUM),
            useExternalPlayer = p[Keys.USE_EXTERNAL_PLAYER] ?: false,
            swipeGesturesEnabled = p[Keys.SWIPE_GESTURES] ?: true,
            swipeSensitivityPercent = p[Keys.SWIPE_SENSITIVITY] ?: 100,
            autoPipOnLeave = p[Keys.AUTO_PIP] ?: false,
            allowCellularData = p[Keys.ALLOW_CELLULAR] ?: true,
            cellularMaxQuality = enumOr(p[Keys.CELLULAR_MAX_Q], VideoQualityLimit.SD_576),
            maxVideoQuality = enumOr(p[Keys.MAX_VIDEO_Q], VideoQualityLimit.AUTO),
            videoDecoderMode = enumOr(p[Keys.VIDEO_DECODER], DecoderMode.HARDWARE),
            deinterlaceEnabled = p[Keys.DEINTERLACE] ?: false,
            audioDecoderMode = enumOr(p[Keys.AUDIO_DECODER], DecoderMode.SOFTWARE),
            preferMultichannelAudio = p[Keys.PREFER_MULTICH] ?: true,
            audioPassthrough = p[Keys.AUDIO_PASSTHROUGH] ?: false,
            volumeBoostPercent = p[Keys.VOL_BOOST] ?: 100,
            normalizeVolume = p[Keys.NORMALIZE_VOL] ?: false,
            nightAudioMode = p[Keys.NIGHT_AUDIO] ?: false,
            audioDelayMs = p[Keys.AUDIO_DELAY] ?: 0,
            preferredAudioLang = p[Keys.PREF_AUDIO_LANG] ?: "tr",
            preferredSubtitleLang = p[Keys.PREF_SUB_LANG] ?: "tr",
            subtitleSizePercent = p[Keys.SUB_SIZE] ?: 100,
            subtitleColor = enumOr(p[Keys.SUB_COLOR], SubtitleColorOption.WHITE),
            parentalEnabled = p[Keys.PARENTAL_ENABLED] ?: false,
            parentalPin = p[Keys.PARENTAL_PIN].orEmpty(),
            lastPlayedStreamId = p[Keys.LAST_PLAYED_STREAM_ID] ?: -1L,
            lastPlayedTitle = p[Keys.LAST_PLAYED_TITLE].orEmpty(),
            lastPlayedUrl = p[Keys.LAST_PLAYED_URL].orEmpty(),
            lastPlayedIsLive = p[Keys.LAST_PLAYED_IS_LIVE] ?: true,
            lastPlayedUserAgent = p[Keys.LAST_PLAYED_UA].orEmpty(),
            lastPlayedReferrer = p[Keys.LAST_PLAYED_REF].orEmpty()
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String?, fallback: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    suspend fun setLanguage(language: AppLanguage) { context.dataStore.edit { it[Keys.LANGUAGE] = language.name } }
    suspend fun setAspectRatio(mode: AspectRatioMode) { context.dataStore.edit { it[Keys.ASPECT_RATIO] = mode.name } }
    suspend fun setAccentTheme(theme: AccentTheme) { context.dataStore.edit { it[Keys.ACCENT_THEME] = theme.name } }
    suspend fun setUserAgentProfile(profile: UserAgentProfile, customValue: String = "") {
        context.dataStore.edit {
            it[Keys.USER_AGENT_PROFILE] = profile.name
            if (profile == UserAgentProfile.CUSTOM) it[Keys.CUSTOM_USER_AGENT] = customValue.trim()
        }
    }
    suspend fun setActivePlaylistId(id: Long) { context.dataStore.edit { it[Keys.ACTIVE_PLAYLIST_ID] = id } }
    suspend fun setLastLiveStreamId(id: Long) { context.dataStore.edit { it[Keys.LAST_LIVE_STREAM_ID] = id } }
    suspend fun saveLastPlayedStream(
        streamId: Long,
        title: String,
        url: String,
        isLive: Boolean,
        userAgent: String,
        referrer: String
    ) {
        if (url.isBlank()) return
        context.dataStore.edit {
            it[Keys.LAST_PLAYED_STREAM_ID] = streamId
            it[Keys.LAST_PLAYED_TITLE] = title
            it[Keys.LAST_PLAYED_URL] = url
            it[Keys.LAST_PLAYED_IS_LIVE] = isLive
            it[Keys.LAST_PLAYED_UA] = userAgent
            it[Keys.LAST_PLAYED_REF] = referrer
        }
    }
    suspend fun clearLastPlayedStream() {
        context.dataStore.edit {
            it.remove(Keys.LAST_PLAYED_STREAM_ID)
            it.remove(Keys.LAST_PLAYED_TITLE)
            it.remove(Keys.LAST_PLAYED_URL)
            it.remove(Keys.LAST_PLAYED_IS_LIVE)
            it.remove(Keys.LAST_PLAYED_UA)
            it.remove(Keys.LAST_PLAYED_REF)
        }
    }
    suspend fun setViewMode(type: StreamType, mode: ContentViewMode) {
        val key = when (type) {
            StreamType.LIVE -> Keys.LIVE_VIEW_MODE
            StreamType.VOD -> Keys.VOD_VIEW_MODE
            StreamType.SERIES -> Keys.SERIES_VIEW_MODE
        }
        context.dataStore.edit { it[key] = mode.name }
    }
    suspend fun setCategoriesCompact(compact: Boolean) { context.dataStore.edit { it[Keys.CATEGORIES_COMPACT] = compact } }
    suspend fun setSortMode(type: StreamType, mode: SortMode) {
        val key = when (type) {
            StreamType.LIVE -> Keys.LIVE_SORT_MODE
            StreamType.VOD -> Keys.VOD_SORT_MODE
            StreamType.SERIES -> Keys.SERIES_SORT_MODE
        }
        context.dataStore.edit { it[key] = mode.name }
    }

    suspend fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { prefs ->
            val current = UserPreferences(
                language = enumOr(prefs[Keys.LANGUAGE], AppLanguage.TR),
                aspectRatio = enumOr(prefs[Keys.ASPECT_RATIO], AspectRatioMode.FIT),
                accentTheme = enumOr(prefs[Keys.ACCENT_THEME], AccentTheme.BLUE_DEFAULT),
                clockFormat = enumOr(prefs[Keys.CLOCK_FORMAT], ClockFormatMode.HOUR_24),
                startupScreen = enumOr(prefs[Keys.STARTUP_SCREEN], StartupScreenMode.LIVE),
                askAccountOnStart = prefs[Keys.ASK_ACCOUNT] ?: false,
                weatherCityId = prefs[Keys.WEATHER_CITY] ?: "istanbul",
                uiScalePercent = prefs[Keys.UI_SCALE] ?: 100,
                fontScalePercent = prefs[Keys.FONT_SCALE] ?: 100,
                showChannelNumbers = prefs[Keys.SHOW_CHANNEL_NUMBERS] ?: true,
                showStreamInfoBadge = prefs[Keys.SHOW_STREAM_INFO] ?: true,
                autoRefreshInterval = enumOr(prefs[Keys.AUTO_REFRESH], AutoRefreshInterval.H12),
                epgOffsetHours = prefs[Keys.EPG_OFFSET] ?: 0,
                epgRetention = enumOr(prefs[Keys.EPG_RETENTION], EpgRetentionDays.D7),
                backupStreamEnabled = prefs[Keys.BACKUP_STREAM] ?: true,
                liveRewindMinutes = prefs[Keys.LIVE_REWIND_MIN] ?: 60,
                reconnectDelaySeconds = prefs[Keys.RECONNECT_DELAY] ?: 15,
                reconnectRetries = prefs[Keys.RECONNECT_RETRIES] ?: 6,
                liveBufferPreset = enumOr(prefs[Keys.LIVE_BUFFER], BufferPreset.MEDIUM),
                invertChannelKeys = prefs[Keys.INVERT_CH_KEYS] ?: false,
                autoNextEpisode = prefs[Keys.AUTO_NEXT_EP] ?: true,
                resumeBehavior = enumOr(prefs[Keys.RESUME_BEHAVIOR], ResumeBehavior.CONTINUE),
                seekStepSeconds = prefs[Keys.SEEK_STEP] ?: 15,
                vodBufferPreset = enumOr(prefs[Keys.VOD_BUFFER], BufferPreset.MEDIUM),
                useExternalPlayer = prefs[Keys.USE_EXTERNAL_PLAYER] ?: false,
                swipeGesturesEnabled = prefs[Keys.SWIPE_GESTURES] ?: true,
                swipeSensitivityPercent = prefs[Keys.SWIPE_SENSITIVITY] ?: 100,
                autoPipOnLeave = prefs[Keys.AUTO_PIP] ?: false,
                allowCellularData = prefs[Keys.ALLOW_CELLULAR] ?: true,
                cellularMaxQuality = enumOr(prefs[Keys.CELLULAR_MAX_Q], VideoQualityLimit.SD_576),
                maxVideoQuality = enumOr(prefs[Keys.MAX_VIDEO_Q], VideoQualityLimit.AUTO),
                videoDecoderMode = enumOr(prefs[Keys.VIDEO_DECODER], DecoderMode.HARDWARE),
                deinterlaceEnabled = prefs[Keys.DEINTERLACE] ?: false,
                audioDecoderMode = enumOr(prefs[Keys.AUDIO_DECODER], DecoderMode.SOFTWARE),
                preferMultichannelAudio = prefs[Keys.PREFER_MULTICH] ?: true,
                audioPassthrough = prefs[Keys.AUDIO_PASSTHROUGH] ?: false,
                volumeBoostPercent = prefs[Keys.VOL_BOOST] ?: 100,
                normalizeVolume = prefs[Keys.NORMALIZE_VOL] ?: false,
                nightAudioMode = prefs[Keys.NIGHT_AUDIO] ?: false,
                audioDelayMs = prefs[Keys.AUDIO_DELAY] ?: 0,
                preferredAudioLang = prefs[Keys.PREF_AUDIO_LANG] ?: "tr",
                preferredSubtitleLang = prefs[Keys.PREF_SUB_LANG] ?: "tr",
                subtitleSizePercent = prefs[Keys.SUB_SIZE] ?: 100,
                subtitleColor = enumOr(prefs[Keys.SUB_COLOR], SubtitleColorOption.WHITE),
                parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
                parentalPin = prefs[Keys.PARENTAL_PIN].orEmpty()
            )
            val next = transform(current)
            prefs[Keys.CLOCK_FORMAT] = next.clockFormat.name
            prefs[Keys.STARTUP_SCREEN] = next.startupScreen.name
            prefs[Keys.ASK_ACCOUNT] = next.askAccountOnStart
            prefs[Keys.WEATHER_CITY] = next.weatherCityId
            prefs[Keys.UI_SCALE] = next.uiScalePercent
            prefs[Keys.FONT_SCALE] = next.fontScalePercent
            prefs[Keys.SHOW_CHANNEL_NUMBERS] = next.showChannelNumbers
            prefs[Keys.SHOW_STREAM_INFO] = next.showStreamInfoBadge
            prefs[Keys.AUTO_REFRESH] = next.autoRefreshInterval.name
            prefs[Keys.EPG_OFFSET] = next.epgOffsetHours
            prefs[Keys.EPG_RETENTION] = next.epgRetention.name
            prefs[Keys.BACKUP_STREAM] = next.backupStreamEnabled
            prefs[Keys.LIVE_REWIND_MIN] = next.liveRewindMinutes
            prefs[Keys.RECONNECT_DELAY] = next.reconnectDelaySeconds
            prefs[Keys.RECONNECT_RETRIES] = next.reconnectRetries
            prefs[Keys.LIVE_BUFFER] = next.liveBufferPreset.name
            prefs[Keys.INVERT_CH_KEYS] = next.invertChannelKeys
            prefs[Keys.AUTO_NEXT_EP] = next.autoNextEpisode
            prefs[Keys.RESUME_BEHAVIOR] = next.resumeBehavior.name
            prefs[Keys.SEEK_STEP] = next.seekStepSeconds
            prefs[Keys.VOD_BUFFER] = next.vodBufferPreset.name
            prefs[Keys.USE_EXTERNAL_PLAYER] = next.useExternalPlayer
            prefs[Keys.SWIPE_GESTURES] = next.swipeGesturesEnabled
            prefs[Keys.SWIPE_SENSITIVITY] = next.swipeSensitivityPercent
            prefs[Keys.AUTO_PIP] = next.autoPipOnLeave
            prefs[Keys.ALLOW_CELLULAR] = next.allowCellularData
            prefs[Keys.CELLULAR_MAX_Q] = next.cellularMaxQuality.name
            prefs[Keys.MAX_VIDEO_Q] = next.maxVideoQuality.name
            prefs[Keys.VIDEO_DECODER] = next.videoDecoderMode.name
            prefs[Keys.DEINTERLACE] = next.deinterlaceEnabled
            prefs[Keys.AUDIO_DECODER] = next.audioDecoderMode.name
            prefs[Keys.PREFER_MULTICH] = next.preferMultichannelAudio
            prefs[Keys.AUDIO_PASSTHROUGH] = next.audioPassthrough
            prefs[Keys.VOL_BOOST] = next.volumeBoostPercent
            prefs[Keys.NORMALIZE_VOL] = next.normalizeVolume
            prefs[Keys.NIGHT_AUDIO] = next.nightAudioMode
            prefs[Keys.AUDIO_DELAY] = next.audioDelayMs
            prefs[Keys.PREF_AUDIO_LANG] = next.preferredAudioLang
            prefs[Keys.PREF_SUB_LANG] = next.preferredSubtitleLang
            prefs[Keys.SUB_SIZE] = next.subtitleSizePercent
            prefs[Keys.SUB_COLOR] = next.subtitleColor.name
            prefs[Keys.PARENTAL_ENABLED] = next.parentalEnabled
            prefs[Keys.PARENTAL_PIN] = next.parentalPin
        }
    }

    suspend fun resetSettingsKeepingAccount() {
        updatePrefs { cur ->
            UserPreferences(
                language = cur.language,
                parentalEnabled = cur.parentalEnabled,
                parentalPin = cur.parentalPin,
                weatherCityId = cur.weatherCityId
            )
        }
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
