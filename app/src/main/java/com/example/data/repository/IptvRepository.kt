package com.example.data.repository

import android.content.Context
import coil.Coil
import com.example.data.local.CategoryCount
import com.example.data.local.EpgDao
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PanelDetails
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.PreferencesManager
import com.example.data.local.SeriesEpisode
import com.example.data.local.StreamDao
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.local.UserPreferences
import com.example.data.remote.M3uParser
import com.example.data.remote.StalkerClient
import com.example.data.remote.XmltvParser
import com.example.data.remote.XtreamClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStreamReader
import java.util.Locale

class IptvRepository(
    private val context: Context,
    private val playlistDao: PlaylistDao,
    private val streamDao: StreamDao,
    private val epgDao: EpgDao,
    private val prefs: PreferencesManager,
    private val httpClient: OkHttpClient
) {
    private val xtreamClient = XtreamClient(httpClient)
    private val stalkerClient = StalkerClient(httpClient)

    val preferencesFlow: Flow<UserPreferences> = prefs.preferencesFlow
    val playlistsFlow: Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    fun observePlaylist(id: Long): Flow<PlaylistEntity?> = playlistDao.observeById(id)

    fun observeStreams(
        playlistId: Long,
        streamType: StreamType,
        category: String,
        favoritesOnly: Boolean,
        query: String
    ): Flow<List<StreamItemEntity>> = streamDao.observeFiltered(
        playlistId = playlistId,
        streamType = streamType,
        category = category,
        favoritesOnly = favoritesOnly,
        query = query
    )

    fun observeCategories(playlistId: Long, streamType: StreamType): Flow<List<CategoryCount>> =
        streamDao.observeCategories(playlistId, streamType)

    fun observeCount(playlistId: Long, streamType: StreamType): Flow<Int> =
        streamDao.observeCount(playlistId, streamType)

    fun observeUpcomingEpg(playlistId: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeUpcoming(playlistId, System.currentTimeMillis() - 3 * 60_000L)

    suspend fun getStreamById(id: Long): StreamItemEntity? = streamDao.getById(id)

    suspend fun setActivePlaylistId(id: Long) = prefs.setActivePlaylistId(id)

    suspend fun setLastLiveStreamId(id: Long) = prefs.setLastLiveStreamId(id)

    suspend fun setLanguage(lang: com.example.data.local.AppLanguage) = prefs.setLanguage(lang)

    suspend fun setAspectRatio(mode: com.example.data.local.AspectRatioMode) = prefs.setAspectRatio(mode)

    suspend fun setAccentTheme(theme: com.example.data.local.AccentTheme) = prefs.setAccentTheme(theme)

    suspend fun toggleFavorite(stream: StreamItemEntity) {
        streamDao.setFavorite(stream.id, !stream.isFavorite)
    }

    suspend fun markPlayed(streamId: Long) {
        streamDao.updateLastPlayed(streamId, System.currentTimeMillis())
        prefs.setLastLiveStreamId(streamId)
    }

    suspend fun addAndSyncM3u(name: String, rawUrl: String): PlaylistEntity = withContext(Dispatchers.IO) {
        val url = normalizeUrl(rawUrl)
        val playlistId = playlistDao.insert(
            PlaylistEntity(
                name = name.trim().ifEmpty { "M3U Listesi" },
                type = PlaylistType.M3U,
                url = url
            )
        )
        try {
            val synced = syncM3uInternal(playlistId, url)
            prefs.setActivePlaylistId(playlistId)
            synced
        } catch (t: Throwable) {
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun addAndSyncXtream(
        name: String,
        serverUrl: String,
        username: String,
        password: String
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val baseUrl = normalizeUrl(serverUrl)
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
                panelTimezone = account.timezone
            )
        )
        try {
            val synced = syncXtreamInternal(playlistId, account.serverUrl, username.trim(), password.trim())
            prefs.setActivePlaylistId(playlistId)
            synced
        } catch (t: Throwable) {
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun addAndSyncStalker(
        name: String,
        portalUrl: String,
        macAddress: String
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(portalUrl)
        val session = stalkerClient.handshake(normalizedUrl, macAddress)
        val playlistId = playlistDao.insert(
            PlaylistEntity(
                name = name.trim().ifEmpty { "Stalker Portal" },
                type = PlaylistType.STALKER,
                url = session.serverUrl,
                macAddress = session.macAddress,
                panelStatus = "Active",
                panelServerUrl = session.serverUrl
            )
        )
        try {
            val channels = stalkerClient.fetchLiveChannels(playlistId, session, emptySet())
            if (channels.isEmpty()) {
                throw IllegalStateException("Portalda aktif kanal bulunamadı")
            }
            streamDao.deleteByPlaylist(playlistId)
            channels.chunked(500).forEach { streamDao.insertAll(it) }
            val updated = playlistDao.getById(playlistId)!!.copy(
                liveCount = channels.size,
                lastSyncedAt = System.currentTimeMillis()
            )
            playlistDao.update(updated)
            prefs.setActivePlaylistId(playlistId)
            updated
        } catch (t: Throwable) {
            playlistDao.deleteById(playlistId)
            throw t
        }
    }

    suspend fun refreshPlaylist(playlistId: Long): PlaylistEntity = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getById(playlistId)
            ?: throw IllegalStateException("Liste bulunamadı")
        when (playlist.type) {
            PlaylistType.M3U -> syncM3uInternal(playlist.id, playlist.url)
            PlaylistType.XTREAM -> {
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
                syncXtreamInternal(playlist.id, account.serverUrl, playlist.username, playlist.password)
            }
            PlaylistType.STALKER -> {
                val favs = streamDao.getFavoriteRemoteIds(playlist.id, StreamType.LIVE).toSet()
                val session = stalkerClient.handshake(playlist.url, playlist.macAddress)
                val channels = stalkerClient.fetchLiveChannels(playlist.id, session, favs)
                streamDao.deleteByPlaylistAndType(playlist.id, StreamType.LIVE)
                channels.chunked(500).forEach { streamDao.insertAll(it) }
                val updated = playlistDao.getById(playlist.id)!!.copy(
                    liveCount = channels.size,
                    lastSyncedAt = System.currentTimeMillis()
                )
                playlistDao.update(updated)
                updated
            }
        }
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

    suspend fun getPanelDetails(playlistId: Long): PanelDetails? = withContext(Dispatchers.IO) {
        val p = playlistDao.getById(playlistId) ?: return@withContext null
        PanelDetails(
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
            lastSyncedAt = p.lastSyncedAt
        )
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

    private suspend fun syncM3uInternal(playlistId: Long, url: String): PlaylistEntity {
        val favUrls = streamDao.getFavoriteUrls(playlistId).toSet()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TrioTV/3.2 (Android; ExoPlayer)")
            .build()

        val result = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("M3U listesi indirilemedi (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Boş yanıt alındı")
            streamDao.deleteByPlaylist(playlistId)
            InputStreamReader(body.byteStream(), Charsets.UTF_8).use { reader ->
                M3uParser.parseStreaming(
                    reader = reader,
                    playlistId = playlistId,
                    favoriteUrls = favUrls,
                    batchSize = 500
                ) { batch ->
                    streamDao.insertAll(batch)
                }
            }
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
            panelStatus = "Active"
        )
        playlistDao.update(updated)
        return updated
    }

    private suspend fun syncXtreamInternal(
        playlistId: Long,
        baseUrl: String,
        username: String,
        password: String
    ): PlaylistEntity {
        val favLive = streamDao.getFavoriteRemoteIds(playlistId, StreamType.LIVE).toSet()
        val favVod = streamDao.getFavoriteRemoteIds(playlistId, StreamType.VOD).toSet()
        val favSeries = streamDao.getFavoriteRemoteIds(playlistId, StreamType.SERIES).toSet()

        val liveList = xtreamClient.fetchLiveStreams(playlistId, baseUrl, username, password, favLive)
        val vodList = runCatching {
            xtreamClient.fetchVodStreams(playlistId, baseUrl, username, password, favVod)
        }.getOrDefault(emptyList())
        val seriesList = runCatching {
            xtreamClient.fetchSeries(playlistId, baseUrl, username, password, favSeries)
        }.getOrDefault(emptyList())

        streamDao.deleteByPlaylist(playlistId)
        liveList.chunked(500).forEach { streamDao.insertAll(it) }
        vodList.chunked(500).forEach { streamDao.insertAll(it) }
        seriesList.chunked(500).forEach { streamDao.insertAll(it) }

        val updated = playlistDao.getById(playlistId)!!.copy(
            liveCount = liveList.size,
            vodCount = vodList.size,
            seriesCount = seriesList.size,
            lastSyncedAt = System.currentTimeMillis()
        )
        playlistDao.update(updated)
        return updated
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
}
