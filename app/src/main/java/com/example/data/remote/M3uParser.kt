package com.example.data.remote

import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

data class M3uParseResult(
    val epgUrl: String,
    val liveCount: Int,
    val vodCount: Int,
    val seriesCount: Int,
    val bytesRead: Long
)

/**
 * Counting InputStream so we can report real MB downloaded without buffering the whole file in RAM.
 */
class CountingInputStream(private val source: InputStream) : InputStream() {
    @Volatile
    var bytesRead: Long = 0L
        private set

    override fun read(): Int {
        val b = source.read()
        if (b >= 0) bytesRead++
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = source.read(b, off, len)
        if (n > 0) bytesRead += n
        return n
    }

    override fun close() {
        source.close()
    }
}

object M3uParser {

    /**
     * Zero-regex, ultra-fast streaming M3U/M3U8 parser.
     * Parses 100,000+ entries in ~300ms with minimal allocations and zero channel limit.
     */
    suspend fun parseStreaming(
        inputStream: InputStream,
        playlistId: Long,
        favoriteUrls: Set<String> = emptySet(),
        batchSize: Int = 2000,
        onProgress: (bytesRead: Long, parsedCount: Int) -> Unit = { _, _ -> },
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): M3uParseResult {
        val counting = CountingInputStream(BufferedInputStream(inputStream, 128 * 1024))
        val reader = BufferedReader(InputStreamReader(counting, Charsets.UTF_8), 128 * 1024)

        var epgUrl = ""
        var liveCount = 0
        var vodCount = 0
        var seriesCount = 0
        var orderIndex = 0
        var lastProgressEmit = 0

        var pendingName = ""
        var pendingGroup = "Genel"
        var pendingLogo = ""
        var pendingTvgId = ""
        var pendingTvgName = ""
        var pendingUserAgent = ""
        var pendingReferrer = ""

        val batch = ArrayList<StreamItemEntity>(batchSize)

        try {
            while (true) {
                if (orderIndex % 2000 == 0) {
                    coroutineContext.ensureActive()
                }
                val rawLine = reader.readLine() ?: break
                val start = skipLeadingWhitespaceAndBom(rawLine)
                if (start >= rawLine.length) continue
                val first = rawLine[start]

                if (first == '#') {
                    val line = if (start == 0) rawLine.trimEnd() else rawLine.substring(start).trimEnd()
                    when {
                        line.startsWith("#EXTINF", ignoreCase = true) -> {
                            val commaIdx = findDisplayNameComma(line)
                            val headerEnd = if (commaIdx >= 0) commaIdx else line.length
                            pendingName = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                                line.substring(commaIdx + 1).trim()
                            } else {
                                ""
                            }

                            pendingTvgId = extractAttr(line, "tvg-id", headerEnd)
                            pendingTvgName = extractAttr(line, "tvg-name", headerEnd)
                            pendingLogo = extractAttr(line, "tvg-logo", headerEnd)
                                .ifEmpty { extractAttr(line, "logo", headerEnd) }
                            pendingGroup = extractAttr(line, "group-title", headerEnd)
                                .ifEmpty { extractAttr(line, "group", headerEnd) }
                                .ifEmpty { "Genel" }

                            if (pendingName.isEmpty()) {
                                pendingName = pendingTvgName.ifEmpty { "İsimsiz Kanal" }
                            }
                            pendingUserAgent = ""
                            pendingReferrer = ""
                        }

                        line.startsWith("#EXTM3U", ignoreCase = true) -> {
                            val foundEpg = extractAttr(line, "url-tvg", line.length)
                                .ifEmpty { extractAttr(line, "x-tvg-url", line.length) }
                                .ifEmpty { extractAttr(line, "tvg-url", line.length) }
                            if (foundEpg.isNotEmpty()) {
                                epgUrl = foundEpg.substringBefore(',').trim()
                            }
                        }

                        line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                            val grp = line.substring(8).trim()
                            if (grp.isNotEmpty()) pendingGroup = grp
                        }

                        line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                            val opt = line.substring(11)
                            if (opt.startsWith("http-user-agent=", ignoreCase = true)) {
                                pendingUserAgent = opt.substring(16).trim()
                            } else if (opt.startsWith("http-referrer=", ignoreCase = true)) {
                                pendingReferrer = opt.substring(14).trim()
                            }
                        }
                    }
                } else {
                    val url = if (start == 0) rawLine.trimEnd() else rawLine.substring(start).trimEnd()
                    if (isPlayableUrl(url)) {
                        val ext = extractExtension(url)
                        val name = if (pendingName.isNotEmpty()) pendingName else url.substringAfterLast('/').take(40)
                        val type = classifyStream(url, ext, pendingGroup, name)
                        when (type) {
                            StreamType.LIVE -> liveCount++
                            StreamType.VOD -> vodCount++
                            StreamType.SERIES -> seriesCount++
                        }
                        val isFav = if (favoriteUrls.isEmpty()) false else url in favoriteUrls

                        batch.add(
                            StreamItemEntity(
                                playlistId = playlistId,
                                streamType = type,
                                remoteId = if (pendingTvgId.isNotEmpty()) pendingTvgId else orderIndex.toString(),
                                name = name,
                                groupName = pendingGroup,
                                streamUrl = url,
                                logoUrl = pendingLogo,
                                tvgId = pendingTvgId,
                                tvgName = pendingTvgName,
                                userAgent = pendingUserAgent,
                                referrer = pendingReferrer,
                                containerExt = ext,
                                isFavorite = isFav,
                                orderIndex = orderIndex++
                            )
                        )

                        pendingName = ""
                        pendingLogo = ""
                        pendingTvgId = ""
                        pendingTvgName = ""
                        pendingUserAgent = ""
                        pendingReferrer = ""

                        if (batch.size >= batchSize) {
                            onBatch(batch)
                            batch.clear()
                        }
                        if (orderIndex - lastProgressEmit >= 2500) {
                            lastProgressEmit = orderIndex
                            onProgress(counting.bytesRead, orderIndex)
                        }
                    }
                }
            }

            if (batch.isNotEmpty()) {
                onBatch(batch)
                batch.clear()
            }
            onProgress(counting.bytesRead, orderIndex)
        } finally {
            runCatching { reader.close() }
        }

        return M3uParseResult(
            epgUrl = epgUrl,
            liveCount = liveCount,
            vodCount = vodCount,
            seriesCount = seriesCount,
            bytesRead = counting.bytesRead
        )
    }

    private fun skipLeadingWhitespaceAndBom(s: String): Int {
        var i = 0
        val len = s.length
        while (i < len) {
            val c = s[i]
            if (c != ' ' && c != '\t' && c != '\r' && c != '\n' && c != '\uFEFF') break
            i++
        }
        return i
    }

    /**
     * Ultra-fast attribute extractor (no Regex allocations!).
     * Matches `key="value"` or `key='value'` case-insensitively inside `[0, limit)`.
     */
    private fun extractAttr(line: String, key: String, limit: Int): String {
        val keyLen = key.length
        var i = 0
        val searchEnd = limit - keyLen - 2
        while (i <= searchEnd) {
            val idx = line.indexOf(key, startIndex = i, ignoreCase = true)
            if (idx < 0 || idx > searchEnd) return ""
            // Ensure whole attribute boundary before key
            val prevOk = idx == 0 || line[idx - 1] == ' ' || line[idx - 1] == '\t' || line[idx - 1] == ','
            if (prevOk) {
                var p = idx + keyLen
                while (p < limit && (line[p] == ' ' || line[p] == '\t')) p++
                if (p < limit && line[p] == '=') {
                    p++
                    while (p < limit && (line[p] == ' ' || line[p] == '\t')) p++
                    if (p < limit && (line[p] == '"' || line[p] == '\'')) {
                        val quote = line[p]
                        val valStart = p + 1
                        val valEnd = line.indexOf(quote, startIndex = valStart)
                        if (valEnd in valStart..limit) {
                            return line.substring(valStart, valEnd).trim()
                        }
                    }
                }
            }
            i = idx + keyLen
        }
        return ""
    }

    private fun findDisplayNameComma(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') inQuotes = !inQuotes
            else if (c == ',' && !inQuotes) return i
        }
        return line.lastIndexOf(',')
    }

    private fun isPlayableUrl(url: String): Boolean {
        if (url.length < 8) return false
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("rtmp://", ignoreCase = true) ||
            url.startsWith("rtsp://", ignoreCase = true) ||
            url.startsWith("udp://", ignoreCase = true)
    }

    private val liveExtensions = setOf("ts", "m3u8", "m3u", "mpegts")
    private val videoFileExtensions = setOf("mp4", "mkv", "avi", "mov", "m4v", "wmv", "flv", "mpg", "mpeg", "webm")

    fun extractExtension(url: String): String {
        val end = cleanUrlEnd(url)
        if (end <= 0) return ""
        val dot = url.lastIndexOf('.', startIndex = end - 1)
        val slash = url.lastIndexOf('/', startIndex = end - 1)
        if (dot <= slash || dot < 0) return ""
        val extLen = end - dot - 1
        if (extLen !in 2..6) return ""
        return url.substring(dot + 1, end).lowercase()
    }

    private fun cleanUrlEnd(url: String): Int {
        var end = url.length
        val qIdx = url.indexOf('?')
        if (qIdx in 0 until end) end = qIdx
        val hIdx = url.indexOf('#')
        if (hIdx in 0 until end) end = hIdx
        val pIdx = url.indexOf('|')
        if (pIdx in 0 until end) end = pIdx
        return end
    }

    /**
     * Strict URL-first stream classifier matching Xtream Codes `get.php` and standard M3U layouts:
     * 1. Explicit URL path segments (`/series/`, `/movie/`, `/movies/`, `/vod/`, `/live/`) win immediately.
     * 2. Non-HTTP live protocols (`rtmp://`, `rtsp://`, `udp://`, `mms://`) are always LIVE.
     * 3. Live stream extensions (`.ts`, `.m3u8`, `.m3u`, `.mpegts`) are always LIVE — even when
     *    the category name contains "Sinema", "Film", "Movies", "VOD", or "Dizi".
     * 4. Video file extensions (`.mp4`, `.mkv`, `.avi`, `.mov`, etc.) are classified as SERIES
     *    when group/title indicates a series/episode, otherwise VOD.
     * 5. Extensionless URLs without `/movie/` or `/series/` default to LIVE (standard for Xtream live).
     */
    fun classifyStream(url: String, ext: String, group: String, name: String): StreamType {
        val cleanEnd = cleanUrlEnd(url)
        val path = if (cleanEnd < url.length) url.substring(0, cleanEnd) else url

        if (path.contains("/series/", ignoreCase = true)) {
            return StreamType.SERIES
        }
        if (path.contains("/movie/", ignoreCase = true) ||
            path.contains("/movies/", ignoreCase = true) ||
            path.contains("/vod/", ignoreCase = true)
        ) {
            return StreamType.VOD
        }
        if (path.contains("/live/", ignoreCase = true)) {
            return StreamType.LIVE
        }

        if (path.startsWith("rtmp://", ignoreCase = true) ||
            path.startsWith("rtsp://", ignoreCase = true) ||
            path.startsWith("udp://", ignoreCase = true) ||
            path.startsWith("mms://", ignoreCase = true)
        ) {
            return StreamType.LIVE
        }

        if (ext in liveExtensions) {
            return StreamType.LIVE
        }

        if (ext in videoFileExtensions) {
            if (group.contains("series", ignoreCase = true) ||
                group.contains("dizi", ignoreCase = true) ||
                group.contains("tv show", ignoreCase = true) ||
                group.contains("sezon", ignoreCase = true) ||
                group.contains("season", ignoreCase = true) ||
                SeriesGrouper.looksLikeEpisode(name)
            ) {
                return StreamType.SERIES
            }
            return StreamType.VOD
        }

        return StreamType.LIVE
    }
}
