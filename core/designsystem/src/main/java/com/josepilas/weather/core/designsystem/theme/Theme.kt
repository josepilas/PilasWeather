package com.josepilas.weather.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.localization.ui.LocalLocalization
import com.josepilas.weather.core.localization.ui.pilasLayoutDirection

/**
 * Pilas Weather's own brand palette — the app's independent visual identity.
 * Used when Dynamic Color is off; Material You wallpaper colors are used when on.
 */
object PilasPalette {
    // Light
    val primary = Color(0xFF0288D1)
    val onPrimary = Color(0xFFFFFFFF)
    val primaryContainer = Color(0xFFCCE8FB)
    val onPrimaryContainer = Color(0xFF001E30)
    val secondary = Color(0xFF0097A7)
    val onSecondary = Color(0xFFFFFFFF)
    val secondaryContainer = Color(0xFFC9EEF2)
    val onSecondaryContainer = Color(0xFF002026)
    val tertiary = Color(0xFF7E525D)
    val onTertiary = Color(0xFFFFFFFF)
    val tertiaryContainer = Color(0xFFFFD9E1)
    val onTertiaryContainer = Color(0xFF31101A)
    val error = Color(0xFFBA1A1A)
    val onError = Color(0xFFFFFFFF)
    val errorContainer = Color(0xFFFFDAD6)
    val onErrorContainer = Color(0xFF410002)
    val background = Color(0xFFF8F9FC)
    val onBackground = Color(0xFF191C1F)
    val surface = Color(0xFFF8F9FC)
    val onSurface = Color(0xFF191C1F)
    val surfaceVariant = Color(0xFFDFE2E6)
    val onSurfaceVariant = Color(0xFF43474C)
    val outline = Color(0xFF73777D)
    val outlineVariant = Color(0xFFC3C7CD)

    // Dark
    val darkPrimary = Color(0xFF8ECEFF)
    val darkOnPrimary = Color(0xFF00344F)
    val darkPrimaryContainer = Color(0xFF004B70)
    val darkOnPrimaryContainer = Color(0xFFCCE8FB)
    val darkSecondary = Color(0xFF86D2DE)
    val darkOnSecondary = Color(0xFF00363D)
    val darkSecondaryContainer = Color(0xFF004F58)
    val darkOnSecondaryContainer = Color(0xFFC9EEF2)
    val darkTertiary = Color(0xFFEFBDCA)
    val darkOnTertiary = Color(0xFF4A2530)
    val darkTertiaryContainer = Color(0xFF633B46)
    val darkOnTertiaryContainer = Color(0xFFFFD9E1)
    val darkError = Color(0xFFFFB4AB)
    val darkOnError = Color(0xFF690005)
    val darkErrorContainer = Color(0xFF93000A)
    val darkOnErrorContainer = Color(0xFFFFDAD6)
    val darkBackground = Color(0xFF101418)
    val darkOnBackground = Color(0xFFE1E2E6)
    val darkSurface = Color(0xFF101418)
    val darkOnSurface = Color(0xFFE1E2E6)
    val darkSurfaceVariant = Color(0xFF43474C)
    val darkOnSurfaceVariant = Color(0xFFC3C7CD)
    val darkOutline = Color(0xFF8D9199)
    val darkOutlineVariant = Color(0xFF43474C)

    val lightScheme: ColorScheme = lightColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary, onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
        error = error, onError = onError,
        errorContainer = errorContainer, onErrorContainer = onErrorContainer,
        background = background, onBackground = onBackground,
        surface = surface, onSurface = onSurface,
        surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
        outline = outline, outlineVariant = outlineVariant,
    )

    val darkScheme: ColorScheme = darkColorScheme(
        primary = darkPrimary, onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer, onPrimaryContainer = darkOnPrimaryContainer,
        secondary = darkSecondary, onSecondary = darkOnSecondary,
        secondaryContainer = darkSecondaryContainer, onSecondaryContainer = darkOnSecondaryContainer,
        tertiary = darkTertiary, onTertiary = darkOnTertiary,
        tertiaryContainer = darkTertiaryContainer, onTertiaryContainer = darkOnTertiaryContainer,
        error = darkError, onError = darkOnError,
        errorContainer = darkErrorContainer, onErrorContainer = darkOnErrorContainer,
        background = darkBackground, onBackground = darkOnBackground,
        surface = darkSurface, onSurface = darkOnSurface,
        surfaceVariant = darkSurfaceVariant, onSurfaceVariant = darkOnSurfaceVariant,
        outline = darkOutline, outlineVariant = darkOutlineVariant,
    )
}

/** Theme mode chosen by the user (persisted in DataStore). */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * The hybrid theme: Material 3 structure + Pilas palette or Dynamic Color,
 * with the localization engine provided via CompositionLocal and RTL support.
 */
@Composable
fun PilasWeatherTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    localizationEngine: LocalizationEngine,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val scheme = when {
        dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S ->
            if (dark) {
                androidx.compose.material3.dynamicDarkColorScheme(context)
            } else {
                androidx.compose.material3.dynamicLightColorScheme(context)
            }
        dark -> PilasPalette.darkScheme
        else -> PilasPalette.lightScheme
    }

    CompositionLocalProvider(
        LocalLocalization provides localizationEngine,
        LocalLayoutDirection provides pilasLayoutDirection(),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = PilasTypography,
            content = content,
        )
    }
}
