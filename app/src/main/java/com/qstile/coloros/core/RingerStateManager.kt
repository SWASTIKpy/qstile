package com.qstile.coloros.core

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock

/**
 * Deterministic 3-step cycle state store for the Alert Slider / Ringer Quick Settings tile:
 * - 0 = Ring (RINGER_MODE_NORMAL)
 * - 1 = Vibrate (RINGER_MODE_VIBRATE)
 * - 2 = Silent (RINGER_MODE_SILENT)
 */
object RingerStateManager {
    const val MODE_RING = 0
    const val MODE_VIBRATE = 1
    const val MODE_SILENT = 2

    private const val PREFS_NAME = "ringer_prefs"
    private const val KEY_MODE_INDEX = "mode_index"
    private const val SETTLE_GUARD_MS = 400L

    @Volatile
    private var lastWriteElapsedMs: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun indexToAudioMode(index: Int): Int = when (normalize(index)) {
        MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
        MODE_SILENT -> AudioManager.RINGER_MODE_SILENT
        else -> AudioManager.RINGER_MODE_NORMAL
    }

    fun audioModeToIndex(audioMode: Int): Int = when (audioMode) {
        AudioManager.RINGER_MODE_VIBRATE -> MODE_VIBRATE
        AudioManager.RINGER_MODE_SILENT -> MODE_SILENT
        else -> MODE_RING
    }

    fun nextModeIndex(currentIndex: Int): Int = (normalize(currentIndex) + 1) % 3

    private fun normalize(index: Int): Int = ((index % 3) + 3) % 3

    /**
     * Reads the persisted mode index (0=Ring, 1=Vibrate, 2=Silent), falling back to
     * AudioManager.ringerMode if not yet stored.
     */
    fun getCurrentMode(context: Context): Int {
        val sp = prefs(context)
        if (sp.contains(KEY_MODE_INDEX)) {
            return normalize(sp.getInt(KEY_MODE_INDEX, MODE_RING))
        }
        val audioManager = context.getSystemService(AudioManager::class.java)
        val fallback = audioModeToIndex(audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)
        return fallback
    }

    @SuppressLint("ApplySharedPref")
    fun setCurrentMode(context: Context, mode: Int) {
        val normalized = normalize(mode)
        lastWriteElapsedMs = SystemClock.elapsedRealtime()
        prefs(context).edit().putInt(KEY_MODE_INDEX, normalized).commit()
    }

    /**
     * Reconciles stored mode with the actual system state (e.g. if the user moved the physical
     * Alert Slider externally). Ignores stale intermediate states during the brief DND-exit
     * settle window right after a tile tap.
     */
    fun reconcileWithSystem(context: Context): Int {
        val stored = getCurrentMode(context)
        if (SystemClock.elapsedRealtime() - lastWriteElapsedMs < SETTLE_GUARD_MS) {
            return stored
        }

        val audioManager = context.getSystemService(AudioManager::class.java) ?: return stored
        val nm = context.getSystemService(NotificationManager::class.java)
        val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL

        val systemIndex = if (filter == NotificationManager.INTERRUPTION_FILTER_NONE) {
            MODE_SILENT
        } else {
            audioModeToIndex(audioManager.ringerMode)
        }

        if (systemIndex != stored) {
            prefs(context).edit().putInt(KEY_MODE_INDEX, systemIndex).apply()
            return systemIndex
        }
        return stored
    }
}
