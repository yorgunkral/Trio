package com.example

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.StartupScreenMode
import com.example.data.local.StreamType
import com.example.ui.TrioViewModel
import com.example.ui.VoiceTargetScreen
import com.example.ui.components.EngineDiagnosticsAndTracksSheet
import com.example.ui.components.MainTab
import com.example.ui.components.MiniNowPlayingBar
import com.example.ui.components.TrioBottomBar
import com.example.ui.components.TrioNavigationRail
import com.example.ui.components.TrioTopBar
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CategoryHideScreen
import com.example.ui.screens.FullscreenPlayerScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.PlaylistLoginScreen
import com.example.ui.screens.QrTransferScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.SeriesEpisodesSheet
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuperLigScreen
import com.example.ui.screens.VodScreen
import com.example.ui.strings.LocalAppStrings
import com.example.ui.strings.stringsFor
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TrioTvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TrioViewModel by viewModels {
        val container = (application as TrioTvApp).container
        TrioViewModel.Factory(container.repository, container.playerEngine, container.streamMediaManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val appStrings = remember(prefs.language) { stringsFor(prefs.language) }

            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, prefs.uiScalePercent, prefs.fontScalePercent) {
                Density(
                    density = baseDensity.density * (prefs.uiScalePercent.coerceIn(85, 120) / 100f),
                    fontScale = baseDensity.fontScale * (prefs.fontScalePercent.coerceIn(85, 130) / 100f)
                )
            }

            TrioTvTheme(accentTheme = prefs.accentTheme) {
                CompositionLocalProvider(
                    LocalAppStrings provides appStrings,
                    LocalDensity provides scaledDensity
                ) {
                    TrioTvRoot(
                        viewModel = viewModel,
                        onFullscreenChanged = { fullscreen -> updateSystemBarsAndOrientation(fullscreen) },
                        onEnterPip = { enterPipIfSupported() },
                        onLaunchExternalPlayer = { url, title -> launchExternalPlayer(url, title) }
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val prefs = viewModel.preferences.value
        if (prefs.autoPipOnLeave && viewModel.telemetry.value.isPlaying) {
            enterPipIfSupported()
        }
    }

    private fun launchExternalPlayer(url: String, title: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(url), "video/*")
                putExtra("title", title)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(Intent.createChooser(intent, "Oynatıcı seçin"))
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode && !isChangingConfigurations) {
            runCatching { viewModel.playerEngine.exoPlayer.pause() }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            // Keep the Application-scoped singleton alive; only stop playback cleanly
            runCatching { viewModel.playerEngine.stop() }
        }
    }

    private fun updateSystemBarsAndOrientation(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

@Composable
private fun TrioTvRoot(
    viewModel: TrioViewModel,
    onFullscreenChanged: (Boolean) -> Unit,
    onEnterPip: () -> Unit,
    onLaunchExternalPlayer: (String, String) -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val activePlaylistId by viewModel.activePlaylistId.collectAsStateWithLifecycle()
    val activePlaylist by viewModel.activePlaylist.collectAsStateWithLifecycle()
    val errorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val weatherInfo by viewModel.weatherInfo.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val liveStreams by viewModel.liveStreams.collectAsStateWithLifecycle()
    val vodStreams by viewModel.vodStreams.collectAsStateWithLifecycle()
    val groupedSeriesCards by viewModel.groupedSeriesCards.collectAsStateWithLifecycle()
    val groupedSeriesTotal by viewModel.groupedSeriesTotalCount.collectAsStateWithLifecycle()
    val liveCategories by viewModel.liveCategories.collectAsStateWithLifecycle()
    val vodCategories by viewModel.vodCategories.collectAsStateWithLifecycle()
    val seriesCategories by viewModel.seriesCategories.collectAsStateWithLifecycle()
    val liveManagedCategories by viewModel.liveManagedCategories.collectAsStateWithLifecycle()
    val vodManagedCategories by viewModel.vodManagedCategories.collectAsStateWithLifecycle()
    val seriesManagedCategories by viewModel.seriesManagedCategories.collectAsStateWithLifecycle()
    val liveDisplayNames by viewModel.liveDisplayNames.collectAsStateWithLifecycle()
    val vodDisplayNames by viewModel.vodDisplayNames.collectAsStateWithLifecycle()
    val seriesDisplayNames by viewModel.seriesDisplayNames.collectAsStateWithLifecycle()
    val liveCatOrderAlpha by viewModel.liveCategoryOrderAlpha.collectAsStateWithLifecycle()
    val vodCatOrderAlpha by viewModel.vodCategoryOrderAlpha.collectAsStateWithLifecycle()
    val seriesCatOrderAlpha by viewModel.seriesCategoryOrderAlpha.collectAsStateWithLifecycle()
    val liveTotal by viewModel.liveTotalCount.collectAsStateWithLifecycle()
    val vodTotal by viewModel.vodTotalCount.collectAsStateWithLifecycle()
    val liveCat by viewModel.selectedLiveCategory.collectAsStateWithLifecycle()
    val liveFav by viewModel.isLiveFavoritesOnly.collectAsStateWithLifecycle()
    val liveSortMode by viewModel.liveSortMode.collectAsStateWithLifecycle()
    val liveViewMode by viewModel.liveViewMode.collectAsStateWithLifecycle()
    val categoriesCompact by viewModel.categoriesCompact.collectAsStateWithLifecycle()
    val liveQuery by viewModel.liveSearchQuery.collectAsStateWithLifecycle()
    val vodCat by viewModel.selectedVodCategory.collectAsStateWithLifecycle()
    val vodFav by viewModel.isVodFavoritesOnly.collectAsStateWithLifecycle()
    val vodSortMode by viewModel.vodSortMode.collectAsStateWithLifecycle()
    val vodViewMode by viewModel.vodViewMode.collectAsStateWithLifecycle()
    val vodQuery by viewModel.vodSearchQuery.collectAsStateWithLifecycle()
    val seriesCat by viewModel.selectedSeriesCategory.collectAsStateWithLifecycle()
    val seriesFav by viewModel.isSeriesFavoritesOnly.collectAsStateWithLifecycle()
    val seriesSortMode by viewModel.seriesSortMode.collectAsStateWithLifecycle()
    val seriesViewMode by viewModel.seriesViewMode.collectAsStateWithLifecycle()
    val seriesQuery by viewModel.seriesSearchQuery.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val epgNowMap by viewModel.epgNowMap.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()
    val cacheSize by viewModel.cacheSize.collectAsStateWithLifecycle()
    val panelDetails by viewModel.panelDetails.collectAsStateWithLifecycle()
    val panelLoading by viewModel.panelLoading.collectAsStateWithLifecycle()
    val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()
    val radioLoading by viewModel.radioLoading.collectAsStateWithLifecycle()
    val radioError by viewModel.radioError.collectAsStateWithLifecycle()
    val superLigData by viewModel.superLigData.collectAsStateWithLifecycle()
    val superLigLoading by viewModel.superLigLoading.collectAsStateWithLifecycle()
    val superLigError by viewModel.superLigError.collectAsStateWithLifecycle()
    val selectedSeries by viewModel.selectedSeries.collectAsStateWithLifecycle()
    val episodes by viewModel.episodes.collectAsStateWithLifecycle()
    val episodesLoading by viewModel.episodesLoading.collectAsStateWithLifecycle()

    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(MainTab.LIVE) }
    var showLoginScreen by remember { mutableStateOf(false) }
    var showHideScreen by remember { mutableStateOf(false) }
    var showQrScreen by remember { mutableStateOf(false) }
    var showRadioScreen by remember { mutableStateOf(false) }
    var showSuperLigScreen by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }

    val hasActivePlaylist = activePlaylistId > 0L

    var startupApplied by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.handleVoiceCommand(
                    rawSpeech = spoken,
                    onOpenScreen = { target ->
                        showLoginScreen = false
                        showHideScreen = false
                        showQrScreen = false
                        showRadioScreen = false
                        showSuperLigScreen = false
                        when (target) {
                            VoiceTargetScreen.CATEGORY -> { isFullscreen = false; selectedTab = MainTab.CATEGORY }
                            VoiceTargetScreen.LIVE -> { isFullscreen = false; selectedTab = MainTab.LIVE }
                            VoiceTargetScreen.VOD -> { isFullscreen = false; selectedTab = MainTab.VOD }
                            VoiceTargetScreen.SERIES -> { isFullscreen = false; selectedTab = MainTab.SERIES }
                            VoiceTargetScreen.SETTINGS -> { isFullscreen = false; selectedTab = MainTab.SETTINGS }
                            VoiceTargetScreen.LOGIN -> { isFullscreen = false; showLoginScreen = true }
                            VoiceTargetScreen.HIDE_CATEGORIES -> { isFullscreen = false; showHideScreen = true }
                            VoiceTargetScreen.QR_TRANSFER -> { isFullscreen = false; showQrScreen = true }
                            VoiceTargetScreen.RADIO -> { isFullscreen = false; showRadioScreen = true }
                            VoiceTargetScreen.SUPER_LIG -> { isFullscreen = false; showSuperLigScreen = true }
                        }
                    },
                    onSetFullscreen = { fs -> isFullscreen = fs },
                    onLaunchExternal = onLaunchExternalPlayer
                )
            }
        }
    }

    val startVoiceCommand: () -> Unit = {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Açmak istediğiniz kanal, film, dizi veya komutu söyleyin...")
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            viewModel.emitMessage("Bu cihazda sesli komut servisi bulunamadı")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(prefsLoaded) {
        if (prefsLoaded && !startupApplied) {
            startupApplied = true
            selectedTab = when (prefs.startupScreen) {
                StartupScreenMode.LIVE -> MainTab.LIVE
                StartupScreenMode.CATEGORY -> MainTab.CATEGORY
                StartupScreenMode.VOD -> MainTab.VOD
                StartupScreenMode.SERIES -> MainTab.SERIES
                StartupScreenMode.SETTINGS -> MainTab.SETTINGS
            }
            if (prefs.askAccountOnStart) {
                showLoginScreen = true
            } else if (prefs.lastPlayedUrl.isNotBlank()) {
                viewModel.resumeLastPlayedStream {
                    isFullscreen = true
                }
            }
        }
    }

    LaunchedEffect(isFullscreen) {
        onFullscreenChanged(isFullscreen)
    }

    val weatherLabel = remember(weatherInfo, prefs.weatherCityId) {
        val w = weatherInfo
        if (prefs.weatherCityId.isBlank() || w == null) "" else "${w.cityName} ${w.tempC}°C"
    }

    if (isFullscreen) {
        FullscreenPlayerScreen(
            engine = viewModel.playerEngine,
            telemetry = telemetry,
            aspectRatioMode = prefs.aspectRatio,
            seekStepSeconds = prefs.seekStepSeconds,
            showStreamInfoBadge = prefs.showStreamInfoBadge,
            invertChannelKeys = prefs.invertChannelKeys,
            liveStreams = liveStreams,
            liveCategories = liveCategories,
            liveDisplayNames = liveDisplayNames,
            selectedLiveCategory = liveCat,
            liveTotalCount = liveTotal,
            vodStreams = vodStreams,
            vodCategories = vodCategories,
            vodDisplayNames = vodDisplayNames,
            selectedVodCategory = vodCat,
            vodTotalCount = vodTotal,
            seriesCards = groupedSeriesCards,
            seriesCategories = seriesCategories,
            seriesDisplayNames = seriesDisplayNames,
            selectedSeriesCategory = seriesCat,
            seriesTotalCount = groupedSeriesTotal,
            onSelectCategory = { type, category ->
                when (type) {
                    StreamType.LIVE -> viewModel.setLiveCategory(category)
                    StreamType.VOD -> viewModel.setVodCategory(category)
                    StreamType.SERIES -> viewModel.setSeriesCategory(category)
                }
            },
            onLoadMore = { type ->
                when (type) {
                    StreamType.LIVE -> viewModel.loadMoreLive()
                    StreamType.VOD -> viewModel.loadMoreVod()
                    StreamType.SERIES -> viewModel.loadMoreSeries()
                }
            },
            onPlayLive = { ch -> viewModel.playStreamItem(ch, isLive = true) },
            onPlayVod = { movie -> viewModel.playStreamItem(movie, isLive = false) },
            onSelectSeries = { card -> viewModel.openSeriesCard(card) },
            onPreviousChannel = { viewModel.playAdjacentLiveChannel(-1) },
            onNextChannel = { viewModel.playAdjacentLiveChannel(1) },
            onExitFullscreen = { isFullscreen = false },
            onCycleAspectRatio = { viewModel.cycleAspectRatio() },
            onOpenTracksSheet = { showTracksSheet = true },
            onEnterPip = onEnterPip,
            onAddPlaylistClick = {
                isFullscreen = false
                showLoginScreen = true
            },
            onVoiceCommandClick = startVoiceCommand,
            isRecording = recordingState.isRecording,
            recordingBytes = recordingState.bytesWritten,
            onToggleRecord = { viewModel.toggleRecordCurrentStream() }
        )
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
        ) {
            val useSideRail = maxWidth >= 720.dp
            val inSubScreen = showLoginScreen || showHideScreen || showQrScreen || showRadioScreen || showSuperLigScreen
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = ObsidianBg,
                topBar = {
                    TrioTopBar(
                        showBackButton = inSubScreen,
                        clockFormat = prefs.clockFormat,
                        weatherLabel = weatherLabel,
                        onVoiceCommandClick = startVoiceCommand,
                        onBackClick = {
                            when {
                                showLoginScreen -> {
                                    viewModel.clearSyncError()
                                    showLoginScreen = false
                                }
                                showHideScreen -> showHideScreen = false
                                showQrScreen -> showQrScreen = false
                                showRadioScreen -> showRadioScreen = false
                                showSuperLigScreen -> showSuperLigScreen = false
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!inSubScreen) {
                        Column {
                            if (telemetry.url.isNotBlank() && selectedTab != MainTab.LIVE) {
                                MiniNowPlayingBar(
                                    telemetry = telemetry,
                                    onOpenFullscreen = { isFullscreen = true },
                                    onTogglePlayPause = { viewModel.playerEngine.togglePlayPause() },
                                    onStop = { viewModel.stopPlayback() }
                                )
                            }
                            if (!useSideRail) {
                                TrioBottomBar(
                                    selectedTab = selectedTab,
                                    onTabSelected = { tab ->
                                        selectedTab = tab
                                        if (tab == MainTab.SETTINGS) {
                                            viewModel.refreshCacheSize()
                                            viewModel.refreshPanelInfo()
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = ObsidianElevated,
                            contentColor = TextPrimary,
                            actionColor = accent.primary
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useSideRail && !inSubScreen) {
                        TrioNavigationRail(
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                selectedTab = tab
                                if (tab == MainTab.SETTINGS) {
                                    viewModel.refreshCacheSize()
                                    viewModel.refreshPanelInfo()
                                }
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (showLoginScreen) {
                    PlaylistLoginScreen(
                        playlists = playlists,
                        activePlaylistId = activePlaylistId,
                        isSyncing = isSyncing,
                        syncProgress = syncProgress,
                        errorMessage = syncError,
                        onSubmitM3u = { name, url ->
                            viewModel.addM3uPlaylist(name, url) {
                                showLoginScreen = false
                                selectedTab = MainTab.LIVE
                            }
                        },
                        onSubmitXtream = { name, url, user, pass ->
                            viewModel.addXtreamPlaylist(name, url, user, pass) {
                                showLoginScreen = false
                                selectedTab = MainTab.LIVE
                            }
                        },
                        onSubmitStalker = { name, portal, mac ->
                            viewModel.addStalkerPlaylist(name, portal, mac) {
                                showLoginScreen = false
                                selectedTab = MainTab.LIVE
                            }
                        },
                        onCancelSync = { viewModel.cancelSync() },
                        onActivatePlaylist = { playlist ->
                            viewModel.activatePlaylist(playlist) {
                                showLoginScreen = false
                                selectedTab = MainTab.LIVE
                            }
                        },
                        onRefreshPlaylist = { playlist -> viewModel.refreshPlaylist(playlist) },
                        onDeletePlaylist = { playlist -> viewModel.deletePlaylist(playlist) },
                        onBack = {
                            viewModel.clearSyncError()
                            showLoginScreen = false
                        }
                    )
                } else if (showHideScreen) {
                    CategoryHideScreen(
                        hasActivePlaylist = hasActivePlaylist,
                        liveManagedCategories = liveManagedCategories,
                        vodManagedCategories = vodManagedCategories,
                        seriesManagedCategories = seriesManagedCategories,
                        liveCategorySortAlpha = liveCatOrderAlpha,
                        vodCategorySortAlpha = vodCatOrderAlpha,
                        seriesCategorySortAlpha = seriesCatOrderAlpha,
                        liveContentSortMode = liveSortMode,
                        vodContentSortMode = vodSortMode,
                        seriesContentSortMode = seriesSortMode,
                        onSetCategoryHidden = { type, orig, hidden ->
                            viewModel.setCategoryHidden(type, orig, hidden)
                        },
                        onSetAllHidden = { type, hidden ->
                            viewModel.setAllCategoriesHidden(type, hidden)
                        },
                        onRenameCategory = { type, orig, newName ->
                            viewModel.renameCategory(type, orig, newName)
                        },
                        onCreateCategory = { type, name ->
                            viewModel.createCustomCategory(type, name)
                        },
                        onDeleteCustomCategory = { type, name ->
                            viewModel.deleteCustomCategory(type, name)
                        },
                        onMoveCategory = { type, orig, dir ->
                            viewModel.moveCategory(type, orig, dir)
                        },
                        onToggleCategoryOrderAlpha = { type ->
                            viewModel.toggleCategoryOrderAlpha(type)
                        },
                        onCycleContentOrderMode = { type ->
                            viewModel.cycleContentSortMode(type)
                        },
                        onAddPlaylistClick = {
                            showHideScreen = false
                            viewModel.clearSyncError()
                            showLoginScreen = true
                        },
                        onBack = { showHideScreen = false }
                    )
                } else if (showQrScreen) {
                    QrTransferScreen(
                        playlists = playlists,
                        isSyncing = isSyncing,
                        syncProgress = syncProgress,
                        onPlaylistReceived = { payload ->
                            viewModel.importPlaylistFromQr(payload) {
                                showQrScreen = false
                                selectedTab = MainTab.LIVE
                            }
                        },
                        onPingTv = { baseUrl -> viewModel.pingTv(baseUrl) },
                        onSendToTv = { baseUrl, token, payload ->
                            viewModel.sendPlaylistToTv(baseUrl, token, payload)
                        },
                        onBack = { showQrScreen = false }
                    )
                } else if (showRadioScreen) {
                    RadioScreen(
                        stations = radioStations,
                        isLoading = radioLoading,
                        errorMessage = radioError,
                        telemetry = telemetry,
                        onLoadStations = { country, tag, query ->
                            viewModel.loadRadioStations(country, tag, query)
                        },
                        onPlayStation = { station -> viewModel.playRadioStation(station) },
                        onTogglePlayPause = { viewModel.playerEngine.togglePlayPause() },
                        onStopPlayback = { viewModel.stopPlayback() },
                        onBack = { showRadioScreen = false }
                    )
                } else if (showSuperLigScreen) {
                    SuperLigScreen(
                        data = superLigData,
                        isLoading = superLigLoading,
                        errorMessage = superLigError,
                        onRefresh = { viewModel.refreshSuperLig() },
                        onBack = { showSuperLigScreen = false }
                    )
                } else {
                    when (selectedTab) {
                        MainTab.CATEGORY -> CategoriesScreen(
                            hasActivePlaylist = hasActivePlaylist,
                            liveCategories = liveCategories,
                            vodCategories = vodCategories,
                            seriesCategories = seriesCategories,
                            liveDisplayNames = liveDisplayNames,
                            vodDisplayNames = vodDisplayNames,
                            seriesDisplayNames = seriesDisplayNames,
                            isCompact = categoriesCompact,
                            onToggleCompact = { viewModel.toggleCategoriesCompact() },
                            onOpenCategory = { type, category ->
                                when (type) {
                                    StreamType.LIVE -> {
                                        viewModel.setLiveCategory(category)
                                        selectedTab = MainTab.LIVE
                                    }
                                    StreamType.VOD -> {
                                        viewModel.setVodCategory(category)
                                        selectedTab = MainTab.VOD
                                    }
                                    StreamType.SERIES -> {
                                        viewModel.setSeriesCategory(category)
                                        selectedTab = MainTab.SERIES
                                    }
                                }
                            },
                            onAddPlaylistClick = {
                                viewModel.clearSyncError()
                                showLoginScreen = true
                            }
                        )

                        MainTab.LIVE -> LiveScreen(
                            engine = viewModel.playerEngine,
                            telemetry = telemetry,
                            aspectRatioMode = prefs.aspectRatio,
                            hasActivePlaylist = hasActivePlaylist,
                            channels = liveStreams,
                            totalCount = liveTotal,
                            categories = liveCategories,
                            displayNames = liveDisplayNames,
                            selectedCategory = liveCat,
                            favoritesOnly = liveFav,
                            sortMode = liveSortMode,
                            viewMode = liveViewMode,
                            searchQuery = liveQuery,
                            isRecording = recordingState.isRecording,
                            recordingBytes = recordingState.bytesWritten,
                            epgNowMap = epgNowMap,
                            onCategorySelected = { viewModel.setLiveCategory(it) },
                            onToggleFavoritesOnly = { viewModel.toggleLiveFavoritesOnly() },
                            onCycleSortMode = { viewModel.cycleLiveSortMode() },
                            onToggleViewMode = { viewModel.toggleViewMode(StreamType.LIVE) },
                            onSearchQueryChange = { viewModel.setLiveSearch(it) },
                            onChannelClick = { ch ->
                                viewModel.playStreamItem(
                                    item = ch,
                                    isLive = true,
                                    onLaunchExternal = onLaunchExternalPlayer
                                )
                            },
                            onToggleFavorite = { ch -> viewModel.toggleFavorite(ch) },
                            onToggleFullscreen = { isFullscreen = true },
                            onToggleRecord = { viewModel.toggleRecordCurrentStream() },
                            onCycleAspectRatio = { viewModel.cycleAspectRatio() },
                            onOpenTracksSheet = { showTracksSheet = true },
                            onEnterPip = onEnterPip,
                            onAddPlaylistClick = {
                                viewModel.clearSyncError()
                                showLoginScreen = true
                            },
                            onVoiceCommandClick = startVoiceCommand,
                            onPreviousChannel = { viewModel.playAdjacentLiveChannel(-1) },
                            onNextChannel = { viewModel.playAdjacentLiveChannel(1) },
                            onLoadMore = { viewModel.loadMoreLive() }
                        )

                        MainTab.VOD -> VodScreen(
                            hasActivePlaylist = hasActivePlaylist,
                            movies = vodStreams,
                            totalCount = vodTotal,
                            categories = vodCategories,
                            displayNames = vodDisplayNames,
                            selectedCategory = vodCat,
                            favoritesOnly = vodFav,
                            sortMode = vodSortMode,
                            viewMode = vodViewMode,
                            searchQuery = vodQuery,
                            downloadStates = downloadStates,
                            onCategorySelected = { viewModel.setVodCategory(it) },
                            onToggleFavoritesOnly = { viewModel.toggleVodFavoritesOnly() },
                            onCycleSortMode = { viewModel.cycleVodSortMode() },
                            onToggleViewMode = { viewModel.toggleViewMode(StreamType.VOD) },
                            onSearchQueryChange = { viewModel.setVodSearch(it) },
                            onMovieClick = { movie ->
                                viewModel.playStreamItem(
                                    item = movie,
                                    isLive = false,
                                    onOpenPlayer = { isFullscreen = true },
                                    onLaunchExternal = onLaunchExternalPlayer
                                )
                            },
                            onDownloadMovie = { movie -> viewModel.toggleDownloadVod(movie) },
                            onToggleFavorite = { movie -> viewModel.toggleFavorite(movie) },
                            onAddPlaylistClick = {
                                viewModel.clearSyncError()
                                showLoginScreen = true
                            },
                            onLoadMore = { viewModel.loadMoreVod() }
                        )

                        MainTab.SERIES -> SeriesScreen(
                            hasActivePlaylist = hasActivePlaylist,
                            seriesCards = groupedSeriesCards,
                            totalCount = groupedSeriesTotal,
                            categories = seriesCategories,
                            displayNames = seriesDisplayNames,
                            selectedCategory = seriesCat,
                            favoritesOnly = seriesFav,
                            sortMode = seriesSortMode,
                            viewMode = seriesViewMode,
                            searchQuery = seriesQuery,
                            selectedSeries = selectedSeries,
                            episodes = episodes,
                            episodesLoading = episodesLoading,
                            onCategorySelected = { viewModel.setSeriesCategory(it) },
                            onToggleFavoritesOnly = { viewModel.toggleSeriesFavoritesOnly() },
                            onCycleSortMode = { viewModel.cycleSeriesSortMode() },
                            onToggleViewMode = { viewModel.toggleViewMode(StreamType.SERIES) },
                            onSearchQueryChange = { viewModel.setSeriesSearch(it) },
                            onSeriesCardClick = { card -> viewModel.openSeriesCard(card) },
                            onDismissSeriesSheet = { viewModel.dismissSeriesSheet() },
                            onEpisodeClick = { series, ep ->
                                viewModel.playEpisode(
                                    series = series,
                                    episode = ep,
                                    onOpenPlayer = { isFullscreen = true },
                                    onLaunchExternal = onLaunchExternalPlayer
                                )
                            },
                            onToggleFavorite = { series -> viewModel.toggleFavorite(series) },
                            onAddPlaylistClick = {
                                viewModel.clearSyncError()
                                showLoginScreen = true
                            },
                            onLoadMore = { viewModel.loadMoreSeries() }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            preferences = prefs,
                            activePlaylist = activePlaylist,
                            cacheSizeLabel = cacheSize,
                            panelDetails = panelDetails,
                            panelLoading = panelLoading,
                            errorLogs = errorLogs,
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                            onSelectTheme = { viewModel.setAccentTheme(it) },
                            onSelectUserAgent = { profile, custom -> viewModel.setUserAgentProfile(profile, custom) },
                            onUpdatePrefs = { transform -> viewModel.updatePrefs(transform) },
                            onSaveParentalPin = { enabled, pin -> viewModel.setParentalPin(enabled, pin) },
                            onResetSettings = { viewModel.resetSettingsKeepingAccount() },
                            onClearErrorLogs = { viewModel.clearErrorLogs() },
                            onRefreshActivePlaylist = {
                                val pl = activePlaylist
                                if (pl != null) viewModel.refreshPlaylist(pl)
                                else {
                                    viewModel.clearSyncError()
                                    showLoginScreen = true
                                }
                            },
                            onOpenPlaylistsLogin = {
                                viewModel.clearSyncError()
                                showLoginScreen = true
                            },
                            onOpenCategoryHide = { showHideScreen = true },
                            onOpenQrTransfer = { showQrScreen = true },
                            onOpenRadio = { showRadioScreen = true },
                            onOpenSuperLig = { showSuperLigScreen = true },
                            onClearCache = { viewModel.clearCache(strings.cacheClearedMsg) },
                            onRefreshPanelInfo = { viewModel.refreshPanelInfo() }
                        )
                    }
                }
            }
        }
            }
        }
    }

    if (showTracksSheet) {
        EngineDiagnosticsAndTracksSheet(
            telemetry = telemetry,
            onSelectAudio = { viewModel.selectAudioTrack(it) },
            onSelectSubtitle = { viewModel.selectSubtitleTrack(it) },
            onDismiss = { showTracksSheet = false }
        )
    }

    val activeSeries = selectedSeries
    if (activeSeries != null) {
        SeriesEpisodesSheet(
            series = activeSeries,
            episodes = episodes,
            isLoading = episodesLoading,
            downloadStates = downloadStates,
            onEpisodeClick = { ep ->
                viewModel.playEpisode(
                    series = activeSeries,
                    episode = ep,
                    onOpenPlayer = { isFullscreen = true }
                )
            },
            onDownloadEpisode = { ep ->
                viewModel.toggleDownloadEpisode(activeSeries, ep)
            },
            onDismiss = { viewModel.dismissSeriesSheet() }
        )
    }
}
