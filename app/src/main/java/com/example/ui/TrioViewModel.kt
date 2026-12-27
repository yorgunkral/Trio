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
import com.example.data.local.UserPreferences
import com.example.data.repository.IptvRepository
import com.example.player.PlayerTelemetry
import com.example.player.TrackOption
import com.example.player.TrioPlayerEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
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

    private val vodCategory = MutableStateFlow("")
    private val vodFavoritesOnly = MutableStateFlow(false)
    private val vodSearch = MutableStateFlow("")

    private val seriesCategory = MutableStateFlow("")
    private val seriesFavoritesOnly = MutableStateFlow(false)
    private val seriesSearch = MutableStateFlow("")

    val selectedLiveCategory: StateFlow<String> = liveCategory.asStateFlow()
    val isLiveFavoritesOnly: StateFlow<Boolean> = liveFavoritesOnly.asStateFlow()
    val liveSearchQuery: StateFlow<String> = liveSearch.asStateFlow()

    val selectedVodCategory: StateFlow<String> = vodCategory.asStateFlow()
    val isVodFavoritesOnly: StateFlow<Boolean> = vodFavoritesOnly.asStateFlow()
    val vodSearchQuery: StateFlow<String> = vodSearch.asStateFlow()

    val selectedSeriesCategory: StateFlow<String> = seriesCategory.asStateFlow()
    val isSeriesFavoritesOnly: StateFlow<Boolean> = seriesFavoritesOnly.asStateFlow()
    val seriesSearchQuery: StateFlow<String> = seriesSearch.asStateFlow()

    val liveStreams: StateFlow<List<StreamItemEntity>> = combine(
        activePlaylistId, liveCategory, liveFavoritesOnly, liveSearch
    ) { pid, cat, fav, q -> FilterParams(pid, cat, fav, q) }
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.LIVE, f.category, f.favoritesOnly, f.query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodStreams: StateFlow<List<StreamItemEntity>> = combine(
        activePlaylistId, vodCategory, vodFavoritesOnly, vodSearch
    ) { pid, cat, fav, q -> FilterParams(pid, cat, fav, q) }
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.VOD, f.category, f.favoritesOnly, f.query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesStreams: StateFlow<List<StreamItemEntity>> = combine(
        activePlaylistId, seriesCategory, seriesFavoritesOnly, seriesSearch
    ) { pid, cat, fav, q -> FilterParams(pid, cat, fav, q) }
        .flatMapLatest { f ->
            if (f.playlistId <= 0L) flowOf(emptyList())
            else repository.observeStreams(f.playlistId, StreamType.SERIES, f.category, f.favoritesOnly, f.query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.VOD)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesCategories: StateFlow<List<CategoryCount>> = activePlaylistId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(emptyList())
            else repository.observeCategories(pid, StreamType.SERIES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.LIVE) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val vodTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.VOD) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val seriesTotalCount: StateFlow<Int> = activePlaylistId
        .flatMapLatest { pid -> if (pid <= 0L) flowOf(0) else repository.observeCount(pid, StreamType.SERIES) }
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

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

    init {
        refreshCacheSize()
    }

    fun setLiveCategory(category: String) { liveCategory.value = category }
    fun toggleLiveFavoritesOnly() { liveFavoritesOnly.value = !liveFavoritesOnly.value }
    fun setLiveSearch(q: String) { liveSearch.value = q }

    fun setVodCategory(category: String) { vodCategory.value = category }
    fun toggleVodFavoritesOnly() { vodFavoritesOnly.value = !vodFavoritesOnly.value }
    fun setVodSearch(q: String) { vodSearch.value = q }

    fun setSeriesCategory(category: String) { seriesCategory.value = category }
    fun toggleSeriesFavoritesOnly() { seriesFavoritesOnly.value = !seriesFavoritesOnly.value }
    fun setSeriesSearch(q: String) { seriesSearch.value = q }

    fun playStreamItem(item: StreamItemEntity, isLive: Boolean) {
        viewModelScope.launch {
            try {
                val playableUrl = repository.resolvePlayableUrl(item)
                playerEngine.playStream(
                    streamId = item.id,
                    title = item.name,
                    url = playableUrl,
                    isLive = isLive,
                    userAgent = item.userAgent,
                    referrer = item.referrer
                )
                repository.markPlayed(item.id)
                if (isLive) {
                    launch { runCatching { repository.fetchShortEpgForChannel(item) } }
                }
            } catch (t: Throwable) {
                _snackbarEvents.emit(t.message ?: "Yayın açılamadı")
            }
        }
    }

    fun openSeries(series: StreamItemEntity) {
        _selectedSeries.value = series
        _episodes.value = emptyList()
        _episodesLoading.value = true
        viewModelScope.launch {
            try {
                val list = repository.fetchSeriesEpisodes(series)
                if (list.isEmpty() && series.streamUrl.isNotBlank()) {
                    // Direct M3U series item fallback
                    _selectedSeries.value = null
                    playStreamItem(series, isLive = false)
                } else {
                    _episodes.value = list
                }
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

    fun playEpisode(series: StreamItemEntity, episode: SeriesEpisode) {
        _selectedSeries.value = null
        playerEngine.playStream(
            streamId = series.id,
            title = "${series.name} · S${episode.seasonNumber}E${episode.episodeNumber} ${episode.title}",
            url = episode.streamUrl,
            isLive = false
        )
    }

    fun toggleFavorite(stream: StreamItemEntity) {
        viewModelScope.launch { repository.toggleFavorite(stream) }
    }

    fun addM3uPlaylist(name: String, url: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            try {
                val playlist = repository.addAndSyncM3u(name, url)
                val total = playlist.liveCount + playlist.vodCount + playlist.seriesCount
                clearFilters()
                refreshPanelInfo()
                if (playlist.epgUrl.isNotBlank()) {
                    launch { runCatching { repository.syncXmltvEpg(playlist.id, playlist.epgUrl) } }
                }
                _snackbarEvents.emit("${playlist.name}: $total içerik yüklendi")
                onSuccess()
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "M3U listesi eklenemedi"
            } finally {
                _isSyncing.value = false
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
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            try {
                val playlist = repository.addAndSyncXtream(name, serverUrl, username, password)
                val total = playlist.liveCount + playlist.vodCount + playlist.seriesCount
                clearFilters()
                refreshPanelInfo()
                _snackbarEvents.emit("${playlist.name}: $total içerik yüklendi")
                onSuccess()
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Xtream girişi başarısız"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun addStalkerPlaylist(name: String, portalUrl: String, mac: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            try {
                val playlist = repository.addAndSyncStalker(name, portalUrl, mac)
                clearFilters()
                refreshPanelInfo()
                _snackbarEvents.emit("${playlist.name}: ${playlist.liveCount} kanal yüklendi")
                onSuccess()
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Stalker bağlantısı başarısız"
            } finally {
                _isSyncing.value = false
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
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            try {
                val updated = repository.refreshPlaylist(playlist.id)
                refreshPanelInfo()
                _snackbarEvents.emit("${updated.name} güncellendi")
            } catch (t: Throwable) {
                _syncError.value = t.message ?: "Liste yenilenemedi"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (activePlaylistId.value == playlist.id) {
                playerEngine.stop()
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
        viewModelScope.launch {
            val pid = activePlaylistId.value
            _panelDetails.value = if (pid > 0L) repository.getPanelDetails(pid) else null
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSize.value = repository.calculateCacheSizeMb()
        }
    }

    fun clearCache(doneMessage: String) {
        viewModelScope.launch {
            _cacheSize.value = repository.clearCache()
            _snackbarEvents.emit(doneMessage)
        }
    }

    private fun clearFilters() {
        liveCategory.value = ""
        liveSearch.value = ""
        liveFavoritesOnly.value = false
        vodCategory.value = ""
        vodSearch.value = ""
        vodFavoritesOnly.value = false
        seriesCategory.value = ""
        seriesSearch.value = ""
        seriesFavoritesOnly.value = false
    }

    private data class FilterParams(
        val playlistId: Long,
        val category: String,
        val favoritesOnly: Boolean,
        val query: String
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
}
