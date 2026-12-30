package com.qstile.coloros.pomodoro

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import java.util.Locale

enum class PomodoroPhase(val key: String) {
    FOCUS("focus"),
    SHORT_BREAK("short_break"),
    LONG_BREAK("long_break");

    fun nextCycle(): PomodoroPhase = when (this) {
        FOCUS -> SHORT_BREAK
        SHORT_BREAK -> LONG_BREAK
        LONG_BREAK -> FOCUS
    }

    companion object {
        fun fromKey(value: String?): PomodoroPhase =
            entries.firstOrNull { it.key == value } ?: FOCUS
    }
}

enum class PomodoroStyle(val key: String, val label: String) {
    SAND_CLOCK("sand_clock", "Glass Sand Clock"),
    DIGITAL("digital", "Digital Timer");

    fun toggled(): PomodoroStyle = if (this == SAND_CLOCK) DIGITAL else SAND_CLOCK

    companion object {
        fun fromKey(value: String?): PomodoroStyle =
            entries.firstOrNull { it.key == value } ?: SAND_CLOCK
    }
}

enum class PomodoroAccent(
    val key: String,
    val colorInt: Int,
    val gradTopInt: Int,
    val gradBottomInt: Int
) {
    CRIMSON("crimson", 0xFFF43F5E.toInt(), 0xFFFF6B4A.toInt(), 0xFFE11D48.toInt()),
    BLUE("blue", 0xFF1B77FF.toInt(), 0xFF38BDF8.toInt(), 0xFF1B77FF.toInt());

    companion object {
        fun fromKey(value: String?): PomodoroAccent =
            entries.firstOrNull { it.key == value } ?: CRIMSON
    }
}

data class PomodoroConfig(
    val appWidgetId: Int,
    val focusHeading: String,
    val breakHeading: String,
    val style: PomodoroStyle,
    val tapCenterSwitchesView: Boolean,
    val focusAccent: PomodoroAccent,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val sessionsBeforeLong: Int,
    val autoStartNext: Boolean,
    val completionAlerts: Boolean,
    val phase: PomodoroPhase,
    val completedFocusSessions: Int,
    val remainingMs: Long,
    val isRunning: Boolean,
    val endElapsedMs: Long
) {
    val activeHeading: String
        get() = if (phase == PomodoroPhase.FOCUS) focusHeading else breakHeading

    val activeAccentColor: Int
        get() = when (phase) {
            PomodoroPhase.FOCUS -> focusAccent.colorInt
            PomodoroPhase.SHORT_BREAK,
            PomodoroPhase.LONG_BREAK -> 0xFF1B77FF.toInt()
        }

    val activeGradTop: Int
        get() = when (phase) {
            PomodoroPhase.FOCUS -> focusAccent.gradTopInt
            PomodoroPhase.SHORT_BREAK,
            PomodoroPhase.LONG_BREAK -> 0xFF38BDF8.toInt()
        }

    val activeGradBottom: Int
        get() = when (phase) {
            PomodoroPhase.FOCUS -> focusAccent.gradBottomInt
            PomodoroPhase.SHORT_BREAK,
            PomodoroPhase.LONG_BREAK -> 0xFF1B77FF.toInt()
        }

    val phaseDurationMs: Long
        get() = when (phase) {
            PomodoroPhase.FOCUS -> focusMinutes * 60_000L
            PomodoroPhase.SHORT_BREAK -> shortBreakMinutes * 60_000L
            PomodoroPhase.LONG_BREAK -> longBreakMinutes * 60_000L
        }.coerceAtLeast(60_000L)

    fun effectiveRemainingMs(nowElapsed: Long = SystemClock.elapsedRealtime()): Long {
        if (!isRunning) return remainingMs.coerceIn(0L, phaseDurationMs)
        return (endElapsedMs - nowElapsed).coerceAtLeast(0L)
    }

    /** 0f = full time left, 1f = completed */
    fun elapsedFraction(nowElapsed: Long = SystemClock.elapsedRealtime()): Float {
        val total = phaseDurationMs.toFloat().coerceAtLeast(1f)
        val left = effectiveRemainingMs(nowElapsed).toFloat()
        return ((total - left) / total).coerceIn(0f, 1f)
    }

    fun formatMmSs(ms: Long = effectiveRemainingMs()): String {
        val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}

object PomodoroPrefs {
    private const val PREFS_NAME = "pomodoro_prefs"
    const val DRAFT_KEY = "draft"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun storageKeyFor(appWidgetId: Int): String =
        if (appWidgetId != 0) appWidgetId.toString() else DRAFT_KEY

    private fun kFocusHeading(k: String) = "f_head_$k"
    private fun kBreakHeading(k: String) = "b_head_$k"
    private fun kStyle(k: String) = "style_$k"
    private fun kTapCenter(k: String) = "tap_center_$k"
    private fun kAccent(k: String) = "accent_$k"
    private fun kFocusMin(k: String) = "f_min_$k"
    private fun kShortMin(k: String) = "s_min_$k"
    private fun kLongMin(k: String) = "l_min_$k"
    private fun kSessionsLong(k: String) = "sess_long_$k"
    private fun kAutoStart(k: String) = "auto_start_$k"
    private fun kAlerts(k: String) = "alerts_$k"
    private fun kPhase(k: String) = "phase_$k"
    private fun kCompleted(k: String) = "done_$k"
    private fun kRemainingMs(k: String) = "rem_ms_$k"
    private fun kRunning(k: String) = "run_$k"
    private fun kEndElapsed(k: String) = "end_el_$k"

    fun getConfig(context: Context, appWidgetId: Int): PomodoroConfig =
        getConfigByKey(context, storageKeyFor(appWidgetId), appWidgetId)

    fun getConfigByKey(
        context: Context,
        key: String,
        appWidgetId: Int = key.toIntOrNull() ?: 0
    ): PomodoroConfig {
        val sp = prefs(context)
        val focusMin = sp.getInt(kFocusMin(key), 25).coerceIn(1, 180)
        val shortMin = sp.getInt(kShortMin(key), 5).coerceIn(1, 60)
        val longMin = sp.getInt(kLongMin(key), 15).coerceIn(1, 90)
        val phase = PomodoroPhase.fromKey(sp.getString(kPhase(key), PomodoroPhase.FOCUS.key))
        val defaultMs = when (phase) {
            PomodoroPhase.FOCUS -> focusMin * 60_000L
            PomodoroPhase.SHORT_BREAK -> shortMin * 60_000L
            PomodoroPhase.LONG_BREAK -> longMin * 60_000L
        }
        val running = sp.getBoolean(kRunning(key), false)
        val endElapsed = sp.getLong(kEndElapsed(key), 0L)
        // Guard against stale running flag after device reboot (elapsedRealtime resets to 0)
        val validRunning = running && endElapsed > SystemClock.elapsedRealtime()
        val storedRem = sp.getLong(kRemainingMs(key), defaultMs)

        return PomodoroConfig(
            appWidgetId = appWidgetId,
            focusHeading = sp.getString(kFocusHeading(key), "WORK").orEmpty().ifBlank { "WORK" },
            breakHeading = sp.getString(kBreakHeading(key), "BREAK").orEmpty().ifBlank { "BREAK" },
            style = PomodoroStyle.fromKey(sp.getString(kStyle(key), PomodoroStyle.SAND_CLOCK.key)),
            tapCenterSwitchesView = sp.getBoolean(kTapCenter(key), true),
            focusAccent = PomodoroAccent.fromKey(sp.getString(kAccent(key), PomodoroAccent.CRIMSON.key)),
            focusMinutes = focusMin,
            shortBreakMinutes = shortMin,
            longBreakMinutes = longMin,
            sessionsBeforeLong = sp.getInt(kSessionsLong(key), 4).coerceIn(1, 10),
            autoStartNext = sp.getBoolean(kAutoStart(key), false),
            completionAlerts = sp.getBoolean(kAlerts(key), true),
            phase = phase,
            completedFocusSessions = sp.getInt(kCompleted(key), 0).coerceAtLeast(0),
            remainingMs = if (running && !validRunning) defaultMs else storedRem,
            isRunning = validRunning,
            endElapsedMs = endElapsed
        )
    }

    fun saveSettings(
        context: Context,
        key: String,
        focusHeading: String,
        breakHeading: String,
        style: PomodoroStyle,
        tapCenterSwitchesView: Boolean,
        focusAccent: PomodoroAccent,
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        sessionsBeforeLong: Int,
        autoStartNext: Boolean,
        completionAlerts: Boolean
    ) {
        val current = getConfigByKey(context, key)
        val newDurationMs = when (current.phase) {
            PomodoroPhase.FOCUS -> focusMinutes.coerceIn(1, 180) * 60_000L
            PomodoroPhase.SHORT_BREAK -> shortBreakMinutes.coerceIn(1, 60) * 60_000L
            PomodoroPhase.LONG_BREAK -> longBreakMinutes.coerceIn(1, 90) * 60_000L
        }
        val editor = prefs(context).edit()
            .putString(kFocusHeading(key), focusHeading.trim().ifBlank { "WORK" })
            .putString(kBreakHeading(key), breakHeading.trim().ifBlank { "BREAK" })
            .putString(kStyle(key), style.key)
            .putBoolean(kTapCenter(key), tapCenterSwitchesView)
            .putString(kAccent(key), focusAccent.key)
            .putInt(kFocusMin(key), focusMinutes.coerceIn(1, 180))
            .putInt(kShortMin(key), shortBreakMinutes.coerceIn(1, 60))
            .putInt(kLongMin(key), longBreakMinutes.coerceIn(1, 90))
            .putInt(kSessionsLong(key), sessionsBeforeLong.coerceIn(1, 10))
            .putBoolean(kAutoStart(key), autoStartNext)
            .putBoolean(kAlerts(key), completionAlerts)
        if (!current.isRunning) {
            editor.putLong(kRemainingMs(key), newDurationMs)
        }
        editor.apply()
    }

    fun toggleStyle(context: Context, appWidgetId: Int) {
        val key = storageKeyFor(appWidgetId)
        val current = getConfigByKey(context, key, appWidgetId)
        if (!current.tapCenterSwitchesView) return
        prefs(context).edit().putString(kStyle(key), current.style.toggled().key).apply()
    }

    fun setRunning(context: Context, appWidgetId: Int, running: Boolean, remainingMs: Long) {
        val key = storageKeyFor(appWidgetId)
        val safeRem = remainingMs.coerceAtLeast(0L)
        val endElapsed = if (running) SystemClock.elapsedRealtime() + safeRem else 0L
        prefs(context).edit()
            .putBoolean(kRunning(key), running)
            .putLong(kRemainingMs(key), safeRem)
            .putLong(kEndElapsed(key), endElapsed)
            .apply()
    }

    fun resetPhase(context: Context, appWidgetId: Int) {
        val key = storageKeyFor(appWidgetId)
        val config = getConfigByKey(context, key, appWidgetId)
        prefs(context).edit()
            .putBoolean(kRunning(key), false)
            .putLong(kRemainingMs(key), config.phaseDurationMs)
            .putLong(kEndElapsed(key), 0L)
            .apply()
    }

    fun setPhase(
        context: Context,
        appWidgetId: Int,
        phase: PomodoroPhase,
        completedFocus: Int? = null
    ) {
        val key = storageKeyFor(appWidgetId)
        val config = getConfigByKey(context, key, appWidgetId)
        val newDur = when (phase) {
            PomodoroPhase.FOCUS -> config.focusMinutes * 60_000L
            PomodoroPhase.SHORT_BREAK -> config.shortBreakMinutes * 60_000L
            PomodoroPhase.LONG_BREAK -> config.longBreakMinutes * 60_000L
        }
        val editor = prefs(context).edit()
            .putString(kPhase(key), phase.key)
            .putBoolean(kRunning(key), false)
            .putLong(kRemainingMs(key), newDur)
            .putLong(kEndElapsed(key), 0L)
        if (completedFocus != null) {
            editor.putInt(kCompleted(key), completedFocus.coerceAtLeast(0))
        }
        editor.apply()
    }

    fun advanceAfterCompletion(context: Context, appWidgetId: Int): PomodoroPhase {
        val config = getConfig(context, appWidgetId)
        return when (config.phase) {
            PomodoroPhase.FOCUS -> {
                val done = config.completedFocusSessions + 1
                val next = if (done % config.sessionsBeforeLong == 0) {
                    PomodoroPhase.LONG_BREAK
                } else {
                    PomodoroPhase.SHORT_BREAK
                }
                setPhase(context, appWidgetId, next, completedFocus = done)
                next
            }
            PomodoroPhase.SHORT_BREAK,
            PomodoroPhase.LONG_BREAK -> {
                setPhase(context, appWidgetId, PomodoroPhase.FOCUS)
                PomodoroPhase.FOCUS
            }
        }
    }

    fun migrateDraftIfNeeded(context: Context, newAppWidgetId: Int) {
        if (newAppWidgetId == 0) return
        val targetKey = newAppWidgetId.toString()
        val sp = prefs(context)
        if (sp.contains(kFocusMin(targetKey)) || !sp.contains(kFocusMin(DRAFT_KEY))) return

        val d = getConfigByKey(context, DRAFT_KEY, 0)
        saveSettings(
            context = context,
            key = targetKey,
            focusHeading = d.focusHeading,
            breakHeading = d.breakHeading,
            style = d.style,
            tapCenterSwitchesView = d.tapCenterSwitchesView,
            focusAccent = d.focusAccent,
            focusMinutes = d.focusMinutes,
            shortBreakMinutes = d.shortBreakMinutes,
            longBreakMinutes = d.longBreakMinutes,
            sessionsBeforeLong = d.sessionsBeforeLong,
            autoStartNext = d.autoStartNext,
            completionAlerts = d.completionAlerts
        )
        clearKey(context, DRAFT_KEY)
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        clearKey(context, storageKeyFor(appWidgetId))
    }

    private fun clearKey(context: Context, key: String) {
        prefs(context).edit()
            .remove(kFocusHeading(key))
            .remove(kBreakHeading(key))
            .remove(kStyle(key))
            .remove(kTapCenter(key))
            .remove(kAccent(key))
            .remove(kFocusMin(key))
            .remove(kShortMin(key))
            .remove(kLongMin(key))
            .remove(kSessionsLong(key))
            .remove(kAutoStart(key))
            .remove(kAlerts(key))
            .remove(kPhase(key))
            .remove(kCompleted(key))
            .remove(kRemainingMs(key))
            .remove(kRunning(key))
            .remove(kEndElapsed(key))
            .apply()
    }
}
