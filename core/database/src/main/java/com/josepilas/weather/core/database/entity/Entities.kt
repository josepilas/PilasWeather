package com.josepilas.weather.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Favorite/searched location stored locally. No account, no sync.
 */
@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val countryCode: String? = null,
    val countryName: String? = null,
    val admin1: String? = null,
    val isCurrentLocation: Boolean = false,
    val isFavorite: Boolean = true,
    val sortOrder: Int = 0,
    /** Open-Meteo geocoding id when known — used to dedupe on re-search. */
    val remoteId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Cached weather JSON per location. One row per location: the freshest bundle.
 * The JSON blob is the provider response mapped to WeatherBundle via
 * kotlinx-serialization, so the cache keeps nulls exactly as fetched.
 */
@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val locationId: Long,
    val providerId: String,
    val fetchedAtMillis: Long,
    val bundleJson: String,
    /** Marks rows served when offline; UI shows the "may be outdated" banner from fetchedAt. */
    val lastShownAtMillis: Long = System.currentTimeMillis(),
)

/**
 * User-installed language pack (imported XML via SAF).
 * Builtin languages (en-US, pt-BR, es-ES) are NOT rows here — they ship in assets.
 */
@Entity(tableName = "language_packs")
data class LanguagePackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,           // BCP-47-ish tag from the file, e.g. "de-DE"
    val name: String,           // English name of the language
    val nativeName: String,     // endonym shown in the picker
    val schemaVersion: Int,
    val baseLanguage: String,
    val baseVersion: String,
    val direction: String,      // "ltr" | "rtl"
    val packJson: String,       // parsed sections -> id -> string, serialized
    val installedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Forecast Tracking: one monitored (location, target date) pair.
 */
@Entity(tableName = "forecast_monitors")
data class ForecastMonitorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationId: Long,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    /** Target local date in the location's own timezone, ISO-8601 (yyyy-MM-dd). */
    val targetDate: String,
    /** Sensitivity preset: LOW / NORMAL / HIGH / CUSTOM */
    val sensitivity: String = "NORMAL",
    // Custom thresholds (used when sensitivity == CUSTOM)
    val tempThresholdC: Double? = null,
    val precipProbThresholdPct: Int? = null,
    val precipMmThreshold: Double? = null,
    val windThresholdKmh: Double? = null,
    val paused: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    /** Last notification time per monitor — dedup/cooldown input. */
    val lastNotifiedAtMillis: Long? = null,
)

/**
 * Forecast snapshot: a stored version of the forecast for a monitored date.
 * Snapshots are forecast versions — never observed weather.
 */
@Entity(tableName = "forecast_snapshots")
data class ForecastSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monitorId: Long,
    val locationId: Long,
    /** Target local date ISO-8601. */
    val targetDate: String,
    /** When THIS forecast version was retrieved. */
    val retrievedAtMillis: Long,
    val providerId: String,
    val maxTempC: Double? = null,
    val minTempC: Double? = null,
    val precipitationProbabilityPct: Int? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val windMaxKmh: Double? = null,
    val windGustKmh: Double? = null,
    val sunriseIso: String? = null,
    val sunsetIso: String? = null,
)

/**
 * Notification history — powers dedup ("don't repeat the same event").
 * `dedupKey` identifies the event identity (monitor + date + change signature).
 */
@Entity(
    tableName = "notification_log",
    indices = [androidx.room.Index("dedupKey", unique = true)],
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupKey: String,
    val category: String,
    val locationId: Long,
    val postedAtMillis: Long,
    /** Short human-readable summary for the Alerts history screen. */
    val summary: String,
)
