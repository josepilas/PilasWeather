package com.josepilas.weather.core.common

import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.common.util.DateFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * Date/timezone handling: cross-timezone correctness is essential for both
 * display and Forecast Tracking target-date boundaries.
 */
class DateHandlingTest {

    @Test
    fun `zone resolution falls back safely on bad tz`() {
        val loc = WeatherLocation(id = 1, name = "X", latitude = 0.0, longitude = 0.0, timezone = "Not/AZone")
        // Must not throw; falls back to system default.
        assertEquals(ZoneId.systemDefault(), loc.zoneId)
    }

    @Test
    fun `utc instant renders in location zone`() {
        // 2026-12-13T18:00Z == 15:00 in São Paulo (UTC-3)
        val instant = Instant.parse("2026-12-13T18:00:00Z")
        val zone = ZoneId.of("America/Sao_Paulo")
        val text = DateFormats.dateTime(instant, zone, Locale.US)
        assertTrue(text.contains("15"))
    }

    @Test
    fun `weekday formatting respects locale`() {
        val date = LocalDate.of(2026, 12, 13) // a Sunday
        assertEquals("Sunday", DateFormats.weekday(date, Locale.US))
        assertEquals("domingo", DateFormats.weekday(date, Locale("pt", "BR")).lowercase().trim())
        assertEquals("Sunday", DateFormats.weekday(date, Locale.UK))
    }

    @Test
    fun `iso date round trip`() {
        val date = LocalDate.of(2026, 12, 17)
        val iso = DateFormats.isoDate(date)
        assertEquals("2026-12-17", iso)
        assertEquals(date, DateFormats.parseIsoDate(iso))
        assertEquals(null, DateFormats.parseIsoDate("not-a-date"))
    }

    @Test
    fun `same instant different zones yields same target date boundary rules`() {
        // A monitor's target date is evaluated in the LOCATION's timezone.
        val instant = Instant.parse("2026-12-17T02:30:00Z")
        val saoPaulo = LocalDateTime.ofInstant(instant, ZoneId.of("America/Sao_Paulo"))
        val tokyo = LocalDateTime.ofInstant(instant, ZoneId.of("Asia/Tokyo"))
        // 02:30Z = 2026-12-16 23:30 in São Paulo but 2026-12-17 11:30 in Tokyo.
        assertEquals(16, saoPaulo.dayOfMonth)
        assertEquals(17, tokyo.dayOfMonth)
    }

    @Test
    fun `decimal separator follows locale`() {
        // pt-BR uses comma; en-US uses dot.
        assertEquals("24,5", String.format(Locale("pt", "BR"), "%.1f", 24.5))
        assertEquals("24.5", String.format(Locale.US, "%.1f", 24.5))
    }
}
