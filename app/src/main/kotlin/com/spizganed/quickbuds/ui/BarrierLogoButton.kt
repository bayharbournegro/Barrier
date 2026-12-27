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
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import com.spizganed.quickbuds.R

/** The * in the top left. Tap: it rolls right, reveals "Barrier", settles on the corner, opens the menu. */
class BarrierLogoButton(context: Context, private val onOpen: () -> Unit) : View(context) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val letterB = context.getDrawable(R.drawable.barrier_b)!!
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        contentDescription = "Barrier menu"
        isClickable = true
        setOnClickListener { roll() }
    }

    private fun roll() {
        if (animator?.isRunning == true) return
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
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
            progress = 0f
            requestLayout()
            invalidate()
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(((48 + 112 * progress) * d).toInt(), (48 * d).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val accent = context.getSharedPreferences("barrier", Context.MODE_PRIVATE)
            .getInt("accent", Color.rgb(255, 214, 10))

        // The name appears behind the rolling star.
        val starX = (24 + 118 * progress) * d
        canvas.save()
        canvas.clipRect(0f, 0f, if (progress >= 1f) width.toFloat() else starX - 14 * d, height.toFloat())
        if (progress > 0f) {
            letterB.setBounds((6 * d).toInt(), (11 * d).toInt(), (31 * d).toInt(), (38 * d).toInt())
            letterB.draw(canvas)
            paint.color = Color.WHITE
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 28 * d
            val room = 98 * d
            paint.textScaleX = 1f
            val wide = paint.measureText("arrier")
            if (wide > room) paint.textScaleX = room / wide
            canvas.drawText("arrier", 31 * d, 35 * d, paint)
        }
        canvas.restore()

        // Big in the middle at first, smaller up on the corner of the last "r" at the end.
        val size = (16 - 7 * progress) * d
        canvas.save()
        canvas.translate(starX, (24 - 9 * progress) * d)
        canvas.rotate(720f * progress)
        paint.color = accent
        repeat(5) {
            canvas.drawRect(-size * 0.19f, -size, size * 0.19f, 0f, paint)
            canvas.rotate(72f)
        }
        canvas.drawCircle(0f, 0f, size * 0.19f, paint)
        canvas.restore()
    }

    companion object {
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
