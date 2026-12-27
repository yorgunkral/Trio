package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccentTheme
import com.example.data.local.AppLanguage
import com.example.data.local.AspectRatioMode
import com.example.data.local.CategoryCount
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PanelDetails
import com.example.data.local.PlaylistEntity
import com.example.data.local.SeriesEpisode
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.local.SyncProgress
import com.example.data.local.UserPreferences
import com.example.data.remote.GroupedSeriesCard
import com.example.data.remote.SeriesGrouper
import com.example.data.repository.IptvRepository
import com.example.player.PlayerTelemetry
import com.example.player.TrackOption
import com.example.player.TrioPlayerEngine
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
    val playerEngine: TrioPlayerEngine
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val telemetry: StateFlow<PlayerTelemetry> = playerEngine.telemetry

    val activePlaylistId: StateFlow<Long> = combine(preferences, playlists) { p, list ->
        if (list.any { it.id == p.activePlaylistId }) p.activePlaylistId
        else list.firstOrNull()?.id ?: -1L
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1L)

    // Filter state per stream type
    private val liveCategory = MutableStateFlow("")
    private val liveFavoritesOnly = MutableStateFlow(false)
    private val liveSearch = MutableStateFlow("")
    private val liveLimit = MutableStateFlow(PAGE_SIZE)

    private val vodCategory = MutableStateFlow("")
    private val vodFavoritesOnly = MutableStateFlow(false)
    private val vodSearch = MutableStateFlow("")
    private val vodSortAlpha = MutableStateFlow(true)
    private val vodLimit = MutableStateFlow(PAGE_SIZE)

    private val seriesCategory = MutableStateFlow("")
    private val seriesFavoritesOnly = MutableStateFlow(false)
    private val seriesSearch = MutableStateFlow("")
    private val seriesSortAlpha = MutableStateFlow(true)
    private val seriesRawLimit = MutableStateFlow(SERIES_RAW_FETCH_LIMIT)
    private val seriesDisplayLimit = MutableStateFlow(PAGE_SIZE)

    val selectedLiveCategory: StateFlow<String> = liveCategory.asStateFlow()
    val isLiveFavoritesOnly: StateFlow<Boolean> = liveFavoritesOnly.asStateFlow()
    val liveSearchQuery: StateFlow<String> = liveSearch.asStateFlow()

    val selectedVodCategory: StateFlow<String> = vodCategory.asStateFlow()
    val isVodFavoritesOnly: StateFlow<Boolean> = vodFavoritesOnly.asStateFlow()
    val vodSearchQuery: StateFlow<String> = vodSearch.asStateFlow()
    val isVodSortAlpha: StateFlow<Boolean> = vodSortAlpha.asStateFlow()

    val selectedSeriesCategory: StateFlow<String> = seriesCategory.asStateFlow()
    val isSeriesFavoritesOnly: StateFlow<Boolean> = seriesFavoritesOnly.asStateFlow()
    val seriesSearchQuery: StateFlow<String> = seriesSearch.asStateFlow()
    val isSeriesSortAlpha: StateFlow<Boolean> = seriesSortAlpha.asStateFlow()

    val liveStreams: StateFlow<List<StreamItemEntity>> = combine(
        activePlaylistId,
        liveCategory,
        liveFavoritesOnly,
        liveSearch.debounce(160L),
        liveLimit
    ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, false) }
        .distinctUntilChanged()
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.LIVE, f.category, f.favoritesOnly, f.query, f.limit, false)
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
        ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, true) },
        vodSortAlpha
    ) { params, sortAlpha -> params.copy(sortAlpha = sortAlpha) }
        .distinctUntilChanged()
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.VOD, f.category, f.favoritesOnly, f.query, f.limit, f.sortAlpha)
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
        ) { pid, cat, fav, q, lim -> FilterParams(pid, cat, fav, q.trim(), lim, true) },
        seriesSortAlpha
    ) { params, sortAlpha -> params.copy(sortAlpha = sortAlpha) }
        .distinctUntilChanged()
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeSeriesRaw(f.playlistId, f.category, f.favoritesOnly, f.query, f.limit)
                .map { rawItems -> SeriesGrouper.groupSeries(rawItems, f.sortAlpha) }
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

    val liveCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.LIVE)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.VOD)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.SERIES)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private val _selectedSeries = MutableStateFlow<StreamItemEntity?>(null)
    val selectedSeries: StateFlow<StreamItemEntity?> = _selectedSeries.asStateFlow()

    private val _episodes = MutableStateFlow<List<SeriesEpisode>>(emptyList())
    val episodes: StateFlow<List<SeriesEpisode>> = _episodes.asStateFlow()

    private val _episodesLoading = MutableStateFlow(false)
    val episodesLoading: StateFlow<Boolean> = _episodesLoading.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var syncJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.cleanupIncompletePlaylists() }
            runCatching { repository.reclassifyExistingM3uPlaylists() }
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

    fun setVodCategory(category: String) {
        vodCategory.value = category
        vodLimit.value = PAGE_SIZE
    }

    fun toggleVodFavoritesOnly() {
        vodFavoritesOnly.value = !vodFavoritesOnly.value
        vodLimit.value = PAGE_SIZE
    }

    fun toggleVodSortAlpha() {
        vodSortAlpha.value = !vodSortAlpha.value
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

    fun toggleSeriesSortAlpha() {
        seriesSortAlpha.value = !seriesSortAlpha.value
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
        onOpenPlayer: () -> Unit = {}
    ) {
        if (!item.streamUrl.startsWith("stalker://")) {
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
                launch(Dispatchers.IO) { runCatching { repository.markPlayed(item.id) } }
            } catch (t: Throwable) {
                _snackbarEvents.emit(t.message ?: "Yayın açılamadı")
            }
        }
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
        onOpenPlayer: () -> Unit = {}
    ) {
        _selectedSeries.value = null
        playerEngine.playStream(
            streamId = series.id,
            title = "${series.name} · S${episode.seasonNumber}E${episode.episodeNumber} ${episode.title}",
            url = episode.streamUrl,
            isLive = false
        )
        onOpenPlayer()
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

    fun selectAudioTrack(option: TrackOption) {
        playerEngine.selectAudioTrack(option)
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        playerEngine.selectSubtitleTrack(option)
    }

    fun refreshPanelInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val pid = activePlaylistId.value
            _panelDetails.value = if (pid > 0L) repository.getPanelDetails(pid) else null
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

    private data class FilterParams(
        val playlistId: Long,
        val category: String,
        val favoritesOnly: Boolean,
        val query: String,
        val limit: Int,
        val sortAlpha: Boolean
    )

    class Factory(
        private val repository: IptvRepository,
        private val playerEngine: TrioPlayerEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TrioViewModel(repository, playerEngine) as T
        }
    }

    companion object {
        const val PAGE_SIZE = 200
        const val SERIES_RAW_FETCH_LIMIT = 15_000
    }
}
