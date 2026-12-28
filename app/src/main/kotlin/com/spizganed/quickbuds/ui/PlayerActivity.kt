package com.spizganed.quickbuds.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class PlayerActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaController? = null
    private var seeking = false
    private var actionsKey = ""
    private lateinit var art: ImageView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var seek: SeekBar
    private lateinit var times: TextView
    private lateinit var play: ImageButton
    private lateinit var extras: LinearLayout
    private lateinit var timerText: TextView

    private val refresh = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, 500)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun round(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(40).toFloat()
    }

    private fun label(size: Float, color: Int) = TextView(this).apply {
        textSize = size
        setTextColor(color)
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }

    private fun button(icon: Int, color: Int, tint: Int, width: Int, weight: Float, tap: () -> Unit) =
        ImageButton(this).apply {
            setImageResource(icon)
            setColorFilter(tint)
            background = round(color)
            layoutParams = LinearLayout.LayoutParams(width, dp(72), weight).apply { marginStart = dp(6); marginEnd = dp(6) }
            setOnClickListener { tap() }
        }

    private fun pill(text: String, tap: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = round(Color.argb(60, 255, 255, 255))
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        setOnClickListener { tap() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = resources.displayMetrics.heightPixels
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // First screen: cover art behind the controls.
        val top = FrameLayout(this)
        art = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        top.addView(art, FrameLayout.LayoutParams(-1, -1))
        top.addView(android.view.View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(235, 25, 25, 25), Color.rgb(25, 25, 25))
            )
        }, FrameLayout.LayoutParams(-1, -1))
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(116))
        }
        title = label(24f, Color.WHITE)
        artist = label(16f, Color.rgb(190, 190, 190))
        seek = SeekBar(this).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar) { seeking = true }
                override fun onStopTrackingTouch(s: SeekBar) {
                    seeking = false
                    player?.transportControls?.seekTo(s.progress * 1000L)
                }
            })
        }
        times = label(12f, Color.rgb(190, 190, 190))
        val controls = LinearLayout(this)
        controls.addView(button(android.R.drawable.ic_media_previous, Color.argb(60, 255, 255, 255), Color.WHITE, dp(72), 0f) {
            player?.transportControls?.skipToPrevious()
        })
        play = button(android.R.drawable.ic_media_play, Color.WHITE, Color.BLACK, 0, 1f) {
            val p = player ?: return@button
            if (p.playbackState?.state == PlaybackState.STATE_PLAYING) p.transportControls.pause()
            else p.transportControls.play()
        }
        controls.addView(play)
        controls.addView(button(android.R.drawable.ic_media_next, Color.argb(60, 255, 255, 255), Color.WHITE, dp(72), 0f) {
            player?.transportControls?.skipToNext()
        })
        extras = LinearLayout(this).apply { gravity = Gravity.CENTER }
        column.addView(title)
        column.addView(artist)
        column.addView(seek, LinearLayout.LayoutParams(-1, dp(44)))
        column.addView(times)
        column.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        column.addView(extras, LinearLayout.LayoutParams(-1, dp(72)).apply { topMargin = dp(12) })
        top.addView(column, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        page.addView(top, LinearLayout.LayoutParams(-1, screen))

        // Scroll down for the sleep timer.
        val sleep = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(130))
        }
        sleep.addView(label(22f, Color.WHITE).apply { text = "Sleep timer" })
        timerText = label(14f, Color.rgb(155, 155, 155))
        sleep.addView(timerText)
        val row = LinearLayout(this)
        listOf(15, 30, 45, 60).forEach { m ->
            row.addView(pill("$m min") { MediaAccessService.startTimer(applicationContext, m) })
        }
        row.addView(pill("Off") { MediaAccessService.stopTimer() })
        sleep.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        page.addView(sleep)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.rgb(25, 25, 25))
            addView(page)
        })
        BarrierDock.attach(this, 3)
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun update() {
        val left = MediaAccessService.endsAt - SystemClock.uptimeMillis()
        timerText.text = if (MediaAccessService.endsAt > 0 && left > 0) "Music pauses in ${left / 60000 + 1} min"
        else "Pause the music after a while"

        player = try {
            val sessions = (getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager)
                .getActiveSessions(ComponentName(this, MediaAccessService::class.java))
            sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
        } catch (e: SecurityException) {
            title.text = "Tap to allow access"
            artist.text = "Turn on notification access for Barrier*"
            title.setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            return
        }
        title.setOnClickListener(null)
        val p = player
        val meta = p?.metadata
        title.text = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Nothing playing"
        artist.text = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "Start a song in your music app"
        art.setImageBitmap(
            meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        )
        val state = p?.playbackState
        val playing = state?.state == PlaybackState.STATE_PLAYING
        play.setImageResource(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        val total = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) / 1000
        var at = state?.position ?: 0L
        if (playing && state != null) {
            at += ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
        }
        val now = (at / 1000).coerceIn(0L, maxOf(total, 0L))
        if (!seeking) {
            seek.max = total.toInt()
            seek.progress = now.toInt()
        }
        times.text = "${clock(now)} / ${clock(total)}"
        showExtras(p)
    }

    private fun clock(s: Long) = "%d:%02d".format(s / 60, s % 60)

    /** Queue, plus whatever the music app offers (usually like, shuffle and repeat). */
    private fun showExtras(p: MediaController?) {
        val actions = p?.playbackState?.customActions.orEmpty()
        val queue = p?.queue.orEmpty()
        val key = "${p?.packageName}|${queue.isEmpty()}|" + actions.joinToString { "${it.action}:${it.icon}" }
        if (key == actionsKey) return
        actionsKey = key
        extras.removeAllViews()
        if (p == null) return
        if (queue.isNotEmpty()) extras.addView(pill("Queue") {
            val items = p.queue.orEmpty()
            val names = items.map { it.description.title?.toString() ?: "Track" }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Up next")
                .setItems(names) { _, i -> p.transportControls.skipToQueueItem(items[i].queueId) }
                .show()
        })
        actions.take(4).forEach { action ->
            val icon: Drawable? = try {
                packageManager.getResourcesForApplication(p.packageName).getDrawable(action.icon, null)
            } catch (e: Exception) {
                null
            }
            extras.addView(ImageButton(this).apply {
                setImageDrawable(icon)
                setColorFilter(Color.WHITE)
                contentDescription = action.name
                background = round(Color.argb(60, 255, 255, 255))
                setOnClickListener { p.transportControls.sendCustomAction(action, null) }
            }, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        }
    }
}
