package com.lanmic.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

class LevelRingView(context: Context) : View(context) {
    private var active = false
    private var level = 0f
    private var smoothLevel = 0f

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        textAlign = Paint.Align.CENTER
    }

    fun setState(isActive: Boolean, audioLevel: Float = 0f) {
        active = isActive
        level = audioLevel.coerceIn(0f, 1f)
        smoothLevel = smoothLevel * 0.65f + level * 0.35f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val baseRadius = min(width, height) * 0.30f

        if (active) {
            val pulse1 = baseRadius * (1.12f + smoothLevel * 0.45f)
            val pulse2 = baseRadius * (1.26f + smoothLevel * 0.72f)
            ringPaint.color = Color.argb(42, 16, 185, 129)
            canvas.drawCircle(cx, cy, pulse2, ringPaint)
            ringPaint.color = Color.argb(78, 16, 185, 129)
            canvas.drawCircle(cx, cy, pulse1, ringPaint)
            corePaint.color = Color.parseColor("#10B981")
        } else {
            ringPaint.color = Color.argb(35, 148, 163, 184)
            canvas.drawCircle(cx, cy, baseRadius * 1.12f, ringPaint)
            corePaint.color = Color.parseColor("#1E293B")
        }

        canvas.drawCircle(cx, cy, baseRadius, corePaint)

        textPaint.textSize = baseRadius * 0.28f
        subTextPaint.textSize = baseRadius * 0.14f

        val mainLabel = if (active) "收音中" else "点击说话"
        val subLabel = if (active) "点击停止" else "即点即连"
        canvas.drawText(mainLabel, cx, cy + textPaint.textSize * 0.15f, textPaint)
        canvas.drawText(subLabel, cx, cy + baseRadius * 0.42f, subTextPaint)
    }
}
