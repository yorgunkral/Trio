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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.UserPreferences
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.accentPaletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsDialog {
    LANGUAGE,
    ASPECT_RATIO,
    PANEL_INFO,
    THEME
}

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    cacheSizeLabel: String,
    panelDetails: PanelDetails?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onSelectTheme: (AccentTheme) -> Unit,
    onOpenPlaylistsLogin: () -> Unit,
    onOpenCategoryHide: () -> Unit,
    onOpenQrTransfer: () -> Unit,
    onClearCache: () -> Unit,
    onRefreshPanelInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    var activeDialog by remember { mutableStateOf<SettingsDialog?>(null) }

    val themeName = if (preferences.language == AppLanguage.TR) {
        preferences.accentTheme.labelTr
    } else {
        preferences.accentTheme.labelEn
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 2x3 sleek card grid matching Screenshot 1 exactly
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.Language,
                    title = strings.languageTitle,
                    subtitle = strings.languageSub,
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
                horizontalArrangement = Arrangement.spacedBy(14.dp)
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
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsTileCard(
                    icon = Icons.Outlined.Palette,
                    title = strings.colorThemeTitle,
                    subtitle = "${strings.darkThemeLabel}, $themeName",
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

            // Full-width Gizleme card for Live / VOD / Series category hiding, renaming & ordering
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenCategoryHide)
                    .testTag("settings_hide_categories_card")
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = strings.hideCategoriesTitle,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.hideCategoriesTitle,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.hideCategoriesSub,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Full-width QR Code / TV Transfer card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenQrTransfer)
                    .testTag("settings_qr_transfer_card")
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = strings.qrTransferTitle,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.qrTransferTitle,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.qrTransferSub,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom version footer matching Screenshot 1
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(color = ObsidianDivider, thickness = 1.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.appVersionFooter,
                color = TextTertiary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    when (activeDialog) {
        SettingsDialog.LANGUAGE -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = ObsidianSurface,
                titleContentColor = TextPrimary,
                title = { Text(strings.languageTitle, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            DialogChoiceRow(
                                label = lang.displayName,
                                selected = preferences.language == lang,
                                onClick = {
                                    onSelectLanguage(lang)
                                    activeDialog = null
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(strings.close, color = accent.primary)
                    }
                }
            )
        }

        SettingsDialog.ASPECT_RATIO -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = ObsidianSurface,
                titleContentColor = TextPrimary,
                title = { Text(strings.screenSizeTitle, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioMode.entries.forEach { mode ->
                            val lbl = if (preferences.language == AppLanguage.TR) mode.labelTr else mode.labelEn
                            DialogChoiceRow(
                                label = lbl,
                                selected = preferences.aspectRatio == mode,
                                onClick = {
                                    onSelectAspectRatio(mode)
                                    activeDialog = null
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(strings.close, color = accent.primary)
                    }
                }
            )
        }

        SettingsDialog.THEME -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = ObsidianSurface,
                titleContentColor = TextPrimary,
                title = { Text(strings.colorThemeTitle, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentTheme.entries.forEach { themeOption ->
                            val optionPalette = accentPaletteFor(themeOption)
                            val lbl = if (preferences.language == AppLanguage.TR) themeOption.labelTr else themeOption.labelEn
                            val selected = preferences.accentTheme == themeOption
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) optionPalette.activeCardBg else ObsidianElevated)
                                    .border(1.dp, if (selected) optionPalette.primary else ObsidianBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectTheme(themeOption)
                                        activeDialog = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(optionPalette.primary)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(lbl, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = optionPalette.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(strings.close, color = accent.primary)
                    }
                }
            )
        }

        SettingsDialog.PANEL_INFO -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = ObsidianSurface,
                titleContentColor = TextPrimary,
                title = { Text(strings.panelInfoTitle, fontWeight = FontWeight.Bold) },
                text = {
                    if (panelDetails == null) {
                        Text(strings.noActivePlaylistPanel, color = TextSecondary, fontSize = 13.sp)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PanelInfoRow(strings.playlistNameLabel, panelDetails.playlistName)
                            PanelInfoRow(strings.status, panelDetails.status, valueColor = SuccessGreen)
                            PanelInfoRow(strings.server, panelDetails.serverUrl)
                            if (panelDetails.username.isNotBlank()) {
                                PanelInfoRow(strings.usernameLabel, panelDetails.username)
                            }
                            if (panelDetails.expDate.isNotBlank()) {
                                PanelInfoRow(strings.expiry, panelDetails.expDate)
                            }
                            if (panelDetails.maxCons.isNotBlank()) {
                                PanelInfoRow(strings.connections, "${panelDetails.activeCons} / ${panelDetails.maxCons}")
                            }
                            HorizontalDivider(color = ObsidianDivider)
                            PanelInfoRow(strings.liveChannels, panelDetails.liveCount.toString())
                            PanelInfoRow(strings.movies, panelDetails.vodCount.toString())
                            PanelInfoRow(strings.series, panelDetails.seriesCount.toString())
                            if (panelDetails.lastSyncedAt > 0L) {
                                val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
                                PanelInfoRow("Sync", fmt.format(Date(panelDetails.lastSyncedAt)))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(strings.close, color = accent.primary)
                    }
                }
            )
        }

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
            .height(152.dp)
            .clip(shape)
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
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
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DialogChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.activeCardBg else ObsidianElevated)
            .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) accent.primary else TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PanelInfoRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
