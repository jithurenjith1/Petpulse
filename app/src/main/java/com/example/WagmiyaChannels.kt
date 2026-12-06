package com.petpulse.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * The app's notification channels, in one place.
 *
 * Android freezes a channel's importance, sound and vibration the moment it is
 * created. Re-creating `wagmiya_default_channel` with IMPORTANCE_HIGH does nothing
 * on a device that already has it at IMPORTANCE_DEFAULT - which is why the SOS
 * push arrived silently. The only way to change that behaviour is a new id, so
 * every alert now goes to [alertsId], and the old channel is kept alive purely so
 * a payload that still names it resolves instead of being dropped.
 *
 * The id must stay in step with `channel_id` in
 * .github/scripts/send-sos-notifications.js: the push names the channel it wants,
 * and a mismatch silently falls back to the default channel.
 */
object WagmiyaChannels {

    /** High-importance channel used by every alert, push or local. */
    fun alertsId(context: Context): String = context.getString(R.string.fcm_alerts_channel_id)

    /** Legacy default channel: kept so old payloads still resolve. */
    fun defaultId(context: Context): String = context.getString(R.string.fcm_default_channel_id)

    /**
     * Creates both channels. Safe to call from anywhere, any number of times:
     * re-creating an existing channel with the same settings is a no-op, so the
     * service and the worker can call this without racing the Application.
     */
    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alerts = NotificationChannel(
            alertsId(context),
            context.getString(R.string.fcm_alerts_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.fcm_alerts_channel_description)
            enableVibration(true)
            vibrationPattern = VIBRATION_PATTERN
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        manager.createNotificationChannel(alerts)

        manager.createNotificationChannel(
            NotificationChannel(
                defaultId(context),
                context.getString(R.string.fcm_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    /** 0 ms wait, 500 ms on, 250 ms off, 500 ms on: an alert rhythm, not a ping. */
    private val VIBRATION_PATTERN = longArrayOf(0L, 500L, 250L, 500L)
}
