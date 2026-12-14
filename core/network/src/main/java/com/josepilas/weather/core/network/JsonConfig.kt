package com.josepilas.weather.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * JSON configuration shared across the network layer.
 *
 * `ignoreUnknownKeys` keeps parsing resilient when the provider adds fields;
 * `explicitNulls = false` lets Open-Meteo omit fields (it does, frequently).
 */
val pilasJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

/**
 * Open-Meteo returns its bulk variables as *parallel arrays*:
 *   "time": [...], "temperature_2m": [...], ...
 * This helper walks those arrays by index safely.
 */
class ParallelArrays(val element: JsonElement) {

    private val obj = element.jsonObject

    fun array(name: String): List<JsonElement>? =
        (obj[name] as? JsonArray)?.let { list -> list.map { it as JsonElement } }

    fun sizeOf(name: String): Int = array(name)?.size ?: 0

    fun stringAt(name: String, i: Int): String? =
        array(name)?.getOrNull(i)?.jsonPrimitive?.contentOrNull

    fun doubleAt(name: String, i: Int): Double? =
        array(name)?.getOrNull(i)?.jsonPrimitive?.doubleOrNull

    fun intAt(name: String, i: Int): Int? =
        array(name)?.getOrNull(i)?.jsonPrimitive?.intOrNull

    fun boolAt(name: String, i: Int): Boolean? =
        array(name)?.getOrNull(i)?.jsonPrimitive?.jsonObject?.let { null }
            ?: array(name)?.getOrNull(i)?.jsonPrimitive?.booleanOrNull
}

/** Convenience accessor for `is_day`-style int flags stored as primitives. */
fun ParallelArrays.intFlagAt(name: String, i: Int): Boolean =
    intAt(name, i) == 1
