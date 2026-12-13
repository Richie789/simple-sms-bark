package com.simplesms.bark

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.simplesms.bark.databinding.ActivityMainBinding
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var suppressSwitchEvent = false

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshUi()
        if (!hasSmsPermissions()) {
            Toast.makeText(this, "需要短信权限才能监听并转发验证码", Toast.LENGTH_LONG).show()
        }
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
        binding.etBarkUrl.setText(Prefs.getBarkUrl(this))
        binding.switchOnlyCode.isChecked = Prefs.isOnlyVerificationCode(this)

        binding.etBarkUrl.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString().orEmpty()
                Prefs.setBarkUrl(this@MainActivity, text)
                updateUrlParseHint(text)
                updateMasterStatusText()
            }
        })

        binding.switchMaster.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchEvent) return@setOnCheckedChangeListener
            if (isChecked) {
                val urlResult = BarkUrlParser.parse(binding.etBarkUrl.text?.toString().orEmpty())
                if (urlResult.isFailure) {
                    Toast.makeText(
                        this,
                        urlResult.exceptionOrNull()?.message ?: "请先填写有效的 Bark 地址",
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
            updateMasterStatusText()
        }

        binding.switchOnlyCode.setOnCheckedChangeListener { _, isChecked ->
            Prefs.setOnlyVerificationCode(this, isChecked)
            if (Prefs.isEnabled(this)) {
                safeStartForegroundService()
            }
            updateMasterStatusText()
        }

        binding.btnTestSend.setOnClickListener {
            sendTestMessage()
        }

        binding.btnSmsPerm.setOnClickListener {
            if (hasSmsPermissions()) {
                Toast.makeText(this, "短信权限已授予", Toast.LENGTH_SHORT).show()
            } else {
                requestSmsPermissions()
            }
        }

        binding.btnNotifPerm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (hasNotifPermission()) {
                    Toast.makeText(this, "通知权限已授予", Toast.LENGTH_SHORT).show()
                } else {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        binding.btnBatteryOpt.setOnClickListener {
            requestIgnoreBatteryOptimizations()
        }

        binding.btnClearLogs.setOnClickListener {
            Prefs.clearLogs(this)
            renderLogs()
        }
    }

    private fun refreshUi() {
        val savedUrl = binding.etBarkUrl.text?.toString().orEmpty()
        updateUrlParseHint(savedUrl)

        val smsGranted = hasSmsPermissions()
        val enabled = Prefs.isEnabled(this) && smsGranted && BarkUrlParser.parse(savedUrl).isSuccess
        setSwitchCheckedSilently(enabled)
        if (enabled) {
            safeStartForegroundService()
        }

        updatePermissionRows()
        updateMasterStatusText()
        renderLogs()
    }

    private fun setSwitchCheckedSilently(checked: Boolean) {
        suppressSwitchEvent = true
        binding.switchMaster.isChecked = checked
        suppressSwitchEvent = false
    }

    private fun updateUrlParseHint(raw: String) {
        if (raw.isBlank()) {
            binding.tvUrlParseHint.visibility = View.GONE
            return
        }
        binding.tvUrlParseHint.visibility = View.VISIBLE
        val parsed = BarkUrlParser.parse(raw)
        if (parsed.isSuccess) {
            val info = parsed.getOrThrow()
            binding.tvUrlParseHint.text = "已识别推送目标：${info.baseUrl}"
            binding.tvUrlParseHint.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
        } else {
            binding.tvUrlParseHint.text = parsed.exceptionOrNull()?.message ?: "地址格式不正确"
            binding.tvUrlParseHint.setTextColor(ContextCompat.getColor(this, R.color.status_error))
        }
    }

    private fun updateMasterStatusText() {
        val enabled = Prefs.isEnabled(this)
        val smsOk = hasSmsPermissions()
        val urlOk = BarkUrlParser.parse(binding.etBarkUrl.text?.toString().orEmpty()).isSuccess
        val onlyCode = Prefs.isOnlyVerificationCode(this)

        when {
            enabled && smsOk && urlOk -> {
                val mode = if (onlyCode) "仅转发验证码" else "转发全部短信"
                binding.tvMasterStatus.text = "运行中 · $mode，收到即推送至 iPhone"
                binding.tvMasterStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            }
            !urlOk -> {
                binding.tvMasterStatus.text = "未就绪 · 请先在下方粘贴 iPhone 的 Bark 地址"
                binding.tvMasterStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
            }
            !smsOk -> {
                binding.tvMasterStatus.text = "未就绪 · 请先授予短信权限"
                binding.tvMasterStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
            }
            else -> {
                binding.tvMasterStatus.text = "已暂停 · 打开右侧开关即可开始自动转发"
                binding.tvMasterStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }
    }

    private fun updatePermissionRows() {
        val smsOk = hasSmsPermissions()
        binding.tvSmsPermStatus.text = if (smsOk) "已授权" else "未授权 · 必需"
        binding.tvSmsPermStatus.setTextColor(
            ContextCompat.getColor(this, if (smsOk) R.color.status_ok else R.color.status_warn)
        )
        binding.btnSmsPerm.text = if (smsOk) "已就绪" else "去授权"
        binding.btnSmsPerm.isEnabled = !smsOk

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.rowNotifPerm.visibility = View.VISIBLE
            val notifOk = hasNotifPermission()
            binding.tvNotifPermStatus.text = if (notifOk) "已授权" else "未授权 · 建议开启以保活"
            binding.tvNotifPermStatus.setTextColor(
                ContextCompat.getColor(this, if (notifOk) R.color.status_ok else R.color.status_warn)
            )
            binding.btnNotifPerm.text = if (notifOk) "已就绪" else "去授权"
            binding.btnNotifPerm.isEnabled = !notifOk
        } else {
            binding.rowNotifPerm.visibility = View.GONE
        }

        val batteryIgnored = isIgnoringBatteryOptimizations()
        binding.tvBatteryStatus.text =
            if (batteryIgnored) "已允许后台运行" else "未设置 · 锁屏后可能被系统清理"
        binding.tvBatteryStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (batteryIgnored) R.color.status_ok else R.color.status_warn
            )
        )
        binding.btnBatteryOpt.text = if (batteryIgnored) "已就绪" else "去设置"
        binding.btnBatteryOpt.isEnabled = !batteryIgnored
    }

    private fun renderLogs() {
        val logs = Prefs.getLogs(this)
        binding.containerLogs.removeAllViews()
        if (logs.isEmpty()) {
            binding.tvEmptyLogs.visibility = View.VISIBLE
            return
        }
        binding.tvEmptyLogs.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        for (item in logs) {
            val row = inflater.inflate(R.layout.item_log, binding.containerLogs, false)
            row.findViewById<TextView>(R.id.tvLogSender).text = item.sender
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

    private fun sendTestMessage() {
        val rawUrl = binding.etBarkUrl.text?.toString().orEmpty()
        Prefs.setBarkUrl(this, rawUrl)

        val parsed = BarkUrlParser.parse(rawUrl)
        if (parsed.isFailure) {
            Toast.makeText(
                this,
                parsed.exceptionOrNull()?.message ?: "请先填写有效的 Bark 地址",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        binding.btnTestSend.isEnabled = false
        binding.btnTestSend.text = "正在发送测试..."

        val testBody = "【简转短信】这是一条测试短信，您的验证码是 123456，5分钟内有效。"
        val detection = SmsCodeDetector.analyze(testBody)

        ioExecutor.execute {
            val result = BarkSender.sendSms(
                rawBarkUrl = rawUrl,
                sender = "测试短信",
                body = testBody,
                detection = detection,
                maxRetries = 1
            )
            val statusText = if (result.success) {
                "测试成功（验证码 ${detection.code}）"
            } else {
                "测试失败：${result.message}"
            }
            Prefs.addLog(
                context = this,
                sender = "测试",
                body = testBody,
                success = result.success,
                statusText = statusText
            )
            runOnUiThread {
                binding.btnTestSend.isEnabled = true
                binding.btnTestSend.text = "保存并发送测试验证码到 iPhone"
                renderLogs()
                val tip = if (result.success) {
                    "发送成功！请查看您的 iPhone 通知"
                } else {
                    "发送失败：${result.message}"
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
}
