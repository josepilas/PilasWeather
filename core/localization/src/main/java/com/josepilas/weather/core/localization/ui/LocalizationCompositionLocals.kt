package com.josepilas.weather.core.localization.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import com.josepilas.weather.core.localization.model.TextDirection
import com.josepilas.weather.core.localization.engine.LocalizationEngine

/**
 * CompositionLocal handle to the shared LocalizationEngine, provided once at
 * the app root. Every layer — Compose UI, Glance widgets, notifications and
 * background workers — resolves through the same engine instance.
 */
val LocalLocalization = staticCompositionLocalOf<LocalizationEngine> {
    error("LocalizationEngine not provided")
}

/**
 * String accessor for composables:
 *   val t = LocalStrings.current
 *   Text(t.string("general", "cancel"))
 */
object LocalStrings {
    val current: LocalizationEngine
        @Composable
        @ReadOnlyComposable
        get() = LocalLocalization.current
}

/** Layout direction derived from the selected pack (RTL support at the architecture level). */
@Composable
fun pilasLayoutDirection(): LayoutDirection {
    val engine = LocalLocalization.current
    return if (engine.state.value.direction == TextDirection.RTL) LayoutDirection.Rtl else LayoutDirection.Ltr
}
