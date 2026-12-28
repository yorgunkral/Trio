package com.example.player

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.ErrorLogStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecordingState(
    val isRecording: Boolean = false,
    val title: String = "",
    val streamUrl: String = "",
    val bytesWritten: Long = 0L
)

sealed interface MediaDownloadState {
    data class Downloading(val percent: Int, val bytes: Long) : MediaDownloadState
    data class Completed(val fileName: String) : MediaDownloadState
    data class Failed(val message: String) : MediaDownloadState
}

/**
 * Handles real live stream recording and VOD / Series episode downloads into Movies/TrioTV
 * using MediaStore (API 29+) or app-scoped external Movies dir (API 24-28).
 * Includes smart HTTP 403 fallback (User-Agent rotation, .ts <-> .m3u8 switch, and
 * single-connection panel handoff by releasing the duplicate live player connection if needed).
 */
class StreamMediaManager(
    context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _recordingState = MutableStateFlow(RecordingState())
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, MediaDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, MediaDownloadState>> = _downloadStates.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var recordingJob: Job? = null
    private val downloadJobs = HashMap<String, Job>()

    private data class ResolvedStreamTarget(
        val url: String,
        val userAgent: String,
        val isHls: Boolean,
        val initialResponse: Response? = null
    )

    fun toggleRecording(
        title: String,
        rawUrl: String,
        userAgent: String = "",
        referrer: String = "",
        onReleaseDuplicatePlayer: (suspend () -> Unit)? = null
    ) {
        if (_recordingState.value.isRecording) {
            stopRecording()
            return
        }
        val (cleanUrl, ua, ref) = parsePipeHeaders(rawUrl, userAgent, referrer)
        if (cleanUrl.isBlank()) {
            _events.tryEmit("Kaydedilecek aktif yayın yok")
            return
        }
        startRecording(
            title = title.ifBlank { "TrioTV_Kayit" },
            url = cleanUrl,
            userAgent = ua,
            referrer = ref,
            onReleaseDuplicatePlayer = onReleaseDuplicatePlayer
        )
    }

    fun stopRecording() {
        val job = recordingJob ?: return
        recordingJob = null
        job.cancel()
    }

    private fun startRecording(
        title: String,
        url: String,
        userAgent: String,
        referrer: String,
        onReleaseDuplicatePlayer: (suspend () -> Unit)?
    ) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTitle = sanitizeFileName(title)
        val fileName = "${safeTitle}_${timestamp}.ts"

        _recordingState.value = RecordingState(
            isRecording = true,
            title = title,
            streamUrl = url,
            bytesWritten = 0L
        )
        _events.tryEmit("Kayıt bağlanıyor...")

        recordingJob = scope.launch {
            var handle: OutputHandle? = null
            var totalBytes = 0L
            try {
                val target = negotiateLiveTarget(
                    originalUrl = url,
                    preferredUa = userAgent,
                    referrer = referrer,
                    onReleaseDuplicatePlayer = onReleaseDuplicatePlayer
                )
                handle = openMediaOutput(fileName, "video/mp2t")
                val out = handle.outputStream

                _events.tryEmit("Kayıt başladı: $title")

                if (target.isHls) {
                    target.initialResponse?.close()
                    totalBytes = recordHlsLoop(target.url, target.userAgent, referrer, out) { bytes ->
                        _recordingState.update { it.copy(bytesWritten = bytes) }
                    }
                } else {
                    val opened = target.initialResponse
                    if (opened != null) {
                        totalBytes = opened.use { resp ->
                            streamResponseBody(resp, out) { bytes, _ ->
                                _recordingState.update { it.copy(bytesWritten = bytes) }
                            }
                        }
                    } else {
                        totalBytes = downloadDirectToStream(
                            url = target.url,
                            userAgent = target.userAgent,
                            referrer = referrer,
                            out = out,
                            onProgress = { bytes, _ ->
                                _recordingState.update { it.copy(bytesWritten = bytes) }
                            }
                        )
                    }
                }

                finishOutput(handle, success = totalBytes > 0L)
                if (totalBytes > 0L) {
                    _events.tryEmit("Kayıt kaydedildi: $fileName (${formatBytes(totalBytes)})")
                } else {
                    _events.tryEmit("Kayıt alınamadı (boş akış)")
                }
            } catch (_: CancellationException) {
                finishOutput(handle, success = totalBytes > 0L)
                if (totalBytes > 0L) {
                    _events.tryEmit("Kayıt durduruldu ve kaydedildi: $fileName (${formatBytes(totalBytes)})")
                } else {
                    _events.tryEmit("Kayıt iptal edildi")
                }
            } catch (t: Throwable) {
                finishOutput(handle, success = totalBytes > 0L)
                val msg = t.localizedMessage ?: "Kayıt sırasında hata oluştu"
                ErrorLogStore.record("Kayıt", "$title: $msg")
                _events.tryEmit(msg)
            } finally {
                recordingJob = null
                _recordingState.value = RecordingState()
            }
        }
    }

    /**
     * Negotiates a working HTTP 200 live stream connection for recording.
     * Many IPTV panels return HTTP 403 due to strict User-Agent checks, container restrictions
     * (.ts vs .m3u8), or single-connection limits while the player is holding the stream open.
     */
    private suspend fun negotiateLiveTarget(
        originalUrl: String,
        preferredUa: String,
        referrer: String,
        onReleaseDuplicatePlayer: (suspend () -> Unit)?
    ): ResolvedStreamTarget {
        val candidateUrls = buildList {
            add(originalUrl)
            val alt = alternateStreamUrl(originalUrl)
            if (alt != null && alt != originalUrl) add(alt)
        }
        val candidateUas = buildList {
            val first = preferredUa.ifBlank { TrioPlayerEngine.DEFAULT_UA }
            add(first)
            for (ua in FALLBACK_USER_AGENTS) {
                if (!contains(ua)) add(ua)
            }
        }

        var lastCode = 0
        // Pass 1: Try without interrupting live playback
        for (url in candidateUrls) {
            for (ua in candidateUas) {
                val resp = runCatching { okHttpClient.newCall(buildRequest(url, ua, referrer)).execute() }.getOrNull()
                    ?: continue
                if (resp.isSuccessful) {
                    val hls = isHlsUrl(url) || (resp.header("Content-Type")?.contains("mpegurl", true) == true)
                    return ResolvedStreamTarget(url = url, userAgent = ua, isHls = hls, initialResponse = resp)
                }
                lastCode = resp.code
                resp.close()
                // Only keep rotating UA/format on auth/block statuses
                if (lastCode !in listOf(401, 403, 404, 405, 406, 429, 503)) {
                    error("Kayıt hatası: HTTP $lastCode")
                }
            }
        }

        // Pass 2: If server still rejects (likely max_connections = 1), pause player & retry once
        if (onReleaseDuplicatePlayer != null && (lastCode == 403 || lastCode == 401 || lastCode == 429 || lastCode == 503)) {
            withContext(Dispatchers.Main) {
                onReleaseDuplicatePlayer()
            }
            _events.tryEmit("Tek bağlantı sınırı algılandı, oynatıcı duraklatılıp kayıt deneniyor...")
            delay(850L)

            for (url in candidateUrls) {
                for (ua in candidateUas.take(3)) {
                    val resp = runCatching { okHttpClient.newCall(buildRequest(url, ua, referrer)).execute() }.getOrNull()
                        ?: continue
                    if (resp.isSuccessful) {
                        val hls = isHlsUrl(url) || (resp.header("Content-Type")?.contains("mpegurl", true) == true)
                        return ResolvedStreamTarget(url = url, userAgent = ua, isHls = hls, initialResponse = resp)
                    }
                    lastCode = resp.code
                    resp.close()
                }
            }
        }

        if (lastCode == 403) {
            error("Sunucu kayda izin vermedi (HTTP 403). Başka bir User-Agent deneyin veya oynatıcıyı durdurun.")
        }
        error("HTTP ${if (lastCode > 0) lastCode else "bağlantı hatası"}")
    }

    fun toggleDownload(
        key: String,
        title: String,
        rawUrl: String,
        containerExt: String = "",
        userAgent: String = "",
        referrer: String = ""
    ) {
        val existingJob = downloadJobs[key]
        if (existingJob != null && existingJob.isActive) {
            existingJob.cancel()
            downloadJobs.remove(key)
            _downloadStates.update { it - key }
            _events.tryEmit("İndirme iptal edildi: $title")
            return
        }

        val (cleanUrl, ua, ref) = parsePipeHeaders(rawUrl, userAgent, referrer)
        if (cleanUrl.isBlank()) {
            _events.tryEmit("Geçerli indirme bağlantısı bulunamadı")
            return
        }

        val ext = resolveExtension(cleanUrl, containerExt)
        val mimeType = mimeTypeForExt(ext)
        val fileName = "${sanitizeFileName(title)}.$ext"

        _downloadStates.update { it + (key to MediaDownloadState.Downloading(0, 0L)) }
        _events.tryEmit("İndirme başlatıldı: $title")

        val job = scope.launch {
            var handle: OutputHandle? = null
            var totalBytes = 0L
            try {
                handle = openMediaOutput(fileName, mimeType)
                val out = handle.outputStream
                if (isHlsUrl(cleanUrl)) {
                    totalBytes = downloadHlsVod(cleanUrl, ua, ref, out) { pct, bytes ->
                        _downloadStates.update { it + (key to MediaDownloadState.Downloading(pct, bytes)) }
                    }
                } else {
                    totalBytes = downloadDirectToStream(
                        url = cleanUrl,
                        userAgent = ua,
                        referrer = ref,
                        out = out,
                        onProgress = { bytes, total ->
                            val pct = if (total > 0L) ((bytes * 100L) / total).toInt().coerceIn(0, 99) else -1
                            _downloadStates.update { it + (key to MediaDownloadState.Downloading(pct, bytes)) }
                        }
                    )
                }
                if (totalBytes > 0L) {
                    finishOutput(handle, success = true)
                    _downloadStates.update { it + (key to MediaDownloadState.Completed(fileName)) }
                    _events.tryEmit("İndirme tamamlandı: $fileName (${formatBytes(totalBytes)})")
                } else {
                    finishOutput(handle, success = false)
                    _downloadStates.update { it + (key to MediaDownloadState.Failed("Boş dosya")) }
                    _events.tryEmit("İndirme başarısız: $title")
                }
            } catch (_: CancellationException) {
                finishOutput(handle, success = false)
                _downloadStates.update { it - key }
            } catch (t: Throwable) {
                finishOutput(handle, success = false)
                val msg = t.localizedMessage ?: "İndirme hatası"
                ErrorLogStore.record("İndirme", "$title: $msg")
                _downloadStates.update { it + (key to MediaDownloadState.Failed(msg)) }
                _events.tryEmit("İndirme hatası: $msg")
            } finally {
                downloadJobs.remove(key)
            }
        }
        downloadJobs[key] = job
    }

    private suspend fun recordHlsLoop(
        playlistUrl: String,
        userAgent: String,
        referrer: String,
        out: OutputStream,
        onBytes: (Long) -> Unit
    ): Long {
        val seenSegments = LinkedHashSet<String>()
        var activeUrl = resolveMediaPlaylistUrl(playlistUrl, userAgent, referrer)
        var totalBytes = 0L

        while (currentCoroutineContext().isActive) {
            val body = fetchText(activeUrl, userAgent, referrer) ?: break
            val segments = parseHlsSegments(body, activeUrl)
            var downloadedAny = false
            for (segUrl in segments) {
                if (!currentCoroutineContext().isActive) break
                if (seenSegments.add(segUrl)) {
                    val bytes = downloadDirectToStream(segUrl, userAgent, referrer, out, closeOnFinish = false) { b, _ ->
                        onBytes(totalBytes + b)
                    }
                    totalBytes += bytes
                    onBytes(totalBytes)
                    downloadedAny = true
                    if (seenSegments.size > 400) {
                        val iter = seenSegments.iterator()
                        repeat(100) { if (iter.hasNext()) { iter.next(); iter.remove() } }
                    }
                }
            }
            if (!downloadedAny) {
                delay(1500L)
                if (segments.isEmpty()) {
                    activeUrl = resolveMediaPlaylistUrl(playlistUrl, userAgent, referrer)
                }
            }
        }
        return totalBytes
    }

    private suspend fun downloadHlsVod(
        playlistUrl: String,
        userAgent: String,
        referrer: String,
        out: OutputStream,
        onProgress: (Int, Long) -> Unit
    ): Long {
        val mediaUrl = resolveMediaPlaylistUrl(playlistUrl, userAgent, referrer)
        val body = fetchText(mediaUrl, userAgent, referrer) ?: error("Yayın listesi alınamadı")
        val segments = parseHlsSegments(body, mediaUrl)
        if (segments.isEmpty()) error("Video parçaları bulunamadı")
        var totalBytes = 0L
        segments.forEachIndexed { idx, segUrl ->
            if (!currentCoroutineContext().isActive) return totalBytes
            val written = downloadDirectToStream(segUrl, userAgent, referrer, out, closeOnFinish = false) { b, _ ->
                val pct = ((idx * 100) / segments.size).coerceIn(0, 99)
                onProgress(pct, totalBytes + b)
            }
            totalBytes += written
            val pct = (((idx + 1) * 100) / segments.size).coerceIn(0, 99)
            onProgress(pct, totalBytes)
        }
        return totalBytes
    }

    private fun resolveMediaPlaylistUrl(url: String, userAgent: String, referrer: String): String {
        val text = fetchText(url, userAgent, referrer) ?: return url
        if (!text.contains("#EXT-X-STREAM-INF")) return url
        val lines = text.lines()
        for (i in lines.indices) {
            if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
                val next = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                if (next != null) {
                    return resolveRelativeUrl(url, next.trim())
                }
            }
        }
        return url
    }

    private fun parseHlsSegments(playlist: String, baseUrl: String): List<String> {
        val list = ArrayList<String>()
        for (rawLine in playlist.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            list.add(resolveRelativeUrl(baseUrl, line))
        }
        return list
    }

    private fun resolveRelativeUrl(baseUrl: String, ref: String): String {
        if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) return ref
        return runCatching {
            java.net.URI(baseUrl).resolve(ref).toString()
        }.getOrDefault(ref)
    }

    private fun fetchText(url: String, userAgent: String, referrer: String): String? {
        val req = buildRequest(url, userAgent, referrer)
        return okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    private suspend fun downloadDirectToStream(
        url: String,
        userAgent: String,
        referrer: String,
        out: OutputStream,
        closeOnFinish: Boolean = false,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val req = buildRequest(url, userAgent, referrer)
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("HTTP ${resp.code}")
            }
            val written = streamResponseBody(resp, out, onProgress)
            if (closeOnFinish) out.close()
            return written
        }
    }

    private suspend fun streamResponseBody(
        resp: Response,
        out: OutputStream,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val body = resp.body ?: error("Boş yanıt")
        val contentLength = body.contentLength()
        val input = body.byteStream()
        val buffer = ByteArray(64 * 1024)
        var written = 0L
        var lastNotify = 0L
        while (currentCoroutineContext().isActive) {
            val read = input.read(buffer)
            if (read == -1) break
            out.write(buffer, 0, read)
            written += read
            val now = System.currentTimeMillis()
            if (now - lastNotify >= 350L) {
                lastNotify = now
                onProgress(written, contentLength)
            }
        }
        out.flush()
        onProgress(written, contentLength)
        return written
    }

    private fun buildRequest(url: String, userAgent: String, referrer: String): Request {
        val cleanRef = referrer.trim()
        val origin = runCatching {
            if (cleanRef.isNotBlank()) {
                val u = Uri.parse(cleanRef)
                if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}" else ""
            } else ""
        }.getOrDefault("")
        return Request.Builder()
            .url(url)
            .header("User-Agent", userAgent.ifBlank { TrioPlayerEngine.DEFAULT_UA })
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .apply {
                if (cleanRef.isNotBlank()) header("Referer", cleanRef)
                if (origin.isNotBlank()) header("Origin", origin)
            }
            .build()
    }

    private fun alternateStreamUrl(url: String): String? = when {
        url.contains(".m3u8", ignoreCase = true) ->
            url.replace(Regex("""\.m3u8(\?|$)""", RegexOption.IGNORE_CASE), ".ts$1")
        url.contains(".ts", ignoreCase = true) ->
            url.replace(Regex("""\.ts(\?|$)""", RegexOption.IGNORE_CASE), ".m3u8$1")
        else -> null
    }

    private data class OutputHandle(
        val outputStream: OutputStream,
        val mediaUri: Uri? = null,
        val file: File? = null
    )

    private fun openMediaOutput(fileName: String, mimeType: String): OutputHandle {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/TrioTV")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Medya dosyası oluşturulamadı")
            val os = resolver.openOutputStream(uri)
                ?: run {
                    resolver.delete(uri, null, null)
                    error("Dosya açılamadı")
                }
            OutputHandle(outputStream = os, mediaUri = uri)
        } else {
            val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "TrioTV")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            OutputHandle(outputStream = FileOutputStream(file), file = file)
        }
    }

    private fun finishOutput(handle: OutputHandle?, success: Boolean) {
        if (handle == null) return
        runCatching { handle.outputStream.flush() }
        runCatching { handle.outputStream.close() }
        if (handle.mediaUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            if (success) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { resolver.update(handle.mediaUri, values, null, null) }
            } else {
                runCatching { resolver.delete(handle.mediaUri, null, null) }
            }
        } else if (handle.file != null && !success) {
            runCatching { handle.file.delete() }
        }
    }

    private fun parsePipeHeaders(rawUrl: String, userAgent: String, referrer: String): Triple<String, String, String> {
        val raw = rawUrl.trim()
        val pipeIdx = raw.indexOf('|')
        val cleanUrl = if (pipeIdx > 0) raw.substring(0, pipeIdx).trim() else raw
        val pipeSection = if (pipeIdx > 0 && pipeIdx + 1 < raw.length) raw.substring(pipeIdx + 1) else ""
        val parsedUa = extractPipe(pipeSection, "User-Agent").ifBlank { userAgent }
        val parsedRef = extractPipe(pipeSection, "Referer")
            .ifBlank { extractPipe(pipeSection, "Referrer") }
            .ifBlank { referrer }
        return Triple(cleanUrl, parsedUa, parsedRef)
    }

    private fun extractPipe(section: String, key: String): String {
        if (section.isBlank()) return ""
        for (part in section.split('&')) {
            val eq = part.indexOf('=')
            if (eq > 0 && part.substring(0, eq).trim().equals(key, ignoreCase = true)) {
                return part.substring(eq + 1).trim()
            }
        }
        return ""
    }

    private fun isHlsUrl(url: String): Boolean {
        val lower = url.substringBefore("?").substringBefore("#").lowercase()
        return lower.endsWith(".m3u8") ||
            url.contains(".m3u8?", ignoreCase = true) ||
            url.contains("output=m3u8", ignoreCase = true) ||
            url.contains("output=hls", ignoreCase = true)
    }

    private fun resolveExtension(url: String, containerExt: String): String {
        val ext = containerExt.trim().lowercase().removePrefix(".")
        if (ext in listOf("mp4", "mkv", "ts", "avi", "mov", "webm")) return ext
        val path = url.substringBefore("?").substringBefore("#").lowercase()
        return when {
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".mkv") -> "mkv"
            path.endsWith(".avi") -> "avi"
            path.endsWith(".mov") -> "mov"
            path.endsWith(".webm") -> "webm"
            else -> "ts"
        }
    }

    private fun mimeTypeForExt(ext: String): String = when (ext) {
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        else -> "video/mp2t"
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[\\/:*?"<>|]+"""), "_")
            .replace(Regex("""\s+"""), "_")
            .trim('_')
            .take(64)
            .ifEmpty { "TrioTV_Video" }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

    companion object {
        private val FALLBACK_USER_AGENTS = listOf(
            "VLC/3.0.20 LibVLC/3.0.20",
            "IPTVSmartersPro/4.0.4 (Linux; Android)",
            "Lavf/60.16.100",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        )
    }
}
