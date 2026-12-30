package com.qstile.coloros.countdown

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.qstile.coloros.core.TileHaptics

class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            CountdownWidgetUpdater.ACTION_FLIP_PAGE -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    TileHaptics.playToggleOff(context)
                    CountdownPrefs.flipPage(context, id)
                    CountdownWidgetUpdater.updateWidget(
                        context,
                        AppWidgetManager.getInstance(context),
                        id
                    )
                }
            }
            Intent.ACTION_DATE_CHANGED -> {
                CountdownWidgetUpdater.refreshAll(context)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        CountdownWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        CountdownWidgetUpdater.updateWidget(
            context = context,
            manager = appWidgetManager,
            appWidgetId = appWidgetId,
            optionsOverride = newOptions
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            CountdownPrefs.clearWidget(context, id)
        }
    }
}
