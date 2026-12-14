package com.josepilas.weather.tracking

import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Change detection tests — the heart of Forecast Tracking.
 *
 * The Sunday→Tuesday scenario from the spec:
 *   prev: max 28, min 19, partly cloudy (code 2)
 *   curr: max 22, min 18, rain/thunder (code 95)
 * must produce: temp drop + condition change + thunderstorm + (prob change).
 */
class ChangeDetectionTest {

    private fun snapshot(
        max: Double? = 28.0,
        min: Double? = 19.0,
        prob: Int? = 10,
        mm: Double? = 0.0,
        code: Int? = 2,
        wind: Double? = 12.0,
        gust: Double? = 20.0,
    ) = ForecastSnapshotEntity(
        monitorId = 1L,
        locationId = 1L,
        targetDate = "2026-12-17",
        retrievedAtMillis = System.currentTimeMillis(),
        providerId = "open-meteo",
        maxTempC = max,
        minTempC = min,
        precipitationProbabilityPct = prob,
        precipitationMm = mm,
        weatherCode = code,
        windMaxKmh = wind,
        windGustKmh = gust,
    )

    @Test
    fun `spec scenario partly cloudy to rain thunderstorm is detected`() {
        val prev = snapshot() // 28/19, partly cloudy, 10%
        val curr = snapshot(max = 22.0, min = 18.0, prob = 70, mm = 6.0, code = 95)

        val changes = ChangeDetection.detectChanges(prev, curr, Sensitivity.NORMAL)

        assertTrue(changes.any { it is ForecastChange.MaxTemp && it.from == 28.0 && it.to == 22.0 })
        assertTrue(changes.any { it is ForecastChange.Condition })
        assertTrue(changes.any { it is ForecastChange.NewThunderstorm })
        assertTrue(changes.any { it is ForecastChange.PrecipProbability })
        assertTrue(changes.any { it is ForecastChange.PrecipVolume })
    }

    @Test
    fun `insignificant fluctuation below threshold is ignored`() {
        val prev = snapshot(max = 20.0, prob = 40)
        val curr = snapshot(max = 21.5, prob = 45) // 1.5°C < 4°C, 5% < 15%
        val changes = ChangeDetection.detectChanges(prev, curr, Sensitivity.NORMAL)
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `sensitivity levels change the trigger boundary`() {
        val prev = snapshot(max = 20.0)
        val curr = snapshot(max = 22.5) // 2.5°C delta

        assertTrue(ChangeDetection.detectChanges(prev, curr, Sensitivity.HIGH).isNotEmpty())
        assertTrue(ChangeDetection.detectChanges(prev, curr, Sensitivity.NORMAL).isEmpty())
        assertTrue(ChangeDetection.detectChanges(prev, curr, Sensitivity.LOW).isEmpty())
    }

    @Test
    fun `custom thresholds are honored`() {
        val prev = snapshot(max = 20.0, prob = 40)
        val curr = snapshot(max = 23.0, prob = 55)
        val changes = ChangeDetection.detectChanges(
            prev, curr, Sensitivity.CUSTOM,
            customTemp = 5.0, customProb = 10,
        )
        // 3°C < custom 5°C, but 15% >= custom 10% -> only the probability change.
        assertTrue(changes.none { it is ForecastChange.MaxTemp })
        assertTrue(changes.any { it is ForecastChange.PrecipProbability })
    }

    @Test
    fun `clear to rain triggers, rain to drizzle does not (same precip class)`() {
        val clear = snapshot(code = 0)
        val rain = snapshot(code = 63)
        assertTrue(ChangeDetection.detectChanges(clear, rain, Sensitivity.NORMAL).any { it is ForecastChange.Condition })

        val drizzle = snapshot(code = 51)
        // rain -> drizzle: both precipitating, NORMAL does not fire condition change
        val changes = ChangeDetection.detectChanges(rain, drizzle, Sensitivity.NORMAL)
        assertFalse(changes.any { it is ForecastChange.Condition })
        // but HIGH does (any condition change)
        assertTrue(
            ChangeDetection.detectChanges(rain, drizzle, Sensitivity.HIGH).any { it is ForecastChange.Condition },
        )
    }

    @Test
    fun `thunderstorm newly appearing is flagged even at low sensitivity`() {
        val prev = snapshot(code = 3) // overcast
        val curr = snapshot(code = 95) // thunderstorm
        val changes = ChangeDetection.detectChanges(prev, curr, Sensitivity.LOW)
        assertTrue(changes.any { it is ForecastChange.NewThunderstorm })
    }

    @Test
    fun `null values never crash and produce no phantom changes`() {
        val prev = snapshot(max = null, min = null, prob = null, code = null)
        val curr = snapshot(max = 28.0, min = 19.0, prob = 10, code = 2)
        // All prev null: nothing comparable -> no changes, no crash.
        assertTrue(ChangeDetection.detectChanges(prev, curr, Sensitivity.NORMAL).isEmpty())
    }

    @Test
    fun `wind change detection`() {
        val prev = snapshot(wind = 10.0)
        val curr = snapshot(wind = 25.0) // 15 km/h delta
        // NORMAL threshold is 10 km/h -> 15 fires.
        assertTrue(
            ChangeDetection.detectChanges(prev, curr, Sensitivity.NORMAL).any { it is ForecastChange.Wind },
        )
        // LOW threshold is 15 km/h -> 15 does NOT fire (>= is not met at exactly 15? delta is exactly 15.0 >= 15.0 fires).
        // Use a smaller delta for a clean LOW rejection:
        val small = ChangeDetection.detectChanges(prev, snapshot(wind = 20.0), Sensitivity.LOW) // delta 10 < 15
        assertTrue(small.none { it is ForecastChange.Wind })
    }

    @Test
    fun `identical snapshots produce zero changes`() {
        val prev = snapshot(retrievedAtMillis = 1L)
        val curr = snapshot(retrievedAtMillis = 2L)
        // Same entity values, different retrieval time: content-wise identical.
        // NOTE: detectChanges compares forecast VALUES only.
        val changes = ChangeDetection.detectChanges(
            prev.copy(id = 1), curr.copy(id = 2), Sensitivity.HIGH,
        )
        assertTrue(changes.isEmpty())
    }
}
