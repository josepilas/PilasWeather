package com.josepilas.weather.widgets.shared

import android.content.Context
import androidx.room.Room
import com.josepilas.weather.core.common.model.WeatherBundle
import com.josepilas.weather.core.database.PilasDatabase
import com.josepilas.weather.core.database.entity.LanguagePackEntity
import com.josepilas.weather.core.database.entity.LocationEntity
import com.josepilas.weather.core.localization.model.LanguagePack
import com.josepilas.weather.core.localization.model.TextDirection
import com.josepilas.weather.data.serialization.WeatherBundleDto
import com.josepilas.weather.data.serialization.toBundle
import com.josepilas.weather.core.network.pilasJson
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Widgets cannot Hilt-inject (they render in the launcher's context space), so
 * they open the SAME Room database through a process-wide singleton. Room's
 * file locking makes concurrent access with the app safe.
 */
object WidgetDb {

    @Volatile
    private var instance: PilasDatabase? = null

    fun get(context: Context): PilasDatabase =
        instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PilasDatabase::class.java,
                PilasDatabase.DB_NAME,
            ).build().also { instance = it }
        }
}

/** JSON codec for the cached bundle (same DTO as the app). */
object WidgetCacheCodec {
    fun decode(json: String, location: LocationEntity): WeatherBundle? = runCatching {
        pilasJson.decodeFromString(WeatherBundleDto.serializer(), json).toBundle().let {
            it.copy(
                location = com.josepilas.weather.core.common.model.WeatherLocation(
                    id = location.id,
                    name = location.name,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = location.timezone,
                    countryCode = location.countryCode,
                    admin1 = location.admin1,
                    countryName = location.countryName,
                ),
            )
        }
    }.getOrNull()
}

/** LanguagePackEntity -> LanguagePack without Hilt (widgets). */
object WidgetPackCodec {
    private val mapSerializer = MapSerializer(
        String.serializer(),
        MapSerializer(String.serializer(), String.serializer()),
    )
    private val json = pilasJson

    fun fromEntity(entity: LanguagePackEntity): LanguagePack = LanguagePack(
        schemaVersion = entity.schemaVersion,
        code = entity.code,
        name = entity.name,
        nativeName = entity.nativeName,
        baseLanguage = entity.baseLanguage,
        baseVersion = entity.baseVersion,
        direction = TextDirection.fromXml(entity.direction) ?: TextDirection.LTR,
        strings = json.decodeFromString(mapSerializer, entity.packJson),
    )
}
