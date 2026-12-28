package com.example.data.remote

import com.example.data.local.SeriesEpisode
import com.example.data.local.SortMode
import com.example.data.local.StreamItemEntity

data class ParsedEpisodeInfo(
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val episodeTitle: String
)

data class GroupedSeriesCard(
    val key: String,
    val seriesTitle: String,
    val representative: StreamItemEntity,
    val seasonCount: Int,
    val episodeCount: Int,
    val isXtreamSeries: Boolean,
    val episodes: List<SeriesEpisode>
)

object SeriesGrouper {
    // Matches: S01 E02, S01E02, S1.E2, S1-E2
    private val sXeYRegex = Regex("""(?i)[\s._\-:\[(]*\bS(\d{1,2})\s*[._\-]?\s*E(\d{1,4})\b.*""")
    // Matches: 1x02, 02x15
    private val xFormatRegex = Regex("""(?i)[\s._\-:\[(]*\b(\d{1,2})x(\d{1,4})\b.*""")
    // Matches: "1. Sezon 5. Bölüm", "Sezon 2 Bölüm 10"
    private val trSeasonEpisodeRegex = Regex("""(?i)[\s._\-:\[(]*(?:(\d{1,2})\.?\s*sezon|sezon\s*(\d{1,2}))[\s._\-:,]*(?:(\d{1,4})\.?\s*b[öo]l[üu]m|b[öo]l[üu]m\s*(\d{1,4})).*""")
    // Matches: "Season 1 Episode 4"
    private val enSeasonEpisodeRegex = Regex("""(?i)[\s._\-:\[(]*season\s*(\d{1,2})[\s._\-:,]*(?:episode|ep)\s*(\d{1,4}).*""")
    // Matches: "150. Bölüm", "Bölüm 12", "Ep 05", "EP05"
    private val epOnlyRegex = Regex("""(?i)[\s._\-:\[(]*(?:(\d{1,4})\.?\s*b[öo]l[üu]m|b[öo]l[üu]m\s*(\d{1,4})|\bep(?:isode)?\.?\s*(\d{1,4})\b).*""")

    fun looksLikeEpisode(rawName: String): Boolean {
        if (rawName.length < 4) return false
        return sXeYRegex.containsMatchIn(rawName) ||
            trSeasonEpisodeRegex.containsMatchIn(rawName) ||
            enSeasonEpisodeRegex.containsMatchIn(rawName) ||
            xFormatRegex.containsMatchIn(rawName) ||
            epOnlyRegex.containsMatchIn(rawName)
    }

    fun parse(rawName: String): ParsedEpisodeInfo {
        val cleaned = rawName.trim()

        sXeYRegex.find(cleaned)?.let { m ->
            val season = m.groupValues[1].toIntOrNull() ?: 1
            val ep = m.groupValues[2].toIntOrNull() ?: 1
            val title = cleanSeriesTitle(cleaned.substring(0, m.range.first))
            if (title.isNotEmpty()) {
                return ParsedEpisodeInfo(title, season, ep, "$ep. Bölüm")
            }
        }

        trSeasonEpisodeRegex.find(cleaned)?.let { m ->
            val season = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull() ?: 1
            val ep = (m.groupValues[3].ifEmpty { m.groupValues[4] }).toIntOrNull() ?: 1
            val title = cleanSeriesTitle(cleaned.substring(0, m.range.first))
            if (title.isNotEmpty()) {
                return ParsedEpisodeInfo(title, season, ep, "$ep. Bölüm")
            }
        }

        enSeasonEpisodeRegex.find(cleaned)?.let { m ->
            val season = m.groupValues[1].toIntOrNull() ?: 1
            val ep = m.groupValues[2].toIntOrNull() ?: 1
            val title = cleanSeriesTitle(cleaned.substring(0, m.range.first))
            if (title.isNotEmpty()) {
                return ParsedEpisodeInfo(title, season, ep, "Episode $ep")
            }
        }

        xFormatRegex.find(cleaned)?.let { m ->
            val season = m.groupValues[1].toIntOrNull() ?: 1
            val ep = m.groupValues[2].toIntOrNull() ?: 1
            val title = cleanSeriesTitle(cleaned.substring(0, m.range.first))
            if (title.isNotEmpty()) {
                return ParsedEpisodeInfo(title, season, ep, "$ep. Bölüm")
            }
        }

        epOnlyRegex.find(cleaned)?.let { m ->
            val ep = (m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }).toIntOrNull() ?: 1
            val title = cleanSeriesTitle(cleaned.substring(0, m.range.first))
            if (title.isNotEmpty()) {
                return ParsedEpisodeInfo(title, 1, ep, "$ep. Bölüm")
            }
        }

        return ParsedEpisodeInfo(
            seriesTitle = cleaned,
            seasonNumber = 1,
            episodeNumber = 1,
            episodeTitle = cleaned
        )
    }

    private fun cleanSeriesTitle(raw: String): String {
        return raw
            .trim()
            .trimEnd('-', '_', ':', '|', '.', '(', '[', ' ')
            .trim()
    }

    /**
     * Groups flat M3U episode rows into clean series cards with ordered seasons & episodes.
     * Xtream series items (empty streamUrl) pass through as their own series cards unchanged.
     */
    fun groupSeries(items: List<StreamItemEntity>, sortMode: SortMode = SortMode.AZ): List<GroupedSeriesCard> {
        if (items.isEmpty()) return emptyList()

        val cards = LinkedHashMap<String, MutableList<Pair<StreamItemEntity, ParsedEpisodeInfo>>>()
        val xtreamCards = ArrayList<GroupedSeriesCard>()

        for (item in items) {
            if (item.streamUrl.isBlank()) {
                // Xtream series entry (episodes fetched via get_series_info on demand)
                xtreamCards.add(
                    GroupedSeriesCard(
                        key = "xt_${item.id}",
                        seriesTitle = item.name,
                        representative = item,
                        seasonCount = 0,
                        episodeCount = 0,
                        isXtreamSeries = true,
                        episodes = emptyList()
                    )
                )
            } else {
                val parsed = parse(item.name)
                val normKey = "${item.groupName.lowercase()}|${parsed.seriesTitle.lowercase()}"
                cards.getOrPut(normKey) { mutableListOf() }.add(item to parsed)
            }
        }

        val m3uCards = cards.entries.map { (key, entries) ->
            val first = entries.first()
            val bestLogo = entries.firstOrNull { it.first.logoUrl.isNotBlank() }?.first?.logoUrl.orEmpty()
            val episodes = entries
                .sortedWith(compareBy({ it.second.seasonNumber }, { it.second.episodeNumber }, { it.first.name.lowercase() }))
                .map { (stream, parsed) ->
                    SeriesEpisode(
                        id = stream.id.toString(),
                        seasonNumber = parsed.seasonNumber,
                        episodeNumber = parsed.episodeNumber,
                        title = if (parsed.episodeTitle.isNotBlank()) parsed.episodeTitle else stream.name,
                        streamUrl = stream.streamUrl,
                        containerExt = stream.containerExt,
                        thumbnailUrl = stream.logoUrl
                    )
                }
            val seasonCount = episodes.map { it.seasonNumber }.distinct().size
            GroupedSeriesCard(
                key = "m3u_$key",
                seriesTitle = first.second.seriesTitle,
                representative = first.first.copy(
                    name = first.second.seriesTitle,
                    logoUrl = bestLogo
                ),
                seasonCount = seasonCount,
                episodeCount = episodes.size,
                isXtreamSeries = false,
                episodes = episodes
            )
        }

        val combined = xtreamCards + m3uCards
        return when (sortMode) {
            SortMode.AZ -> combined.sortedBy { it.seriesTitle.lowercase() }
            SortMode.ZA -> combined.sortedByDescending { it.seriesTitle.lowercase() }
            SortMode.DEFAULT -> combined.sortedBy { it.representative.orderIndex }
        }
    }
}
