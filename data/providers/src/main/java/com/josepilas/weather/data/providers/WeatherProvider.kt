package com.josepilas.weather.data.providers

import com.josepilas.weather.core.common.model.AirQuality
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherLocation

/**
 * Provider abstraction: the single seam through which weather enters the app.
 *
 * Implementations MUST:
 *  - never invent data: unavailable values are null,
 *  - set WeatherBundle.providerId and fetchedAt faithfully,
 *  - throw only for transport/protocol errors (handled by repositories).
 *
 * Adding a provider later means implementing this interface and registering it
 * in ProviderRegistry — no UI or storage changes.
 */
interface WeatherProvider {
    /** Stable identifier, e.g. "open-meteo". Persisted with snapshots. */
    val id: String

    /** Human-readable name for the About screen (language pack key "provider_<id>"). */
    val displayNameKey: String

    /** How many days ahead this provider can forecast. Used to bound tracking. */
    val maxForecastDays: Int

    /** Fetch current + hourly + daily weather for a coordinate. */
    suspend fun fetchWeather(latitude: Double, longitude: Double, timezoneHint: String?): WeatherBundle

    /** Fetch air quality for a coordinate, or null when the provider has none. */
    suspend fun fetchAirQuality(latitude: Double, longitude: Double): AirQuality?
}

/**
 * Provider capability metadata — used by UI to explain limits honestly
 * (e.g. tracking cannot monitor beyond the horizon).
 */
data class ProviderCapabilities(
    val maxForecastDays: Int,
    val supportsAirQuality: Boolean,
    val supportsRadar: Boolean,
    val attributionKey: String,
)
