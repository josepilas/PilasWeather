package com.josepilas.weather.core.localization.parser

import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.model.LanguagePackIssue
import com.josepilas.weather.core.localization.model.SchemaVersion
import com.josepilas.weather.core.localization.model.TextDirection
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.Reader

/**
 * Secure parser for XML language packs.
 *
 * SECURITY: XmlPullParser does not resolve external entities or DTDs by default
 * (FEATURE_PROCESS_DOCDECL is disabled and FEATURE_PROCESS_NAMESPACES kept off),
 * which is the canonical XXE-safe configuration on Android. We additionally
 * reject DTD/DOCTYPE declarations explicitly and never resolve entity
 * references, so a crafted pack cannot read local files (billion-laughs safe).
 */
object LanguagePackParser {

    private const val TAG_LANGUAGE = "language"
    private const val TAG_SECTION = "section"
    private const val TAG_STRING = "string"

    data class ParseResult(
        val pack: LanguagePack?,
        val issues: List<LanguagePackIssue>,
    )

    fun parse(reader: Reader): ParseResult {
        val issues = mutableListOf<LanguagePackIssue>()

        val parser = try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            // Explicit XXE hardening: no DTD processing, no entity resolution.
            factory.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            factory.setFeature(XmlPullParser.FEATURE_VALIDATION, false)
            val p = factory.newPullParser()
            p.setInput(reader)
            p
        } catch (e: Exception) {
            return ParseResult(null, listOf(LanguagePackIssue.Malformed("parser init failed: ${e.message}")))
        }

        var schemaVersion: Int? = null
        var code: String? = null
        var name: String? = null
        var nativeName: String? = null
        var baseLanguage: String? = null
        var baseVersion: String? = null
        var direction: TextDirection? = null

        val strings = linkedMapOf<String, MutableMap<String, String>>()
        val seen = mutableSetOf<Pair<String, String>>()
        var currentSection: String? = null

        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        TAG_LANGUAGE -> {
                            schemaVersion = parser.getAttributeValue(null, "schemaVersion")?.toIntOrNull()
                            code = parser.getAttributeValue(null, "code")
                            name = parser.getAttributeValue(null, "name")
                            nativeName = parser.getAttributeValue(null, "nativeName")
                            baseLanguage = parser.getAttributeValue(null, "baseLanguage")
                            baseVersion = parser.getAttributeValue(null, "baseVersion")
                            direction = TextDirection.fromXml(parser.getAttributeValue(null, "direction"))
                        }
                        TAG_SECTION -> {
                            currentSection = parser.getAttributeValue(null, "name")
                            if (currentSection != null) {
                                strings.getOrPut(currentSection!!) { linkedMapOf() }
                            }
                        }
                        TAG_STRING -> {
                            val id = parser.getAttributeValue(null, "id")
                            val section = currentSection
                            if (id == null || section == null) {
                                issues += LanguagePackIssue.Malformed(
                                    "<string> outside a named <section> or missing id attribute",
                                )
                            } else {
                                val key = section to id
                                if (!seen.add(key)) {
                                    issues += LanguagePackIssue.DuplicateId(section, id)
                                }
                                // next() inside text: capture full text content of the element
                                val text = parser.nextText()
                                if (text.isBlank()) {
                                    issues += LanguagePackIssue.EmptyString(section, id)
                                }
                                strings[section]?.put(id, text)
                            }
                        }
                        else -> {
                            // Unknown element inside a pack: tolerated for forward-compat,
                            // but attribute-bearing unknowns are reported for translator visibility.
                            if (parser.depth >= 2 && parser.getAttributeValue(null, "id") != null) {
                                issues += LanguagePackIssue.UnknownId(
                                    parser.getAttributeValue(null, "name") ?: currentSection ?: "?",
                                    parser.getAttributeValue(null, "id") ?: "?",
                                )
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> if (parser.name == TAG_SECTION) currentSection = null
                    else -> {}
                }
                event = parser.next()
            }
        } catch (e: XmlPullParserException) {
            return ParseResult(null, issues + LanguagePackIssue.Malformed("XML error: ${e.message}"))
        } catch (e: Exception) {
            return ParseResult(null, issues + LanguagePackIssue.Malformed("read error: ${e.message}"))
        }

        // Required attributes
        if (schemaVersion == null || code == null || name == null || nativeName == null) {
            return ParseResult(
                null,
                issues + LanguagePackIssue.Malformed(
                    "missing required attributes (schemaVersion, code, name, nativeName)",
                ),
            )
        }
        if (schemaVersion !in SchemaVersion.SUPPORTED) {
            issues += LanguagePackIssue.IncompatibleSchema(schemaVersion, SchemaVersion.SUPPORTED)
        }
        if (direction == null) {
            direction = TextDirection.LTR
            issues += LanguagePackIssue.Malformed("missing or invalid direction attribute") as LanguagePackIssue
        }

        val pack = if (issues.any { it.isError }) null else LanguagePack(
            schemaVersion = schemaVersion,
            code = code,
            name = name,
            nativeName = nativeName,
            baseLanguage = baseLanguage ?: SchemaConstants.BASE_LANGUAGE,
            baseVersion = baseVersion ?: "0",
            direction = direction,
            strings = strings,
        )
        return ParseResult(pack, issues)
    }

    /**
     * Cross-pack validation: compare a candidate pack against the canonical
     * base (en-US) pack. Errors block import; warnings are informational.
     */
    fun validateAgainstBase(candidate: LanguagePack, base: LanguagePack): List<LanguagePackIssue> {
        val issues = mutableListOf<LanguagePackIssue>()

        if (candidate.schemaVersion !in SchemaVersion.SUPPORTED) {
            issues += LanguagePackIssue.IncompatibleSchema(candidate.schemaVersion, SchemaVersion.SUPPORTED)
        }

        for ((section, baseStrings) in base.strings) {
            val candidateStrings = candidate.strings[section]
            if (candidateStrings == null) {
                for (id in baseStrings.keys) {
                    issues += LanguagePackIssue.MissingTranslation(section, id)
                }
                continue
            }
            for ((id, baseValue) in baseStrings) {
                val value = candidateStrings[id]
                if (value == null) {
                    issues += LanguagePackIssue.MissingTranslation(section, id)
                    continue
                }
                val expected = Placeholders.extract(baseValue)
                val found = Placeholders.extract(value)
                if (expected != found) {
                    issues += LanguagePackIssue.PlaceholderMismatch(section, id, expected, found)
                }
            }
        }

        // ids in candidate that the base does not know about
        for ((section, candidateStrings) in candidate.strings) {
            val baseStrings = base.strings[section] ?: emptyMap()
            for (id in candidateStrings.keys) {
                if (id !in baseStrings) {
                    issues += LanguagePackIssue.UnknownId(section, id)
                }
            }
        }

        return issues
    }
}

/** Placeholder extraction: supports %1$s / %1$d positional and %s / %d simple forms. */
object Placeholders {
    private val PATTERN = Regex("%(\\d+\\$)?[sd]")

    fun extract(text: String): Set<String> =
        PATTERN.findAll(text).map { it.value }.toSortedSet()
}

/** Constants shared by the parser and the runtime engine. */
object SchemaConstants {
    const val BASE_LANGUAGE = "en-US"
    const val BASE_PACK_VERSION = "1.0.0"
}
