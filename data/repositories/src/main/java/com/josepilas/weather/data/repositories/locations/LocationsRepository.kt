package com.josepilas.weather.data.repositories.locations

import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.database.dao.LocationDao
import com.josepilas.weather.core.database.entity.LocationEntity
import com.josepilas.weather.data.geocoding.api.OpenMeteoGeocodingApi
import com.josepilas.weather.data.geocoding.api.GeocodingResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Locations + geocoding repository.
 *
 * Manual search is a first-class path: it needs NO location permission.
 * "Use my location" is an explicit opt-in action handled by core:location.
 */
@Singleton
class LocationsRepository @Inject constructor(
    private val locationDao: LocationDao,
    private val geocodingApi: OpenMeteoGeocodingApi,
) {

    fun observeAll(): Flow<List<WeatherLocation>> =
        locationDao.observeAll().map { list -> list.map { it.toModel() } }

    fun observeById(id: Long): Flow<WeatherLocation?> =
        locationDao.observeById(id).map { it?.toModel() }

    suspend fun byId(id: Long): WeatherLocation? = locationDao.byId(id)?.toModel()

    suspend fun byCoordinates(lat: Double, lon: Double): WeatherLocation? =
        locationDao.findByCoordinates(lat, lon)?.toModel()

    /** City search against Open-Meteo geocoding. Results are NOT saved automatically. */
    suspend fun searchCities(query: String, languageTag: String): List<WeatherLocation> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            runCatching {
                geocodingApi.search(query = query.trim(), language = languageTag.take(2))
                    .results.map { it.toModel() }
            }.getOrElse { emptyList() }
        }

    /** Save a search result / resolved location as a favorite. Returns the DB id. */
    suspend fun save(location: WeatherLocation): Long = withContext(Dispatchers.IO) {
        // Dedupe by coordinates (±0.01° ≈ 1 km) to avoid near-duplicate cities.
        locationDao.findByCoordinates(location.latitude, location.longitude)?.let { existing ->
            return@withContext existing.id
        }
        val count = locationDao.count()
        locationDao.upsert(
            LocationEntity(
                name = location.name,
                latitude = location.latitude,
                longitude = location.longitude,
                timezone = location.timezone,
                countryCode = location.countryCode,
                countryName = location.countryName,
                admin1 = location.admin1,
                isCurrentLocation = location.isCurrentLocation,
                isFavorite = location.isFavorite,
                sortOrder = location.sortOrder.ifZero(count),
            ),
        )
    }

    suspend fun setPrimary(id: Long) = withContext(Dispatchers.IO) {
        val current = locationDao.byId(id) ?: return@withContext
        locationDao.update(current.copy(sortOrder = -1))
    }

    suspend fun remove(id: Long) = withContext(Dispatchers.IO) { locationDao.delete(id) }

    /** Replace the "current location" row (called after a successful geolocation fix). */
    suspend fun upsertCurrentLocation(location: WeatherLocation): Long = withContext(Dispatchers.IO) {
        locationDao.clearCurrentFlag()
        val existing = locationDao.findByCoordinates(location.latitude, location.longitude)
        if (existing != null) {
            locationDao.update(existing.copy(isCurrentLocation = true))
            existing.id
        } else {
            locationDao.upsert(
                LocationEntity(
                    name = location.name,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = location.timezone,
                    countryCode = location.countryCode,
                    countryName = location.countryName,
                    admin1 = location.admin1,
                    isCurrentLocation = true,
                    isFavorite = true,
                    sortOrder = 0,
                ),
            )
        }
    }

    private fun Int.ifZero(fallback: Int) = if (this == 0) fallback else this

    companion object {
        /** Default city seeded on first launch when nothing else exists (São Paulo — the project's birthplace). */
        const val DEFAULT_CITY_NAME = "São Paulo"
        const val DEFAULT_CITY_LAT = -23.5475
        const val DEFAULT_CITY_LON = -46.63611
        const val DEFAULT_CITY_TZ = "America/Sao_Paulo"
    }
}

private fun LocationEntity.toModel() = WeatherLocation(
    id = id,
    name = name,
    latitude = latitude,
    longitude = longitude,
    timezone = timezone,
    countryCode = countryCode,
    admin1 = admin1,
    countryName = countryName,
    isCurrentLocation = isCurrentLocation,
    isFavorite = isFavorite,
    sortOrder = sortOrder,
)

private fun GeocodingResult.toModel() = WeatherLocation(
    id = 0,
    name = name,
    latitude = latitude,
    longitude = longitude,
    timezone = timezone ?: "UTC",
    countryCode = countryCode,
    admin1 = admin1,
    countryName = country,
)
