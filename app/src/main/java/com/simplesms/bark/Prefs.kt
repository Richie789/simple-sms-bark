package com.simplesms.bark

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ForwardLog(
    val timestamp: String,
    val sender: String,
    val preview: String,
    val success: Boolean,
    val statusText: String
)

object Prefs {
    private const val PREF_NAME = "simple_sms_bark_prefs"
    private const val KEY_ENABLED = "forwarding_enabled"
    private const val KEY_BARK_URL = "bark_url"
    private const val KEY_ONLY_CODE = "only_verification_code"
    private const val KEY_LOGS = "forward_logs"
    private const val MAX_LOGS = 20

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getBarkUrl(context: Context): String =
        prefs(context).getString(KEY_BARK_URL, "") ?: ""

    fun setBarkUrl(context: Context, url: String) {
        prefs(context).edit().putString(KEY_BARK_URL, url.trim()).apply()
    }

    fun isOnlyVerificationCode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONLY_CODE, true)

    fun setOnlyVerificationCode(context: Context, onlyCode: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONLY_CODE, onlyCode).apply()
    }

    @Synchronized
    fun addLog(
        context: Context,
        sender: String,
        body: String,
        success: Boolean,
        statusText: String
    ) {
        val current = getLogs(context).toMutableList()
        val timeStr = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val preview = body.replace("\n", " ").trim().let {
            if (it.length > 60) it.take(60) + "…" else it
        }
        current.add(
            0,
            ForwardLog(
                timestamp = timeStr,
                sender = sender.ifBlank { "未知号码" },
                preview = preview,
                success = success,
                statusText = statusText
            )
        )
        val trimmed = current.take(MAX_LOGS)
        val array = JSONArray()
        for (item in trimmed) {
            array.put(
                JSONObject().apply {
                    put("t", item.timestamp)
                    put("s", item.sender)
                    put("p", item.preview)
                    put("ok", item.success)
                    put("st", item.statusText)
                }
            )
        }
        prefs(context).edit().putString(KEY_LOGS, array.toString()).apply()
    }

    @Synchronized
    fun getLogs(context: Context): List<ForwardLog> {
        val raw = prefs(context).getString(KEY_LOGS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = ArrayList<ForwardLog>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    ForwardLog(
                        timestamp = obj.optString("t"),
                        sender = obj.optString("s"),
                        preview = obj.optString("p"),
                        success = obj.optBoolean("ok"),
                        statusText = obj.optString("st")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun clearLogs(context: Context) {
        prefs(context).edit().remove(KEY_LOGS).apply()
    }
}
