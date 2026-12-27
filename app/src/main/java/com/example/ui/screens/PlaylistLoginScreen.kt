package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.SyncProgress
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlaylistLoginScreen(
    playlists: List<PlaylistEntity>,
    activePlaylistId: Long,
    isSyncing: Boolean,
    syncProgress: SyncProgress,
    errorMessage: String?,
    onSubmitM3u: (name: String, url: String) -> Unit,
    onSubmitXtream: (name: String, serverUrl: String, username: String, password: String) -> Unit,
    onSubmitStalker: (name: String, portalUrl: String, mac: String) -> Unit,
    onCancelSync: () -> Unit,
    onActivatePlaylist: (PlaylistEntity) -> Unit,
    onRefreshPlaylist: (PlaylistEntity) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current

    var mode by remember { mutableStateOf(PlaylistType.M3U) }
    var playlistName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var portalUrl by remember { mutableStateOf("") }
    var macAddress by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) {
            when (mode) {
                PlaylistType.M3U -> m3uUrl = text
                PlaylistType.XTREAM -> serverUrl = text
                PlaylistType.STALKER -> {
                    if (text.contains("://") || text.contains(".")) portalUrl = text
                    else macAddress = text
                }
            }
            localError = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Main Login Card (matching Screenshot 3 exactly)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            // Segmented tabs: M3U Link | Xtream | Stalker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianInput)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlaylistType.entries.forEach { tab ->
                    val selected = mode == tab
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(shape)
                            .background(if (selected) accent.activeCardBg else ObsidianInput)
                            .then(
                                if (selected) Modifier.border(1.5.dp, accent.primary, shape)
                                else Modifier
                            )
                            .clickable {
                                mode = tab
                                localError = null
                            }
                            .testTag("login_tab_${tab.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (tab == PlaylistType.M3U && selected) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = tab.label,
                            color = if (selected) accent.primary else TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Playlist Name (common to all modes)
            LabeledField(
                label = strings.playlistNameLabel,
                value = playlistName,
                onValueChange = { playlistName = it; localError = null },
                placeholder = strings.playlistNameHint,
                testTag = "login_name_input"
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (mode) {
                PlaylistType.M3U -> {
                    LabeledField(
                        label = strings.m3uUrlLabel,
                        value = m3uUrl,
                        onValueChange = { m3uUrl = it; localError = null },
                        placeholder = strings.m3uUrlHint,
                        testTag = "login_m3u_url_input"
                    )
                }

                PlaylistType.XTREAM -> {
                    LabeledField(
                        label = strings.serverUrlLabel,
                        value = serverUrl,
                        onValueChange = { serverUrl = it; localError = null },
                        placeholder = strings.serverUrlHint,
                        testTag = "login_xtream_url_input"
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LabeledField(
                        label = strings.usernameLabel,
                        value = username,
                        onValueChange = { username = it; localError = null },
                        placeholder = strings.usernameHint,
                        testTag = "login_xtream_user_input"
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.passwordLabel,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; localError = null },
                        placeholder = { Text(strings.passwordHint, color = TextTertiary, fontSize = 13.sp) },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_xtream_pass_input")
                    )
                }

                PlaylistType.STALKER -> {
                    LabeledField(
                        label = strings.portalUrlLabel,
                        value = portalUrl,
                        onValueChange = { portalUrl = it; localError = null },
                        placeholder = strings.portalUrlHint,
                        testTag = "login_stalker_url_input"
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LabeledField(
                        label = strings.macLabel,
                        value = macAddress,
                        onValueChange = { macAddress = it; localError = null },
                        placeholder = strings.macHint,
                        testTag = "login_stalker_mac_input"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Right-aligned Panodan Yapıştır button matching Screenshot 3
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.activeCardBg)
                        .border(1.dp, accent.primary.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .clickable { pasteFromClipboard() }
                        .testTag("paste_clipboard_button")
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.pasteClipboard,
                        color = accent.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            val displayError = localError ?: errorMessage
            if (!displayError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = displayError,
                    color = LiveRed,
                    fontSize = 12.5.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Gold Gradient Giriş Yap Button matching Screenshot 3
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accent.primary, accent.primaryDeep)
                        )
                    )
                    .clickable(enabled = !isSyncing) {
                        when (mode) {
                            PlaylistType.M3U -> {
                                if (m3uUrl.isBlank()) {
                                    localError = strings.fillErrorFields
                                } else {
                                    onSubmitM3u(playlistName.ifBlank { "M3U Listesi" }, m3uUrl)
                                }
                            }
                            PlaylistType.XTREAM -> {
                                if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                                    localError = strings.fillErrorFields
                                } else {
                                    onSubmitXtream(
                                        playlistName.ifBlank { "Xtream Listesi" },
                                        serverUrl,
                                        username,
                                        password
                                    )
                                }
                            }
                            PlaylistType.STALKER -> {
                                if (portalUrl.isBlank() || macAddress.isBlank()) {
                                    localError = strings.fillErrorFields
                                } else {
                                    onSubmitStalker(
                                        playlistName.ifBlank { "Stalker Portal" },
                                        portalUrl,
                                        macAddress
                                    )
                                }
                            }
                        }
                    }
                    .testTag("login_submit_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isSyncing) {
                    val mbText = if (syncProgress.bytesRead > 0L) {
                        String.format(Locale.US, " · %.1f MB", syncProgress.bytesRead / (1024.0 * 1024.0))
                    } else ""
                    val countText = if (syncProgress.itemsParsed > 0) {
                        " · ${syncProgress.itemsParsed} kanal"
                    } else ""
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = accent.onPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${syncProgress.stage.ifEmpty { strings.syncingPlaylist }}$mbText$countText",
                            color = accent.onPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = strings.loginButton,
                        color = accent.onPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isSyncing) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianElevated)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                        .clickable { onCancelSync() }
                        .testTag("cancel_sync_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.cancel,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Bottom History Card (matching Screenshot 3 — strictly real Room-persisted playlists, NO fake demos!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.historyTitle,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (playlists.isEmpty()) {
                Text(
                    text = strings.historyEmpty,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                playlists.forEach { playlist ->
                    val isActive = playlist.id == activePlaylistId
                    val dateStr = remember(playlist.createdAt) {
                        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(playlist.createdAt))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) accent.activeCardBg else ObsidianElevated)
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) accent.primary else ObsidianBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onActivatePlaylist(playlist) }
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isActive) accent.iconBadgeBg else ObsidianSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QueueMusic,
                                contentDescription = null,
                                tint = if (isActive) accent.primary else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${playlist.type.label} · $dateStr",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(
                            onClick = { onRefreshPlaylist(playlist) },
                            enabled = !isSyncing
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = strings.refreshPlaylist,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeletePlaylist(playlist) },
                            enabled = !isSyncing
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.deletePlaylist,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                                .clickable { onActivatePlaylist(playlist) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (isActive) accent.primary else TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = TextTertiary, fontSize = 13.sp) },
            singleLine = true,
            colors = trioInputColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun trioInputColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = ObsidianInput,
    unfocusedContainerColor = ObsidianInput,
    focusedBorderColor = LocalTrioAccent.current.primary,
    unfocusedBorderColor = ObsidianBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = LocalTrioAccent.current.primary
)
