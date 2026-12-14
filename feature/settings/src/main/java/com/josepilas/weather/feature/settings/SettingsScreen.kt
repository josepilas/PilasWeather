package com.josepilas.weather.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.data.repositories.settings.SettingsRepository.ThemeMode
import com.josepilas.weather.core.localization.ui.LocalStrings
import kotlinx.coroutines.launch

/**
 * Settings screen: appearance, language packs, units, notifications, about.
 */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val t = LocalStrings.current
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val theme by viewModel.themeMode.collectAsState()
    val dynamic by viewModel.dynamicColor.collectAsState()
    val language by viewModel.languageCode.collectAsState()
    val languages by viewModel.availableLanguages.collectAsState()
    val installed by viewModel.installedPacks.collectAsState()

    val tempUnit by viewModel.temperatureUnit.collectAsState()
    val windUnit by viewModel.windUnit.collectAsState()
    val pressureUnit by viewModel.pressureUnit.collectAsState()
    val precipUnit by viewModel.precipitationUnit.collectAsState()

    val daily by viewModel.dailySummary.collectAsState()
    val precip by viewModel.precipitationAlerts.collectAsState()
    val tempAlerts by viewModel.temperatureAlerts.collectAsState()
    val windAlerts by viewModel.windAlerts.collectAsState()
    val trackingAlerts by viewModel.trackingAlerts.collectAsState()
    val tempThreshold by viewModel.temperatureThreshold.collectAsState()
    val precipThreshold by viewModel.precipitationThreshold.collectAsState()
    val windThreshold by viewModel.windThreshold.collectAsState()
    val refreshMinutes by viewModel.refreshMinutes.collectAsState()

    val importMessage by viewModel.importMessage.collectAsState()

    // SAF import launcher: pick a .xml language pack from any provider.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            viewModel.importPack(uri, context.contentResolver)
        }
    }

    // SAF export launcher: choose where to write the current pack.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/xml"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val xml = viewModel.exportPack(language) ?: return@launch
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(xml) }
            }
        }
    }

    LaunchedEffect(importMessage) {
        importMessage?.let { msg ->
            when {
                msg.startsWith("OK:") -> {
                    val parts = msg.removePrefix("OK:").split("|")
                    val warningCount = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    if (warningCount > 0) {
                        snackbar.showSnackbar(t.string("settings", "import_warnings", warningCount))
                    } else {
                        snackbar.showSnackbar(t.string("settings", "import_success", parts[0]))
                    }
                }
                else -> snackbar.showSnackbar(t.string("settings", "import_failed", msg.removePrefix("ERR:")))
            }
            viewModel.importMessage.value = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(t.string("settings", "title"), style = MaterialTheme.typography.headlineSmall)

        // ---------------- Appearance ----------------
        SectionHeader(t.string("settings", "appearance"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to t.string("settings", "theme_system"),
                ThemeMode.LIGHT to t.string("settings", "theme_light"),
                ThemeMode.DARK to t.string("settings", "theme_dark"),
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = theme == mode,
                    onClick = { viewModel.setThemeMode(mode) },
                    label = { Text(label) },
                )
            }
        }
        ListItem(
            headlineContent = { Text(t.string("settings", "dynamic_color")) },
            supportingContent = { Text(t.string("settings", "dynamic_color_desc")) },
            trailingContent = {
                Switch(checked = dynamic, onCheckedChange = { viewModel.setDynamicColor(it) })
            },
        )

        HorizontalDivider()

        // ---------------- Language ----------------
        SectionHeader(t.string("settings", "language"))
        languages.forEach { (code, nativeName) ->
            ListItem(
                headlineContent = { Text(nativeName) },
                supportingContent = { Text(code) },
                trailingContent = {
                    if (code == language) {
                        Text("✓", color = MaterialTheme.colorScheme.primary)
                    } else {
                        TextButton(onClick = { viewModel.setLanguage(code) }) {
                            Text(t.string("general", "ok"))
                        }
                    }
                },
                leadingContent = {
                    val isBuiltin = code in com.josepilas.weather.core.localization.LocalizationRepository.BUILTIN_CODES
                    Text(
                        if (isBuiltin) t.string("settings", "builtin") else t.string("settings", "installed"),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { importLauncher.launch(arrayOf("application/xml", "text/xml", "text/*")) }) {
                Text(t.string("settings", "import_language"))
            }
            TextButton(onClick = { exportLauncher.launch("$language.xml") }) {
                Text(t.string("settings", "export_language"))
            }
        }
        // Uninstall only user-installed packs.
        installed.filter { it.code !in com.josepilas.weather.core.localization.LocalizationRepository.BUILTIN_CODES }
            .forEach { pack: LanguagePackEntity ->
                ListItem(
                    headlineContent = { Text(pack.nativeName) },
                    supportingContent = { Text(pack.code) },
                    trailingContent = {
                        TextButton(onClick = { viewModel.uninstallPack(pack.code) }) {
                            Text(t.string("settings", "uninstall_language"))
                        }
                    },
                )
            }

        HorizontalDivider()

        // ---------------- Units ----------------
        SectionHeader(t.string("settings", "units"))
        UnitChips(
            label = t.string("settings", "unit_temperature"),
            options = listOf(
                Units.Temperature.CELSIUS to t.string("settings", "unit_celsius"),
                Units.Temperature.FAHRENHEIT to t.string("settings", "unit_fahrenheit"),
                Units.Temperature.KELVIN to t.string("settings", "unit_kelvin"),
            ),
            selected = tempUnit,
            onSelect = { viewModel.setTemperatureUnit(it) },
        )
        UnitChips(
            label = t.string("settings", "unit_wind"),
            options = listOf(
                Units.WindSpeed.KILOMETERS_PER_HOUR to t.string("settings", "unit_kmh"),
                Units.WindSpeed.METERS_PER_SECOND to t.string("settings", "unit_ms"),
                Units.WindSpeed.MILES_PER_HOUR to t.string("settings", "unit_mph"),
                Units.WindSpeed.KNOTS to t.string("settings", "unit_knots"),
            ),
            selected = windUnit,
            onSelect = { viewModel.setWindUnit(it) },
        )
        UnitChips(
            label = t.string("settings", "unit_pressure"),
            options = listOf(
                Units.Pressure.HECTOPASCAL to t.string("settings", "unit_hpa"),
                Units.Pressure.MILLIMETERS_MERCURY to t.string("settings", "unit_mmhg"),
                Units.Pressure.INCHES_MERCURY to t.string("settings", "unit_inhg"),
            ),
            selected = pressureUnit,
            onSelect = { viewModel.setPressureUnit(it) },
        )
        UnitChips(
            label = t.string("settings", "unit_precipitation"),
            options = listOf(
                Units.Precipitation.MILLIMETERS to t.string("settings", "unit_mm"),
                Units.Precipitation.INCHES to t.string("settings", "unit_inches"),
            ),
            selected = precipUnit,
            onSelect = { viewModel.setPrecipitationUnit(it) },
        )

        HorizontalDivider()

        // ---------------- Notifications ----------------
        SectionHeader(t.string("settings", "notifications_header"))
        ToggleRow(t.string("settings", "notif_daily_summary"), t.string("settings", "notif_daily_summary_desc"), daily) {
            viewModel.setDailySummary(it)
        }
        ToggleRow(t.string("settings", "notif_precipitation"), t.string("settings", "notif_precipitation_desc"), precip) {
            viewModel.setPrecipitationAlerts(it)
        }
        ToggleRow(t.string("settings", "notif_temperature"), t.string("settings", "notif_temperature_desc"), tempAlerts) {
            viewModel.setTemperatureAlerts(it)
        }
        ToggleRow(t.string("settings", "notif_wind"), t.string("settings", "notif_wind_desc"), windAlerts) {
            viewModel.setWindAlerts(it)
        }
        ToggleRow(t.string("settings", "notif_tracking"), t.string("settings", "notif_tracking_desc"), trackingAlerts) {
            viewModel.setTrackingAlerts(it)
        }

        // Thresholds
        SectionHeader(t.string("settings", "notif_thresholds"))
        SliderRow(
            label = "${t.string("settings", "threshold_temp_desc")} (±${tempThreshold}°C)",
            value = tempThreshold.toFloat(),
            range = 1f..10f,
            steps = 8,
        ) { viewModel.setTemperatureThreshold(it.toInt()) }
        SliderRow(
            label = "${t.string("settings", "threshold_precip_desc")} ($precipThreshold%)",
            value = precipThreshold.toFloat(),
            range = 10f..90f,
            steps = 7,
        ) { viewModel.setPrecipitationThreshold(it.toInt()) }
        SliderRow(
            label = "${t.string("settings", "threshold_wind_desc")} ($windThreshold km/h)",
            value = windThreshold.toFloat(),
            range = 30f..120f,
            steps = 8,
        ) { viewModel.setWindThreshold(it.toInt()) }

        SectionHeader(t.string("settings", "refresh_interval"))
        SliderRow(
            label = "${t.string("settings", "refresh_interval_desc")} (${refreshMinutes / 60}h)",
            value = (refreshMinutes / 60).toFloat(),
            range = 1f..12f,
            steps = 10,
        ) { viewModel.setRefreshMinutes((it.toInt() * 60)) }

        HorizontalDivider()

        // ---------------- About ----------------
        SectionHeader(t.string("settings", "about"))
        ListItem(
            headlineContent = { Text(t.string("general", "app_name")) },
            supportingContent = {
                Column {
                    Text(t.string("settings", "about_app"))
                    Text(t.string("settings", "about_data"))
                    Text(t.string("settings", "about_version", "0.1.0"))
                }
            },
        )
        Text(
            t.string("alerts", "official_disclaimer"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(label: String) {
    Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}

@Composable
private fun <T> UnitChips(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, name) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(name) })
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local) },
            valueRange = range,
            steps = steps,
        )
    }
}
