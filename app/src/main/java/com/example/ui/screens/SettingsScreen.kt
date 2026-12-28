package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.SwipeVertical
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccentTheme
import com.example.data.local.AppLanguage
import com.example.data.local.AspectRatioMode
import com.example.data.local.AutoRefreshInterval
import com.example.data.local.BufferPreset
import com.example.data.local.ClockFormatMode
import com.example.data.local.DecoderMode
import com.example.data.local.EpgRetentionDays
import com.example.data.local.ErrorLogEntry
import com.example.data.local.PanelDetails
import com.example.data.local.PlaylistEntity
import com.example.data.local.ResumeBehavior
import com.example.data.local.StartupScreenMode
import com.example.data.local.UserAgentProfile
import com.example.data.local.UserPreferences
import com.example.data.local.VideoQualityLimit
import com.example.data.remote.TURKISH_WEATHER_CITIES
import com.example.ui.components.TrioRemoteBlue
import com.example.ui.components.TrioRemoteBlueBg
import com.example.ui.components.tvClickable
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class ActiveSettingsDialog {
    LANGUAGE,
    ASPECT_RATIO,
    PANEL_INFO,
    THEME,
    USER_AGENT,
    CLOCK_FORMAT,
    WEATHER_CITY,
    STARTUP_SCREEN,
    AUTO_REFRESH,
    EPG_OFFSET,
    EPG_RETENTION,
    UI_SCALE,
    FONT_SCALE,
    LIVE_REWIND,
    RECONNECT_DELAY,
    RECONNECT_RETRIES,
    LIVE_BUFFER,
    RESUME_BEHAVIOR,
    SEEK_STEP,
    VOD_BUFFER,
    SWIPE_SENSITIVITY,
    CELLULAR_QUALITY,
    MAX_QUALITY,
    VIDEO_DECODER,
    AUDIO_DECODER,
    VOLUME_BOOST,
    AUDIO_DELAY,
    AUDIO_SUBTITLE,
    PARENTAL,
    ERROR_LOG,
    RESET_CONFIRM
}

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    activePlaylist: PlaylistEntity?,
    cacheSizeLabel: String,
    panelDetails: PanelDetails?,
    panelLoading: Boolean,
    errorLogs: List<ErrorLogEntry>,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onSelectTheme: (AccentTheme) -> Unit,
    onSelectUserAgent: (UserAgentProfile, String) -> Unit,
    onUpdatePrefs: ((UserPreferences) -> UserPreferences) -> Unit,
    onSaveParentalPin: (Boolean, String) -> Unit,
    onResetSettings: () -> Unit,
    onClearErrorLogs: () -> Unit,
    onRefreshActivePlaylist: () -> Unit,
    onOpenPlaylistsLogin: () -> Unit,
    onOpenCategoryHide: () -> Unit,
    onOpenQrTransfer: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenSuperLig: () -> Unit,
    onClearCache: () -> Unit,
    onRefreshPanelInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var activeDialog by remember { mutableStateOf<ActiveSettingsDialog?>(null) }

    val themeName = if (preferences.language == AppLanguage.TR) preferences.accentTheme.labelTr else preferences.accentTheme.labelEn
    val uaLabel = if (preferences.language == AppLanguage.TR) preferences.userAgentProfile.labelTr else preferences.userAgentProfile.labelEn
    val aspectLabel = if (preferences.language == AppLanguage.TR) preferences.aspectRatio.labelTr else preferences.aspectRatio.labelEn
    val cityLabel = remember(preferences.weatherCityId) {
        if (preferences.weatherCityId.isBlank()) "Kapalı"
        else TURKISH_WEATHER_CITIES.firstOrNull { it.id == preferences.weatherCityId }?.name ?: "İstanbul"
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Active Account Summary Card
            ActiveAccountCard(playlist = activePlaylist, onClick = onOpenPlaylistsLogin)

            // Quick Access 2x2 Grid (preserving requested features)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickBlueTile(Icons.Outlined.Radio, strings.radioTitle, strings.radioSub, "settings_radio_card", onOpenRadio, Modifier.weight(1f))
                QuickBlueTile(Icons.Outlined.EmojiEvents, strings.superLigTitle, strings.superLigSub, "settings_superlig_card", onOpenSuperLig, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickBlueTile(Icons.Outlined.QrCode2, strings.qrTransferTitle, "Telefondan TV'ye gönder", "settings_qr_transfer_card", onOpenQrTransfer, Modifier.weight(1f))
                QuickBlueTile(Icons.Outlined.Tune, strings.userAgentTitle, uaLabel, "settings_user_agent_card", { activeDialog = ActiveSettingsDialog.USER_AGENT }, Modifier.weight(1f))
            }

            // 1. Hesap ve listeler
            SettingsSectionGroup(title = "Hesap ve listeler", icon = Icons.Outlined.PlaylistPlay) {
                SettingsActionRow(
                    icon = Icons.Outlined.PlaylistPlay,
                    title = "Listelerim (Giriş)",
                    subtitle = "M3U, Xtream ve Stalker hesaplarını yönet",
                    valueLabel = activePlaylist?.name ?: "Ekle",
                    testTag = "settings_playlists_card",
                    onClick = onOpenPlaylistsLogin
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Dns,
                    title = strings.panelInfoTitle,
                    subtitle = "Sunucu, bitiş tarihi ve canlı panel verileri",
                    testTag = "settings_panel_card",
                    onClick = {
                        onRefreshPanelInfo()
                        activeDialog = ActiveSettingsDialog.PANEL_INFO
                    }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Refresh,
                    title = "Listeyi yenile",
                    subtitle = "Aktif listenin kanallarını ve kategorilerini güncelle",
                    onClick = onRefreshActivePlaylist
                )
                SettingsActionRow(
                    icon = Icons.Outlined.CloudSync,
                    title = "Otomatik güncelleme",
                    subtitle = "Açılışta eski kalan listeleri otomatik tazeler",
                    valueLabel = preferences.autoRefreshInterval.labelTr,
                    showDivider = false,
                    onClick = { activeDialog = ActiveSettingsDialog.AUTO_REFRESH }
                )
            }

            // 2. Yayın akışı (EPG)
            SettingsSectionGroup(title = "Yayın akışı (EPG)", icon = Icons.Outlined.Schedule) {
                SettingsActionRow(
                    icon = Icons.Outlined.Schedule,
                    title = "EPG saat düzeltmesi",
                    subtitle = "Program saatleri kaymışsa buradan ayarlayın",
                    valueLabel = if (preferences.epgOffsetHours >= 0) "+${preferences.epgOffsetHours} sa" else "${preferences.epgOffsetHours} sa",
                    onClick = { activeDialog = ActiveSettingsDialog.EPG_OFFSET }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.History,
                    title = "Saklanan yayın akışı",
                    subtitle = "Eski EPG kayıtlarının saklanma süresi",
                    valueLabel = preferences.epgRetention.labelTr,
                    showDivider = false,
                    onClick = { activeDialog = ActiveSettingsDialog.EPG_RETENTION }
                )
            }

            // 3. Genel
            SettingsSectionGroup(title = "Genel", icon = Icons.Outlined.Home) {
                SettingsActionRow(
                    icon = Icons.Outlined.Language,
                    title = strings.languageTitle,
                    subtitle = "${AppLanguage.entries.size} dil desteği",
                    valueLabel = preferences.language.displayName,
                    testTag = "settings_language_card",
                    onClick = { activeDialog = ActiveSettingsDialog.LANGUAGE }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Saat biçimi",
                    valueLabel = preferences.clockFormat.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.CLOCK_FORMAT }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.WbSunny,
                    title = "Hava durumu",
                    subtitle = "Üst çubukta canlı sıcaklık (Open-Meteo)",
                    valueLabel = cityLabel,
                    onClick = { activeDialog = ActiveSettingsDialog.WEATHER_CITY }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Home,
                    title = "Açılış ekranı",
                    valueLabel = preferences.startupScreen.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.STARTUP_SCREEN }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.PlaylistPlay,
                    title = "Açılışta hesabı sor",
                    subtitle = "Uygulama açılınca liste seçim ekranını açar",
                    checked = preferences.askAccountOnStart,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(askAccountOnStart = checked) } }
                )
            }

            // 4. Görünüm
            SettingsSectionGroup(title = "Görünüm", icon = Icons.Outlined.Palette) {
                SettingsActionRow(
                    icon = Icons.Outlined.Palette,
                    title = strings.colorThemeTitle,
                    subtitle = "${AccentTheme.entries.size} çift tonlu tema",
                    valueLabel = themeName,
                    testTag = "settings_theme_card",
                    onClick = { activeDialog = ActiveSettingsDialog.THEME }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Tv,
                    title = "Arayüz boyutu",
                    subtitle = "Telefon, tablet ve TV için ölçek",
                    valueLabel = "%${preferences.uiScalePercent}",
                    onClick = { activeDialog = ActiveSettingsDialog.UI_SCALE }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.FormatSize,
                    title = "Yazı boyutu",
                    valueLabel = "%${preferences.fontScalePercent}",
                    onClick = { activeDialog = ActiveSettingsDialog.FONT_SCALE }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.FormatListNumbered,
                    title = "Kanal numaraları",
                    checked = preferences.showChannelNumbers,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(showChannelNumbers = checked) } }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.Info,
                    title = "Yayın bilgisi rozeti",
                    subtitle = "Oynatıcıda çözünürlük, FPS ve ses rozetleri",
                    checked = preferences.showStreamInfoBadge,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(showStreamInfoBadge = checked) } }
                )
            }

            // 5. Canlı TV
            SettingsSectionGroup(title = "Canlı TV", icon = Icons.Outlined.LiveTv) {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Cached,
                    title = "Yedek yayına geç",
                    subtitle = "Yayın açılmazsa .m3u8 / .ts alternatifini dener",
                    checked = preferences.backupStreamEnabled,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(backupStreamEnabled = checked) } }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Replay,
                    title = "Canlıda geri sarma",
                    valueLabel = "${preferences.liveRewindMinutes} dk",
                    onClick = { activeDialog = ActiveSettingsDialog.LIVE_REWIND }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Sync,
                    title = "Takılınca yeniden bağlan",
                    valueLabel = "${preferences.reconnectDelaySeconds} sn",
                    onClick = { activeDialog = ActiveSettingsDialog.RECONNECT_DELAY }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.RestartAlt,
                    title = "Yeniden bağlanma denemesi",
                    valueLabel = "${preferences.reconnectRetries} kez",
                    onClick = { activeDialog = ActiveSettingsDialog.RECONNECT_RETRIES }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Speed,
                    title = "Canlı tampon boyutu",
                    valueLabel = preferences.liveBufferPreset.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.LIVE_BUFFER }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.SwapVert,
                    title = "Yukarı/Aşağı tuşunu ters çevir",
                    subtitle = "TV / Fire Stick kumandası kanal geçiş yönü",
                    checked = preferences.invertChannelKeys,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(invertChannelKeys = checked) } }
                )
            }

            // 6. Oynatma
            SettingsSectionGroup(title = "Oynatma", icon = Icons.Outlined.PlayCircle) {
                SettingsSwitchRow(
                    icon = Icons.Outlined.SkipNext,
                    title = "Sonraki bölüme geç",
                    subtitle = "Dizi bölümü bitince sıradakini başlatır",
                    checked = preferences.autoNextEpisode,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(autoNextEpisode = checked) } }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.History,
                    title = "Yarım kalan bölüm",
                    valueLabel = preferences.resumeBehavior.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.RESUME_BEHAVIOR }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.FastForward,
                    title = "İleri/geri sarma adımı",
                    valueLabel = "${preferences.seekStepSeconds} sn",
                    onClick = { activeDialog = ActiveSettingsDialog.SEEK_STEP }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Speed,
                    title = "Film/dizi tamponu",
                    valueLabel = preferences.vodBufferPreset.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.VOD_BUFFER }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.OpenInNew,
                    title = "Harici oynatıcı kullan",
                    subtitle = "Yayınları cihazdaki başka oynatıcıda (VLC vb.) açar",
                    checked = preferences.useExternalPlayer,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(useExternalPlayer = checked) } }
                )
            }

            // 7. Telefon
            SettingsSectionGroup(title = "Telefon", icon = Icons.Outlined.Smartphone) {
                SettingsSwitchRow(
                    icon = Icons.Outlined.SwipeVertical,
                    title = "Kaydırarak parlaklık / ses",
                    checked = preferences.swipeGesturesEnabled,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(swipeGesturesEnabled = checked) } }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Tune,
                    title = "Kaydırma hassasiyeti",
                    valueLabel = "%${preferences.swipeSensitivityPercent}",
                    onClick = { activeDialog = ActiveSettingsDialog.SWIPE_SENSITIVITY }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    title = "Küçük pencerede devam et (PiP)",
                    subtitle = "Uygulamadan çıkınca oynatıcı küçük pencerede kalır",
                    checked = preferences.autoPipOnLeave,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(autoPipOnLeave = checked) } }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.SignalCellularAlt,
                    title = "Mobil veriyle oynat",
                    subtitle = "Kapalıyken sadece Wi-Fi / Ethernet ile oynatır",
                    checked = preferences.allowCellularData,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(allowCellularData = checked) } }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.DataUsage,
                    title = "Mobil veride en yüksek kalite",
                    valueLabel = preferences.cellularMaxQuality.labelTr,
                    showDivider = false,
                    onClick = { activeDialog = ActiveSettingsDialog.CELLULAR_QUALITY }
                )
            }

            // 8. Görüntü ve akıcılık
            SettingsSectionGroup(title = "Görüntü ve akıcılık", icon = Icons.Outlined.HighQuality) {
                SettingsActionRow(
                    icon = Icons.Outlined.AspectRatio,
                    title = strings.screenSizeTitle,
                    valueLabel = aspectLabel,
                    testTag = "settings_aspect_card",
                    onClick = { activeDialog = ActiveSettingsDialog.ASPECT_RATIO }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.HighQuality,
                    title = "En yüksek kalite",
                    valueLabel = preferences.maxVideoQuality.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.MAX_QUALITY }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Memory,
                    title = "Görüntü çözücü",
                    valueLabel = preferences.videoDecoderMode.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.VIDEO_DECODER }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Titreme giderme",
                    subtitle = "Eski yayınlarda tarama çizgilerini yumuşatır",
                    checked = preferences.deinterlaceEnabled,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(deinterlaceEnabled = checked) } }
                )
            }

            // 9. Ses, altyazı ve çözme
            SettingsSectionGroup(title = "Ses, altyazı ve çözme", icon = Icons.Outlined.VolumeUp) {
                SettingsActionRow(
                    icon = Icons.Outlined.ClosedCaption,
                    title = "Altyazı ve ses dili",
                    subtitle = "Dil, boyut ve renk tercihi",
                    valueLabel = "${preferences.preferredAudioLang.uppercase()} / ${preferences.preferredSubtitleLang.uppercase()}",
                    onClick = { activeDialog = ActiveSettingsDialog.AUDIO_SUBTITLE }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.VolumeUp,
                    title = "Ses yükseltme",
                    subtitle = "Kısık yayınlarda sesi %200'e kadar artırır",
                    valueLabel = "%${preferences.volumeBoostPercent}",
                    onClick = { activeDialog = ActiveSettingsDialog.VOLUME_BOOST }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.GraphicEq,
                    title = "Sesi dengele",
                    subtitle = "Kanallar arası ses farkını azaltır",
                    checked = preferences.normalizeVolume,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(normalizeVolume = checked) } }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.Nightlight,
                    title = "Gece modu",
                    subtitle = "Patlayan sesleri yumuşatır",
                    checked = preferences.nightAudioMode,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(nightAudioMode = checked) } }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Ses eşitleme (gecikme)",
                    valueLabel = "${preferences.audioDelayMs} ms",
                    onClick = { activeDialog = ActiveSettingsDialog.AUDIO_DELAY }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Memory,
                    title = "Ses çözücü",
                    valueLabel = preferences.audioDecoderMode.labelTr,
                    onClick = { activeDialog = ActiveSettingsDialog.AUDIO_DECODER }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.SurroundSound,
                    title = "Önce çok kanallı sesi seç",
                    subtitle = "5.1 / 7.1 varsa stereo yerine onu açar",
                    checked = preferences.preferMultichannelAudio,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(preferMultichannelAudio = checked) } }
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.OpenInNew,
                    title = "Sesi olduğu gibi aktar",
                    subtitle = "AC3 ve DTS sesi TV/ses sistemine doğrudan iletir",
                    checked = preferences.audioPassthrough,
                    showDivider = false,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(audioPassthrough = checked) } }
                )
            }

            // 10. Kategoriler ve kilit
            SettingsSectionGroup(title = "Kategoriler ve kilit", icon = Icons.Outlined.VisibilityOff) {
                SettingsActionRow(
                    icon = Icons.Outlined.LiveTv,
                    title = "Canlı TV kategorileri",
                    subtitle = "Gizle, sırala veya yeniden adlandır",
                    valueLabel = "Yönet",
                    testTag = "settings_hide_categories_card",
                    onClick = onOpenCategoryHide
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Movie,
                    title = "Film & dizi kategorileri",
                    subtitle = "İzlemediğiniz kategorileri listeden kaldırın",
                    valueLabel = "Yönet",
                    onClick = onOpenCategoryHide
                )
                SettingsActionRow(
                    icon = Icons.Outlined.Lock,
                    title = "Ebeveyn Kontrolü",
                    subtitle = "Yetişkin kategorilerini PIN ile kilitler",
                    valueLabel = if (preferences.parentalEnabled) "Açık" else "Kapalı",
                    showDivider = false,
                    testTag = "settings_parental_row",
                    onClick = { activeDialog = ActiveSettingsDialog.PARENTAL }
                )
            }

            // 11. Bakım
            SettingsSectionGroup(title = "Bakım", icon = Icons.Outlined.CleaningServices) {
                SettingsActionRow(
                    icon = Icons.Outlined.BugReport,
                    title = "Sorun kaydı",
                    subtitle = "Son hataları gösterir. Yalnızca cihazınızda durur.",
                    valueLabel = if (errorLogs.isEmpty()) "Yok" else "${errorLogs.size} kayıt",
                    testTag = "settings_error_log_row",
                    onClick = { activeDialog = ActiveSettingsDialog.ERROR_LOG }
                )
                SettingsActionRow(
                    icon = Icons.Outlined.CleaningServices,
                    title = strings.clearCacheTitle,
                    subtitle = "Saklanan afiş ve logoları siler, yer açar",
                    valueLabel = cacheSizeLabel,
                    testTag = "settings_clear_cache_card",
                    onClick = onClearCache
                )
                SettingsActionRow(
                    icon = Icons.Outlined.SettingsBackupRestore,
                    title = "Ayarları sıfırla",
                    subtitle = "Listeleriniz, PIN ve dil korunur",
                    showDivider = false,
                    testTag = "settings_reset_row",
                    onClick = { activeDialog = ActiveSettingsDialog.RESET_CONFIRM }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalDivider(color = ObsidianDivider, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.appVersionFooter,
                    color = TextTertiary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // Dialog routing
    when (activeDialog) {
        ActiveSettingsDialog.LANGUAGE -> LanguageSelectionDialog(preferences.language, onSelectLanguage) { activeDialog = null }
        ActiveSettingsDialog.ASPECT_RATIO -> AspectRatioDialog(preferences, onSelectAspectRatio) { activeDialog = null }
        ActiveSettingsDialog.THEME -> AccentThemeSelectionDialog(preferences, onSelectTheme) { activeDialog = null }
        ActiveSettingsDialog.USER_AGENT -> UserAgentProfileDialog(preferences, onSelectUserAgent) { activeDialog = null }
        ActiveSettingsDialog.PANEL_INFO -> FullPanelInfoDialog(panelDetails, panelLoading, onRefreshPanelInfo) { activeDialog = null }
        ActiveSettingsDialog.CLOCK_FORMAT -> SingleChoiceSettingsDialog("Saat Biçimi", ClockFormatMode.entries.map { it to it.labelTr }, preferences.clockFormat, { v -> onUpdatePrefs { it.copy(clockFormat = v) } }) { activeDialog = null }
        ActiveSettingsDialog.WEATHER_CITY -> WeatherCityDialog(preferences.weatherCityId, { id -> onUpdatePrefs { it.copy(weatherCityId = id) } }) { activeDialog = null }
        ActiveSettingsDialog.STARTUP_SCREEN -> SingleChoiceSettingsDialog("Açılış Ekranı", StartupScreenMode.entries.map { it to it.labelTr }, preferences.startupScreen, { v -> onUpdatePrefs { it.copy(startupScreen = v) } }) { activeDialog = null }
        ActiveSettingsDialog.AUTO_REFRESH -> SingleChoiceSettingsDialog("Otomatik Güncelleme", AutoRefreshInterval.entries.map { it to it.labelTr }, preferences.autoRefreshInterval, { v -> onUpdatePrefs { it.copy(autoRefreshInterval = v) } }) { activeDialog = null }
        ActiveSettingsDialog.EPG_OFFSET -> SingleChoiceSettingsDialog("EPG Saat Düzeltmesi", (-12..12).map { it to if (it >= 0) "+$it saat" else "$it saat" }, preferences.epgOffsetHours, { v -> onUpdatePrefs { it.copy(epgOffsetHours = v) } }) { activeDialog = null }
        ActiveSettingsDialog.EPG_RETENTION -> SingleChoiceSettingsDialog("EPG Saklama Süresi", EpgRetentionDays.entries.map { it to it.labelTr }, preferences.epgRetention, { v -> onUpdatePrefs { it.copy(epgRetention = v) } }) { activeDialog = null }
        ActiveSettingsDialog.UI_SCALE -> SingleChoiceSettingsDialog("Arayüz Boyutu", listOf(85, 90, 95, 100, 105, 110, 120).map { it to "%$it" }, preferences.uiScalePercent, { v -> onUpdatePrefs { it.copy(uiScalePercent = v) } }) { activeDialog = null }
        ActiveSettingsDialog.FONT_SCALE -> SingleChoiceSettingsDialog("Yazı Boyutu", listOf(85, 90, 100, 110, 120, 130).map { it to "%$it" }, preferences.fontScalePercent, { v -> onUpdatePrefs { it.copy(fontScalePercent = v) } }) { activeDialog = null }
        ActiveSettingsDialog.LIVE_REWIND -> SingleChoiceSettingsDialog("Canlıda Geri Sarma", listOf(15, 30, 60, 120).map { it to "$it dakika" }, preferences.liveRewindMinutes, { v -> onUpdatePrefs { it.copy(liveRewindMinutes = v) } }) { activeDialog = null }
        ActiveSettingsDialog.RECONNECT_DELAY -> SingleChoiceSettingsDialog("Yeniden Bağlanma Beklemesi", listOf(5, 10, 15, 20, 30).map { it to "$it saniye" }, preferences.reconnectDelaySeconds, { v -> onUpdatePrefs { it.copy(reconnectDelaySeconds = v) } }) { activeDialog = null }
        ActiveSettingsDialog.RECONNECT_RETRIES -> SingleChoiceSettingsDialog("Yeniden Bağlanma Denemesi", listOf(2, 4, 6, 10, 15).map { it to "$it kez" }, preferences.reconnectRetries, { v -> onUpdatePrefs { it.copy(reconnectRetries = v) } }) { activeDialog = null }
        ActiveSettingsDialog.LIVE_BUFFER -> SingleChoiceSettingsDialog("Canlı Tampon Boyutu", BufferPreset.entries.map { it to it.labelTr }, preferences.liveBufferPreset, { v -> onUpdatePrefs { it.copy(liveBufferPreset = v) } }) { activeDialog = null }
        ActiveSettingsDialog.RESUME_BEHAVIOR -> SingleChoiceSettingsDialog("Yarım Kalan Bölüm", ResumeBehavior.entries.map { it to it.labelTr }, preferences.resumeBehavior, { v -> onUpdatePrefs { it.copy(resumeBehavior = v) } }) { activeDialog = null }
        ActiveSettingsDialog.SEEK_STEP -> SingleChoiceSettingsDialog("İleri/Geri Sarma Adımı", listOf(5, 10, 15, 20, 30, 60).map { it to "$it saniye" }, preferences.seekStepSeconds, { v -> onUpdatePrefs { it.copy(seekStepSeconds = v) } }) { activeDialog = null }
        ActiveSettingsDialog.VOD_BUFFER -> SingleChoiceSettingsDialog("Film/Dizi Tamponu", BufferPreset.entries.map { it to it.labelTr }, preferences.vodBufferPreset, { v -> onUpdatePrefs { it.copy(vodBufferPreset = v) } }) { activeDialog = null }
        ActiveSettingsDialog.SWIPE_SENSITIVITY -> SingleChoiceSettingsDialog("Kaydırma Hassasiyeti", listOf(50, 75, 100, 125, 150).map { it to "%$it" }, preferences.swipeSensitivityPercent, { v -> onUpdatePrefs { it.copy(swipeSensitivityPercent = v) } }) { activeDialog = null }
        ActiveSettingsDialog.CELLULAR_QUALITY -> SingleChoiceSettingsDialog("Mobil Veride En Yüksek Kalite", VideoQualityLimit.entries.map { it to it.labelTr }, preferences.cellularMaxQuality, { v -> onUpdatePrefs { it.copy(cellularMaxQuality = v) } }) { activeDialog = null }
        ActiveSettingsDialog.MAX_QUALITY -> SingleChoiceSettingsDialog("En Yüksek Kalite", VideoQualityLimit.entries.map { it to it.labelTr }, preferences.maxVideoQuality, { v -> onUpdatePrefs { it.copy(maxVideoQuality = v) } }) { activeDialog = null }
        ActiveSettingsDialog.VIDEO_DECODER -> SingleChoiceSettingsDialog("Görüntü Çözücü", DecoderMode.entries.map { it to it.labelTr }, preferences.videoDecoderMode, { v -> onUpdatePrefs { it.copy(videoDecoderMode = v) } }) { activeDialog = null }
        ActiveSettingsDialog.AUDIO_DECODER -> SingleChoiceSettingsDialog("Ses Çözücü", DecoderMode.entries.map { it to it.labelTr }, preferences.audioDecoderMode, { v -> onUpdatePrefs { it.copy(audioDecoderMode = v) } }) { activeDialog = null }
        ActiveSettingsDialog.VOLUME_BOOST -> SingleChoiceSettingsDialog("Ses Yükseltme", listOf(100, 125, 150, 175, 200).map { it to "%$it" }, preferences.volumeBoostPercent, { v -> onUpdatePrefs { it.copy(volumeBoostPercent = v) } }) { activeDialog = null }
        ActiveSettingsDialog.AUDIO_DELAY -> SingleChoiceSettingsDialog("Ses Eşitleme (ms)", listOf(-500, -250, -100, 0, 100, 250, 500).map { it to "$it ms" }, preferences.audioDelayMs, { v -> onUpdatePrefs { it.copy(audioDelayMs = v) } }) { activeDialog = null }
        ActiveSettingsDialog.AUDIO_SUBTITLE -> AudioSubtitleSettingsDialog(preferences, onUpdatePrefs) { activeDialog = null }
        ActiveSettingsDialog.PARENTAL -> ParentalControlDialog(preferences.parentalEnabled, preferences.parentalPin.isNotBlank(), onSaveParentalPin) { activeDialog = null }
        ActiveSettingsDialog.ERROR_LOG -> ErrorLogDialog(errorLogs, onClearErrorLogs) { activeDialog = null }
        ActiveSettingsDialog.RESET_CONFIRM -> ConfirmResetSettingsDialog(onResetSettings) { activeDialog = null }
        null -> Unit
    }
}

@Composable
private fun QuickBlueTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .height(118.dp)
            .clip(shape)
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, shape)
            .tvClickable(shape = shape, onClick = onClick)
            .testTag(testTag)
            .padding(13.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(TrioRemoteBlueBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = TrioRemoteBlue, modifier = Modifier.size(20.dp))
        }
        Column {
            Text(text = title, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
