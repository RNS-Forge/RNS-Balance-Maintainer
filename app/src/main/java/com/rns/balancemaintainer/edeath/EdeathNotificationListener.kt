package com.rns.balancemaintainer.edeath

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

data class EdeathCapturedMessage(
    val appName: String,
    val sender: String,
    val body: String,
    val timestamp: Long
)

/**
 * Reads incoming notifications in memory so Edeath can read messages aloud on request.
 * Stores nothing on disk or in any database.
 */
class EdeathNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (title.isBlank() || text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse { pkg.substringAfterLast('.') }

        synchronized(recentMessages) {
            recentMessages.add(
                0,
                EdeathCapturedMessage(
                    appName = appLabel,
                    sender = title,
                    body = text,
                    timestamp = sbn.postTime
                )
            )
            if (recentMessages.size > 20) {
                recentMessages.removeAt(recentMessages.lastIndex)
            }
        }
    }

    companion object {
        private val recentMessages = mutableListOf<EdeathCapturedMessage>()

        fun getRecentMessages(limit: Int = 5): List<EdeathCapturedMessage> {
            synchronized(recentMessages) {
                return recentMessages.take(limit)
            }
        }

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val cn = ComponentName(context, EdeathNotificationListener::class.java).flattenToString()
            return enabled.contains(cn)
        }
    }
}
