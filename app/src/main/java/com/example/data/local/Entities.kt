package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PlaylistType(val label: String) {
    M3U("M3U Link"),
    XTREAM("Xtream"),
    STALKER("Stalker")
}

enum class StreamType {
    LIVE,
    VOD,
    SERIES
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: PlaylistType,
    val url: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val epgUrl: String = "",
    val userAgent: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = 0L,
    val liveCount: Int = 0,
    val vodCount: Int = 0,
    val seriesCount: Int = 0,
    val panelStatus: String = "",
    val panelExpDate: String = "",
    val panelActiveCons: String = "",
    val panelMaxCons: String = "",
    val panelServerUrl: String = "",
    val panelTimezone: String = "",
    val isReady: Boolean = false
)

@Entity(
    tableName = "streams",
    indices = [
        Index(value = ["playlistId", "streamType", "orderIndex"]),
        Index(value = ["playlistId", "streamType", "groupName", "orderIndex"]),
        Index(value = ["playlistId", "isFavorite"]),
        Index(value = ["playlistId", "tvgId"])
    ]
)
data class StreamItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val streamType: StreamType,
    val remoteId: String = "",
    val name: String,
    val groupName: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val tvgId: String = "",
    val tvgName: String = "",
    val userAgent: String = "",
    val referrer: String = "",
    val containerExt: String = "",
    val rating: String = "",
    val year: String = "",
    val plot: String = "",
    val isFavorite: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["playlistId", "channelKey", "startMillis"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val channelKey: String,
    val title: String,
    val description: String = "",
    val startMillis: Long,
    val endMillis: Long
)

data class CategoryCount(
    val groupName: String,
    val count: Int
)

data class SeriesEpisode(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val streamUrl: String,
    val duration: String = "",
    val containerExt: String = "",
    val plot: String = "",
    val thumbnailUrl: String = ""
)

data class PanelDetails(
    val playlistName: String,
    val type: PlaylistType,
    val serverUrl: String,
    val username: String,
    val status: String,
    val expDate: String,
    val activeCons: String,
    val maxCons: String,
    val timezone: String,
    val liveCount: Int,
    val vodCount: Int,
    val seriesCount: Int,
    val lastSyncedAt: Long,
    val auth: String = "",
    val isTrial: String = "",
    val createdAtDate: String = "",
    val allowedFormats: String = "",
    val message: String = "",
    val port: String = "",
    val httpsPort: String = "",
    val rtmpPort: String = "",
    val serverProtocol: String = "",
    val serverTimeNow: String = "",
    val serverVersion: String = "",
    val liveCategoriesCount: Int = 0,
    val vodCategoriesCount: Int = 0,
    val seriesCategoriesCount: Int = 0,
    val epgUrl: String = "",
    val userAgentUsed: String = "",
    val extraFields: List<Pair<String, String>> = emptyList(),
    val fetchedLive: Boolean = false,
    val fetchError: String? = null
)

data class SyncProgress(
    val bytesRead: Long = 0L,
    val itemsParsed: Int = 0,
    val stage: String = ""
)
