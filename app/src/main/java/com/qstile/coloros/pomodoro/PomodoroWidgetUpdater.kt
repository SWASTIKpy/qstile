package com.qstile.coloros.pomodoro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.qstile.coloros.PomodoroConfigActivity
import com.qstile.coloros.R
import com.qstile.coloros.widgets.WidgetSizeHelper
import kotlin.math.min

object PomodoroWidgetUpdater {

    const val ACTION_TOGGLE_PLAY_PAUSE = "com.qstile.coloros.action.POMO_PLAY_PAUSE"
    const val ACTION_RESET = "com.qstile.coloros.action.POMO_RESET"
    const val ACTION_CYCLE_PHASE = "com.qstile.coloros.action.POMO_CYCLE_PHASE"
    const val ACTION_TOGGLE_STYLE = "com.qstile.coloros.action.POMO_TOGGLE_STYLE"

    fun updateWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        for (id in widgetIds) {
            PomodoroPrefs.migrateDraftIfNeeded(context, id)
            updateWidget(
                context = context,
                manager = manager,
                appWidgetId = id,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
        }
    }

    fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        optionsOverride: Bundle? = null
    ) {
        val config = PomodoroPrefs.getConfig(context, appWidgetId)
        val size = WidgetSizeHelper.getContainerSizeDp(
            context = context,
            manager = manager,
            appWidgetId = appWidgetId,
            defaultWidthDp = 160f,
            defaultHeightDp = 160f,
            optionsOverride = optionsOverride
        )

        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedFraction = config.elapsedFraction(nowElapsed)
        val remainingMs = config.effectiveRemainingMs(nowElapsed)

        // Render full card chrome proportionally off minSide = min(w, h)
        val fullCardBitmap = PomodoroBitmaps.renderFullWidgetCard(
            context = context,
            config = config,
            elapsedFraction = elapsedFraction,
            widthDp = size.widthDp,
            heightDp = size.heightDp
        )

        val views = RemoteViews(context.packageName, R.layout.widget_pomodoro).apply {
            setImageViewBitmap(R.id.pomodoro_full_canvas, fullCardBitmap)

            if (config.style == PomodoroStyle.SAND_CLOCK) {
                setChronometer(R.id.pomodoro_chronometer, nowElapsed, "%s", false)
                setViewVisibility(R.id.pomodoro_chronometer, View.GONE)
                setViewVisibility(R.id.pomodoro_static_time, View.GONE)
            } else {
                // Scale hero digits dynamically off live minSide in exact PX
                val density = context.resources.displayMetrics.density
                val minSidePx = min(size.widthDp, size.heightDp) * density
                val heroPx = (minSidePx * 0.22f).coerceIn(34f * density, 76f * density)
                setTextViewTextSize(R.id.pomodoro_chronometer, TypedValue.COMPLEX_UNIT_PX, heroPx)
                setTextViewTextSize(R.id.pomodoro_static_time, TypedValue.COMPLEX_UNIT_PX, heroPx)

                if (config.isRunning) {
                    setViewVisibility(R.id.pomodoro_chronometer, View.VISIBLE)
                    setViewVisibility(R.id.pomodoro_static_time, View.GONE)
                    setChronometerCountDown(R.id.pomodoro_chronometer, true)
                    setChronometer(R.id.pomodoro_chronometer, nowElapsed + remainingMs, "%s", true)
                } else {
                    setChronometer(R.id.pomodoro_chronometer, nowElapsed, "%s", false)
                    setViewVisibility(R.id.pomodoro_chronometer, View.GONE)
                    setViewVisibility(R.id.pomodoro_static_time, View.VISIBLE)
                    setTextViewText(R.id.pomodoro_static_time, config.formatMmSs(remainingMs))
                }
            }

            setOnClickPendingIntent(
                R.id.btn_pomo_settings,
                buildConfigIntent(context, appWidgetId)
            )
            setOnClickPendingIntent(
                R.id.pomodoro_center_area,
                buildActionBroadcast(context, appWidgetId, ACTION_TOGGLE_STYLE, 80_000)
            )
            setOnClickPendingIntent(
                R.id.btn_pomo_reset,
                buildActionBroadcast(context, appWidgetId, ACTION_RESET, 81_000)
            )
            setOnClickPendingIntent(
                R.id.btn_pomo_play,
                buildActionBroadcast(context, appWidgetId, ACTION_TOGGLE_PLAY_PAUSE, 82_000)
            )
            setOnClickPendingIntent(
                R.id.btn_pomo_phase,
                buildActionBroadcast(context, appWidgetId, ACTION_CYCLE_PHASE, 83_000)
            )
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    fun requestPin(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(
            ComponentName(context, PomodoroWidgetProvider::class.java),
            null,
            null
        )
    }

    private fun buildActionBroadcast(
        context: Context,
        appWidgetId: Int,
        actionName: String,
        requestBase: Int
    ): PendingIntent {
        val intent = Intent(context, PomodoroWidgetProvider::class.java).apply {
            action = actionName
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestBase + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildConfigIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, PomodoroConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            86_000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
