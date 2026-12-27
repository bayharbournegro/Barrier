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
        setMeasuredDimension(w, w * 376 / 390)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val u = width / 390f
        val x = e.x / u
        val y = e.y / u + 68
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
        c.translate(0f, -68f)
        box(c, 12f, 70f, 378f, 430f, 24f, Color.rgb(48, 48, 48))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.rgb(56, 56, 56)
        c.drawRoundRect(12f, 70f, 378f, 430f, 24f, 24f, paint)
        paint.style = Paint.Style.FILL

        caseBody(c)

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

    /** A case that opens like a real one: the lid tips back on a hinge behind the base. */
    private fun caseBody(c: Canvas) {
        val shell = Color.rgb(77, 77, 77)
        val body = Color.rgb(61, 61, 61)

        // Inside of the lid, standing up behind the base.
        val up = ((open - 0.5f) * 2f).coerceIn(0f, 1f)
        if (up > 0f) {
            val top = 194f - 76f * up
            rounded(c, 111f, top, 279f, 196f, 44f, 10f, shell)
            rounded(c, 119f, top + 7 * up, 271f, 192f, 38f, 8f, Color.rgb(38, 38, 38))
            star(c, 195f, top + 36 * up, up)
        }

        rounded(c, 109f, 198f, 281f, 306f, 8f, 44f, body)
        box(c, 118f, 206f, 122f, 270f, 2f, Color.argb(28, 255, 255, 255)) // side shine
        box(c, 181f, 297f, 209f, 301f, 2f, Color.rgb(30, 30, 30)) // charging port

        if (open > 0f) {
            // Open top: rim and the two bud wells.
            val h = 12f * (open * 2f).coerceAtMost(1f)
            paint.color = Color.rgb(96, 96, 96)
            c.drawOval(111f, 198f - h, 279f, 198f + h, paint)
            paint.color = Color.rgb(24, 24, 24)
            c.drawOval(117f, 198f - h * 0.75f, 273f, 198f + h * 0.75f, paint)
            paint.color = Color.rgb(5, 5, 5)
            c.drawOval(132f, 198f - h * 0.5f, 180f, 198f + h * 0.5f, paint)
            c.drawOval(210f, 198f - h * 0.5f, 258f, 198f + h * 0.5f, paint)
        }

        // Hinge ends peeking out at the back.
        box(c, 106f, 192f, 116f, 204f, 3f, Color.rgb(170, 170, 175))
        box(c, 274f, 192f, 284f, 204f, 3f, Color.rgb(170, 170, 175))

        // Outside of the lid: it gets shorter as it tips back.
        val down = (1f - open * 2f).coerceIn(0f, 1f)
        if (down > 0f) {
            val top = 197f - 54f * down
            rounded(c, 109f, top, 281f, 197f, 42f, 6f, shell)
            box(c, 150f, top + 5, 240f, top + 8, 2f, Color.argb(36, 255, 255, 255))
            box(c, 181f, 193f, 209f, 197f, 2f, Color.rgb(30, 30, 30)) // thumb notch
            star(c, 195f, top + 27 * down, down)
        }
    }

    private fun rounded(c: Canvas, l: Float, t: Float, r: Float, b: Float, top: Float, bottom: Float, color: Int) {
        val max = (b - t) / 2f
        val a = minOf(top, max)
        val z = minOf(bottom, max)
        val path = android.graphics.Path()
        path.addRoundRect(l, t, r, b, floatArrayOf(a, a, a, a, z, z, z, z), android.graphics.Path.Direction.CW)
        paint.color = color
        c.drawPath(path, paint)
    }

    private fun star(c: Canvas, x: Float, y: Float, squash: Float) {
        c.save()
        c.translate(x, y)
        c.scale(1f, squash)
        c.rotate(spin)
        paint.color = accent
        repeat(5) {
            c.drawRect(-3f, -15f, 3f, 0f, paint)
            c.rotate(72f)
        }
        c.drawCircle(0f, 0f, 3f, paint)
        c.restore()
    }

    // The home layout editor builds the old battery rings and mode row again; keep them hidden there.
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (context !is HomeLayoutActivity) return
        viewTreeObserver.addOnGlobalLayoutListener {
            for (id in intArrayOf(com.spizganed.quickbuds.R.id.statusSlot, com.spizganed.quickbuds.R.id.ancSlot)) {
                val old = rootView.findViewById<View>(id)
                if (old != null && old.visibility != GONE) old.visibility = GONE
            }
        }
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
