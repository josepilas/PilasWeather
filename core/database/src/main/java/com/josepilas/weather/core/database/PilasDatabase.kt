package com.josepilas.weather.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.josepilas.weather.core.database.dao.ForecastMonitorDao
import com.josepilas.weather.core.database.dao.ForecastSnapshotDao
import com.josepilas.weather.core.database.dao.LanguagePackDao
import com.josepilas.weather.core.database.dao.LocationDao
import com.josepilas.weather.core.database.dao.NotificationLogDao
import com.josepilas.weather.core.database.dao.WeatherCacheDao
import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.core.database.entity.LocationEntity
import com.josepilas.weather.core.database.entity.NotificationLogEntity
import com.josepilas.weather.core.database.entity.WeatherCacheEntity

@Database(
    entities = [
        LocationEntity::class,
        WeatherCacheEntity::class,
        LanguagePackEntity::class,
        ForecastMonitorEntity::class,
        ForecastSnapshotEntity::class,
        NotificationLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class PilasDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun weatherCacheDao(): WeatherCacheDao
    abstract fun languagePackDao(): LanguagePackDao
    abstract fun forecastMonitorDao(): ForecastMonitorDao
    abstract fun forecastSnapshotDao(): ForecastSnapshotDao
    abstract fun notificationLogDao(): NotificationLogDao

    companion object {
        const val DB_NAME = "pilas-weather.db"
    }
}
