package com.qstile.coloros.chime

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles the single next-hour chime alarm, device reboot, and system clock/timezone shifts.
 */
class HourlyChimeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            HourlyChimeManager.ACTION_HOURLY_CHIME -> {
                HourlyChimeManager.handleHourlyAlarm(context, intent)
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                if (HourlyChimeManager.isEnabled(context)) {
                    HourlyChimeManager.scheduleNext(context)
                }
                HourlyChimeManager.requestTileRefresh(context)
            }
        }
    }
}
