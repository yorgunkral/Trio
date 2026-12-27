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
    version = 1,
    exportSchema = false
)
@TypeConverters(TrioConverters::class)
abstract class TrioDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun streamDao(): StreamDao
    abstract fun epgDao(): EpgDao

    companion object {
        @Volatile
        private var instance: TrioDatabase? = null

        fun getInstance(context: Context): TrioDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrioDatabase::class.java,
                    "trio_tv.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
