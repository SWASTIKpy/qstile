package com.qstile.coloros.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.qstile.coloros.core.ScreenEventsHost

/**
 * Dormant NotificationListenerService granting AlertSliderTileService the ColorOS 17 privilege
 * to switch ringer modes directly in-place without collapsing the Quick Settings shade.
 *
 * Also ensures the shared [ScreenEventsHost] receiver is attached for Away Time tracking
 * and unlock-driven widget refreshes. All notification callbacks remain intentionally empty
 * (zero CPU / zero battery overhead).
 */
class RingerPrivilegeListenerService : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        ScreenEventsHost.ensureRegistered(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }
}
