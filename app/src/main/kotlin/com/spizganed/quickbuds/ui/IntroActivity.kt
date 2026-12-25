package com.spizganed.quickbuds.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.animation.LinearInterpolator
import com.spizganed.quickbuds.R

class IntroActivity : Activity() {
    private var animator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App already open: just return to it, no intro.
        if (!isTaskRoot) {
            finish()
            return
        }
        val view = IntroView(this)
        setContentView(view)
        animator = ValueAnimator.ofFloat(0f, DURATION).apply {
            duration = DURATION.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener {
                view.time = it.animatedValue as Float
                view.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    startActivity(Intent(this@IntroActivity, MainActivity::class.java))
                    finish()
                }
            })
            start()
        }
    }

    override fun onDestroy() {
        animator?.removeAllListeners()
        animator?.cancel()
        super.onDestroy()
    }

    private class IntroView(context: Context) : View(context) {
        var time = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val letterB = context.getDrawable(R.drawable.barrier_b)!!

        override fun onDraw(canvas: Canvas) {
            val u = minOf(width, height) / 390f
            val cx = width / 2f
            val cy = height / 2f

            if (time < GROW_END) {
                // Black star spins and grows on white.
                canvas.drawColor(Color.WHITE)
                val p = time / GROW_END
                val scale = 0.5f + 34f * p * p * p
                drawStar(canvas, cx, cy, 40f * u * scale, 720f * p, Color.BLACK)
                // Fade the last gaps to solid black.
                if (p > 0.8f) {
                    canvas.drawColor(Color.argb((255 * (p - 0.8f) / 0.2f).toInt(), 0, 0, 0))
                }
                return
            }

            canvas.drawColor(Color.BLACK)
            val alpha = ((time - GROW_END) / 400f).coerceIn(0f, 1f)

            paint.color = Color.WHITE
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 54f * u
            paint.alpha = (255 * alpha).toInt()

            val bHeight = 46f * u
            val bWidth = bHeight * 31.6f / 34f
            val textWidth = paint.measureText("ARRIER")
            val left = cx - (bWidth + textWidth) / 2f
            val baseline = cy + 20f * u

            letterB.setBounds(
                left.toInt(), (baseline - bHeight + 3f * u).toInt(),
                (left + bWidth).toInt(), (baseline + 3f * u).toInt()
            )
            letterB.alpha = (255 * alpha).toInt()
            letterB.draw(canvas)
            canvas.drawText("ARRIER", left + bWidth, baseline, paint)

            if (alpha > 0.3f) {
                drawStar(
                    canvas, left + bWidth + textWidth + 10f * u, baseline - 40f * u,
                    16f * u, (time - GROW_END) * 0.36f, Color.rgb(255, 214, 10)
                )
            }
        }

        private fun drawStar(canvas: Canvas, x: Float, y: Float, r: Float, angle: Float, color: Int) {
            paint.color = color
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(angle)
            repeat(5) {
                canvas.drawRect(-r * 0.2f, -r, r * 0.2f, 0f, paint)
                canvas.rotate(72f)
            }
            canvas.drawCircle(0f, 0f, r * 0.2f, paint)
            canvas.restore()
        }
    }

    private companion object {
        const val GROW_END = 1400f
        const val DURATION = 3000f
    }
}
