package com.josepilas.weather.widgets.compact

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.widgets.shared.WidgetData
import com.josepilas.weather.widgets.shared.WidgetStateStore
import com.josepilas.weather.widgets.shared.WidgetTheme

/**
 * Compact widget (2×2): temperature, icon, city, condition.
 * Reads only cached data (Room); tapping refreshes via a Glance action.
 */
class CompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompactWidget()
}

class CompactWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetStateStore.load(context, id)
        val engine = com.josepilas.weather.widgets.shared.WidgetLocales.engine(context)
        provideContent {
            CompactContent(data, engine)
        }
    }

    companion object {
        /** Key for the per-widget location preference (DataStore, see WidgetStateStore). */
        val PARAM_LOCATION = ActionParameters.Key<Long>("location_id")
    }
}

@Composable
fun CompactContent(data: WidgetData.WidgetWeather, t: com.josepilas.weather.core.localization.engine.LocalizationEngine) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(WidgetTheme.widgetBackground())
            .clickable(actionRunCallback<RefreshAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                data.locationName,
                style = WidgetTheme.title(),
            )
            Text(
                glyphFor(data.condition, data.isDay),
                style = TextStyle(fontSize = 34.sp),
            )
            val temp = data.temperatureC
                ?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"
            Text("$temp°", style = WidgetTheme.temp())
            Text(
                t.string("weather", "condition_${data.condition.name.lowercase()}"),
                style = WidgetTheme.caption(),
                modifier = GlanceModifier.padding(top = 4.dp),
            )
        }
    }
}

/** Refresh action shared by all widgets: triggers the WorkManager sync now. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetStateStore.requestImmediateSync(context)
    }
}

/** Tiny glyph picker — Glance cannot draw vector paths, so we use unicode + emoji-free text glyphs. */
fun glyphFor(condition: WeatherCondition, isDay: Boolean): String = when (condition) {
    WeatherCondition.CLEAR_SKY, WeatherCondition.MOSTLY_CLEAR -> if (isDay) "☀" else "☾"
    WeatherCondition.PARTLY_CLOUDY -> if (isDay) "⛅" else "☁"
    WeatherCondition.OVERCAST, WeatherCondition.FOG -> "☁"
    WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.FREEZING_RAIN -> "☂"
    WeatherCondition.SNOW, WeatherCondition.SNOW_GRAINS, WeatherCondition.SNOW_SHOWERS -> "❄"
    WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_WITH_HAIL -> "⚡"
    WeatherCondition.UNKNOWN -> "•"
}
