package com.josepilas.weather.data.repositories.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import com.josepilas.weather.core.common.model.Units
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "pilas_settings")

/**
 * User preferences, stored locally with DataStore. No account, no sync, no upload.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val store = context.settingsDataStore

    /** Theme: "system" | "light" | "dark" */
    val themeMode: Flow<ThemeMode> = store.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrElse { ThemeMode.SYSTEM }
    }

    /** Material You / dynamic color. */
    val dynamicColor: Flow<Boolean> = store.data.map { it[DYNAMIC_COLOR] ?: true }

    /** Selected language pack code ("en-US", "pt-BR", "de-DE" from an imported pack…). */
    val languageCode: Flow<String> = store.data.map { it[LANGUAGE_CODE] ?: "en-US" }

    /** Unit preferences (canonical storage units are metric; conversion is display-only). */
    val temperatureUnit: Flow<Units.Temperature> = store.data.map {
        runCatching { Units.Temperature.valueOf(it[TEMP_UNIT] ?: Units.Temperature.CELSIUS.name) }
            .getOrElse { Units.Temperature.CELSIUS }
    }

    val windUnit: Flow<Units.WindSpeed> = store.data.map {
        runCatching { Units.WindSpeed.valueOf(it[WIND_UNIT] ?: Units.WindSpeed.KILOMETERS_PER_HOUR.name) }
            .getOrElse { Units.WindSpeed.KILOMETERS_PER_HOUR }
    }

    val pressureUnit: Flow<Units.Pressure> = store.data.map {
        runCatching { Units.Pressure.valueOf(it[PRESSURE_UNIT] ?: Units.Pressure.HECTOPASCAL.name) }
            .getOrElse { Units.Pressure.HECTOPASCAL }
    }

    val precipitationUnit: Flow<Units.Precipitation> = store.data.map {
        runCatching { Units.Precipitation.valueOf(it[PRECIP_UNIT] ?: Units.Precipitation.MILLIMETERS.name) }
            .getOrElse { Units.Precipitation.MILLIMETERS }
    }

    /** Currently selected location (weather screens). */
    val selectedLocationId: Flow<Long?> = store.data.map { it[SELECTED_LOCATION]?.toLongOrNull() }

    /** Widget-config per widget id: locationId — stored as "widget-<id>" keys. */
    fun widgetLocationId(widgetId: Int): Flow<Long?> =
        store.data.map { it[stringPreferencesKey("widget_${widgetId}_location")]?.toLongOrNull() }

    // ---------------- notification preferences ----------------

    val dailySummaryEnabled: Flow<Boolean> = store.data.map { it[NOTIF_DAILY] ?: false }
    val precipitationAlertsEnabled: Flow<Boolean> = store.data.map { it[NOTIF_PRECIP] ?: true }
    val temperatureAlertsEnabled: Flow<Boolean> = store.data.map { it[NOTIF_TEMP] ?: true }
    val windAlertsEnabled: Flow<Boolean> = store.data.map { it[NOTIF_WIND] ?: true }
    val trackingAlertsEnabled: Flow<Boolean> = store.data.map { it[NOTIF_TRACKING] ?: true }

    /** Daily summary time (hour of day, 0-23; default 8:00). */
    val dailySummaryHour: Flow<Int> = store.data.map { it[NOTIF_DAILY_HOUR] ?: 8 }

    /** Quiet hours window, 24h clock. Null start = disabled. */
    val quietHoursStart: Flow<Int?> = store.data.map { it[QUIET_START] }
    val quietHoursEnd: Flow<Int?> = store.data.map { it[QUIET_END] }

    /** Thresholds (canonical units): temp °C delta, precip probability %, gust km/h. */
    val temperatureThresholdC: Flow<Int> = store.data.map { it[THRESH_TEMP] ?: 4 }
    val precipitationThresholdPct: Flow<Int> = store.data.map { it[THRESH_PRECIP] ?: 50 }
    val windThresholdKmh: Flow<Int> = store.data.map { it[THRESH_WIND] ?: 60 }

    /** Background refresh period in minutes (>= 60; WorkManager minimum is 15). */
    val refreshIntervalMinutes: Flow<Int> = store.data.map { it[REFRESH_MINUTES] ?: 120 }

    /** First-launch flag: seeds a default city so the app is never empty on first open. */
    val onboardingDone: Flow<Boolean> = store.data.map { it[ONBOARDING_DONE] ?: false }

    // ---------------- writers ----------------

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[THEME_MODE] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = store.edit { it[DYNAMIC_COLOR] = enabled }
    suspend fun setLanguageCode(code: String) = store.edit { it[LANGUAGE_CODE] = code }
    suspend fun setTemperatureUnit(unit: Units.Temperature) = store.edit { it[TEMP_UNIT] = unit.name }
    suspend fun setWindUnit(unit: Units.WindSpeed) = store.edit { it[WIND_UNIT] = unit.name }
    suspend fun setPressureUnit(unit: Units.Pressure) = store.edit { it[PRESSURE_UNIT] = unit.name }
    suspend fun setPrecipitationUnit(unit: Units.Precipitation) = store.edit { it[PRECIP_UNIT] = unit.name }
    suspend fun setSelectedLocation(id: Long) = store.edit { it[SELECTED_LOCATION] = id.toString() }
    suspend fun setWidgetLocation(widgetId: Int, locationId: Long?) = store.edit {
        val key = stringPreferencesKey("widget_${widgetId}_location")
        if (locationId == null) it.remove(key) else it[key] = locationId.toString()
    }

    suspend fun setDailySummaryEnabled(v: Boolean) = store.edit { it[NOTIF_DAILY] = v }
    suspend fun setPrecipitationAlertsEnabled(v: Boolean) = store.edit { it[NOTIF_PRECIP] = v }
    suspend fun setTemperatureAlertsEnabled(v: Boolean) = store.edit { it[NOTIF_TEMP] = v }
    suspend fun setWindAlertsEnabled(v: Boolean) = store.edit { it[NOTIF_WIND] = v }
    suspend fun setTrackingAlertsEnabled(v: Boolean) = store.edit { it[NOTIF_TRACKING] = v }
    suspend fun setDailySummaryHour(hour: Int) = store.edit { it[NOTIF_DAILY_HOUR] = hour.coerceIn(0, 23) }
    suspend fun setQuietHours(start: Int?, end: Int?) = store.edit {
        if (start == null || end == null) {
            it.remove(QUIET_START); it.remove(QUIET_END)
        } else {
            it[QUIET_START] = start; it[QUIET_END] = end
        }
    }
    suspend fun setTemperatureThreshold(celsius: Int) = store.edit { it[THRESH_TEMP] = celsius }
    suspend fun setPrecipitationThreshold(pct: Int) = store.edit { it[THRESH_PRECIP] = pct.coerceIn(0, 100) }
    suspend fun setWindThreshold(kmh: Int) = store.edit { it[THRESH_WIND] = kmh }
    suspend fun setRefreshIntervalMinutes(minutes: Int) =
        store.edit { it[REFRESH_MINUTES] = minutes.coerceIn(60, 720) }
    suspend fun setOnboardingDone() = store.edit { it[ONBOARDING_DONE] = true }

    enum class ThemeMode { SYSTEM, LIGHT, DARK }

    companion object {
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val LANGUAGE_CODE = stringPreferencesKey("language_code")
        private val TEMP_UNIT = stringPreferencesKey("unit_temperature")
        private val WIND_UNIT = stringPreferencesKey("unit_wind")
        private val PRESSURE_UNIT = stringPreferencesKey("unit_pressure")
        private val PRECIP_UNIT = stringPreferencesKey("unit_precipitation")
        private val SELECTED_LOCATION = stringPreferencesKey("selected_location")
        private val NOTIF_DAILY = booleanPreferencesKey("notif_daily")
        private val NOTIF_PRECIP = booleanPreferencesKey("notif_precip")
        private val NOTIF_TEMP = booleanPreferencesKey("notif_temp")
        private val NOTIF_WIND = booleanPreferencesKey("notif_wind")
        private val NOTIF_TRACKING = booleanPreferencesKey("notif_tracking")
        private val NOTIF_DAILY_HOUR = intPreferencesKey("notif_daily_hour")
        private val QUIET_START = intPreferencesKey("quiet_start")
        private val QUIET_END = intPreferencesKey("quiet_end")
        private val THRESH_TEMP = intPreferencesKey("threshold_temp")
        private val THRESH_PRECIP = intPreferencesKey("threshold_precip")
        private val THRESH_WIND = intPreferencesKey("threshold_wind")
        private val REFRESH_MINUTES = intPreferencesKey("refresh_minutes")
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
