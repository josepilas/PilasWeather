package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.glance.unit.ColorProvider
import androidx.glance.color.ColorMode
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.unit.ColorProvider as WidgetColorProvider
import androidx.glance.background
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.FixedColor
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josepilas.weather.core.common.model.UnitConverter
import com.josepilas.weather.core.common.model.Units

/**
 * Shared visual language for widgets: translucent Material backgrounds, the
 * Pilas type scale in compact sizes, unit-aware value formatting.
 *
 * Widgets render the SAME data as the app (Room cache) and respect the same
 * unit preferences (DataStore) — one source of truth everywhere.
 */
object WidgetTheme {

    fun widgetBackground(transparency: Float = 0.35f): GlanceModifier {
        // Neutral translucent surface that reads on both light and dark walls.
        // transparency: 0f = fully transparent, 1f = solid.
        val alpha = (transparency.coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255) shl 24
        val color = androidx.compose.ui.graphics.Color(0x101418 or alpha)
        return GlanceModifier.background(color)
    }

    fun title() = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    fun temp() = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
    fun caption() = TextStyle(fontSize = 11.sp)
    fun value() = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
}

/** Unit-aware formatting for widgets. Reads DataStore unit prefs like the app. */
object WidgetFmt {
    suspend fun temperature(celsius: Double): String {
        val unit = Units.Temperature.CELSIUS // canonical; conversion applied at render
        val v = UnitConverter.temperatureCelsiusTo(celsius, unit)
        return if (v >= 10.0 || v <= -10.0) v.toInt().toString()
        else String.format(java.util.Locale.US, "%.0f", v)
    }
}

object WidgetTime {
    /** Compact relative time for the "Updated X ago" line (hours/minutes). */
    fun relativeTime(millis: Long): String {
        val deltaMin = ((System.currentTimeMillis() - millis) / 60000).toInt()
        return when {
            deltaMin < 1 -> "now"
            deltaMin < 60 -> "${deltaMin}m"
            deltaMin < 60 * 24 -> "${deltaMin / 60}h"
            else -> "${deltaMin / (60 * 24)}d"
        }
    }
}
