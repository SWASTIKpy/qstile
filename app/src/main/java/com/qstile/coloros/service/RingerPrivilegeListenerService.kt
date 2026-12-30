package com.qstile.coloros.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import com.qstile.coloros.away.AwayTimeTracker
import com.qstile.coloros.countdown.CountdownWidgetUpdater
import com.qstile.coloros.photo.PhotoWidgetUpdater
import com.qstile.coloros.water.WaterWidgetUpdater
import com.qstile.coloros.widgets.LifeQuoteWidgetUpdater
import com.qstile.coloros.widgets.YearDotsWidgetUpdater

/**
 * Dormant NotificationListenerService granting AlertSliderTileService the ColorOS 17 privilege
 * to switch ringer modes directly in-place without collapsing the Quick Settings shade.
 *
 * Also hosts the zero-polling ACTION_SCREEN_OFF / ACTION_USER_PRESENT receiver for Away Time
 * tracking strictly between onCreate() and onDestroy().
 *
 * All notification callbacks remain intentionally empty (zero CPU / zero battery overhead).
 */
class RingerPrivilegeListenerService : NotificationListenerService() {

    private var isScreenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> AwayTimeTracker.onScreenOff(context)
                Intent.ACTION_USER_PRESENT -> {
                    AwayTimeTracker.onUserPresent(context)
                    PhotoWidgetUpdater.onUserPresent(context)
                    CountdownWidgetUpdater.refreshAll(context)
                    WaterWidgetUpdater.refreshAll(context)
                    YearDotsWidgetUpdater.refreshAll(context)
                    LifeQuoteWidgetUpdater.onUserPresent(context)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!isScreenReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isScreenReceiverRegistered = true
        }
    }

    override fun onDestroy() {
        if (isScreenReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            } finally {
                isScreenReceiverRegistered = false
            }
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally empty (zero CPU / zero battery overhead)
    }
}
