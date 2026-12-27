package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class TrioConverters {
    @TypeConverter
    fun fromPlaylistType(value: PlaylistType): String = value.name

    @TypeConverter
    fun toPlaylistType(value: String): PlaylistType =
        runCatching { PlaylistType.valueOf(value) }.getOrDefault(PlaylistType.M3U)

    @TypeConverter
    fun fromStreamType(value: StreamType): String = value.name

    @TypeConverter
    fun toStreamType(value: String): StreamType =
        runCatching { StreamType.valueOf(value) }.getOrDefault(StreamType.LIVE)
}

@Database(
    entities = [
        PlaylistEntity::class,
        StreamItemEntity::class,
        EpgProgramEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(TrioConverters::class)
abstract class TrioDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun streamDao(): StreamDao
    abstract fun epgDao(): EpgDao

    /**
     * Ultra-fast compiled SQLiteStatement bulk insert wrapped in an explicit single transaction.
     * Inserts 100,000+ rows in under ~1 second with ZERO intermediate Room InvalidationTracker spam.
     */
    fun bulkInsertStreams(items: List<StreamItemEntity>) {
        if (items.isEmpty()) return
        val db = openHelper.writableDatabase
        db.beginTransaction()
        val sql = """
            INSERT INTO streams (
                playlistId, streamType, remoteId, name, groupName, streamUrl,
                logoUrl, tvgId, tvgName, userAgent, referrer, containerExt,
                rating, year, plot, isFavorite, lastPlayedAt, orderIndex
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        val stmt = db.compileStatement(sql)
        try {
            for (i in items.indices) {
                val item = items[i]
                stmt.clearBindings()
                stmt.bindLong(1, item.playlistId)
                stmt.bindString(2, item.streamType.name)
                stmt.bindString(3, item.remoteId)
                stmt.bindString(4, item.name)
                stmt.bindString(5, item.groupName)
                stmt.bindString(6, item.streamUrl)
                stmt.bindString(7, item.logoUrl)
                stmt.bindString(8, item.tvgId)
                stmt.bindString(9, item.tvgName)
                stmt.bindString(10, item.userAgent)
                stmt.bindString(11, item.referrer)
                stmt.bindString(12, item.containerExt)
                stmt.bindString(13, item.rating)
                stmt.bindString(14, item.year)
                stmt.bindString(15, item.plot)
                stmt.bindLong(16, if (item.isFavorite) 1L else 0L)
                stmt.bindLong(17, item.lastPlayedAt)
                stmt.bindLong(18, item.orderIndex.toLong())
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            stmt.close()
            db.endTransaction()
        }
    }

    /**
     * Fast in-place SQL cleanup for already-saved M3U playlists so live TV channels
     * (`.ts`, `.m3u8`, `/live/`, or extensionless URLs) are immediately moved out of
     * VOD/SERIES back to LIVE without forcing a re-download.
     */
    fun reclassifyM3uStreams(playlistId: Long): Triple<Int, Int, Int>? {
        val db = openHelper.writableDatabase
        var changed = 0
        db.beginTransaction()
        try {
            // 1. Explicit /series/ path -> SERIES
            db.compileStatement(
                """
                UPDATE streams SET streamType = 'SERIES'
                WHERE playlistId = ? AND streamType != 'SERIES'
                  AND lower(streamUrl) LIKE '%/series/%'
                """.trimIndent()
            ).use { stmt ->
                stmt.bindLong(1, playlistId)
                changed += stmt.executeUpdateDelete()
            }

            // 2. Explicit /movie/, /movies/, /vod/ path (not /series/) -> VOD
            db.compileStatement(
                """
                UPDATE streams SET streamType = 'VOD'
                WHERE playlistId = ? AND streamType != 'VOD'
                  AND lower(streamUrl) NOT LIKE '%/series/%'
                  AND (
                    lower(streamUrl) LIKE '%/movie/%'
                    OR lower(streamUrl) LIKE '%/movies/%'
                    OR lower(streamUrl) LIKE '%/vod/%'
                  )
                """.trimIndent()
            ).use { stmt ->
                stmt.bindLong(1, playlistId)
                changed += stmt.executeUpdateDelete()
            }

            // 3. Explicit /live/, streaming protocols, live extensions, or non-video-file URLs -> LIVE
            db.compileStatement(
                """
                UPDATE streams SET streamType = 'LIVE'
                WHERE playlistId = ? AND streamType != 'LIVE'
                  AND lower(streamUrl) NOT LIKE '%/series/%'
                  AND lower(streamUrl) NOT LIKE '%/movie/%'
                  AND lower(streamUrl) NOT LIKE '%/movies/%'
                  AND lower(streamUrl) NOT LIKE '%/vod/%'
                  AND (
                    lower(streamUrl) LIKE '%/live/%'
                    OR lower(streamUrl) LIKE 'rtmp://%'
                    OR lower(streamUrl) LIKE 'rtsp://%'
                    OR lower(streamUrl) LIKE 'udp://%'
                    OR lower(streamUrl) LIKE 'mms://%'
                    OR lower(containerExt) IN ('ts', 'm3u8', 'm3u', 'mpegts')
                    OR lower(containerExt) NOT IN ('mp4', 'mkv', 'avi', 'mov', 'm4v', 'wmv', 'flv', 'mpg', 'mpeg', 'webm')
                  )
                """.trimIndent()
            ).use { stmt ->
                stmt.bindLong(1, playlistId)
                changed += stmt.executeUpdateDelete()
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        if (changed == 0) return null

        val live = queryCount(db, playlistId, StreamType.LIVE)
        val vod = queryCount(db, playlistId, StreamType.VOD)
        val series = queryCount(db, playlistId, StreamType.SERIES)
        return Triple(live, vod, series)
    }

    private fun queryCount(db: androidx.sqlite.db.SupportSQLiteDatabase, playlistId: Long, type: StreamType): Int {
        db.query(
            "SELECT COUNT(*) FROM streams WHERE playlistId = ? AND streamType = ?",
            arrayOf(playlistId.toString(), type.name)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    /**
     * Triggers Room's observers once at the very end of a bulk sync so UI updates smoothly in one frame.
     */
    fun notifyStreamsChanged() {
        invalidationTracker.refreshVersionsAsync()
    }

    companion object {
        @Volatile
        private var instance: TrioDatabase? = null

        fun getInstance(context: Context): TrioDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrioDatabase::class.java,
                    "trio_tv.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
