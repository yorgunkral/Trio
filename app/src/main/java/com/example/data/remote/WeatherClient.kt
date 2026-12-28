package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlin.math.roundToInt

data class WeatherCity(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double
)

data class WeatherInfo(
    val cityName: String,
    val tempC: Int,
    val conditionLabel: String
)

val TURKISH_WEATHER_CITIES = listOf(
    WeatherCity("istanbul", "İstanbul", 41.0082, 28.9784),
    WeatherCity("ankara", "Ankara", 39.9334, 32.8597),
    WeatherCity("izmir", "İzmir", 38.4237, 27.1428),
    WeatherCity("bursa", "Bursa", 40.1885, 29.0610),
    WeatherCity("antalya", "Antalya", 36.8969, 30.7133),
    WeatherCity("trabzon", "Trabzon", 41.0027, 39.7168),
    WeatherCity("adana", "Adana", 37.0000, 35.3213),
    WeatherCity("gaziantep", "Gaziantep", 37.0662, 37.3833),
    WeatherCity("konya", "Konya", 37.8746, 32.4932),
    WeatherCity("diyarbakir", "Diyarbakır", 37.9144, 40.2306),
    WeatherCity("samsun", "Samsun", 41.2867, 36.3300),
    WeatherCity("kayseri", "Kayseri", 38.7312, 35.4787)
)

class WeatherClient(private val httpClient: OkHttpClient) {
    suspend fun fetchCurrent(cityId: String): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        val city = TURKISH_WEATHER_CITIES.firstOrNull { it.id == cityId } ?: return@withContext Result.failure(
            IllegalStateException("Şehir bulunamadı")
        )
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&current=temperature_2m,weather_code"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TrioTV/3.2 (Android)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val cur = JSONObject(resp.body?.string().orEmpty()).optJSONObject("current")
                    ?: throw IllegalStateException("Hava durumu verisi boş")
                val temp = cur.optDouble("temperature_2m", 0.0).roundToInt()
                val code = cur.optInt("weather_code", 0)
                WeatherInfo(
                    cityName = city.name,
                    tempC = temp,
                    conditionLabel = wmoLabelTr(code)
                )
            }
        }
    }

    private fun wmoLabelTr(code: Int): String = when (code) {
        0 -> "Açık"
        1, 2 -> "Az Bulutlu"
        3 -> "Bulutlu"
        45, 48 -> "Sisli"
        51, 53, 55, 56, 57 -> "Çiseleme"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Yağmurlu"
        71, 73, 75, 77, 85, 86 -> "Karlı"
        95, 96, 99 -> "Fırtına"
        else -> "Parçalı Bulutlu"
    }
}
