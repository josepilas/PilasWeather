package com.josepilas.weather.feature.forecast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.UnitConverter
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.util.DateFormats
import com.josepilas.weather.core.designsystem.components.WeatherDataCard
import com.josepilas.weather.core.localization.LocalizationRepository.Companion.apiLocale
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.data.repositories.weather.WeatherRepository
import com.josepilas.weather.feature.weather.oneDecimalOrInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Forecast screen: hourly strip (24h) + daily list (7d) + Vico charts for
 * temperature / precipitation / wind / humidity.
 */
@HiltViewModel
class ForecastViewModel @Inject constructor(
    weatherRepository: WeatherRepository,
    settingsRepository: SettingsRepository,
    locationsRepository: com.josepilas.weather.data.repositories.locations.LocationsRepository,
) : ViewModel() {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val bundle: StateFlow<WeatherBundle?> = settingsRepository.selectedLocationId
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else weatherRepository.observeCached(
                locationsRepository.byId(id) ?: com.josepilas.weather.core.common.model.WeatherLocation(
                    id = id, name = "", latitude = 0.0, longitude = 0.0, timezone = "UTC",
                ),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val units: StateFlow<Pair<Units.Temperature, Units.WindSpeed>> = combine(
        settingsRepository.temperatureUnit,
        settingsRepository.windUnit,
    ) { t, w -> t to w }.stateIn(
        viewModelScope, SharingStarted.Eagerly,
        Units.Temperature.CELSIUS to Units.WindSpeed.KILOMETERS_PER_HOUR,
    )
}

@Composable
fun ForecastScreen(viewModel: ForecastViewModel = hiltViewModel()) {
    val bundle by viewModel.bundle.collectAsState()
    val units by viewModel.units.collectAsState()
    val t = LocalStrings.current

    var chartTab by remember { mutableIntStateOf(0) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(t.string("forecast", "hourly_forecast"), style = MaterialTheme.typography.titleLarge)

        val b = bundle
        if (b == null) {
            Text(t.string("general", "loading"), style = MaterialTheme.typography.bodyLarge)
            return@Column
        }

        // -------- Next-24h strip --------
        val next24 = b.hourly
            .filter { it.time.isAfter(java.time.LocalDateTime.now(b.location.zoneId).minusHours(1)) }
            .take(24)
        if (next24.isEmpty()) {
            Text(t.string("forecast", "hourly_unavailable"), style = MaterialTheme.typography.bodyMedium)
        } else {
            HourlyStrip(next24, units.first)
        }

        // -------- Daily list (up to 7) --------
        Text(t.string("forecast", "daily_forecast"), style = MaterialTheme.typography.titleLarge)
        val locale = apiLocale(t.localeTag())
        b.daily.take(7).forEach { day ->
            WeatherDataCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            if (day.date == java.time.LocalDate.now(b.location.zoneId)) t.string("forecast", "today")
                            else DateFormats.weekday(day.date, locale),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            t.string("weather", "condition_${(day.weatherCode?.let { com.josepilas.weather.core.common.model.WeatherCondition.fromWmoCode(it) } ?: com.josepilas.weather.core.common.model.WeatherCondition.UNKNOWN).name.lowercase()}"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "↑ ${day.maxTemperatureC?.let { convertTempDisplay(it, units.first) } ?: "–"}°",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "↓ ${day.minTemperatureC?.let { convertTempDisplay(it, units.first) } ?: "–"}°",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                day.precipitationProbabilityPercent?.let {
                    Text(
                        "${t.string("forecast", "precipitation_probability")}: $it%",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // -------- Charts (Vico) --------
        Text(t.string("forecast", "temperature_chart"), style = MaterialTheme.typography.titleLarge)
        TabRow(selectedTabIndex = chartTab) {
            listOf(
                t.string("forecast", "temperature_chart"),
                t.string("forecast", "precipitation_chart"),
                t.string("forecast", "wind_chart"),
                t.string("forecast", "humidity_chart"),
            ).forEachIndexed { i, label ->
                Tab(selected = chartTab == i, onClick = { chartTab = i }, text = { Text(label, maxLines = 1) })
            }
        }
        when (chartTab) {
            0 -> TemperatureChart(next24, units.first)
            1 -> PrecipitationChart(next24)
            2 -> WindChart(next24, units.second, t)
            3 -> HumidityChart(next24)
        }
    }
}

@Composable
private fun HourlyStrip(hours: List<HourlyForecast>, tempUnit: Units.Temperature) {
    val t = LocalStrings.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(hours) { hour ->
            Column(
                Modifier.width(64.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                Text(
                    DateFormats.hourShort(hour.time, apiLocale(t.localeTag())),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    "${hour.temperatureC?.let { convertTempDisplay(it, tempUnit) } ?: "–"}°",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "${hour.precipitationProbabilityPercent ?: 0}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Convert canonical Celsius to the user's display unit, rounded for strip display. */
internal fun convertTempDisplay(celsius: Double, unit: Units.Temperature): String =
    String.format(java.util.Locale.US, "%d", UnitConverter.temperatureCelsiusTo(celsius, unit).roundToInt())

/** Vico line chart wrapper — created in Phase 2; simple, readable, interactive. */
@Composable
internal fun TemperatureChart(hours: List<HourlyForecast>, unit: Units.Temperature) {
    VicoCharts.temperatureChart(hours, unit)
}

@Composable
internal fun PrecipitationChart(hours: List<HourlyForecast>) {
    VicoCharts.precipitationChart(hours)
}

@Composable
internal fun WindChart(hours: List<HourlyForecast>, unit: Units.WindSpeed, t: com.josepilas.weather.core.localization.engine.LocalizationEngine) {
    VicoCharts.windChart(hours, unit, t)
}

@Composable
internal fun HumidityChart(hours: List<HourlyForecast>) {
    VicoCharts.humidityChart(hours)
}
