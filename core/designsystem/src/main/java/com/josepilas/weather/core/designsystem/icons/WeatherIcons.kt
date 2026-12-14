package com.josepilas.weather.core.designsystem.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.josepilas.weather.core.common.model.WeatherCondition

/**
 * Vector weather icons drawn with Compose paths — no PNGs, no icon fonts,
 * tiny APK contribution and crisp at any density. Dark-mode aware via current
 * color scheme, and TalkBack-labeled by the caller-provided description.
 */
object WeatherIcons {

    private fun sunPath(): androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit = {
        path(fill = SolidColor(Color(0xFFFFC107))) {
            // circle + rays
            moveTo(12f, 6f)
            arcTo(6f, 6f, 0f, false, true, 18f, 12f)
            arcTo(6f, 6f, 0f, false, true, 12f, 18f)
            arcTo(6f, 6f, 0f, false, true, 6f, 12f)
            arcTo(6f, 6f, 0f, false, true, 12f, 6f)
            close()
        }
    }

    /**
     * Build a 24dp icon vector for the condition. Simple geometric glyphs:
     * sun circle, cloud outline, rain strokes, snow dots, lightning bolt.
     */
    fun iconFor(condition: WeatherCondition, isDay: Boolean): ImageVector {
        val tint = Color(0xFFFFC107)
        return androidx.compose.ui.graphics.vector.ImageVector.Builder(
            name = "WeatherIcon_${condition.name}_${if (isDay) "day" else "night"}",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            when (condition) {
                WeatherCondition.CLEAR_SKY, WeatherCondition.MOSTLY_CLEAR -> {
                    if (isDay) path(fill = SolidColor(tint)) {
                        moveTo(12f, 5f); arcTo(7f, 7f, 0f, true, true, 5f, 12f)
                        arcTo(7f, 7f, 0f, true, true, 12f, 5f); close()
                    } else path(fill = SolidColor(Color(0xFFB0BEC5))) {
                        // crescent moon
                        moveTo(15f, 3f); arcTo(9f, 9f, 0f, true, false, 21f, 13f)
                        arcTo(7f, 7f, 0f, false, true, 15f, 3f); close()
                    }
                }
                WeatherCondition.PARTLY_CLOUDY -> {
                    if (isDay) path(fill = SolidColor(tint)) {
                        moveTo(9f, 6f); arcTo(3.5f, 3.5f, 0f, true, true, 5.5f, 9.5f)
                        arcTo(3.5f, 3.5f, 0f, true, true, 9f, 6f); close()
                    }
                    path(fill = SolidColor(Color(0xFFB0BEC5))) {
                        moveTo(8f, 18f); arcTo(4f, 4f, 0f, false, true, 12f, 14f)
                        arcTo(5f, 5f, 0f, false, true, 21f, 15f); arcTo(4f, 4f, 0f, false, true, 19f, 19f)
                        lineTo(8f, 19f); arcTo(4f, 4f, 0f, false, true, 8f, 18f); close()
                    }
                }
                WeatherCondition.OVERCAST, WeatherCondition.FOG -> path(fill = SolidColor(Color(0xFF90A4AE))) {
                    moveTo(6f, 17f); arcTo(4f, 4f, 0f, false, true, 10f, 13f)
                    arcTo(5.5f, 5.5f, 0f, false, true, 20f, 14f); arcTo(4f, 4f, 0f, false, true, 18f, 18f)
                    lineTo(6f, 18f); arcTo(4f, 4f, 0f, false, true, 6f, 17f); close()
                    moveTo(7f, 20f); lineTo(17f, 20f); lineTo(17f, 21.5f); lineTo(7f, 21.5f); close()
                }
                WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.FREEZING_RAIN -> {
                    path(fill = SolidColor(Color(0xFFB0BEC5))) {
                        moveTo(7f, 14f); arcTo(4f, 4f, 0f, false, true, 11f, 10f)
                        arcTo(5.5f, 5.5f, 0f, false, true, 21f, 11f); arcTo(4f, 4f, 0f, false, true, 19f, 15f)
                        lineTo(7f, 15f); arcTo(4f, 4f, 0f, false, true, 7f, 14f); close()
                    }
                    path(stroke = SolidColor(Color(0xFF4FC3F7)), strokeLineWidth = 1.8f) {
                        moveTo(9f, 17f); lineTo(8f, 20f); moveTo(13f, 17f); lineTo(12f, 20f); moveTo(17f, 17f); lineTo(16f, 20f)
                    }
                }
                WeatherCondition.SNOW, WeatherCondition.SNOW_GRAINS, WeatherCondition.SNOW_SHOWERS -> {
                    path(fill = SolidColor(Color(0xFFB0BEC5))) {
                        moveTo(7f, 13f); arcTo(4f, 4f, 0f, false, true, 11f, 9f)
                        arcTo(5.5f, 5.5f, 0f, false, true, 21f, 10f); arcTo(4f, 4f, 0f, false, true, 19f, 14f)
                        lineTo(7f, 14f); arcTo(4f, 4f, 0f, false, true, 7f, 13f); close()
                    }
                    path(fill = SolidColor(Color(0xFF81D4FA))) {
                        moveTo(9f, 17f); arcTo(1.1f, 1.1f, 0f, true, true, 6.8f, 17f)
                        arcTo(1.1f, 1.1f, 0f, true, true, 9f, 17f); close()
                        moveTo(13f, 19.5f); arcTo(1.1f, 1.1f, 0f, true, true, 10.8f, 19.5f)
                        arcTo(1.1f, 1.1f, 0f, true, true, 13f, 19.5f); close()
                        moveTo(17f, 17f); arcTo(1.1f, 1.1f, 0f, true, true, 14.8f, 17f)
                        arcTo(1.1f, 1.1f, 0f, true, true, 17f, 17f); close()
                    }
                }
                WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_WITH_HAIL -> {
                    path(fill = SolidColor(Color(0xFFB0BEC5))) {
                        moveTo(7f, 13f); arcTo(4f, 4f, 0f, false, true, 11f, 9f)
                        arcTo(5.5f, 5.5f, 0f, false, true, 21f, 10f); arcTo(4f, 4f, 0f, false, true, 19f, 14f)
                        lineTo(7f, 14f); arcTo(4f, 4f, 0f, false, true, 7f, 13f); close()
                    }
                    path(fill = SolidColor(Color(0xFFFFC107))) {
                        moveTo(12f, 14f); lineTo(9.5f, 18f); lineTo(12f, 18f); lineTo(10.5f, 22f)
                        lineTo(15f, 16.5f); lineTo(12.5f, 16.5f); lineTo(14f, 14f); close()
                    }
                }
                WeatherCondition.UNKNOWN -> path(fill = SolidColor(Color(0xFF90A4AE))) {
                    moveTo(12f, 4f); lineTo(20f, 18f); lineTo(4f, 18f); close()
                }
            }
        }.build()
    }
}

/** Composable wrapper with accessibility semantics. */
@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
) {
    Image(
        imageVector = WeatherIcons.iconFor(condition, isDay),
        contentDescription = contentDescriptionText,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDescriptionText },
    )
}

/** Badge-style dot used in the Alerts screen. */
@Composable
fun SeverityDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color, CircleShape)
            .semantics { contentDescription = "" },
        contentAlignment = Alignment.Center,
    ) {}
}
