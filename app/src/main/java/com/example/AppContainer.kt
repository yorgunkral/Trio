package com.example

import android.content.Context
import com.example.data.local.PreferencesManager
import com.example.data.local.TrioDatabase
import com.example.data.repository.IptvRepository
import com.example.player.StreamMediaManager
import com.example.player.TrioPlayerEngine
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    // Fast streaming HTTP client — NO total callTimeout limit so huge M3U/Xtream lists finish cleanly
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(20, 5, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    val database: TrioDatabase = TrioDatabase.getInstance(appContext)
    val preferencesManager: PreferencesManager = PreferencesManager(appContext)

    val repository: IptvRepository = IptvRepository(
        context = appContext,
        database = database,
        playlistDao = database.playlistDao(),
        streamDao = database.streamDao(),
        epgDao = database.epgDao(),
        prefs = preferencesManager,
        httpClient = okHttpClient
    )

    val streamMediaManager: StreamMediaManager = StreamMediaManager(
        context = appContext,
        okHttpClient = okHttpClient
    )

    // Single unified player engine shared across Live, VOD, Series, Mini-Player, Fullscreen & PiP
    val playerEngine: TrioPlayerEngine = TrioPlayerEngine(
        context = appContext,
        okHttpClient = okHttpClient,
        onStreamBytes = { buffer, offset, length ->
            streamMediaManager.writeTeeBytes(buffer, offset, length)
        }
    )
}
