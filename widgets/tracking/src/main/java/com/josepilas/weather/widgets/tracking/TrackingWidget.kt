package com.josepilas.weather.widgets.tracking

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.widgets.compact.glyphFor
import com.josepilas.weather.widgets.shared.WidgetTheme
import com.josepilas.weather.core.common.model.WeatherCondition

/**
 * Forecast Tracking widget: shows the next monitored date's latest snapshot and
 * whether a significant change was detected (change badge vs. "no change").
 */
class TrackingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrackingWidget()
}

class TrackingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadTrackingState(context)
        val engine = com.josepilas.weather.widgets.shared.WidgetLocales.engine(context)
        provideContent { TrackingContent(state, engine) }
    }
}

/**
 * Tracking-widget data: the first active monitor (nearest target date),
 * its latest snapshot, and whether a change was detected since the previous one.
 */
private suspend fun loadTrackingState(context: Context): TrackingWidgetState? {
    val db = com.josepilas.weather.widgets.shared.WidgetDb.get(context)
    val monitors = db.forecastMonitorDao().activeMonitors()
    val monitor = monitors.minByOrNull { it.targetDate } ?: return null
    val latest = db.forecastSnapshotDao().latest(monitor.id)
    val changedRecently = latest?.let { snap ->
        val previous = db.forecastSnapshotDao().timeline(monitor.id)
            .lastOrNull { it.retrievedAtMillis < snap.retrievedAtMillis }
        previous != null && com.josepilas.weather.tracking.ChangeDetection.detectChanges(
            previous, snap,
            runCatching { com.josepilas.weather.tracking.Sensitivity.valueOf(monitor.sensitivity) }
                .getOrElse { com.josepilas.weather.tracking.Sensitivity.NORMAL },
        ).isNotEmpty()
    } ?: false
    return TrackingWidgetState(monitor, latest, changedRecently)
}

@Composable
fun TrackingContent(
    state: TrackingWidgetState?,
    t: com.josepilas.weather.core.localization.engine.LocalizationEngine,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(com.josepilas.weather.widgets.shared.WidgetTheme.widgetBackground())
            .padding(12.dp),
    ) {
        if (state == null) {
            Text(t.string("tracking", "empty_state"), style = WidgetTheme.caption())
        } else {
            Text(
                t.string("tracking", "monitor_date") + ": " + state.monitor.targetDate,
                style = WidgetTheme.title(),
            )
            Row(modifier = GlanceModifier.padding(top = 4.dp)) {
                val cond = state.latest?.weatherCode?.let { WeatherCondition.fromWmoCode(it) }
                Text(
                    glyphFor(cond ?: WeatherCondition.UNKNOWN, true),
                    style = androidx.glance.text.TextStyle(fontSize = 22.sp),
                    modifier = GlanceModifier.padding(end = 6.dp),
                )
                Column {
                    state.latest?.maxTempC?.let {
                        Text("↑${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}°", style = WidgetTheme.value())
                    }
                    state.latest?.minTempC?.let {
                        Text("↓${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}°", style = WidgetTheme.caption())
                    }
                }
                Text(
                    if (state.changedRecently) "⚠" else "✓",
                    style = androidx.glance.text.TextStyle(fontSize = 18.sp),
                    modifier = GlanceModifier.padding(start = 8.dp),
                )
            }
            if (state.changedRecently) {
                Text(t.string("tracking", "monitoring_active"), style = WidgetTheme.caption())
            } else {
                Text(t.string("tracking", "no_change_detected"), style = WidgetTheme.caption())
            }
        }
    }
}

data class TrackingWidgetState(
    val monitor: ForecastMonitorEntity,
    val latest: ForecastSnapshotEntity?,
    val changedRecently: Boolean,
)
