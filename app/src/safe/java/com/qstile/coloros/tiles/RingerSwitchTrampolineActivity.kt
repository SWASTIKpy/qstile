package com.qstile.coloros.tiles

import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import com.qstile.coloros.core.RingerStateManager

/**
 * Zero-UI translucent trampoline (`safe` edition) that briefly elevates foreground focus
 * for ~65ms to switch Ring / Vibrate / Silent cleanly on ColorOS 17 without declaring
 * BIND_NOTIFICATION_LISTENER_SERVICE, then removes its task and returns to the user's app.
 */
class RingerSwitchTrampolineActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var finishRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        handleSwitchIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            handleSwitchIntent(intent)
        }
    }

    override fun onDestroy() {
        finishRunnable?.let { handler.removeCallbacks(it) }
        finishRunnable = null
        super.onDestroy()
    }

    private fun handleSwitchIntent(intent: Intent) {
        finishRunnable?.let { handler.removeCallbacks(it) }

        val targetMode = intent.getIntExtra(EXTRA_TARGET_MODE, RingerStateManager.MODE_RING)
        val nm = getSystemService(NotificationManager::class.java)
        val audioManager = getSystemService(AudioManager::class.java)

        if (nm != null && audioManager != null) {
            try {
                when (targetMode) {
                    RingerStateManager.MODE_RING -> {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    }

                    RingerStateManager.MODE_VIBRATE -> {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                        audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    }

                    RingerStateManager.MODE_SILENT -> {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
                    }
                }
            } catch (_: SecurityException) {
                // Policy access revoked mid-transition
            }
        }

        val task = Runnable {
            finishRunnable = null
            if (targetMode == RingerStateManager.MODE_RING &&
                RingerStateManager.getCurrentMode(applicationContext) == RingerStateManager.MODE_RING
            ) {
                try {
                    applicationContext.getSystemService(AudioManager::class.java)?.ringerMode =
                        AudioManager.RINGER_MODE_NORMAL
                } catch (_: SecurityException) {
                }
            }
            try {
                TileService.requestListeningState(
                    applicationContext,
                    ComponentName(applicationContext, AlertSliderTileService::class.java)
                )
            } catch (_: Throwable) {
            }
            moveTaskToBack(false)
            finishAndRemoveTask()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        finishRunnable = task
        handler.postDelayed(task, FOCUS_HOLD_MS)
    }

    companion object {
        const val EXTRA_TARGET_MODE = "com.qstile.coloros.extra.TARGET_RINGER_MODE"
        private const val FOCUS_HOLD_MS = 65L
    }
}
