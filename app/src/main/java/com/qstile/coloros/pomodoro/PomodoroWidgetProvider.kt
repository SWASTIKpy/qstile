package com.qstile.coloros.pomodoro

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.qstile.coloros.core.TileHaptics

class PomodoroWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val manager = AppWidgetManager.getInstance(context)

        when (intent.action) {
            PomodoroWidgetUpdater.ACTION_TOGGLE_PLAY_PAUSE -> {
                TileHaptics.playActionTap(context)
                val config = PomodoroPrefs.getConfig(context, id)
                if (config.isRunning) {
                    PomodoroTimerService.pause(context, id)
                } else {
                    PomodoroTimerService.start(context, id)
                }
            }

            PomodoroWidgetUpdater.ACTION_RESET -> {
                TileHaptics.playToggleOff(context)
                PomodoroPrefs.resetPhase(context, id)
                PomodoroTimerService.stopIfRunning(context)
                PomodoroWidgetUpdater.updateWidget(context, manager, id)
            }

            PomodoroWidgetUpdater.ACTION_CYCLE_PHASE -> {
                TileHaptics.playActionTap(context)
                val config = PomodoroPrefs.getConfig(context, id)
                PomodoroPrefs.setPhase(context, id, config.phase.nextCycle())
                PomodoroTimerService.stopIfRunning(context)
                PomodoroWidgetUpdater.updateWidget(context, manager, id)
            }

            PomodoroWidgetUpdater.ACTION_TOGGLE_STYLE -> {
                val config = PomodoroPrefs.getConfig(context, id)
                if (config.tapCenterSwitchesView) {
                    TileHaptics.playToggleOff(context)
                    PomodoroPrefs.toggleStyle(context, id)
                    PomodoroWidgetUpdater.updateWidget(context, manager, id)
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        PomodoroWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        PomodoroWidgetUpdater.updateWidget(
            context = context,
            manager = appWidgetManager,
            appWidgetId = appWidgetId,
            optionsOverride = newOptions
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            PomodoroPrefs.clearWidget(context, id)
        }
        PomodoroTimerService.stopIfRunning(context)
    }
}
