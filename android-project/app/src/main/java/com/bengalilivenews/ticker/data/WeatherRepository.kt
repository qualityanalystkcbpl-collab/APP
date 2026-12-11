package com.bengalilivenews.ticker.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import com.bengalilivenews.ticker.model.CityOption
import com.bengalilivenews.ticker.model.PresetCities
import com.bengalilivenews.ticker.model.WeatherState
import com.bengalilivenews.ticker.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Fetches live Celsius temperature using free Open-Meteo API.
 * Detects approximate city via LocationManager + Geocoder when permission is granted,
 * or resolves user-selected manual city. Caches last successful reading for 2 hours.
 * Never fabricates temperatures if network & cache are both unavailable.
 */
class WeatherRepository(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun refreshWeatherIfNeeded(
        manualCityName: String,
        forceRefresh: Boolean = false
    ): WeatherState = withContext(Dispatchers.IO) {
        val cached = settingsRepository.getCachedWeather()
        val now = System.currentTimeMillis()
        val twoHoursMs = 120L * 60L * 1000L

        val cityChanged = manualCityName.isNotBlank() &&
            !manualCityName.equals(cached.cityName, ignoreCase = true)

        if (!forceRefresh && !cityChanged && cached.hasValidTemperature && (now - cached.updatedAtMillis) < twoHoursMs) {
            return@withContext cached
        }

        val resolvedLocation: Pair<CityOption, Boolean>? = if (manualCityName.isNotBlank()) {
            resolveCityCoordinates(manualCityName)?.let { it to true }
        } else {
            detectApproximateCity()?.let { it to false }
        }

        if (resolvedLocation == null) {
            return@withContext cached
        }

        val (cityOption, isManual) = resolvedLocation
        val tempC = fetchOpenMeteoCelsius(cityOption.latitude, cityOption.longitude)
            ?: return@withContext cached

        val updated = WeatherState(
            cityName = cityOption.name,
            temperatureCelsius = tempC,
            updatedAtMillis = now,
            isManualCity = isManual
        )
        settingsRepository.saveWeather(updated)
        updated
    }

    @SuppressLint("MissingPermission")
    private fun detectApproximateCity(): CityOption? {
        if (!PermissionHelper.hasLocationPermission(context)) {
            return null
        }
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            )
            var bestLocation: Location? = null
            for (provider in providers) {
                if (lm.isProviderEnabled(provider)) {
                    val loc = lm.getLastKnownLocation(provider)
                    if (loc != null && (bestLocation == null || loc.time > bestLocation.time)) {
                        bestLocation = loc
                    }
                }
            }
            val loc = bestLocation ?: return null
            val cityName = reverseGeocodeCity(loc.latitude, loc.longitude) ?: "Local"
            CityOption(cityName, loc.latitude, loc.longitude)
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeCity(lat: Double, lon: Double): String? {
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.ENGLISH)
            val results = geocoder.getFromLocation(lat, lon, 1)
            val addr = results?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveCityCoordinates(cityName: String): CityOption? {
        val preset = PresetCities.list.find { it.name.equals(cityName.trim(), ignoreCase = true) }
        if (preset != null) return preset

        return try {
            val encoded = URLEncoder.encode(cityName.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string().orEmpty())
                val results = json.optJSONArray("results") ?: return null
                if (results.length() == 0) return null
                val first = results.getJSONObject(0)
                CityOption(
                    name = first.optString("name", cityName.trim()),
                    latitude = first.getDouble("latitude"),
                    longitude = first.getDouble("longitude")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOpenMeteoCelsius(lat: Double, lon: Double): Int? {
        return try {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m&timezone=auto"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string().orEmpty())
                val current = json.optJSONObject("current") ?: return null
                if (!current.has("temperature_2m")) return null
                current.getDouble("temperature_2m").roundToInt()
            }
        } catch (_: Exception) {
            null
        }
    }
}
