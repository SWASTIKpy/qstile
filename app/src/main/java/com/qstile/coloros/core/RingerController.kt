package com.qstile.coloros.core

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.service.quicksettings.Tile
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.qstile.coloros.R

data class RingerTileMeta(
    @param:StringRes val labelRes: Int,
    @param:StringRes val subtitleRes: Int,
    @param:DrawableRes val iconRes: Int,
    val tileState: Int
)

sealed interface RingerCycleResult {
    data object NeedsDndAccess : RingerCycleResult
    data class Changed(val newMode: Int) : RingerCycleResult
}

object RingerController {

    fun hasDndAccess(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        return nm?.isNotificationPolicyAccessGranted == true
    }

    fun isEffectivelySilent(audioManager: AudioManager, nm: NotificationManager?): Boolean =
        audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT ||
            nm?.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE

    fun currentMode(context: Context): Int {
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return AudioManager.RINGER_MODE_NORMAL
        val nm = context.getSystemService(NotificationManager::class.java)
        return if (isEffectivelySilent(audioManager, nm)) {
            AudioManager.RINGER_MODE_SILENT
        } else {
            audioManager.ringerMode
        }
    }

    fun nextMode(isSilent: Boolean, isVibrate: Boolean): Int = when {
        isSilent -> AudioManager.RINGER_MODE_NORMAL
        isVibrate -> AudioManager.RINGER_MODE_SILENT
        else -> AudioManager.RINGER_MODE_VIBRATE
    }

    fun predictNextMode(context: Context): Int {
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return AudioManager.RINGER_MODE_NORMAL
        val nm = context.getSystemService(NotificationManager::class.java)
        val isSilent = isEffectivelySilent(audioManager, nm)
        val isVibrate = !isSilent && audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE
        return nextMode(isSilent = isSilent, isVibrate = isVibrate)
    }

    /**
     * Used directly by foreground [com.qstile.coloros.ui.MainActivity].
     * Quick Settings tile taps route through [com.qstile.coloros.RingerSwitchTrampolineActivity].
     */
    fun cycleMode(context: Context): RingerCycleResult {
        if (!hasDndAccess(context)) {
            return RingerCycleResult.NeedsDndAccess
        }
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return RingerCycleResult.NeedsDndAccess
        val nm = context.getSystemService(NotificationManager::class.java)
            ?: return RingerCycleResult.NeedsDndAccess

        val nextIndex = RingerStateManager.nextModeIndex(RingerStateManager.getCurrentMode(context))
        RingerStateManager.setCurrentMode(context, nextIndex)
        val target = RingerStateManager.indexToAudioMode(nextIndex)

        return try {
            when (nextIndex) {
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
            RingerCycleResult.Changed(target)
        } catch (_: SecurityException) {
            RingerCycleResult.NeedsDndAccess
        }
    }

    fun metaFor(mode: Int, hasDndAccess: Boolean): RingerTileMeta {
        return when (mode) {
            AudioManager.RINGER_MODE_VIBRATE -> RingerTileMeta(
                labelRes = R.string.tile_vibrate_label,
                subtitleRes = if (hasDndAccess) R.string.tile_vibrate_subtitle else R.string.tile_dnd_required_subtitle,
                iconRes = R.drawable.ic_vibrate,
                tileState = Tile.STATE_ACTIVE
            )
            AudioManager.RINGER_MODE_SILENT -> RingerTileMeta(
                labelRes = R.string.tile_silent_label,
                subtitleRes = if (hasDndAccess) R.string.tile_silent_subtitle else R.string.tile_dnd_required_subtitle,
                iconRes = R.drawable.ic_silent,
                tileState = Tile.STATE_INACTIVE
            )
            else -> RingerTileMeta(
                labelRes = R.string.tile_ring_label,
                subtitleRes = if (hasDndAccess) R.string.tile_ring_subtitle else R.string.tile_dnd_required_subtitle,
                iconRes = R.drawable.ic_ring,
                tileState = Tile.STATE_ACTIVE
            )
        }
    }
}
