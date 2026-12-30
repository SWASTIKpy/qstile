package com.qstile.coloros.photo

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class SquirclePhotoWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val manager = AppWidgetManager.getInstance(context)

        when (intent.action) {
            PhotoWidgetUpdater.ACTION_NEXT_PHOTO -> {
                PhotoWidgetPrefs.stepPhoto(context, id, delta = 1)
                PhotoWidgetUpdater.updateWidget(context, manager, id, PhotoShape.SQUIRCLE)
            }
            PhotoWidgetUpdater.ACTION_PREV_PHOTO -> {
                PhotoWidgetPrefs.stepPhoto(context, id, delta = -1)
                PhotoWidgetUpdater.updateWidget(context, manager, id, PhotoShape.SQUIRCLE)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        PhotoWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds, PhotoShape.SQUIRCLE)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        PhotoWidgetUpdater.updateWidget(
            context = context,
            manager = appWidgetManager,
            appWidgetId = appWidgetId,
            shape = PhotoShape.SQUIRCLE,
            optionsOverride = newOptions
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            PhotoWidgetPrefs.clearWidget(context, id)
        }
    }
}
