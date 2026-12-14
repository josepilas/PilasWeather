package com.josepilas.weather.data.weather.api

import com.josepilas.weather.data.weather.dto.OpenMeteoForecastResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Open-Meteo forecast endpoint.
 *
 * Endpoint: https://api.open-meteo.com/v1/forecast
 * The API requires no key. Rate limits apply (10,000/day free tier per docs).
 */
interface OpenMeteoForecastApi {

    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CURRENT_FIELDS,
        @Query("hourly") hourly: String = HOURLY_FIELDS,
        @Query("daily") daily: String = DAILY_FIELDS,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("past_days") pastDays: Int = 0,
        @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
    ): OpenMeteoForecastResponse

    companion object {
        /** Comma-separated Open-Meteo variable names — mirrors the docs schema. */
        const val CURRENT_FIELDS =
            "temperature_2m,relative_humidity_2m,apparent_temperature,is_day," +
                "precipitation,weather_code,cloud_cover,pressure_msl," +
                "wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index"

        const val HOURLY_FIELDS =
            "temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature," +
                "precipitation_probability,precipitation,weather_code,pressure_msl," +
                "cloud_cover,visibility,wind_speed_10m,wind_direction_10m," +
                "wind_gusts_10m,is_day,uv_index"

        const val DAILY_FIELDS =
            "weather_code,temperature_2m_max,temperature_2m_min," +
                "apparent_temperature_max,apparent_temperature_min,sunrise,sunset," +
                "precipitation_sum,precipitation_probability_max,wind_speed_10m_max," +
                "wind_gusts_10m_max,wind_direction_10m_dominant,uv_index_max"
    }
}
