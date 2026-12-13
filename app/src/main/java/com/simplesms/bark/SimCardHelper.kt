package com.simplesms.bark

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * 双卡（SIM 1 / SIM 2）信息读取与短信归属卡槽识别工具。
 * 结合 SubscriptionManager 与 TelephonyManager.getSimState 双层兜底，
 * 避免部分国产 ROM 隐藏号码或限制订阅列表时误报「未检测到插卡」。
 */
object SimCardHelper {

    data class SimSlotInfo(
        val slotNumber: Int, // 1 = 卡1, 2 = 卡2
        val subscriptionId: Int,
        val carrierName: String,
        val phoneNumber: String,
        val isInserted: Boolean = true
    ) {
        fun summaryText(): String {
            val parts = listOfNotNull(
                carrierName.takeIf { it.isNotBlank() },
                phoneNumber.takeIf { it.isNotBlank() }
            )
            return if (parts.isEmpty()) {
                "已插卡（系统未提供号码，可在下方自定义备注）"
            } else {
                parts.joinToString(" · ")
            }
        }
    }

    data class ResolvedSim(
        val slotNumber: Int, // 1 或 2
        val detectedInfo: SimSlotInfo?
    )

    fun hasPhonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPhoneNumbersPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_NUMBERS
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun getActiveSimCards(context: Context): Map<Int, SimSlotInfo> {
        val result = LinkedHashMap<Int, SimSlotInfo>()

        // 第 1 层：通过 SubscriptionManager 读取精确的卡槽、运营商和号码
        if (hasPhonePermission(context)) {
            try {
                val subManager = context.getSystemService(SubscriptionManager::class.java)
                val list: List<SubscriptionInfo> = subManager?.activeSubscriptionInfoList.orEmpty()
                for (info in list) {
                    val slotNumber = info.simSlotIndex + 1
                    if (slotNumber !in 1..2) continue
                    val carrier = (info.displayName ?: info.carrierName ?: "").toString().trim()
                    val phone = readPhoneNumberSafe(context, subManager, info)
                    result[slotNumber] = SimSlotInfo(
                        slotNumber = slotNumber,
                        subscriptionId = info.subscriptionId,
                        carrierName = carrier,
                        phoneNumber = phone,
                        isInserted = true
                    )
                }
            } catch (_: Exception) {
                // 忽略异常，继续走第 2 层 TelephonyManager 兜底
            }
        }

        // 第 2 层：使用 TelephonyManager.getSimState(slotIndex) 兜底检测物理插卡状态
        try {
            val tm = context.getSystemService(TelephonyManager::class.java)
            if (tm != null) {
                val slotCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    tm.activeModemCount.coerceIn(1, 2)
                } else {
                    @Suppress("DEPRECATION")
                    tm.phoneCount.coerceIn(1, 2)
                }

                for (slotIndex in 0 until slotCount) {
                    val slotNumber = slotIndex + 1
                    if (result.containsKey(slotNumber)) continue

                    val simState = try {
                        tm.getSimState(slotIndex)
                    } catch (_: Exception) {
                        TelephonyManager.SIM_STATE_UNKNOWN
                    }

                    val inserted = simState == TelephonyManager.SIM_STATE_READY ||
                        simState == TelephonyManager.SIM_STATE_PIN_REQUIRED ||
                        simState == TelephonyManager.SIM_STATE_PUK_REQUIRED ||
                        simState == TelephonyManager.SIM_STATE_NETWORK_LOCKED

                    if (inserted) {
                        val fallbackCarrier = if (slotNumber == 1) {
                            (tm.simOperatorName ?: tm.networkOperatorName ?: "").trim()
                        } else {
                            ""
                        }
                        result[slotNumber] = SimSlotInfo(
                            slotNumber = slotNumber,
                            subscriptionId = -1,
                            carrierName = fallbackCarrier,
                            phoneNumber = "",
                            isInserted = true
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        return result
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun readPhoneNumberSafe(
        context: Context,
        subManager: SubscriptionManager?,
        info: SubscriptionInfo
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && subManager != null) {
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

        if (activeSims.size == 1) {
            val only = activeSims.values.first()
            return ResolvedSim(only.slotNumber, only)
        }
        return ResolvedSim(1, activeSims[1])
    }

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
