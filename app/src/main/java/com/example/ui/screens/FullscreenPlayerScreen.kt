package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    onAddPlaylistClick: () -> Unit
) {
    var showDrawer by remember { mutableStateOf(false) }

    BackHandler {
        if (showDrawer) {
            showDrawer = false
        } else {
            onExitFullscreen()
        }
    }

    val initialDrawerTab = if (telemetry.isLive) StreamType.LIVE else StreamType.VOD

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
            onPreviousChannel = onPreviousChannel,
            onNextChannel = onNextChannel,
            onOpenChannelsDrawer = { showDrawer = true },
            onBackClick = onExitFullscreen,
            drawerOpen = showDrawer,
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
