package com.lanmic.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

enum class MicVisualState {
    IDLE,
    CONNECTING,
    STREAMING,
    MUTED,
    PC_OFFLINE
}

/**
 * 极简居中大圆形麦克风按钮 + 实时音量电平呼吸光环（自适应深浅四主题与在线状态）
 */
class LevelRingView(context: Context) : View(context) {
    private var theme: AppTheme = ThemeManager.current(context)
    private var state: MicVisualState = MicVisualState.IDLE
    private var level = 0f
    private var smoothLevel = 0f

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val micFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val micStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val ovalRect = RectF()

    init {
        isForceDarkAllowed = false
    }

    fun applyTheme(newTheme: AppTheme) {
        theme = newTheme
        invalidate()
    }

    fun setState(newState: MicVisualState, audioLevel: Float = 0f) {
        state = newState
        level = if (newState == MicVisualState.STREAMING) audioLevel.coerceIn(0f, 1f) else 0f
        smoothLevel = smoothLevel * 0.65f + level * 0.35f
        invalidate()
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val baseRadius = min(width, height) * 0.31f

        when (state) {
            MicVisualState.STREAMING, MicVisualState.CONNECTING -> {
                val pulse1 = baseRadius * (1.13f + smoothLevel * 0.44f)
                val pulse2 = baseRadius * (1.27f + smoothLevel * 0.72f)
                ringPaint.color = withAlpha(theme.accent, if (theme.isLight) 30 else 36)
                canvas.drawCircle(cx, cy, pulse2, ringPaint)
                ringPaint.color = withAlpha(theme.accent, if (theme.isLight) 56 else 70)
                canvas.drawCircle(cx, cy, pulse1, ringPaint)

                corePaint.color = theme.accent
                canvas.drawCircle(cx, cy, baseRadius, corePaint)

                drawMicIcon(canvas, cx, cy - baseRadius * 0.25f, baseRadius * 0.27f, Color.WHITE, withAlpha(Color.WHITE, 235), slash = false)
                textPaint.color = Color.WHITE
                subTextPaint.color = withAlpha(Color.WHITE, 215)
            }
            MicVisualState.MUTED -> {
                ringPaint.color = withAlpha(theme.warning, 26)
                canvas.drawCircle(cx, cy, baseRadius * 1.14f, ringPaint)

                corePaint.color = theme.idleCore
                canvas.drawCircle(cx, cy, baseRadius, corePaint)
                borderPaint.color = withAlpha(theme.warning, 190)
                canvas.drawCircle(cx, cy, baseRadius, borderPaint)

                drawMicIcon(canvas, cx, cy - baseRadius * 0.25f, baseRadius * 0.27f, theme.warning, theme.textPrimary, slash = true)
                textPaint.color = theme.textPrimary
                subTextPaint.color = theme.warning
            }
            MicVisualState.PC_OFFLINE -> {
                ringPaint.color = withAlpha(theme.warning, 24)
                canvas.drawCircle(cx, cy, baseRadius * 1.16f, ringPaint)

                corePaint.color = theme.idleCore
                canvas.drawCircle(cx, cy, baseRadius, corePaint)
                borderPaint.color = withAlpha(theme.warning, 170)
                canvas.drawCircle(cx, cy, baseRadius, borderPaint)

                drawMicIcon(canvas, cx, cy - baseRadius * 0.25f, baseRadius * 0.27f, theme.warning, theme.textSecondary, slash = false)
                textPaint.color = theme.textPrimary
                subTextPaint.color = theme.warning
            }
            MicVisualState.IDLE -> {
                ringPaint.color = withAlpha(theme.accent, if (theme.isLight) 24 else 22)
                canvas.drawCircle(cx, cy, baseRadius * 1.13f, ringPaint)

                corePaint.color = theme.idleCore
                canvas.drawCircle(cx, cy, baseRadius, corePaint)
                borderPaint.color = theme.border
                canvas.drawCircle(cx, cy, baseRadius, borderPaint)

                drawMicIcon(canvas, cx, cy - baseRadius * 0.25f, baseRadius * 0.27f, theme.accent, theme.textPrimary, slash = false)
                textPaint.color = theme.textPrimary
                subTextPaint.color = theme.textSecondary
            }
        }

        textPaint.textSize = baseRadius * 0.225f
        subTextPaint.textSize = baseRadius * 0.125f

        val (mainLabel, subLabel) = when (state) {
            MicVisualState.STREAMING -> "收音中" to "点击停止"
            MicVisualState.CONNECTING -> "连接中" to "正在握手电脑"
            MicVisualState.MUTED -> "已静音" to "点击停止服务"
            MicVisualState.PC_OFFLINE -> "等待电脑" to "自动重连中"
            MicVisualState.IDLE -> "点击说话" to "即点即连"
        }
        canvas.drawText(mainLabel, cx, cy + baseRadius * 0.27f, textPaint)
        canvas.drawText(subLabel, cx, cy + baseRadius * 0.50f, subTextPaint)
    }

    private fun drawMicIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, capColor: Int, frameColor: Int, slash: Boolean) {
        micFillPaint.color = capColor
        micStrokePaint.color = frameColor
        micStrokePaint.strokeWidth = r * 0.15f

        val capW = r * 0.56f
        val capH = r * 0.94f
        val capTop = cy - capH * 0.58f
        ovalRect.set(cx - capW / 2f, capTop, cx + capW / 2f, capTop + capH)
        canvas.drawRoundRect(ovalRect, capW / 2f, capW / 2f, micFillPaint)

        val arcR = r * 0.52f
        val arcCy = capTop + capH - capW / 2f
        ovalRect.set(cx - arcR, arcCy - arcR, cx + arcR, arcCy + arcR)
        canvas.drawArc(ovalRect, 0f, 180f, false, micStrokePaint)

        val stemTop = arcCy + arcR
        val stemBot = stemTop + r * 0.30f
        canvas.drawLine(cx, stemTop, cx, stemBot, micStrokePaint)
        canvas.drawLine(cx - r * 0.36f, stemBot, cx + r * 0.36f, stemBot, micStrokePaint)

        if (slash) {
            micStrokePaint.color = capColor
            micStrokePaint.strokeWidth = r * 0.16f
            canvas.drawLine(cx - r * 0.65f, cy - r * 0.65f, cx + r * 0.65f, cy + r * 0.65f, micStrokePaint)
        }
    }
}
