package com.qstile.coloros.away

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class AwaySegment(
    val startFraction: Float,
    val endFraction: Float
)

data class DayAwayEntry(
    val date: LocalDate,
    val awayMs: Long
)

data class AwayTimeSummary(
    val todayMs: Long,
    val activeWindowDurationMs: Long,
    val todayRatio: Float,
    val todaySegments: List<AwaySegment>,
    val currentTimeRatio: Float,
    val needleShowsCurrentTime: Boolean,
    val last7Days: List<DayAwayEntry>,
    val weeklyTotalMs: Long,
    val dailyAverageMs: Long,
    val dayStartMinutes: Int,
    val dayEndMinutes: Int
) {
    val needleProgressRatio: Float
        get() = if (needleShowsCurrentTime) {
            currentTimeRatio.coerceIn(0f, 1f)
        } else if (activeWindowDurationMs > 0L) {
            (todayMs.toFloat() / activeWindowDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * Pure event-driven Away Time engine backed by SharedPreferences.
 * Records only ACTION_SCREEN_OFF / ACTION_USER_PRESENT timestamps — zero polling, zero timers,
 * zero WorkManager/AlarmManager, zero INTERNET, and zero Usage Stats permissions.
 */
object AwayTimeTracker {
    private const val PREFS_NAME = "away_time_prefs"
    private const val KEY_DAY_START = "day_start_minutes"
    private const val KEY_DAY_END = "day_end_minutes"
    private const val KEY_LAST_SCREEN_OFF = "last_screen_off_epoch_ms"
    private const val KEY_NEEDLE_SHOWS_TIME = "needle_shows_current_time"
    private const val BUCKET_PREFIX = "away_ms_"
    private const val SESSIONS_PREFIX = "away_seg_"

    const val DEFAULT_START_MINUTES = 6 * 60 + 30 // 06:30 (390)
    const val DEFAULT_END_MINUTES = 24 * 60       // 00:00 midnight (1440)
    private const val MINUTES_PER_DAY = 1440
    private const val HISTORY_DAYS = 14L

    private val DATE_KEY_FMT = DateTimeFormatter.ISO_LOCAL_DATE
    private val RANGE_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDayStartMinutes(context: Context): Int =
        prefs(context).getInt(KEY_DAY_START, DEFAULT_START_MINUTES).coerceIn(0, MINUTES_PER_DAY - 1)

    fun getDayEndMinutes(context: Context): Int =
        prefs(context).getInt(KEY_DAY_END, DEFAULT_END_MINUTES).coerceIn(0, MINUTES_PER_DAY)

    fun getNeedleShowsCurrentTime(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NEEDLE_SHOWS_TIME, true)

    fun setNeedleShowsCurrentTime(context: Context, showCurrentTime: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_NEEDLE_SHOWS_TIME, showCurrentTime)
            .apply()
        AwayTimeWidgetUpdater.refreshAll(context)
    }

    fun setActiveHours(context: Context, startMinutes: Int, endMinutes: Int) {
        val safeStart = startMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val safeEnd = if (endMinutes == 0) MINUTES_PER_DAY else endMinutes.coerceIn(1, MINUTES_PER_DAY)
        prefs(context).edit()
            .putInt(KEY_DAY_START, safeStart)
            .putInt(KEY_DAY_END, safeEnd)
            .apply()
        AwayTimeWidgetUpdater.refreshAll(context)
    }

    fun onScreenOff(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val sp = prefs(context)
        if (sp.getLong(KEY_LAST_SCREEN_OFF, 0L) <= 0L) {
            sp.edit().putLong(KEY_LAST_SCREEN_OFF, nowMs).apply()
        }
    }

    fun onUserPresent(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val sp = prefs(context)
        val offMs = sp.getLong(KEY_LAST_SCREEN_OFF, 0L)
        if (offMs <= 0L) return

        val editor = sp.edit().putLong(KEY_LAST_SCREEN_OFF, 0L)

        if (nowMs > offMs) {
            val startMin = getDayStartMinutes(context)
            val endMin = getDayEndMinutes(context)
            val zone = ZoneId.systemDefault()
            val perDayIntervals = calculateActiveWindowIntervalsByDay(offMs, nowMs, startMin, endMin, zone)

            for ((date, intervals) in perDayIntervals) {
                val dayDelta = intervals.sumOf { max(0L, it.second - it.first) }
                if (dayDelta > 0L) {
                    val msKey = bucketKey(date)
                    editor.putLong(msKey, sp.getLong(msKey, 0L) + dayDelta)

                    val segKey = sessionsKey(date)
                    val existing = sp.getString(segKey, "").orEmpty()
                    val appended = intervals.joinToString(",") { "${it.first}:${it.second}" }
                    val combined = if (existing.isEmpty()) appended else "$existing,$appended"
                    editor.putString(segKey, combined)
                }
            }
        }

        pruneOldEntries(sp, editor, LocalDate.now())
        editor.apply()
        AwayTimeWidgetUpdater.refreshAll(context)
    }

    fun calculateActiveWindowOverlapMs(
        screenOffEpochMs: Long,
        unlockEpochMs: Long,
        dayStartMinutes: Int,
        dayEndMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = calculateActiveWindowIntervalsByDay(
        screenOffEpochMs,
        unlockEpochMs,
        dayStartMinutes,
        dayEndMinutes,
        zone
    ).values.flatten().sumOf { max(0L, it.second - it.first) }

    private fun calculateActiveWindowIntervalsByDay(
        screenOffEpochMs: Long,
        unlockEpochMs: Long,
        dayStartMinutes: Int,
        dayEndMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, List<Pair<Long, Long>>> {
        if (unlockEpochMs <= screenOffEpochMs) return emptyMap()

        val result = linkedMapOf<LocalDate, MutableList<Pair<Long, Long>>>()
        val startDate = Instant.ofEpochMilli(screenOffEpochMs).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(unlockEpochMs).atZone(zone).toLocalDate()
        val minAllowedDate = endDate.minusDays(HISTORY_DAYS - 1)
        var cursor = if (startDate.isBefore(minAllowedDate)) minAllowedDate else startDate

        while (!cursor.isAfter(endDate)) {
            val dayStartMs = cursor.atStartOfDay(zone).toInstant().toEpochMilli()
            val nextDayStartMs = cursor.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val segments = mutableListOf<Pair<Long, Long>>()

            when {
                dayStartMinutes == dayEndMinutes ||
                    (dayStartMinutes == 0 && dayEndMinutes == MINUTES_PER_DAY) -> {
                    clipInterval(screenOffEpochMs, unlockEpochMs, dayStartMs, nextDayStartMs)?.let {
                        segments.add(it)
                    }
                }

                dayStartMinutes < dayEndMinutes -> {
                    val winStart = minuteEpochMs(cursor, dayStartMinutes, zone)
                    val winEnd = minuteEpochMs(cursor, dayEndMinutes, zone)
                    clipInterval(screenOffEpochMs, unlockEpochMs, winStart, winEnd)?.let {
                        segments.add(it)
                    }
                }

                else -> {
                    val part1End = minuteEpochMs(cursor, dayEndMinutes, zone)
                    val part2Start = minuteEpochMs(cursor, dayStartMinutes, zone)
                    clipInterval(screenOffEpochMs, unlockEpochMs, dayStartMs, part1End)?.let {
                        segments.add(it)
                    }
                    clipInterval(screenOffEpochMs, unlockEpochMs, part2Start, nextDayStartMs)?.let {
                        segments.add(it)
                    }
                }
            }

            if (segments.isNotEmpty()) {
                result[cursor] = segments
            }
            cursor = cursor.plusDays(1)
        }
        return result
    }

    fun activeWindowDurationMs(dayStartMinutes: Int, dayEndMinutes: Int): Long {
        val minutes = when {
            dayStartMinutes == dayEndMinutes -> MINUTES_PER_DAY
            dayStartMinutes < dayEndMinutes -> dayEndMinutes - dayStartMinutes
            else -> (MINUTES_PER_DAY - dayStartMinutes) + dayEndMinutes
        }
        return minutes.coerceAtLeast(1) * 60_000L
    }

    fun getSummary(context: Context): AwayTimeSummary {
        val sp = prefs(context)
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()
        val startMin = getDayStartMinutes(context)
        val endMin = getDayEndMinutes(context)
        val windowMs = activeWindowDurationMs(startMin, endMin)

        val days = (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            DayAwayEntry(date = date, awayMs = sp.getLong(bucketKey(date), 0L))
        }

        val todayMs = days.last().awayMs
        val weeklyTotalMs = days.sumOf { it.awayMs }
        val nonZeroDays = days.count { it.awayMs > 0L }
        val dailyAvgMs = if (nonZeroDays > 0) weeklyTotalMs / nonZeroDays else 0L
        val ratio = (todayMs.toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)

        val segments = readSegmentsForDay(sp, today, startMin, endMin, zone)
        val currentRatio = computeCurrentTimeRatio(now, startMin, endMin)
        val needleShowsTime = getNeedleShowsCurrentTime(context)

        return AwayTimeSummary(
            todayMs = todayMs,
            activeWindowDurationMs = windowMs,
            todayRatio = ratio,
            todaySegments = segments,
            currentTimeRatio = currentRatio,
            needleShowsCurrentTime = needleShowsTime,
            last7Days = days,
            weeklyTotalMs = weeklyTotalMs,
            dailyAverageMs = dailyAvgMs,
            dayStartMinutes = startMin,
            dayEndMinutes = endMin
        )
    }

    private fun computeCurrentTimeRatio(
        now: ZonedDateTime,
        dayStartMinutes: Int,
        dayEndMinutes: Int
    ): Float {
        val nowMinutes = now.hour * 60f + now.minute + now.second / 60f
        return when {
            dayStartMinutes == dayEndMinutes ||
                (dayStartMinutes == 0 && dayEndMinutes == MINUTES_PER_DAY) -> {
                (nowMinutes / MINUTES_PER_DAY).coerceIn(0f, 1f)
            }

            dayStartMinutes < dayEndMinutes -> {
                val span = (dayEndMinutes - dayStartMinutes).coerceAtLeast(1).toFloat()
                ((nowMinutes - dayStartMinutes) / span).coerceIn(0f, 1f)
            }

            else -> {
                val span = ((MINUTES_PER_DAY - dayStartMinutes) + dayEndMinutes).coerceAtLeast(1).toFloat()
                val elapsed = if (nowMinutes >= dayStartMinutes) {
                    nowMinutes - dayStartMinutes
                } else if (nowMinutes <= dayEndMinutes) {
                    (MINUTES_PER_DAY - dayStartMinutes) + nowMinutes
                } else {
                    span
                }
                (elapsed / span).coerceIn(0f, 1f)
            }
        }
    }

    private fun readSegmentsForDay(
        sp: SharedPreferences,
        date: LocalDate,
        dayStartMinutes: Int,
        dayEndMinutes: Int,
        zone: ZoneId
    ): List<AwaySegment> {
        val raw = sp.getString(sessionsKey(date), null).orEmpty()
        if (raw.isEmpty()) return emptyList()

        val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val windowDurationMin = activeWindowDurationMs(dayStartMinutes, dayEndMinutes) / 60_000f

        val list = mutableListOf<AwaySegment>()
        for (token in raw.split(',')) {
            val parts = token.split(':')
            if (parts.size != 2) continue
            val sEpoch = parts[0].toLongOrNull() ?: continue
            val eEpoch = parts[1].toLongOrNull() ?: continue
            if (eEpoch <= sEpoch) continue

            val sMin = (sEpoch - dayStartMs) / 60_000f
            val eMin = (eEpoch - dayStartMs) / 60_000f

            val sf: Float
            val ef: Float
            when {
                dayStartMinutes == dayEndMinutes ||
                    (dayStartMinutes == 0 && dayEndMinutes == MINUTES_PER_DAY) -> {
                    sf = (sMin / MINUTES_PER_DAY).coerceIn(0f, 1f)
                    ef = (eMin / MINUTES_PER_DAY).coerceIn(0f, 1f)
                }

                dayStartMinutes < dayEndMinutes -> {
                    sf = ((sMin - dayStartMinutes) / windowDurationMin).coerceIn(0f, 1f)
                    ef = ((eMin - dayStartMinutes) / windowDurationMin).coerceIn(0f, 1f)
                }

                else -> {
                    val mappedStart = if (sMin >= dayStartMinutes) {
                        sMin - dayStartMinutes
                    } else {
                        (MINUTES_PER_DAY - dayStartMinutes) + sMin
                    }
                    val mappedEnd = if (eMin >= dayStartMinutes) {
                        eMin - dayStartMinutes
                    } else {
                        (MINUTES_PER_DAY - dayStartMinutes) + eMin
                    }
                    sf = (mappedStart / windowDurationMin).coerceIn(0f, 1f)
                    ef = (mappedEnd / windowDurationMin).coerceIn(0f, 1f)
                }
            }

            if (ef > sf) {
                list.add(AwaySegment(sf, ef))
            }
        }
        return list.sortedBy { it.startFraction }
    }

    fun formatCompact(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
    }

    fun formatWeekly(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "${hours}hr ${mins}min" else "${mins}min"
    }

    fun formatSpaced(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "$hours hr $mins min" else "$mins min"
    }

    fun formatTimeMinutes(minutes: Int): String {
        val wrapped = ((minutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val h = wrapped / 60
        val m = wrapped % 60
        return String.format(Locale.ENGLISH, "%02d:%02d", h, m)
    }

    fun formatDateRange(start: LocalDate, end: LocalDate): String =
        "${start.format(RANGE_FMT)} – ${end.format(RANGE_FMT)}"

    private fun minuteEpochMs(date: LocalDate, minutes: Int, zone: ZoneId): Long {
        val zdt: ZonedDateTime = if (minutes >= MINUTES_PER_DAY) {
            date.plusDays(1).atStartOfDay(zone)
        } else {
            ZonedDateTime.of(date, LocalTime.of(minutes / 60, minutes % 60), zone)
        }
        return zdt.toInstant().toEpochMilli()
    }

    private fun clipInterval(
        aStart: Long,
        aEnd: Long,
        bStart: Long,
        bEnd: Long
    ): Pair<Long, Long>? {
        val start = max(aStart, bStart)
        val end = min(aEnd, bEnd)
        return if (end > start) start to end else null
    }

    private fun bucketKey(date: LocalDate): String = BUCKET_PREFIX + date.format(DATE_KEY_FMT)
    private fun sessionsKey(date: LocalDate): String = SESSIONS_PREFIX + date.format(DATE_KEY_FMT)

    private fun pruneOldEntries(
        sp: SharedPreferences,
        editor: SharedPreferences.Editor,
        today: LocalDate
    ) {
        val cutoff = today.minusDays(HISTORY_DAYS - 1)
        for (key in sp.all.keys) {
            val rawDate = when {
                key.startsWith(BUCKET_PREFIX) -> key.removePrefix(BUCKET_PREFIX)
                key.startsWith(SESSIONS_PREFIX) -> key.removePrefix(SESSIONS_PREFIX)
                else -> continue
            }
            val parsed = try {
                LocalDate.parse(rawDate, DATE_KEY_FMT)
            } catch (_: RuntimeException) {
                null
            }
            if (parsed == null || parsed.isBefore(cutoff)) {
                editor.remove(key)
            }
        }
    }
}
