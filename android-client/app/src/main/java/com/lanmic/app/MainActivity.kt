package com.lanmic.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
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
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    companion object {
        const val EXTRA_FORCE_START = "force_start"
        private const val PREF_AUTO_CONNECT = "auto_connect"
    }

    private lateinit var rootLayout: LinearLayout
    private lateinit var titleText: TextView
    private lateinit var menuButton: TextView
    private lateinit var hostCapsule: LinearLayout
    private lateinit var hostDot: View
    private lateinit var hostLabel: TextView
    private lateinit var levelRing: LevelRingView
    private lateinit var statusLine: TextView
    private lateinit var batteryHint: TextView
    private lateinit var footerCredit: TextView
    private lateinit var footerMeta: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var currentTheme: AppTheme = ThemeManager.themes.first()
    private var selectedIp: String = ""
    private var selectedHost: String = ""
    private var discoveredHosts: List<DiscoveredHost> = emptyList()

    private val uiRefreshTask = object : Runnable {
        override fun run() {
            val running = MicService.isRunning.get()
            levelRing.setState(running, MicService.currentLevel)
            updateDynamicStatus(running)
            handler.postDelayed(this, 40)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
        selectedIp = prefs.getString("ip", "") ?: ""
        selectedHost = prefs.getString("host", "") ?: ""
        currentTheme = ThemeManager.current(this)

        buildUi()
        applyTheme(currentTheme)
        requestNeededPermissions()

        val shouldAutoConnect = isAutoConnectEnabled() || intent.getBooleanExtra(EXTRA_FORCE_START, false)
        refreshDiscovery(autoConnect = shouldAutoConnect)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra(EXTRA_FORCE_START, false) == true) {
            if (selectedIp.isNotBlank() && hasMicPermission() && !MicService.isRunning.get()) {
                startMicService(selectedIp, selectedHost)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && hasMicPermission() && isAutoConnectEnabled()
            && selectedIp.isNotBlank() && !MicService.isRunning.get()
        ) {
            startMicService(selectedIp, selectedHost)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(42), dp(24), dp(22))
        }

        // 顶部栏：居中品牌名 + 右上角低存在感菜单按钮
        val header = FrameLayout(this)
        titleText = TextView(this).apply {
            text = "LanMic"
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
        }
        header.addView(
            titleText,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        )

        menuButton = TextView(this).apply {
            text = "≡"
            textSize = 18f
            gravity = Gravity.CENTER
            contentDescription = "菜单"
            setOnClickListener { showMainMenuDialog() }
        }
        header.addView(
            menuButton,
            FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END or Gravity.CENTER_VERTICAL)
        )

        // 局域网电脑自动发现胶囊
        hostCapsule = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(9), dp(16), dp(9))
            setOnClickListener { showHostPickerDialog() }
        }
        hostDot = View(this)
        hostLabel = TextView(this).apply {
            text = if (selectedIp.isNotBlank()) "${selectedHost.ifBlank { selectedIp }} · $selectedIp" else "正在搜索局域网电脑..."
            textSize = 13f
            setPadding(dp(8), 0, 0, 0)
        }
        hostCapsule.addView(hostDot, LinearLayout.LayoutParams(dp(8), dp(8)))
        hostCapsule.addView(hostLabel)

        // 中央呼吸电平按钮
        levelRing = LevelRingView(this).apply {
            setOnClickListener { toggleMic() }
        }

        // 状态小字
        statusLine = TextView(this).apply {
            textSize = 12.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
        }

        // 电池优化快捷提示（已放行则自动隐藏）
        batteryHint = TextView(this).apply {
            text = "防息屏断连：点击设为电池无限制"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { openBatteryWhitelist() }
        }

        // 底部克制英文署名与系统/版本标注
        footerCredit = TextView(this).apply {
            text = Protocol.AUTHOR_CREDIT
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.03f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(2))
            setOnClickListener { showAboutDialog() }
        }
        footerMeta = TextView(this).apply {
            text = "${Protocol.APP_VERSION} · ${Protocol.SUPPORTED_OS}"
            textSize = 10.5f
            gravity = Gravity.CENTER
            setOnClickListener { showAboutDialog() }
        }

        rootLayout.addView(
            header,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        rootLayout.addView(
            hostCapsule,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18)
            }
        )
        rootLayout.addView(
            levelRing,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        rootLayout.addView(statusLine)
        rootLayout.addView(batteryHint)
        rootLayout.addView(footerCredit)
        rootLayout.addView(footerMeta)

        setContentView(rootLayout)
    }

    private fun applyTheme(t: AppTheme) {
        currentTheme = t
        rootLayout.setBackgroundColor(t.bg)
        window.statusBarColor = t.bg
        window.navigationBarColor = t.bg

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val flags = if (t.isLight) {
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            } else {
                0
            }
            window.insetsController?.setSystemBarsAppearance(
                flags,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        }

        titleText.setTextColor(t.textPrimary)
        menuButton.setTextColor(t.textSubtle)
        menuButton.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(t.surface)
            setStroke(dp(1), t.border)
        }

        hostCapsule.background = GradientDrawable().apply {
            setColor(t.surface)
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), t.border)
        }
        hostLabel.setTextColor(t.textSecondary)

        batteryHint.setTextColor(t.warning)
        footerCredit.setTextColor(t.textSecondary)
        footerMeta.setTextColor(t.textSubtle)

        levelRing.applyTheme(t)
        updateDynamicStatus(MicService.isRunning.get())
    }

    private fun updateDynamicStatus(running: Boolean) {
        val dotColor = if (running) currentTheme.accent else currentTheme.textSubtle
        hostDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotColor)
        }
        if (running) {
            statusLine.text = "● 48kHz PCM 低延迟推流中 · UDP ${Protocol.AUDIO_PORT}"
            statusLine.setTextColor(currentTheme.accent)
        } else {
            statusLine.text = if (selectedIp.isNotBlank()) "待机中 · 轻触按钮即可说话" else "未定位电脑 · 点击上方胶囊扫描"
            statusLine.setTextColor(currentTheme.textSubtle)
        }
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

    private fun isAutoConnectEnabled(): Boolean =
        getSharedPreferences("lanmic", MODE_PRIVATE).getBoolean(PREF_AUTO_CONNECT, true)

    private fun setAutoConnectEnabled(enabled: Boolean) {
        getSharedPreferences("lanmic", MODE_PRIVATE).edit().putBoolean(PREF_AUTO_CONNECT, enabled).apply()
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
                    hostLabel.text = "未发现电脑 · 点击扫描或手动填 IP"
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
        hostLabel.text = "${host.ifBlank { ip }} · $ip"
    }

    private fun dialogThemeRes(): Int =
        if (currentTheme.isLight) android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        else android.R.style.Theme_DeviceDefault_Dialog_Alert

    // ---------------- 右上角隐藏式主菜单 ----------------
    private fun showMainMenuDialog() {
        val items = arrayOf(
            "外观主题（当前：${currentTheme.nameCn}）",
            "基础设置（默认免配置）",
            "使用说明",
            "关于 LanMic ${Protocol.APP_VERSION}"
        )
        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("LanMic 菜单")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showThemeDialog()
                    1 -> showSettingsDialog()
                    2 -> showUsageGuideDialog()
                    3 -> showAboutDialog()
                }
            }
            .show()
    }

    private fun showThemeDialog() {
        val names = ThemeManager.themes.map { "${it.nameCn}  (${it.nameEn})" }.toTypedArray()
        val checked = ThemeManager.themes.indexOfFirst { it.key == currentTheme.key }.coerceAtLeast(0)
        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("选择界面主题")
            .setSingleChoiceItems(names, checked) { dialog, which ->
                val chosen = ThemeManager.themes[which]
                ThemeManager.save(this, chosen.key)
                applyTheme(chosen)
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showSettingsDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(8))
        }

        val hint = TextView(this).apply {
            text = "LanMic 遵循“零配置、一键即用”设计，通常保持默认即可，以下仅为可选微调项。"
            textSize = 12.5f
            setTextColor(currentTheme.textSecondary)
            setPadding(0, 0, 0, dp(14))
        }
        container.addView(hint)

        val autoSwitch = Switch(this).apply {
            text = "打开应用自动开始收音"
            textSize = 15f
            isChecked = isAutoConnectEnabled()
            setPadding(0, dp(8), 0, dp(12))
            setOnCheckedChangeListener { _, isChecked -> setAutoConnectEnabled(isChecked) }
        }
        container.addView(autoSwitch)

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val batteryStatus = if (pm.isIgnoringBatteryOptimizations(packageName)) "已放行（推荐）" else "未放行（息屏可能断流）"
        val batteryBtn = TextView(this).apply {
            text = "电池优化白名单：$batteryStatus  >"
            textSize = 14f
            setTextColor(currentTheme.accent)
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener { openBatteryWhitelist() }
        }
        container.addView(batteryBtn)

        val ipBtn = TextView(this).apply {
            text = "目标电脑设置（${selectedIp.ifBlank { "自动发现" }}）  >"
            textSize = 14f
            setTextColor(currentTheme.accent)
            setPadding(0, dp(10), 0, dp(6))
            setOnClickListener { showHostPickerDialog() }
        }
        container.addView(ipBtn)

        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("基础设置")
            .setView(container)
            .setPositiveButton("完成", null)
            .show()
    }

    private fun showUsageGuideDialog() {
        val guideText = """
            一、3 步快速开始
            1. 电脑端安装免费虚拟声卡 VB-CABLE，并在 Windows 声音设置中将默认录音设备设为「CABLE Output」。
            2. 电脑端运行一次 firewall_setup.bat 放行局域网 UDP 19876/19877 端口，启动 LanMic 服务端并右键托盘勾选「开机自动启动」。
            3. 手机与电脑连接同一 Wi-Fi，打开本应用即可自动发现电脑并开始收音，直接对着手机语音输入。

            二、零操作快捷方式
            • 打开即连：记住电脑后，后续点开桌面图标即自动推流。
            • 下拉磁贴：在手机下拉控制中心添加「LanMic」快捷开关，无需打开应用也能一键开关麦克风。

            三、长时间稳定不断连
            • 请在「基础设置」中开启电池优化无限制，并在多任务界面将 LanMic 锁定，避免息屏后被系统清理后台。

            四、常见无声排查
            • 若电脑托盘已变绿但输入法无声，请检查是否有其他虚拟麦克风（如 WO Mic）占用了默认输入设备，并在 Windows 声音控制面板中将「CABLE Output」设为默认设备与默认通信设备。
        """.trimIndent()

        val scroll = ScrollView(this).apply {
            setPadding(dp(22), dp(12), dp(22), dp(8))
        }
        val tv = TextView(this).apply {
            text = guideText
            textSize = 13.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setTextColor(if (currentTheme.isLight) Color.parseColor("#334155") else Color.parseColor("#CBD5E1"))
        }
        scroll.addView(tv)

        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("使用说明")
            .setView(scroll)
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun showAboutDialog() {
        val aboutText = """
            LanMic — 极简零配对局域网无线麦克风

            ${Protocol.AUTHOR_CREDIT}
            软件版本：${Protocol.APP_VERSION}
            适用系统：${Protocol.SUPPORTED_OS}
            通信协议：LAN Wi-Fi UDP (19876 / 19877)
            音频规格：48kHz · Mono · 16-bit PCM
            开源协议：MIT Open Source License

            项目主页：
            ${Protocol.REPO_URL}
        """.trimIndent()

        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("关于 LanMic")
            .setMessage(aboutText)
            .setPositiveButton("确定", null)
            .setNeutralButton("访问 GitHub") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Protocol.REPO_URL)))
                } catch (_: Exception) {
                }
            }
            .show()
    }

    private fun showHostPickerDialog() {
        val items = mutableListOf<String>()
        discoveredHosts.forEach { items.add("${it.name} (${it.ip})") }
        items.add("重新扫描局域网")
        items.add("手动输入电脑 IP...")

        AlertDialog.Builder(this, dialogThemeRes())
            .setTitle("选择目标电脑")
            .setItems(items.toTypedArray()) { _, which ->
                when {
                    which < discoveredHosts.size -> {
                        val h = discoveredHosts[which]
                        saveTarget(h.ip, h.name)
                    }
                    which == discoveredHosts.size -> {
                        hostLabel.text = "正在扫描局域网..."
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
        AlertDialog.Builder(this, dialogThemeRes())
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
