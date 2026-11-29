package app.olauncher.helper

import android.content.Context
import app.olauncher.R
import app.olauncher.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Weather from Open-Meteo (free, no API key, no account). Only the chosen
 * coordinates are sent; responses are cached for [CACHE_MINUTES] minutes.
 */
object WeatherRepository {

    private const val CACHE_MINUTES = 30
    private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
    private const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"

    data class DayForecast(val dayOfWeek: Int, val code: Int, val max: Int, val min: Int)

    data class Weather(
        val temperature: Int,
        val code: Int,
        val isDay: Boolean,
        val unit: String,
        val days: List<DayForecast>,
    )

    data class Place(val name: String, val detail: String, val latitude: Double, val longitude: Double)

    fun cached(context: Context): Weather? {
        val prefs = Prefs(context)
        if (prefs.weatherCache.isBlank()) return null
        return try {
            parse(JSONObject(prefs.weatherCache), prefs.weatherFahrenheit)
        } catch (e: Exception) {
            null
        }
    }

    fun isStale(context: Context): Boolean {
        val prefs = Prefs(context)
        return prefs.weatherCache.isBlank() || prefs.weatherCacheTime.hasBeenMinutes(CACHE_MINUTES)
    }

    fun clearCache(context: Context) {
        val prefs = Prefs(context)
        prefs.weatherCache = ""
        prefs.weatherCacheTime = 0L
    }

    /** Downloads the latest weather. Returns null if there's no location or the request fails. */
    suspend fun refresh(context: Context): Weather? = withContext(Dispatchers.IO) {
        val prefs = Prefs(context)
        if (!prefs.hasWeatherLocation) return@withContext null
        val unit = if (prefs.weatherFahrenheit) "&temperature_unit=fahrenheit" else ""
        val latitude = String.format(Locale.US, "%.4f", prefs.weatherLatitude)
        val longitude = String.format(Locale.US, "%.4f", prefs.weatherLongitude)
        val url = "$FORECAST_URL?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=5$unit"
        try {
            val body = get(url)
            val weather = parse(JSONObject(body), prefs.weatherFahrenheit)
            prefs.weatherCache = body
            prefs.weatherCacheTime = System.currentTimeMillis()
            weather
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun searchPlaces(query: String): List<Place> = withContext(Dispatchers.IO) {
        val language = Locale.getDefault().language.ifBlank { "en" }
        val url = "$GEOCODING_URL?name=${URLEncoder.encode(query, "UTF-8")}&count=8&language=$language&format=json"
        try {
            val results = JSONObject(get(url)).optJSONArray("results") ?: return@withContext emptyList()
            (0 until results.length()).map {
                val place = results.getJSONObject(it)
                Place(
                    name = place.optString("name"),
                    detail = listOf(place.optString("admin1"), place.optString("country"))
                        .filter { part -> part.isNotBlank() }
                        .joinToString(", "),
                    latitude = place.getDouble("latitude"),
                    longitude = place.getDouble("longitude"),
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK)
                throw IllegalStateException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: JSONObject, fahrenheit: Boolean): Weather {
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val maxes = daily.getJSONArray("temperature_2m_max")
        val mins = daily.getJSONArray("temperature_2m_min")
        val days = (0 until times.length()).map {
            val date = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(times.getString(it))
            val calendar = java.util.Calendar.getInstance().apply { time = date!! }
            DayForecast(
                dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK),
                code = codes.optInt(it),
                max = maxes.optDouble(it).roundToInt(),
                min = mins.optDouble(it).roundToInt(),
            )
        }
        return Weather(
            temperature = current.getDouble("temperature_2m").roundToInt(),
            code = current.optInt("weather_code"),
            isDay = current.optInt("is_day", 1) == 1,
            unit = if (fahrenheit) "°F" else "°",
            days = days,
        )
    }

    /** WMO weather interpretation codes, see open-meteo.com/en/docs */
    fun describe(context: Context, code: Int): String = context.getString(
        when (code) {
            0 -> R.string.weather_clear
            1 -> R.string.weather_mainly_clear
            2 -> R.string.weather_partly_cloudy
            3 -> R.string.weather_overcast
            45, 48 -> R.string.weather_fog
            51, 53, 55 -> R.string.weather_drizzle
            56, 57 -> R.string.weather_freezing_drizzle
            61, 63 -> R.string.weather_rain
            65 -> R.string.weather_heavy_rain
            66, 67 -> R.string.weather_freezing_rain
            71, 73 -> R.string.weather_snow
            75 -> R.string.weather_heavy_snow
            77 -> R.string.weather_snow_grains
            80, 81 -> R.string.weather_showers
            82 -> R.string.weather_heavy_showers
            85, 86 -> R.string.weather_snow_showers
            95 -> R.string.weather_thunderstorm
            96, 99 -> R.string.weather_thunderstorm_hail
            else -> R.string.weather_unknown
        }
    )
}
