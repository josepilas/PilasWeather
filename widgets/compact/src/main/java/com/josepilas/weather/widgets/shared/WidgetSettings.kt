package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * Read-only view of the app's settings DataStore for widgets.
 * Same file ("pilas_settings"), same keys — a widget never has its own truth.
 */
private val Context.widgetSettingsStore by preferencesDataStore(name = "pilas_settings")

object WidgetSettings {
    suspend fun selectedLanguage(context: Context): String {
        val key = stringPreferencesKey("language_code")
        return context.widgetSettingsStore.data.first()[key] ?: "en-US"
    }
}
