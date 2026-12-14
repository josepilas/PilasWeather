package com.josepilas.weather.tracking

import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.notifications.WeatherNotifier
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin coordinator gluing change detection to notification dispatch.
 * Kept separate so tests exercise ChangeDetection without Android.
 */
@Singleton
class ForecastTrackingEngine @Inject constructor(
    private val notifier: WeatherNotifier,
) {
    fun detectChanges(
        previous: ForecastSnapshotEntity,
        current: ForecastSnapshotEntity,
        sensitivity: Sensitivity,
    ): List<ForecastChange> = ChangeDetection.detectChanges(previous, current, sensitivity)

    suspend fun postChangeNotification(
        monitor: ForecastMonitorEntity,
        previous: ForecastSnapshotEntity,
        current: ForecastSnapshotEntity,
        changes: List<ForecastChange>,
    ): Boolean = notifier.postTrackingChange(monitor, previous, current, changes)
}
