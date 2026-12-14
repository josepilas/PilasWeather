package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * WorkManager scheduling for the widget/background sync. Lives in widgets
 * (where the worker is) and is invoked via the core bridge from the app.
 *
 * Contract (spec §7.6/9.6): periodic, >= 60 minutes, network + battery-not-low
 * constraints, no exact-time promises. WorkManager persists across reboots.
 */
object WeatherSyncSchedulerImpl : com.josepilas.weather.core.notifications.SyncSchedulerBridge.Scheduler {

    override fun schedulePeriodic(context: Context, intervalMinutes: Long) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            intervalMinutes.coerceAtLeast(60L), TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SyncWorker.PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    override fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(SyncWorker.PERIODIC_NAME)
    }
}
