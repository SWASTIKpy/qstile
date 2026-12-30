package com.qstile.coloros.away

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.qstile.coloros.AwayTimeActivity
import com.qstile.coloros.R
import com.qstile.coloros.widgets.WidgetSizeHelper

object AwayTimeWidgetUpdater {

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val dailyIds = manager.getAppWidgetIds(
            ComponentName(appContext, DailyAwayWidgetProvider::class.java)
        )
        if (dailyIds.isNotEmpty()) {
            updateDailyWidgets(appContext, manager, dailyIds)
        }

        val weeklyIds = manager.getAppWidgetIds(
            ComponentName(appContext, WeeklyAwayWidgetProvider::class.java)
        )
        if (weeklyIds.isNotEmpty()) {
            updateWeeklyWidgets(appContext, manager, weeklyIds)
        }
    }

    fun updateDailyWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val summary = AwayTimeTracker.getSummary(context)
        val openIntent = buildOpenActivityIntent(context, requestCode = 501)
        val durationText = AwayTimeTracker.formatCompact(summary.todayMs)

        for (id in widgetIds) {
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 148f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            // Padding 32dp H; padding 32 + label/value ~44 + margin 10 = 86dp V
            val barBitmap = AwayTimeBitmaps.renderDailySegmentedBarBitmap(
                context = context,
                segments = summary.todaySegments,
                fallbackRatio = summary.todayRatio,
                needleProgressRatio = summary.needleProgressRatio,
                widthDp = (size.widthDp - 32f).coerceAtLeast(120f),
                heightDp = (size.heightDp - 86f).coerceAtLeast(48f)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_daily_away).apply {
                setImageViewBitmap(R.id.widget_daily_bar, barBitmap)
                setTextViewText(R.id.widget_daily_duration, durationText)
                setOnClickPendingIntent(R.id.widget_daily_root, openIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateWeeklyWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val summary = AwayTimeTracker.getSummary(context)
        val openIntent = buildOpenActivityIntent(context, requestCode = 502)
        val totalText = AwayTimeTracker.formatWeekly(summary.weeklyTotalMs)
        val rangeText = AwayTimeTracker.formatDateRange(
            summary.last7Days.first().date,
            summary.last7Days.last().date
        )
        val avgText = AwayTimeTracker.formatSpaced(summary.dailyAverageMs)

        for (id in widgetIds) {
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 308f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            // Padding 36dp H; header/total/range/pill/margins ~176dp V
            val graphBitmap = AwayTimeBitmaps.renderWeeklyGraphBitmap(
                context = context,
                days = summary.last7Days,
                widthDp = (size.widthDp - 36f).coerceAtLeast(140f),
                heightDp = (size.heightDp - 176f).coerceAtLeast(72f)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_weekly_away).apply {
                setTextViewText(R.id.widget_weekly_total, totalText)
                setTextViewText(R.id.widget_weekly_range, rangeText)
                setTextViewText(R.id.widget_weekly_avg, avgText)
                setImageViewBitmap(R.id.widget_weekly_graph, graphBitmap)
                setOnClickPendingIntent(R.id.widget_weekly_root, openIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun requestPinDailyWidget(context: Context): Boolean =
        requestPin(context, DailyAwayWidgetProvider::class.java)

    fun requestPinWeeklyWidget(context: Context): Boolean =
        requestPin(context, WeeklyAwayWidgetProvider::class.java)

    private fun requestPin(context: Context, providerClass: Class<*>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return manager.requestPinAppWidget(provider, null, null)
    }

    private fun buildOpenActivityIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, AwayTimeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
