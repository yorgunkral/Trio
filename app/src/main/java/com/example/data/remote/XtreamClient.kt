package com.example.data.remote

import android.util.Base64
import com.example.data.local.EpgProgramEntity
import com.example.data.local.SeriesEpisode
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class XtreamAccountInfo(
    val status: String,
    val expDateFormatted: String,
    val activeCons: String,
    val maxCons: String,
    val serverUrl: String,
    val timezone: String,
    val epgUrl: String
)

class XtreamClient(private val httpClient: OkHttpClient) {

    private fun normalizeBaseUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        // Strip trailing player_api.php or get.php if pasted by user
        cleaned = cleaned.substringBefore("/player_api.php").substringBefore("/get.php").trimEnd('/')
        return cleaned
    }

    private fun encode(value: String): String = URLEncoder.encode(value.trim(), "UTF-8")

    private suspend fun getJsonText(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TrioTV/3.2 (Android; ExoPlayer)")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Sunucu hatası: HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
    }

    suspend fun authenticate(
        rawServerUrl: String,
        username: String,
        password: String
    ): XtreamAccountInfo {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val apiUrl = "$base/player_api.php?username=$u&password=$p"
        val body = getJsonText(apiUrl)
        val json = JSONObject(body)
        val userInfo = json.optJSONObject("user_info")
            ?: throw IllegalStateException("Geçersiz Xtream sunucu yanıtı")
        val auth = userInfo.optInt("auth", 0)
        val status = userInfo.optString("status", "")
        if (auth == 0 && !status.equals("Active", ignoreCase = true)) {
            throw IllegalStateException("Kullanıcı adı veya şifre hatalı ($status)")
        }
        val expRaw = userInfo.optString("exp_date", "")
        val expFormatted = formatExpDate(expRaw)
        val serverInfo = json.optJSONObject("server_info")
        val timezone = serverInfo?.optString("timezone").orEmpty()
        val epgUrl = "$base/xmltv.php?username=$u&password=$p"

        return XtreamAccountInfo(
            status = status.ifBlank { "Active" },
            expDateFormatted = expFormatted,
            activeCons = userInfo.optString("active_cons", "0"),
            maxCons = userInfo.optString("max_connections", "1"),
            serverUrl = base,
            timezone = timezone,
            epgUrl = epgUrl
        )
    }

    suspend fun fetchLiveStreams(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>
    ): List<StreamItemEntity> {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap("$base/player_api.php?username=$u&password=$p&action=get_live_categories")
        val body = getJsonText("$base/player_api.php?username=$u&password=$p&action=get_live_streams")
        val arr = JSONArray(body)
        val list = ArrayList<StreamItemEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id", "")
            if (streamId.isBlank()) continue
            val catId = obj.optString("category_id", "")
            val groupName = categoryMap[catId] ?: "Canlı TV"
            val name = obj.optString("name", "Kanal $streamId").trim()
            val logo = obj.optString("stream_icon", "").trim()
            val epgId = obj.optString("epg_channel_id", "").trim()
            // Prefer MPEG-TS for ultra-fast ExoPlayer zapping, fallback handled automatically to .m3u8
            val url = "$base/live/$u/$p/$streamId.m3u8"
            list.add(
                StreamItemEntity(
                    playlistId = playlistId,
                    streamType = StreamType.LIVE,
                    remoteId = streamId,
                    name = name,
                    groupName = groupName,
                    streamUrl = url,
                    logoUrl = logo,
                    tvgId = epgId.ifEmpty { streamId },
                    tvgName = name,
                    containerExt = "m3u8",
                    isFavorite = streamId in favoriteRemoteIds,
                    orderIndex = i
                )
            )
        }
        return list
    }

    suspend fun fetchVodStreams(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>
    ): List<StreamItemEntity> {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap("$base/player_api.php?username=$u&password=$p&action=get_vod_categories")
        val body = getJsonText("$base/player_api.php?username=$u&password=$p&action=get_vod_streams")
        val arr = JSONArray(body)
        val list = ArrayList<StreamItemEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id", "")
            if (streamId.isBlank()) continue
            val catId = obj.optString("category_id", "")
            val groupName = categoryMap[catId] ?: "Filmler"
            val ext = obj.optString("container_extension", "mp4").ifBlank { "mp4" }
            val name = obj.optString("name", "Film $streamId").trim()
            val logo = obj.optString("stream_icon", "").trim()
            val rating = obj.optString("rating", "").takeIf { it != "0" && it != "null" }.orEmpty()
            val url = "$base/movie/$u/$p/$streamId.$ext"
            list.add(
                StreamItemEntity(
                    playlistId = playlistId,
                    streamType = StreamType.VOD,
                    remoteId = streamId,
                    name = name,
                    groupName = groupName,
                    streamUrl = url,
                    logoUrl = logo,
                    containerExt = ext,
                    rating = rating,
                    isFavorite = streamId in favoriteRemoteIds,
                    orderIndex = i
                )
            )
        }
        return list
    }

    suspend fun fetchSeries(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>
    ): List<StreamItemEntity> {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap("$base/player_api.php?username=$u&password=$p&action=get_series_categories")
        val body = getJsonText("$base/player_api.php?username=$u&password=$p&action=get_series")
        val arr = JSONArray(body)
        val list = ArrayList<StreamItemEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id", "")
            if (seriesId.isBlank()) continue
            val catId = obj.optString("category_id", "")
            val groupName = categoryMap[catId] ?: "Diziler"
            val name = obj.optString("name", "Dizi $seriesId").trim()
            val cover = obj.optString("cover", "").trim()
            val rating = obj.optString("rating", "").takeIf { it != "0" && it != "null" }.orEmpty()
            val year = obj.optString("releaseDate", "").take(4)
            val plot = obj.optString("plot", "").trim()
            list.add(
                StreamItemEntity(
                    playlistId = playlistId,
                    streamType = StreamType.SERIES,
                    remoteId = seriesId,
                    name = name,
                    groupName = groupName,
                    streamUrl = "", // Episodes resolved on demand via get_series_info
                    logoUrl = cover,
                    rating = rating,
                    year = year,
                    plot = plot,
                    isFavorite = seriesId in favoriteRemoteIds,
                    orderIndex = i
                )
            )
        }
        return list
    }

    suspend fun fetchSeriesEpisodes(
        rawServerUrl: String,
        username: String,
        password: String,
        seriesId: String
    ): List<SeriesEpisode> {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val body = getJsonText("$base/player_api.php?username=$u&password=$p&action=get_series_info&series_id=$seriesId")
        val json = JSONObject(body)
        val episodesObj = json.optJSONObject("episodes") ?: return emptyList()
        val result = mutableListOf<SeriesEpisode>()

        val keys = episodesObj.keys()
        val seasonList = mutableListOf<String>()
        while (keys.hasNext()) seasonList.add(keys.next())
        seasonList.sortBy { it.toIntOrNull() ?: 999 }

        for (seasonKey in seasonList) {
            val epArr = episodesObj.optJSONArray(seasonKey) ?: continue
            val seasonNum = seasonKey.toIntOrNull() ?: 1
            for (i in 0 until epArr.length()) {
                val ep = epArr.optJSONObject(i) ?: continue
                val id = ep.optString("id", "")
                if (id.isBlank()) continue
                val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                val epNum = ep.optInt("episode_num", i + 1)
                val title = ep.optString("title", "Bölüm $epNum").trim()
                val info = ep.optJSONObject("info")
                val duration = info?.optString("duration").orEmpty()
                val plot = info?.optString("plot").orEmpty()
                val thumb = info?.optString("movie_image").orEmpty()
                result.add(
                    SeriesEpisode(
                        id = id,
                        seasonNumber = seasonNum,
                        episodeNumber = epNum,
                        title = title,
                        streamUrl = "$base/series/$u/$p/$id.$ext",
                        duration = duration,
                        containerExt = ext,
                        plot = plot,
                        thumbnailUrl = thumb
                    )
                )
            }
        }
        return result
    }

    suspend fun fetchShortEpg(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        streamId: String,
        channelKey: String
    ): List<EpgProgramEntity> {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val body = runCatching {
            getJsonText("$base/player_api.php?username=$u&password=$p&action=get_short_epg&stream_id=$streamId&limit=4")
        }.getOrNull() ?: return emptyList()

        val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val listings = json.optJSONArray("epg_listings") ?: return emptyList()
        val list = mutableListOf<EpgProgramEntity>()
        for (i in 0 until listings.length()) {
            val item = listings.optJSONObject(i) ?: continue
            val title = decodeMaybeBase64(item.optString("title", ""))
            if (title.isBlank()) continue
            val desc = decodeMaybeBase64(item.optString("description", ""))
            val startTs = item.optLong("start_timestamp", 0L) * 1000L
            val stopTs = item.optLong("stop_timestamp", 0L) * 1000L
            if (startTs > 0 && stopTs > startTs) {
                list.add(
                    EpgProgramEntity(
                        playlistId = playlistId,
                        channelKey = channelKey,
                        title = title,
                        description = desc,
                        startMillis = startTs,
                        endMillis = stopTs
                    )
                )
            }
        }
        return list
    }

    private suspend fun fetchCategoryMap(url: String): Map<String, String> {
        val body = runCatching { getJsonText(url) }.getOrNull() ?: return emptyMap()
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return emptyMap()
        val map = HashMap<String, String>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("category_id", "")
            val name = obj.optString("category_name", "").trim()
            if (id.isNotBlank() && name.isNotBlank()) {
                map[id] = name
            }
        }
        return map
    }

    private fun decodeMaybeBase64(value: String): String {
        if (value.isBlank()) return ""
        return runCatching {
            val decoded = String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8)
            if (decoded.any { it.isLetterOrDigit() }) decoded.trim() else value
        }.getOrDefault(value)
    }

    private fun formatExpDate(raw: String): String {
        val sec = raw.toLongOrNull() ?: return if (raw.equals("null", true) || raw.isBlank()) "Sınırsız" else raw
        if (sec <= 0L) return "Sınırsız"
        val fmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }
        return fmt.format(Date(sec * 1000L))
    }
}
