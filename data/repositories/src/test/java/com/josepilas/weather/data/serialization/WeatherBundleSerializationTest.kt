package com.josepilas.weather.data.serialization

import com.josepilas.weather.core.common.model.AirQuality
import com.josepilas.weather.core.common.model.CurrentWeather
import com.josepilas.weather.core.common.model.DailyForecast
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.network.pilasJson
import com.josepilas.weather.data.serialization.toBundle
import com.josepilas.weather.data.serialization.toDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Cache round-trip tests: domain -> DTO -> JSON -> DTO -> domain must be
 * lossless for non-null values and preserve nulls (offline integrity).
 */
class WeatherBundleSerializationTest {

    private fun sampleBundle() = WeatherBundle(
        location = WeatherLocation(
            id = 7, name = "São Paulo", latitude = -23.5475, longitude = -46.63611,
            timezone = "America/Sao_Paulo", countryCode = "BR", admin1 = "São Paulo",
            countryName = "Brazil", isFavorite = true, sortOrder = 1,
        ),
        current = CurrentWeather(
            time = LocalDateTime.of(2026, 12, 13, 15, 0),
            temperatureC = 24.1, apparentTemperatureC = 25.3, humidityPercent = 64,
            precipitationMm = 0.0, weatherCode = 2, isDay = true,
            windSpeedKmh = 14.8, windGustKmh = 27.7, windDirectionDeg = 150,
            pressureHpa = 1014.2, cloudCoverPercent = 40, uvIndex = null,
        ),
        hourly = listOf(
            HourlyForecast(
                time = LocalDateTime.of(2026, 12, 13, 16, 0),
                temperatureC = 23.5, apparentTemperatureC = 24.0,
                precipitationProbabilityPercent = 20, precipitationMm = 0.1,
                weatherCode = 3, windSpeedKmh = 12.0, windGustKmh = null,
                windDirectionDeg = 130, humidityPercent = 70, uvIndex = 1.2, isDay = true,
            ),
        ),
        daily = listOf(
            DailyForecast(
                date = LocalDate.of(2026, 12, 13),
                weatherCode = 2, maxTemperatureC = 27.9, minTemperatureC = 18.2,
                apparentMaxC = 28.1, apparentMinC = 18.9,
                sunrise = LocalDateTime.of(2026, 12, 13, 6, 12),
                sunset = LocalDateTime.of(2026, 12, 13, 19, 48),
                precipitationProbabilityPercent = 30, precipitationSumMm = 0.0,
                windMaxKmh = 23.0, windGustMaxKmh = 42.1, windDirectionDeg = 140,
                uvIndexMax = 9.6,
            ),
        ),
        airQuality = AirQuality(
            time = LocalDateTime.of(2026, 12, 13, 16, 0),
            pm25 = 10.2, pm10 = 10.4, usAqi = 69, europeanAqi = 40,
        ),
        providerId = "open-meteo",
        fetchedAt = Instant.parse("2026-12-13T18:00:00Z"),
    )

    @Test
    fun `round trip preserves every value`() {
        val original = sampleBundle()
        val json = pilasJson.encodeToString(WeatherBundleDto.serializer(), original.toDto())
        val restored = pilasJson.decodeFromString(WeatherBundleDto.serializer(), json).toBundle()

        assertEquals(original.location, restored.location)
        assertEquals(original.current, restored.current)
        assertEquals(original.hourly, restored.hourly)
        assertEquals(original.daily, restored.daily)
        assertEquals(original.airQuality, restored.airQuality)
        assertEquals(original.providerId, restored.providerId)
        assertEquals(original.fetchedAt, restored.fetchedAt)
    }

    @Test
    fun `nulls stay null after round trip`() {
        val bundle = sampleBundle().copy(
            current = sampleBundle().current.copy(
                temperatureC = null, uvIndex = null, windGustKmh = null,
            ),
            airQuality = null,
        )
        val json = pilasJson.encodeToString(WeatherBundleDto.serializer(), bundle.toDto())
        val restored = pilasJson.decodeFromString(WeatherBundleDto.serializer(), json).toBundle()

        assertNull(restored.current.temperatureC)
        assertNull(restored.current.uvIndex)
        assertNull(restored.current.windGustKmh)
        assertNull(restored.airQuality)
    }

    @Test
    fun `timezone zone id resolves`() {
        val bundle = sampleBundle()
        assertEquals(ZoneId.of("America/Sao_Paulo"), bundle.location.zoneId)
    }

    @Test
    fun `stale flag uses 3 hour window`() {
        val fresh = sampleBundle().copy(fetchedAt = Instant.now())
        val stale = sampleBundle().copy(fetchedAt = Instant.now().minusSeconds(4 * 3600))
        assert(!fresh.isStale)
        assert(stale.isStale)
    }
}
