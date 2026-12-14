package com.josepilas.weather.widgets.shared

import android.content.Context
import com.josepilas.weather.core.database.PilasDatabase
import com.josepilas.weather.core.common.model.WeatherLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Widget cache refresh: goes through the same cache-first repository rules
 * as the app (freshness window, per-location mutex, fallback to cache offline).
 * Implemented directly against Room + the provider through a compile-time-
 * decoupled call to avoid a circular Gradle dependency (widgets -> data).
 */
object WidgetSync {

    /**
     * Refresh caches for every location any widget may display:
     * all favorites (covers per-widget location picks + fallbacks).
     */
    suspend fun refreshAll(context: Context) = withContext(Dispatchers.IO) {
        val db = WidgetDb.get(context)
        val locations = db.locationDao().observeAll().first()
        locations.forEach { entity ->
            runCatching { WidgetRefresher.refreshOne(context, entity) }
        }
        Unit
    }
}

/**
 * Widget re-render bridge: every widget lives in its own Gradle module, so the
 * app (which depends on all of them) registers the implementation at startup.
 */
object WidgetUpdater {
    interface Updater {
        suspend fun updateAll(context: Context)
    }

    @Volatile
    var impl: Updater? = null

    suspend fun updateAll(context: Context) {
        impl?.updateAll(context)
    }
}

/** Bridge into data:repositories without a Gradle edge (reflection-free via a
 *  top-level function object the app module registers at startup). */
object WidgetRefresher {
    interface Refresher {
        suspend fun refreshOne(context: Context, location: com.josepilas.weather.core.database.entity.LocationEntity)
    }

    @Volatile
    var impl: Refresher? = null

    suspend fun refreshOne(context: Context, entity: com.josepilas.weather.core.database.entity.LocationEntity) {
        val refresher = impl
        if (refresher != null) {
            refresher.refreshOne(context, entity)
        } else {
            // Fallback: no refresher registered yet (process start race) — skip;
            // the periodic worker will catch up on the next run.
        }
    }
}

/** Registered by the app module's Hilt graph at process start. */
class RepositoryRefresher(
    private val weatherRepository: com.josepilas.weather.data.repositories.weather.WeatherRepository,
) : WidgetRefresher.Refresher {
    override suspend fun refreshOne(
        context: Context,
        location: com.josepilas.weather.core.database.entity.LocationEntity,
    ) {
        weatherRepository.getBundle(
            WeatherLocation(
                id = location.id,
                name = location.name,
                latitude = location.latitude,
                longitude = location.longitude,
                timezone = location.timezone,
            ),
            forceRefresh = false,
        )
    }
}
