package com.josepilas.weather.core.common.model

/**
 * Standardized internal weather condition derived from provider WMO-style codes.
 *
 * The enum intentionally maps to semantic groups rather than provider-specific
 * values so alternate providers can be added without touching the UI. Each entry
 * carries the WMO code ranges it covers; see WeatherCondition.fromWmoCode.
 */
enum class WeatherCondition {
    CLEAR_SKY,
    MOSTLY_CLEAR,
    PARTLY_CLOUDY,
    OVERCAST,
    FOG,
    DRIZZLE,
    RAIN,
    FREEZING_RAIN,
    SNOW,
    SNOW_GRAINS,
    SNOW_SHOWERS,
    THUNDERSTORM,
    THUNDERSTORM_WITH_HAIL,
    UNKNOWN;

    companion object {
        /** Open-Meteo / WMO weather interpretation codes (WW codes). */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR_SKY
            1 -> MOSTLY_CLEAR
            2 -> PARTLY_CLOUDY
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57 -> FREEZING_RAIN
            61, 63, 65 -> RAIN
            66, 67 -> FREEZING_RAIN
            71, 73, 75 -> SNOW
            77 -> SNOW_GRAINS
            80, 81, 82 -> RAIN
            85, 86 -> SNOW_SHOWERS
            95 -> THUNDERSTORM
            96, 99 -> THUNDERSTORM_WITH_HAIL
            else -> UNKNOWN
        }
    }
}

/** True when the condition implies measurable precipitation (rain/snow/drizzle). */
val WeatherCondition.isPrecipitating: Boolean
    get() = this in setOf(
        WeatherCondition.DRIZZLE,
        WeatherCondition.RAIN,
        WeatherCondition.FREEZING_RAIN,
        WeatherCondition.SNOW,
        WeatherCondition.SNOW_GRAINS,
        WeatherCondition.SNOW_SHOWERS,
        WeatherCondition.THUNDERSTORM,
        WeatherCondition.THUNDERSTORM_WITH_HAIL,
    )

/** True for thunderstorm variants — used by change-detection "new thunderstorms" rules. */
val WeatherCondition.isThunderstorm: Boolean
    get() = this == WeatherCondition.THUNDERSTORM || this == WeatherCondition.THUNDERSTORM_WITH_HAIL
