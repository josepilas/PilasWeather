package com.josepilas.weather.core.localization

import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.parser.LanguagePackParser
import com.josepilas.weather.core.localization.parser.Placeholders
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader

/**
 * Localization engine + parser tests:
 *  - XXE hardening (DOCTYPE rejected),
 *  - duplicate/missing id detection,
 *  - placeholder validation,
 *  - fallback chain (selected -> en-US -> safe key),
 *  - positional argument substitution.
 */
class LocalizationEngineTest {

    private val baseXml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <language schemaVersion="1" code="en-US" name="English" nativeName="English" direction="ltr">
            <section name="general">
                <string id="app_name">Pilas Weather</string>
                <string id="cancel">Cancel</string>
                <string id="source_and_time">Source: %1$s at %2$s</string>
            </section>
        </language>
    """.trimIndent()

    private val esXml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <language schemaVersion="1" code="es-ES" name="Spanish" nativeName="Español" direction="ltr">
            <section name="general">
                <string id="app_name">Pilas Weather</string>
                <string id="cancel">Cancelar</string>
            </section>
        </language>
    """.trimIndent()

    @Test
    fun `parses well-formed pack with all attributes`() {
        val result = LanguagePackParser.parse(StringReader(baseXml))
        assertNotNull(result.pack)
        assertEquals("en-US", result.pack!!.code)
        assertEquals("English", result.pack!!.nativeName)
        assertEquals(3, result.pack!!.stringCount)
        assertTrue(result.issues.none { it.isError })
    }

    @Test
    fun `rejects DOCTYPE declarations - XXE hardening`() {
        val evil = """
            <?xml version="1.0"?>
            <!DOCTYPE language [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <language schemaVersion="1" code="xx" name="x" nativeName="x" direction="ltr">
                <section name="general"><string id="app_name">&xxe;</string></section>
            </language>
        """.trimIndent()
        val result = LanguagePackParser.parse(StringReader(evil))
        // Either a hard parse failure or no usable pack — never entity content.
        assertTrue(result.pack == null || result.pack!!.lookup("general", "app_name")?.contains("root:") != true)
        assertTrue(result.issues.any { it.isError } || result.pack == null)
    }

    @Test
    fun `duplicate ids are errors`() {
        val dup = """
            <language schemaVersion="1" code="en-US" name="English" nativeName="English" direction="ltr">
                <section name="general">
                    <string id="cancel">Cancel</string>
                    <string id="cancel">Abort</string>
                </section>
            </language>
        """.trimIndent()
        val result = LanguagePackParser.parse(StringReader(dup))
        assertTrue(result.issues.any { it is com.josepilas.weather.core.localization.model.LanguagePackIssue.DuplicateId })
        assertTrue(result.issues.any { it.isError })
    }

    @Test
    fun `missing translation is a warning against base`() {
        val base = LanguagePackParser.parse(StringReader(baseXml)).pack!!
        val es = LanguagePackParser.parse(StringReader(esXml)).pack!!
        val issues = LanguagePackParser.validateAgainstBase(es, base)
        // es lacks source_and_time
        assertTrue(
            issues.any { it is com.josepilas.weather.core.localization.model.LanguagePackIssue.MissingTranslation },
        )
        // missing translations do NOT block import
        assertFalse(issues.any { it.isError })
    }

    @Test
    fun `placeholder mismatch is an error`() {
        val bad = """
            <language schemaVersion="1" code="xx" name="X" nativeName="X" direction="ltr">
                <section name="general">
                    <string id="cancel">Cancelar</string>
                    <string id="source_and_time">Fuente: %1$s %s</string>
                </section>
            </language>
        """.trimIndent()
        val base = LanguagePackParser.parse(StringReader(baseXml)).pack!!
        val pack = LanguagePackParser.parse(StringReader(bad)).pack!!
        val issues = LanguagePackParser.validateAgainstBase(pack, base)
        assertTrue(issues.any { it is com.josepilas.weather.core.localization.model.LanguagePackIssue.PlaceholderMismatch })
    }

    @Test
    fun `incompatible schema version is reported`() {
        val future = """
            <language schemaVersion="99" code="xx" name="X" nativeName="X" direction="ltr">
                <section name="general"><string id="a">A</string></section>
            </language>
        """.trimIndent()
        val result = LanguagePackParser.parse(StringReader(future))
        assertTrue(result.issues.any { it is com.josepilas.weather.core.localization.model.LanguagePackIssue.IncompatibleSchema })
    }

    @Test
    fun `malformed xml fails cleanly`() {
        val broken = "<language schemaVersion=\"1\" code=\"en-US\""
        val result = LanguagePackParser.parse(StringReader(broken))
        assertEquals(null, result.pack)
        assertTrue(result.issues.any { it.isError })
    }

    // ------------------- fallback chain -------------------

    @Test
    fun `fallback order selected then english then safe key`() = runTest {
        val engine = LocalizationEngine()
        val base = LanguagePackParser.parse(StringReader(baseXml)).pack!!
        val es = LanguagePackParser.parse(StringReader(esXml)).pack!!
        engine.register(listOf(base, es))

        // 1. Selected language wins.
        engine.select("es-ES")
        assertEquals("Cancelar", engine.string("general", "cancel"))

        // 2. Missing in es -> falls back to English (not crash, not blank).
        assertEquals("Source: %1\$s at %2\$s", engine.string("general", "source_and_time"))

        // 3. Missing everywhere -> safe application fallback derived from the key.
        val fallback = engine.string("general", "totally_missing_key")
        assertTrue(fallback.isNotBlank())
        assertTrue(fallback.contains("totally missing key", ignoreCase = true))
    }

    @Test
    fun `positional substitution works`() = runTest {
        val engine = LocalizationEngine()
        engine.register(listOf(LanguagePackParser.parse(StringReader(baseXml)).pack!!))
        val s = engine.string("general", "source_and_time", "Open-Meteo", "18:00")
        assertEquals("Source: Open-Meteo at 18:00", s)
    }

    @Test
    fun `placeholder extraction is order-insensitive`() {
        assertEquals(
            setOf("%1\$s", "%2\$s"),
            Placeholders.extract("A %2\$s and a %1\$s"),
        )
        assertEquals(emptySet<String>(), Placeholders.extract("No placeholders"))
    }

    @Test
    fun `rtl direction flag survives parse`() {
        val rtl = """
            <language schemaVersion="1" code="he-IL" name="Hebrew" nativeName="עברית" direction="rtl">
                <section name="general"><string id="cancel">בטל</string></section>
            </language>
        """.trimIndent()
        val pack = LanguagePackParser.parse(StringReader(rtl)).pack!!
        assertEquals(com.josepilas.weather.core.localization.TextDirection.RTL, pack.direction)
    }
}
