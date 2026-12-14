package com.josepilas.weather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import com.josepilas.weather.app.PilasWeatherAppRoot
import com.josepilas.weather.core.designsystem.theme.PilasWeatherTheme
import com.josepilas.weather.core.designsystem.theme.ThemeMode
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import javax.inject.Inject

/**
 * Single-activity Compose app. All navigation happens inside PilasWeatherAppRoot.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var localizationEngine: LocalizationEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PilasWeatherAppRoot(
                activity = this,
                localizationEngine = localizationEngine,
            )
        }
    }
}

/** Preview-friendly shim kept here so the theme wrapper is testable in isolation. */
@Suppress("unused")
internal fun themeModeFor(mode: String): ThemeMode = runCatching { ThemeMode.valueOf(mode) }
    .getOrElse { ThemeMode.SYSTEM }
