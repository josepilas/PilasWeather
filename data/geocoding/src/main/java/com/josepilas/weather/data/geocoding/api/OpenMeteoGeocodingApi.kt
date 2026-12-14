package com.josepilas.weather.data.geocoding.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Open-Meteo geocoding API (community-backed city search).
 * Endpoint: https://geocoding-api.open-meteo.com/v1/search
 */
interface OpenMeteoGeocodingApi {

    @GET("v1/search")
    suspend fun search(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): GeocodingSearchResponse
}

@Serializable
data class GeocodingSearchResponse(
    val results: List<GeocodingResult> = emptyList(),
    @SerialName("generationtime_ms") val generationTimeMs: Double? = null,
)

@Serializable
data class GeocodingResult(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double? = null,
    @SerialName("feature_code") val featureCode: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val country: String? = null,
    @SerialName("country_id") val countryId: Long? = null,
    val admin1: String? = null,
    @SerialName("admin1_id") val admin1Id: Long? = null,
    val admin2: String? = null,
    val timezone: String? = null,
    val population: Int? = null,
    val postcodes: List<String> = emptyList(),
)
