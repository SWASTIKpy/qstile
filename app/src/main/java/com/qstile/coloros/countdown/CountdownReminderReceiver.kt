package com.qstile.coloros.countdown

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import java.time.ZoneId

/**
 * Inexact AlarmManager reminder receiver (zero SCHEDULE_EXACT_ALARM permission).
 * Fires a single gentle notification 1 day before and on the target date at 9:00 AM.
 */
class CountdownReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, 0)
        val isDayBefore = intent.getBooleanExtra(EXTRA_DAY_BEFORE, false)
        if (widgetId == 0) return

        val config = CountdownPrefs.getConfig(context, widgetId)
        if (!config.reminderEnabled) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val title = if (isDayBefore) "${config.name} is tomorrow" else "${config.name} is today"
        val body = config.formattedTargetDate()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_compass_blue)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_BASE_ID + widgetId * 2 + if (isDayBefore) 1 else 0, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "countdown_reminders"
        private const val EXTRA_WIDGET_ID = "extra_widget_id"
        private const val EXTRA_DAY_BEFORE = "extra_day_before"
        private const val NOTIF_BASE_ID = 41_000
        private const val REQ_DAY_OF_BASE = 51_000
        private const val REQ_DAY_BEFORE_BASE = 61_000

        fun scheduleReminder(context: Context, appWidgetId: Int) {
            if (appWidgetId == 0) return
            cancelReminder(context, appWidgetId)

            val config = CountdownPrefs.getConfig(context, appWidgetId)
            if (!config.reminderEnabled) return

            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val zone = ZoneId.systemDefault()
            val nowMs = System.currentTimeMillis()
            val target = config.effectiveTargetDate

            val dayBeforeMs = target.minusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
            if (dayBeforeMs > nowMs) {
                alarmManager.set(
                    AlarmManager.RTC,
                    dayBeforeMs,
                    buildPendingIntent(context, appWidgetId, dayBefore = true)
                )
            }

            val dayOfMs = target.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
            if (dayOfMs > nowMs) {
                alarmManager.set(
                    AlarmManager.RTC,
                    dayOfMs,
                    buildPendingIntent(context, appWidgetId, dayBefore = false)
                )
            }
        }

        fun cancelReminder(context: Context, appWidgetId: Int) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.cancel(buildPendingIntent(context, appWidgetId, dayBefore = true))
            alarmManager.cancel(buildPendingIntent(context, appWidgetId, dayBefore = false))
        }

        private fun buildPendingIntent(
            context: Context,
            appWidgetId: Int,
            dayBefore: Boolean
        ): PendingIntent {
            val intent = Intent(context, CountdownReminderReceiver::class.java).apply {
                putExtra(EXTRA_WIDGET_ID, appWidgetId)
                putExtra(EXTRA_DAY_BEFORE, dayBefore)
            }
            val req = (if (dayBefore) REQ_DAY_BEFORE_BASE else REQ_DAY_OF_BASE) + appWidgetId
            return PendingIntent.getBroadcast(
                context,
                req,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Countdown Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Optional reminders 1 day before and on a countdown target date"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
