package com.lotoproba.app.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object DailySyncScheduler {

    const val UNIQUE_WORK_NAME = "lotoproba_daily_sync_work"

    fun ensureScheduled(context: Context) {
        val prefs = SyncPreferences(context)
        if (prefs.isDailySyncEnabled()) {
            scheduleDailySync(context)
        }
    }

    fun setDailySyncEnabled(context: Context, enabled: Boolean) {
        val prefs = SyncPreferences(context)
        prefs.setDailySyncEnabled(enabled)
        if (enabled) {
            scheduleDailySync(context)
        } else {
            cancelDailySync(context)
        }
    }

    fun scheduleDailySync(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<DailySyncWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun cancelDailySync(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
