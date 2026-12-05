package com.lotoproba.app.data.sync

import android.content.Context
import android.content.SharedPreferences
import com.lotoproba.app.data.network.SampleDataGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SyncStatusSnapshot(
    val dailySyncEnabled: Boolean,
    val syncNotificationsEnabled: Boolean,
    val activeSourceId: String,
    val lastSyncTimestamp: Long,
    val lastSyncStatus: String
) {
    fun formatLastSyncDisplay(): String {
        if (lastSyncTimestamp <= 0L) {
            return if (lastSyncStatus.isNotBlank()) {
                "Dernière synchro : $lastSyncStatus"
            } else {
                "Dernière synchro : jamais effectuée"
            }
        }
        val sdf = SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.FRANCE)
        val formattedDate = sdf.format(Date(lastSyncTimestamp))
        val statusSuffix = if (lastSyncStatus.isNotBlank()) " — $lastSyncStatus" else ""
        return "Dernière synchro : $formattedDate$statusSuffix"
    }
}

class SyncPreferences(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun isDailySyncEnabled(): Boolean = prefs.getBoolean(KEY_DAILY_SYNC_ENABLED, true)

    fun setDailySyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_SYNC_ENABLED, enabled).apply()
    }

    fun isSyncNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_SYNC_NOTIFICATIONS_ENABLED, false)

    fun setSyncNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    fun getActiveSourceId(): String = prefs.getString(KEY_ACTIVE_SOURCE_ID, DEFAULT_SOURCE_ID)
        ?.takeIf { it.isNotBlank() }
        ?: DEFAULT_SOURCE_ID

    fun setActiveSourceId(sourceId: String) {
        if (sourceId.isNotBlank()) {
            prefs.edit().putString(KEY_ACTIVE_SOURCE_ID, sourceId).apply()
        }
    }

    fun hasSeededDefaultWebSource(): Boolean =
        prefs.getBoolean(KEY_DEFAULT_WEB_SOURCE_SEEDED, false)

    fun setDefaultWebSourceSeeded(seeded: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_WEB_SOURCE_SEEDED, seeded).apply()
    }

    fun hasCleanedFakePropositions(): Boolean =
        prefs.getBoolean(KEY_FAKE_PROPOSITIONS_CLEANED, false)

    fun setFakePropositionsCleaned(cleaned: Boolean) {
        prefs.edit().putBoolean(KEY_FAKE_PROPOSITIONS_CLEANED, cleaned).apply()
    }

    fun getWeightRecent(): Float = prefs.getFloat(KEY_WEIGHT_RECENT, 40f)

    fun getWeightGlobal(): Float = prefs.getFloat(KEY_WEIGHT_GLOBAL, 30f)

    fun getWeightGap(): Float = prefs.getFloat(KEY_WEIGHT_GAP, 30f)

    fun setWeights(recent: Float, global: Float, gap: Float) {
        prefs.edit()
            .putFloat(KEY_WEIGHT_RECENT, recent)
            .putFloat(KEY_WEIGHT_GLOBAL, global)
            .putFloat(KEY_WEIGHT_GAP, gap)
            .apply()
    }

    fun getLastSyncTimestamp(): Long = prefs.getLong(KEY_LAST_SYNC_TIMESTAMP, 0L)

    fun shouldAutoSyncOnStartup(
        nowMs: Long = System.currentTimeMillis(),
        thresholdMs: Long = STARTUP_SYNC_INTERVAL_MS
    ): Boolean {
        val lastSync = getLastSyncTimestamp()
        if (lastSync <= 0L) return true
        return (nowMs - lastSync) >= thresholdMs
    }

    fun recordSyncResult(timestamp: Long, status: String) {
        prefs.edit()
            .putLong(KEY_LAST_SYNC_TIMESTAMP, timestamp)
            .putString(KEY_LAST_SYNC_STATUS, status)
            .apply()
    }

    fun getSnapshot(): SyncStatusSnapshot = SyncStatusSnapshot(
        dailySyncEnabled = isDailySyncEnabled(),
        syncNotificationsEnabled = isSyncNotificationsEnabled(),
        activeSourceId = getActiveSourceId(),
        lastSyncTimestamp = prefs.getLong(KEY_LAST_SYNC_TIMESTAMP, 0L),
        lastSyncStatus = prefs.getString(KEY_LAST_SYNC_STATUS, "") ?: ""
    )

    companion object {
        private const val PREFS_NAME = "lotoproba_sync_prefs"
        private const val KEY_DAILY_SYNC_ENABLED = "daily_sync_enabled"
        private const val KEY_SYNC_NOTIFICATIONS_ENABLED = "sync_notifications_enabled"
        private const val KEY_ACTIVE_SOURCE_ID = "active_source_id"
        private const val KEY_DEFAULT_WEB_SOURCE_SEEDED = "default_web_source_seeded"
        private const val KEY_FAKE_PROPOSITIONS_CLEANED = "fake_propositions_cleaned"
        private const val KEY_WEIGHT_RECENT = "weight_recent"
        private const val KEY_WEIGHT_GLOBAL = "weight_global"
        private const val KEY_WEIGHT_GAP = "weight_gap"
        private const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"
        private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
        const val STARTUP_SYNC_INTERVAL_MS = 12L * 60L * 60L * 1000L
        const val DEFAULT_SOURCE_ID = SampleDataGenerator.DEFAULT_WEB_SOURCE_ID
    }
}
