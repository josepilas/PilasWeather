package com.josepilas.weather.data.repositories.weather

import com.josepilas.weather.core.common.model.AirQuality
import com.josepilas.weather.core.common.model.CurrentWeather
import com.josepilas.weather.core.common.model.DailyForecast
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.common.model.WeatherResult
import com.josepilas.weather.core.database.dao.WeatherCacheDao
import com.josepilas.weather.core.database.entity.WeatherCacheEntity
import com.josepilas.weather.core.network.pilasJson
import com.josepilas.weather.data.providers.ProviderRegistry
import com.josepilas.weather.data.serialization.WeatherBundleDto
import com.josepilas.weather.data.serialization.toBundle
import com.josepilas.weather.data.serialization.toDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cache-first weather repository.
 *
 *  - getBundle() serves the Room cache immediately and refreshes from the
 *    provider when the cache is missing or stale.
 *  - Network failures fall back to the cache and are reported as Cached —
 *    the UI shows the "may be outdated" banner from fetchedAt.
 *  - One in-flight refresh per location (Mutex) avoids duplicate API calls
 *    from screen + widget + worker hitting the provider simultaneously.
 */
@Singleton
class WeatherRepository @Inject constructor(
    private val providerRegistry: ProviderRegistry,
    private val weatherCacheDao: WeatherCacheDao,
) {

    private val refreshMutexes = mutableMapOf<Long, Mutex>()

    /** Observe the cached bundle for a location (cold until refresh triggers). */
    fun observeCached(location: WeatherLocation): Flow<WeatherBundle?> =
        weatherCacheDao.observeByLocation(location.id).map { entity ->
            entity?.let { decodeBundle(it.bundleJson, location) }
        }

    /**
     * Main entry point used by UI, widgets and workers.
     * Returns Fresh on a successful network refresh, Cached when serving from
     * Room (offline or fresh-enough), Error only when neither network nor cache worked.
     */
    suspend fun getBundle(
        location: WeatherLocation,
        forceRefresh: Boolean = false,
    ): WeatherResult = withContext(Dispatchers.IO) {
        val cached = weatherCacheDao.byLocation(location.id)
        val cacheAge = cached?.let { Instant.now().toEpochMilli() - it.fetchedAtMillis } ?: Long.MAX_VALUE

        if (!forceRefresh && cached != null && cacheAge < FRESH_WINDOW_MS) {
            decodeBundle(cached.bundleJson, location)?.let { bundle ->
                return@withContext WeatherResult.Cached(bundle)
            }
        }

        val mutex = refreshMutexes.getOrPut(location.id) { Mutex() }
        mutex.withLock {
            // Re-check under the lock: another caller may have refreshed meanwhile.
            val nowCached = weatherCacheDao.byLocation(location.id)
            val nowAge = nowCached?.let { Instant.now().toEpochMilli() - it.fetchedAtMillis } ?: Long.MAX_VALUE
            if (!forceRefresh && nowCached != null && nowAge < FRESH_WINDOW_MS) {
                decodeBundle(nowCached.bundleJson, location)?.let { bundle ->
                    return@withContext WeatherResult.Cached(bundle)
                }
            }

            val provider = providerRegistry.defaultProvider
            try {
                var bundle = provider.fetchWeather(location.latitude, location.longitude, location.timezone)
                bundle = bundle.copy(location = location)
                // Best-effort air quality; absence is fine and never fatal.
                val air = runCatching { provider.fetchAirQuality(location.latitude, location.longitude) }.getOrNull()
                if (air != null) bundle = bundle.copy(airQuality = air)

                weatherCacheDao.upsert(
                    WeatherCacheEntity(
                        locationId = location.id,
                        providerId = bundle.providerId,
                        fetchedAtMillis = bundle.fetchedAt.toEpochMilli(),
                        bundleJson = encodeBundle(bundle),
                    ),
                )
                WeatherResult.Fresh(bundle)
            } catch (t: Throwable) {
                val fallback = nowCached?.let { decodeBundle(it.bundleJson, location) }
                if (fallback != null) {
                    WeatherResult.Cached(fallback)
                } else {
                    WeatherResult.Error(t)
                }
            }
        }
    }

    /** Direct cache read for widgets: never touches the network. */
    suspend fun peekCached(location: WeatherLocation): WeatherBundle? = withContext(Dispatchers.IO) {
        weatherCacheDao.byLocation(location.id)?.let { decodeBundle(it.bundleJson, location) }
    }

    private fun encodeBundle(bundle: WeatherBundle): String =
        pilasJson.encodeToString(WeatherBundleDto.serializer(), bundle.toDto())

    private fun decodeBundle(json: String, location: WeatherLocation): WeatherBundle? =
        runCatching {
            pilasJson.decodeFromString(WeatherBundleDto.serializer(), json).toBundle().let {
                // Re-bind to the *current* location object (name/timezone may have been edited).
                it.copy(location = location)
            }
        }.getOrNull()

    companion object {
        /** Below this age the cache is served without hitting the network. */
        const val FRESH_WINDOW_MS: Long = 30L * 60L * 1000L // 30 minutes
    }
}
