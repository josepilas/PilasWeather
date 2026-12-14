package com.josepilas.weather.core.common.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Provider-agnostic weather domain model.
 *
 * All nullable fields mean "provider did not supply this value" — the UI must
 * handle them gracefully and must never invent values.
 */
data class WeatherLocation(
    val id: Long,                 // stable local id (DB primary key)
    val name: String,             // display name, e.g. "São Paulo"
    val latitude: Double,
    val longitude: Double,
    val timezone: String,         // IANA id, e.g. "America/Sao_Paulo"
    val countryCode: String? = null,
    val admin1: String? = null,   // state / province
    val countryName: String? = null,
    val isCurrentLocation: Boolean = false,
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0,
) {
    val zoneId: ZoneId get() = runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.systemDefault() }
}

data class CurrentWeather(
    val time: LocalDateTime,          // location-local time of observation
    val temperatureC: Double?,
    val apparentTemperatureC: Double?,
    val humidityPercent: Int?,
    val precipitationMm: Double?,
    val weatherCode: Int?,
    val isDay: Boolean,
    val windSpeedKmh: Double?,
    val windGustKmh: Double?,
    val windDirectionDeg: Int?,
    val pressureHpa: Double?,
    val cloudCoverPercent: Int?,
    val uvIndex: Double?,
)

data class HourlyForecast(
    val time: LocalDateTime,         // location-local
    val temperatureC: Double?,
    val apparentTemperatureC: Double?,
    val precipitationProbabilityPercent: Int?,
    val precipitationMm: Double?,
    val weatherCode: Int?,
    val windSpeedKmh: Double?,
    val windGustKmh: Double?,
    val windDirectionDeg: Int?,
    val humidityPercent: Int?,
    val uvIndex: Double?,
    val isDay: Boolean,
)

data class DailyForecast(
    val date: LocalDate,              // location-local calendar day
    val weatherCode: Int?,
    val maxTemperatureC: Double?,
    val minTemperatureC: Double?,
    val apparentMaxC: Double?,
    val apparentMinC: Double?,
    val sunrise: LocalDateTime?,
    val sunset: LocalDateTime?,
    val precipitationProbabilityPercent: Int?,
    val precipitationSumMm: Double?,
    val windMaxKmh: Double?,
    val windGustMaxKmh: Double?,
    val windDirectionDeg: Int?,
    val uvIndexMax: Double?,
)

data class AirQuality(
    val time: LocalDateTime,
    val pm25: Double?,
    val pm10: Double?,
    val usAqi: Int?,
    val europeanAqi: Int?,
)

/** Full weather bundle for one location as returned by the provider abstraction. */
data class WeatherBundle(
    val location: WeatherLocation,
    val current: CurrentWeather,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val airQuality: AirQuality?,
    /** Provider identifier, e.g. "open-meteo" — shown in About/source screens. */
    val providerId: String,
    /** When this bundle was successfully fetched. */
    val fetchedAt: Instant,
) {
    val isStale: Boolean
        get() = fetchedAt.isBefore(Instant.now().minusSeconds(STALE_AFTER_SECONDS))

    companion object {
        const val STALE_AFTER_SECONDS: Long = 60L * 60L * 3L // 3 hours
    }
}

/** Result wrapper distinguishing fresh network data from cached/offline data. */
sealed interface WeatherResult {
    data class Fresh(val bundle: WeatherBundle) : WeatherResult
    data class Cached(val bundle: WeatherBundle) : WeatherResult
    data class Error(val cause: Throwable) : WeatherResult
}
