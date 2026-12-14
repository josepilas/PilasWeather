package com.josepilas.weather.feature.maps

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.model.WeatherLocation
import com.josepilas.weather.core.localization.ui.LocalStrings
import com.josepilas.weather.data.repositories.locations.LocationsRepository
import com.josepilas.weather.data.repositories.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
import java.net.URL
import javax.inject.Inject

/**
 * Maps screen: OpenStreetMap base (osmdroid, no API key, no tracking) with a
 * live weather-radar overlay from RainViewer's public API (verified URL scheme).
 *
 * Cloud/wind/temperature layers are Phase 5 scope; the radar layer ships now
 * because the tile scheme was verified end-to-end.
 */
@HiltViewModel
class MapsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val locationsRepository: LocationsRepository,
) : ViewModel() {

    /** Center for the map: the currently selected location. */
    suspend fun currentCenter(): GeoPoint? {
        val id = settingsRepository.selectedLocationId.first() ?: return null
        val loc: WeatherLocation? = locationsRepository.byId(id)
        return loc?.let { GeoPoint(it.latitude, it.longitude) }
    }

    /** Latest radar frames; empty when the service is unreachable (graceful). */
    suspend fun loadRadar(): List<RainViewerFrames.Frame> = withContext(Dispatchers.IO) {
        RainViewerFrames.fetchFrames() ?: emptyList()
    }
}

/**
 * XYZ online tile source for one RainViewer radar frame. URL scheme (verified):
 *   {host}{path}/256/{z}/{x}/{y}/4/1_1.png
 */
class RainViewerRadarTileSource(
    private val framePrefix: String,
    private val frameTime: Long,
) : OnlineTileSourceBase(
    /* name   */ "RainViewer-$frameTime",
    /* minZoom*/ 0,
    /* maxZoom*/ 10,
    /* tileSize*/ 256,
    /* ext    */ ".png",
    /* base   */ arrayOf("tilecache.rainviewer.com"),
    /* copyright */ "© RainViewer",
    /* policy */ TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL,
    ),
) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        "$framePrefix/256/${MapTileIndex.getZoom(pMapTileIndex)}" +
            "/${MapTileIndex.getX(pMapTileIndex)}/${MapTileIndex.getY(pMapTileIndex)}/4/1_1.png"
}

@Composable
fun MapsScreen(viewModel: MapsViewModel = hiltViewModel()) {
    val t = LocalStrings.current

    // osmdroid requires a user-agent before any tile fetch; fixed app UA, no IDs.
    DisposableEffect(Unit) {
        Configuration.getInstance().userAgentValue = "PilasWeather/0.1 (open-source weather app)"
        Configuration.getInstance().userAgentHttpHeader = "User-Agent"
        onDispose { }
    }

    val context = LocalContext.current
    var frames by remember { mutableStateOf<List<RainViewerFrames.Frame>>(emptyList()) }
    var center by remember { mutableStateOf<GeoPoint?>(null) }
    var mapRef by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(Unit) {
        center = viewModel.currentCenter()
        frames = viewModel.loadRadar()
    }

    // Refresh the overlay whenever a newer frame list arrives.
    LaunchedEffect(frames) {
        val map = mapRef ?: return@LaunchedEffect
        val latest = frames.lastOrNull() ?: return@LaunchedEffect
        val source = RainViewerRadarTileSource(latest.tileUrlPrefix, latest.time)
        // Replace the previous radar overlay (identified by our marker subclass).
        map.overlays.removeAll { it is RadarTilesOverlay }
        val provider = org.osmdroid.tileprovider.MapTileProviderBasic(context, source)
        map.overlays.add(RadarTilesOverlay(provider, context))
        map.invalidate()
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            t.string("maps", "title"),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(7.5)
                        center?.let { controller.setCenter(it) }
                        mapRef = this
                    }
                },
                update = { map -> center?.let { if (map.mapCenter != it) map.controller.setCenter(it) } },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            t.string("maps", "attribution_osm") + " · RainViewer",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(8.dp),
        )
    }
}

/** Marker subclass so we can remove only OUR radar overlay on refresh. */
private class RadarTilesOverlay(
    provider: org.osmdroid.tileprovider.MapTileProviderBase,
    context: android.content.Context,
) : TilesOverlay(provider, context)
