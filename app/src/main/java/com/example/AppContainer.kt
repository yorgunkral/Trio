package com.example

import android.content.Context
import com.example.data.local.PreferencesManager
import com.example.data.local.TrioDatabase
import com.example.data.repository.IptvRepository
import com.example.player.TrioPlayerEngine
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    val database: TrioDatabase = TrioDatabase.getInstance(appContext)
    val preferencesManager: PreferencesManager = PreferencesManager(appContext)

    val repository: IptvRepository = IptvRepository(
        context = appContext,
        playlistDao = database.playlistDao(),
        streamDao = database.streamDao(),
        epgDao = database.epgDao(),
        prefs = preferencesManager,
        httpClient = okHttpClient
    )

    // Single unified player engine shared across Live, VOD, Series, Mini-Player, Fullscreen & PiP
    val playerEngine: TrioPlayerEngine = TrioPlayerEngine(
        context = appContext,
        okHttpClient = okHttpClient
    )
}
