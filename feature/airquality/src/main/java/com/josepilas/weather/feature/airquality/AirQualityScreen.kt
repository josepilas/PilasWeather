package com.josepilas.weather.feature.airquality

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.common.model.WeatherCondition
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.data.repositories.weather.WeatherRepository
import com.josepilas.weather.data.repositories.locations.LocationsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Air quality panel: PM2.5 / PM10 / US AQI / European AQI from the cached
 * bundle. Explicitly "not available" when the provider had no data — never
 * invented numbers.
 */
@HiltViewModel
class AirQualityViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    weatherRepository: WeatherRepository,
    locationsRepository: LocationsRepository,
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
}

@Composable
fun AirQualityScreen(viewModel: AirQualityViewModel = hiltViewModel()) {
    val t = LocalStrings.current
    val bundle by viewModel.bundle.collectAsState()
    val aq = bundle?.airQuality

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(t.string("airquality", "title"), style = MaterialTheme.typography.headlineSmall)

        if (aq == null) {
            Text(t.string("airquality", "unavailable"), style = MaterialTheme.typography.bodyLarge)
        } else {
            aq.usAqi?.let { us ->
                val band = when {
                    us <= 50 -> "good"
                    us <= 100 -> "moderate"
                    us <= 150 -> "unhealthy_sensitive"
                    us <= 200 -> "unhealthy"
                    us <= 300 -> "very_unhealthy"
                    else -> "hazardous"
                }
                ListItem(
                    headlineContent = { Text(t.string("airquality", "us_aqi")) },
                    supportingContent = { Text("$us · " + t.string("airquality", band)) },
                )
            }
            aq.europeanAqi?.let { eu ->
                ListItem(
                    headlineContent = { Text(t.string("airquality", "european_aqi")) },
                    supportingContent = { Text("$eu") },
                )
            }
            aq.pm25?.let { pm ->
                ListItem(
                    headlineContent = { Text(t.string("airquality", "pm25")) },
                    supportingContent = { Text("%.1f µg/m³".format(pm)) },
                )
            }
            aq.pm10?.let { pm ->
                ListItem(
                    headlineContent = { Text(t.string("airquality", "pm10")) },
                    supportingContent = { Text("%.1f µg/m³".format(pm)) },
                )
            }
        }
    }
}
