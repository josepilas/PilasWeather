package com.josepilas.weather.app

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import com.josepilas.weather.core.notifications.SyncSchedulerBridge
import com.josepilas.weather.tracking.WeatherNotifier
import com.josepilas.weather.widgets.compact.CompactWidget
import com.josepilas.weather.widgets.detailed.DetailedWidget
import com.josepilas.weather.widgets.horizontal.HorizontalWidget
import com.josepilas.weather.widgets.minimalist.MinimalistWidget
import com.josepilas.weather.widgets.shared.WidgetRefresher
import com.josepilas.weather.widgets.shared.WidgetUpdater
import com.josepilas.weather.widgets.shared.WeatherSyncSchedulerImpl
import com.josepilas.weather.widgets.tracking.TrackingWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * App-level wiring executed at process start:
 *  - registers the repository-backed cache refresher used by widget sync,
 *  - registers the WorkManager scheduler behind the boot receiver bridge,
 *  - creates notification channels (localized once the engine is ready),
 *  - starts the periodic background sync.
 */
class AppBootstrap @Inject constructor(
    private val weatherRepository: com.josepilas.weather.data.repositories.weather.WeatherRepository,
    private val notifier: WeatherNotifier,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun onAppCreated(app: Application) {
        WidgetRefresher.impl = com.josepilas.weather.widgets.shared.RepositoryRefresher(weatherRepository)
        WidgetUpdater.impl = object : WidgetUpdater.Updater {
            override suspend fun updateAll(context: Context) {
                listOf(
                    CompactWidget(),
                    HorizontalWidget(),
                    DetailedWidget(),
                    MinimalistWidget(),
                    TrackingWidget(),
                ).forEach { widget ->
                    runCatching { widget.updateAll(context) }
                }
            }
        }
        SyncSchedulerBridge.impl = WeatherSyncSchedulerImpl
        scope.launch { notifier.ensureChannels() }
        WeatherSyncSchedulerImpl.schedulePeriodic(app)
    }
}
