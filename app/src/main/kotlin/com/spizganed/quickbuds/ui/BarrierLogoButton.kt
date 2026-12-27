package com.spizganed.quickbuds.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import com.spizganed.quickbuds.R

/** The * in the top left. Tap: it rolls right, reveals "Barrier", settles on the corner, opens the menu. */
class BarrierLogoButton(context: Context, private val onOpen: () -> Unit) : View(context) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val letterB = context.getDrawable(R.drawable.barrier_b)!!
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var fixed = false

    /** The finished logo, for use as a page title. */
    fun showFull() {
        fixed = true
        progress = 1f
        isClickable = false
        contentDescription = "Barrier"
    }

    init {
        contentDescription = "Barrier menu"
        isClickable = true
        setOnClickListener { roll() }
    }

    private fun roll() {
        if (animator?.isRunning == true) return
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                requestLayout()
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    // Short pause so the name can be read.
                    postDelayed({ onOpen() }, 250)
                }
            })
            start()
        }
    }

    // Back on the home screen: just the star again.
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            progress = if (fixed) 1f else 0f
            requestLayout()
            invalidate()
        }
    }

    /** Where the word ends: the B (up to 31dp) plus "arrier". */
    private fun textEnd(): Float {
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 28 * d
        return 31 * d + paint.measureText("arrier")
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val closed = 48 * d
        val open = textEnd() + 24 * d
        val reveal = (progress / ROLL).coerceAtMost(1f)
        setMeasuredDimension((closed + (open - closed) * reveal).toInt(), closed.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val accent = context.getSharedPreferences("barrier", Context.MODE_PRIVATE)
            .getInt("accent", Color.rgb(255, 214, 10))
        val end = textEnd()
        // Part one: roll at full size. Part two: shrink onto the corner of the last "r".
        val roll = (progress / ROLL).coerceAtMost(1f)
        val t = ((progress - ROLL) / (1f - ROLL)).coerceIn(0f, 1f)
        val settle = t * t * (3 - 2 * t)

        val big = 16 * d
        val rollEnd = end + 6 * d
        val rollX = 24 * d + (rollEnd - 24 * d) * roll
        val x = rollX + (end + 7 * d - rollX) * settle
        val y = 24 * d - 12 * d * settle
        val size = big - 9 * d * settle

        // The word is uncovered behind the star as it rolls along.
        if (progress > 0f) {
            canvas.save()
            canvas.clipRect(0f, 0f, if (roll >= 1f) end else rollX - big * 0.5f, height.toFloat())
            letterB.setBounds((6 * d).toInt(), (11 * d).toInt(), (31 * d).toInt(), (38 * d).toInt())
            letterB.draw(canvas)
            paint.color = Color.WHITE
            canvas.drawText("arrier", 31 * d, 35 * d, paint)
            canvas.restore()
        }

        canvas.save()
        canvas.translate(x, y)
        // Turns as far as it travels, like a wheel.
        canvas.rotate(Math.toDegrees(((rollX - 24 * d) / big).toDouble()).toFloat())
        paint.color = accent
        repeat(5) {
            canvas.drawRect(-size * 0.19f, -size, size * 0.19f, 0f, paint)
            canvas.rotate(72f)
        }
        canvas.drawCircle(0f, 0f, size * 0.19f, paint)
        canvas.restore()
    }

    companion object {
        private const val ROLL = 0.7f

        /** Puts the logo where [old] is. The menu still opens through the old button's click. */
        fun replace(old: View) {
            val row = old.parent as ViewGroup
            val logo = BarrierLogoButton(old.context) { old.performClick() }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.marginEnd = (8 * old.resources.displayMetrics.density).toInt()
            row.addView(logo, row.indexOfChild(old), params)
            old.visibility = GONE
        }
    }
}
