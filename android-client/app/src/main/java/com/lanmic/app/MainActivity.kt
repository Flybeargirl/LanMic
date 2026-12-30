package com.lanmic.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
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
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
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
    private lateinit var muteButton: TextView
    private lateinit var batteryHint: TextView
    private lateinit var footerCredit: TextView
    private lateinit var footerMeta: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var activeDialog: Dialog? = null
    private var currentTheme: AppTheme = ThemeManager.themes.first()
    private var selectedIp: String = ""
    private var selectedHost: String = ""
    private var discoveredHosts: List<DiscoveredHost> = emptyList()

    private val uiRefreshTask = object : Runnable {
        override fun run() {
            val visualState = computeVisualState()
            levelRing.setState(visualState, MicService.currentLevel)
            updateDynamicStatus(visualState)
            handler.postDelayed(this, 45)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
        selectedIp = prefs.getString("ip", "") ?: ""
        selectedHost = prefs.getString("host", "") ?: ""
        currentTheme = ThemeManager.current(this)
        window.decorView.isForceDarkAllowed = false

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

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun computeVisualState(): MicVisualState {
        if (!MicService.isRunning.get()) return MicVisualState.IDLE
        if (MicService.isMuted.get()) return MicVisualState.MUTED
        if (MicService.isPcOnline()) return MicVisualState.STREAMING
        val elapsedSinceStart = SystemClock.elapsedRealtime() - MicService.startedElapsedMs
        return if (elapsedSinceStart < 2500L) MicVisualState.CONNECTING else MicVisualState.PC_OFFLINE
    }

    private fun buildUi() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isForceDarkAllowed = false
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(42), dp(24), dp(22))
        }

        // 顶部栏：居中品牌名 + 右上角低存在感菜单按钮
        val header = FrameLayout(this).apply { isForceDarkAllowed = false }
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
            setOnClickListener { showMainMenuSheet() }
        }
        header.addView(
            menuButton,
            FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END or Gravity.CENTER_VERTICAL)
        )

        // 局域网电脑自动发现胶囊
        hostCapsule = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isForceDarkAllowed = false
            setPadding(dp(16), dp(9), dp(16), dp(9))
            setOnClickListener { showHostPickerSheet() }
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
            setPadding(0, dp(2), 0, dp(10))
        }

        // 运行时显示的轻量“一键静音”胶囊按钮（不断开连接）
        muteButton = TextView(this).apply {
            text = "一键静音"
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(9), dp(22), dp(9))
            visibility = View.INVISIBLE
            setOnClickListener { toggleMute() }
        }

        // 电池优化快捷提示（已放行则自动隐藏）
        batteryHint = TextView(this).apply {
            text = "防息屏断连：点击设为电池无限制"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(6))
            setOnClickListener { openBatteryWhitelist() }
        }

        // 底部克制英文署名与系统/版本标注
        footerCredit = TextView(this).apply {
            text = Protocol.AUTHOR_CREDIT
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.03f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(2))
            setOnClickListener { showAboutSheet() }
        }
        footerMeta = TextView(this).apply {
            text = "${Protocol.APP_VERSION} · ${Protocol.SUPPORTED_OS}"
            textSize = 10.5f
            gravity = Gravity.CENTER
            setOnClickListener { showAboutSheet() }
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
        rootLayout.addView(
            muteButton,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        )
        rootLayout.addView(batteryHint)
        rootLayout.addView(footerCredit)
        rootLayout.addView(footerMeta)

        setContentView(rootLayout)
    }

    private fun applyTheme(t: AppTheme) {
        currentTheme = t
        rootLayout.setBackgroundColor(t.bg)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(t.bg))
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
        menuButton.setTextColor(t.textSecondary)
        menuButton.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(t.surface)
            setStroke(dp(1), t.border)
        }

        hostCapsule.background = ThemedSheet.roundedCard(this, t.surface, t.border, radiusDp = 24, strokeDp = 1)
        hostLabel.setTextColor(t.textSecondary)

        batteryHint.setTextColor(t.warning)
        footerCredit.setTextColor(t.textSecondary)
        footerMeta.setTextColor(t.textSubtle)

        levelRing.applyTheme(t)
        updateDynamicStatus(computeVisualState())
    }

    private fun updateDynamicStatus(state: MicVisualState) {
        val dotColor = when (state) {
            MicVisualState.STREAMING, MicVisualState.CONNECTING -> currentTheme.accent
            MicVisualState.MUTED, MicVisualState.PC_OFFLINE -> currentTheme.warning
            MicVisualState.IDLE -> currentTheme.textSubtle
        }
        hostDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotColor)
        }

        when (state) {
            MicVisualState.STREAMING -> {
                val gateTag = when (MicService.gateLevel) {
                    1 -> " · 轻度门控"
                    2 -> " · 强力门控"
                    else -> ""
                }
                statusLine.text = "● 已连接电脑 · 48kHz PCM$gateTag"
                statusLine.setTextColor(currentTheme.accent)
            }
            MicVisualState.CONNECTING -> {
                statusLine.text = "● 正在连接电脑 · UDP ${Protocol.AUDIO_PORT}"
                statusLine.setTextColor(currentTheme.accent)
            }
            MicVisualState.MUTED -> {
                statusLine.text = "● 已静音 · 连接保持中"
                statusLine.setTextColor(currentTheme.warning)
            }
            MicVisualState.PC_OFFLINE -> {
                statusLine.text = "● 未收到电脑响应 · 确认电脑端已运行"
                statusLine.setTextColor(currentTheme.warning)
            }
            MicVisualState.IDLE -> {
                statusLine.text = if (selectedIp.isNotBlank()) "待机中 · 轻触按钮即可说话" else "未定位电脑 · 点击上方胶囊扫描"
                statusLine.setTextColor(currentTheme.textSubtle)
            }
        }

        val running = state != MicVisualState.IDLE
        muteButton.visibility = if (running) View.VISIBLE else View.INVISIBLE
        if (running) {
            val muted = (state == MicVisualState.MUTED)
            muteButton.text = if (muted) "取消静音" else "一键静音"
            if (muted) {
                muteButton.setTextColor(currentTheme.warning)
                muteButton.background = ThemedSheet.roundedCard(
                    this,
                    ThemedSheet.withAlpha(currentTheme.warning, if (currentTheme.isLight) 28 else 36),
                    currentTheme.warning,
                    radiusDp = 20,
                    strokeDp = 1
                )
            } else {
                muteButton.setTextColor(currentTheme.textSecondary)
                muteButton.background = ThemedSheet.roundedCard(
                    this, currentTheme.surface, currentTheme.border, radiusDp = 20, strokeDp = 1
                )
            }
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

    private fun isAecEnabled(): Boolean =
        getSharedPreferences("lanmic", MODE_PRIVATE).getBoolean(MicService.PREF_AEC_ENABLED, false)

    private fun setAecEnabled(enabled: Boolean) {
        getSharedPreferences("lanmic", MODE_PRIVATE).edit().putBoolean(MicService.PREF_AEC_ENABLED, enabled).apply()
        if (MicService.isRunning.get() && selectedIp.isNotBlank()) {
            stopService(Intent(this, MicService::class.java))
            handler.postDelayed({ startMicService(selectedIp, selectedHost) }, 220)
        }
    }

    private fun getGateLevel(): Int =
        getSharedPreferences("lanmic", MODE_PRIVATE).getInt(MicService.PREF_GATE_LEVEL, 0)

    private fun setGateLevel(level: Int) {
        getSharedPreferences("lanmic", MODE_PRIVATE).edit().putInt(MicService.PREF_GATE_LEVEL, level).apply()
        MicService.gateLevel = level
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

    private fun toggleMute() {
        if (!MicService.isRunning.get()) return
        val next = !MicService.isMuted.get()
        MicService.isMuted.set(next)
        updateDynamicStatus(computeVisualState())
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

    private fun showSheet(title: String, subtitle: String? = null, build: (LinearLayout, Dialog) -> Unit) {
        activeDialog?.dismiss()
        activeDialog = ThemedSheet.show(this, currentTheme, title, subtitle, build)
    }

    // ==================== 1. 自定义主题主菜单 ====================
    private fun showMainMenuSheet() {
        showSheet("LanMic", "极简局域网无线麦克风 · ${Protocol.APP_VERSION}") { body, dialog ->
            val gap = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "外观主题",
                subtitle = "当前：${currentTheme.nameCn} (${currentTheme.nameEn})",
                badgeColor = currentTheme.accent
            ) {
                dialog.dismiss()
                showThemeSheet()
            }, gap)

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "基础设置",
                subtitle = "默认免配置 · 自动收音 / 近场门控 / 外放回声消除"
            ) {
                dialog.dismiss()
                showSettingsSheet()
            }, gap)

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "使用说明",
                subtitle = "3 步快速上手、下拉磁贴与无声排查指引"
            ) {
                dialog.dismiss()
                showUsageGuideSheet()
            }, gap)

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "关于 LanMic",
                subtitle = "${Protocol.AUTHOR_CREDIT} · ${Protocol.APP_VERSION} · MIT"
            ) {
                dialog.dismiss()
                showAboutSheet()
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    // ==================== 2. 自定义主题切换抽屉 ====================
    private fun showThemeSheet() {
        showSheet("外观主题", "实时切换，立即生效") { body, dialog ->
            ThemeManager.themes.forEachIndexed { idx, th ->
                val isSelected = (th.key == currentTheme.key)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    isForceDarkAllowed = false
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    background = ThemedSheet.roundedCard(
                        this@MainActivity,
                        if (isSelected) ThemedSheet.withAlpha(currentTheme.accent, if (currentTheme.isLight) 24 else 32) else currentTheme.cardAlt,
                        if (isSelected) currentTheme.accent else currentTheme.border,
                        radiusDp = 14,
                        strokeDp = if (isSelected) 2 else 1
                    )
                    setOnClickListener {
                        ThemeManager.save(this@MainActivity, th.key)
                        applyTheme(th)
                        dialog.dismiss()
                    }
                }

                // 主题双色预览圆徽（外圈底色 + 内圈强调色）
                val swatch = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(th.bg)
                        setStroke(dp(1), th.border)
                    }
                }
                val innerDot = View(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(th.accent)
                    }
                }
                swatch.addView(innerDot, FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER))
                row.addView(swatch, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(14) })

                val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                textCol.addView(TextView(this).apply {
                    text = th.nameCn
                    textSize = 15f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(currentTheme.textPrimary)
                })
                textCol.addView(TextView(this).apply {
                    text = th.nameEn + if (th.isLight) " · 浅色" else " · 深色"
                    textSize = 12f
                    setTextColor(currentTheme.textSecondary)
                })
                row.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                if (isSelected) {
                    row.addView(TextView(this).apply {
                        text = "✓"
                        textSize = 17f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(currentTheme.accent)
                    })
                }

                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx < ThemeManager.themes.lastIndex) bottomMargin = dp(10)
                })
            }
        }
    }

    // ==================== 3. 自定义基础设置抽屉 ====================
    private fun showSettingsSheet() {
        showSheet("基础设置", "默认配置已满足日常使用，按需微调即可") { body, dialog ->
            fun addToggleCard(title: String, desc: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    isForceDarkAllowed = false
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    background = ThemedSheet.roundedCard(this@MainActivity, currentTheme.cardAlt, currentTheme.border, 14, 1)
                }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this).apply {
                    text = title
                    textSize = 14.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(currentTheme.textPrimary)
                })
                col.addView(TextView(this).apply {
                    text = desc
                    textSize = 12f
                    setTextColor(currentTheme.textSecondary)
                    setPadding(0, dp(3), dp(12), 0)
                })
                card.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                card.addView(ThemedToggleView(this, currentTheme, checked, onChanged), LinearLayout.LayoutParams(dp(46), dp(26)))
                body.addView(card, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) })
            }

            addToggleCard(
                "打开应用自动开始收音",
                "记住电脑后，轻点桌面图标立即进入收音态",
                isAutoConnectEnabled()
            ) { setAutoConnectEnabled(it) }

            addToggleCard(
                "通话降噪与回声消除",
                "使用电脑音箱外放语音通话时建议开启；安静环境默认关闭以保留原声",
                isAecEnabled()
            ) { setAecEnabled(it) }

            // 近场防误收门控三档选择卡片
            val gateCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isForceDarkAllowed = false
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = ThemedSheet.roundedCard(this@MainActivity, currentTheme.cardAlt, currentTheme.border, 14, 1)
            }
            gateCard.addView(TextView(this).apply {
                text = "近场防误收门控（防远处杂音）"
                textSize = 14.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(currentTheme.textPrimary)
            })
            gateCard.addView(TextView(this).apply {
                text = "低于阈值的远处人声或底噪自动静音，零延迟、零算力开销"
                textSize = 12f
                setTextColor(currentTheme.textSecondary)
                setPadding(0, dp(3), 0, dp(10))
            })

            val segRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                isForceDarkAllowed = false
            }
            val gateLabels = listOf("关闭 (默认)", "轻度", "强力")
            var currentGate = getGateLevel()
            val segButtons = mutableListOf<TextView>()

            fun refreshSegs() {
                segButtons.forEachIndexed { idx, tv ->
                    val sel = (idx == currentGate)
                    tv.setTextColor(if (sel) Color.WHITE else currentTheme.textSecondary)
                    tv.background = ThemedSheet.roundedCard(
                        this,
                        if (sel) currentTheme.accent else currentTheme.surface,
                        if (sel) currentTheme.accent else currentTheme.border,
                        radiusDp = 10,
                        strokeDp = 1
                    )
                }
            }

            gateLabels.forEachIndexed { idx, lbl ->
                val btn = TextView(this).apply {
                    text = lbl
                    textSize = 12.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    setOnClickListener {
                        currentGate = idx
                        setGateLevel(idx)
                        refreshSegs()
                    }
                }
                segButtons.add(btn)
                segRow.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < gateLabels.lastIndex) marginEnd = dp(8)
                })
            }
            refreshSegs()
            gateCard.addView(segRow)
            body.addView(gateCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })

            // 电池白名单 & 目标电脑
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            val batteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)
            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "电池优化白名单",
                subtitle = if (batteryIgnored) "已放行（息屏稳定保活）" else "未放行（建议点击开启以防息屏断流）",
                badgeColor = if (batteryIgnored) currentTheme.accent else currentTheme.warning
            ) {
                openBatteryWhitelist()
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            })

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "目标电脑配置",
                subtitle = if (selectedIp.isNotBlank()) "${selectedHost.ifBlank { selectedIp }} · $selectedIp" else "自动发现局域网电脑"
            ) {
                dialog.dismiss()
                showHostPickerSheet()
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    // ==================== 4. 结构化步骤卡片使用说明 ====================
    private fun showUsageGuideSheet() {
        showSheet("使用说明", "首次配置电脑端后，日常即可零操作一键使用") { body, _ ->
            val steps = listOf(
                Triple("01", "准备电脑虚拟声卡", "在 Windows 安装免费驱动 VB-CABLE；在声音控制面板将「输出」切回常用音箱/耳机，将「录制」默认设备与默认通信设备设为 CABLE Output。"),
                Triple("02", "放行端口并常驻托盘", "管理员运行一次 firewall_setup.bat 放行 UDP 19876/19877；启动 LanMic 电脑端，右键托盘勾选「开机自动启动」即可静默待机。"),
                Triple("03", "手机轻触即刻说话", "手机与电脑连接同一 Wi-Fi，打开本应用自动发现电脑并开始推流；还可在手机下拉控制中心添加「LanMic」磁贴，免开应用一键开关。")
            )

            steps.forEach { (num, title, desc) ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    isForceDarkAllowed = false
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    background = ThemedSheet.roundedCard(this@MainActivity, currentTheme.cardAlt, currentTheme.border, 14, 1)
                }
                val badge = TextView(this).apply {
                    text = num
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setTextColor(currentTheme.accent)
                    background = ThemedSheet.roundedCard(
                        this@MainActivity,
                        ThemedSheet.withAlpha(currentTheme.accent, if (currentTheme.isLight) 24 else 32),
                        ThemedSheet.withAlpha(currentTheme.accent, 140),
                        radiusDp = 10,
                        strokeDp = 1
                    )
                }
                card.addView(badge, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) })

                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this).apply {
                    text = title
                    textSize = 14.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(currentTheme.textPrimary)
                })
                col.addView(TextView(this).apply {
                    text = desc
                    textSize = 12.5f
                    setLineSpacing(dp(3).toFloat(), 1f)
                    setTextColor(currentTheme.textSecondary)
                    setPadding(0, dp(4), 0, 0)
                })
                card.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                body.addView(card, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) })
            }

            // 一键静音 vs 点击停止 说明卡片
            val muteCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isForceDarkAllowed = false
                setPadding(dp(15), dp(13), dp(15), dp(13))
                background = ThemedSheet.roundedCard(
                    this@MainActivity,
                    ThemedSheet.withAlpha(currentTheme.accent, if (currentTheme.isLight) 16 else 24),
                    ThemedSheet.withAlpha(currentTheme.accent, 110),
                    radiusDp = 14,
                    strokeDp = 1
                )
            }
            muteCard.addView(TextView(this).apply {
                text = "收音中：一键静音 与 点击停止 的区别"
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(currentTheme.accent)
            })
            muteCard.addView(TextView(this).apply {
                text = "• 一键静音：保持后台连接与心跳，仅暂停音频发送，恢复收音几乎无延迟，适合会议 / 连麦临时闭麦。\n" +
                       "• 点击停止：彻底断开并释放麦克风硬件，恢复待机省电，适合语音输入结束后使用。\n" +
                       "• 应用切至后台或息屏后仍可持续收音；建议在基础设置中放行「电池优化白名单」，锁定后台运行更稳。"
                textSize = 12f
                setLineSpacing(dp(4).toFloat(), 1f)
                setTextColor(currentTheme.textSecondary)
                setPadding(0, dp(5), 0, 0)
            })
            body.addView(muteCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })

            // 排障提示卡片
            val tipCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isForceDarkAllowed = false
                setPadding(dp(15), dp(13), dp(15), dp(13))
                background = ThemedSheet.roundedCard(
                    this@MainActivity,
                    ThemedSheet.withAlpha(currentTheme.warning, if (currentTheme.isLight) 18 else 22),
                    ThemedSheet.withAlpha(currentTheme.warning, 110),
                    radiusDp = 14,
                    strokeDp = 1
                )
            }
            tipCard.addView(TextView(this).apply {
                text = "常见问题与稳定建议"
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(currentTheme.warning)
            })
            tipCard.addView(TextView(this).apply {
                text = "• 息屏不断连：在基础设置中开启「电池优化白名单」，并在多任务视图锁定本应用。\n• 托盘变绿但输入法无声：在 Windows 录音设备中禁用其他虚拟麦（如 WO Mic），确认默认设备为 CABLE Output。"
                textSize = 12f
                setLineSpacing(dp(4).toFloat(), 1f)
                setTextColor(currentTheme.textSecondary)
                setPadding(0, dp(5), 0, 0)
            })
            body.addView(tipCard)
        }
    }

    // ==================== 5. 美化后的关于页面 ====================
    private fun showAboutSheet() {
        showSheet("关于 LanMic") { body, _ ->
            // 顶部居中徽章 + 品牌名 + 版本胶囊
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(4), 0, dp(16))
            }
            hero.addView(AppBadgeView(this, currentTheme), LinearLayout.LayoutParams(dp(64), dp(64)))
            hero.addView(TextView(this).apply {
                text = "LanMic"
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(currentTheme.textPrimary)
                setPadding(0, dp(10), 0, dp(4))
            })
            hero.addView(TextView(this).apply {
                text = "${Protocol.APP_VERSION}  ·  MIT Open Source"
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(currentTheme.accent)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                background = ThemedSheet.roundedCard(
                    this@MainActivity,
                    ThemedSheet.withAlpha(currentTheme.accent, if (currentTheme.isLight) 22 else 30),
                    ThemedSheet.withAlpha(currentTheme.accent, 120),
                    radiusDp = 16,
                    strokeDp = 1
                )
            })
            body.addView(hero)

            // 结构化参数卡片（左标签 + 右数值）
            val specCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isForceDarkAllowed = false
                setPadding(dp(16), dp(6), dp(16), dp(6))
                background = ThemedSheet.roundedCard(this@MainActivity, currentTheme.cardAlt, currentTheme.border, 16, 1)
            }
            val specs = listOf(
                "项目开发" to Protocol.AUTHOR_CREDIT,
                "软件版本" to Protocol.APP_VERSION,
                "适用系统" to Protocol.SUPPORTED_OS,
                "传输协议" to "LAN Wi-Fi UDP (19876 / 19877)",
                "音频规格" to "48kHz · Mono · 16-bit PCM",
                "开源协议" to "MIT License"
            )
            specs.forEachIndexed { idx, (k, v) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(11), 0, dp(11))
                }
                row.addView(TextView(this).apply {
                    text = k
                    textSize = 13f
                    setTextColor(currentTheme.textSecondary)
                }, LinearLayout.LayoutParams(dp(76), LinearLayout.LayoutParams.WRAP_CONTENT))
                row.addView(TextView(this).apply {
                    text = v
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    gravity = Gravity.END
                    setTextColor(currentTheme.textPrimary)
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                specCard.addView(row)

                if (idx < specs.lastIndex) {
                    specCard.addView(View(this).apply {
                        setBackgroundColor(currentTheme.border)
                    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
                }
            }
            body.addView(specCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) })

            // 底部 GitHub 胶囊按钮
            body.addView(ThemedSheet.pillButton(
                this,
                label = "访问 GitHub 项目主页",
                bgColor = currentTheme.accent,
                textColor = Color.WHITE
            ) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Protocol.REPO_URL)))
                } catch (_: Exception) {
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    // ==================== 6. 目标电脑选择与手动 IP 抽屉 ====================
    private fun showHostPickerSheet() {
        showSheet("选择目标电脑", "同一 Wi-Fi 下自动广播发现，也可手动指定 IP") { body, dialog ->
            val gap = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
            discoveredHosts.forEach { h ->
                val isCur = (h.ip == selectedIp)
                body.addView(ThemedSheet.menuRow(
                    this, currentTheme,
                    title = h.name,
                    subtitle = h.ip,
                    badgeColor = if (isCur) currentTheme.accent else currentTheme.textSubtle,
                    trailing = if (isCur) "✓" else "›"
                ) {
                    saveTarget(h.ip, h.name)
                    dialog.dismiss()
                }, gap)
            }

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "重新扫描局域网",
                subtitle = "搜索正在运行的 LanMic Windows 服务端"
            ) {
                hostLabel.text = "正在扫描局域网..."
                refreshDiscovery(autoConnect = false)
                dialog.dismiss()
            }, gap)

            body.addView(ThemedSheet.menuRow(
                this, currentTheme,
                title = "手动输入电脑 IP",
                subtitle = if (selectedIp.isNotBlank()) "当前已保存：$selectedIp" else "输入局域网固定 IP 地址"
            ) {
                dialog.dismiss()
                showManualIpSheet()
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun showManualIpSheet() {
        showSheet("手动输入电脑 IP", "在 Windows 托盘右键菜单可查看本机局域网 IP") { body, dialog ->
            val edit = EditText(this).apply {
                hint = "例如 192.168.1.100"
                setText(selectedIp)
                isSingleLine = true
                textSize = 15f
                isForceDarkAllowed = false
                setTextColor(currentTheme.textPrimary)
                setHintTextColor(currentTheme.textSubtle)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = ThemedSheet.roundedCard(this@MainActivity, currentTheme.cardAlt, currentTheme.border, 12, 1)
            }
            body.addView(edit, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) })

            body.addView(ThemedSheet.pillButton(
                this,
                label = "保存并应用",
                bgColor = currentTheme.accent,
                textColor = Color.WHITE
            ) {
                val ip = edit.text.toString().trim()
                if (ip.isNotBlank()) {
                    saveTarget(ip, ip)
                    dialog.dismiss()
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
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
