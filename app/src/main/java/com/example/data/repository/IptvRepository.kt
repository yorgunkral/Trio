package com.example.data.repository

import android.content.Context
import coil.Coil
import com.example.data.local.AccentTheme
import com.example.data.local.AppLanguage
import com.example.data.local.AspectRatioMode
import com.example.data.local.CategoryCount
import com.example.data.local.EpgDao
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PanelDetails
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.PreferencesManager
import com.example.data.local.SeriesEpisode
import com.example.data.local.SortMode
import com.example.data.local.StreamDao
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.local.SyncProgress
import com.example.data.local.TrioDatabase
import com.example.data.local.UserAgentProfile
import com.example.data.local.UserPreferences
import com.example.data.remote.ImportedPlaylistPayload
import com.example.data.remote.M3uParser
import com.example.data.remote.QrTransferClient
import com.example.data.remote.RadioClient
import com.example.data.remote.RadioStation
import com.example.data.remote.StalkerClient
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.remote.SuperLigClient
import com.example.data.remote.SuperLigData
import com.example.data.remote.WeatherClient
import com.example.data.remote.WeatherInfo
import com.example.data.remote.XmltvParser
import com.example.data.remote.XtreamClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale

class IptvRepository(
    private val context: Context,
    private val database: TrioDatabase,
    private val playlistDao: PlaylistDao,
    private val streamDao: StreamDao,
    private val epgDao: EpgDao,
    private val prefs: PreferencesManager,
    private val httpClient: OkHttpClient
) {
    private val xtreamClient = XtreamClient(httpClient)
    private val stalkerClient = StalkerClient(httpClient)
    private val radioClient = RadioClient(httpClient)
    private val superLigClient = SuperLigClient(httpClient)
    private val weatherClient = WeatherClient(httpClient)

    @Volatile
    private var activeUserAgent: String = "TrioTV/3.2 (Linux; Android) ExoPlayerLib/1.5.1"

    fun updateGlobalUserAgent(ua: String) {
        val clean = ua.trim().ifBlank { "TrioTV/3.2 (Linux; Android) ExoPlayerLib/1.5.1" }
        activeUserAgent = clean
        xtreamClient.globalUserAgent = clean
        stalkerClient.globalUserAgent = clean
    }

    val preferencesFlow: Flow<UserPreferences> = prefs.preferencesFlow
    val playlistsFlow: Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    fun observeStreams(
        playlistId: Long,
        streamType: StreamType,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int,
        sortMode: SortMode = SortMode.DEFAULT
    ): Flow<List<StreamItemEntity>> = when (sortMode) {
        SortMode.AZ -> streamDao.observeFilteredAlphaLimited(
            playlistId = playlistId,
            streamType = streamType,
            category = category,
            favoritesOnly = favoritesOnly,
            query = query,
            limit = limit
        )
        SortMode.ZA -> streamDao.observeFilteredAlphaDescLimited(
            playlistId = playlistId,
            streamType = streamType,
            category = category,
            favoritesOnly = favoritesOnly,
            query = query,
            limit = limit
        )
        SortMode.DEFAULT -> streamDao.observeFilteredLimited(
            playlistId = playlistId,
            streamType = streamType,
            category = category,
            favoritesOnly = favoritesOnly,
            query = query,
            limit = limit
        )
    }

    fun observeSeriesRaw(
        playlistId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<StreamItemEntity>> = streamDao.observeSeriesRawLimited(
        playlistId = playlistId,
        category = category,
        favoritesOnly = favoritesOnly,
        query = query,
        limit = limit
    )

    fun observeCategories(playlistId: Long, streamType: StreamType): Flow<List<CategoryCount>> =
        streamDao.observeCategories(playlistId, streamType)

    fun observeCount(playlistId: Long, streamType: StreamType): Flow<Int> =
        streamDao.observeCount(playlistId, streamType)

    fun observeUpcomingEpg(playlistId: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeUpcoming(playlistId, System.currentTimeMillis() - 3 * 60_000L)

    suspend fun cleanupIncompletePlaylists() = withContext(Dispatchers.IO) {
        playlistDao.deleteIncomplete()
    }

    suspend fun reclassifyExistingM3uPlaylists() = withContext(Dispatchers.IO) {
        var anyChanged = false
        val db = database.openHelper.readableDatabase
        val m3uIds = ArrayList<Long>()
        db.query("SELECT id FROM playlists WHERE isReady = 1 AND type = 'M3U'").use { cursor ->
            while (cursor.moveToNext()) {
                m3uIds.add(cursor.getLong(0))
            }
        }
        for (pid in m3uIds) {
            val counts = database.reclassifyM3uStreams(pid) ?: continue
            val existing = playlistDao.getById(pid) ?: continue
            playlistDao.update(
                existing.copy(
                    liveCount = counts.first,
                    vodCount = counts.second,
                    seriesCount = counts.third
                )
            )
            anyChanged = true
        }
        if (anyChanged) {
            database.notifyStreamsChanged()
        }
    }

    suspend fun setActivePlaylistId(id: Long) = prefs.setActivePlaylistId(id)
    suspend fun setLanguage(lang: AppLanguage) = prefs.setLanguage(lang)
    suspend fun setAspectRatio(mode: AspectRatioMode) = prefs.setAspectRatio(mode)
    suspend fun setAccentTheme(theme: AccentTheme) = prefs.setAccentTheme(theme)

    suspend fun setUserAgentProfile(profile: UserAgentProfile, customValue: String = "") {
        prefs.setUserAgentProfile(profile, customValue)
        updateGlobalUserAgent(profile.resolve(customValue))
    }
    suspend fun setViewMode(type: StreamType, mode: com.example.data.local.ContentViewMode) =
        prefs.setViewMode(type, mode)
    suspend fun setCategoriesCompact(compact: Boolean) =
        prefs.setCategoriesCompact(compact)
    suspend fun setSortMode(type: StreamType, mode: SortMode) =
        prefs.setSortMode(type, mode)
    suspend fun updatePrefs(transform: (UserPreferences) -> UserPreferences) =
        prefs.updatePrefs(transform)
    suspend fun resetSettingsKeepingAccount() =
        prefs.resetSettingsKeepingAccount()
    fun isOnCellular(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }
    suspend fun updateCategoryConfig(
        playlistId: Long,
        streamType: StreamType,
        transform: (com.example.data.local.CategoryConfig) -> com.example.data.local.CategoryConfig
    ) = prefs.updateCategoryConfig(playlistId, streamType, transform)

    suspend fun toggleFavorite(stream: StreamItemEntity) {
        streamDao.setFavorite(stream.id, !stream.isFavorite)
    }

    suspend fun markPlayed(streamId: Long) {
        streamDao.updateLastPlayed(streamId, System.currentTimeMillis())
        prefs.setLastLiveStreamId(streamId)
    }

    suspend fun saveLastPlayedStream(
        streamId: Long,
        title: String,
        url: String,
        isLive: Boolean,
        userAgent: String,
        referrer: String
    ) = prefs.saveLastPlayedStream(streamId, title, url, isLive, userAgent, referrer)

    suspend fun clearLastPlayedStream() = prefs.clearLastPlayedStream()

    suspend fun searchStreamsForVoice(playlistId: Long, query: String): List<StreamItemEntity> =
        withContext(Dispatchers.IO) {
            if (playlistId <= 0L || query.isBlank()) return@withContext emptyList()
            streamDao.searchByName(playlistId, query.trim(), 60)
        }

    suspend fun searchStreamsForVoiceNormalized(
        playlistId: Long,
        compactTerms: List<String>,
        rawTokens: List<String>
    ): List<StreamItemEntity> = withContext(Dispatchers.IO) {
        if (playlistId <= 0L) return@withContext emptyList()
        val found = LinkedHashMap<Long, StreamItemEntity>()
        for (term in compactTerms.distinct()) {
            if (term.length < 2) continue
            for (item in streamDao.searchNormalized(playlistId, term, 120)) {
                found.putIfAbsent(item.id, item)
            }
        }
        if (found.isEmpty()) {
            for (tok in rawTokens.distinct()) {
                if (tok.length < 3) continue
                for (item in streamDao.searchByName(playlistId, tok, 80)) {
                    found.putIfAbsent(item.id, item)
                }
            }
        }
        found.values.toList()
    }

    suspend fun addAndSyncM3u(
        name: String,
        rawUrl: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val url = normalizeUrl(rawUrl)
        val xtreamCreds = extractXtreamCredsFromM3uUrl(url)
        if (xtreamCreds != null) {
            // Try official Xtream player_api.php first for 100% accurate Live / VOD / Series separation
            val upgraded = try {
                addAndSyncXtream(
                    name = name.trim().ifEmpty { "IPTV Listesi" },
                    serverUrl = xtreamCreds.baseUrl,
                    username = xtreamCreds.username,
                    password = xtreamCreds.password,
                    onProgress = onProgress
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            if (upgraded != null) {
                return@withContext upgraded
            }
        }

        // Insert with isReady = false so Room observers stay completely silent until sync finishes
        val playlistId = playlistDao.insert(
            PlaylistEntity(
                name = name.trim().ifEmpty { "M3U Listesi" },
                type = PlaylistType.M3U,
                url = url,
                isReady = false
            )
        )
        try {
            val synced = syncM3uInternal(playlistId, url, onProgress)
            prefs.setActivePlaylistId(playlistId)
            database.notifyStreamsChanged()
            synced
        } catch (ce: CancellationException) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw ce
        } catch (t: Throwable) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun addAndSyncXtream(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val baseUrl = normalizeUrl(serverUrl)
        onProgress(SyncProgress(stage = "Hesap doğrulanıyor..."))
        val account = xtreamClient.authenticate(baseUrl, username, password)
        val playlistId = playlistDao.insert(
            PlaylistEntity(
                name = name.trim().ifEmpty { "Xtream Listesi" },
                type = PlaylistType.XTREAM,
                url = account.serverUrl,
                username = username.trim(),
                password = password.trim(),
                epgUrl = account.epgUrl,
                panelStatus = account.status,
                panelExpDate = account.expDateFormatted,
                panelActiveCons = account.activeCons,
                panelMaxCons = account.maxCons,
                panelServerUrl = account.serverUrl,
                panelTimezone = account.timezone,
                isReady = false
            )
        )
        try {
            val synced = syncXtreamInternal(playlistId, account.serverUrl, username.trim(), password.trim(), onProgress)
            prefs.setActivePlaylistId(playlistId)
            database.notifyStreamsChanged()
            synced
        } catch (ce: CancellationException) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw ce
        } catch (t: Throwable) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun addAndSyncStalker(
        name: String,
        portalUrl: String,
        macAddress: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(portalUrl)
        onProgress(SyncProgress(stage = "Portala bağlanılıyor..."))
        val session = stalkerClient.handshake(normalizedUrl, macAddress)
        val playlistId = playlistDao.insert(
            PlaylistEntity(
                name = name.trim().ifEmpty { "Stalker Portal" },
                type = PlaylistType.STALKER,
                url = session.serverUrl,
                macAddress = session.macAddress,
                panelStatus = "Active",
                panelServerUrl = session.serverUrl,
                isReady = false
            )
        )
        try {
            onProgress(SyncProgress(stage = "Kanallar indiriliyor..."))
            val channels = stalkerClient.fetchLiveChannels(playlistId, session, emptySet())
            if (channels.isEmpty()) {
                throw IllegalStateException("Portalda aktif kanal bulunamadı")
            }
            streamDao.deleteByPlaylist(playlistId)
            database.bulkInsertStreams(channels)
            val updated = playlistDao.getById(playlistId)!!.copy(
                liveCount = channels.size,
                lastSyncedAt = System.currentTimeMillis(),
                isReady = true
            )
            playlistDao.update(updated)
            prefs.setActivePlaylistId(playlistId)
            database.notifyStreamsChanged()
            updated
        } catch (ce: CancellationException) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw ce
        } catch (t: Throwable) {
            streamDao.deleteByPlaylist(playlistId)
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun refreshPlaylist(
        playlistId: Long,
        onProgress: (SyncProgress) -> Unit = {}
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getById(playlistId)
            ?: throw IllegalStateException("Liste bulunamadı")
        val updated = when (playlist.type) {
            PlaylistType.M3U -> {
                val xtreamCreds = extractXtreamCredsFromM3uUrl(playlist.url)
                val upgraded = if (xtreamCreds != null) {
                    try {
                        onProgress(SyncProgress(stage = "Hesap doğrulanıyor..."))
                        val account = xtreamClient.authenticate(
                            xtreamCreds.baseUrl,
                            xtreamCreds.username,
                            xtreamCreds.password
                        )
                        val synced = syncXtreamInternal(
                            playlist.id,
                            account.serverUrl,
                            xtreamCreds.username,
                            xtreamCreds.password,
                            onProgress
                        )
                        val upgradedRow = synced.copy(
                            type = PlaylistType.XTREAM,
                            url = account.serverUrl,
                            username = xtreamCreds.username,
                            password = xtreamCreds.password,
                            epgUrl = account.epgUrl,
                            panelStatus = account.status,
                            panelExpDate = account.expDateFormatted,
                            panelActiveCons = account.activeCons,
                            panelMaxCons = account.maxCons,
                            panelServerUrl = account.serverUrl,
                            panelTimezone = account.timezone
                        )
                        playlistDao.update(upgradedRow)
                        upgradedRow
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                } else null
                upgraded ?: syncM3uInternal(playlist.id, playlist.url, onProgress)
            }
            PlaylistType.XTREAM -> {
                onProgress(SyncProgress(stage = "Hesap doğrulanıyor..."))
                val account = xtreamClient.authenticate(playlist.url, playlist.username, playlist.password)
                playlistDao.update(
                    playlist.copy(
                        panelStatus = account.status,
                        panelExpDate = account.expDateFormatted,
                        panelActiveCons = account.activeCons,
                        panelMaxCons = account.maxCons,
                        panelServerUrl = account.serverUrl,
                        panelTimezone = account.timezone,
                        epgUrl = account.epgUrl
                    )
                )
                syncXtreamInternal(playlist.id, account.serverUrl, playlist.username, playlist.password, onProgress)
            }
            PlaylistType.STALKER -> {
                val favs = streamDao.getFavoriteRemoteIds(playlist.id, StreamType.LIVE).toSet()
                val session = stalkerClient.handshake(playlist.url, playlist.macAddress)
                val channels = stalkerClient.fetchLiveChannels(playlist.id, session, favs)
                streamDao.deleteByPlaylistAndType(playlist.id, StreamType.LIVE)
                database.bulkInsertStreams(channels)
                val done = playlistDao.getById(playlist.id)!!.copy(
                    liveCount = channels.size,
                    lastSyncedAt = System.currentTimeMillis(),
                    isReady = true
                )
                playlistDao.update(done)
                done
            }
        }
        database.notifyStreamsChanged()
        updated
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        streamDao.deleteByPlaylist(playlistId)
        epgDao.deleteByPlaylist(playlistId)
        playlistDao.deleteById(playlistId)
    }

    suspend fun resolvePlayableUrl(stream: StreamItemEntity): String = withContext(Dispatchers.IO) {
        if (!stream.streamUrl.startsWith("stalker://")) {
            return@withContext stream.streamUrl
        }
        val playlist = playlistDao.getById(stream.playlistId)
            ?: throw IllegalStateException("Liste bulunamadı")
        val payload = stream.streamUrl.removePrefix("stalker://")
        val stalkerType = payload.substringBefore("|", "itv")
        val cmd = payload.substringAfter("|", "")
        stalkerClient.resolveStreamLink(playlist.url, playlist.macAddress, stalkerType, cmd)
    }

    suspend fun fetchSeriesEpisodes(stream: StreamItemEntity): List<SeriesEpisode> = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getById(stream.playlistId) ?: return@withContext emptyList()
        if (playlist.type != PlaylistType.XTREAM) return@withContext emptyList()
        xtreamClient.fetchSeriesEpisodes(
            rawServerUrl = playlist.url,
            username = playlist.username,
            password = playlist.password,
            seriesId = stream.remoteId
        )
    }

    suspend fun fetchShortEpgForChannel(stream: StreamItemEntity) = withContext(Dispatchers.IO) {
        if (stream.streamType != StreamType.LIVE) return@withContext
        val playlist = playlistDao.getById(stream.playlistId) ?: return@withContext
        if (playlist.type != PlaylistType.XTREAM) return@withContext
        val key = stream.tvgId.ifEmpty { stream.remoteId }
        val entries = xtreamClient.fetchShortEpg(
            playlistId = playlist.id,
            rawServerUrl = playlist.url,
            username = playlist.username,
            password = playlist.password,
            streamId = stream.remoteId,
            channelKey = key
        )
        if (entries.isNotEmpty()) {
            epgDao.deleteByChannel(playlist.id, key)
            epgDao.insertAll(entries)
        }
    }

    suspend fun syncXmltvEpg(playlistId: Long, epgUrl: String): Int = withContext(Dispatchers.IO) {
        if (epgUrl.isBlank()) return@withContext 0
        val request = Request.Builder()
            .url(epgUrl)
            .header("User-Agent", "TrioTV/3.2")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext 0
            val stream = response.body?.byteStream() ?: return@withContext 0
            epgDao.deleteExpired(System.currentTimeMillis() - 2 * 60 * 60 * 1000L)
            XmltvParser.parse(stream, playlistId) { batch ->
                epgDao.insertAll(batch)
            }
        }
    }

    suspend fun getPanelDetails(playlistId: Long, fetchLive: Boolean = true): PanelDetails? =
        withContext(Dispatchers.IO) {
            val p = playlistDao.getById(playlistId) ?: return@withContext null
            val liveCatLocal = runCatching { streamDao.countCategories(playlistId, StreamType.LIVE) }.getOrDefault(0)
            val vodCatLocal = runCatching { streamDao.countCategories(playlistId, StreamType.VOD) }.getOrDefault(0)
            val seriesCatLocal = runCatching { streamDao.countCategories(playlistId, StreamType.SERIES) }.getOrDefault(0)

            val baseDetails = PanelDetails(
                playlistName = p.name,
                type = p.type,
                serverUrl = p.panelServerUrl.ifEmpty { p.url },
                username = p.username.ifEmpty { p.macAddress },
                status = p.panelStatus.ifEmpty { "Active" },
                expDate = p.panelExpDate,
                activeCons = p.panelActiveCons,
                maxCons = p.panelMaxCons,
                timezone = p.panelTimezone,
                liveCount = p.liveCount,
                vodCount = p.vodCount,
                seriesCount = p.seriesCount,
                lastSyncedAt = p.lastSyncedAt,
                liveCategoriesCount = liveCatLocal,
                vodCategoriesCount = vodCatLocal,
                seriesCategoriesCount = seriesCatLocal,
                epgUrl = p.epgUrl,
                userAgentUsed = activeUserAgent
            )
            if (!fetchLive) return@withContext baseDetails

            val xtreamCreds = if (p.type == PlaylistType.XTREAM && p.username.isNotBlank() && p.password.isNotBlank()) {
                XtreamUrlCreds(p.url, p.username, p.password)
            } else if (p.type == PlaylistType.M3U) {
                extractXtreamCredsFromM3uUrl(p.url)
            } else {
                null
            }

            if (xtreamCreds != null) {
                return@withContext try {
                    val live = xtreamClient.fetchFullPanelData(
                        rawServerUrl = xtreamCreds.baseUrl,
                        username = xtreamCreds.username,
                        password = xtreamCreds.password
                    )
                    runCatching {
                        playlistDao.update(
                            p.copy(
                                panelStatus = live.status,
                                panelExpDate = live.expDateFormatted,
                                panelActiveCons = live.activeCons,
                                panelMaxCons = live.maxCons,
                                panelServerUrl = live.serverUrl,
                                panelTimezone = live.timezone
                            )
                        )
                    }
                    baseDetails.copy(
                        serverUrl = live.serverUrl,
                        username = xtreamCreds.username,
                        status = live.status,
                        expDate = live.expDateFormatted,
                        activeCons = live.activeCons,
                        maxCons = live.maxCons,
                        timezone = live.timezone,
                        auth = live.auth,
                        isTrial = live.isTrial,
                        createdAtDate = live.createdAtFormatted,
                        allowedFormats = live.allowedFormats,
                        message = live.message,
                        port = live.port,
                        httpsPort = live.httpsPort,
                        rtmpPort = live.rtmpPort,
                        serverProtocol = live.serverProtocol,
                        serverTimeNow = live.serverTimeNow,
                        epgUrl = live.epgUrl,
                        liveCategoriesCount = if (live.liveCategoriesCount > 0) live.liveCategoriesCount else liveCatLocal,
                        vodCategoriesCount = if (live.vodCategoriesCount > 0) live.vodCategoriesCount else vodCatLocal,
                        seriesCategoriesCount = if (live.seriesCategoriesCount > 0) live.seriesCategoriesCount else seriesCatLocal,
                        extraFields = live.extraFields,
                        fetchedLive = true,
                        fetchError = null
                    )
                } catch (t: Throwable) {
                    baseDetails.copy(
                        fetchedLive = false,
                        fetchError = t.message ?: "Canlı panel verisi alınamadı"
                    )
                }
            }

            if (p.type == PlaylistType.STALKER && p.macAddress.isNotBlank()) {
                return@withContext try {
                    val data = stalkerClient.fetchFullProfileData(p.url, p.macAddress)
                    val extras = data.entries.map { it.key to it.value }
                    baseDetails.copy(
                        status = data["status"] ?: data["account.status"] ?: baseDetails.status,
                        expDate = data["expire_billing_date"] ?: data["account.end_date"] ?: baseDetails.expDate,
                        timezone = data["default_timezone"] ?: baseDetails.timezone,
                        extraFields = extras,
                        fetchedLive = true,
                        fetchError = null
                    )
                } catch (t: Throwable) {
                    baseDetails.copy(
                        fetchedLive = false,
                        fetchError = t.message ?: "Stalker profil bilgisi alınamadı"
                    )
                }
            }

            baseDetails.copy(fetchedLive = true)
        }

    suspend fun calculateCacheSizeMb(): String = withContext(Dispatchers.IO) {
        val bytes = directorySize(context.cacheDir) + (context.externalCacheDir?.let { directorySize(it) } ?: 0L)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb < 0.1) "0 MB" else String.format(Locale.US, "%.1f MB", mb)
    }

    suspend fun clearCache(): String = withContext(Dispatchers.IO) {
        runCatching { Coil.imageLoader(context).memoryCache?.clear() }
        runCatching { Coil.imageLoader(context).diskCache?.clear() }
        deleteContents(context.cacheDir)
        context.externalCacheDir?.let { deleteContents(it) }
        epgDao.deleteExpired(System.currentTimeMillis() - 60 * 60 * 1000L)
        calculateCacheSizeMb()
    }

    private suspend fun syncM3uInternal(
        playlistId: Long,
        url: String,
        onProgress: (SyncProgress) -> Unit
    ): PlaylistEntity {
        val favUrls = streamDao.getFavoriteUrls(playlistId).toSet()
        onProgress(SyncProgress(stage = "Bağlanılıyor..."))
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", activeUserAgent)
            .header("Accept", "*/*")
            .header("Cache-Control", "no-cache")
            .build()

        val result = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("M3U listesi indirilemedi (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Boş yanıt alındı")
            streamDao.deleteByPlaylist(playlistId)
            M3uParser.parseStreaming(
                inputStream = body.byteStream(),
                playlistId = playlistId,
                favoriteUrls = favUrls,
                batchSize = 2500,
                onProgress = { bytes, count ->
                    onProgress(SyncProgress(bytesRead = bytes, itemsParsed = count, stage = "İndiriliyor..."))
                },
                onBatch = { batch ->
                    database.bulkInsertStreams(batch)
                }
            )
        }

        if (result.liveCount + result.vodCount + result.seriesCount == 0) {
            throw IllegalStateException("Listede oynatılabilir yayın bulunamadı")
        }

        val updated = playlistDao.getById(playlistId)!!.copy(
            epgUrl = result.epgUrl,
            liveCount = result.liveCount,
            vodCount = result.vodCount,
            seriesCount = result.seriesCount,
            lastSyncedAt = System.currentTimeMillis(),
            panelStatus = "Active",
            isReady = true
        )
        playlistDao.update(updated)
        return updated
    }

    private suspend fun syncXtreamInternal(
        playlistId: Long,
        baseUrl: String,
        username: String,
        password: String,
        onProgress: (SyncProgress) -> Unit
    ): PlaylistEntity {
        val favLive = streamDao.getFavoriteRemoteIds(playlistId, StreamType.LIVE).toSet()
        val favVod = streamDao.getFavoriteRemoteIds(playlistId, StreamType.VOD).toSet()
        val favSeries = streamDao.getFavoriteRemoteIds(playlistId, StreamType.SERIES).toSet()

        streamDao.deleteByPlaylist(playlistId)

        var totalSoFar = 0
        onProgress(SyncProgress(itemsParsed = 0, stage = "Canlı kanallar indiriliyor..."))
        val liveCount = xtreamClient.streamLiveStreams(
            playlistId, baseUrl, username, password, favLive,
            batchSize = 2500,
            onProgress = { c -> onProgress(SyncProgress(itemsParsed = c, stage = "Canlı kanallar...")) },
            onBatch = { batch -> database.bulkInsertStreams(batch) }
        )
        totalSoFar += liveCount

        onProgress(SyncProgress(itemsParsed = totalSoFar, stage = "Filmler indiriliyor..."))
        val vodCount = runCatching {
            xtreamClient.streamVodStreams(
                playlistId, baseUrl, username, password, favVod,
                batchSize = 2500,
                onProgress = { c -> onProgress(SyncProgress(itemsParsed = totalSoFar + c, stage = "Filmler...")) },
                onBatch = { batch -> database.bulkInsertStreams(batch) }
            )
        }.getOrDefault(0)
        totalSoFar += vodCount

        onProgress(SyncProgress(itemsParsed = totalSoFar, stage = "Diziler indiriliyor..."))
        val seriesCount = runCatching {
            xtreamClient.streamSeries(
                playlistId, baseUrl, username, password, favSeries,
                batchSize = 2500,
                onProgress = { c -> onProgress(SyncProgress(itemsParsed = totalSoFar + c, stage = "Diziler...")) },
                onBatch = { batch -> database.bulkInsertStreams(batch) }
            )
        }.getOrDefault(0)

        if (liveCount + vodCount + seriesCount == 0) {
            throw IllegalStateException("Sunucuda oynatılabilir yayın bulunamadı")
        }

        val updated = playlistDao.getById(playlistId)!!.copy(
            liveCount = liveCount,
            vodCount = vodCount,
            seriesCount = seriesCount,
            lastSyncedAt = System.currentTimeMillis(),
            isReady = true
        )
        playlistDao.update(updated)
        return updated
    }

    private data class XtreamUrlCreds(
        val baseUrl: String,
        val username: String,
        val password: String
    )

    private fun extractXtreamCredsFromM3uUrl(url: String): XtreamUrlCreds? {
        if (!url.contains("/get.php", ignoreCase = true)) return null
        return runCatching {
            val uri = android.net.Uri.parse(url)
            val user = uri.getQueryParameter("username")?.trim().orEmpty()
            val pass = uri.getQueryParameter("password")?.trim().orEmpty()
            if (user.isBlank() || pass.isBlank()) return null
            val base = url.substringBefore("/get.php").trimEnd('/')
            if (base.isBlank()) return null
            XtreamUrlCreds(baseUrl = base, username = user, password = pass)
        }.getOrNull()
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Lütfen geçerli bir adres girin" }
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f -> if (f.isFile) total += f.length() }
        return total
    }

    private fun deleteContents(dir: File) {
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) deleteContents(child)
            runCatching { child.delete() }
        }
    }

    suspend fun pingTv(baseUrl: String): Result<Unit> =
        QrTransferClient.pingTv(httpClient, baseUrl)

    suspend fun sendPlaylistToTv(
        baseUrl: String,
        token: String,
        payload: ImportedPlaylistPayload
    ): Result<String> = QrTransferClient.sendPlaylistToTv(httpClient, baseUrl, token, payload)

    suspend fun fetchRadioStations(
        countryCode: String? = "TR",
        tag: String? = null,
        query: String? = null
    ): Result<List<RadioStation>> = radioClient.fetchStations(countryCode, tag, query)

    suspend fun fetchSuperLigData(): Result<SuperLigData> = superLigClient.fetchAll()

    suspend fun fetchWeather(cityId: String): Result<WeatherInfo> = weatherClient.fetchCurrent(cityId)
}
