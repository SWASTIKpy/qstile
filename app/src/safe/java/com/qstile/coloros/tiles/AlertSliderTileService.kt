package com.qstile.coloros.tiles

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.core.AlertSliderHaptics
import com.qstile.coloros.core.RingerController
import com.qstile.coloros.core.RingerStateManager
import com.qstile.coloros.core.TileIntents

/**
 * Software Alert Slider replacement (`safe` Play Protect-friendly edition).
 * Omits BIND_NOTIFICATION_LISTENER_SERVICE entirely and routes ringer switching through
 * [RingerSwitchTrampolineActivity] for 65ms of foreground focus before returning to the user's app.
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

        val nextMode = RingerStateManager.nextModeIndex(RingerStateManager.getCurrentMode(this))
        RingerStateManager.setCurrentMode(this, nextMode)
        applyTileUi(modeIndex = nextMode, hasDnd = true)
        AlertSliderHaptics.play(this, nextMode)

        val trampoline = Intent(this, RingerSwitchTrampolineActivity::class.java).apply {
            putExtra(RingerSwitchTrampolineActivity.EXTRA_TARGET_MODE, nextMode)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                REQ_TRAMPOLINE,
                trampoline,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(trampoline)
        }
    }

    private fun syncTileFromState() {
        val hasDnd = RingerController.hasDndAccess(this)
        val currentIndex = RingerStateManager.reconcileWithSystem(this)
        applyTileUi(modeIndex = currentIndex, hasDnd = hasDnd)
    }

    private fun applyTileUi(modeIndex: Int, hasDnd: Boolean) {
        val tile = qsTile ?: return
        val audioMode = RingerStateManager.indexToAudioMode(modeIndex)
        val meta = RingerController.metaFor(audioMode, hasDnd)
        val label = getString(meta.labelRes)
        val subtitle = if (!hasDnd) {
            getString(R.string.tile_dnd_required_subtitle)
        } else {
            getString(meta.subtitleRes)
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
        const val REQ_TRAMPOLINE = 203
    }
}
