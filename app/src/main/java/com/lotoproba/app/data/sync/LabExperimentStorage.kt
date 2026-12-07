package com.lotoproba.app.data.sync

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LabExperimentRecord(
    val timestamp: Long,
    val dateLabel: String,
    val drawCount: Int,
    val auc: Double,
    val top5Mean: Double,
    val verdict: String
)

/**
 * Stocke localement dans SharedPreferences les 20 derniers essais du Laboratoire IA.
 */
class LabExperimentStorage(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadHistory(): List<LabExperimentRecord> {
        val raw = prefs.getString(KEY_EXPERIMENTS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LabExperimentRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    LabExperimentRecord(
                        timestamp = obj.optLong("timestamp", 0L),
                        dateLabel = obj.optString("dateLabel", ""),
                        drawCount = obj.optInt("drawCount", 0),
                        auc = obj.optDouble("auc", 0.5),
                        top5Mean = obj.optDouble("top5Mean", 0.0),
                        verdict = obj.optString("verdict", "")
                    )
                )
            }
            list.take(MAX_HISTORY_ITEMS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun appendExperiment(
        drawCount: Int,
        auc: Double,
        top5Mean: Double,
        verdict: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<LabExperimentRecord> {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
        val record = LabExperimentRecord(
            timestamp = nowMs,
            dateLabel = sdf.format(Date(nowMs)),
            drawCount = drawCount,
            auc = auc,
            top5Mean = top5Mean,
            verdict = verdict
        )
        val updated = (listOf(record) + loadHistory()).take(MAX_HISTORY_ITEMS)
        val arr = JSONArray()
        for (item in updated) {
            arr.put(
                JSONObject().apply {
                    put("timestamp", item.timestamp)
                    put("dateLabel", item.dateLabel)
                    put("drawCount", item.drawCount)
                    put("auc", item.auc)
                    put("top5Mean", item.top5Mean)
                    put("verdict", item.verdict)
                }
            )
        }
        prefs.edit().putString(KEY_EXPERIMENTS_JSON, arr.toString()).apply()
        return updated
    }

    fun clearHistory(): List<LabExperimentRecord> {
        prefs.edit().remove(KEY_EXPERIMENTS_JSON).apply()
        return emptyList()
    }

    companion object {
        private const val PREFS_NAME = "lotoproba_lab_prefs"
        private const val KEY_EXPERIMENTS_JSON = "lab_experiment_history"
        const val MAX_HISTORY_ITEMS = 20
    }
}
