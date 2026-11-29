package app.olauncher.helper

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Exists only so the music widget may read the active media sessions
 * (MediaSessionManager requires an enabled notification listener).
 * Notifications themselves are ignored.
 */
class MediaListenerService : NotificationListenerService() {

    companion object {
        fun component(context: Context) = ComponentName(context, MediaListenerService::class.java)

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            val component = component(context)
            return enabled.split(":").any {
                ComponentName.unflattenFromString(it)?.let { c -> c == component } == true
            }
        }
    }
}
