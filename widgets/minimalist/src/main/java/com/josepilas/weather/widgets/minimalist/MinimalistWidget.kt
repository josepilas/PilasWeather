package com.josepilas.weather.widgets.minimalist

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
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.josepilas.weather.widgets.compact.RefreshAction
import com.josepilas.weather.widgets.compact.glyphFor
import com.josepilas.weather.widgets.shared.WidgetData
import com.josepilas.weather.widgets.shared.WidgetStateStore
import com.josepilas.weather.widgets.shared.WidgetTheme

/**
 * Minimalist widget: temperature + icon + optional location name, with
 * user-configurable transparency/background style stored per widget id.
 * Deliberately renders almost nothing else — the "visually minimal" brief.
 */
class MinimalistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MinimalistWidget()
}

class MinimalistWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetStateStore.load(context, id)
        val style = WidgetStyleStore.load(context, id)
        val engine = com.josepilas.weather.widgets.shared.WidgetLocales.engine(context)
        provideContent { MinimalistContent(data, style, engine) }
    }
}

/** Per-widget appearance preferences (DataStore, set by the config activity). */
data class MinimalistStyle(
    val showLocation: Boolean = true,
    val backgroundAlpha: Float = 0f, // 0 = transparent, 0.5 = translucent, 1 = solid
)

@Composable
fun MinimalistContent(
    data: WidgetData.WidgetWeather,
    style: MinimalistStyle,
    t: com.josepilas.weather.core.localization.engine.LocalizationEngine,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(com.josepilas.weather.widgets.shared.WidgetTheme.widgetBackground(style.backgroundAlpha))
            .clickable(actionRunCallback<RefreshAction>())
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (style.showLocation) {
            Text(data.locationName, style = WidgetTheme.caption())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                glyphFor(data.condition, data.isDay),
                style = TextStyle(fontSize = 26.sp),
                modifier = GlanceModifier.padding(end = 6.dp),
            )
            val temp = data.temperatureC?.let { com.josepilas.weather.widgets.shared.WidgetFmt.temperature(it) } ?: "–"
            Text("$temp°", style = WidgetTheme.temp())
        }
    }
}
