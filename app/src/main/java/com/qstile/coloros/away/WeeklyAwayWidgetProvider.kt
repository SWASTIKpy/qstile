package com.qstile.coloros.away

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

class WeeklyAwayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        AwayTimeWidgetUpdater.updateWeeklyWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        AwayTimeWidgetUpdater.updateWeeklyWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }
}
