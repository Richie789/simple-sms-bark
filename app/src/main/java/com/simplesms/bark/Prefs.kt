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
    private const val KEY_LEGACY_BARK_URL = "bark_url"
    private const val KEY_SIM1_BARK_URLS = "sim1_bark_urls"
    private const val KEY_SIM2_BARK_URLS = "sim2_bark_urls"
    private const val KEY_SIM1_LABEL = "sim1_label"
    private const val KEY_SIM2_LABEL = "sim2_label"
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

    /**
     * 获取指定卡槽（1 = 卡1，2 = 卡2）配置的 Bark 地址文本（支持多行）。
     * 自动兼容 v1.0.0 的旧单卡 bark_url 配置并迁移到卡 1。
     */
    fun getSimBarkUrls(context: Context, slotNumber: Int): String {
        val p = prefs(context)
        if (slotNumber == 1) {
            if (!p.contains(KEY_SIM1_BARK_URLS) && p.contains(KEY_LEGACY_BARK_URL)) {
                val legacy = p.getString(KEY_LEGACY_BARK_URL, "").orEmpty().trim()
                if (legacy.isNotEmpty()) {
                    p.edit().putString(KEY_SIM1_BARK_URLS, legacy).apply()
                    return legacy
                }
            }
            return p.getString(KEY_SIM1_BARK_URLS, "").orEmpty()
        }
        return p.getString(KEY_SIM2_BARK_URLS, "").orEmpty()
    }

    fun setSimBarkUrls(context: Context, slotNumber: Int, urlsText: String) {
        val key = if (slotNumber == 1) KEY_SIM1_BARK_URLS else KEY_SIM2_BARK_URLS
        prefs(context).edit().putString(key, urlsText.trim()).apply()
    }

    fun getSimLabel(context: Context, slotNumber: Int): String {
        val key = if (slotNumber == 1) KEY_SIM1_LABEL else KEY_SIM2_LABEL
        return prefs(context).getString(key, "").orEmpty()
    }

    fun setSimLabel(context: Context, slotNumber: Int, label: String) {
        val key = if (slotNumber == 1) KEY_SIM1_LABEL else KEY_SIM2_LABEL
        prefs(context).edit().putString(key, label.trim()).apply()
    }

    fun hasAnyValidBarkTarget(context: Context): Boolean {
        val sim1 = BarkUrlParser.parseMultiple(getSimBarkUrls(context, 1)).validTargets
        val sim2 = BarkUrlParser.parseMultiple(getSimBarkUrls(context, 2)).validTargets
        return sim1.isNotEmpty() || sim2.isNotEmpty()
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
