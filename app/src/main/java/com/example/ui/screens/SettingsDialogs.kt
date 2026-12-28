package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.accentPaletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun LanguageSelectionDialog(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("${strings.languageTitle} (${AppLanguage.entries.size})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    SettingsDialogChoiceRow(
                        label = lang.displayName,
                        selected = selected == lang,
                        onClick = {
                            onSelect(lang)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = accent.primary)
            }
        }
    )
}

@Composable
internal fun AspectRatioDialog(
    preferences: UserPreferences,
    onSelect: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text(strings.screenSizeTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectRatioMode.entries.forEach { mode ->
                    val lbl = if (preferences.language == AppLanguage.TR) mode.labelTr else mode.labelEn
                    SettingsDialogChoiceRow(
                        label = lbl,
                        selected = preferences.aspectRatio == mode,
                        onClick = {
                            onSelect(mode)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = accent.primary)
            }
        }
    )
}

@Composable
internal fun AccentThemeSelectionDialog(
    preferences: UserPreferences,
    onSelect: (AccentTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("${strings.colorThemeTitle} (${AccentTheme.entries.size})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                                onSelect(themeOption)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(optionPalette.activeCardBg)
                                    .border(2.dp, optionPalette.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(optionPalette.primary)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(lbl, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        }
                        if (selected) {
                            androidx.compose.material3.Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = optionPalette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = accent.primary)
            }
        }
    )
}

@Composable
internal fun UserAgentProfileDialog(
    preferences: UserPreferences,
    onSelect: (UserAgentProfile, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    var selectedProfile by remember { mutableStateOf(preferences.userAgentProfile) }
    var customInput by remember { mutableStateOf(preferences.customUserAgent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text(strings.userAgentTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserAgentProfile.entries.forEach { profile ->
                    val label = if (preferences.language == AppLanguage.TR) profile.labelTr else profile.labelEn
                    val selected = selectedProfile == profile
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.activeCardBg else ObsidianElevated)
                            .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                selectedProfile = profile
                                if (profile != UserAgentProfile.CUSTOM) {
                                    onSelect(profile, "")
                                    onDismiss()
                                }
                            }
                            .testTag("ua_option_${profile.name.lowercase()}")
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = if (selected) accent.primary else TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (selected) {
                                androidx.compose.material3.Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = accent.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (profile.userAgentValue.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = profile.userAgentValue,
                                color = TextTertiary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (selectedProfile == UserAgentProfile.CUSTOM) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        label = { Text("Özel User-Agent") },
                        placeholder = { Text("Örn: MyPlayer/1.0") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianInput,
                            unfocusedContainerColor = ObsidianInput,
                            focusedBorderColor = accent.primary,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = accent.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ua_custom_input")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = TextSecondary)
            }
        },
        confirmButton = {
            if (selectedProfile == UserAgentProfile.CUSTOM) {
                TextButton(
                    onClick = {
                        onSelect(UserAgentProfile.CUSTOM, customInput)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("ua_custom_save_button")
                ) {
                    Text(strings.save, color = accent.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

@Composable
internal fun FullPanelInfoDialog(
    panelDetails: PanelDetails?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.panelInfoTitle, fontWeight = FontWeight.Bold)
                if (isLoading) {
                    CircularProgressIndicator(
                        color = accent.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        text = {
            if (panelDetails == null) {
                Text(strings.noActivePlaylistPanel, color = TextSecondary, fontSize = 13.sp)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (panelDetails.fetchError != null) {
                        Text(
                            text = "Canlı yenileme hatası: ${panelDetails.fetchError}",
                            color = LiveRed,
                            fontSize = 11.sp
                        )
                    } else if (panelDetails.fetchedLive) {
                        Text(
                            text = "● Canlı panel verileri alındı",
                            color = SuccessGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    FullPanelRow(strings.playlistNameLabel, panelDetails.playlistName)
                    FullPanelRow("Tür", panelDetails.type.label)
                    FullPanelRow(strings.status, panelDetails.status, valueColor = SuccessGreen)
                    if (panelDetails.auth.isNotBlank()) FullPanelRow("Doğrulama", panelDetails.auth)
                    if (panelDetails.isTrial.isNotBlank()) FullPanelRow("Deneme", panelDetails.isTrial)
                    FullPanelRow(strings.server, panelDetails.serverUrl)
                    if (panelDetails.serverProtocol.isNotBlank()) FullPanelRow("Protokol", panelDetails.serverProtocol)
                    if (panelDetails.port.isNotBlank()) FullPanelRow("Port", panelDetails.port)
                    if (panelDetails.httpsPort.isNotBlank()) FullPanelRow("HTTPS Port", panelDetails.httpsPort)
                    if (panelDetails.rtmpPort.isNotBlank()) FullPanelRow("RTMP Port", panelDetails.rtmpPort)
                    if (panelDetails.username.isNotBlank()) FullPanelRow(strings.usernameLabel, panelDetails.username)
                    if (panelDetails.createdAtDate.isNotBlank()) FullPanelRow("Oluşturulma", panelDetails.createdAtDate)
                    if (panelDetails.expDate.isNotBlank()) FullPanelRow(strings.expiry, panelDetails.expDate)
                    if (panelDetails.maxCons.isNotBlank()) {
                        FullPanelRow(strings.connections, "${panelDetails.activeCons} / ${panelDetails.maxCons}")
                    }
                    if (panelDetails.allowedFormats.isNotBlank()) {
                        FullPanelRow("Formatlar", panelDetails.allowedFormats)
                    }
                    if (panelDetails.timezone.isNotBlank()) FullPanelRow("Saat Dilimi", panelDetails.timezone)
                    if (panelDetails.serverTimeNow.isNotBlank()) FullPanelRow("Sunucu Saati", panelDetails.serverTimeNow)
                    if (panelDetails.message.isNotBlank()) FullPanelRow("Mesaj", panelDetails.message)
                    if (panelDetails.userAgentUsed.isNotBlank()) FullPanelRow("User-Agent", panelDetails.userAgentUsed)

                    HorizontalDivider(color = ObsidianDivider)
                    FullPanelRow(strings.liveChannels, "${panelDetails.liveCount} (${panelDetails.liveCategoriesCount} kat.)")
                    FullPanelRow(strings.movies, "${panelDetails.vodCount} (${panelDetails.vodCategoriesCount} kat.)")
                    FullPanelRow(strings.series, "${panelDetails.seriesCount} (${panelDetails.seriesCategoriesCount} kat.)")
                    FullPanelRow(
                        "Toplam",
                        "${panelDetails.liveCount + panelDetails.vodCount + panelDetails.seriesCount}",
                        valueColor = accent.primary
                    )

                    if (panelDetails.epgUrl.isNotBlank()) {
                        FullPanelRow("EPG URL", panelDetails.epgUrl)
                    }
                    if (panelDetails.lastSyncedAt > 0L) {
                        val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
                        FullPanelRow("Son Eşitleme", fmt.format(Date(panelDetails.lastSyncedAt)))
                    }

                    if (panelDetails.extraFields.isNotEmpty()) {
                        HorizontalDivider(color = ObsidianDivider)
                        Text(
                            text = "Ek Panel Alanları (${panelDetails.extraFields.size})",
                            color = accent.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        panelDetails.extraFields.forEach { (k, v) ->
                            FullPanelRow(k, v)
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onRefresh, enabled = !isLoading) {
                androidx.compose.material3.Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Yenile", color = accent.primary)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = accent.primary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SettingsDialogChoiceRow(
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
        Text(
            label,
            color = if (selected) accent.primary else TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        if (selected) {
            androidx.compose.material3.Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FullPanelRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
