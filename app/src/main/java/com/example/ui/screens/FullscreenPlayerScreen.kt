package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AspectRatioMode
import com.example.player.PlayerTelemetry
import com.example.player.TrioPlayerEngine
import com.example.ui.components.TrioPlayerSurface
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.TextPrimary

@Composable
fun FullscreenPlayerScreen(
    engine: TrioPlayerEngine,
    telemetry: PlayerTelemetry,
    aspectRatioMode: AspectRatioMode,
    onExitFullscreen: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onEnterPip: () -> Unit,
    onAddPlaylistClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    BackHandler { onExitFullscreen() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        TrioPlayerSurface(
            engine = engine,
            telemetry = telemetry,
            aspectRatioMode = aspectRatioMode,
            isFullscreen = true,
            hasActivePlaylist = true,
            onToggleFullscreen = onExitFullscreen,
            onCycleAspectRatio = onCycleAspectRatio,
            onOpenTracksSheet = onOpenTracksSheet,
            onEnterPip = onEnterPip,
            onAddPlaylistClick = onAddPlaylistClick,
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
        ) {
            IconButton(
                onClick = onExitFullscreen,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("fullscreen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backToHome,
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}
