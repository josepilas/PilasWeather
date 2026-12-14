package com.josepilas.weather.tracking

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import com.josepilas.weather.core.database.dao.NotificationLogDao
import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.database.entity.NotificationLogEntity
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.notifications.QuietHours
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Notification dispatch + channel management, shared by tracking, daily
 * summaries, and threshold alerts. Dedup: every notification carries a dedupKey
 * recorded in Room; the unique index prevents repeats of the same event, and a
 * per-monitor cooldown suppresses noise bursts.
 */
@Singleton
class WeatherNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localizationEngine: LocalizationEngine,
    private val notificationLogDao: NotificationLogDao,
    private val quietHours: QuietHours,
) {

    companion object {
        const val CHANNEL_TRACKING = "tracking"
        const val CHANNEL_DAILY = "daily_summary"
        const val CHANNEL_PRECIP = "precipitation"
        const val CHANNEL_TEMP = "temperature"
        const val CHANNEL_WIND = "wind"

        /** Dedup window: same key within 24h is dropped at the DB level (unique index). */
        private const val INTENT_OPEN_TRACKING = "com.josepilas.weather.OPEN_TRACKING"
    }

    private val t get() = localizationEngine

    /** Create all channels once at app start (API 26+; minSdk 26 so unconditional). */
    fun ensureChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        fun channel(id: String, nameKey: String, descKey: String, importance: Int) {
            nm.createNotificationChannel(
                NotificationChannel(id, t.string("notifications", nameKey), importance).apply {
                    description = t.string("notifications", descKey)
                },
            )
        }
        channel(CHANNEL_TRACKING, "channel_tracking", "channel_tracking_desc", NotificationManager.IMPORTANCE_DEFAULT)
        channel(CHANNEL_DAILY, "channel_daily_summary", "channel_daily_summary_desc", NotificationManager.IMPORTANCE_LOW)
        channel(CHANNEL_PRECIP, "channel_precipitation", "channel_precipitation_desc", NotificationManager.IMPORTANCE_HIGH)
        channel(CHANNEL_TEMP, "channel_temperature", "channel_temperature_desc", NotificationManager.IMPORTANCE_DEFAULT)
        channel(CHANNEL_WIND, "channel_wind", "channel_wind_desc", NotificationManager.IMPORTANCE_DEFAULT)
    }

    private fun canPost(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33

    /**
     * Central post with logging; returns false when suppressed by dedup,
     * quiet hours, or missing notification permission.
     */
    suspend fun post(
        dedupKey: String,
        channel: String,
        locationId: Long,
        title: String,
        body: String,
        intentAction: String? = INTENT_OPEN_TRACKING,
        respectQuietHours: Boolean = true,
    ): Boolean {
        if (!canPost()) return false
        if (respectQuietHours && quietHours.isQuietNow()) return false
        // Dedup: unique index on dedupKey — insert IGNORE returns -1 on repeat.
        val inserted = notificationLogDao.insert(
            NotificationLogEntity(
                dedupKey = dedupKey,
                category = channel,
                locationId = locationId,
                postedAtMillis = System.currentTimeMillis(),
                summary = title,
            ),
        )
        if (inserted == -1L) return false

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(com.josepilas.weather.core.notifications.R.drawable.ic_stat_weather)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .apply {
                if (intentAction != null) {
                    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        ?.apply { action = intentAction }
                        ?: Intent(intentAction).setPackage(context.packageName)
                    val pending = PendingIntent.getActivity(
                        context,
                        dedupKey.hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    setContentIntent(pending)
                }
            }
            .build()
        nm.notify(dedupKey.hashCode(), notification)
        return true
    }

    /** Convenience: the tracking change notification per the spec's example. */
    suspend fun postTrackingChange(
        monitor: ForecastMonitorEntity,
        previous: ForecastSnapshotEntity,
        current: ForecastSnapshotEntity,
        changes: List<ForecastChange>,
    ): Boolean {
        val body = buildString {
            changes.forEach { change ->
                when (change) {
                    is ForecastChange.Condition -> appendLine(
                        t.string(
                            "tracking", "forecast_changed_condition",
                            conditionName(change.from), conditionName(change.to),
                        ),
                    )
                    is ForecastChange.MaxTemp -> appendLine(
                        if (change.delta < 0) {
                            t.string("tracking", "forecast_changed_temp_down", fmt(change.from), fmt(change.to))
                        } else {
                            t.string("tracking", "forecast_changed_temp_up", fmt(change.from), fmt(change.to))
                        },
                    )
                    is ForecastChange.MinTemp -> appendLine(
                        if (change.delta < 0) {
                            t.string("tracking", "forecast_changed_min_temp_down", fmt(change.from), fmt(change.to))
                        } else {
                            t.string("tracking", "forecast_changed_min_temp_up", fmt(change.from), fmt(change.to))
                        },
                    )
                    is ForecastChange.PrecipProbability -> appendLine(
                        t.string("tracking", "forecast_changed_precip", change.from.toString(), change.to.toString()),
                    )
                    is ForecastChange.PrecipVolume -> appendLine(
                        t.string("tracking", "forecast_changed_rain", fmt(change.from ?: 0.0), fmt(change.to ?: 0.0)),
                    )
                    is ForecastChange.Wind -> appendLine(
                        t.string("tracking", "forecast_changed_wind", fmt(change.from ?: 0.0), fmt(change.to ?: 0.0)),
                    )
                    ForecastChange.NewThunderstorm -> appendLine(t.string("tracking", "forecast_changed_thunder"))
                }
            }
            appendLine(t.string("tracking", "tap_to_view"))
        }
        val dedupKey = "track|${monitor.id}|${monitor.targetDate}|${changes.hashCode()}"
        return post(
            dedupKey = dedupKey,
            channel = CHANNEL_TRACKING,
            locationId = monitor.locationId,
            title = t.string("tracking", "forecast_changed_title", monitor.targetDate),
            body = body.trim(),
        )
    }

    private fun conditionName(c: com.josepilas.weather.core.common.model.WeatherCondition): String =
        t.string("weather", "condition_${c.name.lowercase()}")

    private fun fmt(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else "%.1f".format(v)
}
