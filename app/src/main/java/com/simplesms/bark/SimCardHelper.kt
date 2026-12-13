package com.simplesms.bark

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

/**
 * 双卡（SIM 1 / SIM 2）信息读取与短信归属卡槽识别工具。
 */
object SimCardHelper {

    data class SimSlotInfo(
        val slotNumber: Int, // 1 = 卡1, 2 = 卡2
        val subscriptionId: Int,
        val carrierName: String,
        val phoneNumber: String
    ) {
        fun summaryText(): String {
            val parts = listOfNotNull(
                carrierName.takeIf { it.isNotBlank() },
                phoneNumber.takeIf { it.isNotBlank() }
            )
            return if (parts.isEmpty()) "已插卡（未读到号码）" else parts.joinToString(" · ")
        }
    }

    data class ResolvedSim(
        val slotNumber: Int, // 1 或 2
        val detectedInfo: SimSlotInfo?
    )

    fun hasPhonePermission(context: Context): Boolean {
        val stateOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!stateOk) return false

        // Android 11+ 读取本机号码建议同时具备 READ_PHONE_NUMBERS，若系统仅授了 READ_PHONE_STATE 也可读取卡槽与运营商
        return true
    }

    fun hasPhoneNumbersPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_NUMBERS
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun getActiveSimCards(context: Context): Map<Int, SimSlotInfo> {
        if (!hasPhonePermission(context)) return emptyMap()
        return try {
            val subManager = context.getSystemService(SubscriptionManager::class.java)
                ?: return emptyMap()
            val list: List<SubscriptionInfo> = subManager.activeSubscriptionInfoList.orEmpty()
            val result = LinkedHashMap<Int, SimSlotInfo>()
            for (info in list) {
                val slotNumber = info.simSlotIndex + 1
                if (slotNumber !in 1..2) continue
                val carrier = (info.displayName ?: info.carrierName ?: "").toString().trim()
                val phone = readPhoneNumberSafe(context, subManager, info)
                result[slotNumber] = SimSlotInfo(
                    slotNumber = slotNumber,
                    subscriptionId = info.subscriptionId,
                    carrierName = carrier,
                    phoneNumber = phone
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun readPhoneNumberSafe(
        context: Context,
        subManager: SubscriptionManager,
        info: SubscriptionInfo
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (hasPhoneNumbersPermission(context)) {
                try {
                    val num = subManager.getPhoneNumber(info.subscriptionId).trim()
                    if (num.isNotBlank()) return num
                } catch (_: Exception) {
                }
            }
        }
        return try {
            (info.number ?: "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * 从 SMS_RECEIVED 广播 Intent 中识别该短信属于卡 1 还是卡 2。
     */
    fun resolveSimFromIntent(context: Context, intent: Intent): ResolvedSim {
        val activeSims = getActiveSimCards(context)
        val extras = intent.extras

        if (extras != null) {
            // 1. 优先通过 subscriptionId 匹配 SubscriptionManager（最准确）
            val subIdKeys = listOf(
                "subscription",
                SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
                "android.telephony.extra.SUBSCRIPTION_INDEX",
                "sub_id"
            )
            for (key in subIdKeys) {
                if (extras.containsKey(key)) {
                    val subId = extras.getInt(key, -1)
                    if (subId > 0) {
                        val matched = activeSims.values.firstOrNull { it.subscriptionId == subId }
                        if (matched != null) {
                            return ResolvedSim(matched.slotNumber, matched)
                        }
                    }
                }
            }

            // 2. 兜底读取厂商广播中的 slot / simId / phone（通常 0 表示卡1，1 表示卡2）
            val slotKeys = listOf(
                "slot",
                "simId",
                "simSlot",
                "phone",
                "com.android.phone.extra.slot",
                "slot_id"
            )
            for (key in slotKeys) {
                if (extras.containsKey(key)) {
                    val rawSlot = extras.getInt(key, -1)
                    if (rawSlot == 0 || rawSlot == 1) {
                        val slotNumber = rawSlot + 1
                        return ResolvedSim(slotNumber, activeSims[slotNumber])
                    }
                }
            }
        }

        // 3. 兜底：若只插了一张卡，则归属该卡；否则默认卡 1
        if (activeSims.size == 1) {
            val only = activeSims.values.first()
            return ResolvedSim(only.slotNumber, only)
        }
        return ResolvedSim(1, activeSims[1])
    }

    /**
     * 构建展示在 iPhone 推送中的卡标识，例如：
     * - "卡1 · 13800138000"
     * - "卡2 · 中国联通"
     * - "卡1"
     */
    fun buildSimDisplayTag(
        slotNumber: Int,
        customLabel: String,
        detectedInfo: SimSlotInfo?
    ): String {
        val base = "卡$slotNumber"
        val custom = customLabel.trim()
        if (custom.isNotBlank()) {
            return "$base · $custom"
        }
        if (detectedInfo != null) {
            if (detectedInfo.phoneNumber.isNotBlank()) {
                return "$base · ${detectedInfo.phoneNumber}"
            }
            if (detectedInfo.carrierName.isNotBlank()) {
                return "$base · ${detectedInfo.carrierName}"
            }
        }
        return base
    }
}
