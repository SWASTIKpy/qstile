package com.qstile.coloros.water

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.qstile.coloros.core.TileHaptics

class WaterWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WaterWidgetUpdater.ACTION_ADD_GLASS -> {
                TileHaptics.playActionTap(context)
                WaterPrefs.addGlass(context)
                WaterWidgetUpdater.refreshAll(context)
            }
            WaterWidgetUpdater.ACTION_RESET_OR_UNDO -> {
                TileHaptics.playToggleOff(context)
                WaterPrefs.handleResetOrUndo(context)
                WaterWidgetUpdater.refreshAll(context)
            }
            WaterWidgetUpdater.ACTION_TOGGLE_UNIT -> {
                TileHaptics.playToggleOff(context)
                WaterPrefs.toggleUnit(context)
                WaterWidgetUpdater.refreshAll(context)
            }
            Intent.ACTION_DATE_CHANGED -> {
                WaterWidgetUpdater.refreshAll(context)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WaterWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WaterWidgetUpdater.updateWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }
}
