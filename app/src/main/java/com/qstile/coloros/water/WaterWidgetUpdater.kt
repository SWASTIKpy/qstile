package com.qstile.coloros.water

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.qstile.coloros.R
import com.qstile.coloros.WaterConfigActivity
import com.qstile.coloros.widgets.WidgetSizeHelper

object WaterWidgetUpdater {

    const val ACTION_ADD_GLASS = "com.qstile.coloros.action.WATER_ADD_GLASS"
    const val ACTION_RESET_OR_UNDO = "com.qstile.coloros.action.WATER_RESET_OR_UNDO"
    const val ACTION_TOGGLE_UNIT = "com.qstile.coloros.action.WATER_TOGGLE_UNIT"

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, WaterWidgetProvider::class.java)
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
        val snapshot = WaterPrefs.getSnapshot(context)

        for (id in widgetIds) {
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 152f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            val ringDp = (size.heightDp - 84f).coerceIn(52f, 74f)
            val ringBitmap = WaterBitmaps.renderProgressRing(
                context = context,
                progress = snapshot.progress,
                percentText = "${snapshot.percentInt}%",
                sizeDp = ringDp
            )

            val views = RemoteViews(context.packageName, R.layout.widget_water).apply {
                setImageViewBitmap(R.id.widget_water_ring, ringBitmap)
                setTextViewText(R.id.widget_water_value, snapshot.todayHeadline())
                setTextViewText(R.id.widget_water_unit_label, snapshot.todayUnitCaption())
                setTextViewText(R.id.widget_water_remaining, snapshot.remainingSubtitle())
                setTextViewText(R.id.btn_water_unit, snapshot.unit.shortLabel)

                setOnClickPendingIntent(
                    R.id.btn_water_add,
                    buildActionBroadcast(context, ACTION_ADD_GLASS, 70_000 + id)
                )
                setOnClickPendingIntent(
                    R.id.btn_water_reset,
                    buildActionBroadcast(context, ACTION_RESET_OR_UNDO, 71_000 + id)
                )
                setOnClickPendingIntent(
                    R.id.btn_water_unit,
                    buildActionBroadcast(context, ACTION_TOGGLE_UNIT, 72_000 + id)
                )
                setOnClickPendingIntent(
                    R.id.btn_water_settings,
                    buildConfigIntent(context, id)
                )
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun requestPin(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(
            ComponentName(context, WaterWidgetProvider::class.java),
            null,
            null
        )
    }

    private fun buildActionBroadcast(context: Context, actionName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WaterWidgetProvider::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildConfigIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WaterConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context,
            73_000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
