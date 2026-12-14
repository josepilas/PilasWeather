package com.josepilas.weather.core.notifications

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

private val Context.quietHoursStore by preferencesDataStore(name = "pilas_settings")

/**
 * Quiet hours: a daily window during which non-critical notifications are
 * suppressed. Severe tracking changes can override via respectQuietHours=false.
 *
 * The window supports wrapping midnight (e.g. 22:00 -> 07:00).
 */
@Singleton
class QuietHours @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val startMinute: Flow<Int?> = context.quietHoursStore.data.map { it[START] }
    val endMinute: Flow<Int?> = context.quietHoursStore.data.map { it[END] }

    suspend fun set(startMinute: Int?, endMinute: Int?) {
        context.quietHoursStore.edit { prefs ->
            val startKey = intPreferencesKey("quiet_start")
            val endKey = intPreferencesKey("quiet_end")
            if (startMinute == null || endMinute == null) {
                prefs.remove(startKey)
                prefs.remove(endKey)
            } else {
                prefs[startKey] = startMinute.coerceIn(0, 24 * 60 - 1)
                prefs[endKey] = endMinute.coerceIn(0, 24 * 60 - 1)
            }
        }
    }

    companion object {
        private val START = intPreferencesKey("quiet_start")
        private val END = intPreferencesKey("quiet_end")

        /**
         * Pure check for testability: is [now] inside the window?
         * Handles midnight wrap: start > end means "evening to next morning".
         */
        fun isQuiet(nowMinutes: Int, startMinutes: Int?, endMinutes: Int?): Boolean {
            if (startMinutes == null || endMinutes == null) return false
            return if (startMinutes <= endMinutes) {
                nowMinutes in startMinutes..endMinutes
            } else {
                nowMinutes >= startMinutes || nowMinutes <= endMinutes
            }
        }
    }

    /** Runtime check with the current settings + clock. */
    suspend fun isQuietNow(): Boolean {
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        return isQuiet(now, startMinute.first(), endMinute.first())
    }
}
