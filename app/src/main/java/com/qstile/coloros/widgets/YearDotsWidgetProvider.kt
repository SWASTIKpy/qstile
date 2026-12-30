package com.qstile.coloros.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.widget.RemoteViews
import com.qstile.coloros.R
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 365/366-Day Year Dot Matrix Widget (4x2 default, resizable).
 *
 * - Zero background timers / alarms: reads LocalDate.now() on render, refreshed lazily via
 *   ACTION_USER_PRESENT, ACTION_DATE_CHANGED, and updatePeriodMillis="1800000".
 * - All header typography rendered in native XML RemoteViews (zero blurry bitmap text).
 * - Dot matrix bitmap strictly preserves 1:1 aspect ratio and stays <= 550 KB ARGB_8888.
 */
class YearDotsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        YearDotsWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        YearDotsWidgetUpdater.updateWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            YearDotsWidgetUpdater.ACTION_TOGGLE_READOUT -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    YearDotsWidgetUpdater.toggleReadoutMode(context, id)
                    val manager = AppWidgetManager.getInstance(context)
                    YearDotsWidgetUpdater.updateWidgets(context, manager, intArrayOf(id))
                }
            }

            Intent.ACTION_DATE_CHANGED -> {
                YearDotsWidgetUpdater.refreshAll(context)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        YearDotsWidgetUpdater.clearWidgets(context, appWidgetIds)
    }
}

object YearDotsWidgetUpdater {

    const val ACTION_TOGGLE_READOUT = "com.qstile.coloros.action.YEAR_DOTS_TOGGLE_READOUT"

    private const val PREFS_NAME = "year_dots_prefs"
    private const val KEY_SHOW_ELAPSED_PREFIX = "show_elapsed_"

    private const val COLOR_DOT_ELAPSED = 0xF2FFFFFF.toInt()  // Crisp white over Living Flow tint
    private const val COLOR_DOT_TODAY = 0xFFFF2A3C.toInt()    // Vibrant Berserk crimson
    private const val COLOR_DOT_HALO = 0x52FF2A3C             // 32% alpha outer halo
    private const val COLOR_DOT_UPCOMING = 0xFF383B45.toInt() // Visible frosted dark dot over tints

    // Strictly <= 550 KB ARGB_8888 (135,000 * 4 bytes = 540 KB)
    private const val MAX_BITMAP_PIXELS = 135_000f

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, YearDotsWidgetProvider::class.java)
        )
        if (ids.isNotEmpty()) {
            updateWidgets(appContext, manager, ids)
        }
    }

    fun toggleReadoutMode(context: Context, appWidgetId: Int) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_SHOW_ELAPSED_PREFIX$appWidgetId"
        sp.edit().putBoolean(key, !sp.getBoolean(key, false)).apply()
    }

    fun clearWidgets(context: Context, appWidgetIds: IntArray) {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
        for (id in appWidgetIds) {
            editor.remove("$KEY_SHOW_ELAPSED_PREFIX$id")
        }
        editor.apply()
    }

    fun updateWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val today = LocalDate.now()
        val year = today.year
        val dayOfYear = today.dayOfYear
        val totalDays = today.lengthOfYear() // 365 or 366 in leap years
        val remainingDays = (totalDays - dayOfYear).coerceAtLeast(0)
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        for (id in widgetIds) {
            val showElapsed = sp.getBoolean("$KEY_SHOW_ELAPSED_PREFIX$id", false)
            val countValue = if (showElapsed) "$dayOfYear / $totalDays" else "${remainingDays}D"
            val countCaption = if (showElapsed) "DAYS" else "REMAINING"

            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 152f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            // Padding 16dp*2 = 32dp H; vertical chrome: padding 32 + header ~34 + margin 10 = 76dp
            val dotWidthDp = (size.widthDp - 32f).coerceAtLeast(120f)
            val dotHeightDp = (size.heightDp - 76f).coerceAtLeast(48f)

            val dotBitmap = renderDotMatrix(
                context = context,
                dayOfYear = dayOfYear,
                totalDays = totalDays,
                widthDp = dotWidthDp,
                heightDp = dotHeightDp
            )

            val toggleIntent = Intent(context, YearDotsWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_READOUT
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            val togglePending = PendingIntent.getBroadcast(
                context,
                70_000 + id,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_year_dots).apply {
                setTextViewText(R.id.wyd_year_num, year.toString())
                setTextViewText(R.id.wyd_count_value, countValue)
                setTextViewText(R.id.wyd_count_caption, countCaption)
                if (dotBitmap != null) {
                    setImageViewBitmap(R.id.wyd_dots_matrix, dotBitmap)
                }
                setOnClickPendingIntent(R.id.widget_year_dots_root, togglePending)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun requestPin(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(
            ComponentName(context, YearDotsWidgetProvider::class.java),
            null,
            null
        )
    }

    private fun renderDotMatrix(
        context: Context,
        dayOfYear: Int,
        totalDays: Int,
        widthDp: Float,
        heightDp: Float
    ): Bitmap? = try {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 120f,
            minHeightDp = 48f
        )
        val pixels = spec.widthPx.toFloat() * spec.heightPx.toFloat()
        val areaScale = if (pixels > MAX_BITMAP_PIXELS) {
            sqrt(MAX_BITMAP_PIXELS / pixels)
        } else {
            1f
        }
        val w = max(2, (spec.widthPx * areaScale).toInt())
        val h = max(2, (spec.heightPx * areaScale).toInt())

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Auto-solve optimal rows (6..24) x cols to MAXIMIZE circular cellSize for live bounds
        var bestRows = 9
        var bestCols = ceil(totalDays.toDouble() / bestRows).toInt()
        var bestCell = 0f
        for (candidateRows in 6..24) {
            val candidateCols = ceil(totalDays.toDouble() / candidateRows).toInt()
            val candidateCell = min(w.toFloat() / candidateCols, h.toFloat() / candidateRows)
            if (candidateCell > bestCell) {
                bestCell = candidateCell
                bestRows = candidateRows
                bestCols = candidateCols
            }
        }

        // Chunkier 78% fill ratio (radius = 0.39 * cellSize), distributed flush edge-to-edge
        val rawDotR = (bestCell * 0.39f).coerceAtLeast(1.3f)
        val edgePad = rawDotR * 1.15f
        val stepX = if (bestCols > 1) (w.toFloat() - 2f * edgePad) / (bestCols - 1) else 0f
        val stepY = if (bestRows > 1) (h.toFloat() - 2f * edgePad) / (bestRows - 1) else 0f
        val maxNonOverlapR = min(
            if (bestCols > 1) stepX * 0.41f else rawDotR,
            if (bestRows > 1) stepY * 0.41f else rawDotR
        )
        val dotR = min(rawDotR, maxNonOverlapR).coerceAtLeast(1.1f)
        val todayR = dotR * 1.10f
        val haloR = min(dotR * 1.48f, edgePad)
        val todayIndex = (dayOfYear - 1).coerceIn(0, totalDays - 1)

        val elapsedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_ELAPSED
            style = Paint.Style.FILL
        }
        val upcomingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_UPCOMING
            style = Paint.Style.FILL
        }
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_HALO
            style = Paint.Style.FILL
        }
        val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_TODAY
            style = Paint.Style.FILL
        }

        for (i in 0 until totalDays) {
            val col = i % bestCols
            val row = i / bestCols
            val cx = edgePad + stepX * col
            val cy = edgePad + stepY * row

            when {
                i < todayIndex -> canvas.drawCircle(cx, cy, dotR, elapsedPaint)
                i == todayIndex -> {
                    canvas.drawCircle(cx, cy, haloR, haloPaint)
                    canvas.drawCircle(cx, cy, todayR, todayPaint)
                }
                else -> canvas.drawCircle(cx, cy, dotR, upcomingPaint)
            }
        }

        bitmap
    } catch (_: Throwable) {
        null
    }
}
