package com.josepilas.weather.core.localization.engine

import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.model.TextDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runtime string resolution with the mandated fallback chain:
 *
 *   1. selected language pack
 *   2. English (en-US) base pack
 *   3. hard "safe fallback" — the literal key tail, never blank/crash
 *
 * The engine is shared by Compose UI, Glance widgets, notifications and
 * background workers through LocalStrings / WidgetStrings helpers.
 */
@Singleton
class LocalizationEngine @Inject constructor() {

    data class State(
        val selectedCode: String = DEFAULT_LANGUAGE,
        val packs: Map<String, LanguagePack> = emptyMap(),
        val localeTag: String = DEFAULT_LANGUAGE,
    ) {
        val selectedPack: LanguagePack? get() = packs[selectedCode]
        val basePack: LanguagePack? get() = packs[BASE_LANGUAGE]
        val direction: TextDirection
            get() = selectedPack?.direction ?: TextDirection.LTR
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Register builtin packs (from assets) and user-imported packs (from Room). */
    fun register(packs: List<LanguagePack>) {
        _state.value = _state.value.copy(packs = packs.associateBy { it.code })
    }

    fun select(code: String) {
        if (code == _state.value.selectedCode) return
        _state.value = _state.value.copy(selectedCode = code, localeTag = code)
    }

    fun selectLocale(tag: String) {
        _state.value = _state.value.copy(localeTag = tag)
    }

    /**
     * Resolve `section.id`. Fallback chain: selected -> en-US -> "id" tail.
     * NEVER returns null or blank UI text.
     */
    fun string(section: String, id: String): String {
        val s = _state.value
        return s.selectedPack?.lookup(section, id)
            ?: s.basePack?.lookup(section, id)
            ?: id.substringAfter('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    /**
     * Resolve with positional substitution:
     *   t("alerts", "forecast_changed_body", "Thursday", "22", "28")
     * substitutes %1$s, %2$s, %3$s in the pack order.
     */
    fun string(section: String, id: String, vararg args: Any?): String {
        var result = string(section, id)
        args.forEachIndexed { index, arg ->
            result = result.replace("%${index + 1}\$s", arg?.toString() ?: "")
            result = result.replace("%${index + 1}\$d", arg?.toString() ?: "")
        }
        // Also honor simple %s/%d sequentially for legacy packs.
        if (args.isNotEmpty() && "%s" in result) {
            var i = 0
            while ("%s" in result && i < args.size) {
                result = result.replaceFirst("%s", args[i]?.toString() ?: "")
                i++
            }
        }
        return result
    }

    /** Does the selected pack provide this id? (For debugging + translation screens.) */
    fun hasString(section: String, id: String): Boolean =
        _state.value.selectedPack?.lookup(section, id) != null

    /** Native name for the language picker, e.g. "Português (Brasil)". */
    fun nativeNameOf(code: String): String =
        _state.value.packs[code]?.nativeName ?: code

    /** All known language codes with native names, sorted by native name. */
    fun availableLanguages(): List<Pair<String, String>> =
        _state.value.packs.map { it.key to it.value.nativeName }.sortedBy { it.second }

    /** API locale tag for date/number formatting: falls back to en-US. */
    fun localeTag(): String = _state.value.localeTag

    companion object {
        const val BASE_LANGUAGE = "en-US"
        const val DEFAULT_LANGUAGE = "en-US"

        /** The canonical list of string keys the application requires. */
        val REQUIRED_SECTIONS = listOf(
            "general", "weather", "forecast", "widgets", "alerts", "notifications",
            "tracking", "timeline", "locations", "settings", "errors", "maps", "airquality", "units",
        )
    }
}
