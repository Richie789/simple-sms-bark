package com.simplesms.bark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.simplesms.bark.databinding.ActivityLogsBinding

class LogsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLogsBinding
    private var filterSlot = 0 // 0 = 全部, 1 = 卡1, 2 = 卡2

    private val logUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            renderLogs()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLogsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnClearLogs.setOnClickListener {
            Prefs.clearLogs(this)
            renderLogs()
        }

        binding.filterAll.setOnClickListener { selectFilter(0) }
        binding.filterSim1.setOnClickListener { selectFilter(1) }
        binding.filterSim2.setOnClickListener { selectFilter(2) }

        updateFilterStyles()
        renderLogs()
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

    private fun selectFilter(slot: Int) {
        filterSlot = slot
        updateFilterStyles()
        renderLogs()
    }

    private fun updateFilterStyles() {
        val tabs = listOf(binding.filterAll to 0, binding.filterSim1 to 1, binding.filterSim2 to 2)
        val primary = ContextCompat.getColor(this, R.color.text_primary)
        val secondary = ContextCompat.getColor(this, R.color.text_secondary)

        for ((view, slot) in tabs) {
            if (slot == filterSlot) {
                view.setBackgroundResource(R.drawable.bg_segment_selected)
                view.setTextColor(primary)
                view.setTypeface(null, Typeface.BOLD)
            } else {
                view.background = null
                view.setTextColor(secondary)
                view.setTypeface(null, Typeface.NORMAL)
            }
        }
    }

    private fun renderLogs() {
        val allLogs = Prefs.getLogs(this)
        val logs = if (filterSlot == 0) allLogs else allLogs.filter { it.slotNumber == filterSlot }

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
            val senderNumberView = row.findViewById<TextView>(R.id.tvLogSenderNumber)

            when (item.slotNumber) {
                1 -> {
                    badgeView.visibility = View.VISIBLE
                    badgeView.text = "卡 1"
                    badgeView.setBackgroundResource(R.drawable.bg_tag_sim1)
                    badgeView.setTextColor(ContextCompat.getColor(this, R.color.primary))
                }
                2 -> {
                    badgeView.visibility = View.VISIBLE
                    badgeView.text = "卡 2"
                    badgeView.setBackgroundResource(R.drawable.bg_tag_sim2)
                    badgeView.setTextColor(ContextCompat.getColor(this, R.color.indigo_sim2))
                }
                else -> badgeView.visibility = View.GONE
            }

            senderView.text = item.sender
            if (item.senderNumber.isNotBlank() && item.senderNumber != item.sender) {
                senderNumberView.visibility = View.VISIBLE
                senderNumberView.text = "发件号码：${item.senderNumber}"
            } else {
                senderNumberView.visibility = View.GONE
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
}
