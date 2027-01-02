package com.qstile.coloros.tiles

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.core.AlertSliderHaptics
import com.qstile.coloros.core.PermissionsHelper
import com.qstile.coloros.core.RingerController
import com.qstile.coloros.core.RingerStateManager
import com.qstile.coloros.core.TileIntents

/**
 * Software Alert Slider replacement (`full` edition) for ColorOS / OxygenOS / Realme UI.
 * With the dormant [com.qstile.coloros.service.RingerPrivilegeListenerService] enabled,
 * ColorOS permits direct in-place switching of Ring / Vibrate / Silent right inside onClick()
 * without collapsing the Quick Settings shade or launching an Activity trampoline.
 */
class AlertSliderTileService : TileService() {

    private var isReceiverRegistered = false

    private val ringerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                syncTileFromState()
            }
        }
    }

    override fun onTileAdded() {
        super.onTileAdded()
        syncTileFromState()
    }

    override fun onStartListening() {
        super.onStartListening()
        registerRingerReceiver()
        syncTileFromState()
    }

    override fun onStopListening() {
        unregisterRingerReceiver()
        super.onStopListening()
    }

    override fun onDestroy() {
        unregisterRingerReceiver()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        cancelPendingRingRetry()

        val hasDnd = RingerController.hasDndAccess(this)
        if (!hasDnd) {
            syncTileFromState()
            TileIntents.launchFromTile(
                service = this,
                requestCode = REQ_DND_SETTINGS,
                primary = TileIntents.dndPolicySettingsIntent(),
                fallback = TileIntents.soundSettingsIntent()
            )
            return
        }

        val hasListener = PermissionsHelper.isNotificationListenerEnabled(this)
        if (!hasListener) {
            syncTileFromState()
            TileIntents.launchFromTile(
                service = this,
                requestCode = REQ_LISTENER_SETTINGS,
                primary = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                fallback = Intent(Settings.ACTION_SETTINGS)
            )
            return
        }

        val nm = getSystemService(NotificationManager::class.java) ?: return
        val audioManager = getSystemService(AudioManager::class.java) ?: return

        val nextMode = RingerStateManager.nextModeIndex(RingerStateManager.getCurrentMode(this))
        RingerStateManager.setCurrentMode(this, nextMode)
        applyTileUi(modeIndex = nextMode, hasDnd = true, hasListener = true)
        AlertSliderHaptics.play(this, nextMode)

        try {
            when (nextMode) {
                RingerStateManager.MODE_RING -> {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    scheduleDetachedRingRetry(applicationContext)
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
            syncTileFromState()
        }
    }

    private fun syncTileFromState() {
        val hasDnd = RingerController.hasDndAccess(this)
        val hasListener = PermissionsHelper.isNotificationListenerEnabled(this)
        val currentIndex = RingerStateManager.reconcileWithSystem(this)
        applyTileUi(modeIndex = currentIndex, hasDnd = hasDnd, hasListener = hasListener)
    }

    private fun applyTileUi(modeIndex: Int, hasDnd: Boolean, hasListener: Boolean) {
        val tile = qsTile ?: return
        val audioMode = RingerStateManager.indexToAudioMode(modeIndex)
        val meta = RingerController.metaFor(audioMode, hasDnd)
        val label = getString(meta.labelRes)
        val subtitle = when {
            !hasDnd -> getString(R.string.tile_dnd_required_subtitle)
            !hasListener -> getString(R.string.tile_listener_required_subtitle)
            else -> getString(meta.subtitleRes)
        }

        tile.icon = Icon.createWithResource(this, meta.iconRes)
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.contentDescription = "$label, $subtitle"
        tile.state = meta.tileState
        tile.updateTile()
    }

    private fun registerRingerReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
        ContextCompat.registerReceiver(
            this,
            ringerReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun unregisterRingerReceiver() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(ringerReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        } finally {
            isReceiverRegistered = false
        }
    }

    private companion object {
        const val REQ_DND_SETTINGS = 201
        const val REQ_LISTENER_SETTINGS = 202
        const val RING_RETRY_DELAY_MS = 65L

        val retryHandler = Handler(Looper.getMainLooper())
        var pendingRingRetry: Runnable? = null

        fun cancelPendingRingRetry() {
            pendingRingRetry?.let { retryHandler.removeCallbacks(it) }
            pendingRingRetry = null
        }

        /**
         * Detached from TileService lifecycle using applicationContext only so fast shade
         * dismissals (<65ms) still complete the second RINGER_MODE_NORMAL pass without leaking
         * any AlertSliderTileService instance.
         */
        fun scheduleDetachedRingRetry(appContext: Context) {
            cancelPendingRingRetry()
            val retry = Runnable {
                pendingRingRetry = null
                if (RingerStateManager.getCurrentMode(appContext) != RingerStateManager.MODE_RING) {
                    return@Runnable
                }
                try {
                    appContext.getSystemService(AudioManager::class.java)?.ringerMode =
                        AudioManager.RINGER_MODE_NORMAL
                } catch (_: SecurityException) {
                    // Ignore if policy access was revoked mid-transition
                }
            }
            pendingRingRetry = retry
            retryHandler.postDelayed(retry, RING_RETRY_DELAY_MS)
        }
    }
}
