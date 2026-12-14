package com.alrafidain.tik

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.*
import kotlin.random.Random

class Vip8AvatarFrameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var animProgress = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3500L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animProgress = it.animatedValue as Float
            updateEmbers()
            invalidate()
        }
    }

    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val crimsonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        setShadowLayer(8f, 0f, 3f, Color.parseColor("#800000"))
    }

    private data class Ember(
        var angle: Float,
        var distRatio: Float,
        var speed: Float,
        var size: Float,
        var alpha: Int
    )

    private val embers = List(45) {
        Ember(
            angle = Random.nextFloat() * 360f,
            distRatio = 0.62f + Random.nextFloat() * 0.35f,
            speed = 0.004f + Random.nextFloat() * 0.008f,
            size = 2f + Random.nextFloat() * 4.5f,
            alpha = Random.nextInt(120, 255)
        )
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        setBackgroundColor(Color.TRANSPARENT)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    private fun updateEmbers() {
        for (e in embers) {
            e.distRatio += e.speed
            e.angle += 0.6f
            e.alpha = (255 * (1f - ((e.distRatio - 0.62f) / 0.42f).coerceIn(0f, 1f))).toInt()
            if (e.distRatio > 1.02f) {
                e.distRatio = 0.62f + Random.nextFloat() * 0.1f
                e.angle = Random.nextFloat() * 360f
                e.alpha = 255
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(cx, cy)
        val innerR = maxR * 0.62f

        val pulse = 0.96f + 0.04f * sin(animProgress * 2 * PI).toFloat()
        glowPaint.shader = RadialGradient(
            cx, cy, maxR * pulse,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#44FF4500"),
                Color.parseColor("#AAFF8C00"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.55f, 0.72f, 0.86f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, maxR, glowPaint)

        drawDragonWingsAndSpikes(canvas, cx, cy, innerR, maxR, pulse)
        drawMainGoldRing(canvas, cx, cy, innerR, maxR)
        drawTopPurpleGem(canvas, cx, cy - innerR * 1.06f, maxR * 0.14f)
        drawSideRuby(canvas, cx - innerR * 1.04f, cy, maxR * 0.07f)
        drawSideRuby(canvas, cx + innerR * 1.04f, cy, maxR * 0.07f)
        drawBottomBanner(canvas, cx, cy + innerR * 0.92f, maxR)
        drawEmbers(canvas, cx, cy, maxR)

        if (animProgress > 0.78f) {
            val wavePhase = (animProgress - 0.78f) / 0.22f
            drawFireBurstWave(canvas, cx, cy, innerR, maxR, wavePhase)
        }
    }

    private fun drawDragonWingsAndSpikes(
        canvas: Canvas, cx: Float, cy: Float, innerR: Float, maxR: Float, pulse: Float
    ) {
        val goldGrad = LinearGradient(
            cx - maxR, cy - maxR, cx + maxR, cy + maxR,
            intArrayOf(
                Color.parseColor("#FFF3A1"),
                Color.parseColor("#D4AF37"),
                Color.parseColor("#8B0000"),
                Color.parseColor("#FFD700")
            ),
            null, Shader.TileMode.MIRROR
        )
        goldPaint.style = Paint.Style.FILL
        goldPaint.shader = goldGrad
        crimsonPaint.style = Paint.Style.FILL
        crimsonPaint.color = Color.parseColor("#B21807")

        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.scale(side, 1f, cx, cy)
            for (i in 0..4) {
                val angleOffset = -35f + (i * 18f)
                val rad = Math.toRadians(angleOffset.toDouble())
                val wingLen = maxR * (0.96f - i * 0.03f) * pulse
                val path = Path().apply {
                    moveTo(
                        cx + innerR * 0.95f * cos(rad).toFloat(),
                        cy + innerR * 0.95f * sin(rad).toFloat()
                    )
                    quadTo(
                        cx + wingLen * 0.95f,
                        cy + sin(rad).toFloat() * maxR * 0.5f - 25f,
                        cx + wingLen,
                        cy + sin(rad).toFloat() * maxR * 0.85f - 45f
                    )
                    quadTo(
                        cx + wingLen * 0.82f,
                        cy + sin(rad).toFloat() * maxR * 0.75f + 15f,
                        cx + innerR * 0.95f * cos(rad + 0.25).toFloat(),
                        cy + innerR * 0.95f * sin(rad + 0.25).toFloat()
                    )
                    close()
                }
                canvas.drawPath(path, if (i % 2 == 0) goldPaint else crimsonPaint)
            }
            canvas.restore()
        }
    }

    private fun drawMainGoldRing(canvas: Canvas, cx: Float, cy: Float, innerR: Float, maxR: Float) {
        goldPaint.style = Paint.Style.STROKE
        goldPaint.strokeWidth = maxR * 0.075f
        goldPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(
                Color.parseColor("#FFD700"),
                Color.parseColor("#FFF8DC"),
                Color.parseColor("#B8860B"),
                Color.parseColor("#FF8C00"),
                Color.parseColor("#FFD700")
            ),
            null
        )
        canvas.drawCircle(cx, cy, innerR + goldPaint.strokeWidth / 2f, goldPaint)

        crimsonPaint.style = Paint.Style.STROKE
        crimsonPaint.strokeWidth = maxR * 0.02f
        crimsonPaint.color = Color.parseColor("#FF2400")
        crimsonPaint.shader = null
        canvas.drawCircle(cx, cy, innerR, crimsonPaint)
    }

    private fun drawTopPurpleGem(canvas: Canvas, x: Float, y: Float, size: Float) {
        goldPaint.style = Paint.Style.FILL
        goldPaint.shader = null
        goldPaint.color = Color.parseColor("#FFD700")
        val crownPath = Path().apply {
            moveTo(x - size * 1.6f, y + size * 0.4f)
            lineTo(x - size * 0.9f, y - size * 0.9f)
            lineTo(x, y - size * 0.4f)
            lineTo(x + size * 0.9f, y - size * 0.9f)
            lineTo(x + size * 1.6f, y + size * 0.4f)
            close()
        }
        canvas.drawPath(crownPath, goldPaint)

        val hexPath = Path()
        for (i in 0 until 6) {
            val a = Math.toRadians((60 * i - 30).toDouble())
            val px = x + size * cos(a).toFloat()
            val py = y + size * sin(a).toFloat()
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        gemPaint.shader = RadialGradient(
            x - size * 0.3f, y - size * 0.3f, size * 1.3f,
            intArrayOf(
                Color.parseColor("#F3E5F5"),
                Color.parseColor("#9C27B0"),
                Color.parseColor("#4A148C")
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(hexPath, gemPaint)
    }

    private fun drawSideRuby(canvas: Canvas, x: Float, y: Float, size: Float) {
        val diamond = Path().apply {
            moveTo(x, y - size)
            lineTo(x + size * 0.75f, y)
            lineTo(x, y + size)
            lineTo(x - size * 0.75f, y)
            close()
        }
        gemPaint.shader = LinearGradient(
            x, y - size, x, y + size,
            Color.parseColor("#FF5252"),
            Color.parseColor("#8B0000"),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(diamond, gemPaint)
    }

    private fun drawBottomBanner(canvas: Canvas, cx: Float, y: Float, maxR: Float) {
        val bannerW = maxR * 0.95f
        val bannerH = maxR * 0.24f
        val bannerPath = Path().apply {
            moveTo(cx - bannerW / 2f, y - bannerH * 0.3f)
            quadTo(cx, y - bannerH * 0.65f, cx + bannerW / 2f, y - bannerH * 0.3f)
            lineTo(cx + bannerW * 0.42f, y + bannerH * 0.65f)
            quadTo(cx, y + bannerH * 0.35f, cx - bannerW * 0.42f, y + bannerH * 0.65f)
            close()
        }
        crimsonPaint.style = Paint.Style.FILL
        crimsonPaint.shader = LinearGradient(
            cx - bannerW / 2f, y, cx + bannerW / 2f, y,
            intArrayOf(
                Color.parseColor("#660000"),
                Color.parseColor("#D50000"),
                Color.parseColor("#660000")
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(bannerPath, crimsonPaint)

        goldPaint.style = Paint.Style.STROKE
        goldPaint.strokeWidth = maxR * 0.022f
        goldPaint.shader = null
        goldPaint.color = Color.parseColor("#FFD700")
        canvas.drawPath(bannerPath, goldPaint)
        drawSideRuby(canvas, cx, y - bannerH * 0.55f, maxR * 0.06f)

        textPaint.textSize = bannerH * 0.72f
        val fontMetrics = textPaint.fontMetrics
        val textY = y + bannerH * 0.15f - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText("VIP 8", cx, textY, textPaint)
    }

    private fun drawEmbers(canvas: Canvas, cx: Float, cy: Float, maxR: Float) {
        glowPaint.shader = null
        for (e in embers) {
            val rad = Math.toRadians(e.angle.toDouble())
            val ex = cx + maxR * e.distRatio * cos(rad).toFloat()
            val ey = cy + maxR * e.distRatio * sin(rad).toFloat()
            glowPaint.color = Color.argb(e.alpha, 255, Random.nextInt(160, 230), 30)
            canvas.drawCircle(ex, ey, e.size, glowPaint)
        }
    }

    private fun drawFireBurstWave(
        canvas: Canvas, cx: Float, cy: Float, innerR: Float, maxR: Float, phase: Float
    ) {
        val alpha = ((1f - phase) * 230).toInt().coerceIn(0, 255)
        val sweepAngle = phase * 360f
        val waveRadius = innerR + (maxR * 0.25f) * sin(phase * PI).toFloat()
        val firePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxR * 0.18f * (1f - phase * 0.4f)
            strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(alpha, 255, 100, 0),
                    Color.argb(alpha, 255, 220, 50),
                    Color.TRANSPARENT
                ),
                null
            )
        }
        canvas.save()
        canvas.rotate(sweepAngle, cx, cy)
        canvas.drawCircle(cx, cy, waveRadius, firePaint)
        canvas.restore()
    }
}
