package com.qstile.coloros.countdown

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

enum class CountdownFormat(val key: String, val label: String) {
    DAYS("days", "Days"),
    WEEKS_DAYS("weeks_days", "Weeks & Days"),
    MONTHS_DAYS("months_days", "Months & Days");

    fun next(): CountdownFormat = when (this) {
        DAYS -> WEEKS_DAYS
        WEEKS_DAYS -> MONTHS_DAYS
        MONTHS_DAYS -> DAYS
    }

    companion object {
        fun fromKey(value: String?): CountdownFormat =
            entries.firstOrNull { it.key == value } ?: DAYS
    }
}

enum class CountdownShape(val key: String, val label: String) {
    DOUBLE_PILL("double_pill", "Double Pill"),
    CLOVER("clover", "Clover"),
    HOURGLASS("hourglass", "Hourglass"),
    SCALLOP_8("scallop", "Flower"),
    ARCH("arch", "Arch");

    companion object {
        fun fromKey(value: String?): CountdownShape =
            entries.firstOrNull { it.key == value } ?: DOUBLE_PILL
    }
}

enum class CountdownRecurring(val key: String, val label: String) {
    NEVER("never", "Never"),
    WEEKLY("weekly", "Weekly"),
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly");

    fun next(): CountdownRecurring = when (this) {
        NEVER -> WEEKLY
        WEEKLY -> MONTHLY
        MONTHLY -> YEARLY
        YEARLY -> NEVER
    }

    companion object {
        fun fromKey(value: String?): CountdownRecurring =
            entries.firstOrNull { it.key == value } ?: NEVER
    }
}

data class CountdownConfig(
    val appWidgetId: Int,
    val name: String,
    val targetDate: LocalDate,
    val createdDate: LocalDate,
    val format: CountdownFormat,
    val shape: CountdownShape,
    val showRemainingOnFirstPage: Boolean,
    val showingRemainingPage: Boolean,
    val recurring: CountdownRecurring,
    val reminderEnabled: Boolean
) {
    private val effectiveTarget: LocalDate
        get() = advanceRecurringIfNeeded(targetDate, recurring, LocalDate.now())

    val effectiveTargetDate: LocalDate
        get() = effectiveTarget

    val daysDelta: Long
        get() = ChronoUnit.DAYS.between(LocalDate.now(), effectiveTarget)

    val isPastCountUp: Boolean
        get() = daysDelta < 0L

    val progress: Float
        get() {
            val today = LocalDate.now()
            val target = effectiveTarget
            if (!target.isAfter(today)) return 1f
            val totalSpan = ChronoUnit.DAYS.between(createdDate, target).coerceAtLeast(1L)
            val elapsed = ChronoUnit.DAYS.between(createdDate, today).coerceAtLeast(0L)
            return (elapsed.toFloat() / totalSpan.toFloat()).coerceIn(0.08f, 1f)
        }

    fun formattedValue(): String {
        val today = LocalDate.now()
        val target = effectiveTarget
        val delta = ChronoUnit.DAYS.between(today, target)
        if (delta == 0L) return "TODAY"

        val prefix = if (delta < 0L) "+" else ""
        val absDays = abs(delta)
        val start = if (delta >= 0L) today else target
        val end = if (delta >= 0L) target else today

        return when (format) {
            CountdownFormat.DAYS -> "${prefix}${absDays}D"
            CountdownFormat.WEEKS_DAYS -> {
                val weeks = absDays / 7L
                val days = absDays % 7L
                when {
                    weeks == 0L -> "${prefix}${days}D"
                    days == 0L -> "${prefix}${weeks}W"
                    else -> "${prefix}${weeks}W ${days}D"
                }
            }
            CountdownFormat.MONTHS_DAYS -> {
                val period = Period.between(start, end)
                val totalMonths = period.years * 12 + period.months
                val days = period.days
                when {
                    totalMonths == 0 -> "${prefix}${days}D"
                    days == 0 -> "${prefix}${totalMonths}M"
                    else -> "${prefix}${totalMonths}M ${days}D"
                }
            }
        }
    }

    fun formattedTargetDate(): String = effectiveTarget.format(DATE_DISPLAY_FMT)

    fun eventCaption(): String = "$name · ${effectiveTarget.format(SHORT_DATE_FMT)}"

    companion object {
        private val DATE_DISPLAY_FMT = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
        private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

        fun advanceRecurringIfNeeded(
            base: LocalDate,
            recurring: CountdownRecurring,
            today: LocalDate
        ): LocalDate {
            if (recurring == CountdownRecurring.NEVER || !base.isBefore(today)) return base
            var current = base
            var safety = 0
            while (current.isBefore(today) && safety < 2000) {
                current = when (recurring) {
                    CountdownRecurring.WEEKLY -> current.plusWeeks(1)
                    CountdownRecurring.MONTHLY -> current.plusMonths(1)
                    CountdownRecurring.YEARLY -> current.plusYears(1)
                    CountdownRecurring.NEVER -> break
                }
                safety++
            }
            return current
        }
    }
}

object CountdownPrefs {
    private const val PREFS_NAME = "countdown_prefs"
    const val DRAFT_KEY = "draft"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun storageKeyFor(appWidgetId: Int): String =
        if (appWidgetId != 0) appWidgetId.toString() else DRAFT_KEY

    private fun kName(k: String) = "name_$k"
    private fun kTarget(k: String) = "target_$k"
    private fun kCreated(k: String) = "created_$k"
    private fun kFormat(k: String) = "format_$k"
    private fun kShape(k: String) = "shape_$k"
    private fun kShowFirst(k: String) = "show_first_$k"
    private fun kPageRemaining(k: String) = "page_rem_$k"
    private fun kRecurring(k: String) = "recurring_$k"
    private fun kReminder(k: String) = "reminder_$k"

    fun getConfig(context: Context, appWidgetId: Int): CountdownConfig =
        getConfigByKey(context, storageKeyFor(appWidgetId), appWidgetId)

    fun getConfigByKey(
        context: Context,
        key: String,
        appWidgetId: Int = key.toIntOrNull() ?: 0
    ): CountdownConfig {
        val sp = prefs(context)
        val today = LocalDate.now()
        val target = sp.getString(kTarget(key), null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: today.plusDays(14)
        val created = sp.getString(kCreated(key), null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: today
        val showFirst = sp.getBoolean(kShowFirst(key), true)
        val pageRemaining = sp.getBoolean(kPageRemaining(key), showFirst)

        return CountdownConfig(
            appWidgetId = appWidgetId,
            name = sp.getString(kName(key), "Event").orEmpty().ifBlank { "Event" },
            targetDate = target,
            createdDate = created,
            format = CountdownFormat.fromKey(sp.getString(kFormat(key), CountdownFormat.DAYS.key)),
            shape = CountdownShape.fromKey(sp.getString(kShape(key), CountdownShape.DOUBLE_PILL.key)),
            showRemainingOnFirstPage = showFirst,
            showingRemainingPage = pageRemaining,
            recurring = CountdownRecurring.fromKey(sp.getString(kRecurring(key), CountdownRecurring.NEVER.key)),
            reminderEnabled = sp.getBoolean(kReminder(key), false)
        )
    }

    fun saveConfig(
        context: Context,
        key: String,
        name: String,
        targetDate: LocalDate,
        format: CountdownFormat,
        shape: CountdownShape,
        showRemainingOnFirstPage: Boolean,
        recurring: CountdownRecurring,
        reminderEnabled: Boolean
    ) {
        val sp = prefs(context)
        val existingCreated = sp.getString(kCreated(key), null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val today = LocalDate.now()
        val created = if (existingCreated != null && !existingCreated.isAfter(targetDate)) {
            existingCreated
        } else {
            today
        }
        sp.edit()
            .putString(kName(key), name.trim().ifBlank { "Event" })
            .putString(kTarget(key), targetDate.toString())
            .putString(kCreated(key), created.toString())
            .putString(kFormat(key), format.key)
            .putString(kShape(key), shape.key)
            .putBoolean(kShowFirst(key), showRemainingOnFirstPage)
            .putBoolean(kPageRemaining(key), showRemainingOnFirstPage)
            .putString(kRecurring(key), recurring.key)
            .putBoolean(kReminder(key), reminderEnabled)
            .apply()
    }

    fun flipPage(context: Context, appWidgetId: Int) {
        val key = storageKeyFor(appWidgetId)
        val sp = prefs(context)
        val current = sp.getBoolean(kPageRemaining(key), sp.getBoolean(kShowFirst(key), true))
        sp.edit().putBoolean(kPageRemaining(key), !current).apply()
    }

    fun migrateDraftIfNeeded(context: Context, newAppWidgetId: Int) {
        if (newAppWidgetId == 0) return
        val targetKey = newAppWidgetId.toString()
        val sp = prefs(context)
        if (sp.contains(kTarget(targetKey))) return
        if (!sp.contains(kTarget(DRAFT_KEY))) return

        val draft = getConfigByKey(context, DRAFT_KEY, 0)
        saveConfig(
            context = context,
            key = targetKey,
            name = draft.name,
            targetDate = draft.targetDate,
            format = draft.format,
            shape = draft.shape,
            showRemainingOnFirstPage = draft.showRemainingOnFirstPage,
            recurring = draft.recurring,
            reminderEnabled = draft.reminderEnabled
        )
        clearKey(context, DRAFT_KEY)
        if (draft.reminderEnabled) {
            CountdownReminderReceiver.scheduleReminder(context, newAppWidgetId)
        }
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        CountdownReminderReceiver.cancelReminder(context, appWidgetId)
        clearKey(context, storageKeyFor(appWidgetId))
    }

    private fun clearKey(context: Context, key: String) {
        prefs(context).edit()
            .remove(kName(key))
            .remove(kTarget(key))
            .remove(kCreated(key))
            .remove(kFormat(key))
            .remove(kShape(key))
            .remove(kShowFirst(key))
            .remove(kPageRemaining(key))
            .remove(kRecurring(key))
            .remove(kReminder(key))
            .apply()
    }
}
