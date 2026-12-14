package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.glance.appwidget.GlanceId
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Background sync: refreshes caches for all locations used by widgets (and the
 * app), then pushes new state into every Glance widget.
 *
 * Scheduling contract (spec §7.6/9.6):
 *  - periodic via WorkManager, >= 1h cadence configured by the user,
 *  - never promises exact times; WorkManager + Doze may delay freely,
 *  - reuses the 30-min freshness window so multiple widgets cause ONE fetch.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        return try {
            // 1. Refresh weather caches for all saved locations (cache-first
            //    repository; the freshness window dedupes provider calls).
            com.josepilas.weather.widgets.shared.WidgetSync.refreshAll(context)
            // 2. Re-render every widget from the fresh cache.
            updateAllWidgets(context)
            Result.success()
        } catch (t: Throwable) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private suspend fun updateAllWidgets(context: Context) {
        listOf(
            com.josepilas.weather.widgets.compact.CompactWidget(),
            com.josepilas.weather.widgets.horizontal.HorizontalWidget(),
            com.josepilas.weather.widgets.detailed.DetailedWidget(),
            com.josepilas.weather.widgets.minimalist.MinimalistWidget(),
            com.josepilas.weather.widgets.tracking.TrackingWidget(),
        ).forEach { widget ->
            runCatching { widget.updateAll(context) }.getOrNull()
        }
    }

    companion object {
        const val PERIODIC_NAME = "pilas-widget-sync"
    }
}

/** Helper namespace so the worker stays testable. */
object WidgetSyncMarker
