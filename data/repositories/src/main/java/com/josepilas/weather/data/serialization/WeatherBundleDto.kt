package com.josepilas.weather.data.serialization

import com.josepilas.weather.core.common.model.AirQuality
import com.josepilas.weather.core.common.model.CurrentWeather
import com.josepilas.weather.core.common.model.DailyForecast
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherLocation
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Serializable mirror of the domain model used ONLY for cache persistence
 * (Room stores the JSON blob). Keeping DTOs separate means domain models stay
 * free of annotation noise and can evolve independently.
 */
@Serializable
data class WeatherBundleDto(
    val location: LocationDto,
    val current: CurrentDto,
    val hourly: List<HourlyDto> = emptyList(),
    val daily: List<DailyDto> = emptyList(),
    val airQuality: AirQualityDto? = null,
    val providerId: String,
    val fetchedAtMillis: Long,
)

@Serializable
data class LocationDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val countryCode: String? = null,
    val admin1: String? = null,
    val countryName: String? = null,
    val isCurrentLocation: Boolean = false,
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
data class CurrentDto(
    val timeIso: String,
    val temperatureC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val humidityPercent: Int? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean,
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val windDirectionDeg: Int? = null,
    val pressureHpa: Double? = null,
    val cloudCoverPercent: Int? = null,
    val uvIndex: Double? = null,
)

@Serializable
data class HourlyDto(
    val timeIso: String,
    val temperatureC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val precipitationProbabilityPercent: Int? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val windDirectionDeg: Int? = null,
    val humidityPercent: Int? = null,
    val uvIndex: Double? = null,
    val isDay: Boolean,
)

@Serializable
data class DailyDto(
    val dateIso: String,
    val weatherCode: Int? = null,
    val maxTemperatureC: Double? = null,
    val minTemperatureC: Double? = null,
    val apparentMaxC: Double? = null,
    val apparentMinC: Double? = null,
    val sunriseIso: String? = null,
    val sunsetIso: String? = null,
    val precipitationProbabilityPercent: Int? = null,
    val precipitationSumMm: Double? = null,
    val windMaxKmh: Double? = null,
    val windGustMaxKmh: Double? = null,
    val windDirectionDeg: Int? = null,
    val uvIndexMax: Double? = null,
)

@Serializable
data class AirQualityDto(
    val timeIso: String,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val usAqi: Int? = null,
    val europeanAqi: Int? = null,
)

// -------------------------- mappers --------------------------

fun WeatherBundle.toDto(): WeatherBundleDto = WeatherBundleDto(
    location = location.toDto(),
    current = current.toDto(),
    hourly = hourly.map { it.toDto() },
    daily = daily.map { it.toDto() },
    airQuality = airQuality?.toDto(),
    providerId = providerId,
    fetchedAtMillis = fetchedAt.toEpochMilli(),
)

fun WeatherBundleDto.toBundle(): WeatherBundle = WeatherBundle(
    location = location.toModel(),
    current = current.toModel(),
    hourly = hourly.map { it.toModel() },
    daily = daily.map { it.toModel() },
    airQuality = airQuality?.toModel(),
    providerId = providerId,
    fetchedAt = Instant.ofEpochMilli(fetchedAtMillis),
)

private fun WeatherLocation.toDto() = LocationDto(
    id, name, latitude, longitude, timezone, countryCode, admin1, countryName,
    isCurrentLocation, isFavorite, sortOrder,
)

private fun LocationDto.toModel() = WeatherLocation(
    id, name, latitude, longitude, timezone, countryCode, admin1, countryName,
    isCurrentLocation, isFavorite, sortOrder,
)

private fun CurrentWeather.toDto() = CurrentDto(
    timeIso = time.toString(),
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    humidityPercent = humidityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    isDay = isDay,
    windSpeedKmh = windSpeedKmh,
    windGustKmh = windGustKmh,
    windDirectionDeg = windDirectionDeg,
    pressureHpa = pressureHpa,
    cloudCoverPercent = cloudCoverPercent,
    uvIndex = uvIndex,
)

private fun CurrentDto.toModel() = CurrentWeather(
    time = runCatching { LocalDateTime.parse(timeIso) }.getOrElse { LocalDateTime.now() },
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    humidityPercent = humidityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    isDay = isDay,
    windSpeedKmh = windSpeedKmh,
    windGustKmh = windGustKmh,
    windDirectionDeg = windDirectionDeg,
    pressureHpa = pressureHpa,
    cloudCoverPercent = cloudCoverPercent,
    uvIndex = uvIndex,
)

private fun HourlyForecast.toDto() = HourlyDto(
    timeIso = time.toString(),
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    windSpeedKmh = windSpeedKmh,
    windGustKmh = windGustKmh,
    windDirectionDeg = windDirectionDeg,
    humidityPercent = humidityPercent,
    uvIndex = uvIndex,
    isDay = isDay,
)

private fun HourlyDto.toModel() = HourlyForecast(
    time = runCatching { LocalDateTime.parse(timeIso) }.getOrElse { LocalDateTime.now() },
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    windSpeedKmh = windSpeedKmh,
    windGustKmh = windGustKmh,
    windDirectionDeg = windDirectionDeg,
    humidityPercent = humidityPercent,
    uvIndex = uvIndex,
    isDay = isDay,
)

private fun DailyForecast.toDto() = DailyDto(
    dateIso = date.toString(),
    weatherCode = weatherCode,
    maxTemperatureC = maxTemperatureC,
    minTemperatureC = minTemperatureC,
    apparentMaxC = apparentMaxC,
    apparentMinC = apparentMinC,
    sunriseIso = sunrise?.toString(),
    sunsetIso = sunset?.toString(),
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationSumMm = precipitationSumMm,
    windMaxKmh = windMaxKmh,
    windGustMaxKmh = windGustMaxKmh,
    windDirectionDeg = windDirectionDeg,
    uvIndexMax = uvIndexMax,
)

private fun DailyDto.toModel() = DailyForecast(
    date = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() },
    weatherCode = weatherCode,
    maxTemperatureC = maxTemperatureC,
    minTemperatureC = minTemperatureC,
    apparentMaxC = apparentMaxC,
    apparentMinC = apparentMinC,
    sunrise = sunriseIso?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
    sunset = sunsetIso?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationSumMm = precipitationSumMm,
    windMaxKmh = windMaxKmh,
    windGustMaxKmh = windGustMaxKmh,
    windDirectionDeg = windDirectionDeg,
    uvIndexMax = uvIndexMax,
)

private fun AirQuality.toDto() = AirQualityDto(time.toString(), pm25, pm10, usAqi, europeanAqi)

private fun AirQualityDto.toModel() = AirQuality(
    time = runCatching { LocalDateTime.parse(timeIso) }.getOrElse { LocalDateTime.now() },
    pm25 = pm25,
    pm10 = pm10,
    usAqi = usAqi,
    europeanAqi = europeanAqi,
)
