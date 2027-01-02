package com.qstile.coloros.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.qstile.coloros.away.AwayTimeTracker
import com.qstile.coloros.countdown.CountdownWidgetUpdater
import com.qstile.coloros.photo.PhotoWidgetUpdater
import com.qstile.coloros.water.WaterWidgetUpdater
import com.qstile.coloros.widgets.LifeQuoteWidgetUpdater
import com.qstile.coloros.widgets.YearDotsWidgetUpdater
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared process-level ACTION_SCREEN_OFF / ACTION_USER_PRESENT host so Away Time tracking,
 * daily quote rotation, and unlock-triggered photo/widget refreshes work 100% identically
 * in both `full` and `safe` product flavors (with zero polling and zero duplicate receivers).
 */
object ScreenEventsHost {

    private val registered = AtomicBoolean(false)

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

    fun ensureRegistered(context: Context) {
        if (!registered.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            ContextCompat.registerReceiver(
                appContext,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (_: Throwable) {
            registered.set(false)
        }
    }
}
