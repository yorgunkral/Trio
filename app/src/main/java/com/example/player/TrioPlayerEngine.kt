package com.example.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.data.local.AspectRatioMode
import com.example.data.local.ErrorLogStore
import com.example.data.local.UserPreferences
import com.example.data.local.VideoQualityLimit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import kotlin.math.roundToInt

data class TrackOption(
    val id: String,
    val label: String,
    val language: String,
    val group: TrackGroup,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isDisabled: Boolean = false
)

data class PlayerTelemetry(
    val streamId: Long = -1L,
    val title: String = "",
    val url: String = "",
    val isLive: Boolean = true,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasVideo: Boolean = false,
    val isMuted: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val resolutionBadge: String = "",
    val resolutionExact: String = "",
    val fpsBadge: String = "",
    val audioBadge: String = "",
    val videoCodec: String = "",
    val audioCodec: String = "",
    val bitrateKbps: Int = 0,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList()
)

@OptIn(UnstableApi::class)
class TrioPlayerEngine(
    context: Context,
    private val okHttpClient: OkHttpClient,
    private val onStreamBytes: ((ByteArray, Int, Int) -> Unit)? = null
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val trackSelector = DefaultTrackSelector(appContext).apply {
        setParameters(
            buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setForceHighestSupportedBitrate(false)
        )
    }

    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 15_000,
            /* maxBufferMs = */ 50_000,
            /* bufferForPlaybackMs = */ 800,
            /* bufferForPlaybackAfterRebufferMs = */ 1_800
        )
        .setBackBuffer(10_000, true)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private val renderersFactory = DefaultRenderersFactory(appContext)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setEnableDecoderFallback(true)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .setTrackSelector(trackSelector)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(DefaultMediaSourceFactory(createHttpDataSourceFactory(DEFAULT_UA, "")))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NONE)
        .build()

    private val _telemetry = MutableStateFlow(PlayerTelemetry())
    val telemetry: StateFlow<PlayerTelemetry> = _telemetry.asStateFlow()

    @Volatile
    var globalUserAgent: String = DEFAULT_UA

    @Volatile
    private var backupStreamEnabled: Boolean = true

    @Volatile
    private var maxReconnectRetries: Int = 6

    @Volatile
    private var reconnectDelayMs: Long = 1500L

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeBoostMb: Int = 0

    private var currentUserAgent: String = DEFAULT_UA
    private var currentReferrer: String = ""
    val activeUserAgent: String get() = currentUserAgent
    val activeReferrer: String get() = currentReferrer
    private var triedFallbackUrl: Boolean = false
    private var retryCount: Int = 0

    private var isProgressRunning = false

    private val progressRunnable = object : Runnable {
        override fun run() {
            if (!exoPlayer.isPlaying && exoPlayer.playbackState != Player.STATE_BUFFERING) {
                isProgressRunning = false
                return
            }
            val dur = exoPlayer.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val cur = _telemetry.value
            if (cur.positionMs != pos || cur.durationMs != dur || cur.bufferedPositionMs != buf) {
                _telemetry.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buf,
                        isLive = it.isLive || exoPlayer.isCurrentMediaItemLive
                    )
                }
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private fun ensureProgressLoop() {
        if (!isProgressRunning) {
            isProgressRunning = true
            mainHandler.post(progressRunnable)
        }
    }

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val playing = exoPlayer.isPlaying
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                    applyAudioBoostInternal(currentVolumeBoostMb)
                }
                if (playing || buffering) {
                    ensureProgressLoop()
                }
                _telemetry.update {
                    it.copy(
                        playbackState = playbackState,
                        isBuffering = buffering,
                        isPlaying = playing,
                        errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage
                    )
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) ensureProgressLoop()
                _telemetry.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width <= 0 || videoSize.height <= 0) return
                val badge = classifyResolution(videoSize.width, videoSize.height)
                _telemetry.update {
                    it.copy(
                        hasVideo = true,
                        resolutionBadge = badge,
                        resolutionExact = "${videoSize.width}×${videoSize.height}"
                    )
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractTrackTelemetry(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                val current = _telemetry.value
                // Smart IPTV fallback: try switching .m3u8 <-> .ts once on live streams
                if (current.isLive && backupStreamEnabled && !triedFallbackUrl && current.url.isNotBlank()) {
                    val altUrl = alternateLiveUrl(current.url)
                    if (altUrl != null) {
                        triedFallbackUrl = true
                        startPlaybackInternal(
                            streamId = current.streamId,
                            title = current.title,
                            url = altUrl,
                            isLive = true,
                            userAgent = currentUserAgent,
                            referrer = currentReferrer
                        )
                        return
                    }
                }
                // Reconnect retry honoring user's configured retry count & delay
                if (current.isLive && retryCount < maxReconnectRetries && current.url.isNotBlank()) {
                    retryCount++
                    mainHandler.postDelayed({
                        if (_telemetry.value.url == current.url) {
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }, reconnectDelayMs.coerceIn(700L, 15_000L))
                    return
                }
                val httpCode = extractHttpCode(error)
                val codeMsg = httpCode?.toString() ?: error.errorCodeName
                ErrorLogStore.record("Oynatıcı", "${current.title}: $codeMsg")
                _telemetry.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = codeMsg
                    )
                }
            }
        })
    }

    fun applyPreferences(prefs: UserPreferences, isCellular: Boolean) {
        globalUserAgent = prefs.effectiveUserAgent
        backupStreamEnabled = prefs.backupStreamEnabled
        maxReconnectRetries = prefs.reconnectRetries.coerceIn(0, 10)
        reconnectDelayMs = (prefs.reconnectDelaySeconds.coerceIn(3, 30) * 1000L).coerceAtMost(6_000L)

        val qualityLimit = if (isCellular && prefs.cellularMaxQuality != VideoQualityLimit.AUTO) {
            prefs.cellularMaxQuality
        } else {
            prefs.maxVideoQuality
        }

        val builder = trackSelector.buildUponParameters()
            .setMaxAudioChannelCount(if (prefs.preferMultichannelAudio) 8 else 2)
        if (qualityLimit != VideoQualityLimit.AUTO) {
            builder.setMaxVideoSize(qualityLimit.maxWidth, qualityLimit.maxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        if (prefs.preferredAudioLang.isNotBlank() && prefs.preferredAudioLang != "auto") {
            builder.setPreferredAudioLanguage(prefs.preferredAudioLang)
        }
        if (prefs.preferredSubtitleLang.isNotBlank() && prefs.preferredSubtitleLang != "off") {
            builder.setPreferredTextLanguage(prefs.preferredSubtitleLang)
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        } else if (prefs.preferredSubtitleLang == "off") {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        trackSelector.setParameters(builder.build())

        val boostPercent = when {
            prefs.volumeBoostPercent > 100 -> prefs.volumeBoostPercent
            prefs.normalizeVolume -> 125
            prefs.nightAudioMode -> 115
            else -> 100
        }
        // Convert boost percentage (100%..200%) to millibels (0..1200 mB)
        currentVolumeBoostMb = ((boostPercent - 100).coerceIn(0, 100) * 12)
        applyAudioBoostInternal(currentVolumeBoostMb)
    }

    private fun applyAudioBoostInternal(gainMb: Int) {
        val sessionId = runCatching { exoPlayer.audioSessionId }.getOrDefault(0)
        if (sessionId <= 0) return
        runCatching {
            val enhancer = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also { loudnessEnhancer = it }
            enhancer.setTargetGain(gainMb)
            enhancer.enabled = gainMb > 0
        }
    }

    fun playStream(
        streamId: Long,
        title: String,
        url: String,
        isLive: Boolean,
        userAgent: String = "",
        referrer: String = ""
    ) {
        val raw = url.trim()
        if (raw.isBlank()) return
        // Strip optional Kodi-style pipe headers (e.g. "http://.../ch.m3u8|User-Agent=...")
        val pipeIdx = raw.indexOf('|')
        val cleanUrl = if (pipeIdx > 0) raw.substring(0, pipeIdx).trim() else raw
        val pipeHeaders = if (pipeIdx > 0 && pipeIdx + 1 < raw.length) raw.substring(pipeIdx + 1) else ""
        val parsedUa = extractPipeHeader(pipeHeaders, "User-Agent").ifBlank { userAgent }
        val parsedRef = extractPipeHeader(pipeHeaders, "Referer")
            .ifBlank { extractPipeHeader(pipeHeaders, "Referrer") }
            .ifBlank { referrer }

        triedFallbackUrl = false
        retryCount = 0
        currentUserAgent = parsedUa.ifBlank { globalUserAgent.ifBlank { DEFAULT_UA } }
        currentReferrer = parsedRef
        startPlaybackInternal(streamId, title, cleanUrl, isLive, currentUserAgent, currentReferrer)
    }

    private fun extractPipeHeader(pipeSection: String, key: String): String {
        if (pipeSection.isBlank()) return ""
        val parts = pipeSection.split('&')
        for (part in parts) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).trim()
                if (k.equals(key, ignoreCase = true)) {
                    return part.substring(eq + 1).trim()
                }
            }
        }
        return ""
    }

    private fun startPlaybackInternal(
        streamId: Long,
        title: String,
        url: String,
        isLive: Boolean,
        userAgent: String,
        referrer: String
    ) {
        _telemetry.value = PlayerTelemetry(
            streamId = streamId,
            title = title,
            url = url,
            isLive = isLive,
            isBuffering = true,
            isMuted = runCatching { exoPlayer.volume == 0f }.getOrDefault(false)
        )

        try {
            val mediaSource = buildMediaSource(url, userAgent, referrer, isLive)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            ensureProgressLoop()
        } catch (t: Throwable) {
            _telemetry.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = t.localizedMessage ?: "Yayın açılamadı"
                )
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE && _telemetry.value.url.isNotBlank()) {
                retry()
            } else {
                exoPlayer.play()
            }
        }
    }

    fun toggleMute() {
        val nextMuted = exoPlayer.volume > 0f
        exoPlayer.volume = if (nextMuted) 0f else 1f
        _telemetry.update { it.copy(isMuted = nextMuted) }
    }

    fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        val dur = exoPlayer.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: Long.MAX_VALUE
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, dur)
        exoPlayer.seekTo(target)
    }

    fun retry() {
        val cur = _telemetry.value
        if (cur.url.isBlank()) return
        triedFallbackUrl = false
        retryCount = 0
        startPlaybackInternal(cur.streamId, cur.title, cur.url, cur.isLive, currentUserAgent, currentReferrer)
    }

    fun stop() {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _telemetry.value = PlayerTelemetry(isMuted = exoPlayer.volume == 0f)
    }

    fun selectAudioTrack(option: TrackOption) {
        val params = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(option.group, listOf(option.trackIndex)))
            .build()
        trackSelector.setParameters(params)
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        val builder = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.addOverride(TrackSelectionOverride(option.group, listOf(option.trackIndex)))
        }
        trackSelector.setParameters(builder.build())
    }

    fun toResizeMode(mode: AspectRatioMode): Int = when (mode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    fun release() {
        mainHandler.removeCallbacks(progressRunnable)
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        exoPlayer.release()
    }

    private fun createHttpDataSourceFactory(userAgent: String, referrer: String): DataSource.Factory {
        val headers = mutableMapOf<String, String>()
        if (referrer.isNotBlank()) {
            headers["Referer"] = referrer
        }
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(userAgent.ifBlank { DEFAULT_UA })
            .apply {
                if (headers.isNotEmpty()) {
                    setDefaultRequestProperties(headers)
                }
            }
        val sink = onStreamBytes
        return if (sink != null) {
            RecordingDataSourceFactory(upstreamFactory = httpFactory, onStreamBytes = sink)
        } else {
            httpFactory
        }
    }

    private fun buildMediaSource(
        url: String,
        userAgent: String,
        referrer: String,
        isLive: Boolean
    ): MediaSource {
        val dataSourceFactory = createHttpDataSourceFactory(userAgent, referrer)
        val lower = url.substringBefore("?").substringBefore("#").lowercase()
        val uri = Uri.parse(url)
        val itemBuilder = MediaItem.Builder().setUri(uri)

        return when {
            lower.endsWith(".m3u8") || url.contains(".m3u8?", ignoreCase = true) ||
                url.contains("output=m3u8", ignoreCase = true) ||
                url.contains("output=hls", ignoreCase = true) -> {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(itemBuilder.build())
            }

            lower.endsWith(".mpd") -> {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
                DashMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(itemBuilder.build())
            }

            lower.endsWith(".ism") || lower.endsWith(".ism/manifest") -> {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
                SsMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(itemBuilder.build())
            }

            lower.endsWith(".ts") || lower.endsWith(".mkv") || lower.endsWith(".mp4") ||
                lower.endsWith(".avi") || lower.endsWith(".mov") || lower.endsWith(".flv") -> {
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(itemBuilder.build())
            }

            isLive -> {
                // Unknown extension live streams often use MPEG-TS or HLS; DefaultMediaSourceFactory handles progressive/TS cleanly
                DefaultMediaSourceFactory(dataSourceFactory)
                    .createMediaSource(itemBuilder.build())
            }

            else -> {
                DefaultMediaSourceFactory(dataSourceFactory)
                    .createMediaSource(itemBuilder.build())
            }
        }
    }

    private fun extractTrackTelemetry(tracks: Tracks) {
        var fpsBadge = ""
        var videoCodec = ""
        var audioCodec = ""
        var audioBadge = ""
        var bitrateKbps = 0
        var resolutionBadge = _telemetry.value.resolutionBadge
        var resolutionExact = _telemetry.value.resolutionExact
        val audioOptions = mutableListOf<TrackOption>()
        val subtitleOptions = mutableListOf<TrackOption>()

        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i)) {
                            val fmt = group.getTrackFormat(i)
                            if (fmt.width > 0 && fmt.height > 0) {
                                resolutionBadge = classifyResolution(fmt.width, fmt.height)
                                resolutionExact = "${fmt.width}×${fmt.height}"
                            }
                            if (fmt.frameRate > 1f) {
                                fpsBadge = "${fmt.frameRate.roundToInt()} FPS"
                            }
                            videoCodec = friendlyCodec(fmt.sampleMimeType, fmt.codecs)
                            if (fmt.bitrate > 0) bitrateKbps = fmt.bitrate / 1000
                        }
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val selected = group.isTrackSelected(i)
                        val lang = fmt.language?.uppercase().orEmpty()
                        val codecLabel = friendlyCodec(fmt.sampleMimeType, fmt.codecs)
                        val chLabel = when (fmt.channelCount) {
                            1 -> "MONO"
                            2 -> "STEREO"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> if (fmt.channelCount > 0) "${fmt.channelCount}CH" else ""
                        }
                        if (selected) {
                            audioBadge = chLabel.ifEmpty { codecLabel }
                            audioCodec = codecLabel
                        }
                        val label = listOfNotNull(
                            fmt.label?.takeIf { it.isNotBlank() },
                            lang.takeIf { it.isNotBlank() },
                            chLabel.takeIf { it.isNotBlank() },
                            codecLabel.takeIf { it.isNotBlank() }
                        ).distinct().joinToString(" · ").ifEmpty { "Ses ${audioOptions.size + 1}" }

                        audioOptions.add(
                            TrackOption(
                                id = "a_${audioOptions.size}_$i",
                                label = label,
                                language = lang,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                isSelected = selected
                            )
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val selected = group.isTrackSelected(i)
                        val lang = fmt.language?.uppercase().orEmpty()
                        val label = listOfNotNull(
                            fmt.label?.takeIf { it.isNotBlank() },
                            lang.takeIf { it.isNotBlank() }
                        ).distinct().joinToString(" · ").ifEmpty { "Altyazı ${subtitleOptions.size + 1}" }

                        subtitleOptions.add(
                            TrackOption(
                                id = "s_${subtitleOptions.size}_$i",
                                label = label,
                                language = lang,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                isSelected = selected
                            )
                        )
                    }
                }
            }
        }

        _telemetry.update {
            it.copy(
                resolutionBadge = resolutionBadge,
                resolutionExact = resolutionExact,
                fpsBadge = fpsBadge,
                audioBadge = audioBadge,
                videoCodec = videoCodec,
                audioCodec = audioCodec,
                bitrateKbps = bitrateKbps,
                audioTracks = audioOptions,
                subtitleTracks = subtitleOptions
            )
        }
    }

    private fun classifyResolution(width: Int, height: Int): String = when {
        width >= 3200 || height >= 2000 -> "4K"
        width >= 1800 || height >= 1000 -> "FHD"
        width >= 1200 || height >= 700 -> "HD"
        else -> "SD"
    }

    private fun friendlyCodec(mimeType: String?, codecs: String?): String {
        val m = (mimeType ?: "").lowercase()
        val c = (codecs ?: "").lowercase()
        return when {
            m.contains("hevc") || c.startsWith("hvc") || c.startsWith("hev") -> "HEVC"
            m.contains("avc") || c.startsWith("avc") -> "H.264"
            m.contains("av01") || c.startsWith("av01") -> "AV1"
            m.contains("vp9") -> "VP9"
            m.contains("mp4a") || m.contains("aac") -> "AAC"
            m.contains("eac3") || m.contains("ec-3") -> "EAC3"
            m.contains("ac3") -> "AC3"
            m.contains("opus") -> "OPUS"
            m.contains("mpeg") && m.startsWith("audio") -> "MP3"
            m.contains("mp2t") || m.contains("mpeg2") -> "MPEG-2"
            else -> ""
        }
    }

    private fun alternateLiveUrl(url: String): String? = when {
        url.contains(".m3u8", ignoreCase = true) -> url.replace(Regex("""\.m3u8(\?|$)""", RegexOption.IGNORE_CASE), ".ts$1")
        url.contains(".ts", ignoreCase = true) -> url.replace(Regex("""\.ts(\?|$)""", RegexOption.IGNORE_CASE), ".m3u8$1")
        else -> null
    }

    private fun extractHttpCode(error: PlaybackException): Int? {
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 6) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return cause.responseCode
            }
            cause = cause.cause
            depth++
        }
        return null
    }

    companion object {
        const val DEFAULT_UA = "TrioTV/3.2 (Linux; Android) ExoPlayerLib/1.5.1"
    }
}
