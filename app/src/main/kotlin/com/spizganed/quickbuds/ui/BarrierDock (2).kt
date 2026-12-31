package com.spizganed.quickbuds.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.media.AudioManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.spizganed.quickbuds.R

class BarrierDock(private val activity: Activity, private val current: Int) : View(activity) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val names = arrayOf("Home", "EQ", "Settings")
    private var selected = current
    private var position = current.toFloat()
    private var held = false
    private var animator: ValueAnimator? = null

    private val prefs = activity.getSharedPreferences("barrier", Context.MODE_PRIVATE)
    private val accent get() = prefs.getInt("accent", Color.rgb(255, 214, 10))
    private val colors = intArrayOf(
        Color.rgb(255, 214, 10), Color.rgb(255, 69, 58), Color.rgb(48, 209, 88),
        Color.rgb(63, 169, 255), Color.rgb(191, 122, 255), Color.rgb(217, 119, 87)
    )

    private fun moveTo(tab: Int) {
        selected = tab
        animator?.cancel()
        animator = ValueAnimator.ofFloat(position, tab.toFloat()).apply {
            duration = 380
            interpolator = OvershootInterpolator(1.4f)
            addUpdateListener { position = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun feedback() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.3f)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val top = height - 74 * d
        // Color dots, shown above the dock on the Theme page.
        if (activity is ThemeActivity && e.actionMasked == MotionEvent.ACTION_DOWN && e.y >= top - 58 * d && e.y < top - 6 * d) {
            val i = ((e.x - 15 * d) / (42 * d)).toInt().coerceIn(0, colors.size - 1)
            prefs.edit().putInt("accent", colors[i]).apply()
            feedback()
            invalidate()
            return true
        }
        if (!held && e.actionMasked == MotionEvent.ACTION_UP) return true
        if (!held && e.actionMasked == MotionEvent.ACTION_MOVE) return true
        if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y < top) return false
        val tab = (e.x / width * 3).toInt().coerceIn(0, 2)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (!held) parent.requestDisallowInterceptTouchEvent(true)
                held = true
                if (tab != selected) { feedback(); moveTo(tab) }
                invalidate()
            }
            MotionEvent.ACTION_UP -> { held = false; invalidate(); open(selected) }
            MotionEvent.ACTION_CANCEL -> { held = false; moveTo(current) }
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun open(tab: Int) {
        // From the Theme page, the Settings tab goes back to Settings.
        if (tab == 2 && (activity is ThemeActivity || activity is AnimationActivity)) {
            activity.finish()
            return
        }
        if (tab == current) {
            if (tab == 0) activity.findViewById<ScrollView>(R.id.mainScroll)?.smoothScrollTo(0, 0)
            return
        }
        snapshot = capture()
        if (tab != 0) {
            val page = if (tab == 1) EqActivity::class.java else SettingsActivity::class.java
            activity.startActivity(Intent(activity, page).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
        if (current != 0) activity.finish()
        activity.overridePendingTransition(0, 0)
    }

    // Coming back to a page: highlight its own tab again.
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            selected = current; position = current.toFloat(); invalidate()
            BarrierAnimations.applyRate(activity)
            transition(activity, current)
        }
    }

    /** A picture of this page without the dock. */
    private fun capture(): android.graphics.Bitmap? = try {
        val root = activity.window.decorView
        val picture = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        visibility = INVISIBLE
        root.draw(Canvas(picture))
        visibility = VISIBLE
        picture
    } catch (e: Exception) {
        visibility = VISIBLE
        null
    }

    override fun onDraw(canvas: Canvas) {
        val top = height - 74 * d
        fill(Color.argb(235, 37, 37, 37))
        canvas.drawRoundRect(0f, top, width.toFloat(), height.toFloat(), 37 * d, 37 * d, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.9f * d
        paint.color = Color.rgb(98, 98, 98)
        canvas.drawRoundRect(d, top + d, width - d, height - d, 36 * d, 36 * d, paint)

        val pillLeft = (6 + 70 * position) * d
        fill(Color.argb(92, 255, 255, 255))
        canvas.drawRoundRect(pillLeft, top + 6 * d, pillLeft + 130 * d, height - 6 * d, 31 * d, 31 * d, paint)

        var x = 6 * d
        for (i in names.indices) {
            val near = (1f - Math.abs(position - i)).coerceIn(0f, 1f)
            val w = (70 + 60 * near) * d
            val color = if (i == selected) accent else Color.WHITE
            val cy = top + 37 * d
            fill(Color.WHITE)
            paint.textSize = 15 * d
            paint.typeface = Typeface.DEFAULT_BOLD
            val label = if (i == selected) paint.measureText(names[i]) + 8 * d else 0f
            val iconX = x + (w - 26 * d - label) / 2 + 13 * d
            icon(canvas, i, iconX, cy, color)
            if (i == selected) {
                fill(color)
                canvas.drawText(names[i], iconX + 21 * d, cy + 5 * d, paint)
            }
            x += w
        }

        if (activity is ThemeActivity && !held) {
            fill(Color.argb(245, 37, 37, 37))
            canvas.drawRoundRect(7 * d, top - 56 * d, width - 7 * d, top - 8 * d, 24 * d, 24 * d, paint)
            colors.forEachIndexed { i, color ->
                val x = (36 + 42 * i) * d
                fill(color)
                canvas.drawCircle(x, top - 32 * d, 13 * d, paint)
                if (color == accent) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2 * d
                    paint.color = Color.WHITE
                    canvas.drawCircle(x, top - 32 * d, 17 * d, paint)
                }
            }
        }

        if (held) {
            val bx = (71 + 70 * position) * d
            fill(Color.argb(240, 61, 61, 61))
            canvas.drawCircle(bx, top - 46 * d, 34 * d, paint)
            icon(canvas, selected, bx, top - 46 * d, accent)
        }
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun icon(canvas: Canvas, tab: Int, x: Float, y: Float, color: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f * d
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = color
        fun line(a: Int, b: Int, c: Int, e: Int) =
            canvas.drawLine(x + a * d, y + b * d, x + c * d, y + e * d, paint)
        when (tab) {
            0 -> {
                val p = Path()
                p.moveTo(x - 11 * d, y - d)
                p.lineTo(x, y - 11 * d)
                p.lineTo(x + 11 * d, y - d)
                p.moveTo(x - 8 * d, y - 3 * d)
                p.lineTo(x - 8 * d, y + 10 * d)
                p.lineTo(x + 8 * d, y + 10 * d)
                p.lineTo(x + 8 * d, y - 3 * d)
                canvas.drawPath(p, paint)
            }
            1 -> {
                line(-8, -10, -8, 10); line(0, -10, 0, 10); line(8, -10, 8, 10)
                line(-11, 3, -5, 3); line(-3, -4, 3, -4); line(5, 5, 11, 5)
            }
            else -> {
                // Big five-arm star, like the app's *.
                paint.strokeWidth = 4.5f * d
                for (k in 0 until 5) {
                    val a = Math.toRadians(k * 72.0 - 90)
                    canvas.drawLine(
                        x, y,
                        x + (12 * d * Math.cos(a)).toFloat(), y + (12 * d * Math.sin(a)).toFloat(), paint
                    )
                }
            }
        }
    }

    companion object {
        private var lastTab = 0
        private var snapshot: android.graphics.Bitmap? = null

        /** Squeeze into a rounded tile, turn into the new page, spring back open. Both share one shape. */
        private fun morph(activity: Activity, content: android.view.ViewGroup, cover: View, page: View) {
            val d = activity.resources.displayMetrics.density
            var corner = 0f
            val shape = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    // Only what is on screen: a scrolling page can be much taller.
                    outline.setRoundRect(0, 0, view.width, minOf(view.height, content.height), corner)
                }
            }
            val views = listOf(page, cover)
            views.forEach {
                it.outlineProvider = shape
                it.clipToOutline = true
                it.pivotX = content.width / 2f
                it.pivotY = content.height / 2f
            }
            val spring = OvershootInterpolator(1.1f)
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 560
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener {
                    val t = it.animatedValue as Float
                    // 0 = full screen, 1 = squeezed.
                    val squeeze = if (t < 0.4f) {
                        val p = t / 0.4f
                        p * p * (3 - 2 * p)
                    } else 1f - spring.getInterpolation((t - 0.4f) / 0.6f)
                    corner = 56 * d * squeeze.coerceIn(0f, 1f)
                    views.forEach { v ->
                        v.scaleX = 1f - 0.24f * squeeze
                        v.scaleY = 1f - 0.34f * squeeze
                        v.invalidateOutline()
                    }
                    cover.alpha = 1f - ((t - 0.3f) / 0.25f).coerceIn(0f, 1f)
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        page.clipToOutline = false
                        content.removeView(cover)
                    }
                })
                start()
            }
        }

        /** Plays the page change once, when [tab] is first shown. */
        private fun transition(activity: Activity, tab: Int) {
            val from = lastTab
            if (from == tab) return
            val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
            val page = content.getChildAt(0)
            if (page == null) {
                activity.window.decorView.post { transition(activity, tab) }
                return
            }
            lastTab = tab
            val old = snapshot
            snapshot = null
            val direction = if (tab > from) 1 else -1
            val style = BarrierAnimations.style(activity)
            if (style != "Morph" || old == null) {
                page.post { BarrierAnimations.play(page, style, direction) }
                return
            }
            // The old page sits on top, then shrinks and melts into the new one.
            val cover = android.widget.ImageView(activity).apply {
                scaleType = android.widget.ImageView.ScaleType.MATRIX
                setImageBitmap(old)
            }
            // Index 1: above the page, below the dock.
            content.addView(cover, minOf(1, content.childCount), FrameLayout.LayoutParams(-1, -1))
            page.post { morph(activity, content, cover, page) }
        }

        /** Switches off the system's own open and close animation for this screen. */
        @Suppress("DEPRECATION")
        private fun noSystemAnimation(activity: Activity) {
            activity.window.setWindowAnimations(0)
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                activity.overridePendingTransition(0, 0)
            }
        }

        private fun scrollOf(view: View?): ScrollView? {
            if (view is ScrollView) return view
            if (view is android.view.ViewGroup) {
                for (i in 0 until view.childCount) scrollOf(view.getChildAt(i))?.let { return it }
            }
            return null
        }

        fun attach(activity: Activity, tab: Int = 0) {
            noSystemAnimation(activity)
            transition(activity, tab)
            val dock = BarrierDock(activity, tab)
            val d = activity.resources.displayMetrics.density
            val params = FrameLayout.LayoutParams(
                (282 * d).toInt(), (160 * d).toInt(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            params.bottomMargin = (16 * d).toInt()
            // Wait until the page has built its layout, or setContentView would remove the dock.
            activity.window.decorView.post {
                // Let Settings and Theme scroll far enough to clear the dock.
                // End the page's scroll area above the dock, so the last row is always reachable.
                if (tab == 2) scrollOf(activity.findViewById(android.R.id.content))?.let {
                    val extra = ((if (activity is ThemeActivity) 160 else 108) * d).toInt()
                    (it.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { lp ->
                        lp.bottomMargin = extra
                        it.layoutParams = lp
                    }
                }
                activity.addContentView(dock, params)
            dock.post {
                val bars = ViewCompat.getRootWindowInsets(dock)
                    ?.getInsets(WindowInsetsCompat.Type.systemBars())
                params.bottomMargin = (16 * d).toInt() + (bars?.bottom ?: 0)
                dock.layoutParams = params
            }
            }
        }
    }
}
