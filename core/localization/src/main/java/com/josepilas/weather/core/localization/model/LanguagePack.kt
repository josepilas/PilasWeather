package com.josepilas.weather.core.localization.model

/**
 * Parsed representation of one XML language pack.
 *
 * The XML schema (see languages/example.xml):
 *   <language schemaVersion code name nativeName baseLanguage baseVersion direction>
 *     <section name="general">
 *       <string id="app_name">Pilas Weather</string>
 *     </section>
 *   </language>
 */
data class LanguagePack(
    val schemaVersion: Int,
    val code: String,
    val name: String,
    val nativeName: String,
    val baseLanguage: String,
    val baseVersion: String,
    val direction: TextDirection,
    /** section -> (string id -> value) */
    val strings: Map<String, Map<String, String>>,
) {
    /** Total number of translated strings in the pack. */
    val stringCount: Int get() = strings.values.sumOf { it.size }

    fun lookup(section: String, id: String): String? = strings[section]?.get(id)
}

enum class TextDirection(val xmlValue: String) {
    LTR("ltr"),
    RTL("rtl");

    companion object {
        fun fromXml(value: String?): TextDirection? =
            when (value?.lowercase()) {
                "ltr" -> LTR
                "rtl" -> RTL
                else -> null
            }
    }
}

/** Supported language-pack schema versions. Bump + migrate when the schema changes. */
object SchemaVersion {
    const val CURRENT = 1
    val SUPPORTED = setOf(1)
}

/**
 * Validation problems found when parsing/importing a pack. The UI surfaces
 * these in the language import screen; the Go `langcheck` tool re-uses the
 * same rule names for contributors.
 */
sealed interface LanguagePackIssue {
    /** e.g. "file is not XML" / "root element is not <language>" */
    data class Malformed(val reason: String) : LanguagePackIssue

    /** schemaVersion missing or unsupported (forward/backward). */
    data class IncompatibleSchema(val found: Int?, val supported: Collection<Int>) : LanguagePackIssue

    /** Duplicate string id within the same section. */
    data class DuplicateId(val section: String, val id: String) : LanguagePackIssue

    /** id exists in the base pack but not in this one (warning for translators). */
    data class MissingTranslation(val section: String, val id: String) : LanguagePackIssue

    /** id not present in the base pack (typo or leftover removal). */
    data class UnknownId(val section: String, val id: String) : LanguagePackIssue

    /** Placeholder set differs from the base string, e.g. base "%1$s" vs "…%s". */
    data class PlaceholderMismatch(val section: String, val id: String, val expected: Set<String>, val found: Set<String>) : LanguagePackIssue

    /** Empty <string> body. */
    data class EmptyString(val section: String, val id: String) : LanguagePackIssue

    val isError: Boolean
        get() = this is Malformed ||
            this is IncompatibleSchema ||
            this is DuplicateId ||
            this is PlaceholderMismatch ||
            this is EmptyString

    val isWarning: Boolean get() = !isError
}
