package com.spizganed.quickbuds.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewAnimationUtils
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import com.spizganed.quickbuds.R

/** The page-change animations and the refresh rate choice. */
object BarrierAnimations {
    val styles = listOf("Morph", "Slide", "Fade", "Smooth", "CRT", "Iris", "Shutter", "None")

    private fun prefs(c: Context) = c.getSharedPreferences("barrier", Context.MODE_PRIVATE)
    fun style(c: Context) = prefs(c).getString("animation", "Morph") ?: "Morph"
    fun setStyle(c: Context, name: String) = prefs(c).edit().putString("animation", name).apply()
    fun rate(c: Context) = prefs(c).getInt("rate", 0)
    fun setRate(c: Context, hz: Int) = prefs(c).edit().putInt("rate", hz).apply()

    /** Screen modes at the current resolution. */
    @Suppress("DEPRECATION")
    private fun modes(a: Activity) = a.windowManager.defaultDisplay.let { d ->
        d.supportedModes.filter { it.physicalWidth == d.mode.physicalWidth && it.physicalHeight == d.mode.physicalHeight }
    }

    fun rates(a: Activity) = modes(a).map { Math.round(it.refreshRate) }.distinct().sorted()

    /** 0 is adaptive: Android decides. This is a request; battery saver can override it. */
    fun applyRate(a: Activity) {
        val hz = rate(a)
        val params = a.window.attributes
        params.preferredDisplayModeId = modes(a).firstOrNull { Math.round(it.refreshRate) == hz }?.modeId ?: 0
        a.window.attributes = params
    }

    /** [direction] is 1 when moving right along the dock, -1 when moving left. */
    fun play(page: View, style: String, direction: Int) {
        page.animate().cancel()
        page.alpha = 1f
        page.translationX = 0f
        page.scaleX = 1f
        page.scaleY = 1f
        page.clipBounds = null
        if (style == "None" || page.width == 0) return
        // Morph needs two pages; the preview on this one shows its soft zoom.
        val look = if (style == "Morph") "Smooth" else style
        val d = page.resources.displayMetrics.density
        page.pivotX = page.width / 2f
        page.pivotY = minOf(page.height, page.resources.displayMetrics.heightPixels) / 2f
        var time = 260L
        var curve: android.view.animation.Interpolator = DecelerateInterpolator(2f)
        when (look) {
            "Fade" -> page.alpha = 0f
            "Smooth" -> {
                page.alpha = 0f
                page.scaleX = 0.92f
                page.scaleY = 0.92f
                time = 380
                curve = OvershootInterpolator(0.8f)
            }
            "CRT" -> {
                page.scaleY = 0.005f
                page.scaleX = 0.7f
                time = 330
            }
            "Iris" -> {
                val x = page.width / 2
                val y = page.pivotY.toInt()
                val end = Math.hypot(x.toDouble(), y.toDouble()).toFloat()
                ViewAnimationUtils.createCircularReveal(page, x, y, 0f, end).setDuration(420).start()
                return
            }
            "Shutter" -> {
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 360
                    addUpdateListener {
                        val t = it.animatedValue as Float
                        page.clipBounds = if (t < 1f) Rect(0, 0, page.width, (page.height * t).toInt()) else null
                    }
                    start()
                }
                return
            }
            else -> {
                page.alpha = 0f
                page.translationX = 56 * direction * d
            }
        }
        page.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f)
            .setDuration(time).setInterpolator(curve).start()
    }
}

class AnimationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeRes.select(this)
        super.onCreate(savedInstanceState)
        show()
        BarrierDock.attach(this, 2)
    }

    private fun show() {
        val root = SettingRowFactory.screen(this)
        fun heading(text: String) = root.addView(
            SettingRowFactory.sectionLabel(this, R.string.theme_title).apply { this.text = text }
        )
        fun options(labels: List<String>, selected: Int, pick: (Int) -> Unit) {
            val card = SettingRowFactory.card(this)
            labels.forEachIndexed { i, label ->
                val row = SettingRowFactory.build(this, 0, 0, 0, null) { pick(i) }
                row.findViewWithTag<TextView>(SettingRowFactory.TITLE_TAG).text =
                    if (i == selected) "$label  ✓" else label
                SettingRowFactory.addRow(card, row)
            }
            root.addView(card)
        }

        heading("Page animation")
        val styles = BarrierAnimations.styles
        options(styles, styles.indexOf(BarrierAnimations.style(this))) { i ->
            BarrierAnimations.setStyle(this, styles[i])
            show()
            // Preview it on this page.
            val content = findViewById<android.view.ViewGroup>(android.R.id.content)
            content.getChildAt(0).post { BarrierAnimations.play(content.getChildAt(0), styles[i], 1) }
        }

        heading("Refresh rate")
        val rates = listOf(0) + BarrierAnimations.rates(this)
        options(rates.map { if (it == 0) "Adaptive" else "$it Hz" }, rates.indexOf(BarrierAnimations.rate(this))) { i ->
            BarrierAnimations.setRate(this, rates[i])
            BarrierAnimations.applyRate(this)
            show()
        }

        val page = android.widget.ScrollView(this).apply {
            setBackgroundColor(ThemeRes.color(this@AnimationActivity, R.attr.appColorBg))
            addView(root)
        }
        // Choosing an option rebuilds the page, so the dock is added again.
        val rebuilt = findViewById<android.view.ViewGroup>(android.R.id.content).childCount > 0
        setContentView(page)
        if (rebuilt) BarrierDock.attach(this, 2)
    }
}
