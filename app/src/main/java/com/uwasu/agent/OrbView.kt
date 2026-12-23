package com.uwasu.agent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.os.SystemClock
import kotlin.math.sin

/**
 * Lightweight custom assistant orb. Drawn natively so it works without
 * image assets or a Compose dependency.
 */
class OrbView(context: Context) : View(context) {

    var mode: String = "idle"
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cyan = 0xFF55E7FF.toInt()
    private val blue = 0xFF3978FF.toInt()
    private val violet = 0xFF9B7BFF.toInt()

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "Uwasu voice assistant. Tap to speak."
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) * 0.29f).coerceAtLeast(1f)
        val elapsed = SystemClock.uptimeMillis() / 1000f
        val pulse = when (mode) {
            "listening" -> 1f + 0.09f * sin(elapsed * 5f)
            "thinking" -> 1f + 0.045f * sin(elapsed * 8f)
            "speaking" -> 1f + 0.07f * sin(elapsed * 10f)
            else -> 1f + 0.025f * sin(elapsed * 2f)
        }
        val r = radius * pulse

        val accent = when (mode) {
            "listening" -> 0xFF55FFB2.toInt()
            "thinking" -> violet
            "speaking" -> cyan
            else -> blue
        }

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, r * 1.75f,
            intArrayOf(0x6655E7FF, 0x223978FF, 0x003978FF),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 1.75f, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = accent
        paint.alpha = 115
        canvas.drawCircle(cx, cy, r * 1.27f, paint)

        paint.strokeWidth = 1.4f
        paint.alpha = 75
        canvas.drawCircle(cx, cy, r * 1.43f, paint)

        paint.style = Paint.Style.FILL
        paint.alpha = 255
        paint.shader = RadialGradient(
            cx - r * 0.28f, cy - r * 0.32f, r * 1.45f,
            intArrayOf(0xFFFFFFFF.toInt(), accent, 0xFF102A59.toInt(), 0xFF070B18.toInt()),
            floatArrayOf(0f, 0.22f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = 0x99FFFFFF.toInt()
        canvas.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.FILL

        // A small highlight gives the orb depth without external assets.
        paint.color = 0xAAFFFFFF.toInt()
        canvas.drawCircle(cx - r * 0.32f, cy - r * 0.38f, r * 0.09f, paint)

        if (isAttachedToWindow) postInvalidateDelayed(70L)
    }
}
