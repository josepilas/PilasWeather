package com.josepilas.weather.core.database.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.josepilas.weather.core.database.PilasDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): PilasDatabase =
        Room.databaseBuilder(context, PilasDatabase::class.java, PilasDatabase.DB_NAME)
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides fun locationDao(db: PilasDatabase) = db.locationDao()
    @Provides fun weatherCacheDao(db: PilasDatabase) = db.weatherCacheDao()
    @Provides fun languagePackDao(db: PilasDatabase) = db.languagePackDao()
    @Provides fun forecastMonitorDao(db: PilasDatabase) = db.forecastMonitorDao()
    @Provides fun forecastSnapshotDao(db: PilasDatabase) = db.forecastSnapshotDao()
    @Provides fun notificationLogDao(db: PilasDatabase) = db.notificationLogDao()
}
