package com.josepilas.weather.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms the periodic sync after boot or app update.
 *
 * The concrete scheduling lives behind [SyncSchedulerBridge], registered by the
 * app at process start (core:notifications cannot depend on widget modules —
 * the dependency direction is widgets -> core).
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        SyncSchedulerBridge.impl?.schedulePeriodic(context)
    }
}

/**
 * Bridge so core:notifications can trigger scheduling implemented in a higher
 * module (app / widgets) without a circular Gradle dependency.
 */
object SyncSchedulerBridge {
    interface Scheduler {
        fun schedulePeriodic(context: Context, intervalMinutes: Long = 120L)
        fun cancel(context: Context)
    }

    @Volatile
    var impl: Scheduler? = null
}
