package com.alrafidain.tik

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/** Draws the original transparent VIP 8 dragon artwork above the live avatar. */
class Vip8DragonFrameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    private val frameBitmap: Bitmap? by lazy(LazyThreadSafetyMode.NONE) {
        runCatching {
            context.assets.open("vip8_frame/vip8_dragon_frame.webp").use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = false
        isFocusable = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bitmap = frameBitmap ?: return
        if (width <= 0 || height <= 0) return
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            framePaint
        )
    }
}
