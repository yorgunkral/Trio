package com.example.data.remote

import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import com.example.data.local.EpgProgramEntity
import com.example.data.local.SeriesEpisode
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStreamReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.coroutineContext

data class XtreamAccountInfo(
    val status: String,
    val expDateFormatted: String,
    val activeCons: String,
    val maxCons: String,
    val serverUrl: String,
    val timezone: String,
    val epgUrl: String
)

data class XtreamFullPanelData(
    val status: String,
    val auth: String,
    val isTrial: String,
    val expDateFormatted: String,
    val createdAtFormatted: String,
    val activeCons: String,
    val maxCons: String,
    val allowedFormats: String,
    val message: String,
    val serverUrl: String,
    val port: String,
    val httpsPort: String,
    val rtmpPort: String,
    val serverProtocol: String,
    val timezone: String,
    val serverTimeNow: String,
    val epgUrl: String,
    val liveCategoriesCount: Int,
    val vodCategoriesCount: Int,
    val seriesCategoriesCount: Int,
    val extraFields: List<Pair<String, String>>
)

class XtreamClient(private val httpClient: OkHttpClient) {

    @Volatile
    var globalUserAgent: String = USER_AGENT

    private fun normalizeBaseUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        cleaned = cleaned.substringBefore("/player_api.php").substringBefore("/get.php").trimEnd('/')
        return cleaned
    }

    private fun encode(value: String): String = URLEncoder.encode(value.trim(), "UTF-8")

    private fun buildGetRequest(
        base: String,
        username: String,
        password: String,
        extraParams: Map<String, String>
    ): Request {
        val urlBuilder = StringBuilder("$base/player_api.php?username=${encode(username)}&password=${encode(password)}")
        for ((k, v) in extraParams) {
            urlBuilder.append('&').append(encode(k)).append('=').append(encode(v))
        }
        return Request.Builder()
            .url(urlBuilder.toString())
            .header("Accept", "*/*")
            .header("User-Agent", globalUserAgent.ifBlank { USER_AGENT })
            .header("Cache-Control", "no-store, no-cache")
            .header("Pragma", "no-cache")
            .get()
            .build()
    }

    private fun buildPostRequest(
        base: String,
        username: String,
        password: String,
        extraParams: Map<String, String>
    ): Request {
        val formBuilder = FormBody.Builder()
            .add("username", username.trim())
            .add("password", password.trim())
        for ((k, v) in extraParams) {
            formBuilder.add(k, v)
        }
        return Request.Builder()
            .url("$base/player_api.php")
            .header("Accept", "*/*")
            .header("User-Agent", globalUserAgent.ifBlank { USER_AGENT })
            .header("Cache-Control", "no-store, no-cache")
            .header("Pragma", "no-cache")
            .post(formBuilder.build())
            .build()
    }

    /**
     * Executes an Xtream `player_api.php` call using standard HTTP GET first and automatically
     * retries with HTTP POST (`application/x-www-form-urlencoded`) if GET is blocked or fails.
     * Caller receives an open Response (inside `use`) for zero-copy streaming into JsonReader.
     */
    private suspend fun executeApiCall(
        base: String,
        username: String,
        password: String,
        extraParams: Map<String, String> = emptyMap()
    ): Response = withContext(Dispatchers.IO) {
        val getReq = buildGetRequest(base, username, password, extraParams)
        var getError: Throwable? = null
        val getResponse = try {
            httpClient.newCall(getReq).execute()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            getError = t
            null
        }

        if (getResponse != null && getResponse.isSuccessful) {
            return@withContext getResponse
        }
        val getStatusCode = getResponse?.code
        runCatching { getResponse?.close() }

        // Fallback to HTTP POST (application/x-www-form-urlencoded) for strict panels
        val postReq = buildPostRequest(base, username, password, extraParams)
        val postResponse = try {
            httpClient.newCall(postReq).execute()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            throw (getError ?: t)
        }

        if (!postResponse.isSuccessful) {
            val postCode = postResponse.code
            runCatching { postResponse.close() }
            val codeText = getStatusCode?.let { "GET $it / POST $postCode" } ?: "POST $postCode"
            throw IllegalStateException("Sunucu hatası: HTTP $codeText")
        }
        postResponse
    }

    private suspend fun getApiJsonText(
        base: String,
        username: String,
        password: String,
        extraParams: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val getText = executeApiCall(base, username, password, extraParams).use { response ->
            response.body?.string().orEmpty()
        }
        if (getText.isNotBlank()) return@withContext getText

        // If GET returned 200 OK with an empty body, try POST explicitly once
        val postReq = buildPostRequest(base, username, password, extraParams)
        httpClient.newCall(postReq).execute().use { response ->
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
        val body = getApiJsonText(base, username, password)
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

    suspend fun fetchFullPanelData(
        rawServerUrl: String,
        username: String,
        password: String
    ): XtreamFullPanelData = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val body = getApiJsonText(base, username, password)
        val json = JSONObject(body)
        val userInfo = json.optJSONObject("user_info")
        val serverInfo = json.optJSONObject("server_info")

        val extra = mutableListOf<Pair<String, String>>()
        val knownUserKeys = setOf(
            "username", "password", "message", "auth", "status",
            "exp_date", "is_trial", "active_cons", "created_at",
            "max_connections", "allowed_output_formats"
        )
        val knownServerKeys = setOf(
            "url", "port", "https_port", "server_protocol",
            "rtmp_port", "timezone", "time_now", "timestamp_now"
        )

        fun collectExtras(obj: JSONObject?, prefix: String, skip: Set<String>) {
            if (obj == null) return
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k in skip) continue
                val v = obj.opt(k)?.toString()?.trim().orEmpty()
                if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) {
                    extra.add("$prefix$k" to v.take(120))
                }
            }
        }
        collectExtras(userInfo, "", knownUserKeys)
        collectExtras(serverInfo, "server.", knownServerKeys)

        val allowedArr = userInfo?.optJSONArray("allowed_output_formats")
        val allowedFormats = if (allowedArr != null) {
            (0 until allowedArr.length()).mapNotNull { i ->
                allowedArr.optString(i).takeIf { it.isNotBlank() }
            }.joinToString(", ")
        } else {
            userInfo?.optString("allowed_output_formats").orEmpty().takeIf { it != "null" }.orEmpty()
        }

        val liveCatCount = runCatching {
            fetchCategoryMap(base, username, password, "get_live_categories").size
        }.getOrDefault(0)
        val vodCatCount = runCatching {
            fetchCategoryMap(base, username, password, "get_vod_categories").size
        }.getOrDefault(0)
        val seriesCatCount = runCatching {
            fetchCategoryMap(base, username, password, "get_series_categories").size
        }.getOrDefault(0)

        val serverHostUrl = serverInfo?.optString("url").orEmpty().takeIf { it.isNotBlank() && it != "null" } ?: base
        val isTrialRaw = userInfo?.optString("is_trial", "").orEmpty()
        val isTrialLabel = when (isTrialRaw) {
            "1", "true" -> "Evet (Deneme)"
            "0", "false" -> "Hayır (Normal)"
            else -> isTrialRaw
        }
        val authRaw = userInfo?.optString("auth", "").orEmpty()
        val authLabel = when (authRaw) {
            "1", "true" -> "Doğrulandı"
            "0", "false" -> "Reddedildi"
            else -> authRaw
        }

        XtreamFullPanelData(
            status = userInfo?.optString("status", "").orEmpty().ifBlank { "Active" },
            auth = authLabel,
            isTrial = isTrialLabel,
            expDateFormatted = formatExpDate(userInfo?.optString("exp_date", "").orEmpty()),
            createdAtFormatted = formatExpDate(userInfo?.optString("created_at", "").orEmpty()),
            activeCons = userInfo?.optString("active_cons", "0").orEmpty(),
            maxCons = userInfo?.optString("max_connections", "").orEmpty(),
            allowedFormats = allowedFormats,
            message = userInfo?.optString("message", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            serverUrl = serverHostUrl,
            port = serverInfo?.optString("port", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            httpsPort = serverInfo?.optString("https_port", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            rtmpPort = serverInfo?.optString("rtmp_port", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            serverProtocol = serverInfo?.optString("server_protocol", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            timezone = serverInfo?.optString("timezone", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            serverTimeNow = serverInfo?.optString("time_now", "").orEmpty().takeIf { it != "null" }.orEmpty(),
            epgUrl = "$base/xmltv.php?username=$u&password=$p",
            liveCategoriesCount = liveCatCount,
            vodCategoriesCount = vodCatCount,
            seriesCategoriesCount = seriesCatCount,
            extraFields = extra
        )
    }

    /**
     * Streams Live TV JSON directly through android.util.JsonReader so even 100MB+ panels
     * never OOM-crash or stall the device.
     */
    suspend fun streamLiveStreams(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>,
        batchSize: Int = 2000,
        onProgress: (Int) -> Unit = {},
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap(base, username, password, "get_live_categories")

        var total = 0
        val batch = ArrayList<StreamItemEntity>(batchSize)

        executeApiCall(base, username, password, mapOf("action" to "get_live_streams")).use { response ->
            val body = response.body ?: return@use
            JsonReader(InputStreamReader(BufferedInputStream(body.byteStream(), 128 * 1024), Charsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return@use
                reader.beginArray()
                while (reader.hasNext()) {
                    if (total % 1000 == 0) coroutineContext.ensureActive()
                    var streamId = ""
                    var name = ""
                    var catId = ""
                    var logo = ""
                    var epgId = ""
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "stream_id" -> streamId = readStringSafe(reader)
                            "name" -> name = readStringSafe(reader).trim()
                            "category_id" -> catId = readStringSafe(reader)
                            "stream_icon" -> logo = readStringSafe(reader).trim()
                            "epg_channel_id" -> epgId = readStringSafe(reader).trim()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (streamId.isNotBlank()) {
                        val groupName = categoryMap[catId] ?: "Canlı TV"
                        batch.add(
                            StreamItemEntity(
                                playlistId = playlistId,
                                streamType = StreamType.LIVE,
                                remoteId = streamId,
                                name = name.ifEmpty { "Kanal $streamId" },
                                groupName = groupName,
                                streamUrl = "$base/live/$u/$p/$streamId.m3u8",
                                logoUrl = logo,
                                tvgId = epgId.ifEmpty { streamId },
                                tvgName = name,
                                containerExt = "m3u8",
                                isFavorite = streamId in favoriteRemoteIds,
                                orderIndex = total++
                            )
                        )
                        if (batch.size >= batchSize) {
                            onBatch(batch)
                            batch.clear()
                            onProgress(total)
                        }
                    }
                }
                reader.endArray()
            }
        }
        if (batch.isNotEmpty()) {
            onBatch(batch)
            batch.clear()
        }
        onProgress(total)
        total
    }

    suspend fun streamVodStreams(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>,
        batchSize: Int = 2000,
        onProgress: (Int) -> Unit = {},
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap(base, username, password, "get_vod_categories")

        var total = 0
        val batch = ArrayList<StreamItemEntity>(batchSize)

        val response = runCatching {
            executeApiCall(base, username, password, mapOf("action" to "get_vod_streams"))
        }.getOrNull()
        response?.use { resp ->
            val body = resp.body ?: return@use
            JsonReader(InputStreamReader(BufferedInputStream(body.byteStream(), 128 * 1024), Charsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return@use
                reader.beginArray()
                while (reader.hasNext()) {
                    if (total % 1000 == 0) coroutineContext.ensureActive()
                    var streamId = ""
                    var name = ""
                    var catId = ""
                    var logo = ""
                    var ext = "mp4"
                    var rating = ""
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "stream_id" -> streamId = readStringSafe(reader)
                            "name" -> name = readStringSafe(reader).trim()
                            "category_id" -> catId = readStringSafe(reader)
                            "stream_icon" -> logo = readStringSafe(reader).trim()
                            "container_extension" -> ext = readStringSafe(reader).ifBlank { "mp4" }
                            "rating" -> rating = readStringSafe(reader).takeIf { it != "0" && it != "null" }.orEmpty()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (streamId.isNotBlank()) {
                        batch.add(
                            StreamItemEntity(
                                playlistId = playlistId,
                                streamType = StreamType.VOD,
                                remoteId = streamId,
                                name = name.ifEmpty { "Film $streamId" },
                                groupName = categoryMap[catId] ?: "Filmler",
                                streamUrl = "$base/movie/$u/$p/$streamId.$ext",
                                logoUrl = logo,
                                containerExt = ext,
                                rating = rating,
                                isFavorite = streamId in favoriteRemoteIds,
                                orderIndex = total++
                            )
                        )
                        if (batch.size >= batchSize) {
                            onBatch(batch)
                            batch.clear()
                            onProgress(total)
                        }
                    }
                }
                reader.endArray()
            }
        }
        if (batch.isNotEmpty()) {
            onBatch(batch)
            batch.clear()
        }
        onProgress(total)
        total
    }

    suspend fun streamSeries(
        playlistId: Long,
        rawServerUrl: String,
        username: String,
        password: String,
        favoriteRemoteIds: Set<String>,
        batchSize: Int = 2000,
        onProgress: (Int) -> Unit = {},
        onBatch: suspend (List<StreamItemEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawServerUrl)
        val u = encode(username)
        val p = encode(password)
        val categoryMap = fetchCategoryMap(base, username, password, "get_series_categories")

        var total = 0
        val batch = ArrayList<StreamItemEntity>(batchSize)

        val response = runCatching {
            executeApiCall(base, username, password, mapOf("action" to "get_series"))
        }.getOrNull()
        response?.use { resp ->
            val body = resp.body ?: return@use
            JsonReader(InputStreamReader(BufferedInputStream(body.byteStream(), 128 * 1024), Charsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return@use
                reader.beginArray()
                while (reader.hasNext()) {
                    if (total % 1000 == 0) coroutineContext.ensureActive()
                    var seriesId = ""
                    var name = ""
                    var catId = ""
                    var cover = ""
                    var rating = ""
                    var year = ""
                    var plot = ""
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "series_id" -> seriesId = readStringSafe(reader)
                            "name" -> name = readStringSafe(reader).trim()
                            "category_id" -> catId = readStringSafe(reader)
                            "cover" -> cover = readStringSafe(reader).trim()
                            "rating" -> rating = readStringSafe(reader).takeIf { it != "0" && it != "null" }.orEmpty()
                            "releaseDate" -> year = readStringSafe(reader).take(4)
                            "plot" -> plot = readStringSafe(reader).trim()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (seriesId.isNotBlank()) {
                        batch.add(
                            StreamItemEntity(
                                playlistId = playlistId,
                                streamType = StreamType.SERIES,
                                remoteId = seriesId,
                                name = name.ifEmpty { "Dizi $seriesId" },
                                groupName = categoryMap[catId] ?: "Diziler",
                                streamUrl = "",
                                logoUrl = cover,
                                rating = rating,
                                year = year,
                                plot = plot,
                                isFavorite = seriesId in favoriteRemoteIds,
                                orderIndex = total++
                            )
                        )
                        if (batch.size >= batchSize) {
                            onBatch(batch)
                            batch.clear()
                            onProgress(total)
                        }
                    }
                }
                reader.endArray()
            }
        }
        if (batch.isNotEmpty()) {
            onBatch(batch)
            batch.clear()
        }
        onProgress(total)
        total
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
        val body = getApiJsonText(
            base = base,
            username = username,
            password = password,
            extraParams = mapOf(
                "action" to "get_series_info",
                "series_id" to seriesId
            )
        )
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
            getApiJsonText(
                base = base,
                username = username,
                password = password,
                extraParams = mapOf(
                    "action" to "get_short_epg",
                    "stream_id" to streamId,
                    "limit" to "4"
                )
            )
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

    private fun readStringSafe(reader: JsonReader): String = when (reader.peek()) {
        JsonToken.NULL -> {
            reader.nextNull()
            ""
        }
        JsonToken.STRING, JsonToken.NUMBER -> reader.nextString()
        JsonToken.BOOLEAN -> reader.nextBoolean().toString()
        else -> {
            reader.skipValue()
            ""
        }
    }

    private suspend fun fetchCategoryMap(
        base: String,
        username: String,
        password: String,
        action: String
    ): Map<String, String> {
        val body = runCatching {
            getApiJsonText(base, username, password, mapOf("action" to action))
        }.getOrNull() ?: return emptyMap()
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

    companion object {
        private const val USER_AGENT = "TrioTV/3.2 (Android; ExoPlayer)"
    }
}
