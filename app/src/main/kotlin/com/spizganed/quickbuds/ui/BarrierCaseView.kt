package com.spizganed.quickbuds.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

class BarrierCaseView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** Called with "ANC", "Transparency" or "Off" when the slider is let go. */
    var onMode: (String) -> Unit = {}

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var connected = false
    private var left = -1
    private var box = -1
    private var right = -1
    private var mode = -1
    private var pick = -1
    private var pill = 0f
    private var pillAnimator: ValueAnimator? = null
    private var open = 0f
    private var spin = 0f
    private var pulse = 0f
    private val yellow = Color.rgb(255, 214, 10)
    private val accent get() = context.getSharedPreferences("barrier", Context.MODE_PRIVATE).getInt("accent", yellow)

    fun setState(isConnected: Boolean, l: Int, c: Int, r: Int) {
        left = l; box = c; right = r
        if (isConnected != connected) {
            connected = isConnected
            animate(open, if (connected) 1f else 0f, 450) { open = it }
            if (connected) {
                spinStar()
                animate(0f, 3f, 2100) { pulse = it }
            }
        }
        invalidate()
    }

    fun setMode(name: String) {
        mode = when (name) {
            "Transparency" -> 1
            "Off" -> 2
            "Adaptive" -> -1
            else -> 0
        }
        if (pick < 0 && mode >= 0) glide(mode)
        invalidate()
    }

    private fun animate(from: Float, to: Float, ms: Long, set: (Float) -> Unit) {
        ValueAnimator.ofFloat(from, to).apply {
            duration = ms
            addUpdateListener { set(it.animatedValue as Float); invalidate() }
            start()
        }
    }

    private fun spinStar() = animate(0f, 720f, 900) { spin = it }

    // Springy move to a slot, same feel as the dock.
    private fun glide(to: Int) {
        pillAnimator?.cancel()
        pillAnimator = ValueAnimator.ofFloat(pill, to.toFloat()).apply {
            duration = 380
            interpolator = android.view.animation.OvershootInterpolator(1.4f)
            addUpdateListener { pill = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun tick() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, w * 360 / 390)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val u = width / 390f
        val x = e.x / u
        val y = e.y / u + 70
        val slot = ((x - 117) / 52).toInt().coerceIn(0, 2)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (connected && x in 117f..273f && y in 230f..294f) {
                    parent.requestDisallowInterceptTouchEvent(true)
                    pick = slot
                    tick()
                    glide(slot)
                } else if (x in 165f..225f && y < 200) {
                    tick()
                    spinStar()
                } else return false
            }
            MotionEvent.ACTION_MOVE -> if (pick >= 0) {
                // The pill stays under the finger.
                pillAnimator?.cancel()
                pill = ((x - 147f) / 48f).coerceIn(0f, 2f)
                if (slot != pick) { pick = slot; tick() }
            }
            MotionEvent.ACTION_UP -> if (pick >= 0) {
                mode = pick
                pick = -1
                glide(mode)
                tick()
                onMode(arrayOf("ANC", "Transparency", "Off")[mode])
            }
            MotionEvent.ACTION_CANCEL -> { pick = -1; glide(mode.coerceAtLeast(0)) }
        }
        invalidate()
        return true
    }

    private fun level(v: Int) = when {
        v >= 50 -> Color.rgb(48, 209, 88)
        v >= 20 -> yellow
        else -> Color.rgb(255, 69, 58)
    }

    override fun onDraw(c: Canvas) {
        c.scale(width / 390f, width / 390f)
        c.translate(0f, -70f)
        box(c, 12f, 70f, 378f, 430f, 24f, Color.rgb(48, 48, 48))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = Color.rgb(56, 56, 56)
        c.drawRoundRect(12f, 70f, 378f, 430f, 24f, 24f, paint)
        paint.style = Paint.Style.FILL

        // Lid and case
        val lidTop = 142f - 50f * open
        box(c, 109f, lidTop, 281f, lidTop + 52, 26f, Color.rgb(77, 77, 77))
        box(c, 109f, 198f, 281f, 306f, 40f, Color.rgb(61, 61, 61))

        c.save()
        c.translate(195f, lidTop + 26)
        c.rotate(spin)
        paint.color = accent
        repeat(5) {
            c.drawRect(-3f, -15f, 3f, 0f, paint)
            c.rotate(72f)
        }
        c.drawCircle(0f, 0f, 3f, paint)
        c.restore()

        // Status dot: white flashes on connect, then the lower bud's color
        val low = listOf(left, right).filter { it >= 0 }.minOrNull() ?: -1
        paint.color = when {
            !connected || low < 0 -> Color.rgb(73, 69, 79)
            pulse > 0f && pulse < 3f -> Color.WHITE
            else -> level(low)
        }
        if (connected && pulse > 0f && pulse < 3f) {
            paint.alpha = (255 * (0.4f + 0.6f * Math.abs(Math.sin(pulse * Math.PI)))).toInt()
        }
        c.drawCircle(195f, 220f, 6f, paint)

        // Screen and mode slider
        box(c, 117f, 236f, 273f, 288f, 26f, Color.BLACK)
        if (connected) {
            val shown = if (pick >= 0) pick else mode
            if (shown >= 0) box(c, 123f + 48 * pill, 242f, 171f + 48 * pill, 282f, 20f, accent)
            arrayOf("ANC", "Trans", "Off").forEachIndexed { i, label ->
                text(c, label, 147f + 48 * i, 266f, 11f, if (i == shown) Color.BLACK else Color.WHITE)
            }
        }

        bud(c, 26f, false)
        bud(c, 364f, true)
        ring(c, 65f, "Left", left)
        ring(c, 195f, "Case", box)
        ring(c, 325f, "Right", right)
    }

    private fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(l, t, r, b, radius, radius, paint)
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        paint.color = color
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        c.drawText(s, x, y, paint)
    }

    private fun bud(c: Canvas, x: Float, mirrored: Boolean) {
        c.save()
        c.translate(x, 222f)
        c.scale(if (mirrored) -1.77f else 1.77f, 1.77f)
        val alpha = if (connected) 255 else 90
        paint.color = Color.rgb(202, 196, 208)
        paint.alpha = alpha
        c.drawRoundRect(22f, 14f, 31f, 46f, 4.5f, 4.5f, paint)
        paint.color = Color.rgb(121, 116, 126)
        paint.alpha = alpha
        c.drawOval(3f, 9f, 15f, 25f, paint)
        paint.color = Color.rgb(202, 196, 208)
        paint.alpha = alpha
        c.drawOval(9f, 3f, 35f, 27f, paint)
        c.restore()
    }

    private fun ring(c: Canvas, x: Float, name: String, value: Int) {
        val known = connected && value >= 0
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.color = Color.rgb(56, 56, 56)
        c.drawCircle(x, 358f, 29f, paint)
        if (known) {
            paint.color = level(value)
            c.drawArc(x - 29, 329f, x + 29, 387f, -90f, 3.6f * value, false, paint)
        }
        paint.style = Paint.Style.FILL
        text(c, if (known) "$value%" else "--", x, 363f, 14f, Color.WHITE)
        text(c, name, x, 406f, 12f, Color.WHITE)
    }
}
