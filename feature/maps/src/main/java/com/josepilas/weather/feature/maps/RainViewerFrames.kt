package com.josepilas.weather.feature.maps

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URL

/**
 * RainViewer public radar API client.
 *
 * GET https://api.rainviewer.com/public/weather-maps.json returns:
 *   { "host": "https://tilecache.rainviewer.com",
 *     "radar": { "past": [ {"time": 1699999999, "path": "/v2/radar/..."}, ... ] } }
 *
 * Tiles: {host}{path}/{size}/{z}/{x}/{y}/{color}/{options}.png
 */
object RainViewerFrames {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class RadarFrame(val time: Long, val path: String)

    @Serializable
    data class Radar(val past: List<RadarFrame> = emptyList(), val nowcast: List<RadarFrame> = emptyList())

    @Serializable
    data class WeatherMaps(
        val version: String? = null,
        val generated: Long? = null,
        val host: String,
        val radar: Radar = Radar(),
    )

    data class Frame(val time: Long, val tileUrlPrefix: String)

    /**
     * Fetch the latest frame list. Null when the service is unreachable —
     * the map simply shows no overlay then (graceful degradation).
     */
    fun fetchFrames(): List<Frame>? = runCatching {
        val maps = json.decodeFromString<WeatherMaps>(
            URL("https://api.rainviewer.com/public/weather-maps.json").readText(),
        )
        maps.radar.past.map { frame ->
            Frame(frame.time, "${maps.host}${frame.path}")
        }
    }.getOrNull()

    /** Build the tile URL template for a frame. */
    fun tileUrl(prefix: String, z: Int, x: Int, y: Int): String =
        "$prefix/256/$z/$x/$y/4/1_1.png" // 256px, color scheme 4, smooth+snow options
}
