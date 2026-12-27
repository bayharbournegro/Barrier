package com.spizganed.quickbuds.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.spizganed.quickbuds.R

/**
 * About: icon, name, version and tagline, a GitHub button and a Ko-fi one (both open the
 * phone's default browser; no Ko-fi button while [KOFI_URL] is null), and the license with a pointer to the credits.
 */
class AboutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeRes.select(this)
        super.onCreate(savedInstanceState)
        val p = ThemeRes.palette(this)
        val dp = { v: Float -> ThemeRes.dp(this, v) }
        val root = SettingRowFactory.screen(this)

        root.addView(ImageView(this).apply {
            setImageDrawable(ThemeRes.tint(this@AboutActivity, R.drawable.ic_launcher_foreground, ThemeRes.palette(this@AboutActivity).accent))
            background = ThemeRes.pill(this@AboutActivity, ThemeRes.palette(this@AboutActivity).card, 60f)
            layoutParams = LinearLayout.LayoutParams(dp(120f), dp(120f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(12f)
            }
        })
        root.addView(TextView(this).apply {
            setText(R.string.app_name)
            textSize = 24f
            typeface = ThemeRes.headline(context)
            setTextColor(p.text)
            gravity = Gravity.CENTER
            setPadding(0, dp(10f), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.about_version, UpdateChecker.installed(this@AboutActivity))
            textSize = 14f
            setTextColor(p.textSecondary)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            setText(R.string.about_tagline)
            textSize = 15f
            setTextColor(p.text)
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(14f), dp(8f), 0)
        })

        root.addView(SettingRowFactory.sectionLabel(this, R.string.about_license_title))
        root.addView(SettingRowFactory.card(this).apply {
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            addView(TextView(this@AboutActivity).apply {
                setText(R.string.about_license_body)
                textSize = 14f
                setTextColor(p.textSecondary)
                setLineSpacing(0f, 1.15f)
            })
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.background)
            addView(root)
        })
    }

    /** Hands the link to the default browser; a phone with none just does nothing. */
    private fun open(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    companion object {
        const val GITHUB_URL = "https://github.com/spizganed/QuickBuds"
        const val DISCORD_URL = "https://discord.gg/pvsnEf9TrZ"
        /** Null hides the button (it was hidden until the page existed). */
        val KOFI_URL: String? = "https://ko-fi.com/spizganed"
    }
}
