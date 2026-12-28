package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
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
import com.example.data.local.PanelDetails
import com.example.data.local.UserAgentProfile
import com.example.data.local.UserPreferences
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class SettingsDialog {
    LANGUAGE,
    ASPECT_RATIO,
    PANEL_INFO,
    THEME,
    USER_AGENT
}

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    cacheSizeLabel: String,
    panelDetails: PanelDetails?,
    panelLoading: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onSelectTheme: (AccentTheme) -> Unit,
    onSelectUserAgent: (UserAgentProfile, String) -> Unit,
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
    var activeDialog by remember { mutableStateOf<SettingsDialog?>(null) }

    val themeName = if (preferences.language == AppLanguage.TR) {
        preferences.accentTheme.labelTr
    } else {
        preferences.accentTheme.labelEn
    }
    val uaLabel = if (preferences.language == AppLanguage.TR) {
        preferences.userAgentProfile.labelTr
    } else {
        preferences.userAgentProfile.labelEn
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.Language,
                    title = strings.languageTitle,
                    subtitle = "${preferences.language.displayName} · ${AppLanguage.entries.size}",
                    testTag = "settings_language_card",
                    onClick = { activeDialog = SettingsDialog.LANGUAGE },
                    modifier = Modifier.weight(1f)
                )
                SettingsTileCard(
                    icon = Icons.Outlined.AspectRatio,
                    title = strings.screenSizeTitle,
                    subtitle = strings.screenSizeSub,
                    testTag = "settings_aspect_card",
                    onClick = { activeDialog = SettingsDialog.ASPECT_RATIO },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.PlaylistPlay,
                    title = strings.playlistsLoginTitle,
                    subtitle = strings.playlistsLoginSub,
                    testTag = "settings_playlists_card",
                    onClick = onOpenPlaylistsLogin,
                    modifier = Modifier.weight(1f)
                )
                SettingsTileCard(
                    icon = Icons.Outlined.Dns,
                    title = strings.panelInfoTitle,
                    subtitle = strings.panelInfoSub,
                    testTag = "settings_panel_card",
                    onClick = {
                        onRefreshPanelInfo()
                        activeDialog = SettingsDialog.PANEL_INFO
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.Palette,
                    title = strings.colorThemeTitle,
                    subtitle = "$themeName · ${AccentTheme.entries.size}",
                    testTag = "settings_theme_card",
                    onClick = { activeDialog = SettingsDialog.THEME },
                    modifier = Modifier.weight(1f)
                )
                SettingsTileCard(
                    icon = Icons.Outlined.CleaningServices,
                    title = strings.clearCacheTitle,
                    subtitle = strings.clearCacheSub(cacheSizeLabel),
                    testTag = "settings_clear_cache_card",
                    onClick = onClearCache,
                    modifier = Modifier.weight(1f)
                )
            }

            // New Radio & Turkish Süper Lig 2-column row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.Radio,
                    title = strings.radioTitle,
                    subtitle = strings.radioSub,
                    testTag = "settings_radio_card",
                    onClick = onOpenRadio,
                    modifier = Modifier.weight(1f)
                )
                SettingsTileCard(
                    icon = Icons.Outlined.EmojiEvents,
                    title = strings.superLigTitle,
                    subtitle = strings.superLigSub,
                    testTag = "settings_superlig_card",
                    onClick = onOpenSuperLig,
                    modifier = Modifier.weight(1f)
                )
            }

            // Full-width User Agent Profile card
            SettingsWideCard(
                icon = Icons.Outlined.Tune,
                title = strings.userAgentTitle,
                subtitle = uaLabel,
                testTag = "settings_user_agent_card",
                onClick = { activeDialog = SettingsDialog.USER_AGENT }
            )

            // Full-width Hide Categories card
            SettingsWideCard(
                icon = Icons.Outlined.VisibilityOff,
                title = strings.hideCategoriesTitle,
                subtitle = strings.hideCategoriesSub,
                testTag = "settings_hide_categories_card",
                onClick = onOpenCategoryHide
            )

            // Full-width QR Code / TV Transfer card
            SettingsWideCard(
                icon = Icons.Outlined.QrCode2,
                title = strings.qrTransferTitle,
                subtitle = strings.qrTransferSub,
                testTag = "settings_qr_transfer_card",
                onClick = onOpenQrTransfer
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(color = ObsidianDivider, thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.appVersionFooter,
                color = TextTertiary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    when (activeDialog) {
        SettingsDialog.LANGUAGE -> LanguageSelectionDialog(
            selected = preferences.language,
            onSelect = onSelectLanguage,
            onDismiss = { activeDialog = null }
        )

        SettingsDialog.ASPECT_RATIO -> AspectRatioDialog(
            preferences = preferences,
            onSelect = onSelectAspectRatio,
            onDismiss = { activeDialog = null }
        )

        SettingsDialog.THEME -> AccentThemeSelectionDialog(
            preferences = preferences,
            onSelect = onSelectTheme,
            onDismiss = { activeDialog = null }
        )

        SettingsDialog.USER_AGENT -> UserAgentProfileDialog(
            preferences = preferences,
            onSelect = onSelectUserAgent,
            onDismiss = { activeDialog = null }
        )

        SettingsDialog.PANEL_INFO -> FullPanelInfoDialog(
            panelDetails = panelDetails,
            isLoading = panelLoading,
            onRefresh = onRefreshPanelInfo,
            onDismiss = { activeDialog = null }
        )

        null -> Unit
    }
}

@Composable
private fun SettingsTileCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .height(146.dp)
            .clip(shape)
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.iconBadgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent.primary,
                modifier = Modifier.size(22.dp)
            )
        }

        Column {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsWideCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.iconBadgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
