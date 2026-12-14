package com.josepilas.weather.core.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Quiet-hours window math, including the midnight-wrapping case.
 */
class QuietHoursTest {

    @Test
    fun `null window disables quiet hours`() {
        assertFalse(QuietHours.isQuiet(nowMinutes = 600, startMinutes = null, endMinutes = null))
    }

    @Test
    fun `same-day window`() {
        // 22:00 -> 23:00 (1320 -> 1380)
        assertTrue(QuietHours.isQuiet(nowMinutes = 1350, startMinutes = 1320, endMinutes = 1380))
        assertFalse(QuietHours.isQuiet(nowMinutes = 1200, startMinutes = 1320, endMinutes = 1380))
    }

    @Test
    fun `midnight-wrapping window`() {
        // 22:00 -> 07:00 (1320 -> 420)
        assertTrue(QuietHours.isQuiet(nowMinutes = 1380, startMinutes = 1320, endMinutes = 420)) // 23:00
        assertTrue(QuietHours.isQuiet(nowMinutes = 180, startMinutes = 1320, endMinutes = 420)) // 03:00
        assertTrue(QuietHours.isQuiet(nowMinutes = 420, startMinutes = 1320, endMinutes = 420)) // 07:00 boundary
        assertFalse(QuietHours.isQuiet(nowMinutes = 600, startMinutes = 1320, endMinutes = 420)) // 10:00
        assertFalse(QuietHours.isQuiet(nowMinutes = 720, startMinutes = 1320, endMinutes = 420)) // noon
    }

    @Test
    fun `boundaries are inclusive`() {
        assertTrue(QuietHours.isQuiet(nowMinutes = 60, startMinutes = 60, endMinutes = 120))
        assertTrue(QuietHours.isQuiet(nowMinutes = 120, startMinutes = 60, endMinutes = 120))
    }
}
