package com.josepilas.weather.feature.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.common.util.DateFormats
import com.josepilas.weather.core.database.dao.ForecastMonitorDao
import com.josepilas.weather.core.database.dao.ForecastSnapshotDao
import com.josepilas.weather.core.database.entity.ForecastMonitorEntity
import com.josepilas.weather.core.database.entity.ForecastSnapshotEntity
import com.josepilas.weather.core.localization.LocalizationRepository.Companion.apiLocale
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.providers.ProviderRegistry
import com.josepilas.weather.data.repositories.locations.LocationsRepository
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.data.repositories.weather.WeatherRepository
import com.josepilas.weather.tracking.ChangeDetection
import com.josepilas.weather.tracking.ForecastTrackingEngine
import com.josepilas.weather.tracking.Sensitivity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Forecast Tracking — Pilas Weather's differentiating feature.
 * Monitor a future date per location; every check stores a forecast snapshot;
 * significant changes notify the user. This screen manages monitors and shows
 * each monitor's timeline.
 */
@HiltViewModel
class TrackingViewModel @Inject constructor(
    private val monitorDao: ForecastMonitorDao,
    private val snapshotDao: ForecastSnapshotDao,
    private val locationsRepository: LocationsRepository,
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val providerRegistry: ProviderRegistry,
    private val trackingEngine: ForecastTrackingEngine,
) : ViewModel() {

    val monitors: StateFlow<List<ForecastMonitorEntity>> = monitorDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Snapshots for the monitor the user tapped (timeline view). */
    val openMonitorId = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
    val openTimeline = kotlinx.coroutines.flow.MutableStateFlow<List<ForecastSnapshotEntity>>(emptyList())

    val horizonDays: Int = providerRegistry.defaultProvider.maxForecastDays

    fun startMonitoring(dateISO: String, sensitivity: Sensitivity) {
        viewModelScope.launch {
            val locationId = settingsRepository.selectedLocationId.first() ?: return@launch
            val location = locationsRepository.byId(locationId) ?: return@launch
            // Guard: never monitor dates outside the provider horizon.
            val target = LocalDate.parse(dateISO)
            val today = LocalDate.now(location.zoneId)
            if (target.isBefore(today) || target.isAfter(today.plusDays(horizonDays.toLong()))) {
                return@launch
            }
            val monitorId = monitorDao.insert(
                ForecastMonitorEntity(
                    locationId = location.id,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = location.timezone,
                    targetDate = dateISO,
                    sensitivity = sensitivity.name,
                ),
            )
            // Store the FIRST snapshot immediately so the baseline exists.
            checkMonitor(monitorId)
        }
    }

    /** Run one check cycle for a monitor (also used by the WorkManager job). */
    suspend fun checkMonitor(monitorId: Long) {
        val monitor = monitorDao.byId(monitorId) ?: return
        if (monitor.paused) return

        val location = locationsRepository.byId(monitor.locationId) ?: return
        val result = weatherRepository.getBundle(
            location.copy(id = monitor.locationId, latitude = monitor.latitude, longitude = monitor.longitude),
            forceRefresh = false,
        )
        val bundle = when (result) {
            is com.josepilas.weather.core.common.model.WeatherResult.Fresh -> result.bundle
            is com.josepilas.weather.core.common.model.WeatherResult.Cached -> result.bundle
            is com.josepilas.weather.core.common.model.WeatherResult.Error -> null
        } ?: return

        val targetDate = LocalDate.parse(monitor.targetDate)
        val today = bundle.daily.firstOrNull()?.date
        val target = bundle.daily.firstOrNull { it.date == targetDate }
        if (target == null) {
            // Date left the horizon — keep monitor, surface in UI (handled below).
            return
        }

        val newSnapshot = ForecastSnapshotEntity(
            monitorId = monitor.id,
            locationId = monitor.locationId,
            targetDate = monitor.targetDate,
            retrievedAtMillis = System.currentTimeMillis(),
            providerId = bundle.providerId,
            maxTempC = target.maxTemperatureC,
            minTempC = target.minTemperatureC,
            precipitationProbabilityPct = target.precipitationProbabilityPercent,
            precipitationMm = target.precipitationSumMm,
            weatherCode = target.weatherCode,
            windMaxKmh = target.windMaxKmh,
            windGustKmh = target.windGustMaxKmh,
        )
        val previous = snapshotDao.latest(monitor.id)
        snapshotDao.insert(newSnapshot)
        snapshotDao.trimTo(monitor.id, keep = 14)

        if (previous != null) {
            val changes = trackingEngine.detectChanges(previous, newSnapshot, sensitivityOf(monitor))
            if (changes.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val cooldownOk = monitor.lastNotifiedAtMillis?.let { now - it > COOLDOWN_MS } ?: true
                if (cooldownOk) {
                    trackingEngine.postChangeNotification(monitor, previous, newSnapshot, changes)
                    monitorDao.markNotified(monitor.id, now)
                }
            }
        }
    }

    private fun sensitivityOf(monitor: ForecastMonitorEntity): Sensitivity =
        runCatching { Sensitivity.valueOf(monitor.sensitivity) }.getOrElse { Sensitivity.NORMAL }

    fun pause(id: Long) = viewModelScope.launch { monitorDao.setPaused(id, true) }
    fun resume(id: Long) = viewModelScope.launch {
        monitorDao.setPaused(id, false)
        checkMonitor(id)
    }

    fun stop(id: Long) = viewModelScope.launch {
        snapshotDao.deleteForMonitor(id)
        monitorDao.delete(id)
    }

    fun openTimeline(monitorId: Long) {
        openMonitorId.value = monitorId
        viewModelScope.launch {
            snapshotDao.observeTimeline(monitorId).collect { openTimeline.value = it }
        }
    }

    fun closeTimeline() {
        openMonitorId.value = null
        openTimeline.value = emptyList()
    }

    companion object {
        /** Minimum time between notifications for the SAME monitor. */
        const val COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours
    }
}

@Composable
fun TrackingScreen(viewModel: TrackingViewModel = hiltViewModel()) {
    val t = LocalStrings.current
    val monitors by viewModel.monitors.collectAsState()
    val openId by viewModel.openMonitorId.collectAsState()
    val timeline by viewModel.openTimeline.collectAsState()
    val locale = apiLocale(t.localeTag())

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t.string("tracking", "title"), style = MaterialTheme.typography.headlineSmall)
        Text(t.string("tracking", "subtitle"), style = MaterialTheme.typography.bodyMedium)

        // ---------------- New monitor ----------------
        var pickedDate by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
        var sensitivity by remember { mutableStateOf(Sensitivity.NORMAL) }
        NewMonitorCard(
            pickedDate = pickedDate,
            onDateText = { pickedDate = it },
            sensitivity = sensitivity,
            onSensitivity = { sensitivity = it },
            horizonDays = viewModel.horizonDays,
            onStart = { viewModel.startMonitoring(pickedDate, sensitivity) },
        )

        // ---------------- Monitor list ----------------
        if (monitors.isEmpty()) {
            Text(t.string("tracking", "empty_state"), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(monitors, key = { it.id }) { monitor ->
                    MonitorRow(
                        monitor = monitor,
                        onOpen = { viewModel.openTimeline(monitor.id) },
                        onPause = { viewModel.pause(monitor.id) },
                        onResume = { viewModel.resume(monitor.id) },
                        onStop = { viewModel.stop(monitor.id) },
                    )
                }
            }
        }

        // ---------------- Timeline (open monitor) ----------------
        if (openId != null) {
            val monitor = monitors.firstOrNull { it.id == openId }
            if (monitor != null) {
                val zone = ZoneId.of(monitor.timezone)
                Text(
                    t.string("timeline", "subtitle", monitor.targetDate),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    t.string("timeline", "historical_note"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timeline.reversed(), key = { it.id }) { snapshot ->
                        TimelineEntry(snapshot, zone, locale)
                    }
                }
                TextButton(onClick = { viewModel.closeTimeline() }) {
                    Text(t.string("general", "close"))
                }
            }
        }
    }
}

@Composable
private fun NewMonitorCard(
    pickedDate: String,
    onDateText: (String) -> Unit,
    sensitivity: Sensitivity,
    onSensitivity: (Sensitivity) -> Unit,
    horizonDays: Int,
    onStart: () -> Unit,
) {
    val t = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t.string("tracking", "monitor_date"), style = MaterialTheme.typography.titleMedium)
        // Text-based ISO date entry: keeps the component dependency-free; a
        // Material date picker dialog can wrap this later.
        androidx.compose.material3.OutlinedTextField(
            value = pickedDate,
            onValueChange = onDateText,
            label = { Text(t.string("tracking", "choose_date") + " (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sensitivity.values().forEach { s ->
                FilterChip(
                    selected = sensitivity == s,
                    onClick = { onSensitivity(s) },
                    label = {
                        Text(
                            t.string(
                                "tracking",
                                when (s) {
                                    Sensitivity.LOW -> "sensitivity_low"
                                    Sensitivity.NORMAL -> "sensitivity_normal"
                                    Sensitivity.HIGH -> "sensitivity_high"
                                    Sensitivity.CUSTOM -> "sensitivity_custom"
                                },
                            ),
                        )
                    },
                )
            }
        }
        TextButton(onClick = onStart) { Text(t.string("tracking", "start_monitoring")) }
    }
}

@Composable
private fun MonitorRow(
    monitor: ForecastMonitorEntity,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val t = LocalStrings.current
    ListItem(
        headlineContent = { Text(monitor.targetDate) },
        supportingContent = {
            Text(
                if (monitor.paused) t.string("tracking", "monitoring_paused")
                else t.string("tracking", "monitoring_active"),
            )
        },
        leadingContent = {
            Text(
                "📅",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        trailingContent = {
            Row {
                if (monitor.paused) {
                    IconButton(onClick = onResume) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = t.string("tracking", "resume"))
                    }
                } else {
                    IconButton(onClick = onPause) {
                        Icon(Icons.Filled.Pause, contentDescription = t.string("tracking", "pause"))
                    }
                }
                IconButton(onClick = onStop) {
                    Icon(Icons.Filled.Delete, contentDescription = t.string("tracking", "stop"))
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable(onClick = onOpen),
    )
}

@Composable
private fun TimelineEntry(snapshot: ForecastSnapshotEntity, zone: ZoneId, locale: java.util.Locale) {
    val t = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            t.string(
                "timeline", "retrieved",
                DateFormats.dateTime(Instant.ofEpochMilli(snapshot.retrievedAtMillis), zone, locale),
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val condition = snapshot.weatherCode?.let { WeatherCondition.fromWmoCode(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "↑${snapshot.maxTempC?.toInt() ?: "–"}° ↓${snapshot.minTempC?.toInt() ?: "–"}°",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                condition?.let { t.string("weather", "condition_${it.name.lowercase()}") } ?: "–",
                style = MaterialTheme.typography.bodyMedium,
            )
            snapshot.precipitationProbabilityPct?.let {
                Text("$it%", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
