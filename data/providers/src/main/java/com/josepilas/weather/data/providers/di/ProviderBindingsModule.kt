package com.josepilas.weather.data.providers.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.josepilas.weather.core.network.NetworkFactory
import com.josepilas.weather.core.network.pilasJson
import com.josepilas.weather.data.geocoding.api.OpenMeteoGeocodingApi
import com.josepilas.weather.data.providers.ProviderRegistry
import com.josepilas.weather.data.providers.WeatherProvider
import com.josepilas.weather.data.providers.openmeteo.OpenMeteoAirQualityApi
import com.josepilas.weather.data.providers.openmeteo.OpenMeteoProvider
import com.josepilas.weather.data.weather.api.OpenMeteoForecastApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ProviderBindingsModule {

    private const val FORECAST_BASE_URL = "https://api.open-meteo.com/"
    private const val GEOCODING_BASE_URL = "https://geocoding-api.open-meteo.com/"
    private const val AIR_QUALITY_BASE_URL = "https://air-quality-api.open-meteo.com/"

    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = NetworkFactory.okHttpClient(false)

    @Provides
    @Singleton
    fun forecastApi(client: OkHttpClient): OpenMeteoForecastApi =
        NetworkFactory.retrofit(client, FORECAST_BASE_URL, pilasJson)
            .create(OpenMeteoForecastApi::class.java)

    @Provides
    @Singleton
    fun geocodingApi(client: OkHttpClient): OpenMeteoGeocodingApi =
        NetworkFactory.retrofit(client, GEOCODING_BASE_URL, pilasJson)
            .create(OpenMeteoGeocodingApi::class.java)

    @Provides
    @Singleton
    fun airQualityApi(client: OkHttpClient): OpenMeteoAirQualityApi =
        NetworkFactory.retrofit(client, AIR_QUALITY_BASE_URL, pilasJson)
            .create(OpenMeteoAirQualityApi::class.java)

    @Provides
    @Singleton
    fun openMeteoProvider(
        forecastApi: OpenMeteoForecastApi,
        airQualityApi: OpenMeteoAirQualityApi,
    ): OpenMeteoProvider = OpenMeteoProvider(forecastApi, airQualityApi)

    @Provides
    @Singleton
    fun weatherProvider(openMeteo: OpenMeteoProvider): WeatherProvider = openMeteo

    @Provides
    @Singleton
    fun providerRegistry(provider: WeatherProvider): ProviderRegistry = ProviderRegistry(listOf(provider))
}
