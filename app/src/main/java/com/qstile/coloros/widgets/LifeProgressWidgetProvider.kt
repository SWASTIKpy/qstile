package com.qstile.coloros.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

class LifeProgressWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        LifeQuoteWidgetUpdater.updateLifeProgressWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        LifeQuoteWidgetUpdater.updateLifeProgressWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }
}
