package com.josepilas.weather.feature.weather

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.UnitConverter
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.common.model.WeatherResult
import com.josepilas.weather.core.common.util.DateFormats
import com.josepilas.weather.core.designsystem.components.DetailRow
import com.josepilas.weather.core.designsystem.components.WeatherDataCard
import com.josepilas.weather.core.designsystem.icons.WeatherIcon
import com.josepilas.weather.core.localization.LocalizationRepository.Companion.apiLocale
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.locations.LocationsRepository
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.data.repositories.weather.WeatherRepository
import com.josepilas.weather.feature.locations.LocationPickerBar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * Main weather screen: current conditions overview — dense but scannable.
 */
@HiltViewModel
class WeatherViewModel @Inject constructor(
    private val weatherRepository: WeatherRepository,
    private val locationsRepository: LocationsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val selectedLocationId = settingsRepository.selectedLocationId

    private val _refresh = MutableStateFlow(0)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state = selectedLocationId
        .flatMapLatest { id ->
            if (id == null) flowOf(WeatherUiState.NoLocations) else _refresh.flatMapLatest { r ->
                weatherRepository.observeCached(
                    locationsRepository.byId(id) ?: com.josepilas.weather.core.common.model.WeatherLocation(
                        id = id, name = "", latitude = 0.0, longitude = 0.0, timezone = "UTC",
                    ),
                ).flatMapLatest { cached ->
                    flowOf(WeatherUiState.Loaded(cached, null))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeatherUiState.Loading)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val id = selectedLocationId.first() ?: return@launch
            val location = locationsRepository.byId(id) ?: return@launch
            when (val result = weatherRepository.getBundle(location, forceRefresh = false)) {
                is WeatherResult.Fresh -> _refresh.value++
                is WeatherResult.Cached -> _refresh.value++
                is WeatherResult.Error -> _refresh.value++ // cache observation shows what we have
            }
        }
    }

    fun forceRefresh() {
        viewModelScope.launch {
            val id = selectedLocationId.first() ?: return@launch
            val location = locationsRepository.byId(id) ?: return@launch
            weatherRepository.getBundle(location, forceRefresh = true)
            _refresh.value++
        }
    }

    suspend fun ensureDefaultLocation() {
        if (locationsRepository.observeAll().first().isNotEmpty()) return
        val seeded = WeatherSeedLocation()
        val id = locationsRepository.save(seeded)
        settingsRepository.setSelectedLocation(id)
    }

    private fun WeatherSeedLocation() = com.josepilas.weather.core.common.model.WeatherLocation(
        id = 0,
        name = LocationsRepository.DEFAULT_CITY_NAME,
        latitude = LocationsRepository.DEFAULT_CITY_LAT,
        longitude = LocationsRepository.DEFAULT_CITY_LON,
        timezone = LocationsRepository.DEFAULT_CITY_TZ,
        countryName = "Brazil",
    )
}

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data object NoLocations : WeatherUiState
    data class Loaded(
        val bundle: WeatherBundle?,
        val error: Throwable?,
    ) : WeatherUiState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    activity: ComponentActivity,
    navToLocations: () -> Unit = {},
    viewModel: WeatherViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val t = LocalStrings.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { viewModel.ensureDefaultLocation() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val name = (state as? WeatherUiState.Loaded)?.bundle?.location?.name ?: t.string("general", "app_name")
                    Text(name, style = MaterialTheme.typography.titleLarge)
                },
                actions = {
                    IconButton(onClick = navToLocations) {
                        Icon(Icons.Filled.Add, contentDescription = t.string("locations", "title"))
                    }
                    IconButton(onClick = { viewModel.forceRefresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = t.string("general", "refresh"))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when (val s = state) {
            WeatherUiState.Loading, WeatherUiState.NoLocations -> {
                Column(
                    Modifier.fillMaxSize().padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }
            }
            is WeatherUiState.Loaded -> {
                val bundle = s.bundle
                if (bundle == null) {
                    ErrorPane(padding, t.string("errors", "empty"))
                } else {
                    CurrentWeatherContent(bundle, padding)
                }
            }
        }
    }
}

@Composable
private fun ErrorPane(padding: androidx.compose.foundation.layout.PaddingValues, message: String) {
    Column(
        Modifier.fillMaxSize().padding(padding).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CurrentWeatherContent(bundle: WeatherBundle, padding: androidx.compose.foundation.layout.PaddingValues) {
    val t = LocalStrings.current
    val settingsVm: Unit = Unit
    val units by rememberUnitPreferences()

    val current = bundle.current
    val condition = current.weatherCode?.let { WeatherCondition.fromWmoCode(it) } ?: WeatherCondition.UNKNOWN
    val locale = apiLocale(t.localeTag())

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // -------- Hero: temperature + icon --------
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherIcon(
                condition = condition,
                isDay = current.isDay,
                contentDescriptionText = t.string("weather", "condition"),
                size = 72.dp,
            )
            Column {
                val tempText = current.temperatureC?.let {
                    UnitConverter.temperatureCelsiusTo(it, units.first).let { v -> oneDecimalOrInt(v, units.first) }
                } ?: t.string("general", "no_data")
                Text("$tempText°", style = MaterialTheme.typography.displayMedium)
                Text(t.string("weather", "condition_${condition.name.lowercase()}"), style = MaterialTheme.typography.titleMedium)
            }
        }

        // -------- Stale banner (offline transparency) --------
        val stale = Duration.between(bundle.fetchedAt, Instant.now())
        if (stale.toHours() >= 3) {
            Text(
                t.string("weather", "may_be_outdated"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // -------- Details card --------
        WeatherDataCard {
            val zone = bundle.location.zoneId
            current.apparentTemperatureC?.let {
                DetailRow(
                    t.string("weather", "feels_like"),
                    formatTemp(it, units.first, t),
                )
            }
            current.humidityPercent?.let { DetailRow(t.string("weather", "humidity"), "$it%") }
            current.windSpeedKmh?.let { kmh ->
                val beaufort = com.josepilas.weather.core.common.model.BeaufortScale.fromKmh(kmh)
                val conv = UnitConverter.windKmhTo(kmh, units.second)
                DetailRow(t.string("weather", "wind"), "${oneDecimalOrIntWind(conv)} ${unitShort(units.second, t)} · ${t.string("weather", beaufort.labelKey)}")
            }
            current.windGustKmh?.let { g ->
                DetailRow(t.string("weather", "wind_gusts"), "${oneDecimalOrIntWind(UnitConverter.windKmhTo(g, units.second))} ${unitShort(units.second, t)}")
            }
            current.pressureHpa?.let { p ->
                DetailRow(t.string("weather", "pressure"), "${oneDecimalOrIntWind(UnitConverter.pressureHpaTo(p, Units.Pressure.HECTOPASCAL))} ${t.string("units", "hpa")}")
            }
            current.precipitationMm?.let { mm ->
                DetailRow(t.string("weather", "precipitation"), "${oneDecimalOrIntWind(mm)} ${t.string("units", "mm")}")
            }
            current.uvIndex?.let { uv ->
                val band = com.josepilas.weather.core.common.model.UvIndexBands.bandFor(uv)
                DetailRow(t.string("weather", "uv_index"), "${oneDecimalOrIntWind(uv)} · ${t.string("weather", band.labelKey)}")
            }
            bundle.daily.firstOrNull()?.let { today ->
                today.maxTemperatureC?.let { DetailRow(t.string("weather", "daily_high"), formatTemp(it, units.first, t)) }
                today.minTemperatureC?.let { DetailRow(t.string("weather", "daily_low"), formatTemp(it, units.first, t)) }
                today.sunrise?.let { DetailRow(t.string("weather", "sunrise"), DateFormats.time(it, locale, zone)) }
                today.sunset?.let { DetailRow(t.string("weather", "sunset"), DateFormats.time(it, locale, zone)) }
            }
            DetailRow(
                t.string("weather", "last_update"),
                DateFormats.dateTime(bundle.fetchedAt, zone, locale),
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------- helpers -------------------------

@Composable
private fun rememberUnitPreferences(): androidx.compose.runtime.State<Pair<Units.Temperature, Units.WindSpeed>> {
    val vm: UnitSettingsViewModel = hiltViewModel()
    return vm.units.collectAsState()
}

@HiltViewModel
class UnitSettingsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val units = kotlinx.coroutines.flow.combine(
        settingsRepository.temperatureUnit,
        settingsRepository.windUnit,
    ) { temp, wind -> temp to wind }.stateIn(viewModelScope, SharingStarted.Eagerly, Units.Temperature.CELSIUS to Units.WindSpeed.KILOMETERS_PER_HOUR)
}

private fun formatTemp(celsius: Double, unit: Units.Temperature, t: com.josepilas.weather.core.localization.engine.LocalizationEngine): String {
    val v = UnitConverter.temperatureCelsiusTo(celsius, unit)
    return "${oneDecimalOrInt(v, unit)}${unitSymbol(unit, t)}"
}

private fun unitSymbol(unit: Units.Temperature, t: com.josepilas.weather.core.localization.engine.LocalizationEngine): String = when (unit) {
    Units.Temperature.CELSIUS -> t.string("units", "celsius")
    Units.Temperature.FAHRENHEIT -> t.string("units", "fahrenheit")
    Units.Temperature.KELVIN -> t.string("units", "kelvin")
}

private fun unitShort(wind: Units.WindSpeed, t: com.josepilas.weather.core.localization.engine.LocalizationEngine): String = when (wind) {
    Units.WindSpeed.KILOMETERS_PER_HOUR -> t.string("units", "kmh")
    Units.WindSpeed.METERS_PER_SECOND -> t.string("units", "ms")
    Units.WindSpeed.MILES_PER_HOUR -> t.string("units", "mph")
    Units.WindSpeed.KNOTS -> t.string("units", "knots")
}

/** Round to whole degrees; keep one decimal for K/hPa-style non-temperature values. */
internal fun oneDecimalOrInt(v: Double, unit: Units.Temperature): String =
    if (unit == Units.Temperature.KELVIN) String.format(java.util.Locale.US, "%.1f", v)
    else String.format(java.util.Locale.US, "%d", kotlin.math.roundToInt(v))

internal fun oneDecimalOrIntWind(v: Double): String =
    if (v >= 10.0) String.format(java.util.Locale.US, "%d", kotlin.math.roundToInt(v))
    else String.format(java.util.Locale.US, "%.1f", v)
