package com.alrafidain.tik

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.min

/**
 * Lightweight, transparent animated fire layer.
 * It is placed behind the avatar and the VIP 8 artwork so the photo and lettering stay clear.
 */
class Vip8FireAuraView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var progress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2100L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = false
        isFocusable = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        val cx = width / 2f
        val cy = height / 2f
        val radius = size * 0.405f
        val cycle = (progress * 2f * PI).toFloat()

        // Warm transparent halo behind the dragon artwork.
        glowPaint.shader = RadialGradient(
            cx, cy, size * 0.49f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(26, 255, 35, 0),
                Color.argb(78, 255, 86, 0),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.45f, 0.69f, 0.84f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, size * 0.49f, glowPaint)

        // Individual flame tongues flicker around the outside edge.
        val flameCount = 34
        for (i in 0 until flameCount) {
            val wave = (sin(cycle * 1.25f + i * 1.73f) * 0.5f + 0.5f)
            val secondary = (sin(cycle * 2.1f - i * 0.91f) * 0.5f + 0.5f)
            val length = size * (0.105f + 0.105f * wave)
            val halfWidth = size * (0.014f + 0.012f * secondary)
            val angle = i * (360f / flameCount) + sin(cycle + i) * 3.5f
            val baseY = cy - radius

            canvas.save()
            canvas.rotate(angle, cx, cy)

            val outer = Path().apply {
                moveTo(cx - halfWidth, baseY)
                cubicTo(
                    cx - halfWidth * 1.9f, baseY - length * 0.28f,
                    cx - halfWidth * 0.25f, baseY - length * 0.72f,
                    cx + halfWidth * 0.12f, baseY - length
                )
                cubicTo(
                    cx + halfWidth * 0.95f, baseY - length * 0.67f,
                    cx + halfWidth * 1.75f, baseY - length * 0.28f,
                    cx + halfWidth, baseY
                )
                close()
            }

            flamePaint.shader = LinearGradient(
                cx, baseY, cx, baseY - length,
                intArrayOf(
                    Color.argb(205, 190, 18, 0),
                    Color.argb(238, 255, 75, 0),
                    Color.argb(248, 255, 159, 20),
                    Color.argb(220, 255, 225, 115)
                ),
                floatArrayOf(0f, 0.42f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(outer, flamePaint)

            // Bright inner core gives the flames a hotter, more natural center.
            val coreLength = length * (0.56f + 0.12f * secondary)
            val coreWidth = halfWidth * 0.48f
            val core = Path().apply {
                moveTo(cx - coreWidth, baseY)
                cubicTo(
                    cx - coreWidth * 1.1f, baseY - coreLength * 0.34f,
                    cx - coreWidth * 0.18f, baseY - coreLength * 0.72f,
                    cx + coreWidth * 0.08f, baseY - coreLength
                )
                cubicTo(
                    cx + coreWidth * 0.58f, baseY - coreLength * 0.62f,
                    cx + coreWidth * 0.9f, baseY - coreLength * 0.28f,
                    cx + coreWidth, baseY
                )
                close()
            }
            corePaint.shader = LinearGradient(
                cx, baseY, cx, baseY - coreLength,
                intArrayOf(
                    Color.argb(0, 255, 250, 190),
                    Color.argb(225, 255, 205, 75),
                    Color.argb(245, 255, 250, 188)
                ),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(core, corePaint)
            canvas.restore()
        }

        // Rising sparks drift outward and fade in a seamless loop.
        for (i in 0 until 28) {
            val speed = 0.48f + (i % 7) * 0.065f
            val phase = (progress * speed + i * 0.137f) % 1f
            val angle = (i * 137.5f + progress * 26f) * (PI / 180.0)
            val distance = size * (0.39f + phase * 0.14f)
            val sx = cx + cos(angle).toFloat() * distance
            val sy = cy + sin(angle).toFloat() * distance
            val alpha = ((1f - phase) * 210f).toInt().coerceIn(0, 210)
            val sparkSize = size * (0.004f + (i % 3) * 0.0015f)
            sparkPaint.color = Color.argb(alpha, 255, 180 + (i % 3) * 22, 70)
            canvas.drawCircle(sx, sy, sparkSize, sparkPaint)
        }

        glowPaint.shader = null
        flamePaint.shader = null
        corePaint.shader = null
    }
}
