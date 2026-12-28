package com.qstile.coloros.away

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

class WeeklyAwayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        AwayTimeWidgetUpdater.updateWeeklyWidgets(context, appWidgetManager, appWidgetIds)
    }
}
