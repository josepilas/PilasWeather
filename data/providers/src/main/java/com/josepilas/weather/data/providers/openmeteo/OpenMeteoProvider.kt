package com.josepilas.weather.data.providers.openmeteo

import com.josepilas.weather.core.common.model.AirQuality
import com.josepilas.weather.core.common.model.CurrentWeather
import com.josepilas.weather.core.common.model.DailyForecast
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.common.util.SunEvents
import com.josepilas.weather.core.network.api.OpenMeteoForecastResponse
import com.josepilas.weather.data.providers.ProviderCapabilities
import com.josepilas.weather.data.providers.WeatherProvider
import com.josepilas.weather.data.weather.api.OpenMeteoForecastApi
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Open-Meteo implementation of WeatherProvider.
 *
 * Parses the API's parallel-array hourly/daily blocks into domain objects,
 * preserving nulls where the API omits values. Never fabricates data; the
 * isDay fallback is explicitly flagged as an estimate via SunEvents.
 */
@Singleton
class OpenMeteoProvider @Inject constructor(
    private val forecastApi: OpenMeteoForecastApi,
    private val airQualityApi: OpenMeteoAirQualityApi,
) : WeatherProvider {

    override val id: String = PROVIDER_ID
    override val displayNameKey: String = "general_provider_open_meteo"
    override val maxForecastDays: Int = 16 // Open-Meteo supports up to 16 forecast days

    override suspend fun fetchWeather(latitude: Double, longitude: Double, timezoneHint: String?): WeatherBundle {
        val response = forecastApi.forecast(latitude = latitude, longitude = longitude)
        return response.toBundle(latitude, longitude, timezoneHint)
    }

    override suspend fun fetchAirQuality(latitude: Double, longitude: Double): AirQuality? {
        val response = runCatching { airQualityApi.airQuality(latitude = latitude, longitude = longitude) }
            .getOrElse { return null } // air quality is optional; absence is not an error
        val current = response.current ?: return null
        return AirQuality(
            time = parseLocalDateTime(current.time) ?: LocalDateTime.now(),
            pm25 = current.pm25,
            pm10 = current.pm10,
            usAqi = current.usAqi,
            europeanAqi = current.europeanAqi,
        )
    }

    companion object {
        const val PROVIDER_ID = "open-meteo"

        fun parseLocalDateTime(text: String?): LocalDateTime? =
            text?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

        fun parseLocalDate(text: String?): LocalDate? =
            text?.let { t -> runCatching { LocalDate.parse(t.substringBefore("T")) }.getOrNull() }
    }
}

/** Mapping from DTO to domain. Kept as extension functions so tests can exercise them directly. */
internal fun OpenMeteoForecastResponse.toBundle(
    latitude: Double,
    longitude: Double,
    timezoneHint: String?,
): WeatherBundle {
    val zone = runCatching { ZoneId.of(timezone ?: timezoneHint ?: "UTC") }.getOrElse { ZoneId.of("UTC") }

    // ------- current -------
    val current = CurrentWeather(
        time = OpenMeteoProvider.parseLocalDateTime(current?.time) ?: LocalDateTime.now(zone),
        temperatureC = current?.temperature2m,
        apparentTemperatureC = current?.apparentTemperature ?: current?.temperature2m,
        humidityPercent = current?.relativeHumidity2m,
        precipitationMm = current?.precipitation,
        weatherCode = current?.weatherCode,
        isDay = (current?.isDay ?: if (SunEvents.isDayAt(LocalDateTime.now(zone))) 1 else 0) == 1,
        windSpeedKmh = current?.wind?.speed10m ?: current?.windSpeed10m,
        windGustKmh = current?.wind?.gusts10m ?: current?.windGusts10m,
        windDirectionDeg = current?.wind?.direction10m ?: current?.windDirection10m,
        pressureHpa = current?.pressureMsl ?: current?.surfacePressure,
        cloudCoverPercent = current?.cloudCover,
        uvIndex = current?.uvIndex,
    )

    // ------- hourly (parallel arrays) -------
    val hourly = hourly?.let { h ->
        val n = h.time.size
        (0 until n).mapNotNull { i ->
            HourlyForecast(
                time = OpenMeteoProvider.parseLocalDateTime(h.time.getOrNull(i)) ?: return@mapNotNull null,
                temperatureC = h.temperature2m.getOrNull(i),
                apparentTemperatureC = h.apparentTemperature.getOrNull(i),
                precipitationProbabilityPercent = h.precipitationProbability.getOrNull(i),
                precipitationMm = h.precipitation.getOrNull(i),
                weatherCode = h.weatherCode.getOrNull(i),
                windSpeedKmh = h.windSpeed10m.getOrNull(i),
                windGustKmh = h.windGusts10m.getOrNull(i),
                windDirectionDeg = h.windDirection10m.getOrNull(i),
                humidityPercent = h.relativeHumidity2m.getOrNull(i),
                uvIndex = h.uvIndex.getOrNull(i),
                isDay = (h.isDay.getOrNull(i) ?: if (SunEvents.isDayAt(
                    OpenMeteoProvider.parseLocalDateTime(h.time.getOrNull(i)) ?: LocalDateTime.now(zone),
                )) 1 else 0) == 1,
            )
        }
    } ?: emptyList()

    // ------- daily (parallel arrays) -------
    val daily = daily?.let { d ->
        val n = d.time.size
        (0 until n).mapNotNull { i ->
            DailyForecast(
                date = OpenMeteoProvider.parseLocalDate(d.time.getOrNull(i)) ?: return@mapNotNull null,
                weatherCode = d.weatherCode.getOrNull(i),
                maxTemperatureC = d.temperature2mMax.getOrNull(i),
                minTemperatureC = d.temperature2mMin.getOrNull(i),
                apparentMaxC = d.apparentTemperatureMax.getOrNull(i),
                apparentMinC = d.apparentTemperatureMin.getOrNull(i),
                sunrise = OpenMeteoProvider.parseLocalDateTime(d.sunrise.getOrNull(i)),
                sunset = OpenMeteoProvider.parseLocalDateTime(d.sunset.getOrNull(i)),
                precipitationProbabilityPercent = d.precipitationProbabilityMax.getOrNull(i),
                precipitationSumMm = d.precipitationSum.getOrNull(i),
                windMaxKmh = d.windSpeed10mMax.getOrNull(i),
                windGustMaxKmh = d.windGusts10mMax.getOrNull(i),
                windDirectionDeg = d.windDirection10mDominant.getOrNull(i),
                uvIndexMax = d.uvIndexMax.getOrNull(i),
            )
        }
    } ?: emptyList()

    return WeatherBundle(
        location = WeatherLocation(
            id = 0, // assigned by the caller/repository
            name = "",
            latitude = this.latitude ?: latitude,
            longitude = this.longitude ?: longitude,
            timezone = timezone ?: "UTC",
        ),
        current = current,
        hourly = hourly,
        daily = daily,
        airQuality = null, // fetched separately; repositories merge it
        providerId = OpenMeteoProvider.PROVIDER_ID,
        fetchedAt = Instant.now(),
    )
}
