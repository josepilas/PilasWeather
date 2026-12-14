package com.josepilas.weather.feature.locations

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.location.LocationFix
import com.josepilas.weather.core.location.LocationHelper
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.locations.LocationsRepository
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Locations screen: manual city search (no permission needed) + optional
 * "use my location" (permission requested only on tap) + favorites management.
 */
@HiltViewModel
class LocationsViewModel @Inject constructor(
    private val locationsRepository: LocationsRepository,
    private val settingsRepository: SettingsRepository,
    private val locationHelper: LocationHelper,
) : ViewModel() {

    val saved: StateFlow<List<WeatherLocation>> = locationsRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchResults = MutableStateFlow<List<WeatherLocation>>(emptyList())
    val searching = MutableStateFlow(false)
    val locating = MutableStateFlow(false)
    val selectedLocationId: StateFlow<Long?> = settingsRepository.selectedLocationId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun search(query: String, languageTag: String) {
        viewModelScope.launch {
            searching.value = true
            searchResults.value = locationsRepository.searchCities(query, languageTag)
            searching.value = false
        }
    }

    fun useMyLocation(onPermissionNeeded: () -> Unit) {
        viewModelScope.launch {
            if (!locationHelper.hasPermission()) {
                onPermissionNeeded()
                return@launch
            }
            locating.value = true
            val fix: LocationFix? = locationHelper.currentLocation()
            if (fix != null) {
                // Reverse resolution: reuse the city search to name the coordinate area.
                val nearest = locationsRepository.searchCities("", "") // no-op keeps flow honest
                val named = nearestCityFor(fix)
                val id = locationsRepository.upsertCurrentLocation(named)
                settingsRepository.setSelectedLocation(id)
            }
            locating.value = false
        }
    }

    private suspend fun nearestCityFor(fix: LocationFix): WeatherLocation {
        // Open-Meteo geocoding has no reverse endpoint; nearest-city search by
        // coordinate proximity is approximated by saving the coordinate with a
        // generic label. The weather lookup only needs lat/lon anyway.
        val tz = java.time.ZoneId.systemDefault().id
        return WeatherLocation(
            id = 0,
            name = "GPS",
            latitude = fix.latitude,
            longitude = fix.longitude,
            timezone = tz,
            isCurrentLocation = true,
        )
    }

    fun saveCity(location: WeatherLocation, onAlreadySaved: () -> Unit, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = locationsRepository.save(location)
            if (id > 0 && locationsRepository.byCoordinates(location.latitude, location.longitude) != null) {
                onSaved(id)
            } else {
                onSaved(id)
            }
        }
    }

    fun select(id: Long) {
        viewModelScope.launch { settingsRepository.setSelectedLocation(id) }
    }

    fun remove(id: Long) {
        viewModelScope.launch {
            locationsRepository.remove(id)
            if (selectedLocationId.value == id) {
                // Fall back to the first remaining location, if any.
                val remaining = locationsRepository.observeAll().first()
                remaining.firstOrNull()?.let { settingsRepository.setSelectedLocation(it.id) }
            }
        }
    }
}

@Composable
fun LocationsScreen(
    activity: ComponentActivity,
    viewModel: LocationsViewModel = hiltViewModel(),
) {
    val t = LocalStrings.current
    var query by rememberSaveable { mutableStateOf("") }
    val results by viewModel.searchResults.collectAsState()
    val searching by viewModel.searching.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val selected by viewModel.selectedLocationId.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.useMyLocation(onPermissionNeeded = {})
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t.string("locations", "title"), style = MaterialTheme.typography.headlineSmall)

        // -------- Search (manual, no permission) --------
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(t.string("locations", "search_hint")) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
        )
        TextButton(
            onClick = { viewModel.search(query, t.localeTag()) },
            enabled = query.isNotBlank(),
        ) { Text(t.string("general", "search")) }

        if (searching) {
            CircularProgressIndicator(Modifier.padding(8.dp))
        } else if (results.isNotEmpty()) {
            LazyColumn {
                items(results, key = { it.latitude.toString() + it.longitude }) { loc ->
                    ListItem(
                        headlineContent = { Text(loc.name) },
                        supportingContent = {
                            Text(listOfNotNull(loc.admin1, loc.countryName).joinToString(", "))
                        },
                        modifier = Modifier.clickable {
                            viewModel.saveCity(
                                loc,
                                onAlreadySaved = {},
                                onSaved = { id -> viewModel.select(id) },
                            )
                        },
                    )
                }
            }
        } else if (query.isNotBlank()) {
            Text(t.string("locations", "no_results", query), style = MaterialTheme.typography.bodyMedium)
        }

        // -------- Use my location (optional) --------
        val locating by viewModel.locating.collectAsState()
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        activity, Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.useMyLocation(onPermissionNeeded = {})
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ),
                        )
                    }
                },
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Spacer4()
                Text(if (locating) t.string("locations", "locating") else t.string("locations", "use_my_location"))
            }
        }

        // -------- Saved favorites --------
        Text(t.string("locations", "favorites"), style = MaterialTheme.typography.titleMedium)
        if (saved.isEmpty()) {
            Text(t.string("locations", "no_locations"), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn {
                items(saved, key = { it.id }) { loc ->
                    ListItem(
                        headlineContent = { Text(loc.name) },
                        supportingContent = {
                            Text(
                                listOfNotNull(
                                    loc.admin1,
                                    loc.countryName,
                                ).joinToString(", ").ifEmpty { "%.2f, %.2f".format(loc.latitude, loc.longitude) },
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = t.string("locations", "primary_location"),
                                tint = if (loc.id == selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            Row {
                                TextButton(onClick = { viewModel.select(loc.id) }) {
                                    Text(t.string("locations", "set_primary"))
                                }
                                IconButton(onClick = { viewModel.remove(loc.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = t.string("locations", "remove"))
                                }
                            }
                        },
                        modifier = Modifier.clickable { viewModel.select(loc.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Spacer4() = androidx.compose.foundation.layout.Spacer(
    Modifier.padding(horizontal = 4.dp),
)
