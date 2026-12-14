package com.josepilas.weather.app

import android.app.Application
import com.josepilas.weather.core.notifications.SyncSchedulerBridge
import com.josepilas.weather.core.notifications.WeatherNotifier
import com.josepilas.weather.widgets.shared.WidgetRefresher
import com.josepilas.weather.widgets.shared.WeatherSyncSchedulerImpl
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
        SyncSchedulerBridge.impl = WeatherSyncSchedulerImpl()
        scope.launch { notifier.ensureChannels() }
        WeatherSyncSchedulerImpl().schedulePeriodic(app)
    }
}
