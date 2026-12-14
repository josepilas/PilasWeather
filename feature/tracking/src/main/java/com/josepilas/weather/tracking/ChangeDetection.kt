package com.josepilas.weather.tracking

import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.common.model.isPrecipitating
import com.josepilas.weather.core.common.model.isThunderstorm

/**
 * Sensitivity presets for forecast-change detection.
 *
 * Thresholds are *deltas between forecast versions* for the same target date —
 * they are heuristics for "would a user care about this revision", NOT
 * meteorological rules. This distinction is surfaced in the UI copy.
 */
enum class Sensitivity(
    val tempDeltaC: Double,
    val precipProbDeltaPct: Int,
    val precipMmDelta: Double,
    val windDeltaKmh: Double,
    val notifyOnAnyConditionChange: Boolean,
) {
    LOW(6.0, 25, 3.0, 15.0, false),
    NORMAL(4.0, 15, 2.0, 10.0, false),
    HIGH(2.0, 10, 1.0, 5.0, true),
    // CUSTOM resolves thresholds from the monitor row itself.
    CUSTOM(4.0, 15, 2.0, 10.0, false);

    companion object {
        fun custom(temp: Double?, prob: Int?, mm: Double?, wind: Double?): Sensitivity {
            // Returns CUSTOM with caller-supplied overrides resolved by the engine.
            return CUSTOM
        }
    }
}

/** A single detected, human-explainable forecast change. */
sealed interface ForecastChange {
    /** maxTemp moved by >= threshold. */
    data class MaxTemp(val from: Double, val to: Double, val delta: Double) : ForecastChange

    data class MinTemp(val from: Double, val to: Double, val delta: Double) : ForecastChange

    /** condition class changed (e.g. partly cloudy -> rain). */
    data class Condition(
        val from: com.josepilas.weather.core.common.model.WeatherCondition,
        val to: com.josepilas.weather.core.common.model.WeatherCondition,
    ) : ForecastChange

    /** thunderstorms newly appear in the forecast. */
    data object NewThunderstorm : ForecastChange

    data class PrecipProbability(val from: Int?, val to: Int?, val delta: Int) : ForecastChange

    data class PrecipVolume(val from: Double?, val to: Double?, val delta: Double) : ForecastChange

    data class Wind(val from: Double?, val to: Double?, val delta: Double) : ForecastChange
}

/**
 * Pure change-detection logic, separated from persistence and notification
 * dispatch so it is trivially unit-testable.
 */
object ChangeDetection {

    fun detectChanges(
        previous: ForecastSnapshotEntity,
        current: ForecastSnapshotEntity,
        sensitivity: Sensitivity,
        customTemp: Double? = null,
        customProb: Int? = null,
        customMm: Double? = null,
        customWind: Double? = null,
    ): List<ForecastChange> {
        val changes = mutableListOf<ForecastChange>()

        val tempThresh = if (sensitivity == Sensitivity.CUSTOM) (customTemp ?: 4.0) else sensitivity.tempDeltaC
        val probThresh = if (sensitivity == Sensitivity.CUSTOM) (customProb ?: 15) else sensitivity.precipProbDeltaPct
        val mmThresh = if (sensitivity == Sensitivity.CUSTOM) (customMm ?: 2.0) else sensitivity.precipMmDelta
        val windThresh = if (sensitivity == Sensitivity.CUSTOM) (customWind ?: 10.0) else sensitivity.windDeltaKmh
        val anyCondition = if (sensitivity == Sensitivity.CUSTOM) true else sensitivity.notifyOnAnyConditionChange

        // ---- Temperature ----
        val prevMax = previous.maxTempC
        val currMax = current.maxTempC
        if (prevMax != null && currMax != null) {
            val delta = currMax - prevMax
            if (kotlin.math.abs(delta) >= tempThresh) {
                changes += ForecastChange.MaxTemp(prevMax, currMax, delta)
            }
        }
        val prevMin = previous.minTempC
        val currMin = current.minTempC
        if (prevMin != null && currMin != null) {
            val delta = currMin - prevMin
            if (kotlin.math.abs(delta) >= tempThresh) {
                changes += ForecastChange.MinTemp(prevMin, currMin, delta)
            }
        }

        // ---- Condition ----
        val prevCond = previous.weatherCode?.let { com.josepilas.weather.core.common.model.WeatherCondition.fromWmoCode(it) }
        val currCond = current.weatherCode?.let { com.josepilas.weather.core.common.model.WeatherCondition.fromWmoCode(it) }
        if (prevCond != null && currCond != null && prevCond != currCond) {
            val toRain = currCond.isPrecipitating && !prevCond.isPrecipitating
            val cleared = !currCond.isPrecipitating && prevCond.isPrecipitating
            // Notify on: clear→rain, rain→clear, or any change at high sensitivity.
            if (toRain || cleared || anyCondition) {
                changes += ForecastChange.Condition(prevCond, currCond)
            }
            if (currCond.isThunderstorm && !prevCond.isThunderstorm) {
                changes += ForecastChange.NewThunderstorm
            }
        }

        // ---- Precipitation probability ----
        val prevProb = previous.precipitationProbabilityPct
        val currProb = current.precipitationProbabilityPct
        if (prevProb != null && currProb != null) {
            val delta = currProb - prevProb
            if (kotlin.math.abs(delta) >= probThresh) {
                changes += ForecastChange.PrecipProbability(prevProb, currProb, delta)
            }
        }

        // ---- Precipitation volume ----
        val prevMm = previous.precipitationMm
        val currMm = current.precipitationMm
        if (prevMm != null && currMm != null) {
            val delta = currMm - prevMm
            if (kotlin.math.abs(delta) >= mmThresh) {
                changes += ForecastChange.PrecipVolume(prevMm, currMm, delta)
            }
        }

        // ---- Wind ----
        val prevWind = previous.windMaxKmh
        val currWind = current.windMaxKmh
        if (prevWind != null && currWind != null) {
            val delta = currWind - prevWind
            if (kotlin.math.abs(delta) >= windThresh) {
                changes += ForecastChange.Wind(prevWind, currWind, delta)
            }
        }

        return changes
    }
}
