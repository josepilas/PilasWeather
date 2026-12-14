package com.josepilas.weather.core.common.model

/**
 * Provider-agnostic units. Weather data is stored internally in these canonical
 * units and converted only for display, which keeps conversions in one place and
 * makes unit preferences instant to apply without re-fetching data.
 *
 * Canonical units:
 *  - Temperature: degrees Celsius
 *  - Wind speed: kilometers per hour
 *  - Precipitation: millimeters
 *  - Pressure: hectopascals (hPa)
 */
object Units {
    /** Temperature scales offered to the user. */
    enum class Temperature { CELSIUS, FAHRENHEIT, KELVIN }

    /** Wind speed scales offered to the user. */
    enum class WindSpeed { KILOMETERS_PER_HOUR, METERS_PER_SECOND, MILES_PER_HOUR, KNOTS }

    /** Pressure display units. */
    enum class Pressure { HECTOPASCAL, MILLIMETERS_MERCURY, INCHES_MERCURY }

    /** Precipitation display units. */
    enum class Precipitation { MILLIMETERS, INCHES }
}

/** Conversion helpers. All inputs are canonical (Celsius, km/h, mm, hPa). */
object UnitConverter {
    fun temperatureCelsiusTo(value: Double, target: Units.Temperature): Double = when (target) {
        Units.Temperature.CELSIUS -> value
        Units.Temperature.FAHRENHEIT -> value * 9.0 / 5.0 + 32.0
        Units.Temperature.KELVIN -> value + 273.15
    }

    fun windKmhTo(value: Double, target: Units.WindSpeed): Double = when (target) {
        Units.WindSpeed.KILOMETERS_PER_HOUR -> value
        Units.WindSpeed.METERS_PER_SECOND -> value / 3.6
        Units.WindSpeed.MILES_PER_HOUR -> value / 1.609344
        Units.WindSpeed.KNOTS -> value / 1.852
    }

    fun precipitationMmTo(value: Double, target: Units.Precipitation): Double = when (target) {
        Units.Precipitation.MILLIMETERS -> value
        Units.Precipitation.INCHES -> value / 25.4
    }

    fun pressureHpaTo(value: Double, target: Units.Pressure): Double = when (target) {
        Units.Pressure.HECTOPASCAL -> value
        Units.Pressure.MILLIMETERS_MERCURY -> value * 0.750061561303 // 1 hPa = 0.750062 mmHg
        Units.Pressure.INCHES_MERCURY -> value * 0.0295299830714
    }
}

/** Beaufort scale classification from km/h — used for human-friendly wind labels. */
object BeaufortScale {
    data class Beaufort(val force: Int, val labelKey: String)

    private val thresholds = listOf(
        1.0 to 0, 6.0 to 1, 12.0 to 2, 20.0 to 3, 29.0 to 4, 39.0 to 5,
        50.0 to 6, 62.0 to 7, 75.0 to 8, 89.0 to 9, 103.0 to 10,
    )

    fun fromKmh(kmh: Double): Beaufort {
        val force = thresholds.lastOrNull { kmh >= it.first }?.second ?: 0
        return Beaufort(coerceIn(force, 0, 12), "weather_beaufort_$force")
    }

    private fun coerceIn(v: Int, lo: Int, hi: Int) = if (v < lo) lo else if (v > hi) hi else v
}

/**
 * UV index risk banding, per WHO guidance:
 * https://www.who.int/news-room/questions-and-answers/item/radiation-the-ultraviolet-(uv)-index
 */
object UvIndexBands {
    data class Band(val range: IntRange, val labelKey: String)

    val bands = listOf(
        0..2 to "weather_uv_low",
        3..5 to "weather_uv_moderate",
        6..7 to "weather_uv_high",
        8..10 to "weather_uv_very_high",
        11..Int.MAX_VALUE to "weather_uv_extreme",
    )

    fun bandFor(uv: Double): Band {
        val u = uv.toInt()
        val key = bands.firstOrNull { u in it.first }?.second ?: "weather_uv_extreme"
        return Band(u..u, key)
    }
}

/** Compass direction from meteorological degrees (0 = North, 180 = South). */
object WindDirection {
    data class Cardinal(val degrees: Int, val labelKey: String)

    private val cardinals = listOf(
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
        "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW",
    )

    fun cardinal(degrees: Int): Cardinal {
        val normalized = ((degrees % 360) + 360) % 360
        val index = ((normalized + 11.25) / 22.5).toInt() % 16
        return Cardinal(normalized, "wind_dir_${cardinals[index].lowercase()}")
    }
}
