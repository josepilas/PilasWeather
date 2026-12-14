package com.josepilas.weather.widgets.detailed

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.josepilas.weather.widgets.compact.RefreshAction
import com.josepilas.weather.widgets.compact.glyphFor
import com.josepilas.weather.widgets.shared.WidgetData
import com.josepilas.weather.widgets.shared.WidgetStateStore
import com.josepilas.weather.widgets.shared.WidgetTheme

/**
 * Detailed widget (4×3): current weather, today's high/low, next 4 days with
 * icons and precipitation probability, plus last-update timestamp.
 */
class DetailedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DetailedWidget()
}

class DetailedWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetStateStore.load(context, id)
        val engine = com.josepilas.weather.widgets.shared.WidgetLocales.engine(context)
        provideContent { DetailedContent(data, engine) }
    }
}

@Composable
fun DetailedContent(data: WidgetData.WidgetWeather, t: com.josepilas.weather.core.localization.engine.LocalizationEngine) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(com.josepilas.weather.widgets.shared.WidgetTheme.widgetBackground())
            .clickable(actionRunCallback<RefreshAction>())
            .padding(12.dp),
    ) {
        // Header: location + current temp
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                glyphFor(data.condition, data.isDay),
                style = androidx.glance.text.TextStyle(fontSize = androidx.compose.ui.unit.sp.TextUnit(24f)),
                modifier = GlanceModifier.padding(end = 8.dp),
            )
            val temp = data.temperatureC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"
            Text("$temp°", style = WidgetTheme.temp())
            Column(modifier = GlanceModifier.padding(start = 10.dp)) {
                Text(data.locationName, style = WidgetTheme.title())
                Text(
                    t.string("weather", "condition_${data.condition.name.lowercase()}"),
                    style = WidgetTheme.caption(),
                )
            }
        }

        Row(modifier = GlanceModifier.padding(top = 6.dp)) {
            data.dailyHighC?.let { Text("↑${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}° ", style = WidgetTheme.value()) }
            data.dailyLowC?.let { Text("↓${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}°", style = WidgetTheme.value()) }
        }

        // 4-day outlook
        data.nextDays.forEach { day ->
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(day.dayLabel, style = WidgetTheme.caption(), modifier = GlanceModifier.padding(end = 8.dp))
                Text(glyphFor(day.icon, true), style = WidgetTheme.caption(), modifier = GlanceModifier.padding(end = 8.dp))
                Text(
                    "${day.highC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"}°/" +
                        "${day.lowC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"}°",
                    style = WidgetTheme.caption(),
                    modifier = GlanceModifier.padding(end = 8.dp),
                )
                day.precipPct?.let {
                    if (it >= 20) Text("☂$it%", style = WidgetTheme.caption())
                }
            }
        }

        // Last update line (offline transparency)
        data.fetchedAtMillis?.let {
            val ago = com.josepilas.weather.widgets.shared.WidgetTime.relativeTime(it)
            Text(
                t.string("widgets", "updated_time", ago),
                style = WidgetTheme.caption(),
                modifier = GlanceModifier.padding(top = 6.dp),
            )
        }
    }
}
