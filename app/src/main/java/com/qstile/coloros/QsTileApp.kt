package com.qstile.coloros

import android.app.Application
import com.qstile.coloros.core.ScreenEventsHost

/**
 * Lightweight Application entry point shared by both `full` and `safe` flavors.
 * Registers the zero-polling screen-event receiver so Away Time, daily quote rotation,
 * and photo shuffle on unlock always stay active even without NotificationListenerService.
 */
class QsTileApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ScreenEventsHost.ensureRegistered(this)
    }
}
