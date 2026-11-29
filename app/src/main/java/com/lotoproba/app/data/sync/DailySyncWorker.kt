package com.lotoproba.app.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lotoproba.app.MainActivity
import com.lotoproba.app.R
import com.lotoproba.app.data.db.LotoDatabase
import com.lotoproba.app.data.network.SampleDataGenerator
import com.lotoproba.app.data.repository.LotoRepository

class DailySyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val syncPrefs = SyncPreferences(applicationContext)
        if (!syncPrefs.isDailySyncEnabled()) {
            return Result.success()
        }

        val dao = LotoDatabase.getDatabase(applicationContext).lotoDao()
        val repository = LotoRepository(lotoDao = dao, appContext = applicationContext)
        repository.initializeIfEmpty(applicationContext)

        val activeSourceId = syncPrefs.getActiveSourceId()
        val targetSource = dao.getSourceById(activeSourceId)
            ?: dao.getSourceById(SampleDataGenerator.DEFAULT_WEB_SOURCE_ID)
            ?: dao.getAllSourcesOnce().firstOrNull()
            ?: return Result.success()

        val countBefore = dao.getDrawsBySource(targetSource.id).size
        val refreshResult = repository.refreshFromWebUrl(targetSource, applicationContext)

        return refreshResult.fold(
            onSuccess = {
                val countAfter = dao.getDrawsBySource(targetSource.id).size
                val newlyImported = (countAfter - countBefore).coerceAtLeast(0)
                val statusText = if (newlyImported > 0) {
                    "$newlyImported nouveau(x) tirage(s) importé(s)"
                } else {
                    "À jour (${countAfter} tirages)"
                }
                syncPrefs.recordSyncResult(System.currentTimeMillis(), statusText)

                if (newlyImported > 0 && syncPrefs.isSyncNotificationsEnabled()) {
                    showDiscreetSyncNotification(
                        context = applicationContext,
                        sourceName = targetSource.name,
                        newlyImported = newlyImported
                    )
                }
                Result.success()
            },
            onFailure = { error ->
                val reason = error.message?.take(120) ?: "Hors ligne / erreur réseau"
                syncPrefs.recordSyncResult(
                    System.currentTimeMillis(),
                    "Échec ($reason) — données locales conservées"
                )
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        )
    }

    private fun showDiscreetSyncNotification(
        context: Context,
        sourceName: String,
        newlyImported: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Synchronisation des tirages",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notifications discrètes lorsque de nouveaux tirages sont importés."
        }
        manager.createNotificationChannel(channel)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LotoProba — Nouveaux tirages")
            .setContentText("$newlyImported nouveau(x) tirage(s) importé(s) ($sourceName).")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "loto_daily_sync_channel"
        private const val NOTIFICATION_ID = 1042
    }
}
