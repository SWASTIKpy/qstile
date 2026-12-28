package com.qstile.coloros.away

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

class DailyAwayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        AwayTimeWidgetUpdater.updateDailyWidgets(context, appWidgetManager, appWidgetIds)
    }
}
