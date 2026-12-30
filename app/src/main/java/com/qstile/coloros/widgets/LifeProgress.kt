package com.qstile.coloros.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class ProgressMetric(
    val label: String,
    val fraction: Float,
    val decimals: Int = 0,
    val contextText: String = ""
) {
    val safeFraction: Float
        get() = fraction.coerceIn(0f, 1f)

    val percentText: String
        get() {
            val pct = safeFraction * 100f
            return if (decimals >= 1) {
                String.format(Locale.US, "%.1f%%", pct)
            } else {
                "${pct.roundToInt()}%"
            }
        }

    val numberOnlyText: String
        get() = String.format(Locale.US, "%.1f", safeFraction * 100f)

    val progressInt: Int
        get() = (safeFraction * 1000f).roundToInt().coerceIn(0, 1000)
}

data class TimeProgressSnapshot(
    val year: Int,
    val yearMetric: ProgressMetric,
    val dayMetric: ProgressMetric,
    val weekMetric: ProgressMetric,
    val monthMetric: ProgressMetric,
    val quarterMetric: ProgressMetric,
    val lifeMetric: ProgressMetric
)

/**
 * Pure timestamp-based progress calculations + crisp native-DPI 36-tick watch-dial gauge renderer.
 * All typography and linear progress bars are rendered natively in XML RemoteViews at full PPI.
 */
object LifeProgressCalculator {

    private const val TICK_COUNT = 36
    private const val COLOR_TICK_REMAINING = 0xFF2A2C32.toInt()
    private const val COLOR_TICK_ACTIVE = 0xFF1B77FF.toInt()
    private const val COLOR_TICK_DONE = Color.WHITE

    fun calculate(context: Context): TimeProgressSnapshot {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()

        val yearStart = LocalDate.of(today.year, 1, 1).atStartOfDay(zone)
        val nextYearStart = LocalDate.of(today.year + 1, 1, 1).atStartOfDay(zone)
        val yearDaysLeft = ChronoUnit.DAYS.between(today, nextYearStart.toLocalDate()).coerceAtLeast(0L)
        val yearContext = when (yearDaysLeft) {
            0L -> "Last day"
            1L -> "1 day left"
            else -> "$yearDaysLeft days left"
        }

        val dayStart = today.atStartOfDay(zone)
        val nextDayStart = today.plusDays(1).atStartOfDay(zone)
        val hoursLeft = Duration.between(now, nextDayStart).toHours().coerceAtLeast(0L)
        val dayContext = if (hoursLeft <= 1L) "< 1h left" else "${hoursLeft}h left"

        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone)
        val nextWeekStart = weekStart.plusWeeks(1)
        val weekDaysLeft = ChronoUnit.DAYS.between(today, nextWeekStart.toLocalDate()).coerceAtLeast(0L)

        val monthStart = LocalDate.of(today.year, today.monthValue, 1).atStartOfDay(zone)
        val nextMonthStart = monthStart.plusMonths(1)
        val monthDaysLeft = ChronoUnit.DAYS.between(today, nextMonthStart.toLocalDate()).coerceAtLeast(0L)

        val qStartMonth = ((today.monthValue - 1) / 3) * 3 + 1
        val quarterStart = LocalDate.of(today.year, qStartMonth, 1).atStartOfDay(zone)
        val nextQuarterStart = quarterStart.plusMonths(3)
        val quarterDaysLeft = ChronoUnit.DAYS.between(today, nextQuarterStart.toLocalDate()).coerceAtLeast(0L)

        val birthDate = LifeQuotePrefs.getBirthDate(context)
        val expectedAge = LifeQuotePrefs.getExpectedDeathAge(context)
        val currentAge = LifeQuotePrefs.getLifespanSnapshot(context).currentAge
        val yearsLeft = (expectedAge - currentAge).coerceAtLeast(0)
        val birthStart = birthDate.atStartOfDay(zone)
        val endDate = birthDate.plusYears(expectedAge.toLong()).atStartOfDay(zone)

        return TimeProgressSnapshot(
            year = today.year,
            yearMetric = ProgressMetric(
                label = "${today.year} · YEAR",
                fraction = elapsedFraction(yearStart, nextYearStart, now),
                decimals = 1,
                contextText = yearContext
            ),
            dayMetric = ProgressMetric(
                label = "DAY",
                fraction = elapsedFraction(dayStart, nextDayStart, now),
                decimals = 0,
                contextText = dayContext
            ),
            weekMetric = ProgressMetric(
                label = "WEEK",
                fraction = elapsedFraction(weekStart, nextWeekStart, now),
                decimals = 0,
                contextText = "${weekDaysLeft}d left"
            ),
            monthMetric = ProgressMetric(
                label = "MONTH",
                fraction = elapsedFraction(monthStart, nextMonthStart, now),
                decimals = 0,
                contextText = "${monthDaysLeft}d left"
            ),
            quarterMetric = ProgressMetric(
                label = "QUARTER",
                fraction = elapsedFraction(quarterStart, nextQuarterStart, now),
                decimals = 0,
                contextText = "${quarterDaysLeft}d left"
            ),
            lifeMetric = ProgressMetric(
                label = "LIFE",
                fraction = elapsedFraction(birthStart, endDate, now),
                decimals = 1,
                contextText = "${yearsLeft}y left"
            )
        )
    }

    private fun elapsedFraction(
        start: ZonedDateTime,
        end: ZonedDateTime,
        now: ZonedDateTime
    ): Float {
        val total = Duration.between(start, end).seconds.coerceAtLeast(1L).toDouble()
        val elapsed = Duration.between(start, now).seconds.toDouble()
        return (elapsed / total).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Renders a razor-sharp 36-segment vertical micro-slat watch-dial gauge strictly capped
     * at <= 120 KB ARGB_8888 (widthPx <= 780, heightPx = 36) so Binder limits are never hit.
     */
    fun renderWatchTickGauge(
        context: Context,
        fraction: Float,
        widthDp: Float = 272f,
        heightDp: Float = 18f
    ): Bitmap? = try {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val rawW = (widthDp * density).roundToInt().coerceAtLeast(144)
        // 780 * 36 * 4 bytes = ~112 KB (strictly <= 120 KB)
        val w = rawW.coerceAtMost(780)
        val h = 36

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clamped = fraction.coerceIn(0f, 1f)
        val completedCount = (clamped * TICK_COUNT).roundToInt().coerceIn(0, TICK_COUNT)
        val activeIndex = (completedCount - 1).coerceAtLeast(if (clamped > 0f) 0 else -1)

        val slatW = (w.toFloat() / TICK_COUNT * 0.34f).coerceIn(3f, 8f)
        val normalH = h * 0.72f
        val activeH = h.toFloat()
        val slotSpan = (w.toFloat() - slatW) / (TICK_COUNT - 1)
        val radius = slatW / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        val rect = RectF()
        for (i in 0 until TICK_COUNT) {
            val isActive = i == activeIndex
            val isCompleted = i < activeIndex

            val left = i * slotSpan
            val slatH = if (isActive) activeH else normalH
            val top = (h - slatH) / 2f
            rect.set(left, top, left + slatW, top + slatH)

            paint.color = when {
                isActive -> COLOR_TICK_ACTIVE
                isCompleted -> blendColor(
                    COLOR_TICK_DONE,
                    COLOR_TICK_ACTIVE,
                    if (activeIndex > 0) ((i.toFloat() / activeIndex) * 0.65f).coerceIn(0f, 0.65f) else 0f
                )
                else -> COLOR_TICK_REMAINING
            }
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        bitmap
    } catch (_: Throwable) {
        null
    }

    private fun blendColor(from: Int, to: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(from) * inv + Color.red(to) * ratio).roundToInt()
        val g = (Color.green(from) * inv + Color.green(to) * ratio).roundToInt()
        val b = (Color.blue(from) * inv + Color.blue(to) * ratio).roundToInt()
        return Color.rgb(r, g, b)
    }
}
