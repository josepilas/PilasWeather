package com.josepilas.weather.data.providers

/**
 * Runtime registry of weather providers. The active provider is resolved here;
 * the rest of the app depends only on the WeatherProvider interface.
 *
 * Adding a provider = implement WeatherProvider + register in the DI module.
 */
class ProviderRegistry(private val providers: List<WeatherProvider>) {

    private val byId = providers.associateBy { it.id }

    val defaultProvider: WeatherProvider
        get() = providers.firstOrNull() ?: error("No weather provider registered")

    fun byId(id: String): WeatherProvider? = byId[id]

    fun capabilities(id: String): com.josepilas.weather.data.providers.ProviderCapabilities? =
        byId[id]?.let { p ->
            ProviderCapabilities(
                maxForecastDays = p.maxForecastDays,
                supportsAirQuality = p is com.josepilas.weather.data.providers.openmeteo.OpenMeteoProvider,
                supportsRadar = true, // radar tiles via RainViewer, provider-independent
                attributionKey = p.displayNameKey,
            )
        }

    val all: List<WeatherProvider> get() = providers
}
