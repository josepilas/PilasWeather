package com.josepilas.weather.widgets.horizontal

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionRunCallback
import androidx.glance.appwidget.lazy.LazyRow
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.josepilas.weather.widgets.compact.RefreshAction
import com.josepilas.weather.widgets.compact.glyphFor
import com.josepilas.weather.widgets.shared.WidgetData
import com.josepilas.weather.widgets.shared.WidgetTheme
import com.josepilas.weather.widgets.shared.WidgetStateStore

/**
 * Horizontal widget (4×2): current temp, feels-like, daily high/low, upcoming
 * hours in a LazyRow strip.
 */
class HorizontalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HorizontalWidget()
}

class HorizontalWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetStateStore.load(context, id)
        val engine = com.josepilas.weather.widgets.shared.WidgetLocales.engine(context)
        provideContent { HorizontalContent(data, engine) }
    }
}

@Composable
fun HorizontalContent(data: WidgetData.WidgetWeather, t: com.josepilas.weather.core.localization.engine.LocalizationEngine) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(com.josepilas.weather.widgets.shared.WidgetTheme.widgetBackground())
            .clickable(actionRunCallback<RefreshAction>())
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                glyphFor(data.condition, data.isDay),
                style = TextStyle(fontSize = 28.sp),
                modifier = GlanceModifier.padding(end = 8.dp),
            )
            val temp = data.temperatureC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"
            Text("$temp°", style = WidgetTheme.temp())
            Column(modifier = GlanceModifier.padding(start = 10.dp)) {
                Text(data.locationName, style = WidgetTheme.title())
                data.apparentC?.let {
                    Text(
                        "${t.string("weather", "feels_like")} ${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}°",
                        style = WidgetTheme.caption(),
                    )
                }
            }
        }
        Row(modifier = GlanceModifier.padding(top = 6.dp)) {
            data.dailyHighC?.let { Text("↑${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}° ", style = WidgetTheme.value()) }
            data.dailyLowC?.let { Text("↓${com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it)}°", style = WidgetTheme.value()) }
        }
        if (data.nextHours.isNotEmpty()) {
            LazyRow(modifier = GlanceModifier.padding(top = 6.dp)) {
                items(data.nextHours) { hour ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = GlanceModifier.padding(horizontal = 6.dp),
                    ) {
                        Text(hour.hourLabel, style = WidgetTheme.caption())
                        Text(
                            "${hour.tempC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"}°",
                            style = WidgetTheme.value(),
                        )
                        hour.precipPct?.let {
                            Text(
                                if (it >= 20) "☂$it%" else "",
                                style = WidgetTheme.caption(),
                            )
                        }
                    }
                }
            }
        }
    }
}
