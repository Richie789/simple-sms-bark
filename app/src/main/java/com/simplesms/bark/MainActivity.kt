package com.simplesms.bark

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.simplesms.bark.databinding.ActivityMainBinding
import java.io.File
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var suppressSwitchEvent = false
    private var suppressInputEvents = false
    private var selectedSlot = 1 // 1 = 卡1, 2 = 卡2
    private var activeSims: Map<Int, SimCardHelper.SimSlotInfo> = emptyMap()
    private var latestReleaseCache: UpdateChecker.ReleaseInfo? = null
    private var isCheckingUpdate = false

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshUi()
        if (!hasSmsPermissions()) {
            Toast.makeText(this, "需要短信权限才能监听并转发验证码", Toast.LENGTH_LONG).show()
        }
    }

    private val phonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshUi()
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshUi()
    }

    private val logUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            renderLogs()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initViews()
        refreshUi()
        checkForUpdates(manual = false)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(SmsReceiver.ACTION_LOG_UPDATED)
        ContextCompat.registerReceiver(
            this,
            logUpdateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(logUpdateReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun initViews() {
        binding.switchOnlyCode.isChecked = Prefs.isOnlyVerificationCode(this)

        binding.tabSim1.setOnClickListener { selectSimTab(1) }
        binding.tabSim2.setOnClickListener { selectSimTab(2) }

        binding.etActiveSimLabel.addTextChangedListener(simpleWatcher { text ->
            if (suppressInputEvents) return@simpleWatcher
            Prefs.setSimLabel(this, selectedSlot, text)
        })

        binding.etActiveSimBarkUrls.addTextChangedListener(simpleWatcher { text ->
            if (suppressInputEvents) return@simpleWatcher
            Prefs.setSimBarkUrls(this, selectedSlot, text)
            updateActiveSimParseHint(text)
            updateSegmentLabels()
            updateHeroCard()
        })

        binding.switchMaster.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchEvent) return@setOnCheckedChangeListener
            if (isChecked) {
                if (!Prefs.hasAnyValidBarkTarget(this)) {
                    Toast.makeText(
                        this,
                        "请至少为卡 1 或卡 2 填写一个有效的 Bark 地址",
                        Toast.LENGTH_SHORT
                    ).show()
                    setSwitchCheckedSilently(false)
                    return@setOnCheckedChangeListener
                }
                if (!hasSmsPermissions()) {
                    Toast.makeText(this, "请先授予短信权限", Toast.LENGTH_SHORT).show()
                    setSwitchCheckedSilently(false)
                    requestSmsPermissions()
                    return@setOnCheckedChangeListener
                }
                Prefs.setEnabled(this, true)
                safeStartForegroundService()
            } else {
                Prefs.setEnabled(this, false)
                ForwardService.stop(this)
            }
            updateHeroCard()
        }

        binding.switchOnlyCode.setOnCheckedChangeListener { _, isChecked ->
            Prefs.setOnlyVerificationCode(this, isChecked)
            if (Prefs.isEnabled(this)) {
                safeStartForegroundService()
            }
            updateHeroCard()
        }

        binding.btnTestActiveSim.setOnClickListener {
            sendTestMessageForSlot(selectedSlot)
        }

        binding.btnSmsPerm.setOnClickListener { requestSmsPermissions() }
        binding.btnPhonePerm.setOnClickListener { requestPhonePermissions() }

        binding.btnNotifPerm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        binding.btnBatteryOpt.setOnClickListener { requestIgnoreBatteryOptimizations() }

        binding.btnClearLogs.setOnClickListener {
            Prefs.clearLogs(this)
            renderLogs()
        }

        binding.btnCheckUpdate.text = "v${getCurrentVersionName()} · 检查更新"
        binding.btnCheckUpdate.setOnClickListener {
            val cached = latestReleaseCache
            if (cached != null) {
                showUpdateDialog(cached)
            } else {
                checkForUpdates(manual = true)
            }
        }
    }

    private fun simpleWatcher(onAfter: (String) -> Unit): TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) {
            onAfter(s?.toString().orEmpty())
        }
    }

    private fun selectSimTab(slotNumber: Int) {
        selectedSlot = slotNumber
        bindActiveSimEditor()
        updateSegmentStyles()
    }

    private fun bindActiveSimEditor() {
        suppressInputEvents = true
        binding.etActiveSimLabel.setText(Prefs.getSimLabel(this, selectedSlot))
        val urls = Prefs.getSimBarkUrls(this, selectedSlot)
        binding.etActiveSimBarkUrls.setText(urls)
        suppressInputEvents = false

        binding.btnTestActiveSim.text = "发送测试验证码（卡 $selectedSlot）"
        updateActiveSimDetectedBanner()
        updateActiveSimParseHint(urls)
    }

    private fun refreshUi() {
        activeSims = SimCardHelper.getActiveSimCards(this)
        bindActiveSimEditor()
        updateSegmentStyles()
        updateSegmentLabels()

        val smsGranted = hasSmsPermissions()
        val enabled = Prefs.isEnabled(this) && smsGranted && Prefs.hasAnyValidBarkTarget(this)
        setSwitchCheckedSilently(enabled)
        if (enabled) {
            safeStartForegroundService()
        }

        updatePermissionRows()
        updateHeroCard()
        renderLogs()
    }

    private fun updateSegmentStyles() {
        val primaryText = ContextCompat.getColor(this, R.color.text_primary)
        val secondaryText = ContextCompat.getColor(this, R.color.text_secondary)

        if (selectedSlot == 1) {
            binding.tabSim1.setBackgroundResource(R.drawable.bg_segment_selected)
            binding.tabSim1.setTextColor(primaryText)
            binding.tabSim1.setTypeface(null, Typeface.BOLD)
            binding.tabSim2.background = null
            binding.tabSim2.setTextColor(secondaryText)
            binding.tabSim2.setTypeface(null, Typeface.NORMAL)
        } else {
            binding.tabSim2.setBackgroundResource(R.drawable.bg_segment_selected)
            binding.tabSim2.setTextColor(primaryText)
            binding.tabSim2.setTypeface(null, Typeface.BOLD)
            binding.tabSim1.background = null
            binding.tabSim1.setTextColor(secondaryText)
            binding.tabSim1.setTypeface(null, Typeface.NORMAL)
        }
    }

    private fun updateSegmentLabels() {
        val sim1Count = BarkUrlParser.parseMultiple(Prefs.getSimBarkUrls(this, 1)).validTargets.size
        val sim2Count = BarkUrlParser.parseMultiple(Prefs.getSimBarkUrls(this, 2)).validTargets.size
        binding.tabSim1.text = if (sim1Count > 0) "卡 1 · $sim1Count 个" else "卡 1"
        binding.tabSim2.text = if (sim2Count > 0) "卡 2 · $sim2Count 个" else "卡 2"
    }

    private fun updateActiveSimDetectedBanner() {
        if (!SimCardHelper.hasPhonePermission(this)) {
            binding.tvActiveSimDetected.text = "卡 $selectedSlot · 授予手机卡权限后自动识别运营商与号码"
            binding.tvActiveSimDetected.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            return
        }
        val info = activeSims[selectedSlot]
        if (info != null) {
            binding.tvActiveSimDetected.text = "已识别卡 $selectedSlot：${info.summaryText()}"
            binding.tvActiveSimDetected.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
        } else {
            binding.tvActiveSimDetected.text = "卡 $selectedSlot · 当前未检测到插卡（仍可预先配置）"
            binding.tvActiveSimDetected.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    private fun setSwitchCheckedSilently(checked: Boolean) {
        suppressSwitchEvent = true
        binding.switchMaster.isChecked = checked
        suppressSwitchEvent = false
    }

    private fun updateActiveSimParseHint(raw: String) {
        if (raw.isBlank()) {
            binding.tvActiveSimParseHint.text = "留空则不转发卡 $selectedSlot 短信；粘贴多个地址请换行分隔"
            binding.tvActiveSimParseHint.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            return
        }
        val parsed = BarkUrlParser.parseMultiple(raw)
        val validCount = parsed.validTargets.size
        val invalidList = parsed.invalidEntries

        when {
            validCount > 0 && invalidList.isEmpty() -> {
                binding.tvActiveSimParseHint.text = "✓ 已识别 $validCount 个有效 Bark 目标"
                binding.tvActiveSimParseHint.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            }
            validCount > 0 && invalidList.isNotEmpty() -> {
                val firstErr = invalidList.first()
                binding.tvActiveSimParseHint.text = "已识别 $validCount 个目标，第 ${firstErr.lineNumber} 行有误：${firstErr.reason}"
                binding.tvActiveSimParseHint.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
            }
            else -> {
                val firstErr = invalidList.firstOrNull()
                binding.tvActiveSimParseHint.text = firstErr?.let { "第 ${it.lineNumber} 行有误：${it.reason}" } ?: "未识别到有效的 Bark 地址"
                binding.tvActiveSimParseHint.setTextColor(ContextCompat.getColor(this, R.color.status_error))
            }
        }
    }

    private fun updateHeroCard() {
        val enabled = Prefs.isEnabled(this)
        val smsOk = hasSmsPermissions()
        val sim1Count = BarkUrlParser.parseMultiple(Prefs.getSimBarkUrls(this, 1)).validTargets.size
        val sim2Count = BarkUrlParser.parseMultiple(Prefs.getSimBarkUrls(this, 2)).validTargets.size
        val hasTarget = sim1Count > 0 || sim2Count > 0
        val onlyCode = Prefs.isOnlyVerificationCode(this)

        if (enabled && smsOk && hasTarget) {
            binding.cardHero.setBackgroundResource(R.drawable.bg_hero_active)
            binding.tvHeroBadge.setBackgroundResource(R.drawable.bg_pill_translucent)
            binding.tvHeroBadge.text = "● 监听运行中"
            binding.tvHeroBadge.setTextColor(Color.WHITE)

            binding.tvHeroTitle.text = "短信自动转发已开启"
            binding.tvHeroTitle.setTextColor(Color.WHITE)

            binding.tvMasterStatus.text = "收到短信将实时推送到对应的 iPhone"
            binding.tvMasterStatus.setTextColor(Color.parseColor("#DBEAFE"))

            binding.rowHeroPills.visibility = View.VISIBLE
            binding.tvHeroPillMode.text = if (onlyCode) "仅验证码" else "全部短信"
            val routes = buildList {
                if (sim1Count > 0) add("卡1 → ${sim1Count}台")
                if (sim2Count > 0) add("卡2 → ${sim2Count}台")
            }.joinToString(" · ")
            binding.tvHeroPillRoute.text = routes
        } else {
            binding.cardHero.setBackgroundResource(R.drawable.bg_hero_idle)
            binding.rowHeroPills.visibility = View.GONE
            binding.tvHeroTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            binding.tvMasterStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))

            when {
                !hasTarget -> {
                    binding.tvHeroBadge.setBackgroundResource(R.drawable.bg_info_strip)
                    binding.tvHeroBadge.text = "● 等待配置"
                    binding.tvHeroBadge.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
                    binding.tvHeroTitle.text = "尚未配置推送目标"
                    binding.tvMasterStatus.text = "请先在下方为卡 1 或卡 2 粘贴 iPhone 的 Bark 地址"
                }
                !smsOk -> {
                    binding.tvHeroBadge.setBackgroundResource(R.drawable.bg_info_strip)
                    binding.tvHeroBadge.text = "● 缺少权限"
                    binding.tvHeroBadge.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
                    binding.tvHeroTitle.text = "需要短信权限"
                    binding.tvMasterStatus.text = "请在下方授予短信权限后开启总开关"
                }
                else -> {
                    binding.tvHeroBadge.setBackgroundResource(R.drawable.bg_info_strip)
                    binding.tvHeroBadge.text = "● 已暂停"
                    binding.tvHeroBadge.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                    binding.tvHeroTitle.text = "自动转发已暂停"
                    binding.tvMasterStatus.text = "打开右侧开关即可开始自动转发"
                }
            }
        }
    }

    private fun updatePermissionRows() {
        val smsOk = hasSmsPermissions()
        binding.tvSmsPermStatus.text = if (smsOk) "已授权监听短信" else "未授权 · 必需"
        binding.tvSmsPermStatus.setTextColor(
            ContextCompat.getColor(this, if (smsOk) R.color.text_secondary else R.color.status_warn)
        )
        binding.badgeSmsOk.visibility = if (smsOk) View.VISIBLE else View.GONE
        binding.btnSmsPerm.visibility = if (smsOk) View.GONE else View.VISIBLE

        val phoneOk = SimCardHelper.hasPhonePermission(this)
        val numbersOk = SimCardHelper.hasPhoneNumbersPermission(this)
        val fullPhoneOk = phoneOk && numbersOk
        binding.tvPhonePermStatus.text = when {
            fullPhoneOk -> "已开启双卡与本机号识别"
            phoneOk -> "已授权卡槽识别，建议补充号码权限"
            else -> "用于区分卡 1 / 卡 2 与读本机号"
        }
        binding.tvPhonePermStatus.setTextColor(
            ContextCompat.getColor(this, if (fullPhoneOk) R.color.text_secondary else R.color.status_warn)
        )
        binding.badgePhoneOk.visibility = if (fullPhoneOk) View.VISIBLE else View.GONE
        binding.btnPhonePerm.visibility = if (fullPhoneOk) View.GONE else View.VISIBLE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.rowNotifPerm.visibility = View.VISIBLE
            val notifOk = hasNotifPermission()
            binding.tvNotifPermStatus.text = if (notifOk) "已开启前台驻留通知" else "建议开启以防止后台被杀"
            binding.tvNotifPermStatus.setTextColor(
                ContextCompat.getColor(this, if (notifOk) R.color.text_secondary else R.color.status_warn)
            )
            binding.badgeNotifOk.visibility = if (notifOk) View.VISIBLE else View.GONE
            binding.btnNotifPerm.visibility = if (notifOk) View.GONE else View.VISIBLE
        } else {
            binding.rowNotifPerm.visibility = View.GONE
        }

        val batteryIgnored = isIgnoringBatteryOptimizations()
        binding.tvBatteryStatus.text =
            if (batteryIgnored) "已允许后台持续运行" else "锁屏后可能被系统清理"
        binding.tvBatteryStatus.setTextColor(
            ContextCompat.getColor(this, if (batteryIgnored) R.color.text_secondary else R.color.status_warn)
        )
        binding.badgeBatteryOk.visibility = if (batteryIgnored) View.VISIBLE else View.GONE
        binding.btnBatteryOpt.visibility = if (batteryIgnored) View.GONE else View.VISIBLE
    }

    private fun renderLogs() {
        val logs = Prefs.getLogs(this)
        binding.containerLogs.removeAllViews()
        if (logs.isEmpty()) {
            binding.emptyLogsView.visibility = View.VISIBLE
            return
        }
        binding.emptyLogsView.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        for (item in logs) {
            val row = inflater.inflate(R.layout.item_log, binding.containerLogs, false)
            val badgeView = row.findViewById<TextView>(R.id.tvLogSimBadge)
            val senderView = row.findViewById<TextView>(R.id.tvLogSender)

            // 解析 [卡1] / [卡2] 前缀并渲染色标胶囊
            when {
                item.sender.startsWith("[卡2]") -> {
                    badgeView.visibility = View.VISIBLE
                    badgeView.text = "卡 2"
                    badgeView.setBackgroundResource(R.drawable.bg_tag_sim2)
                    badgeView.setTextColor(ContextCompat.getColor(this, R.color.indigo_sim2))
                    senderView.text = item.sender.removePrefix("[卡2]").trim()
                }
                item.sender.startsWith("[卡1]") -> {
                    badgeView.visibility = View.VISIBLE
                    badgeView.text = "卡 1"
                    badgeView.setBackgroundResource(R.drawable.bg_tag_sim1)
                    badgeView.setTextColor(ContextCompat.getColor(this, R.color.primary))
                    senderView.text = item.sender.removePrefix("[卡1]").trim()
                }
                else -> {
                    badgeView.visibility = View.GONE
                    senderView.text = item.sender
                }
            }

            row.findViewById<TextView>(R.id.tvLogTime).text = item.timestamp
            row.findViewById<TextView>(R.id.tvLogBody).text = item.preview
            val tvStatus = row.findViewById<TextView>(R.id.tvLogStatus)
            tvStatus.text = item.statusText
            tvStatus.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (item.success) R.color.status_ok else R.color.status_error
                )
            )
            binding.containerLogs.addView(row)
        }
    }

    private fun sendTestMessageForSlot(slotNumber: Int) {
        val rawUrls = Prefs.getSimBarkUrls(this, slotNumber)
        val parsed = BarkUrlParser.parseMultiple(rawUrls)
        if (parsed.validTargets.isEmpty()) {
            val errMsg = parsed.invalidEntries.firstOrNull()?.reason
                ?: "请先为卡 $slotNumber 填写至少一个 Bark 地址"
            Toast.makeText(this, errMsg, Toast.LENGTH_SHORT).show()
            return
        }

        val simTag = SimCardHelper.buildSimDisplayTag(
            slotNumber = slotNumber,
            customLabel = Prefs.getSimLabel(this, slotNumber),
            detectedInfo = activeSims[slotNumber]
        )

        binding.btnTestActiveSim.isEnabled = false
        binding.btnTestActiveSim.text = "正在推送至 ${parsed.validTargets.size} 个 Bark..."

        val testBody = "【简转短信】来自 $simTag 的测试短信，您的验证码是 123456，5分钟内有效。"
        val detection = SmsCodeDetector.analyze(testBody)

        ioExecutor.execute {
            val batchResult = BarkSender.sendSmsToMultiple(
                targets = parsed.validTargets,
                sender = "测试短信",
                body = testBody,
                detection = detection,
                simTag = simTag,
                maxRetries = 1
            )
            val statusText = when {
                batchResult.allSuccess ->
                    "测试成功（${batchResult.successCount}/${batchResult.total} 个 Bark）"
                batchResult.anySuccess ->
                    "部分成功（${batchResult.successCount}/${batchResult.total}）：${batchResult.lastError}"
                else ->
                    "测试失败：${batchResult.lastError}"
            }
            Prefs.addLog(
                context = this,
                sender = "[卡$slotNumber] 测试",
                body = testBody,
                success = batchResult.allSuccess,
                statusText = statusText
            )
            runOnUiThread {
                binding.btnTestActiveSim.isEnabled = true
                binding.btnTestActiveSim.text = "发送测试验证码（卡 $selectedSlot）"
                renderLogs()
                val tip = if (batchResult.allSuccess) {
                    "卡 $slotNumber 测试成功！已推送至 ${batchResult.successCount} 个 Bark"
                } else {
                    statusText
                }
                Toast.makeText(this, tip, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun hasSmsPermissions(): Boolean {
        val receive = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
        val read = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
        return receive == PackageManager.PERMISSION_GRANTED &&
            read == PackageManager.PERMISSION_GRANTED
    }

    private fun requestSmsPermissions() {
        smsPermissionLauncher.launch(
            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        )
    }

    private fun requestPhonePermissions() {
        phonePermissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_PHONE_NUMBERS
            )
        )
    }

    private fun hasNotifPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(packageName) == true
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "请在系统设置中手动关闭本应用的电池优化", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun safeStartForegroundService() {
        try {
            ForwardService.start(this)
        } catch (_: Exception) {
        }
    }

    private fun getCurrentVersionName(): String {
        return try {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            pInfo.versionName ?: "1.1.0"
        } catch (_: Exception) {
            "1.1.0"
        }
    }

    private fun checkForUpdates(manual: Boolean) {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        val currentVersion = getCurrentVersionName()

        if (manual) {
            binding.btnCheckUpdate.text = "检查中..."
        }

        ioExecutor.execute {
            val result = UpdateChecker.checkLatest(currentVersion)
            runOnUiThread {
                isCheckingUpdate = false
                when (result) {
                    is UpdateChecker.CheckResult.UpdateAvailable -> {
                        latestReleaseCache = result.release
                        binding.btnCheckUpdate.setBackgroundResource(R.drawable.bg_pill_ok)
                        binding.btnCheckUpdate.setTextColor(
                            ContextCompat.getColor(this, R.color.status_ok)
                        )
                        binding.btnCheckUpdate.text = "新版本 v${result.release.versionName}"
                        showUpdateDialog(result.release)
                    }
                    is UpdateChecker.CheckResult.UpToDate -> {
                        binding.btnCheckUpdate.text = "v$currentVersion · 检查更新"
                        if (manual) {
                            Toast.makeText(
                                this,
                                "当前已是最新版本 (v$currentVersion)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    is UpdateChecker.CheckResult.Error -> {
                        binding.btnCheckUpdate.text = "v$currentVersion · 检查更新"
                        if (manual) {
                            Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    private fun showUpdateDialog(release: UpdateChecker.ReleaseInfo) {
        if (isFinishing || isDestroyed) return
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle("发现新版本 v${release.versionName}")
            .setMessage(release.releaseNotes)
            .setNegativeButton("暂不更新", null)
            .setNeutralButton("GitHub 页面") { _, _ ->
                openBrowserUrl(release.htmlUrl)
            }

        if (!release.apkDownloadUrl.isNullOrBlank()) {
            builder.setPositiveButton("立即下载安装") { _, _ ->
                downloadAndInstallApk(release.apkDownloadUrl, release.versionName)
            }
        } else {
            builder.setPositiveButton("前往下载") { _, _ ->
                openBrowserUrl(release.htmlUrl)
            }
        }

        builder.show()
    }

    private fun downloadAndInstallApk(downloadUrl: String, versionName: String) {
        var progressDialog: AlertDialog? = null
        progressDialog = MaterialAlertDialogBuilder(this)
            .setTitle("正在下载 v$versionName")
            .setMessage("已下载 0%，请稍候...")
            .setCancelable(false)
            .show()

        ioExecutor.execute {
            val result = UpdateChecker.downloadApk(
                context = this,
                downloadUrl = downloadUrl,
                versionName = versionName
            ) { percent ->
                runOnUiThread {
                    progressDialog?.setMessage("已下载 $percent%，请稍候...")
                }
            }

            runOnUiThread {
                progressDialog?.dismiss()
                if (result.isSuccess) {
                    installApkFile(result.getOrThrow())
                } else {
                    val err = result.exceptionOrNull()?.localizedMessage ?: "网络异常"
                    MaterialAlertDialogBuilder(this)
                        .setTitle("下载失败")
                        .setMessage("自动下载出错：$err\n\n您可以直接打开 GitHub Releases 页面手动下载安装。")
                        .setPositiveButton("打开 GitHub") { _, _ ->
                            openBrowserUrl(UpdateChecker.GITHUB_RELEASES_PAGE)
                        }
                        .setNegativeButton("取消", null)
                        .show()
                }
            }
        }
    }

    private fun installApkFile(apkFile: File) {
        try {
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "无法拉起安装器：${e.localizedMessage ?: "请允许安装未知应用"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openBrowserUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开浏览器", Toast.LENGTH_SHORT).show()
        }
    }
}
