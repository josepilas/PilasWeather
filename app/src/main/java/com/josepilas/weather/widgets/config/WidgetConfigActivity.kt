package com.josepilas.weather.widgets.config

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.josepilas.weather.core.database.entity.LocationEntity
import com.josepilas.weather.widgets.compact.CompactWidgetReceiver
import com.josepilas.weather.widgets.detailed.DetailedWidgetReceiver
import com.josepilas.weather.widgets.horizontal.HorizontalWidgetReceiver
import com.josepilas.weather.widgets.minimalist.MinimalistStyle
import com.josepilas.weather.widgets.minimalist.MinimalistWidgetReceiver
import com.josepilas.weather.widgets.minimalist.WidgetStyleStore
import com.josepilas.weather.widgets.tracking.TrackingWidgetReceiver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Widget configuration activity (APPWIDGET_CONFIGURE): lets the user pick the
 * widget's location and, for the minimalist widget, appearance options.
 * Registered in the manifest for all five receivers.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            MaterialTheme {
                Surface {
                    WidgetConfigContent(appWidgetId, onDone = { finish() })
                }
            }
        }
    }

    @Composable
    private fun WidgetConfigContent(appWidgetId: Int, onDone: () -> Unit) {
        val scope = rememberCoroutineScope()
        val db = remember { com.josepilas.weather.widgets.shared.WidgetDb.get(this) }
        var locations by remember { mutableStateOf<List<LocationEntity>>(emptyList()) }
        var selected by remember { mutableStateOf<Long?>(null) }
        var showLocation by remember { mutableStateOf(true) }
        var bgAlpha by remember { mutableFloatStateOf(0.35f) }
        val isMinimalist = remember { isMinimalistWidget(appWidgetId) }

        // Load saved locations + existing preference.
        androidx.compose.runtime.LaunchedEffect(Unit) {
            locations = kotlinx.coroutines.flow.first(db.locationDao().observeAll())
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity)
                .getGlanceIdBy(appWidgetId)
            selected = com.josepilas.weather.widgets.shared.WidgetStateStore
                .widgetLocationId(this@WidgetConfigActivity, glanceId)
            if (isMinimalist) {
                val style = WidgetStyleStore.load(this@WidgetConfigActivity, glanceId)
                showLocation = style.showLocation
                bgAlpha = style.backgroundAlpha
            }
        }

        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Widget configuration", style = MaterialTheme.typography.titleLarge)

            Text("Location", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(locations, key = { it.id }) { loc ->
                    ListItem(
                        headlineContent = { Text(loc.name) },
                        supportingContent = { Text("%.2f, %.2f".format(loc.latitude, loc.longitude)) },
                        leadingContent = {
                            if (loc.id == selected) Text("✓") else null
                        },
                        modifier = Modifier.clickable { selected = loc.id },
                    )
                }
            }

            if (isMinimalist) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Row {
                    Text("Show location")
                    Switch(checked = showLocation, onCheckedChange = { showLocation = it })
                }
                Text("Background: ${"%.0f".format(bgAlpha * 100)}%")
                Slider(
                    value = bgAlpha,
                    onValueChange = { bgAlpha = it },
                    valueRange = 0f..1f,
                )
            }

            TextButton(onClick = {
                scope.launch {
                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity)
                        .getGlanceIdBy(appWidgetId)
                    com.josepilas.weather.widgets.shared.WidgetStateStore
                        .setWidgetLocation(this@WidgetConfigActivity, glanceId, selected)
                    if (isMinimalist) {
                        WidgetStyleStore.save(
                            this@WidgetConfigActivity, glanceId,
                            MinimalistStyle(showLocation, bgAlpha),
                        )
                    }
                    // Trigger an immediate render with the new config.
                    com.josepilas.weather.widgets.shared.WidgetStateStore
                        .requestImmediateSync(this@WidgetConfigActivity)
                    onDone()
                }
            }) { Text("Done") }
        }
    }

    /** Which receiver class owns this appWidgetId — minimalist gets extra options. */
    private fun isMinimalistWidget(appWidgetId: Int): Boolean {
        val manager = AppWidgetManager.getInstance(this)
        val info = manager.getAppWidgetInfo(appWidgetId) ?: return false
        return ComponentName(this, MinimalistWidgetReceiver::class.java) == info.provider
    }
}
