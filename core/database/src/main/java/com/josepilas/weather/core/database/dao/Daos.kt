package com.josepilas.weather.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.core.database.entity.LocationEntity
import com.josepilas.weather.core.database.entity.NotificationLogEntity
import com.josepilas.weather.core.database.entity.WeatherCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {
    @Query("SELECT * FROM locations ORDER BY isFavorite DESC, sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE id = :id")
    suspend fun byId(id: Long): LocationEntity?

    @Query("SELECT * FROM locations WHERE id = :id")
    fun observeById(id: Long): Flow<LocationEntity?>

    @Query("SELECT * FROM locations WHERE isCurrentLocation = 1 LIMIT 1")
    suspend fun currentLocation(): LocationEntity?

    @Query("SELECT COUNT(*) FROM locations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(location: LocationEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(location: LocationEntity): Long

    @Update
    suspend fun update(location: LocationEntity)

    @Query("UPDATE locations SET isCurrentLocation = 0")
    suspend fun clearCurrentFlag()

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "SELECT * FROM locations WHERE ABS(latitude - :lat) < 0.01 AND ABS(longitude - :lon) < 0.01 LIMIT 1",
    )
    suspend fun findByCoordinates(lat: Double, lon: Double): LocationEntity?
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId")
    suspend fun byLocation(locationId: Long): WeatherCacheEntity?

    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId")
    fun observeByLocation(locationId: Long): Flow<WeatherCacheEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cache: WeatherCacheEntity)

    @Query("DELETE FROM weather_cache WHERE locationId = :locationId")
    suspend fun clearFor(locationId: Long)

    /** Retention: drop caches not touched for a week (keeps DB small on modest devices). */
    @Query("DELETE FROM weather_cache WHERE lastShownAtMillis < :cutoffMillis")
    suspend fun pruneOlderThan(cutoffMillis: Long): Int
}

@Dao
interface LanguagePackDao {
    @Query("SELECT * FROM language_packs ORDER BY nativeName ASC")
    fun observeAll(): Flow<List<LanguagePackEntity>>

    @Query("SELECT * FROM language_packs")
    suspend fun all(): List<LanguagePackEntity>

    @Query("SELECT * FROM language_packs WHERE code = :code LIMIT 1")
    suspend fun byCode(code: String): LanguagePackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pack: LanguagePackEntity): Long

    @Query("DELETE FROM language_packs WHERE code = :code")
    suspend fun deleteByCode(code: String)
}

@Dao
interface ForecastMonitorDao {
    @Query("SELECT * FROM forecast_monitors WHERE paused = 0")
    suspend fun activeMonitors(): List<ForecastMonitorEntity>

    @Query("SELECT * FROM forecast_monitors WHERE paused = 0")
    fun observeActive(): Flow<List<ForecastMonitorEntity>>

    @Query("SELECT * FROM forecast_monitors ORDER BY targetDate ASC")
    fun observeAll(): Flow<List<ForecastMonitorEntity>>

    @Query("SELECT * FROM forecast_monitors WHERE id = :id")
    suspend fun byId(id: Long): ForecastMonitorEntity?

    @Insert
    suspend fun insert(monitor: ForecastMonitorEntity): Long

    @Update
    suspend fun update(monitor: ForecastMonitorEntity)

    @Query("DELETE FROM forecast_monitors WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE forecast_monitors SET lastNotifiedAtMillis = :atMillis WHERE id = :id")
    suspend fun markNotified(id: Long, atMillis: Long)

    @Query("UPDATE forecast_monitors SET paused = :paused WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean)

    /** Monitors whose target date already passed — candidates for cleanup/archival. */
    @Query("SELECT * FROM forecast_monitors")
    suspend fun allMonitors(): List<ForecastMonitorEntity>
}

@Dao
interface ForecastSnapshotDao {
    @Query("SELECT * FROM forecast_snapshots WHERE monitorId = :monitorId ORDER BY retrievedAtMillis ASC")
    fun observeTimeline(monitorId: Long): Flow<List<ForecastSnapshotEntity>>

    @Query("SELECT * FROM forecast_snapshots WHERE monitorId = :monitorId ORDER BY retrievedAtMillis ASC")
    suspend fun timeline(monitorId: Long): List<ForecastSnapshotEntity>

    @Query(
        "SELECT * FROM forecast_snapshots WHERE monitorId = :monitorId ORDER BY retrievedAtMillis DESC LIMIT 1",
    )
    suspend fun latest(monitorId: Long): ForecastSnapshotEntity?

    @Insert
    suspend fun insert(snapshot: ForecastSnapshotEntity): Long

    @Query("DELETE FROM forecast_snapshots WHERE monitorId = :monitorId")
    suspend fun deleteForMonitor(monitorId: Long)

    /** Keep at most ~14 snapshots per monitor (two weeks of daily checks). */
    @Query(
        "DELETE FROM forecast_snapshots WHERE monitorId = :monitorId AND id NOT IN " +
            "(SELECT id FROM forecast_snapshots WHERE monitorId = :monitorId ORDER BY retrievedAtMillis DESC LIMIT :keep)",
    )
    suspend fun trimTo(monitorId: Long, keep: Int)
}

@Dao
interface NotificationLogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: NotificationLogEntity): Long

    @Query("SELECT * FROM notification_log WHERE dedupKey = :key LIMIT 1")
    suspend fun byKey(key: String): NotificationLogEntity?

    @Query("SELECT * FROM notification_log WHERE postedAtMillis > :sinceMillis ORDER BY postedAtMillis DESC")
    suspend fun since(sinceMillis: Long): List<NotificationLogEntity>

    @Query("SELECT * FROM notification_log ORDER BY postedAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<NotificationLogEntity>>

    @Query("DELETE FROM notification_log WHERE postedAtMillis < :cutoffMillis")
    suspend fun pruneOlderThan(cutoffMillis: Long): Int
}
