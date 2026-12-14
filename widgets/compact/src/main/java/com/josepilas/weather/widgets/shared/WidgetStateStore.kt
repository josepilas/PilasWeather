package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.josepilas.weather.core.database.PilasDatabase
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.parser.LanguagePackParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Widget-side persistence and data access.
 *
 *  - Per-widget location: DataStore key "widget_<appWidgetId>_location".
 *  - Rendered content: Glance state (updateAppWidgetState) holding the
 *    serializable WidgetWeather; widgets read state synchronously — no network,
 *    no Room access on the UI path at render time.
 *  - Localization: reads the same language selection DataStore key the app
 *    uses, loads the matching pack (assets or Room), returns an engine scoped
 *    for widgets. Language changes trigger widget updates via
 *    requestImmediateSync.
 */
private val Context.widgetDataStore by preferencesDataStore(name = "pilas_widgets")

object WidgetStateStore {

    suspend fun widgetLocationId(context: Context, glanceId: GlanceId): Long? {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val key = stringPreferencesKey("widget_${appWidgetId}_location")
        return context.widgetDataStore.data.first()[key]?.toLongOrNull()
    }

    suspend fun setWidgetLocation(context: Context, glanceId: GlanceId, locationId: Long?) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val key = stringPreferencesKey("widget_${appWidgetId}_location")
        context.widgetDataStore.edit { prefs ->
            if (locationId == null) prefs.remove(key) else prefs[key] = locationId.toString()
        }
    }

    /**
     * Load cached weather for the widget's location and convert to the
     * render-ready model. Null fields are preserved; missing cache yields
     * WidgetData.empty().
     */
    suspend fun load(context: Context, glanceId: GlanceId): WidgetData.WidgetWeather =
        withContext(Dispatchers.IO) {
            val locationId = widgetLocationId(context, glanceId)
                ?: firstLocationFallback(context)
            val db = WidgetDb.get(context)
            val location = locationId?.let { db.locationDao().byId(it) }
            val cache = location?.let { db.weatherCacheDao().byLocation(it.id) }
            val bundle = cache?.let { WidgetCacheCodec.decode(it.bundleJson, location) }
            if (bundle != null) WidgetData.fromBundle(bundle)
            else WidgetData.empty(location?.name)
        }

    /** No per-widget preference: use the app's selected location, else first row. */
    private suspend fun firstLocationFallback(context: Context): Long? {
        val db = WidgetDb.get(context)
        return db.locationDao().observeAll().first().firstOrNull()?.id
            ?: db.locationDao().currentLocation()?.id
    }

    /**
     * Tracking-widget data: the first active monitor (nearest target date),
     * its latest snapshot, and whether a change notification happened in the
     * last 24 hours (from the notification log).
     */
    suspend fun loadTracking(context: Context, glanceId: GlanceId): com.josepilas.weather.widgets.tracking.TrackingWidgetState? {
        val db = WidgetDb.get(context)
        val monitors = db.forecastMonitorDao().activeMonitors()
        val monitor = monitors.minByOrNull { it.targetDate } ?: return null
        val latest = db.forecastSnapshotDao().latest(monitor.id)
        val changedRecently = latest?.let { snap ->
            val previous = db.forecastSnapshotDao().timeline(monitor.id)
                .lastOrNull { it.retrievedAtMillis < snap.retrievedAtMillis }
            previous != null && com.josepilas.weather.tracking.ChangeDetection.detectChanges(
                previous, snap,
                runCatching { com.josepilas.weather.tracking.Sensitivity.valueOf(monitor.sensitivity) }
                    .getOrElse { com.josepilas.weather.tracking.Sensitivity.NORMAL },
            ).isNotEmpty()
        } ?: false
        return com.josepilas.weather.widgets.tracking.TrackingWidgetState(monitor, latest, changedRecently)
    }

    /** Ask WorkManager to run one sync now (throttled by WorkManager itself). */
    fun requestImmediateSync(context: Context) {
        val request = androidx.work.OneTimeWorkRequestBuilder<com.josepilas.weather.widgets.shared.SyncWorker>()
            .build()
        androidx.work.WorkManager.getInstance(context)
            .enqueueUniqueWork("widget-sync-now", androidx.work.ExistingWorkPolicy.KEEP, request)
    }
}

/** Widget-scoped locale: the selected pack, loaded fresh (cheap: file parse). */
object WidgetLocales {
    suspend fun engine(context: Context): LocalizationEngine {
        val engine = LocalizationEngine()
        val selected = WidgetSettings.selectedLanguage(context)
        val packs = mutableListOf<LanguagePack>()
        for (code in listOf("en-US", "pt-BR", "es-ES")) {
            runCatching {
                context.assets.open("languages/$code.xml").bufferedReader().use {
                    LanguagePackParser.parse(it).pack
                }
            }.getOrNull()?.let { packs.add(it) }
        }
        // User packs from Room
        runCatching {
            val db = WidgetDb.get(context)
            db.languagePackDao().all().forEach { entity ->
                packs.add(WidgetPackCodec.fromEntity(entity))
            }
        }
        engine.register(packs)
        engine.select(selected)
        return engine
    }
}
