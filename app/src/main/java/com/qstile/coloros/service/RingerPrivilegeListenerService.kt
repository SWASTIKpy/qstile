package com.qstile.coloros.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Dormant NotificationListenerService granting AlertSliderTileService the ColorOS 17 privilege
 * to switch ringer modes and interruption filters directly in-place without collapsing the
 * Quick Settings shade or launching an Activity trampoline.
 *
 * All callbacks are intentionally empty so CPU and battery usage are effectively zero.
 */
class RingerPrivilegeListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }
}
