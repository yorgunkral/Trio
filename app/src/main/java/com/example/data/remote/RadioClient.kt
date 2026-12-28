package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val favicon: String,
    val country: String,
    val countryCode: String,
    val state: String,
    val language: String,
    val tags: String,
    val codec: String,
    val bitrate: Int,
    val votes: Int,
    val clickCount: Int,
    val homepage: String
)

class RadioClient(private val httpClient: OkHttpClient) {

    suspend fun fetchStations(
        countryCode: String? = "TR",
        tag: String? = null,
        query: String? = null,
        limit: Int = 120
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val params = mutableListOf(
            "hidebroken=true",
            "order=clickcount",
            "reverse=true",
            "limit=$limit"
        )
        if (!countryCode.isNullOrBlank()) {
            params.add("countrycode=${enc(countryCode.uppercase())}")
        }
        if (!tag.isNullOrBlank()) {
            params.add("tag=${enc(tag.lowercase())}")
        }
        if (!query.isNullOrBlank()) {
            params.add("name=${enc(query.trim())}")
        }
        val qs = params.joinToString("&")
        var lastError: Throwable? = null

        for (host in RADIO_HOSTS) {
            try {
                val request = Request.Builder()
                    .url("$host/json/stations/search?$qs")
                    .header("User-Agent", "TrioTV/3.2 (Android)")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Radyo sunucu hatası (HTTP ${resp.code})")
                    }
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONArray(body)
                    val list = ArrayList<RadioStation>(arr.length())
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val resolved = obj.optString("url_resolved").trim()
                            .ifBlank { obj.optString("url").trim() }
                        if (resolved.isBlank() ||
                            (!resolved.startsWith("http://", true) && !resolved.startsWith("https://", true))
                        ) continue
                        val name = obj.optString("name").trim()
                        if (name.isBlank()) continue
                        list.add(
                            RadioStation(
                                id = obj.optString("stationuuid").ifBlank { "$i-$name" },
                                name = name,
                                streamUrl = resolved,
                                favicon = obj.optString("favicon").trim(),
                                country = obj.optString("country").trim(),
                                countryCode = obj.optString("countrycode").trim(),
                                state = obj.optString("state").trim(),
                                language = obj.optString("language").trim(),
                                tags = obj.optString("tags").trim(),
                                codec = obj.optString("codec").trim(),
                                bitrate = obj.optInt("bitrate", 0),
                                votes = obj.optInt("votes", 0),
                                clickCount = obj.optInt("clickcount", 0),
                                homepage = obj.optString("homepage").trim()
                            )
                        )
                    }
                    return@withContext Result.success(list)
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("Radyolar yüklenemedi"))
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        private val RADIO_HOSTS = listOf(
            "https://de1.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info"
        )
    }
}
