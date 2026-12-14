package com.josepilas.weather.feature.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.josepilas.weather.core.common.util.DateFormats
import com.josepilas.weather.core.database.dao.NotificationLogDao
import com.josepilas.weather.core.localization.LocalizationRepository.Companion.apiLocale
import com.josepilas.weather.core.localization.ui.LocalStrings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import javax.inject.Inject

/**
 * Alerts hub:
 *  - Forecast Tracking entry (the differentiating feature, full UI in feature:tracking)
 *  - notification history from Room
 *  - the "internal predictions are not official warnings" disclaimer.
 */
@HiltViewModel
class AlertsViewModel @Inject constructor(
    notificationLogDao: NotificationLogDao,
) : ViewModel() {
    val history = notificationLogDao.observeRecent(50)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun AlertsScreen(
    navController: NavController?,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val t = LocalStrings.current
    val history by viewModel.history.collectAsState()
    val locale = apiLocale(t.localeTag())

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(t.string("alerts", "title"), style = MaterialTheme.typography.headlineSmall)
        }
        // ------- Forecast Tracking entry card -------
        item {
            ListItem(
                headlineContent = { Text(t.string("tracking", "title")) },
                supportingContent = { Text(t.string("tracking", "subtitle")) },
                leadingContent = { Icon(Icons.Filled.TrackChanges, contentDescription = null) },
                modifier = Modifier.clickable { navController?.navigate("tracking") },
            )
        }
        item {
            Text(
                t.string("alerts", "official_disclaimer"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            HorizontalDivider()
            Text(
                t.string("alerts", "notification_history"),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (history.isEmpty()) {
            item { Text(t.string("alerts", "no_notifications_yet"), style = MaterialTheme.typography.bodyMedium) }
        } else {
            items(history, key = { it.id }) { entry ->
                ListItem(
                    headlineContent = { Text(entry.summary) },
                    supportingContent = {
                        Text(DateFormats.dateTime(Instant.ofEpochMilli(entry.postedAtMillis), java.time.ZoneId.systemDefault(), locale))
                    },
                )
            }
        }
    }
}
