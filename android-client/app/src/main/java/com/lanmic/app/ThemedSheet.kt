package com.lanmic.app

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 零依赖自定义底部抽屉与视觉组件：100% 跟随当前主题，彻底摆脱原生系统弹窗割裂感
 */
object ThemedSheet {

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun roundedCard(ctx: Context, fill: Int, border: Int, radiusDp: Int = 16, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (strokeDp > 0) setStroke(dp(ctx, strokeDp), border)
        }

    fun show(
        activity: Activity,
        theme: AppTheme,
        title: String,
        subtitle: String? = null,
        buildBody: (container: LinearLayout, dialog: Dialog) -> Unit
    ): Dialog {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCanceledOnTouchOutside(true)

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isForceDarkAllowed = false
            setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), dp(activity, 24))
            background = GradientDrawable().apply {
                setColor(theme.surface)
                val r = dp(activity, 24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(activity, 1), theme.border)
            }
        }

        // 顶部拖拽指示条
        val handle = View(activity).apply {
            background = roundedCard(activity, theme.border, 0, radiusDp = 4, strokeDp = 0)
        }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(activity, 16)
            }
        )

        // 标题行（左侧标题 + 右侧轻量关闭按钮）
        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        val titleTv = TextView(activity).apply {
            text = title
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(theme.textPrimary)
        }
        titleCol.addView(titleTv)
        if (!subtitle.isNullOrBlank()) {
            val subTv = TextView(activity).apply {
                text = subtitle
                textSize = 12.5f
                setTextColor(theme.textSecondary)
                setPadding(0, dp(activity, 3), 0, 0)
            }
            titleCol.addView(subTv)
        }
        headerRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val closeBtn = TextView(activity).apply {
            text = "×"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(theme.textSecondary)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(theme.cardAlt)
            }
            setOnClickListener { dialog.dismiss() }
        }
        headerRow.addView(closeBtn, LinearLayout.LayoutParams(dp(activity, 32), dp(activity, 32)))
        sheet.addView(
            headerRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(activity, 16)
            }
        )

        // 可滚动内容容器
        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            isForceDarkAllowed = false
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isForceDarkAllowed = false
        }
        buildBody(body, dialog)
        scroll.addView(body)

        val maxBodyHeight = (activity.resources.displayMetrics.heightPixels * 0.68f).toInt()
        sheet.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        dialog.setContentView(sheet)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(if (theme.isLight) 0.35f else 0.60f)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            decorView.isForceDarkAllowed = false
            // 防止长内容顶出屏幕顶部
            sheet.measure(
                View.MeasureSpec.makeMeasureSpec(activity.resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            if (sheet.measuredHeight > maxBodyHeight + dp(activity, 110)) {
                (scroll.layoutParams as LinearLayout.LayoutParams).height = maxBodyHeight
            }
        }

        dialog.show()
        return dialog
    }

    /** 构建统一风格的菜单行卡片 */
    fun menuRow(
        ctx: Context,
        theme: AppTheme,
        title: String,
        subtitle: String,
        badgeColor: Int? = null,
        trailing: String = "›",
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isForceDarkAllowed = false
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
            background = roundedCard(ctx, theme.cardAlt, theme.border, radiusDp = 14, strokeDp = 1)
            setOnClickListener { onClick() }

            if (badgeColor != null) {
                val dot = View(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(badgeColor)
                    }
                }
                addView(dot, LinearLayout.LayoutParams(dp(ctx, 10), dp(ctx, 10)).apply {
                    marginEnd = dp(ctx, 12)
                })
            }

            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(ctx).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
            if (subtitle.isNotBlank()) {
                col.addView(TextView(ctx).apply {
                    text = subtitle
                    textSize = 12f
                    setTextColor(theme.textSecondary)
                    setPadding(0, dp(ctx, 2), 0, 0)
                })
            }
            addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            if (trailing.isNotBlank()) {
                addView(TextView(ctx).apply {
                    text = trailing
                    textSize = 18f
                    setTextColor(theme.textSubtle)
                    setPadding(dp(ctx, 8), 0, 0, 0)
                })
            }
        }
    }

    /** 胶囊按钮 */
    fun pillButton(
        ctx: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        borderColor: Int = 0,
        onClick: () -> Unit
    ): TextView {
        return TextView(ctx).apply {
            text = label
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setPadding(dp(ctx, 18), dp(ctx, 13), dp(ctx, 18), dp(ctx, 13))
            background = roundedCard(ctx, bgColor, borderColor, radiusDp = 24, strokeDp = if (borderColor == 0) 0 else 1)
            setOnClickListener { onClick() }
        }
    }
}

/**
 * 自定义胶囊开关，避免各厂商 ROM 原生 Switch 在自定义主题下配色不一致
 */
class ThemedToggleView(
    context: Context,
    private val theme: AppTheme,
    initialChecked: Boolean,
    private val onToggle: (Boolean) -> Unit
) : View(context) {
    private var checked = initialChecked
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        isForceDarkAllowed = false
        setOnClickListener {
            checked = !checked
            invalidate()
            onToggle(checked)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        rect.set(0f, 0f, w, h)
        trackPaint.color = if (checked) theme.accent else theme.border
        canvas.drawRoundRect(rect, r, r, trackPaint)

        val pad = h * 0.14f
        val thumbR = (h - pad * 2f) / 2f
        val cx = if (checked) w - pad - thumbR else pad + thumbR
        thumbPaint.color = Color.WHITE
        canvas.drawCircle(cx, h / 2f, thumbR, thumbPaint)
    }
}

/**
 * 关于页顶部矢量应用徽章（纯 Canvas 绘制，零位图体积开销）
 */
class AppBadgeView(context: Context, private val theme: AppTheme) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()

    init {
        isForceDarkAllowed = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = minOf(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        val rad = s * 0.24f

        rect.set(cx - s / 2f + 2f, cy - s / 2f + 2f, cx + s / 2f - 2f, cy + s / 2f - 2f)
        bgPaint.color = theme.bg
        canvas.drawRoundRect(rect, rad, rad, bgPaint)
        borderPaint.color = theme.border
        borderPaint.strokeWidth = 2.5f
        canvas.drawRoundRect(rect, rad, rad, borderPaint)

        // Subtle inner glow
        fillPaint.color = ThemedSheet.withAlpha(theme.accent, 28)
        canvas.drawCircle(cx, cy - s * 0.03f, s * 0.34f, fillPaint)

        // Mic capsule
        val capW = s * 0.20f
        val capH = s * 0.33f
        val capTop = cy - capH * 0.62f
        fillPaint.color = theme.accent
        rect.set(cx - capW / 2f, capTop, cx + capW / 2f, capTop + capH)
        canvas.drawRoundRect(rect, capW / 2f, capW / 2f, fillPaint)

        // Cradle & stand
        strokePaint.color = theme.textPrimary
        strokePaint.strokeWidth = s * 0.055f
        val arcR = s * 0.18f
        val arcCy = capTop + capH - capW / 2f
        rect.set(cx - arcR, arcCy - arcR, cx + arcR, arcCy + arcR)
        canvas.drawArc(rect, 0f, 180f, false, strokePaint)

        val stemTop = arcCy + arcR
        val stemBot = stemTop + s * 0.11f
        canvas.drawLine(cx, stemTop, cx, stemBot, strokePaint)
        canvas.drawLine(cx - s * 0.13f, stemBot, cx + s * 0.13f, stemBot, strokePaint)
    }
}
