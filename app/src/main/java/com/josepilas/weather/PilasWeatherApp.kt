package com.josepilas.weather

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point: Hilt bootstrap + WorkManager with Hilt-aware
 * worker factory (needed for @HiltWorker background jobs).
 */
@HiltAndroidApp
class PilasWeatherApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var bootstrap: com.josepilas.weather.app.AppBootstrap

    override fun onCreate() {
        super.onCreate()
        bootstrap.onAppCreated(this)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
