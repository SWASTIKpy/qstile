package com.qstile.coloros.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.tiles.CaffeineTileService
import com.qstile.coloros.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure binary On/Off foreground service holding a single non-reference-counted
 * SCREEN_BRIGHT_WAKE_LOCK | ON_AFTER_RELEASE while Caffeine is active.
 * Auto-resets immediately on manual screen lock (ACTION_SCREEN_OFF).
 */
class CaffeineWakeService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var isScreenOffReceiverRegistered = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                stopAndRelease()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        registerScreenOffReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopAndRelease()
            ACTION_START, null -> startCaffeine()
            else -> stopAndRelease()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        unregisterScreenOffReceiver()
        releaseWakeLock()
        updateActiveState(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        refreshCaffeineTile()
        super.onDestroy()
    }

    private fun startCaffeine() {
        ensureNotificationChannel()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)
        acquireWakeLock()
        updateActiveState(true)
        refreshCaffeineTile()
    }

    private fun stopAndRelease() {
        releaseWakeLock()
        updateActiveState(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        refreshCaffeineTile()
        stopSelf()
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        val lock = wakeLock ?: powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
            WAKE_LOCK_TAG
        ).apply {
            setReferenceCounted(false)
        }.also { wakeLock = it }

        if (!lock.isHeld) {
            lock.acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            try {
                if (lock.isHeld) {
                    lock.release()
                }
            } catch (_: RuntimeException) {
                // Guard against OEM wake lock release races
            }
        }
        wakeLock = null
    }

    private fun refreshCaffeineTile() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, CaffeineTileService::class.java)
            )
        } catch (_: RuntimeException) {
            // Safe no-op if SystemUI rejects refresh transiently
        }
    }

    private fun registerScreenOffReceiver() {
        if (isScreenOffReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_EXPORTED
        )
        isScreenOffReceiverRegistered = true
    }

    private fun unregisterScreenOffReceiver() {
        if (!isScreenOffReceiverRegistered) return
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        } finally {
            isScreenOffReceiverRegistered = false
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.caffeine_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.caffeine_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val turnOffIntent = PendingIntent.getService(
            this,
            REQ_TURN_OFF,
            Intent(this, CaffeineWakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_caffeine_active)
            .setContentTitle(getString(R.string.caffeine_notif_title))
            .setContentText(getString(R.string.caffeine_notif_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent)
            .addAction(
                R.drawable.ic_caffeine,
                getString(R.string.caffeine_notif_action_off),
                turnOffIntent
            )
            .build()
    }

    companion object {
        @Volatile
        var isActive: Boolean = false
            private set

        private val _activeFlow = MutableStateFlow(false)
        val activeFlow: StateFlow<Boolean> = _activeFlow.asStateFlow()

        private fun updateActiveState(active: Boolean) {
            isActive = active
            _activeFlow.value = active
        }

        const val ACTION_START = "com.qstile.coloros.action.CAFFEINE_START"
        const val ACTION_STOP = "com.qstile.coloros.action.CAFFEINE_STOP"

        private const val LEGACY_CHANNEL_ID = "caffeine_active_channel"
        private const val CHANNEL_ID = "caffeine_status_v2"
        private const val NOTIFICATION_ID = 1001
        private const val WAKE_LOCK_TAG = "qstile:caffeine_screen_bright"
        private const val REQ_OPEN_APP = 10
        private const val REQ_TURN_OFF = 11
    }
}
