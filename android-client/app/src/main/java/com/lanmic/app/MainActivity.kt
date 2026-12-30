package com.lanmic.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var hostCapsule: TextView
    private lateinit var levelRing: LevelRingView
    private lateinit var batteryHint: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var selectedIp: String = ""
    private var selectedHost: String = ""
    private var discoveredHosts: List<DiscoveredHost> = emptyList()

    private val uiRefreshTask = object : Runnable {
        override fun run() {
            levelRing.setState(MicService.isRunning.get(), MicService.currentLevel)
            handler.postDelayed(this, 40)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
        selectedIp = prefs.getString("ip", "") ?: ""
        selectedHost = prefs.getString("host", "") ?: ""

        buildUi()
        requestNeededPermissions()
        refreshDiscovery(autoConnect = true)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && hasMicPermission() && selectedIp.isNotBlank() && !MicService.isRunning.get()) {
            startMicService(selectedIp, selectedHost)
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F141A"))
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 120, 48, 72)
        }

        val title = TextView(this).apply {
            text = "LanMic"
            textSize = 24f
            setTextColor(Color.parseColor("#F1F5F9"))
            gravity = Gravity.CENTER
        }

        hostCapsule = TextView(this).apply {
            text = if (selectedIp.isNotBlank()) "电脑: ${selectedHost.ifBlank { selectedIp }} ($selectedIp)" else "正在搜索局域网电脑..."
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(40, 22, 40, 22)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18202A"))
                cornerRadius = 60f
                setStroke(2, Color.parseColor("#273242"))
            }
            setOnClickListener { showHostPickerDialog() }
        }

        levelRing = LevelRingView(this).apply {
            setOnClickListener { toggleMic() }
        }

        batteryHint = TextView(this).apply {
            text = "防息屏断连：点击设为电池无限制"
            textSize = 13f
            setTextColor(Color.parseColor("#F59E0B"))
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setOnClickListener { openBatteryWhitelist() }
        }

        root.addView(title)
        root.addView(hostCapsule, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 36 })
        root.addView(levelRing, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(batteryHint)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        updateBatteryHint()
        handler.post(uiRefreshTask)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(uiRefreshTask)
    }

    private fun toggleMic() {
        if (MicService.isRunning.get()) {
            stopService(Intent(this, MicService::class.java))
        } else {
            if (!hasMicPermission()) {
                requestNeededPermissions()
                return
            }
            if (selectedIp.isBlank()) {
                refreshDiscovery(autoConnect = true)
                Toast.makeText(this, "正在搜索局域网电脑，请确认电脑端已运行", Toast.LENGTH_SHORT).show()
                return
            }
            startMicService(selectedIp, selectedHost)
        }
    }

    private fun startMicService(ip: String, host: String) {
        val intent = Intent(this, MicService::class.java).apply {
            putExtra(MicService.EXTRA_IP, ip)
            putExtra(MicService.EXTRA_HOST, host.ifBlank { ip })
        }
        startForegroundService(intent)
    }

    private fun refreshDiscovery(autoConnect: Boolean) {
        Thread {
            val found = DiscoveryClient.scan(1000)
            discoveredHosts = found
            handler.post {
                if (found.isNotEmpty()) {
                    val matched = found.find { it.ip == selectedIp } ?: found.first()
                    saveTarget(matched.ip, matched.name)
                } else if (selectedIp.isBlank()) {
                    hostCapsule.text = "未发现电脑 · 点击重试或手动填 IP"
                }

                if (autoConnect && selectedIp.isNotBlank() && hasMicPermission() && !MicService.isRunning.get()) {
                    startMicService(selectedIp, selectedHost)
                }
            }
        }.start()
    }

    private fun saveTarget(ip: String, host: String) {
        selectedIp = ip
        selectedHost = host
        getSharedPreferences("lanmic", MODE_PRIVATE).edit()
            .putString("ip", ip)
            .putString("host", host)
            .apply()
        hostCapsule.text = "电脑: ${host.ifBlank { ip }} ($ip)"
    }

    private fun showHostPickerDialog() {
        val items = mutableListOf<String>()
        discoveredHosts.forEach { items.add("${it.name} (${it.ip})") }
        items.add("重新扫描局域网")
        items.add("手动输入电脑 IP...")

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("选择目标电脑")
            .setItems(items.toTypedArray()) { _, which ->
                when {
                    which < discoveredHosts.size -> {
                        val h = discoveredHosts[which]
                        saveTarget(h.ip, h.name)
                    }
                    which == discoveredHosts.size -> {
                        hostCapsule.text = "正在扫描局域网..."
                        refreshDiscovery(autoConnect = false)
                    }
                    else -> showManualIpDialog()
                }
            }
            .show()
    }

    private fun showManualIpDialog() {
        val edit = EditText(this).apply {
            hint = "例如 192.168.1.100"
            setText(selectedIp)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("手动输入电脑局域网 IP")
            .setView(edit)
            .setPositiveButton("确定") { _, _ ->
                val ip = edit.text.toString().trim()
                if (ip.isNotBlank()) saveTarget(ip, ip)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun updateBatteryHint() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val ignored = pm.isIgnoringBatteryOptimizations(packageName)
        batteryHint.visibility = if (ignored) View.GONE else View.VISIBLE
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryWhitelist() {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun hasMicPermission() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun requestNeededPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissions(perms.toTypedArray(), 100)
    }
}
