package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccentTheme
import com.example.data.local.AppLanguage
import com.example.data.local.AspectRatioMode
import com.example.data.local.CategoryConfig
import com.example.data.local.CategoryConfigStore
import com.example.data.local.CategoryCount
import com.example.data.local.ContentViewMode
import com.example.data.local.EpgProgramEntity
import com.example.data.local.ErrorLogEntry
import com.example.data.local.ErrorLogStore
import com.example.data.local.ManagedCategory
import com.example.data.local.PanelDetails
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.SeriesEpisode
import com.example.data.local.SortMode
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.local.SyncProgress
import com.example.data.local.UserAgentProfile
import com.example.data.local.UserPreferences
import com.example.data.remote.GroupedSeriesCard
import com.example.data.remote.ImportedPlaylistPayload
import com.example.data.remote.RadioStation
import com.example.data.remote.SeriesGrouper
import com.example.data.remote.SuperLigData
import com.example.data.remote.WeatherInfo
import com.example.data.repository.IptvRepository
import com.example.player.MediaDownloadState
import com.example.player.PlayerTelemetry
import com.example.player.RecordingState
import com.example.player.StreamMediaManager
import com.example.player.TrackOption
import com.example.player.TrioPlayerEngine
import com.example.ui.screens.CategoryMoveDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TrioViewModel(
    private val repository: IptvRepository,
    val playerEngine: TrioPlayerEngine,
    val mediaManager: StreamMediaManager
) : ViewModel() {

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow
        .map { p ->
            _preferencesLoaded.value = true
            p
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val telemetry: StateFlow<PlayerTelemetry> = playerEngine.telemetry
    val recordingState: StateFlow<RecordingState> = mediaManager.recordingState
    val downloadStates: StateFlow<Map<String, MediaDownloadState>> = mediaManager.downloadStates

    val activePlaylistId: StateFlow<Long> = combine(preferences, playlists) { p, list ->
        if (list.any { it.id == p.activePlaylistId }) p.activePlaylistId
        else list.firstOrNull()?.id ?: -1L
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1L)

    val activePlaylist: StateFlow<PlaylistEntity?> = combine(activePlaylistId, playlists) { pid, list ->
        list.firstOrNull { it.id == pid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val errorLogs: StateFlow<List<ErrorLogEntry>> = ErrorLogStore.entries

    private val _parentalUnlocked = MutableStateFlow(false)
    val parentalUnlocked: StateFlow<Boolean> = _parentalUnlocked.asStateFlow()

    private val _weatherInfo = MutableStateFlow<WeatherInfo?>(null)
    val weatherInfo: StateFlow<WeatherInfo?> = _weatherInfo.asStateFlow()

    private val parentalLockActive: StateFlow<Boolean> = combine(preferences, _parentalUnlocked) { p, unlocked ->
        p.parentalEnabled && p.parentalPin.isNotBlank() && !unlocked
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val allCategoryConfigs: StateFlow<Map<String, CategoryConfig>> = preferences
        .map { CategoryConfigStore.parseAll(it.categoryConfigsJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val rawLiveCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.LIVE)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawVodCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.VOD)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawSeriesCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.SERIES)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val liveCategoryConfig: StateFlow<CategoryConfig> = combine(activePlaylistId, allCategoryConfigs) { pid, map ->
        CategoryConfigStore.getConfig(map, pid, StreamType.LIVE)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CategoryConfig())

    private val vodCategoryConfig: StateFlow<CategoryConfig> = combine(activePlaylistId, allCategoryConfigs) { pid, map ->
        CategoryConfigStore.getConfig(map, pid, StreamType.VOD)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CategoryConfig())

    private val seriesCategoryConfig: StateFlow<CategoryConfig> = combine(activePlaylistId, allCategoryConfigs) { pid, map ->
        CategoryConfigStore.getConfig(map, pid, StreamType.SERIES)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CategoryConfig())

    val liveManagedCategories: StateFlow<List<ManagedCategory>> = combine(rawLiveCategories, liveCategoryConfig) { raw, cfg ->
        CategoryConfigStore.buildManagedList(raw, cfg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodManagedCategories: StateFlow<List<ManagedCategory>> = combine(rawVodCategories, vodCategoryConfig) { raw, cfg ->
        CategoryConfigStore.buildManagedList(raw, cfg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesManagedCategories: StateFlow<List<ManagedCategory>> = combine(rawSeriesCategories, seriesCategoryConfig) { raw, cfg ->
        CategoryConfigStore.buildManagedList(raw, cfg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveCategories: StateFlow<List<CategoryCount>> = combine(liveManagedCategories, parentalLockActive) { list, locked ->
        list.filter { !it.isHidden && !it.isCustom && (!locked || !isAdultCategory(it.originalName)) }
            .map { CategoryCount(it.originalName, it.count) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodCategories: StateFlow<List<CategoryCount>> = combine(vodManagedCategories, parentalLockActive) { list, locked ->
        list.filter { !it.isHidden && !it.isCustom && (!locked || !isAdultCategory(it.originalName)) }
            .map { CategoryCount(it.originalName, it.count) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesCategories: StateFlow<List<CategoryCount>> = combine(seriesManagedCategories, parentalLockActive) { list, locked ->
        list.filter { !it.isHidden && !it.isCustom && (!locked || !isAdultCategory(it.originalName)) }
            .map { CategoryCount(it.originalName, it.count) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveDisplayNames: StateFlow<Map<String, String>> = liveManagedCategories
        .map { list -> list.associate { it.originalName to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val vodDisplayNames: StateFlow<Map<String, String>> = vodManagedCategories
        .map { list -> list.associate { it.originalName to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val seriesDisplayNames: StateFlow<Map<String, String>> = seriesManagedCategories
        .map { list -> list.associate { it.originalName to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val liveCategoryOrderAlpha: StateFlow<Boolean> = liveCategoryConfig
        .map { it.categorySortAlpha }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vodCategoryOrderAlpha: StateFlow<Boolean> = vodCategoryConfig
        .map { it.categorySortAlpha }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val seriesCategoryOrderAlpha: StateFlow<Boolean> = seriesCategoryConfig
        .map { it.categorySortAlpha }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Filter state per stream type
    private val liveCategory = MutableStateFlow("")
    private val liveFavoritesOnly = MutableStateFlow(false)
    private val liveSearch = MutableStateFlow("")
    private val liveLimit = MutableStateFlow(PAGE_SIZE)

    private val vodCategory = MutableStateFlow("")
    private val vodFavoritesOnly = MutableStateFlow(false)
    private val vodSearch = MutableStateFlow("")
    private val vodLimit = MutableStateFlow(PAGE_SIZE)

    private val seriesCategory = MutableStateFlow("")
    private val seriesFavoritesOnly = MutableStateFlow(false)
    private val seriesSearch = MutableStateFlow("")
    private val seriesRawLimit = MutableStateFlow(SERIES_RAW_FETCH_LIMIT)
    private val seriesDisplayLimit = MutableStateFlow(PAGE_SIZE)

    val selectedLiveCategory: StateFlow<String> = liveCategory.asStateFlow()
    val isLiveFavoritesOnly: StateFlow<Boolean> = liveFavoritesOnly.asStateFlow()
    val liveSearchQuery: StateFlow<String> = liveSearch.asStateFlow()
    val liveSortMode: StateFlow<SortMode> = preferences
        .map { it.liveSortMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortMode.DEFAULT)
    val liveViewMode: StateFlow<ContentViewMode> = preferences
        .map { it.liveViewMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ContentViewMode.LIST)
    val categoriesCompact: StateFlow<Boolean> = preferences
        .map { it.categoriesCompact }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val selectedVodCategory: StateFlow<String> = vodCategory.asStateFlow()
    val isVodFavoritesOnly: StateFlow<Boolean> = vodFavoritesOnly.asStateFlow()
    val vodSearchQuery: StateFlow<String> = vodSearch.asStateFlow()
    val vodSortMode: StateFlow<SortMode> = preferences
        .map { it.vodSortMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortMode.AZ)
    val vodViewMode: StateFlow<ContentViewMode> = preferences
        .map { it.vodViewMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ContentViewMode.GRID_3)

    val selectedSeriesCategory: StateFlow<String> = seriesCategory.asStateFlow()
    val isSeriesFavoritesOnly: StateFlow<Boolean> = seriesFavoritesOnly.asStateFlow()
    val seriesSearchQuery: StateFlow<String> = seriesSearch.asStateFlow()
    val seriesSortMode: StateFlow<SortMode> = preferences
        .map { it.seriesSortMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortMode.AZ)
    val seriesViewMode: StateFlow<ContentViewMode> = preferences
        .map { it.seriesViewMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ContentViewMode.GRID_3)

    val liveStreams: StateFlow<List<StreamItemEntity>> = combine(
        combine(
            activePlaylistId,
            liveCategory,
            liveFavoritesOnly,
            liveSearch.debounce(160L),
            liveLimit
        ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, SortMode.DEFAULT) },
        combine(liveSortMode, liveCategoryConfig, parentalLockActive) { sortMode, cfg, locked -> Triple(sortMode, cfg.hidden, locked) }
    ) { params, (sortMode, hidden, locked) -> FilterExecution(params.copy(sortMode = sortMode), hidden, locked) }
        .distinctUntilChanged()
        .flatMapLatest { (f, hidden, locked) ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.LIVE, f.category, f.favoritesOnly, f.query, f.limit, f.sortMode)
                .map { list ->
                    list.filter { item ->
                        item.groupName !in hidden && (!locked || !isAdultCategory(item.groupName))
                    }
                }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodStreams: StateFlow<List<StreamItemEntity>> = combine(
        combine(
            activePlaylistId,
            vodCategory,
            vodFavoritesOnly,
            vodSearch.debounce(160L),
            vodLimit
        ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, SortMode.AZ) },
        combine(vodSortMode, vodCategoryConfig, parentalLockActive) { sortMode, cfg, locked -> Triple(sortMode, cfg.hidden, locked) }
    ) { params, (sortMode, hidden, locked) -> FilterExecution(params.copy(sortMode = sortMode), hidden, locked) }
        .distinctUntilChanged()
        .flatMapLatest { (f, hidden, locked) ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.VOD, f.category, f.favoritesOnly, f.query, f.limit, f.sortMode)
                .map { list ->
                    list.filter { item ->
                        item.groupName !in hidden && (!locked || !isAdultCategory(item.groupName))
                    }
                }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allGroupedSeries: StateFlow<List<GroupedSeriesCard>> = combine(
        combine(
            activePlaylistId,
            seriesCategory,
            seriesFavoritesOnly,
            seriesSearch.debounce(160L),
            seriesRawLimit
        ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, SortMode.AZ) },
        combine(seriesSortMode, seriesCategoryConfig, parentalLockActive) { sortMode, cfg, locked -> Triple(sortMode, cfg.hidden, locked) }
    ) { params, (sortMode, hidden, locked) -> FilterExecution(params.copy(sortMode = sortMode), hidden, locked) }
        .distinctUntilChanged()
        .flatMapLatest { (f, hidden, locked) ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeSeriesRaw(f.playlistId, f.category, f.favoritesOnly, f.query, f.limit)
                .map { rawItems ->
                    val visible = rawItems.filter { item ->
                        item.groupName !in hidden && (!locked || !isAdultCategory(item.groupName))
                    }
                    SeriesGrouper.groupSeries(visible, f.sortMode)
                }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupedSeriesCards: StateFlow<List<GroupedSeriesCard>> = combine(
        allGroupedSeries,
        seriesDisplayLimit
    ) { cards, limit ->
        if (cards.size <= limit) cards else cards.take(limit)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupedSeriesTotalCount: StateFlow<Int> = allGroupedSeries
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val liveTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.LIVE) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val vodTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.VOD) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val seriesTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.SERIES) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val epgNowMap: StateFlow<Map<String, EpgProgramEntity>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeUpcomingEpg(pid)
        }
        .map { list ->
            val now = System.currentTimeMillis()
            val map = HashMap<String, EpgProgramEntity>()
            for (item in list) {
                if (item.startMillis <= now && item.endMillis > now) {
                    map.putIfAbsent(item.channelKey, item)
                }
            }
            map
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _cacheSize = MutableStateFlow("0 MB")
    val cacheSize: StateFlow<String> = _cacheSize.asStateFlow()

    private val _panelDetails = MutableStateFlow<PanelDetails?>(null)
    val panelDetails: StateFlow<PanelDetails?> = _panelDetails.asStateFlow()

    private val _panelLoading = MutableStateFlow(false)
    val panelLoading: StateFlow<Boolean> = _panelLoading.asStateFlow()

    private val _radioStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val radioStations: StateFlow<List<RadioStation>> = _radioStations.asStateFlow()

    private val _radioLoading = MutableStateFlow(false)
    val radioLoading: StateFlow<Boolean> = _radioLoading.asStateFlow()

    private val _radioError = MutableStateFlow<String?>(null)
    val radioError: StateFlow<String?> = _radioError.asStateFlow()

    private val _superLigData = MutableStateFlow<SuperLigData?>(null)
    val superLigData: StateFlow<SuperLigData?> = _superLigData.asStateFlow()

    private val _superLigLoading = MutableStateFlow(false)
    val superLigLoading: StateFlow<Boolean> = _superLigLoading.asStateFlow()

    private val _superLigError = MutableStateFlow<String?>(null)
    val superLigError: StateFlow<String?> = _superLigError.asStateFlow()

    private val _selectedSeries = MutableStateFlow<StreamItemEntity?>(null)
    val selectedSeries: StateFlow<StreamItemEntity?> = _selectedSeries.asStateFlow()

    private val _episodes = MutableStateFlow<List<SeriesEpisode>>(emptyList())
    val episodes: StateFlow<List<SeriesEpisode>> = _episodes.asStateFlow()

    private val _episodesLoading = MutableStateFlow(false)
    val episodesLoading: StateFlow<Boolean> = _episodesLoading.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var syncJob: Job? = null

    private var autoRefreshChecked = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.cleanupIncompletePlaylists() }
            runCatching { repository.reclassifyExistingM3uPlaylists() }
        }
        viewModelScope.launch {
            preferences.collect { p ->
                val ua = p.effectiveUserAgent
                playerEngine.globalUserAgent = ua
                repository.updateGlobalUserAgent(ua)
                playerEngine.applyPreferences(p, repository.isOnCellular())
            }
        }
        viewModelScope.launch {
            preferences
                .map { it.weatherCityId }
                .distinctUntilChanged()
                .collect { cityId ->
                    if (cityId.isBlank()) {
                        _weatherInfo.value = null
                    } else {
                        repository.fetchWeather(cityId)
                            .onSuccess { _weatherInfo.value = it }
                    }
                }
        }
        viewModelScope.launch {
            combine(activePlaylist, preferences) { pl, p -> pl to p.autoRefreshInterval.hours }
                .collect { (pl, intervalHours) ->
                    if (!autoRefreshChecked && pl != null && intervalHours > 0) {
                        autoRefreshChecked = true
                        val elapsedMs = System.currentTimeMillis() - pl.lastSyncedAt
                        val thresholdMs = intervalHours * 3_600_000L
                        if (pl.lastSyncedAt > 0L && elapsedMs > thresholdMs && !_isSyncing.value) {
                            refreshPlaylist(pl)
                        }
                    }
                }
        }
        viewModelScope.launch {
            mediaManager.events.collect { msg ->
                _snackbarEvents.emit(msg)
            }
        }
        refreshCacheSize()
    }

    fun setLiveCategory(category: String) {
        liveCategory.value = category
        liveLimit.value = PAGE_SIZE
    }

    fun toggleLiveFavoritesOnly() {
        liveFavoritesOnly.value = !liveFavoritesOnly.value
        liveLimit.value = PAGE_SIZE
    }

    fun setLiveSearch(q: String) {
        liveSearch.value = q
        liveLimit.value = PAGE_SIZE
    }

    fun loadMoreLive() {
        val current = liveLimit.value
        if (liveStreams.value.size >= current) {
            liveLimit.value = current + PAGE_SIZE
        }
    }

    fun cycleLiveSortMode() {
        val next = liveSortMode.value.next()
        liveLimit.value = PAGE_SIZE
        viewModelScope.launch { repository.setSortMode(StreamType.LIVE, next) }
    }

    fun cycleVodSortMode() {
        val next = vodSortMode.value.next()
        vodLimit.value = PAGE_SIZE
        viewModelScope.launch { repository.setSortMode(StreamType.VOD, next) }
    }

    fun cycleSeriesSortMode() {
        val next = seriesSortMode.value.next()
        seriesDisplayLimit.value = PAGE_SIZE
        viewModelScope.launch { repository.setSortMode(StreamType.SERIES, next) }
    }

    fun toggleCategoriesCompact() {
        val next = !categoriesCompact.value
        viewModelScope.launch { repository.setCategoriesCompact(next) }
    }

    fun toggleRecordCurrentStream() {
        val cur = telemetry.value
        val recordedUrl = cur.url
        mediaManager.toggleRecording(
            title = cur.title,
            rawUrl = recordedUrl,
            userAgent = playerEngine.activeUserAgent,
            referrer = playerEngine.activeReferrer,
            onReleaseDuplicatePlayer = {
                if (telemetry.value.url == recordedUrl) {
                    runCatching { playerEngine.exoPlayer.pause() }
                    runCatching { playerEngine.stop() }
                }
            }
        )
    }

    fun toggleDownloadVod(movie: StreamItemEntity) {
        val key = "vod_${movie.id}"
        if (!movie.streamUrl.startsWith("stalker://")) {
            mediaManager.toggleDownload(
                key = key,
                title = movie.name,
                rawUrl = movie.streamUrl,
                containerExt = movie.containerExt,
                userAgent = movie.userAgent,
                referrer = movie.referrer
            )
            return
        }
        viewModelScope.launch {
            try {
                val resolved = repository.resolvePlayableUrl(movie)
                mediaManager.toggleDownload(
                    key = key,
                    title = movie.name,
                    rawUrl = resolved,
                    containerExt = movie.containerExt,
                    userAgent = movie.userAgent,
                    referrer = movie.referrer
                )
            } catch (t: Throwable) {
                _snackbarEvents.emit(t.message ?: "İndirme başlatılamadı")
            }
        }
    }

    fun toggleDownloadEpisode(series: StreamItemEntity, episode: SeriesEpisode) {
        val key = "ep_${series.id}_${episode.id}"
        val title = "${series.name}_S${episode.seasonNumber}E${episode.episodeNumber}"
        mediaManager.toggleDownload(
            key = key,
            title = title,
            rawUrl = episode.streamUrl,
            containerExt = episode.containerExt
        )
    }

    fun toggleViewMode(type: StreamType) {
        val current = when (type) {
            StreamType.LIVE -> liveViewMode.value
            StreamType.VOD -> vodViewMode.value
            StreamType.SERIES -> seriesViewMode.value
        }
        val next = if (current == ContentViewMode.LIST) ContentViewMode.GRID_3 else ContentViewMode.LIST
        viewModelScope.launch { repository.setViewMode(type, next) }
    }

    fun cycleContentSortMode(type: StreamType) {
        when (type) {
            StreamType.LIVE -> cycleLiveSortMode()
            StreamType.VOD -> cycleVodSortMode()
            StreamType.SERIES -> cycleSeriesSortMode()
        }
    }

    fun setCategoryHidden(type: StreamType, originalName: String, hidden: Boolean) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                val nextHidden = if (hidden) cfg.hidden + originalName else cfg.hidden - originalName
                cfg.copy(hidden = nextHidden)
            }
            if (hidden) {
                when (type) {
                    StreamType.LIVE -> if (liveCategory.value == originalName) liveCategory.value = ""
                    StreamType.VOD -> if (vodCategory.value == originalName) vodCategory.value = ""
                    StreamType.SERIES -> if (seriesCategory.value == originalName) seriesCategory.value = ""
                }
            }
        }
    }

    fun setAllCategoriesHidden(type: StreamType, hidden: Boolean) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        val currentManaged = when (type) {
            StreamType.LIVE -> liveManagedCategories.value
            StreamType.VOD -> vodManagedCategories.value
            StreamType.SERIES -> seriesManagedCategories.value
        }
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                cfg.copy(hidden = if (hidden) currentManaged.map { it.originalName }.toSet() else emptySet())
            }
            if (hidden) {
                when (type) {
                    StreamType.LIVE -> liveCategory.value = ""
                    StreamType.VOD -> vodCategory.value = ""
                    StreamType.SERIES -> seriesCategory.value = ""
                }
            }
        }
    }

    fun renameCategory(type: StreamType, originalName: String, newName: String) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                val nextMap = cfg.renamed.toMutableMap()
                if (newName.isBlank() || newName == originalName) nextMap.remove(originalName)
                else nextMap[originalName] = newName
                cfg.copy(renamed = nextMap)
            }
        }
    }

    fun createCustomCategory(type: StreamType, name: String) {
        val pid = activePlaylistId.value
        val trimmed = name.trim()
        if (pid <= 0L || trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                if (trimmed in cfg.customCategories) cfg
                else cfg.copy(
                    customCategories = cfg.customCategories + trimmed,
                    order = listOf(trimmed) + cfg.order.filterNot { it == trimmed },
                    categorySortAlpha = false
                )
            }
        }
    }

    fun deleteCustomCategory(type: StreamType, name: String) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                cfg.copy(
                    customCategories = cfg.customCategories.filterNot { it == name },
                    hidden = cfg.hidden - name,
                    renamed = cfg.renamed - name,
                    order = cfg.order.filterNot { it == name }
                )
            }
        }
    }

    fun moveCategory(type: StreamType, originalName: String, direction: CategoryMoveDirection) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        val currentList = when (type) {
            StreamType.LIVE -> liveManagedCategories.value
            StreamType.VOD -> vodManagedCategories.value
            StreamType.SERIES -> seriesManagedCategories.value
        }.map { it.originalName }.toMutableList()
        val idx = currentList.indexOf(originalName)
        if (idx < 0) return
        when (direction) {
            CategoryMoveDirection.TOP -> {
                currentList.removeAt(idx)
                currentList.add(0, originalName)
            }
            CategoryMoveDirection.UP -> {
                if (idx > 0) {
                    currentList.removeAt(idx)
                    currentList.add(idx - 1, originalName)
                }
            }
            CategoryMoveDirection.DOWN -> {
                if (idx < currentList.lastIndex) {
                    currentList.removeAt(idx)
                    currentList.add(idx + 1, originalName)
                }
            }
        }
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                cfg.copy(order = currentList, categorySortAlpha = false)
            }
        }
    }

    fun toggleCategoryOrderAlpha(type: StreamType) {
        val pid = activePlaylistId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            repository.updateCategoryConfig(pid, type) { cfg ->
                cfg.copy(categorySortAlpha = !cfg.categorySortAlpha)
            }
        }
    }

    fun setVodCategory(category: String) {
        vodCategory.value = category
        vodLimit.value = PAGE_SIZE
    }

    fun toggleVodFavoritesOnly() {
        vodFavoritesOnly.value = !vodFavoritesOnly.value
        vodLimit.value = PAGE_SIZE
    }

    fun setVodSearch(q: String) {
        vodSearch.value = q
        vodLimit.value = PAGE_SIZE
    }

    fun loadMoreVod() {
        val current = vodLimit.value
        if (vodStreams.value.size >= current) {
            vodLimit.value = current + PAGE_SIZE
        }
    }

    fun setSeriesCategory(category: String) {
        seriesCategory.value = category
        seriesDisplayLimit.value = PAGE_SIZE
    }

    fun toggleSeriesFavoritesOnly() {
        seriesFavoritesOnly.value = !seriesFavoritesOnly.value
        seriesDisplayLimit.value = PAGE_SIZE
    }

    fun setSeriesSearch(q: String) {
        seriesSearch.value = q
        seriesDisplayLimit.value = PAGE_SIZE
    }

    fun loadMoreSeries() {
        val current = seriesDisplayLimit.value
        if (groupedSeriesCards.value.size >= current) {
            seriesDisplayLimit.value = current + PAGE_SIZE
        }
    }

    /**
     * Plays Live/VOD stream immediately. Calls onOpenPlayer synchronously on Main right when playback begins
     * so FullscreenPlayerScreen never races with an empty URL.
     */
    fun playStreamItem(
        item: StreamItemEntity,
        isLive: Boolean,
        onOpenPlayer: () -> Unit = {},
        onLaunchExternal: ((String, String) -> Unit)? = null
    ) {
        val prefs = preferences.value
        if (!prefs.allowCellularData && repository.isOnCellular()) {
            viewModelScope.launch {
                _snackbarEvents.emit("Mobil veriyle oynatma ayarlarda kapalı.")
            }
            return
        }
        if (!item.streamUrl.startsWith("stalker://")) {
            if (prefs.useExternalPlayer && onLaunchExternal != null) {
                onLaunchExternal(item.streamUrl, item.name)
                return
            }
            playerEngine.applyPreferences(prefs, repository.isOnCellular())
            playerEngine.playStream(
                streamId = item.id,
                title = item.name,
                url = item.streamUrl,
                isLive = isLive,
                userAgent = item.userAgent,
                referrer = item.referrer
            )
            onOpenPlayer()
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { repository.markPlayed(item.id) }
                runCatching {
                    repository.saveLastPlayedStream(
                        streamId = item.id,
                        title = item.name,
                        url = item.streamUrl,
                        isLive = isLive,
                        userAgent = item.userAgent,
                        referrer = item.referrer
                    )
                }
                if (isLive) {
                    runCatching { repository.fetchShortEpgForChannel(item) }
                }
            }
            return
        }

        // Stalker links need dynamic create_link first
        viewModelScope.launch {
            try {
                val playableUrl = repository.resolvePlayableUrl(item)
                withContext(Dispatchers.Main) {
                    if (prefs.useExternalPlayer && onLaunchExternal != null) {
                        onLaunchExternal(playableUrl, item.name)
                    } else {
                        playerEngine.applyPreferences(prefs, repository.isOnCellular())
                        playerEngine.playStream(
                            streamId = item.id,
                            title = item.name,
                            url = playableUrl,
                            isLive = isLive,
                            userAgent = item.userAgent,
                            referrer = item.referrer
                        )
                        onOpenPlayer()
                    }
                }
                launch(Dispatchers.IO) {
                    runCatching { repository.markPlayed(item.id) }
                    runCatching {
                        repository.saveLastPlayedStream(
                            streamId = item.id,
                            title = item.name,
                            url = playableUrl,
                            isLive = isLive,
                            userAgent = item.userAgent,
                            referrer = item.referrer
                        )
                    }
                }
            } catch (t: Throwable) {
                ErrorLogStore.record("Stalker", t.message ?: "Yayın açılamadı")
                _snackbarEvents.emit(t.message ?: "Yayın açılamadı")
            }
        }
    }

    fun playAdjacentLiveChannel(delta: Int) {
        val list = liveStreams.value
        if (list.isEmpty()) return
        val currentId = telemetry.value.streamId
        val idx = list.indexOfFirst { it.id == currentId }
        val targetIndex = if (idx < 0) {
            0
        } else {
            ((idx + delta) % list.size + list.size) % list.size
        }
        playStreamItem(list[targetIndex], isLive = true)
    }

    /**
     * Always opens the clean Season -> Episode Sheet for BOTH M3U grouped series and Xtream series!
     */
    fun openSeriesCard(card: GroupedSeriesCard) {
        _selectedSeries.value = card.representative
        if (!card.isXtreamSeries) {
            // M3U series: episodes are already parsed, grouped, and sorted by season & episode!
            _episodesLoading.value = false
            _episodes.value = card.episodes
            return
        }

        _episodes.value = emptyList()
        _episodesLoading.value = true
        viewModelScope.launch {
            try {
                val list = repository.fetchSeriesEpisodes(card.representative)
                _episodes.value = list.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            } catch (t: Throwable) {
                _snackbarEvents.emit(t.message ?: "Bölümler yüklenemedi")
            } finally {
                _episodesLoading.value = false
            }
        }
    }

    fun dismissSeriesSheet() {
        _selectedSeries.value = null
        _episodes.value = emptyList()
    }

    fun playEpisode(
        series: StreamItemEntity,
        episode: SeriesEpisode,
        onOpenPlayer: () -> Unit = {},
        onLaunchExternal: ((String, String) -> Unit)? = null
    ) {
        val prefs = preferences.value
        if (!prefs.allowCellularData && repository.isOnCellular()) {
            viewModelScope.launch {
                _snackbarEvents.emit("Mobil veriyle oynatma ayarlarda kapalı.")
            }
            return
        }
        _selectedSeries.value = null
        val fullTitle = "${series.name} · S${episode.seasonNumber}E${episode.episodeNumber} ${episode.title}"
        if (prefs.useExternalPlayer && onLaunchExternal != null) {
            onLaunchExternal(episode.streamUrl, fullTitle)
            return
        }
        playerEngine.applyPreferences(prefs, repository.isOnCellular())
        playerEngine.playStream(
            streamId = series.id,
            title = fullTitle,
            url = episode.streamUrl,
            isLive = false
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.saveLastPlayedStream(
                    streamId = series.id,
                    title = fullTitle,
                    url = episode.streamUrl,
                    isLive = false,
                    userAgent = series.userAgent,
                    referrer = series.referrer
                )
            }
        }
        onOpenPlayer()
    }

    fun resumeLastPlayedStream(onOpenFullscreen: () -> Unit): Boolean {
        val prefs = preferences.value
        val url = prefs.lastPlayedUrl
        if (url.isBlank()) return false
        if (!prefs.allowCellularData && repository.isOnCellular()) return false
        playerEngine.applyPreferences(prefs, repository.isOnCellular())
        playerEngine.playStream(
            streamId = prefs.lastPlayedStreamId,
            title = prefs.lastPlayedTitle,
            url = url,
            isLive = prefs.lastPlayedIsLive,
            userAgent = prefs.lastPlayedUserAgent,
            referrer = prefs.lastPlayedReferrer
        )
        onOpenFullscreen()
        return true
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _snackbarEvents.emit(msg) }
    }

    fun handleVoiceCommand(
        rawSpeech: String,
        onOpenScreen: (VoiceTargetScreen) -> Unit,
        onSetFullscreen: (Boolean) -> Unit,
        onLaunchExternal: (String, String) -> Unit
    ) {
        when (val action = VoiceCommandProcessor.parse(rawSpeech)) {
            is VoiceAction.OpenScreen -> {
                onOpenScreen(action.screen)
                emitMessage("Açılıyor: $rawSpeech")
            }
            VoiceAction.StopPlayback -> {
                stopPlayback()
                onSetFullscreen(false)
                emitMessage("Yayın durduruldu")
            }
            VoiceAction.PausePlayback -> {
                runCatching { playerEngine.exoPlayer.pause() }
                emitMessage("Yayın duraklatıldı")
            }
            VoiceAction.ResumePlayback -> {
                if (telemetry.value.url.isNotBlank()) {
                    runCatching { playerEngine.exoPlayer.play() }
                } else {
                    resumeLastPlayedStream { onSetFullscreen(true) }
                }
            }
            VoiceAction.EnterFullscreen -> {
                if (telemetry.value.url.isNotBlank()) onSetFullscreen(true)
            }
            VoiceAction.ExitFullscreen -> onSetFullscreen(false)
            VoiceAction.Mute -> {
                playerEngine.exoPlayer.volume = 0f
                emitMessage("Ses kapatıldı")
            }
            VoiceAction.Unmute -> {
                playerEngine.exoPlayer.volume = 1f
                emitMessage("Ses açıldı")
            }
            VoiceAction.NextChannel -> playAdjacentLiveChannel(1)
            VoiceAction.PreviousChannel -> playAdjacentLiveChannel(-1)
            VoiceAction.ToggleRecord -> toggleRecordCurrentStream()
            is VoiceAction.SearchAndPlay -> {
                val query = action.cleanedQuery
                if (query.isBlank()) {
                    emitMessage("Anlaşılamadı, tekrar söyleyin")
                    return
                }
                viewModelScope.launch {
                    val pid = activePlaylistId.value
                    var matches = repository.searchStreamsForVoice(pid, query)
                    // Try keyword fallback if full phrase had no hit
                    if (matches.isEmpty()) {
                        val parts = query.split(" ").filter { it.length >= 3 }.sortedByDescending { it.length }
                        for (part in parts) {
                            val found = repository.searchStreamsForVoice(pid, part)
                            if (found.isNotEmpty()) {
                                matches = found
                                break
                            }
                        }
                    }
                    if (matches.isEmpty()) {
                        when (action.preferredHint) {
                            StreamHint.VOD -> {
                                setVodSearch(query)
                                onOpenScreen(VoiceTargetScreen.VOD)
                            }
                            StreamHint.SERIES -> {
                                setSeriesSearch(query)
                                onOpenScreen(VoiceTargetScreen.SERIES)
                            }
                            else -> {
                                setLiveSearch(query)
                                onOpenScreen(VoiceTargetScreen.LIVE)
                            }
                        }
                        emitMessage("“$query” için eşleşme bulunamadı, arama kutusuna yazıldı")
                        return@launch
                    }

                    val best = matches.sortedBy { item ->
                        val typeRank = when (action.preferredHint) {
                            StreamHint.LIVE -> if (item.streamType == StreamType.LIVE) 0 else 1
                            StreamHint.VOD -> if (item.streamType == StreamType.VOD) 0 else 1
                            StreamHint.SERIES -> if (item.streamType == StreamType.SERIES) 0 else 1
                            StreamHint.ANY -> when (item.streamType) {
                                StreamType.LIVE -> 0
                                StreamType.VOD -> 1
                                StreamType.SERIES -> 2
                            }
                        }
                        val lowerName = item.name.lowercase()
                        val lowerQ = query.lowercase()
                        val matchRank = when {
                            lowerName == lowerQ -> 0
                            lowerName.startsWith(lowerQ) -> 1
                            lowerName.contains(lowerQ) -> 2
                            else -> 3
                        }
                        typeRank * 10 + matchRank
                    }.first()

                    when (best.streamType) {
                        StreamType.LIVE -> {
                            onOpenScreen(VoiceTargetScreen.LIVE)
                            playStreamItem(
                                item = best,
                                isLive = true,
                                onOpenPlayer = { onSetFullscreen(true) },
                                onLaunchExternal = onLaunchExternal
                            )
                            emitMessage("Açılıyor: ${best.name}")
                        }
                        StreamType.VOD -> {
                            onOpenScreen(VoiceTargetScreen.VOD)
                            playStreamItem(
                                item = best,
                                isLive = false,
                                onOpenPlayer = { onSetFullscreen(true) },
                                onLaunchExternal = onLaunchExternal
                            )
                            emitMessage("Açılıyor: ${best.name}")
                        }
                        StreamType.SERIES -> {
                            onOpenScreen(VoiceTargetScreen.SERIES)
                            val looksLikeDirectUrl = best.streamUrl.startsWith("http://", true) || best.streamUrl.startsWith("https://", true)
                            if (looksLikeDirectUrl) {
                                playStreamItem(
                                    item = best,
                                    isLive = false,
                                    onOpenPlayer = { onSetFullscreen(true) },
                                    onLaunchExternal = onLaunchExternal
                                )
                                emitMessage("Açılıyor: ${best.name}")
                            } else {
                                openSeriesCard(
                                    GroupedSeriesCard(
                                        key = best.name.lowercase(),
                                        seriesTitle = best.name,
                                        representative = best,
                                        seasonCount = 0,
                                        episodeCount = 0,
                                        isXtreamSeries = true,
                                        episodes = emptyList()
                                    )
                                )
                                emitMessage("Dizi açılıyor: ${best.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    fun stopPlayback() {
        playerEngine.stop()
    }

    fun toggleFavorite(stream: StreamItemEntity) {
        viewModelScope.launch(Dispatchers.IO) { repository.toggleFavorite(stream) }
    }

    fun cancelSync() {
        syncJob?.cancel()
        syncJob = null
        _isSyncing.value = false
        _syncProgress.value = SyncProgress()
    }

    fun addM3uPlaylist(name: String, url: String, onSuccess: () -> Unit) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            _syncProgress.value = SyncProgress(stage = "Bağlanılıyor...")
            try {
                val playlist = repository.addAndSyncM3u(name, url) { progress ->
                    _syncProgress.value = progress
                }
                val total = playlist.liveCount + playlist.vodCount + playlist.seriesCount
                clearFilters()
                refreshPanelInfo()
                if (playlist.epgUrl.isNotBlank()) {
                    launch(Dispatchers.IO) { runCatching { repository.syncXmltvEpg(playlist.id, playlist.epgUrl) } }
                }
                _snackbarEvents.emit("${playlist.name}: $total içerik yüklendi")
                onSuccess()
            } catch (ce: CancellationException) {
                _snackbarEvents.emit("Yükleme iptal edildi")
                throw ce
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "M3U listesi eklenemedi"
            } finally {
                _isSyncing.value = false
                _syncProgress.value = SyncProgress()
            }
        }
    }

    fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            _syncProgress.value = SyncProgress(stage = "Bağlanılıyor...")
            try {
                val playlist = repository.addAndSyncXtream(name, serverUrl, username, password) { progress ->
                    _syncProgress.value = progress
                }
                val total = playlist.liveCount + playlist.vodCount + playlist.seriesCount
                clearFilters()
                refreshPanelInfo()
                _snackbarEvents.emit("${playlist.name}: $total içerik yüklendi")
                onSuccess()
            } catch (ce: CancellationException) {
                _snackbarEvents.emit("Yükleme iptal edildi")
                throw ce
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Xtream girişi başarısız"
            } finally {
                _isSyncing.value = false
                _syncProgress.value = SyncProgress()
            }
        }
    }

    fun addStalkerPlaylist(name: String, portalUrl: String, mac: String, onSuccess: () -> Unit) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            _syncProgress.value = SyncProgress(stage = "Portala bağlanılıyor...")
            try {
                val playlist = repository.addAndSyncStalker(name, portalUrl, mac) { progress ->
                    _syncProgress.value = progress
                }
                clearFilters()
                refreshPanelInfo()
                _snackbarEvents.emit("${playlist.name}: ${playlist.liveCount} kanal yüklendi")
                onSuccess()
            } catch (ce: CancellationException) {
                _snackbarEvents.emit("Yükleme iptal edildi")
                throw ce
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Stalker bağlantısı başarısız"
            } finally {
                _isSyncing.value = false
                _syncProgress.value = SyncProgress()
            }
        }
    }

    fun importPlaylistFromQr(payload: ImportedPlaylistPayload, onSuccess: () -> Unit = {}) {
        when (payload.type) {
            PlaylistType.M3U -> addM3uPlaylist(
                name = payload.name,
                url = payload.url,
                onSuccess = onSuccess
            )
            PlaylistType.XTREAM -> addXtreamPlaylist(
                name = payload.name,
                serverUrl = payload.url,
                username = payload.username,
                password = payload.password,
                onSuccess = onSuccess
            )
            PlaylistType.STALKER -> addStalkerPlaylist(
                name = payload.name,
                portalUrl = payload.url,
                mac = payload.mac,
                onSuccess = onSuccess
            )
        }
    }

    suspend fun pingTv(baseUrl: String): Result<Unit> = repository.pingTv(baseUrl)

    suspend fun sendPlaylistToTv(
        baseUrl: String,
        token: String,
        payload: ImportedPlaylistPayload
    ): Result<String> = repository.sendPlaylistToTv(baseUrl, token, payload)

    fun activatePlaylist(playlist: PlaylistEntity, onActivated: () -> Unit) {
        viewModelScope.launch {
            repository.setActivePlaylistId(playlist.id)
            clearFilters()
            refreshPanelInfo()
            onActivated()
        }
    }

    fun refreshPlaylist(playlist: PlaylistEntity) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            _syncProgress.value = SyncProgress(stage = "Güncelleniyor...")
            try {
                val updated = repository.refreshPlaylist(playlist.id) { progress ->
                    _syncProgress.value = progress
                }
                refreshPanelInfo()
                _snackbarEvents.emit("${updated.name} güncellendi")
            } catch (ce: CancellationException) {
                _snackbarEvents.emit("Güncelleme iptal edildi")
                throw ce
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Liste yenilenemedi"
            } finally {
                _isSyncing.value = false
                _syncProgress.value = SyncProgress()
            }
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePlaylist(playlist.id)
            if (activePlaylistId.value == playlist.id) {
                runCatching { repository.clearLastPlayedStream() }
                launch(Dispatchers.Main) { playerEngine.stop() }
                _panelDetails.value = null
            }
            _snackbarEvents.emit("${playlist.name} silindi")
        }
    }

    fun clearSyncError() {
        _syncError.value = null
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(lang) }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { repository.setAspectRatio(mode) }
    }

    fun cycleAspectRatio() {
        val values = AspectRatioMode.entries
        val next = values[(preferences.value.aspectRatio.ordinal + 1) % values.size]
        setAspectRatio(next)
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { repository.setAccentTheme(theme) }
    }

    fun setUserAgentProfile(profile: UserAgentProfile, customValue: String = "") {
        val ua = profile.resolve(customValue)
        playerEngine.globalUserAgent = ua
        repository.updateGlobalUserAgent(ua)
        viewModelScope.launch {
            repository.setUserAgentProfile(profile, customValue)
            _snackbarEvents.emit("User-Agent güncellendi: ${profile.labelTr}")
        }
    }

    fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { repository.updatePrefs(transform) }
    }

    fun resetSettingsKeepingAccount() {
        viewModelScope.launch {
            repository.resetSettingsKeepingAccount()
            _snackbarEvents.emit("Ayarlar sıfırlandı (listeniz ve dil korundu)")
        }
    }

    fun clearErrorLogs() {
        ErrorLogStore.clear()
        viewModelScope.launch { _snackbarEvents.emit("Sorun kaydı temizlendi") }
    }

    fun unlockParentalWithPin(pin: String): Boolean {
        val saved = preferences.value.parentalPin
        return if (saved.isNotBlank() && saved == pin) {
            _parentalUnlocked.value = true
            true
        } else {
            false
        }
    }

    fun setParentalPin(enabled: Boolean, pin: String) {
        viewModelScope.launch {
            repository.updatePrefs {
                it.copy(
                    parentalEnabled = enabled && pin.isNotBlank(),
                    parentalPin = pin
                )
            }
            if (enabled) _parentalUnlocked.value = false
            _snackbarEvents.emit(if (enabled) "Ebeveyn kilidi aktif edildi" else "Ebeveyn kilidi kapatıldı")
        }
    }

    fun refreshWeather() {
        val cityId = preferences.value.weatherCityId
        if (cityId.isBlank()) return
        viewModelScope.launch {
            repository.fetchWeather(cityId).onSuccess { _weatherInfo.value = it }
        }
    }

    fun loadRadioStations(countryCode: String?, tag: String?, query: String?) {
        viewModelScope.launch {
            _radioLoading.value = true
            _radioError.value = null
            repository.fetchRadioStations(countryCode, tag, query)
                .onSuccess { list -> _radioStations.value = list }
                .onFailure { err -> _radioError.value = err.message ?: "Radyolar yüklenemedi" }
            _radioLoading.value = false
        }
    }

    fun playRadioStation(station: RadioStation) {
        playerEngine.playStream(
            streamId = -station.id.hashCode().toLong().coerceAtLeast(1L),
            title = station.name,
            url = station.streamUrl,
            isLive = true
        )
    }

    fun refreshSuperLig() {
        viewModelScope.launch {
            _superLigLoading.value = true
            _superLigError.value = null
            repository.fetchSuperLigData()
                .onSuccess { d -> _superLigData.value = d }
                .onFailure { err -> _superLigError.value = err.message ?: "Süper Lig verileri alınamadı" }
            _superLigLoading.value = false
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        playerEngine.selectAudioTrack(option)
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        playerEngine.selectSubtitleTrack(option)
    }

    fun refreshPanelInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val pid = activePlaylistId.value
            if (pid <= 0L) {
                _panelDetails.value = null
                _panelLoading.value = false
                return@launch
            }
            _panelLoading.value = true
            // Show local cached fields immediately, then refresh all live server/account fields
            _panelDetails.value = repository.getPanelDetails(pid, fetchLive = false)
            _panelDetails.value = repository.getPanelDetails(pid, fetchLive = true)
            _panelLoading.value = false
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSize.value = repository.calculateCacheSizeMb()
        }
    }

    fun clearCache(doneMessage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSize.value = repository.clearCache()
            _snackbarEvents.emit(doneMessage)
        }
    }

    private fun clearFilters() {
        liveCategory.value = ""
        liveSearch.value = ""
        liveFavoritesOnly.value = false
        liveLimit.value = PAGE_SIZE
        vodCategory.value = ""
        vodSearch.value = ""
        vodFavoritesOnly.value = false
        vodLimit.value = PAGE_SIZE
        seriesCategory.value = ""
        seriesSearch.value = ""
        seriesFavoritesOnly.value = false
        seriesDisplayLimit.value = PAGE_SIZE
    }

    private data class FilterExecution(
        val params: FilterParams,
        val hidden: Set<String>,
        val parentalLocked: Boolean
    )

    private fun isAdultCategory(name: String): Boolean {
        val low = name.lowercase()
        return low.contains("adult") || low.contains("18+") || low.contains("xxx") ||
            low.contains("erotik") || low.contains("porno") || low.contains("yetişkin") ||
            low.contains("yetiskin") || low.contains("sex") || low.contains("+18")
    }

    private data class FilterParams(
        val playlistId: Long,
        val category: String,
        val favoritesOnly: Boolean,
        val query: String,
        val limit: Int,
        val sortMode: SortMode
    )

    class Factory(
        private val repository: IptvRepository,
        private val playerEngine: TrioPlayerEngine,
        private val mediaManager: StreamMediaManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TrioViewModel(repository, playerEngine, mediaManager) as T
        }
    }

    companion object {
        const val PAGE_SIZE = 200
        const val SERIES_RAW_FETCH_LIMIT = 15_000
    }
}
