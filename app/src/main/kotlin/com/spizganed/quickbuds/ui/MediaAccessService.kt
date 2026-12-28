package com.spizganed.quickbuds.ui

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService

/** Android only shows other apps' players to an app with notification access. Also runs the sleep timer. */
class MediaAccessService : NotificationListenerService() {
    companion object {
        var endsAt = 0L
            private set
        private val handler = Handler(Looper.getMainLooper())

        fun startTimer(context: Context, minutes: Int) {
            stopTimer()
            val wait = minutes * 60_000L
            endsAt = SystemClock.uptimeMillis() + wait
            handler.postDelayed({
                endsAt = 0L
                try {
                    (context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager)
                        .getActiveSessions(ComponentName(context, MediaAccessService::class.java))
                        .forEach { it.transportControls.pause() }
                } catch (e: SecurityException) {
                    // Access was turned off; nothing to pause.
                }
            }, wait)
        }

        fun stopTimer() {
            handler.removeCallbacksAndMessages(null)
            endsAt = 0L
        }
    }
}
