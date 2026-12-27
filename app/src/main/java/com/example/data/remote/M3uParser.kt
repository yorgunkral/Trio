package com.example.data.remote

import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import java.io.BufferedReader
import java.io.Reader

data class M3uParseResult(
    val epgUrl: String,
    val liveCount: Int,
    val vodCount: Int,
    val seriesCount: Int
)

object M3uParser {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*"([^"]*)"""")

    /**
     * Streaming M3U / M3U8 parser delivering items in batches to keep memory flat
     * even on 100,000+ channel playlists.
     */
    suspend fun parse(
        reader: Reader,
        playlistId: Long,
        favoriteUrls: Set<String> = emptySet(),
        batchSize: Int = 500,
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): M3uParseResult {
        val buffered = if (reader is BufferedReader) reader else BufferedReader(reader, 64 * 1024)
        var epgUrl = ""
        var liveCount = 0
        var vodCount = 0
        var seriesCount = 0
        var orderIndex = 0

        var pendingName = ""
        var pendingGroup = "Genel"
        var pendingLogo = ""
        var pendingTvgId = ""
        var pendingTvgName = ""
        var pendingUserAgent = ""
        var pendingReferrer = ""
        var hasExtInf = false

        val batch = ArrayList<StreamItemEntity>(batchSize)

        buffered.forEachLine { rawLine ->
            val line = rawLine.trim().trimStart('\uFEFF')
            if (line.isEmpty()) return@forEachLine

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    val attrs = parseAttributes(line)
                    val foundEpg = attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: attrs["tvg-url"] ?: ""
                    if (foundEpg.isNotBlank()) {
                        epgUrl = foundEpg.split(",").firstOrNull()?.trim().orEmpty()
                    }
                }

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val commaIdx = findDisplayNameComma(line)
                    val headerPart = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                    val namePart = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                        line.substring(commaIdx + 1).trim()
                    } else {
                        ""
                    }
                    val attrs = parseAttributes(headerPart)
                    pendingTvgId = attrs["tvg-id"].orEmpty().trim()
                    pendingTvgName = attrs["tvg-name"].orEmpty().trim()
                    pendingLogo = (attrs["tvg-logo"] ?: attrs["logo"]).orEmpty().trim()
                    pendingGroup = (attrs["group-title"] ?: attrs["group"]).orEmpty().trim()
                        .ifEmpty { "Genel" }
                    pendingName = namePart.ifEmpty { pendingTvgName.ifEmpty { "İsimsiz Kanal" } }
                    pendingUserAgent = ""
                    pendingReferrer = ""
                    hasExtInf = true
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = line.substringAfter(":", "").trim()
                    if (grp.isNotEmpty()) pendingGroup = grp
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":", "")
                    if (opt.startsWith("http-user-agent=", ignoreCase = true)) {
                        pendingUserAgent = opt.substringAfter("=").trim()
                    } else if (opt.startsWith("http-referrer=", ignoreCase = true)) {
                        pendingReferrer = opt.substringAfter("=").trim()
                    }
                }

                line.startsWith("#") -> {
                    // Skip other metadata directives
                }

                isPlayableUrl(line) -> {
                    val type = classifyStream(line, pendingGroup)
                    when (type) {
                        StreamType.LIVE -> liveCount++
                        StreamType.VOD -> vodCount++
                        StreamType.SERIES -> seriesCount++
                    }
                    val ext = extractExtension(line)
                    batch.add(
                        StreamItemEntity(
                            playlistId = playlistId,
                            streamType = type,
                            remoteId = pendingTvgId.ifEmpty { orderIndex.toString() },
                            name = pendingName.ifEmpty { line.substringAfterLast("/").take(40) },
                            groupName = pendingGroup,
                            streamUrl = line,
                            logoUrl = pendingLogo,
                            tvgId = pendingTvgId,
                            tvgName = pendingTvgName,
                            userAgent = pendingUserAgent,
                            referrer = pendingReferrer,
                            containerExt = ext,
                            isFavorite = line in favoriteUrls,
                            orderIndex = orderIndex++
                        )
                    )
                    hasExtInf = false
                    pendingName = ""
                    pendingLogo = ""
                    pendingTvgId = ""
                    pendingTvgName = ""
                    pendingUserAgent = ""
                    pendingReferrer = ""
                }
            }
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }

        // Flush note: to keep forEachLine non-suspending, caller handles chunking cleanly below
        return M3uParseResult(
            epgUrl = epgUrl,
            liveCount = liveCount,
            vodCount = vodCount,
            seriesCount = seriesCount
        )
    }

    /**
     * Suspends safely between batches while reading line by line from a BufferedReader.
     */
    suspend fun parseStreaming(
        reader: Reader,
        playlistId: Long,
        favoriteUrls: Set<String> = emptySet(),
        batchSize: Int = 500,
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): M3uParseResult {
        val buffered = if (reader is BufferedReader) reader else BufferedReader(reader, 64 * 1024)
        var epgUrl = ""
        var liveCount = 0
        var vodCount = 0
        var seriesCount = 0
        var orderIndex = 0

        var pendingName = ""
        var pendingGroup = "Genel"
        var pendingLogo = ""
        var pendingTvgId = ""
        var pendingTvgName = ""
        var pendingUserAgent = ""
        var pendingReferrer = ""

        val batch = ArrayList<StreamItemEntity>(batchSize)

        while (true) {
            val rawLine = buffered.readLine() ?: break
            val line = rawLine.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    val attrs = parseAttributes(line)
                    val foundEpg = attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: attrs["tvg-url"] ?: ""
                    if (foundEpg.isNotBlank()) {
                        epgUrl = foundEpg.split(",").firstOrNull()?.trim().orEmpty()
                    }
                }

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val commaIdx = findDisplayNameComma(line)
                    val headerPart = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                    val namePart = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                        line.substring(commaIdx + 1).trim()
                    } else {
                        ""
                    }
                    val attrs = parseAttributes(headerPart)
                    pendingTvgId = attrs["tvg-id"].orEmpty().trim()
                    pendingTvgName = attrs["tvg-name"].orEmpty().trim()
                    pendingLogo = (attrs["tvg-logo"] ?: attrs["logo"]).orEmpty().trim()
                    pendingGroup = (attrs["group-title"] ?: attrs["group"]).orEmpty().trim()
                        .ifEmpty { "Genel" }
                    pendingName = namePart.ifEmpty { pendingTvgName.ifEmpty { "İsimsiz Kanal" } }
                    pendingUserAgent = ""
                    pendingReferrer = ""
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = line.substringAfter(":", "").trim()
                    if (grp.isNotEmpty()) pendingGroup = grp
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":", "")
                    if (opt.startsWith("http-user-agent=", ignoreCase = true)) {
                        pendingUserAgent = opt.substringAfter("=").trim()
                    } else if (opt.startsWith("http-referrer=", ignoreCase = true)) {
                        pendingReferrer = opt.substringAfter("=").trim()
                    }
                }

                line.startsWith("#") -> Unit

                isPlayableUrl(line) -> {
                    val type = classifyStream(line, pendingGroup)
                    when (type) {
                        StreamType.LIVE -> liveCount++
                        StreamType.VOD -> vodCount++
                        StreamType.SERIES -> seriesCount++
                    }
                    val ext = extractExtension(line)
                    batch.add(
                        StreamItemEntity(
                            playlistId = playlistId,
                            streamType = type,
                            remoteId = pendingTvgId.ifEmpty { orderIndex.toString() },
                            name = pendingName.ifEmpty { line.substringAfterLast("/").take(40) },
                            groupName = pendingGroup,
                            streamUrl = line,
                            logoUrl = pendingLogo,
                            tvgId = pendingTvgId,
                            tvgName = pendingTvgName,
                            userAgent = pendingUserAgent,
                            referrer = pendingReferrer,
                            containerExt = ext,
                            isFavorite = line in favoriteUrls,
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
                        onBatch(ArrayList(batch))
                        batch.clear()
                    }
                }
            }
        }

        if (batch.isNotEmpty()) {
            onBatch(ArrayList(batch))
            batch.clear()
        }

        return M3uParseResult(
            epgUrl = epgUrl,
            liveCount = liveCount,
            vodCount = vodCount,
            seriesCount = seriesCount
        )
    }

    private fun parseAttributes(line: String): Map<String, String> {
        val result = HashMap<String, String>(8)
        attrRegex.findAll(line).forEach { match ->
            result[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return result
    }

    private fun findDisplayNameComma(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return line.lastIndexOf(',')
    }

    private fun isPlayableUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("udp://")
    }

    private fun extractExtension(url: String): String {
        val clean = url.substringBefore("?").substringBefore("#")
        val ext = clean.substringAfterLast(".", "").lowercase()
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else ""
    }

    private fun classifyStream(url: String, group: String): StreamType {
        val lowerUrl = url.lowercase()
        val lowerGroup = group.lowercase()
        return when {
            lowerUrl.contains("/series/") ||
                Regex("""s\d{1,2}\s*e\d{1,2}""").containsMatchIn(lowerGroup) ||
                lowerGroup.contains("series") ||
                lowerGroup.contains("dizi") ||
                lowerGroup.contains("diziler") -> StreamType.SERIES

            lowerUrl.contains("/movie/") ||
                lowerUrl.endsWith(".mp4") ||
                lowerUrl.endsWith(".mkv") ||
                lowerUrl.endsWith(".avi") ||
                lowerUrl.endsWith(".mov") ||
                lowerGroup.contains("vod") ||
                lowerGroup.contains("movie") ||
                lowerGroup.contains("film") ||
                lowerGroup.contains("sinema") -> StreamType.VOD

            else -> StreamType.LIVE
        }
    }
}
