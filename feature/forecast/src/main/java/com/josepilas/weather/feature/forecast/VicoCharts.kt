package com.josepilas.weather.feature.forecast

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.core.cartesian.data.LineCartesianLayerModel
import com.josepilas.weather.core.common.model.HourlyForecast
import com.josepilas.weather.core.common.model.UnitConverter
import com.josepilas.weather.core.common.model.Units
import com.josepilas.weather.core.localization.engine.LocalizationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Vico chart wrappers for the Forecast screen (Vico 2.1.0 API).
 * Interactive (pinch-zoom + pan via VicoZoomState), Material-themed, with a
 * default marker for value readout. Data flows in through the shared
 * CartesianChartModelProducer so layers stay cheap on modest devices.
 */
object VicoCharts {

    @Composable
    fun temperatureChart(hours: List<HourlyForecast>, unit: Units.Temperature) {
        val values = hours.mapNotNull { h ->
            h.temperatureC?.let { UnitConverter.temperatureCelsiusTo(it, unit).roundToInt() }
        }
        if (values.isEmpty()) return NoDataText()
        LineChart(values)
    }

    @Composable
    fun precipitationChart(hours: List<HourlyForecast>) {
        // mm/h amounts per hour; absent values are real zeros (no rain), not unknowns.
        val values = hours.map { (it.precipitationMm ?: 0.0).let { v -> (v * 10).roundToInt() / 10.0 } }
        ColumnChart(values)
    }

    @Composable
    fun windChart(hours: List<HourlyForecast>, unit: Units.WindSpeed, t: LocalizationEngine) {
        val values = hours.mapNotNull { it.windSpeedKmh?.let { v -> UnitConverter.windKmhTo(v, unit) } }
        if (values.isEmpty()) return NoDataText()
        LineChart(values)
    }

    @Composable
    fun humidityChart(hours: List<HourlyForecast>) {
        val nonNull = hours.mapNotNull { it.humidityPercent }
        if (nonNull.isEmpty()) return NoDataText()
        LineChart(nonNull)
    }

    // ------------------------------------------------------------------

    @Composable
    private fun LineChart(values: List<Number>) {
        val producer = remember { CartesianChartModelProducer() }
        LaunchedEffect(values) {
            withContext(Dispatchers.Default) {
                producer.runTransaction {
                    add(LineCartesianLayerModel.partial { series(y = values) })
                }
            }
        }
        ChartHost(producer, lineLayer = true)
    }

    @Composable
    private fun ColumnChart(values: List<Number>) {
        val producer = remember { CartesianChartModelProducer() }
        LaunchedEffect(values) {
            withContext(Dispatchers.Default) {
                producer.runTransaction {
                    add(ColumnCartesianLayerModel.partial { series(y = values) })
                }
            }
        }
        ChartHost(producer, lineLayer = false)
    }

    @Composable
    private fun ChartHost(producer: CartesianChartModelProducer, lineLayer: Boolean) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                if (lineLayer) {
                    rememberLineCartesianLayer()
                } else {
                    rememberColumnCartesianLayer()
                },
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = HorizontalAxis.rememberBottom(),
                marker = rememberDefaultCartesianMarker(label = rememberTextComponent()),
            ),
            modelProducer = producer,
            modifier = Modifier.fillMaxWidth().height(200.dp),
            zoomState = rememberVicoZoomState(zoomEnabled = true),
        )
    }

    @Composable
    private fun NoDataText() {
        Text(
            "—",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
        )
    }
}
