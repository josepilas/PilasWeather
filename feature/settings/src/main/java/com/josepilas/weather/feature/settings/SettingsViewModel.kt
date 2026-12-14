package com.josepilas.weather.feature.settings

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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.core.localization.LocalizationRepository
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import com.josepilas.weather.data.repositories.settings.SettingsRepository.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Settings: appearance (theme/dynamic color), language packs (import/export/
 * uninstall via SAF), units, notification categories, thresholds, about.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val localizationRepository: LocalizationRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val dynamicColor: StateFlow<Boolean> = settingsRepository.dynamicColor
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val languageCode: StateFlow<String> = settingsRepository.languageCode
        .stateIn(viewModelScope, SharingStarted.Eagerly, "en-US")
    val installedPacks: StateFlow<List<LanguagePackEntity>> =
        localizationRepository.observeInstalledPacks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val temperatureUnit: StateFlow<Units.Temperature> = settingsRepository.temperatureUnit
        .stateIn(viewModelScope, SharingStarted.Eagerly, Units.Temperature.CELSIUS)
    val windUnit: StateFlow<Units.WindSpeed> = settingsRepository.windUnit
        .stateIn(viewModelScope, SharingStarted.Eagerly, Units.WindSpeed.KILOMETERS_PER_HOUR)
    val pressureUnit: StateFlow<Units.Pressure> = settingsRepository.pressureUnit
        .stateIn(viewModelScope, SharingStarted.Eagerly, Units.Pressure.HECTOPASCAL)
    val precipitationUnit: StateFlow<Units.Precipitation> = settingsRepository.precipitationUnit
        .stateIn(viewModelScope, SharingStarted.Eagerly, Units.Precipitation.MILLIMETERS)

    val dailySummary: StateFlow<Boolean> = settingsRepository.dailySummaryEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val precipitationAlerts: StateFlow<Boolean> = settingsRepository.precipitationAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val temperatureAlerts: StateFlow<Boolean> = settingsRepository.temperatureAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val windAlerts: StateFlow<Boolean> = settingsRepository.windAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val trackingAlerts: StateFlow<Boolean> = settingsRepository.trackingAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val temperatureThreshold: StateFlow<Int> = settingsRepository.temperatureThresholdC
        .stateIn(viewModelScope, SharingStarted.Eagerly, 4)
    val precipitationThreshold: StateFlow<Int> = settingsRepository.precipitationThresholdPct
        .stateIn(viewModelScope, SharingStarted.Eagerly, 50)
    val windThreshold: StateFlow<Int> = settingsRepository.windThresholdKmh
        .stateIn(viewModelScope, SharingStarted.Eagerly, 60)
    val refreshMinutes: StateFlow<Int> = settingsRepository.refreshIntervalMinutes
        .stateIn(viewModelScope, SharingStarted.Eagerly, 120)

    // Available languages = builtin + user packs, re-emitted after imports.
    private val languageTick = kotlinx.coroutines.flow.MutableStateFlow(0)
    val availableLanguages: StateFlow<List<Pair<String, String>>> =
        kotlinx.coroutines.flow.flow {
            emit(localizationRepository.availableLanguages())
            languageTick.collect { emit(localizationRepository.availableLanguages()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setDynamicColor(v: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(v) }
    fun setLanguage(code: String) = viewModelScope.launch {
        localizationRepository.setSelectedLanguage(code)
        settingsRepository.setLanguageCode(code)
    }

    fun setTemperatureUnit(u: Units.Temperature) = viewModelScope.launch { settingsRepository.setTemperatureUnit(u) }
    fun setWindUnit(u: Units.WindSpeed) = viewModelScope.launch { settingsRepository.setWindUnit(u) }
    fun setPressureUnit(u: Units.Pressure) = viewModelScope.launch { settingsRepository.setPressureUnit(u) }
    fun setPrecipitationUnit(u: Units.Precipitation) = viewModelScope.launch { settingsRepository.setPrecipitationUnit(u) }

    fun setDailySummary(v: Boolean) = viewModelScope.launch { settingsRepository.setDailySummaryEnabled(v) }
    fun setPrecipitationAlerts(v: Boolean) = viewModelScope.launch { settingsRepository.setPrecipitationAlertsEnabled(v) }
    fun setTemperatureAlerts(v: Boolean) = viewModelScope.launch { settingsRepository.setTemperatureAlertsEnabled(v) }
    fun setWindAlerts(v: Boolean) = viewModelScope.launch { settingsRepository.setWindAlertsEnabled(v) }
    fun setTrackingAlerts(v: Boolean) = viewModelScope.launch { settingsRepository.setTrackingAlertsEnabled(v) }
    fun setTemperatureThreshold(v: Int) = viewModelScope.launch { settingsRepository.setTemperatureThreshold(v) }
    fun setPrecipitationThreshold(v: Int) = viewModelScope.launch { settingsRepository.setPrecipitationThreshold(v) }
    fun setWindThreshold(v: Int) = viewModelScope.launch { settingsRepository.setWindThreshold(v) }
    fun setRefreshMinutes(v: Int) = viewModelScope.launch { settingsRepository.setRefreshIntervalMinutes(v) }

    /** Import result surfaced via snackbar in the UI. */
    val importMessage = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    fun importPack(uri: android.net.Uri, resolver: android.content.ContentResolver) {
        viewModelScope.launch {
            val result = resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                localizationRepository.import(reader)
            } ?: return@launch
            val pack = result.pack
            importMessage.value = if (pack != null) {
                "OK:${pack.nativeName}|${result.warnings.size}"
            } else {
                "ERR:${result.errors.firstOrNull()?.toString() ?: "unknown"}"
            }
            localizationRepository.reinitialize()
            languageTick.value++
        }
    }

    suspend fun exportPack(code: String): String? = localizationRepository.export(code)

    fun uninstallPack(code: String) = viewModelScope.launch {
        localizationRepository.uninstall(code)
        localizationRepository.reinitialize()
        languageTick.value++
    }
}
