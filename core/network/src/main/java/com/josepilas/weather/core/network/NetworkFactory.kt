package com.josepilas.weather.core.network

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/**
 * OkHttp/Retrofit factory. One client for all Open-Meteo hosts with sane
 * timeouts and a conservative retry behavior. No logging on release builds.
 */
object NetworkFactory {

    fun okHttpClient(enableLogging: Boolean): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            // Fail fast on rate limits rather than hammering the provider.
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "PilasWeather/0.1 (open-source Android weather app)")
                    .build()
                chain.proceed(request)
            }
        if (enableLogging) {
            builder.addInterceptor(
                com.squareup.okhttp3.logging.HttpLoggingInterceptor().apply {
                    level = com.squareup.okhttp3.logging.HttpLoggingInterceptor.Level.BASIC
                },
            )
        }
        return builder.build()
    }

    fun retrofit(client: OkHttpClient, baseUrl: String, json: kotlinx.serialization.json.Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(
                retrofit2.converter.kotlinx.serialization.asConverterFactory(
                    json,
                    okhttp3.MediaType.get("application/json"),
                ),
            )
            .build()
}
