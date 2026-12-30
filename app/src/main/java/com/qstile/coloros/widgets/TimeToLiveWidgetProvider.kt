package com.qstile.coloros.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

class TimeToLiveWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        LifeQuoteWidgetUpdater.updateTimeToLiveWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        LifeQuoteWidgetUpdater.updateTimeToLiveWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }
}
