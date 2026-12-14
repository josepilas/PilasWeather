package com.josepilas.weather.core.common

import com.josepilas.weather.core.common.model.BeaufortScale
import com.josepilas.weather.core.common.model.UnitConverter
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.common.model.UvIndexBands
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.common.model.WindDirection
import com.josepilas.weather.core.common.model.isPrecipitating
import com.josepilas.weather.core.common.model.isThunderstorm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Units, WMO code mapping, Beaufort, UV bands, wind direction.
 * All conversions verified against reference values.
 */
class UnitsAndCodesTest {

    // ---------------- unit conversions ----------------

    @Test
    fun `celsius to fahrenheit`() {
        assertEquals(32.0, UnitConverter.temperatureCelsiusTo(0.0, Units.Temperature.FAHRENHEIT), 0.001)
        assertEquals(212.0, UnitConverter.temperatureCelsiusTo(100.0, Units.Temperature.FAHRENHEIT), 0.001)
        assertEquals(68.0, UnitConverter.temperatureCelsiusTo(20.0, Units.Temperature.FAHRENHEIT), 0.001)
    }

    @Test
    fun `celsius to kelvin`() {
        assertEquals(273.15, UnitConverter.temperatureCelsiusTo(0.0, Units.Temperature.KELVIN), 0.001)
        assertEquals(293.15, UnitConverter.temperatureCelsiusTo(20.0, Units.Temperature.KELVIN), 0.001)
    }

    @Test
    fun `wind conversions`() {
        // 36 km/h == 10 m/s == 22.469 mph == 19.438 knots
        assertEquals(10.0, UnitConverter.windKmhTo(36.0, Units.WindSpeed.METERS_PER_SECOND), 0.01)
        assertEquals(22.369, UnitConverter.windKmhTo(36.0, Units.WindSpeed.MILES_PER_HOUR), 0.05)
        assertEquals(19.438, UnitConverter.windKmhTo(36.0, Units.WindSpeed.KNOTS), 0.05)
    }

    @Test
    fun `precipitation and pressure conversions`() {
        assertEquals(1.0, UnitConverter.precipitationMmTo(25.4, Units.Precipitation.INCHES), 0.001)
        assertEquals(750.06, UnitConverter.pressureHpaTo(1000.0, Units.Pressure.MILLIMETERS_MERCURY), 0.1)
        assertEquals(29.53, UnitConverter.pressureHpaTo(1000.0, Units.Pressure.INCHES_MERCURY), 0.05)
    }

    // ---------------- WMO codes ----------------

    @Test
    fun `wmo code mapping covers the full table`() {
        assertEquals(WeatherCondition.CLEAR_SKY, WeatherCondition.fromWmoCode(0))
        assertEquals(WeatherCondition.MOSTLY_CLEAR, WeatherCondition.fromWmoCode(1))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmoCode(2))
        assertEquals(WeatherCondition.OVERCAST, WeatherCondition.fromWmoCode(3))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmoCode(45))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmoCode(48))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmoCode(51))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmoCode(53))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(61))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(80))
        assertEquals(WeatherCondition.FREEZING_RAIN, WeatherCondition.fromWmoCode(66))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(71))
        assertEquals(WeatherCondition.SNOW_GRAINS, WeatherCondition.fromWmoCode(77))
        assertEquals(WeatherCondition.SNOW_SHOWERS, WeatherCondition.fromWmoCode(85))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95))
        assertEquals(WeatherCondition.THUNDERSTORM_WITH_HAIL, WeatherCondition.fromWmoCode(99))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmoCode(-5))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmoCode(12345))
    }

    @Test
    fun `precipitation classification`() {
        assertTrue(WeatherCondition.RAIN.isPrecipitating)
        assertTrue(WeatherCondition.THUNDERSTORM.isPrecipitating)
        assertTrue(WeatherCondition.SNOW.isPrecipitating)
        assertFalse(WeatherCondition.CLEAR_SKY.isPrecipitating)
        assertFalse(WeatherCondition.PARTLY_CLOUDY.isPrecipitating)
        assertFalse(WeatherCondition.FOG.isPrecipitating)
    }

    @Test
    fun `thunderstorm classification`() {
        assertTrue(WeatherCondition.THUNDERSTORM.isThunderstorm)
        assertTrue(WeatherCondition.THUNDERSTORM_WITH_HAIL.isThunderstorm)
        assertFalse(WeatherCondition.RAIN.isThunderstorm)
    }

    // ---------------- Beaufort ----------------

    @Test
    fun `beaufort scale thresholds`() {
        assertEquals(0, BeaufortScale.fromKmh(0.5).force)
        assertEquals(1, BeaufortScale.fromKmh(2.0).force)
        assertEquals(2, BeaufortScale.fromKmh(7.0).force)
        assertEquals(3, BeaufortScale.fromKmh(15.0).force)
        assertEquals(4, BeaufortScale.fromKmh(24.0).force)
        assertEquals(5, BeaufortScale.fromKmh(35.0).force)
        assertEquals(6, BeaufortScale.fromKmh(45.0).force)
        assertEquals(7, BeaufortScale.fromKmh(56.0).force)
        assertEquals(8, BeaufortScale.fromKmh(68.0).force)
        assertEquals(9, BeaufortScale.fromKmh(80.0).force)
        assertEquals(10, BeaufortScale.fromKmh(95.0).force)
    }

    // ---------------- UV bands ----------------

    @Test
    fun `uv index who bands`() {
        assertEquals("weather_uv_low", UvIndexBands.bandFor(1.0).labelKey)
        assertEquals("weather_uv_low", UvIndexBands.bandFor(2.9).labelKey)
        assertEquals("weather_uv_moderate", UvIndexBands.bandFor(3.0).labelKey)
        assertEquals("weather_uv_moderate", UvIndexBands.bandFor(5.0).labelKey)
        assertEquals("weather_uv_high", UvIndexBands.bandFor(6.0).labelKey)
        assertEquals("weather_uv_very_high", UvIndexBands.bandFor(8.0).labelKey)
        assertEquals("weather_uv_extreme", UvIndexBands.bandFor(11.0).labelKey)
    }

    // ---------------- wind direction ----------------

    @Test
    fun `wind direction cardinals`() {
        assertEquals("wind_dir_n", WindDirection.cardinal(0).labelKey)
        assertEquals("wind_dir_n", WindDirection.cardinal(359).labelKey) // 359 -> N (within 11.25°)
        assertEquals("wind_dir_e", WindDirection.cardinal(90).labelKey)
        assertEquals("wind_dir_s", WindDirection.cardinal(180).labelKey)
        assertEquals("wind_dir_w", WindDirection.cardinal(270).labelKey)
        assertEquals("wind_dir_ne", WindDirection.cardinal(45).labelKey)
        assertEquals("wind_dir_sw", WindDirection.cardinal(225).labelKey)
    }
}
