package com.josepilas.weather.widgets.minimalist

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.flow.first

/**
 * Per-widget minimalist appearance, keyed by appWidgetId in a dedicated
 * DataStore file. Written by the widget configuration activity.
 */
private val Context.minimalistStyleStore by preferencesDataStore(name = "pilas_widget_minimalist")

object WidgetStyleStore {

    suspend fun load(context: Context, glanceId: GlanceId): MinimalistStyle {
        val id = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val prefs = context.minimalistStyleStore.data.first()
        return MinimalistStyle(
            showLocation = prefs[booleanPreferencesKey("widget_${id}_show_location")] ?: true,
            backgroundAlpha = prefs[floatPreferencesKey("widget_${id}_bg_alpha")] ?: 0.35f,
        )
    }

    suspend fun save(context: Context, glanceId: GlanceId, style: MinimalistStyle) {
        val id = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        context.minimalistStyleStore.edit { prefs ->
            prefs[booleanPreferencesKey("widget_${id}_show_location")] = style.showLocation
            prefs[floatPreferencesKey("widget_${id}_bg_alpha")] = style.backgroundAlpha
        }
    }
}
