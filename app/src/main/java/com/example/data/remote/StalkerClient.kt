package com.example.data.remote

import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class StalkerSession(
    val apiEndpoint: String,
    val token: String,
    val macAddress: String,
    val serverUrl: String
)

class StalkerClient(private val httpClient: OkHttpClient) {

    @Volatile
    var globalUserAgent: String = ""

    private fun normalizePortalUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        return cleaned
    }

    private fun endpointCandidates(rawUrl: String): List<String> {
        val base = normalizePortalUrl(rawUrl)
        val stripped = base.removeSuffix("/c").removeSuffix("/stalker_portal").trimEnd('/')
        return listOf(
            "$stripped/portal.php",
            "$stripped/stalker_portal/server/load.php",
            "$stripped/server/load.php",
            "$base/server/load.php"
        ).distinct()
    }

    private suspend fun stalkerGet(
        endpoint: String,
        mac: String,
        token: String,
        query: String
    ): String = withContext(Dispatchers.IO) {
        val encodedMac = URLEncoder.encode(mac.trim().uppercase(), "UTF-8")
        val sep = if (endpoint.contains("?")) "&" else "?"
        val ua = globalUserAgent.ifBlank {
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        }
        val requestBuilder = Request.Builder()
            .url("$endpoint$sep$query")
            .header("User-Agent", ua)
            .header("Cookie", "mac=$encodedMac; stb_lang=en; timezone=Europe/Istanbul")
            .header("X-User-Agent", "Model: MAG250; Link: WiFi")
        if (token.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Stalker portal hatası: HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
    }

    suspend fun handshake(rawPortalUrl: String, macAddress: String): StalkerSession {
        val mac = macAddress.trim().uppercase()
        if (mac.length < 11) {
            throw IllegalStateException("Geçerli bir MAC adresi girin (örn: 00:1A:79:XX:XX:XX)")
        }
        var lastError: Throwable? = null
        for (endpoint in endpointCandidates(rawPortalUrl)) {
            try {
                val body = stalkerGet(
                    endpoint = endpoint,
                    mac = mac,
                    token = "",
                    query = "type=stb&action=handshake&token=&JsHttpRequest=1-xml"
                )
                val js = JSONObject(body).optJSONObject("js") ?: continue
                val token = js.optString("token", "")
                if (token.isNotBlank()) {
                    // Best-effort profile call so portal unlocks channels
                    runCatching {
                        stalkerGet(
                            endpoint = endpoint,
                            mac = mac,
                            token = token,
                            query = "type=stb&action=get_profile&hd=1&JsHttpRequest=1-xml"
                        )
                    }
                    return StalkerSession(
                        apiEndpoint = endpoint,
                        token = token,
                        macAddress = mac,
                        serverUrl = normalizePortalUrl(rawPortalUrl)
                    )
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException(lastError?.message ?: "Stalker portala bağlanılamadı")
    }

    suspend fun fetchLiveChannels(
        playlistId: Long,
        session: StalkerSession,
        favoriteRemoteIds: Set<String>
    ): List<StreamItemEntity> {
        val genreMap = mutableMapOf<String, String>()
        runCatching {
            val gBody = stalkerGet(
                session.apiEndpoint,
                session.macAddress,
                session.token,
                "type=itv&action=get_genres&JsHttpRequest=1-xml"
            )
            val arr = JSONObject(gBody).optJSONArray("js")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val title = obj.optString("title", "").trim()
                    if (id.isNotBlank() && title.isNotBlank()) genreMap[id] = title
                }
            }
        }

        val body = stalkerGet(
            session.apiEndpoint,
            session.macAddress,
            session.token,
            "type=itv&action=get_all_channels&JsHttpRequest=1-xml"
        )
        val data = JSONObject(body).optJSONObject("js")?.optJSONArray("data") ?: return emptyList()
        val result = ArrayList<StreamItemEntity>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val cmd = obj.optString("cmd", "")
            if (cmd.isBlank()) continue
            val name = obj.optString("name", "Kanal $id").trim()
            val logo = obj.optString("logo", "").trim()
            val genreId = obj.optString("tv_genre_id", "")
            val group = genreMap[genreId] ?: "Stalker Live"
            // Prefix stalker:// so TrioPlayerEngine/Repository calls create_link dynamically before play
            result.add(
                StreamItemEntity(
                    playlistId = playlistId,
                    streamType = StreamType.LIVE,
                    remoteId = id.ifEmpty { i.toString() },
                    name = name,
                    groupName = group,
                    streamUrl = "stalker://itv|$cmd",
                    logoUrl = logo,
                    isFavorite = id in favoriteRemoteIds,
                    orderIndex = i
                )
            )
        }
        return result
    }

    suspend fun resolveStreamLink(
        rawPortalUrl: String,
        macAddress: String,
        stalkerType: String,
        cmd: String
    ): String {
        val session = handshake(rawPortalUrl, macAddress)
        val encodedCmd = URLEncoder.encode(cmd, "UTF-8")
        val body = stalkerGet(
            session.apiEndpoint,
            session.macAddress,
            session.token,
            "type=$stalkerType&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&JsHttpRequest=1-xml"
        )
        val rawLink = JSONObject(body).optJSONObject("js")?.optString("cmd", "").orEmpty()
        if (rawLink.isBlank()) {
            throw IllegalStateException("Yayın bağlantısı oluşturulamadı")
        }
        return rawLink.replace(Regex("""^(ffmpeg|ffrt|ffrt2|ffrt3)\s+""", RegexOption.IGNORE_CASE), "").trim()
    }

    suspend fun fetchFullProfileData(
        rawPortalUrl: String,
        macAddress: String
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, String>()
        val session = handshake(rawPortalUrl, macAddress)
        result["api_endpoint"] = session.apiEndpoint
        result["mac"] = session.macAddress
        runCatching {
            val profileBody = stalkerGet(
                session.apiEndpoint,
                session.macAddress,
                session.token,
                "type=stb&action=get_profile&hd=1&JsHttpRequest=1-xml"
            )
            val js = JSONObject(profileBody).optJSONObject("js")
            if (js != null) {
                val keys = js.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = js.opt(k)?.toString()?.trim().orEmpty()
                    if (v.isNotBlank() && !v.equals("null", ignoreCase = true) && v.length <= 120) {
                        result[k] = v
                    }
                }
            }
        }
        runCatching {
            val accBody = stalkerGet(
                session.apiEndpoint,
                session.macAddress,
                session.token,
                "type=account_info&action=get_main_info&JsHttpRequest=1-xml"
            )
            val js = JSONObject(accBody).optJSONObject("js")
            if (js != null) {
                val keys = js.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = js.opt(k)?.toString()?.trim().orEmpty()
                    if (v.isNotBlank() && !v.equals("null", ignoreCase = true) && v.length <= 120) {
                        result["account.$k"] = v
                    }
                }
            }
        }
        result
    }
}
