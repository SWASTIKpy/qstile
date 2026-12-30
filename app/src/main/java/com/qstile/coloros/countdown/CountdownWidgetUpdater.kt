package com.qstile.coloros.countdown

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.qstile.coloros.CountdownConfigActivity
import com.qstile.coloros.R
import com.qstile.coloros.widgets.WidgetSizeHelper

object CountdownWidgetUpdater {

    const val ACTION_FLIP_PAGE = "com.qstile.coloros.action.COUNTDOWN_FLIP_PAGE"

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, CountdownWidgetProvider::class.java)
        )
        if (ids.isNotEmpty()) {
            updateWidgets(appContext, manager, ids)
        }
    }

    fun updateWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        for (id in widgetIds) {
            CountdownPrefs.migrateDraftIfNeeded(context, id)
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
        val config = CountdownPrefs.getConfig(context, appWidgetId)
        val size = WidgetSizeHelper.getContainerSizeDp(
            context = context,
            manager = manager,
            appWidgetId = appWidgetId,
            defaultWidthDp = 152f,
            defaultHeightDp = 152f,
            optionsOverride = optionsOverride
        )
        val bitmap = CountdownBitmaps.render(
            context = context,
            config = config,
            widthDp = size.widthDp,
            heightDp = size.heightDp
        )

        val flipIntent = Intent(context, CountdownWidgetProvider::class.java).apply {
            action = ACTION_FLIP_PAGE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val flipPending = PendingIntent.getBroadcast(
            context,
            40_000 + appWidgetId,
            flipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val settingsIntent = Intent(context, CountdownConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val settingsPending = PendingIntent.getActivity(
            context,
            45_000 + appWidgetId,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val views = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
            setImageViewBitmap(R.id.widget_countdown_image, bitmap)
            setOnClickPendingIntent(R.id.btn_countdown_settings, settingsPending)
            setOnClickPendingIntent(R.id.btn_countdown_flip_top, flipPending)
            setOnClickPendingIntent(R.id.btn_countdown_flip_body, flipPending)
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    fun requestPin(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(
            ComponentName(context, CountdownWidgetProvider::class.java),
            null,
            null
        )
    }
}
