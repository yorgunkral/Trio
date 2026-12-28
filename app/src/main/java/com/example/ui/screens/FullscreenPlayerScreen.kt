package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.example.data.local.AspectRatioMode
import com.example.data.local.CategoryCount
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.remote.GroupedSeriesCard
import com.example.player.PlayerTelemetry
import com.example.player.TrioPlayerEngine
import com.example.ui.components.PlayerOverlayDrawer
import com.example.ui.components.TrioPlayerSurface

@Composable
fun FullscreenPlayerScreen(
    engine: TrioPlayerEngine,
    telemetry: PlayerTelemetry,
    aspectRatioMode: AspectRatioMode,
    seekStepSeconds: Int,
    showStreamInfoBadge: Boolean,
    invertChannelKeys: Boolean,
    liveStreams: List<StreamItemEntity>,
    liveCategories: List<CategoryCount>,
    liveDisplayNames: Map<String, String>,
    selectedLiveCategory: String,
    liveTotalCount: Int,
    vodStreams: List<StreamItemEntity>,
    vodCategories: List<CategoryCount>,
    vodDisplayNames: Map<String, String>,
    selectedVodCategory: String,
    vodTotalCount: Int,
    seriesCards: List<GroupedSeriesCard>,
    seriesCategories: List<CategoryCount>,
    seriesDisplayNames: Map<String, String>,
    selectedSeriesCategory: String,
    seriesTotalCount: Int,
    onSelectCategory: (StreamType, String) -> Unit,
    onLoadMore: (StreamType) -> Unit,
    onPlayLive: (StreamItemEntity) -> Unit,
    onPlayVod: (StreamItemEntity) -> Unit,
    onSelectSeries: (GroupedSeriesCard) -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onExitFullscreen: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onEnterPip: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onVoiceCommandClick: (() -> Unit)? = null,
    isRecording: Boolean = false,
    recordingBytes: Long = 0L,
    onToggleRecord: (() -> Unit)? = null
) {
    var showDrawer by remember { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showDrawer) {
        if (!showDrawer) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        if (showDrawer) {
            showDrawer = false
        } else {
            onExitFullscreen()
        }
    }

    val initialDrawerTab = if (telemetry.isLive) StreamType.LIVE else StreamType.VOD
    val seekMs = seekStepSeconds.coerceIn(5, 60) * 1000L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (showDrawer || event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val chUpAction = if (invertChannelKeys) onPreviousChannel else onNextChannel
                val chDownAction = if (invertChannelKeys) onNextChannel else onPreviousChannel
                when (event.key) {
                    Key.DirectionUp, Key.ChannelUp -> {
                        if (telemetry.isLive) {
                            chUpAction()
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionDown, Key.ChannelDown -> {
                        if (telemetry.isLive) {
                            chDownAction()
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (telemetry.isLive) {
                            showDrawer = true
                        } else {
                            engine.seekBy(-seekMs)
                        }
                        true
                    }
                    Key.DirectionRight -> {
                        if (telemetry.isLive) {
                            showDrawer = true
                        } else {
                            engine.seekBy(seekMs)
                        }
                        true
                    }
                    Key.MediaRewind -> {
                        if (!telemetry.isLive) engine.seekBy(-seekMs)
                        true
                    }
                    Key.MediaFastForward -> {
                        if (!telemetry.isLive) engine.seekBy(seekMs)
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause, Key.Spacebar -> {
                        engine.togglePlayPause()
                        true
                    }
                    Key.MediaPlay -> {
                        runCatching { engine.exoPlayer.play() }
                        true
                    }
                    Key.MediaPause -> {
                        runCatching { engine.exoPlayer.pause() }
                        true
                    }
                    Key.MediaStop -> {
                        engine.stop()
                        onExitFullscreen()
                        true
                    }
                    Key.Menu, Key.Info -> {
                        showDrawer = true
                        true
                    }
                    else -> false
                }
            }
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
            onPreviousChannel = onPreviousChannel,
            onNextChannel = onNextChannel,
            onOpenChannelsDrawer = { showDrawer = true },
            onVoiceCommandClick = onVoiceCommandClick,
            isRecording = isRecording,
            recordingBytes = recordingBytes,
            onToggleRecord = onToggleRecord,
            onBackClick = onExitFullscreen,
            drawerOpen = showDrawer,
            seekStepSeconds = seekStepSeconds,
            showStreamInfoBadge = showStreamInfoBadge,
            modifier = Modifier.fillMaxSize()
        )

        PlayerOverlayDrawer(
            visible = showDrawer,
            initialTab = initialDrawerTab,
            currentStreamId = telemetry.streamId,
            liveStreams = liveStreams,
            liveCategories = liveCategories,
            liveDisplayNames = liveDisplayNames,
            selectedLiveCategory = selectedLiveCategory,
            liveTotalCount = liveTotalCount,
            vodStreams = vodStreams,
            vodCategories = vodCategories,
            vodDisplayNames = vodDisplayNames,
            selectedVodCategory = selectedVodCategory,
            vodTotalCount = vodTotalCount,
            seriesCards = seriesCards,
            seriesCategories = seriesCategories,
            seriesDisplayNames = seriesDisplayNames,
            selectedSeriesCategory = selectedSeriesCategory,
            seriesTotalCount = seriesTotalCount,
            onSelectCategory = onSelectCategory,
            onLoadMore = onLoadMore,
            onPlayLive = onPlayLive,
            onPlayVod = onPlayVod,
            onSelectSeries = onSelectSeries,
            onDismiss = { showDrawer = false }
        )
    }
}
