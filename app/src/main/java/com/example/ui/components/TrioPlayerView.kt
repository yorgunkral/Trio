package com.example.ui.components

import android.view.LayoutInflater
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.R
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
    onPreviousChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    onOpenChannelsDrawer: (() -> Unit)? = null,
    onVoiceCommandClick: (() -> Unit)? = null,
    isRecording: Boolean = false,
    recordingBytes: Long = 0L,
    onToggleRecord: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    drawerOpen: Boolean = false,
    seekStepSeconds: Int = 15,
    showStreamInfoBadge: Boolean = true,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var controlsVisible by remember { mutableStateOf(false) }
    var controlsResetTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible, controlsResetTick, telemetry.isPlaying, telemetry.isBuffering, drawerOpen) {
        if (controlsVisible && !drawerOpen && (telemetry.isPlaying || telemetry.isBuffering)) {
            delay(1000L)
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
            var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.trio_player_view, null, false) as PlayerView
                    view.apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = engine.exoPlayer
                        this.resizeMode = resizeMode
                        keepScreenOn = true
                    }.also { playerViewRef = it }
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
            DisposableEffect(engine) {
                onDispose {
                    // Cleanly detach the old TextureView surface while keeping the singleton engine alive!
                    playerViewRef?.player = null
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

        // Error overlay showing only the HTTP status code or errorCodeName (retry button hidden)
        val err = telemetry.errorMessage
        if (hasStream && err != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = err,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("player_error_overlay_text")
                )
            }
        }

        // Interactive overlay controls — hides ALL chrome after 1 second
        AnimatedVisibility(
            visible = hasStream && controlsVisible && err == null && !drawerOpen,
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
                                Color.Black.copy(alpha = 0.68f),
                                Color.Black.copy(alpha = 0.18f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            ) {
                // Top row: Back (fullscreen) + CANLI badge (live) + title + Tracks + Aspect + PiP
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isFullscreen) 18.dp else 8.dp,
                            vertical = if (isFullscreen) 12.dp else 6.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isFullscreen && onBackClick != null) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("fullscreen_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backToHome,
                                tint = TextPrimary
                            )
                        }
                    }

                    if (telemetry.isLive) {
                        Row(
                            modifier = Modifier
                                .padding(start = 4.dp, end = 6.dp)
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

                    Text(
                        text = telemetry.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    if (onVoiceCommandClick != null) {
                        IconButton(
                            onClick = {
                                controlsVisible = false
                                onVoiceCommandClick()
                            },
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("player_voice_command_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Sesli komut",
                                tint = accent.primary
                            )
                        }
                    }
                    IconButton(onClick = {
                        controlsResetTick++
                        onOpenTracksSheet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = strings.engineTracksTitle,
                            tint = TextPrimary
                        )
                    }
                    IconButton(onClick = {
                        controlsResetTick++
                        onCycleAspectRatio()
                    }) {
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

                // Center playback controls:
                // Live -> [Prev Channel] [Play/Pause] [Next Channel]
                // VOD / Series -> [-15s] [Play/Pause] [+15s]
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (telemetry.isLive) {
                        if (onPreviousChannel != null) {
                            IconButton(
                                onClick = {
                                    controlsResetTick++
                                    onPreviousChannel()
                                },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurface.copy(alpha = 0.78f))
                                    .border(1.dp, ObsidianBorder, CircleShape)
                                    .testTag("player_prev_channel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Önceki kanal",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else {
                        val stepLabel = seekStepSeconds.coerceIn(5, 60).toString()
                        SeekStepButton(
                            label = stepLabel,
                            isForward = false,
                            testTag = "player_rewind_15_button",
                            onClick = {
                                controlsResetTick++
                                engine.seekBy(-seekStepSeconds.coerceIn(5, 60) * 1000L)
                            }
                        )
                    }

                    IconButton(
                        onClick = {
                            controlsResetTick++
                            engine.togglePlayPause()
                        },
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(ObsidianSurface.copy(alpha = 0.84f))
                            .border(1.5.dp, accent.primary.copy(alpha = 0.85f), CircleShape)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (telemetry.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (telemetry.isPlaying) "Pause" else "Play",
                            tint = accent.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    if (telemetry.isLive) {
                        if (onNextChannel != null) {
                            IconButton(
                                onClick = {
                                    controlsResetTick++
                                    onNextChannel()
                                },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurface.copy(alpha = 0.78f))
                                    .border(1.dp, ObsidianBorder, CircleShape)
                                    .testTag("player_next_channel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Sonraki kanal",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else {
                        val stepLabel = seekStepSeconds.coerceIn(5, 60).toString()
                        SeekStepButton(
                            label = stepLabel,
                            isForward = true,
                            testTag = "player_forward_15_button",
                            onClick = {
                                controlsResetTick++
                                engine.seekBy(seekStepSeconds.coerceIn(5, 60) * 1000L)
                            }
                        )
                    }
                }

                // Bottom area: real telemetry badges + seekbar (VOD/Series) + Mute / Kanallar / Fullscreen
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isFullscreen) 18.dp else 8.dp,
                            vertical = if (isFullscreen) 12.dp else 6.dp
                        )
                ) {
                    // Quality/audio badge pills (FHD, FPS, STEREO) hidden by user preference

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
                                    controlsResetTick++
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                controlsResetTick++
                                engine.toggleMute()
                            }) {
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

                            if (onOpenChannelsDrawer != null) {
                                Row(
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ObsidianSurface.copy(alpha = 0.82f))
                                        .border(1.dp, accent.primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            controlsVisible = false
                                            onOpenChannelsDrawer()
                                        }
                                        .padding(horizontal = 14.dp)
                                        .testTag("player_channels_button"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                        contentDescription = "Kanallar",
                                        tint = accent.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kanallar",
                                        color = accent.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (telemetry.isLive && onToggleRecord != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isRecording) LiveRedBg.copy(alpha = 0.92f) else ObsidianSurface.copy(alpha = 0.82f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isRecording) LiveRed else ObsidianBorder,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .tvFocusHighlight(RoundedCornerShape(12.dp))
                                        .clickable {
                                            controlsResetTick++
                                            onToggleRecord()
                                        }
                                        .padding(horizontal = 12.dp)
                                        .testTag("player_record_button"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                        contentDescription = if (isRecording) "Kaydı durdur" else "Kaydet",
                                        tint = if (isRecording) LiveRed else TextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isRecording) {
                                            if (recordingBytes > 0L) "Durdur · ${formatShortBytes(recordingBytes)}" else "Durdur"
                                        } else {
                                            "Kaydet"
                                        },
                                        color = if (isRecording) LiveRed else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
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

@Composable
private fun SeekStepButton(
    label: String,
    isForward: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(ObsidianSurface.copy(alpha = 0.78f))
            .border(1.dp, ObsidianBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
            contentDescription = if (isForward) "$label saniye ileri" else "$label saniye geri",
            tint = TextPrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (isForward) "+${label}s" else "-${label}s",
            color = TextPrimary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold
        )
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

private fun formatShortBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
