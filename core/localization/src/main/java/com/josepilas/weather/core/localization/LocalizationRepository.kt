package com.josepilas.weather.core.localization

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.josepilas.weather.core.database.dao.LanguagePackDao
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.parser.LanguagePackParser
import com.josepilas.weather.core.localization.parser.SchemaConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.Reader
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central localization repository:
 *  - loads builtin packs from assets (`languages/*.xml`),
 *  - loads user packs from Room (installed via SAF import),
 *  - runs full validation on import (XXE-safe parse + base-pack diff),
 *  - exposes the active LocalizationEngine state to every layer.
 *
 * The same instance backs the Compose UI, Glance widgets, notifications and
 * WorkManager jobs — one source of truth for language everywhere.
 */
@Singleton
class LocalizationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val languagePackDao: LanguagePackDao,
    private val engine: LocalizationEngine,
) {

    /** Load builtin + user packs and register them in the engine. Call at app start. */
    suspend fun initialize(selectedCode: String?) {
        val builtin = loadBuiltinPacks()
        val userPacks = loadUserPacks()
        val all = (builtin + userPacks).distinctBy { it.code }
        engine.register(all)
        val code = selectedCode?.takeIf { code -> all.any { it.code == code } } ?: LocalizationEngine.DEFAULT_LANGUAGE
        engine.select(code)
        engine.selectLocale(code)
    }

    private suspend fun loadBuiltinPacks(): List<LanguagePack> = withContext(Dispatchers.IO) {
        BUILTIN_CODES.mapNotNull { code ->
            runCatching {
                context.assets.open("languages/$code.xml").bufferedReader().use { reader ->
                    LanguagePackParser.parse(reader).pack
                }
            }.getOrNull()
        }
    }

    private suspend fun loadUserPacks(): List<LanguagePack> = withContext(Dispatchers.IO) {
        languagePackDao.all().mapNotNull { entity ->
            runCatching { packFromEntity(entity) }.getOrNull()
        }
    }

    /** Persisted user selection — stored via DataStore in the settings repository. */
    suspend fun setSelectedLanguage(code: String) {
        engine.select(code)
        engine.selectLocale(code)
    }

    /** Language menu data: (code, native name), builtin + installed, sorted by native name. */
    suspend fun availableLanguages(): List<Pair<String, String>> {
        initialize(null)
        return engine.availableLanguages()
    }

    /** Reload builtin + user packs keeping the current selection when possible. */
    suspend fun reinitialize() {
        initialize(engine.state.value.selectedCode)
    }

    /** Installed (user) language codes for the settings screen. */
    fun observeInstalledPacks() = languagePackDao.observeAll()

    // ---------------------- import / export (SAF) ----------------------

    data class ImportResult(
        val pack: LanguagePack?,
        val errors: List<LanguagePackIssue>,
        val warnings: List<LanguagePackIssue>,
    )

    /**
     * Import a language pack from an open content URI reader (Storage Access
     * Framework). Validation runs before persistence: malformed XML, schema
     * mismatches, duplicate ids and placeholder errors are reported, and only
     * packs with zero errors are installed.
     */
    suspend fun import(reader: Reader): ImportResult = withContext(Dispatchers.IO) {
        val parse = LanguagePackParser.parse(reader)
        val parseErrors = parse.issues.filter { it.isError }
        val pack = parse.pack ?: return@withContext ImportResult(null, parseErrors, parse.issues.filter { it.isWarning })

        // Validate against the builtin en-US base pack.
        val base = loadBuiltinPacks().firstOrNull { it.code == SchemaConstants.BASE_LANGUAGE }
        val baseIssues = base?.let { LanguagePackParser.validateAgainstBase(pack, it) } ?: emptyList()
        val errors = parseErrors + baseIssues.filter { it.isError }
        val warnings = (parse.issues.filter { it.isWarning }) + baseIssues.filter { it.isWarning }

        if (errors.isEmpty()) {
            languagePackDao.upsert(entityFromPack(pack))
        }
        ImportResult(if (errors.isEmpty()) pack else null, errors, warnings)
    }

    /** Serialize a pack back to canonical XML — used by the export feature. */
    suspend fun export(code: String): String? = withContext(Dispatchers.IO) {
        val pack = engine.state.value.packs[code] ?: return@withContext null
        buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine()
            appendLine("<language")
            appendLine("    schemaVersion=\"${pack.schemaVersion}\"")
            appendLine("    code=\"${pack.code}\"")
            appendLine("    name=\"${pack.name}\"")
            appendLine("    nativeName=\"${pack.nativeName}\"")
            appendLine("    baseLanguage=\"${pack.baseLanguage}\"")
            appendLine("    baseVersion=\"${pack.baseVersion}\"")
            appendLine("    direction=\"${pack.direction.xmlValue}\">")
            appendLine()
            for ((section, strings) in pack.strings) {
                appendLine("    <section name=\"$section\">")
                for ((id, value) in strings) {
                    appendLine("        <string id=\"$id\">${xmlEscape(value)}</string>")
                }
                appendLine("    </section>")
            }
            appendLine("</language>")
        }
    }

    /** Remove a user-installed pack. Builtin packs cannot be removed. */
    suspend fun uninstall(code: String): Boolean {
        if (code in BUILTIN_CODES) return false
        val existing = languagePackDao.byCode(code) ?: return false
        languagePackDao.deleteByCode(code)
        if (engine.state.value.selectedCode == code) {
            engine.select(LocalizationEngine.DEFAULT_LANGUAGE)
        }
        return true
    }

    // ---------------------- serialization helpers ----------------------

    private val sectionJson = Json { ignoreUnknownKeys = true }

    private fun entityFromPack(pack: LanguagePack): LanguagePackEntity {
        // Sections serialized as JSON: {section: {id: value}} via kotlinx.serialization.
        val strings = pack.strings
        val json = sectionJson.encodeToString(
            kotlinx.serialization.builtins.MapSerializer(
                kotlinx.serialization.builtins.serializer<String>(),
                kotlinx.serialization.builtins.MapSerializer(
                    kotlinx.serialization.builtins.serializer<String>(),
                    kotlinx.serialization.builtins.serializer<String>(),
                ),
            ),
            strings,
        )
        return LanguagePackEntity(
            code = pack.code,
            name = pack.name,
            nativeName = pack.nativeName,
            schemaVersion = pack.schemaVersion,
            baseLanguage = pack.baseLanguage,
            baseVersion = pack.baseVersion,
            direction = pack.direction.xmlValue,
            packJson = json,
        )
    }

    private fun packFromEntity(entity: LanguagePackEntity): LanguagePack {
        val strings = sectionJson.decodeFromString(
            kotlinx.serialization.builtins.MapSerializer(
                kotlinx.serialization.builtins.serializer<String>(),
                kotlinx.serialization.builtins.MapSerializer(
                    kotlinx.serialization.builtins.serializer<String>(),
                    kotlinx.serialization.builtins.serializer<String>(),
                ),
            ),
            entity.packJson,
        )
        return LanguagePack(
            schemaVersion = entity.schemaVersion,
            code = entity.code,
            name = entity.name,
            nativeName = entity.nativeName,
            baseLanguage = entity.baseLanguage,
            baseVersion = entity.baseVersion,
            direction = TextDirection.fromXml(entity.direction) ?: TextDirection.LTR,
            strings = strings,
        )
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    companion object {
        val BUILTIN_CODES = listOf("en-US", "pt-BR", "es-ES")

        /** Target locale for date/number formatting. */
        fun apiLocale(tag: String): Locale = runCatching { Locale.forLanguageTag(tag) }
            .getOrElse { Locale.US }
    }
}
