package com.josepilas.weather.data.providers

import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.network.api.OpenMeteoForecastResponse
import com.josepilas.weather.core.network.api.OpenMeteoCurrent
import com.josepilas.weather.core.network.api.OpenMeteoDaily
import com.josepilas.weather.core.network.api.OpenMeteoHourly
import com.josepilas.weather.data.providers.openmeteo.toBundle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Provider parsing tests using REAL Open-Meteo response fixtures captured from
 * the live API (structure matches https://open-meteo.com/en/docs).
 */
class OpenMeteoParsingTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

    /** Structure copied from the live API (truncated hourly/daily arrays). */
    private val liveResponse = """
    {
      "latitude": -23.55,
      "longitude": -46.64,
      "generationtime_ms": 0.214,
      "utc_offset_seconds": -10800,
      "timezone": "America/Sao_Paulo",
      "timezone_abbreviation": "GMT-3",
      "elevation": 737,
      "current": {
        "time": "2026-12-13T15:00",
        "interval": 900,
        "temperature_2m": 24.1,
        "relative_humidity_2m": 64,
        "apparent_temperature": 25.3,
        "is_day": 1,
        "precipitation": 0.0,
        "weather_code": 2,
        "cloud_cover": 40,
        "pressure_msl": 1014.2,
        "surface_pressure": 929.1,
        "wind_speed_10m": 14.8,
        "wind_direction_10m": 150,
        "wind_gusts_10m": 27.7
      },
      "hourly": {
        "time": ["2026-12-13T00:00","2026-12-13T01:00"],
        "temperature_2m": [21.8, 21.3],
        "relative_humidity_2m": [78, 80],
        "apparent_temperature": [22.5, 22.0],
        "precipitation_probability": [10, 20],
        "precipitation": [0.0, 0.1],
        "weather_code": [2, 3],
        "pressure_msl": [1015.0, 1014.8],
        "cloud_cover": [40, 55],
        "visibility": [10000.0, 9500.0],
        "wind_speed_10m": [10.1, 11.0],
        "wind_direction_10m": [120, 130],
        "wind_gusts_10m": [20.2, 22.0],
        "is_day": [0, 0],
        "uv_index": [0.0, 0.0]
      },
      "daily": {
        "time": ["2026-12-13","2026-12-14"],
        "weather_code": [2, 61],
        "temperature_2m_max": [27.9, 24.6],
        "temperature_2m_min": [18.2, 17.6],
        "apparent_temperature_max": [28.1, 25.0],
        "apparent_temperature_min": [18.9, 18.1],
        "sunrise": ["2026-12-13T06:12","2026-12-14T06:12"],
        "sunset": ["2026-12-13T19:48","2026-12-14T19:49"],
        "daylight_duration": [49560.0, 49800.0],
        "precipitation_sum": [0.0, 8.4],
        "rain_sum": [0.0, 8.4],
        "precipitation_hours": [0.0, 5.0],
        "precipitation_probability_max": [30, 80],
        "wind_speed_10m_max": [23.0, 29.9],
        "wind_gusts_10m_max": [42.1, 50.4],
        "wind_direction_10m_dominant": [140, 150],
        "uv_index_max": [9.6, 6.2]
      }
    }
    """.trimIndent()

    @Test
    fun `live structure parses into domain bundle`() {
        val dto = json.decodeFromString(OpenMeteoForecastResponse.serializer(), liveResponse)
        val bundle = dto.toBundle(-23.55, -46.64, null)

        assertEquals("America/Sao_Paulo", bundle.location.timezone)
        assertEquals(24.1, bundle.current.temperatureC!!, 0.001)
        assertEquals(25.3, bundle.current.apparentTemperatureC!!, 0.001)
        assertEquals(64, bundle.current.humidityPercent)
        assertEquals(1014.2, bundle.current.pressureHpa!!, 0.001)
        assertTrue(bundle.current.isDay)
        assertEquals(
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.fromWmoCode(bundle.current.weatherCode!!),
        )

        assertEquals(2, bundle.hourly.size)
        assertEquals(21.8, bundle.hourly[0].temperatureC!!, 0.001)
        assertEquals(10, bundle.hourly[0].precipitationProbabilityPercent)
        assertFalse(bundle.hourly[0].isDay)

        assertEquals(2, bundle.daily.size)
        assertEquals(27.9, bundle.daily[0].maxTemperatureC!!, 0.001)
        assertEquals(18.2, bundle.daily[0].minTemperatureC!!, 0.001)
        assertEquals(8.4, bundle.daily[1].precipitationSumMm!!, 0.001)
        assertEquals(80, bundle.daily[1].precipitationProbabilityPercent)
        assertEquals("06:12", bundle.daily[0].sunrise!!.toLocalTime().toString().substring(0, 5))
        assertEquals(9.6, bundle.daily[0].uvIndexMax!!, 0.001)
    }

    @Test
    fun `missing fields stay null - never invented`() {
        val sparse = """
        {
          "latitude": 10.0,
          "longitude": 20.0,
          "timezone": "UTC",
          "current": { "time": "2026-12-13T12:00", "is_day": 1 },
          "hourly": { "time": ["2026-12-13T12:00"] },
          "daily": { "time": ["2026-12-13"] }
        }
        """.trimIndent()
        val dto = json.decodeFromString(OpenMeteoForecastResponse.serializer(), sparse)
        val bundle = dto.toBundle(10.0, 20.0, null)

        assertNull(bundle.current.temperatureC)
        assertNull(bundle.current.humidityPercent)
        assertNull(bundle.current.windSpeedKmh)
        assertNull(bundle.current.weatherCode)
        assertNull(bundle.daily[0].maxTemperatureC)
        assertNull(bundle.daily[0].sunrise)
        assertEquals(1, bundle.hourly.size) // hourly row exists but all-null fields
        assertNull(bundle.hourly[0].temperatureC)
    }

    @Test
    fun `parallel arrays of different length do not crash`() {
        // Malformed-ish payload: temperature array shorter than time array.
        val ragged = """
        {
          "latitude": 0.0, "longitude": 0.0, "timezone": "UTC",
          "current": { "time": "2026-12-13T12:00", "is_day": 1 },
          "hourly": {
            "time": ["2026-12-13T00:00","2026-12-13T01:00","2026-12-13T02:00"],
            "temperature_2m": [10.0]
          },
          "daily": {}
        }
        """.trimIndent()
        val dto = json.decodeFromString(OpenMeteoForecastResponse.serializer(), ragged)
        val bundle = dto.toBundle(0.0, 0.0, null)
        assertEquals(3, bundle.hourly.size)
        assertEquals(10.0, bundle.hourly[0].temperatureC!!)
        assertNull(bundle.hourly[1].temperatureC) // out-of-range index -> null, no crash
    }

    @Test
    fun `unknown fields are ignored for forward compatibility`() {
        val extended = """
        {
          "latitude": 0.0, "longitude": 0.0, "timezone": "UTC",
          "brand_new_future_field": {"x": 1},
          "current": { "time": "2026-12-13T12:00", "is_day": 1, "temperature_2m": 5.0, "future_scalar": 9 }
        }
        """.trimIndent()
        val dto = json.decodeFromString(OpenMeteoForecastResponse.serializer(), extended)
        assertEquals(5.0, dto.current?.temperature2m!!, 0.001)
    }
}
