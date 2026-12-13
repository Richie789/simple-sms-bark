package com.simplesms.bark

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class BarkTarget(
    val id: String,
    val name: String,
    val rawUrl: String
) {
    fun displayTitle(index: Int): String =
        name.trim().ifBlank { "iPhone 设备 ${index + 1}" }
}

data class ForwardLog(
    val timestamp: String,
    val slotNumber: Int, // 1 或 2，0 表示未知
    val sender: String,
    val senderNumber: String,
    val preview: String,
    val success: Boolean,
    val statusText: String
)

object Prefs {
    private const val PREF_NAME = "simple_sms_bark_prefs"
    private const val KEY_ENABLED = "forwarding_enabled"
    private const val KEY_LEGACY_BARK_URL = "bark_url"
    private const val KEY_LEGACY_SIM1_URLS = "sim1_bark_urls"
    private const val KEY_LEGACY_SIM2_URLS = "sim2_bark_urls"
    private const val KEY_SIM1_TARGETS = "sim1_bark_targets_json"
    private const val KEY_SIM2_TARGETS = "sim2_bark_targets_json"
    private const val KEY_SIM1_LABEL = "sim1_label"
    private const val KEY_SIM2_LABEL = "sim2_label"
    private const val KEY_ONLY_CODE = "only_verification_code"
    private const val KEY_LOGS = "forward_logs"
    private const val MAX_LOGS = 50

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /**
     * 获取指定卡槽（1 或 2）的 Bark 设备列表。
     * 自动兼容迁移 v1.0.0（单行 bark_url）和 v1.1.0（多行 simX_bark_urls）的旧数据。
     */
    @Synchronized
    fun getSimBarkTargets(context: Context, slotNumber: Int): List<BarkTarget> {
        val p = prefs(context)
        val jsonKey = if (slotNumber == 1) KEY_SIM1_TARGETS else KEY_SIM2_TARGETS

        if (!p.contains(jsonKey)) {
            val legacyRaw = when (slotNumber) {
                1 -> p.getString(KEY_LEGACY_SIM1_URLS, null)
                    ?: p.getString(KEY_LEGACY_BARK_URL, null)
                else -> p.getString(KEY_LEGACY_SIM2_URLS, null)
            }.orEmpty().trim()

            if (legacyRaw.isNotEmpty()) {
                val parsed = BarkUrlParser.parseMultiple(legacyRaw).validTargets
                if (parsed.isNotEmpty()) {
                    val migrated = parsed.mapIndexed { idx, item ->
                        BarkTarget(
                            id = UUID.randomUUID().toString(),
                            name = "iPhone ${idx + 1}",
                            rawUrl = item.baseUrl
                        )
                    }
                    saveSimBarkTargets(context, slotNumber, migrated)
                    return migrated
                }
            }
            return emptyList()
        }

        val raw = p.getString(jsonKey, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = ArrayList<BarkTarget>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    BarkTarget(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = obj.optString("name", ""),
                        rawUrl = obj.optString("url", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveSimBarkTargets(context: Context, slotNumber: Int, targets: List<BarkTarget>) {
        val jsonKey = if (slotNumber == 1) KEY_SIM1_TARGETS else KEY_SIM2_TARGETS
        val array = JSONArray()
        for (item in targets) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name.trim())
                    put("url", item.rawUrl.trim())
                }
            )
        }
        prefs(context).edit().putString(jsonKey, array.toString()).apply()
    }

    @Synchronized
    fun addSimBarkTarget(context: Context, slotNumber: Int, name: String, cleanUrl: String): BarkTarget {
        val current = getSimBarkTargets(context, slotNumber).toMutableList()
        val item = BarkTarget(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            rawUrl = cleanUrl.trim()
        )
        current.add(item)
        saveSimBarkTargets(context, slotNumber, current)
        return item
    }

    @Synchronized
    fun removeSimBarkTarget(context: Context, slotNumber: Int, targetId: String) {
        val updated = getSimBarkTargets(context, slotNumber).filterNot { it.id == targetId }
        saveSimBarkTargets(context, slotNumber, updated)
    }

    fun getValidParsedTargets(context: Context, slotNumber: Int): List<BarkUrlParser.ParseResult> {
        val targets = getSimBarkTargets(context, slotNumber)
        val dedup = LinkedHashMap<String, BarkUrlParser.ParseResult>()
        for (item in targets) {
            val parsed = BarkUrlParser.parse(item.rawUrl).getOrNull() ?: continue
            dedup[parsed.postUrl] = parsed
        }
        return dedup.values.toList()
    }

    fun hasAnyValidBarkTarget(context: Context): Boolean {
        return getValidParsedTargets(context, 1).isNotEmpty() ||
            getValidParsedTargets(context, 2).isNotEmpty()
    }

    fun getSimLabel(context: Context, slotNumber: Int): String {
        val key = if (slotNumber == 1) KEY_SIM1_LABEL else KEY_SIM2_LABEL
        return prefs(context).getString(key, "").orEmpty()
    }

    fun setSimLabel(context: Context, slotNumber: Int, label: String) {
        val key = if (slotNumber == 1) KEY_SIM1_LABEL else KEY_SIM2_LABEL
        prefs(context).edit().putString(key, label.trim()).apply()
    }

    fun isOnlyVerificationCode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONLY_CODE, true)

    fun setOnlyVerificationCode(context: Context, onlyCode: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONLY_CODE, onlyCode).apply()
    }

    @Synchronized
    fun addLog(
        context: Context,
        slotNumber: Int,
        sender: String,
        senderNumber: String,
        body: String,
        success: Boolean,
        statusText: String
    ) {
        val current = getLogs(context).toMutableList()
        val timeStr = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val preview = body.replace("\n", " ").trim().let {
            if (it.length > 80) it.take(80) + "…" else it
        }
        current.add(
            0,
            ForwardLog(
                timestamp = timeStr,
                slotNumber = slotNumber,
                sender = sender.ifBlank { "未知来源" },
                senderNumber = senderNumber.trim(),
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
                    put("slot", item.slotNumber)
                    put("s", item.sender)
                    put("num", item.senderNumber)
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
                var slot = obj.optInt("slot", 0)
                var sender = obj.optString("s")
                // 兼容旧版日志里 [卡1] / [卡2] 前缀
                if (slot == 0) {
                    if (sender.startsWith("[卡1]")) {
                        slot = 1
                        sender = sender.removePrefix("[卡1]").trim()
                    } else if (sender.startsWith("[卡2]")) {
                        slot = 2
                        sender = sender.removePrefix("[卡2]").trim()
                    }
                }
                list.add(
                    ForwardLog(
                        timestamp = obj.optString("t"),
                        slotNumber = slot,
                        sender = sender,
                        senderNumber = obj.optString("num", ""),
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
