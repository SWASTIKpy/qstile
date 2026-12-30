package com.qstile.coloros.water

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

enum class WaterUnit(val key: String, val shortLabel: String) {
    ML("ml", "ML"),
    OZ("oz", "OZ");

    fun toggled(): WaterUnit = if (this == ML) OZ else ML

    companion object {
        const val ML_PER_OZ = 29.5735f
        fun fromKey(value: String?): WaterUnit =
            if (value == OZ.key) OZ else ML
    }
}

data class DayWaterEntry(
    val date: LocalDate,
    val intakeMl: Int
)

data class WaterSnapshot(
    val todayMl: Int,
    val dailyGoalMl: Int,
    val glassSizeMl: Int,
    val unit: WaterUnit,
    val resetSubtractsOne: Boolean,
    val last7Days: List<DayWaterEntry>
) {
    val progress: Float
        get() = if (dailyGoalMl <= 0) 0f else (todayMl.toFloat() / dailyGoalMl.toFloat()).coerceIn(0f, 1f)

    val percentInt: Int
        get() = (progress * 100f).roundToInt().coerceIn(0, 100)

    val isGoalReached: Boolean
        get() = todayMl >= dailyGoalMl

    fun formatValue(ml: Int): String =
        if (unit == WaterUnit.OZ) {
            String.format(java.util.Locale.US, "%.0f", ml / WaterUnit.ML_PER_OZ)
        } else {
            ml.toString()
        }

    fun todayHeadline(): String = formatValue(todayMl)

    fun todayUnitCaption(): String = if (unit == WaterUnit.OZ) "oz today" else "ml today"

    fun remainingSubtitle(): String {
        if (isGoalReached) return "Goal reached!"
        val remainMl = (dailyGoalMl - todayMl).coerceAtLeast(0)
        return if (unit == WaterUnit.OZ) {
            "${formatValue(remainMl)} oz remaining"
        } else {
            "$remainMl ml remaining"
        }
    }
}

object WaterPrefs {
    private const val PREFS_NAME = "water_prefs"
    private const val KEY_GOAL_ML = "daily_goal_ml"
    private const val KEY_GLASS_ML = "glass_size_ml"
    private const val KEY_UNIT = "unit"
    private const val KEY_RESET_UNDO = "reset_subtracts_one"
    private const val BUCKET_PREFIX = "water_ml_"
    private const val HISTORY_DAYS = 14L

    const val DEFAULT_GOAL_ML = 2000
    const val DEFAULT_GLASS_ML = 250

    private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun bucketKey(date: LocalDate) = "$BUCKET_PREFIX${date.format(DATE_FMT)}"

    fun getSnapshot(context: Context): WaterSnapshot {
        val sp = prefs(context)
        val today = LocalDate.now()
        val days = (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            DayWaterEntry(date = d, intakeMl = sp.getInt(bucketKey(d), 0).coerceAtLeast(0))
        }
        return WaterSnapshot(
            todayMl = days.last().intakeMl,
            dailyGoalMl = sp.getInt(KEY_GOAL_ML, DEFAULT_GOAL_ML).coerceIn(500, 10_000),
            glassSizeMl = sp.getInt(KEY_GLASS_ML, DEFAULT_GLASS_ML).coerceIn(50, 2_000),
            unit = WaterUnit.fromKey(sp.getString(KEY_UNIT, WaterUnit.ML.key)),
            resetSubtractsOne = sp.getBoolean(KEY_RESET_UNDO, true),
            last7Days = days
        )
    }

    fun addGlass(context: Context) {
        val sp = prefs(context)
        val today = LocalDate.now()
        val key = bucketKey(today)
        val glass = sp.getInt(KEY_GLASS_ML, DEFAULT_GLASS_ML).coerceIn(50, 2_000)
        val updated = (sp.getInt(key, 0) + glass).coerceAtMost(20_000)
        val editor = sp.edit().putInt(key, updated)
        pruneOldEntries(sp, editor, today)
        editor.apply()
    }

    fun handleResetOrUndo(context: Context) {
        val sp = prefs(context)
        val today = LocalDate.now()
        val key = bucketKey(today)
        val undoOne = sp.getBoolean(KEY_RESET_UNDO, true)
        val updated = if (undoOne) {
            val glass = sp.getInt(KEY_GLASS_ML, DEFAULT_GLASS_ML).coerceIn(50, 2_000)
            (sp.getInt(key, 0) - glass).coerceAtLeast(0)
        } else {
            0
        }
        sp.edit().putInt(key, updated).apply()
    }

    fun toggleUnit(context: Context) {
        val sp = prefs(context)
        val current = WaterUnit.fromKey(sp.getString(KEY_UNIT, WaterUnit.ML.key))
        sp.edit().putString(KEY_UNIT, current.toggled().key).apply()
    }

    fun setDailyGoalMl(context: Context, goalMl: Int) {
        prefs(context).edit().putInt(KEY_GOAL_ML, goalMl.coerceIn(500, 10_000)).apply()
    }

    fun setGlassSizeMl(context: Context, glassMl: Int) {
        prefs(context).edit().putInt(KEY_GLASS_ML, glassMl.coerceIn(50, 2_000)).apply()
    }

    fun setResetSubtractsOne(context: Context, undoOne: Boolean) {
        prefs(context).edit().putBoolean(KEY_RESET_UNDO, undoOne).apply()
    }

    fun setUnit(context: Context, unit: WaterUnit) {
        prefs(context).edit().putString(KEY_UNIT, unit.key).apply()
    }

    private fun pruneOldEntries(sp: SharedPreferences, editor: SharedPreferences.Editor, today: LocalDate) {
        val cutoff = today.minusDays(HISTORY_DAYS)
        for (key in sp.all.keys) {
            if (key.startsWith(BUCKET_PREFIX)) {
                val datePart = key.removePrefix(BUCKET_PREFIX)
                val parsed = runCatching { LocalDate.parse(datePart, DATE_FMT) }.getOrNull()
                if (parsed != null && parsed.isBefore(cutoff)) {
                    editor.remove(key)
                }
            }
        }
    }
}
