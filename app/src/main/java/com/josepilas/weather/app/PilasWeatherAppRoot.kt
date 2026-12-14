package com.josepilas.weather.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.designsystem.theme.PilasWeatherTheme
import com.josepilas.weather.core.designsystem.theme.ThemeMode
import com.josepilas.weather.core.localization.LocalizationRepository
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.feature.airquality.AirQualityScreen
import com.josepilas.weather.feature.alerts.AlertsScreen
import com.josepilas.weather.feature.forecast.ForecastScreen
import com.josepilas.weather.feature.locations.LocationsScreen
import com.josepilas.weather.feature.maps.MapsScreen
import com.josepilas.weather.feature.settings.SettingsScreen
import com.josepilas.weather.feature.tracking.TrackingScreen
import com.josepilas.weather.feature.weather.WeatherScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * App root: observes persisted preferences (theme, dynamic color), initializes
 * the localization engine at startup, hosts the five-section bottom navigation.
 */
@HiltViewModel
class AppRootViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val localizationRepository: LocalizationRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode
        .map { mode ->
            when (mode) {
                SettingsRepository.ThemeMode.SYSTEM -> ThemeMode.SYSTEM
                SettingsRepository.ThemeMode.LIGHT -> ThemeMode.LIGHT
                SettingsRepository.ThemeMode.DARK -> ThemeMode.DARK
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val dynamicColor: StateFlow<Boolean> = settingsRepository.dynamicColor
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** One-shot language initialization at startup. */
    val initialize: kotlinx.coroutines.flow.Flow<Unit> = flow {
        val lang = settingsRepository.languageCode.first()
        localizationRepository.initialize(lang)
        emit(Unit)
    }
}

@Composable
fun PilasWeatherAppRoot(
    activity: ComponentActivity,
    localizationEngine: LocalizationEngine,
    viewModel: AppRootViewModel = hiltViewModel(),
) {
    val theme by viewModel.themeMode.collectAsState()
    val dynamic by viewModel.dynamicColor.collectAsState()

    LaunchedEffect(Unit) { viewModel.initialize.collect { } }

    PilasWeatherTheme(
        themeMode = theme,
        dynamicColor = dynamic,
        localizationEngine = localizationEngine,
    ) {
        AppNavigation(activity = activity)
    }
}

/** Five principal sections per spec: Weather, Forecast, Alerts, Maps, Settings. */
enum class Section(val route: String) {
    WEATHER("weather"),
    FORECAST("forecast"),
    ALERTS("alerts"),
    MAPS("maps"),
    SETTINGS("settings"),
}

@Composable
fun AppNavigation(activity: ComponentActivity) {
    val navController: NavHostController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Section.entries.forEach { section ->
                    val t = LocalStrings.current
                    val (label, icon) = when (section) {
                        Section.WEATHER -> t.string("general", "app_name") to Icons.Filled.Cloud
                        Section.FORECAST -> t.string("forecast", "daily_forecast") to Icons.Filled.Today
                        Section.ALERTS -> t.string("alerts", "title") to Icons.Filled.Notifications
                        Section.MAPS -> t.string("maps", "title") to Icons.Filled.Map
                        Section.SETTINGS -> t.string("settings", "title") to Icons.Filled.Settings
                    }
                    NavigationBarItem(
                        selected = currentRoute == section.route,
                        onClick = {
                            navController.navigate(section.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Section.WEATHER.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Section.WEATHER.route) { WeatherScreen(activity) }
            composable(Section.FORECAST.route) { ForecastScreen() }
            composable(Section.ALERTS.route) { AlertsScreen(navController) }
            composable(Section.MAPS.route) { MapsScreen() }
            composable(Section.SETTINGS.route) { SettingsScreen() }
            // Secondary destinations
            composable("locations") { LocationsScreen(activity) }
            composable("tracking") { TrackingScreen() }
            composable("airquality") { AirQualityScreen() }
        }
    }
}
