package com.example.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.data.local.AspectRatioMode
import com.example.player.PlayerTelemetry
import com.example.player.TrioPlayerEngine
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LiveRedBg
import com.example.ui.theme.LiveRedBorder
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun TrioPlayerSurface(
    engine: TrioPlayerEngine,
    telemetry: PlayerTelemetry,
    aspectRatioMode: AspectRatioMode,
    isFullscreen: Boolean,
    hasActivePlaylist: Boolean,
    onToggleFullscreen: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onEnterPip: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var controlsVisible by remember { mutableStateOf(false) }

    LaunchedEffect(controlsVisible, telemetry.isPlaying) {
        if (controlsVisible && telemetry.isPlaying) {
            delay(3500L)
            controlsVisible = false
        }
    }

    val shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp)
    val resizeMode = engine.toResizeMode(aspectRatioMode)
    val hasStream = telemetry.url.isNotBlank()

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .then(
                if (!isFullscreen) Modifier.border(1.dp, ObsidianBorder, shape) else Modifier
            )
            .pointerInput(hasStream) {
                detectTapGestures(
                    onTap = { if (hasStream) controlsVisible = !controlsVisible },
                    onDoubleTap = { if (hasStream) onToggleFullscreen() }
                )
            }
            .testTag("trio_player_surface")
    ) {
        // Single ExoPlayer AndroidView surface
        if (hasStream) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = engine.exoPlayer
                        this.resizeMode = resizeMode
                        keepScreenOn = true
                    }
                },
                update = { view ->
                    if (view.player !== engine.exoPlayer) {
                        view.player = engine.exoPlayer
                    }
                    view.resizeMode = resizeMode
                    view.keepScreenOn = telemetry.isPlaying || telemetry.isBuffering
                },
                modifier = Modifier.fillMaxSize()
            )
            DisposableEffect(Unit) {
                onDispose {
                    // Intentionally do NOT release the singleton engine on screen switch!
                }
            }
        } else {
            // Sleek clean empty player surface — zero fake demo images or streams
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF141822), Color(0xFF0A0C10))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.iconBadgeBg)
                            .border(1.dp, accent.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (hasActivePlaylist) strings.selectChannelPrompt else strings.noPlaylistTitle,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    if (!hasActivePlaylist) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onAddPlaylistClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent.primary,
                                contentColor = accent.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("empty_player_add_playlist_btn")
                        ) {
                            Text(
                                text = strings.addPlaylistBtn,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Top-left CANLI badge (shown when playing a live stream)
        if (hasStream && telemetry.isLive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LiveRedBg)
                    .border(1.dp, LiveRedBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(LiveRed)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = strings.liveBadge,
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }

        // Bottom-left real telemetry badges (HD / 24 FPS / STEREO) — strictly from real ExoPlayer format!
        if (hasStream && !controlsVisible && telemetry.errorMessage == null) {
            val badges = buildList {
                if (telemetry.resolutionBadge.isNotBlank()) add(telemetry.resolutionBadge)
                if (telemetry.fpsBadge.isNotBlank()) add(telemetry.fpsBadge)
                if (telemetry.audioBadge.isNotBlank()) add(telemetry.audioBadge)
            }
            if (badges.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    badges.forEach { badge ->
                        Text(
                            text = badge,
                            color = Color(0xFF12141A),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.86f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Buffering spinner
        if (hasStream && telemetry.isBuffering && telemetry.errorMessage == null) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // Error overlay with real error message & Retry
        val err = telemetry.errorMessage
        if (hasStream && err != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = err,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.primary)
                            .clickable(onClick = { engine.retry() })
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("player_retry_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.retry,
                            tint = accent.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.retry,
                            color = accent.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Interactive overlay controls (auto-hides after 3.5s)
        AnimatedVisibility(
            visible = hasStream && controlsVisible && err == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            ) {
                // Top row: title + PiP + Aspect + Tracks
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = telemetry.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp)
                    )
                    IconButton(onClick = onOpenTracksSheet) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = strings.engineTracksTitle,
                            tint = TextPrimary
                        )
                    }
                    IconButton(onClick = onCycleAspectRatio) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = strings.screenSizeTitle,
                            tint = TextPrimary
                        )
                    }
                    if (isFullscreen) {
                        IconButton(onClick = onEnterPip) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "PiP",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                // Center Play/Pause
                IconButton(
                    onClick = { engine.togglePlayPause() },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface.copy(alpha = 0.8f))
                        .border(1.dp, accent.primary.copy(alpha = 0.7f), CircleShape)
                        .testTag("player_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (telemetry.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (telemetry.isPlaying) "Pause" else "Play",
                        tint = accent.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Bottom row: seekbar (VOD/Series) or Mute + Fullscreen
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (!telemetry.isLive && telemetry.durationMs > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDuration(telemetry.positionMs),
                                color = TextPrimary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                            Slider(
                                value = (telemetry.positionMs.toFloat() / telemetry.durationMs.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    engine.seekTo((frac * telemetry.durationMs).toLong())
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = accent.primary,
                                    activeTrackColor = accent.primary,
                                    inactiveTrackColor = TextSecondary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                            )
                            Text(
                                text = formatDuration(telemetry.durationMs),
                                color = TextSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { engine.toggleMute() }) {
                            Icon(
                                imageVector = if (telemetry.isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = "Mute",
                                tint = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("player_overlay_fullscreen_btn")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = "Fullscreen",
                                tint = accent.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}
