package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists WHERE isReady = 1 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM playlists WHERE isReady = 0")
    suspend fun deleteIncomplete()
}

@Dao
interface StreamDao {
    /**
     * Fast paginated SQLite query: UI loads smoothly in pages without pulling 200k rows into RAM.
     * NO download or storage limit — 100% of playlist items live in indexed SQLite!
     */
    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND streamType = :streamType
          AND (:category = '' OR groupName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupName LIKE '%' || :query || '%')
        ORDER BY orderIndex ASC, id ASC
        LIMIT :limit
        """
    )
    fun observeFilteredLimited(
        playlistId: Long,
        streamType: StreamType,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<StreamItemEntity>>

    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND streamType = :streamType
          AND (:category = '' OR groupName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupName LIKE '%' || :query || '%')
        ORDER BY name COLLATE NOCASE ASC, orderIndex ASC
        LIMIT :limit
        """
    )
    fun observeFilteredAlphaLimited(
        playlistId: Long,
        streamType: StreamType,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<StreamItemEntity>>

    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND streamType = :streamType
          AND (:category = '' OR groupName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupName LIKE '%' || :query || '%')
        ORDER BY name COLLATE NOCASE DESC, orderIndex ASC
        LIMIT :limit
        """
    )
    fun observeFilteredAlphaDescLimited(
        playlistId: Long,
        streamType: StreamType,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<StreamItemEntity>>

    /**
     * Loads series items for the active category/search so M3U episodes are grouped cleanly
     * into unique Series -> Seasons -> Episodes cards without duplicates or mixing.
     */
    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND streamType = 'SERIES'
          AND (:category = '' OR groupName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupName LIKE '%' || :query || '%')
        ORDER BY groupName COLLATE NOCASE ASC, name COLLATE NOCASE ASC, orderIndex ASC
        LIMIT :limit
        """
    )
    fun observeSeriesRawLimited(
        playlistId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<StreamItemEntity>>

    @Query(
        """
        SELECT groupName, COUNT(*) as count
        FROM streams
        WHERE playlistId = :playlistId AND streamType = :streamType
        GROUP BY groupName
        ORDER BY groupName COLLATE NOCASE ASC
        """
    )
    fun observeCategories(playlistId: Long, streamType: StreamType): Flow<List<CategoryCount>>

    @Query("SELECT COUNT(DISTINCT groupName) FROM streams WHERE playlistId = :playlistId AND streamType = :streamType")
    suspend fun countCategories(playlistId: Long, streamType: StreamType): Int

    @Query("SELECT COUNT(*) FROM streams WHERE playlistId = :playlistId AND streamType = :streamType")
    fun observeCount(playlistId: Long, streamType: StreamType): Flow<Int>

    @Query("SELECT * FROM streams WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StreamItemEntity?

    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND name LIKE '%' || :query || '%'
        ORDER BY
          CASE streamType WHEN 'LIVE' THEN 0 WHEN 'VOD' THEN 1 ELSE 2 END ASC,
          LENGTH(name) ASC
        LIMIT :limit
        """
    )
    suspend fun searchByName(playlistId: Long, query: String, limit: Int = 25): List<StreamItemEntity>

    @Query(
        """
        SELECT * FROM streams
        WHERE playlistId = :playlistId
          AND REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(LOWER(name),' ',''),'-',''),':',''),'.',''),'_',''),'|','') LIKE '%' || :compactQuery || '%'
        ORDER BY
          CASE streamType WHEN 'LIVE' THEN 0 WHEN 'VOD' THEN 1 ELSE 2 END ASC,
          LENGTH(name) ASC
        LIMIT :limit
        """
    )
    suspend fun searchNormalized(playlistId: Long, compactQuery: String, limit: Int = 80): List<StreamItemEntity>

    @Query("SELECT remoteId FROM streams WHERE playlistId = :playlistId AND streamType = :streamType AND isFavorite = 1")
    suspend fun getFavoriteRemoteIds(playlistId: Long, streamType: StreamType): List<String>

    @Query("SELECT streamUrl FROM streams WHERE playlistId = :playlistId AND isFavorite = 1")
    suspend fun getFavoriteUrls(playlistId: Long): List<String>

    @Query("UPDATE streams SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE streams SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun updateLastPlayed(id: Long, timestamp: Long)

    @Query("DELETE FROM streams WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)

    @Query("DELETE FROM streams WHERE playlistId = :playlistId AND streamType = :streamType")
    suspend fun deleteByPlaylistAndType(playlistId: Long, streamType: StreamType)
}

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE playlistId = :playlistId
          AND endMillis > :nowMillis
        ORDER BY startMillis ASC
        LIMIT 2000
        """
    )
    fun observeUpcoming(playlistId: Long, nowMillis: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)

    @Query("DELETE FROM epg_programs WHERE playlistId = :playlistId AND channelKey = :channelKey")
    suspend fun deleteByChannel(playlistId: Long, channelKey: String)

    @Query("DELETE FROM epg_programs WHERE endMillis < :cutoffMillis")
    suspend fun deleteExpired(cutoffMillis: Long)
}
