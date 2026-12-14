package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.glance.appwidget.GlanceId
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.currentState
import androidx.glance.GlanceId as WidgetGlanceId
import com.josepilas.weather.core.database.entity.WeatherCacheEntity
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.localization.engine.LocalizationEngine

/**
 * Data shared by all five widgets: reads the Room cache directly (never the
 * network), resolves the per-widget location, applies the global language.
 *
 * Widget data flow:
 *   GlanceAppWidgetReceiver.onUpdate -> WidgetState.load(locationId) -> provideGlance
 */
object WidgetData {

    data class WidgetWeather(
        val locationName: String,
        val temperatureC: Double?,
        val apparentC: Double?,
        val condition: WeatherCondition,
        val isDay: Boolean,
        val dailyHighC: Double?,
        val dailyLowC: Double?,
        val nextHours: List<HourTick>,
        val nextDays: List<DayTick>,
        val fetchedAtMillis: Long?,
    ) {
        data class HourTick(val hourLabel: String, val tempC: Double?, val precipPct: Int?)
        data class DayTick(val dayLabel: String, val icon: WeatherCondition, val highC: Double?, val lowC: Double?, val precipPct: Int?)
    }

    fun fromBundle(bundle: WeatherBundle): WidgetWeather {
        val current = bundle.current
        val locale = java.util.Locale.getDefault()
        val zone = bundle.location.zoneId
        val now = java.time.LocalDateTime.now(zone)
        return WidgetWeather(
            locationName = bundle.location.name,
            temperatureC = current.temperatureC,
            apparentC = current.apparentTemperatureC,
            condition = current.weatherCode?.let { WeatherCondition.fromWmoCode(it) } ?: WeatherCondition.UNKNOWN,
            isDay = current.isDay,
            dailyHighC = bundle.daily.firstOrNull()?.maxTemperatureC,
            dailyLowC = bundle.daily.firstOrNull()?.minTemperatureC,
            nextHours = bundle.hourly
                .filter { it.time.isAfter(now) }
                .take(4)
                .map {
                    WidgetWeather.HourTick(
                        hourLabel = it.time.format(java.time.format.DateTimeFormatter.ofPattern("HH")),
                        tempC = it.temperatureC,
                        precipPct = it.precipitationProbabilityPercent,
                    )
                },
            nextDays = bundle.daily.drop(1).take(4).map {
                WidgetWeather.DayTick(
                    dayLabel = it.date.format(java.time.format.DateTimeFormatter.ofPattern("EEE", locale)),
                    icon = it.weatherCode?.let { c -> WeatherCondition.fromWmoCode(c) } ?: WeatherCondition.UNKNOWN,
                    highC = it.maxTemperatureC,
                    lowC = it.minTemperatureC,
                    precipPct = it.precipitationProbabilityPercent,
                )
            },
            fetchedAtMillis = bundle.fetchedAt.toEpochMilli(),
        )
    }

    /** Fallback UI state when there is no cached data at all. */
    fun empty(locationName: String?): WidgetWeather = WidgetWeather(
        locationName = locationName ?: "—",
        temperatureC = null,
        apparentC = null,
        condition = WeatherCondition.UNKNOWN,
        isDay = true,
        dailyHighC = null,
        dailyLowC = null,
        nextHours = emptyList(),
        nextDays = emptyList(),
        fetchedAtMillis = null,
    )
}
