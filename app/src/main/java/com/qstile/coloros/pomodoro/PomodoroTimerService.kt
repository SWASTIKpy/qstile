package com.qstile.coloros.pomodoro

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R

/**
 * On-demand foreground service running strictly while a Pomodoro timer is actively ticking.
 * Calls stopSelf() immediately on pause, reset, or completion — 0% idle battery drain.
 */
class PomodoroTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private val sandClockTickRunnable = object : Runnable {
        override fun run() {
            val id = activeWidgetId
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val config = PomodoroPrefs.getConfig(this@PomodoroTimerService, id)
            if (!config.isRunning) {
                stopCleanly()
                return
            }
            if (config.effectiveRemainingMs() <= 0L) {
                handlePhaseCompleted(id)
                return
            }
            if (config.style == PomodoroStyle.SAND_CLOCK) {
                PomodoroWidgetUpdater.updateWidget(
                    this@PomodoroTimerService,
                    AppWidgetManager.getInstance(this@PomodoroTimerService),
                    id
                )
            }
            handler.postDelayed(this, SAND_TICK_INTERVAL_MS)
        }
    }

    private val completionRunnable = Runnable {
        val id = activeWidgetId
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            handlePhaseCompleted(id)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            activeWidgetId
        )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            stopCleanly()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_START -> {
                activeWidgetId = id
                val config = PomodoroPrefs.getConfig(this, id)
                val remaining = if (config.isRunning) {
                    config.effectiveRemainingMs()
                } else {
                    config.remainingMs.takeIf { it > 1_000L } ?: config.phaseDurationMs
                }
                PomodoroPrefs.setRunning(this, id, running = true, remainingMs = remaining)
                startOrUpdateForeground(id, remaining)
                scheduleTicks(id, remaining)
                PomodoroWidgetUpdater.updateWidget(this, AppWidgetManager.getInstance(this), id)
            }

            ACTION_PAUSE -> {
                val config = PomodoroPrefs.getConfig(this, id)
                val remaining = config.effectiveRemainingMs()
                PomodoroPrefs.setRunning(this, id, running = false, remainingMs = remaining)
                PomodoroWidgetUpdater.updateWidget(this, AppWidgetManager.getInstance(this), id)
                stopCleanly()
            }

            ACTION_STOP -> {
                stopCleanly()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun scheduleTicks(widgetId: Int, remainingMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(completionRunnable, remainingMs.coerceAtLeast(200L))
        val config = PomodoroPrefs.getConfig(this, widgetId)
        if (config.style == PomodoroStyle.SAND_CLOCK && remainingMs > SAND_TICK_INTERVAL_MS) {
            handler.postDelayed(sandClockTickRunnable, SAND_TICK_INTERVAL_MS)
        }
    }

    private fun handlePhaseCompleted(widgetId: Int) {
        handler.removeCallbacksAndMessages(null)
        val previous = PomodoroPrefs.getConfig(this, widgetId)
        val nextPhase = PomodoroPrefs.advanceAfterCompletion(this, widgetId)

        if (previous.completionAlerts) {
            playThreePulseHaptic(this)
            postCompletionNotification(this, previous, nextPhase)
        }

        val updated = PomodoroPrefs.getConfig(this, widgetId)
        if (updated.autoStartNext) {
            PomodoroPrefs.setRunning(this, widgetId, running = true, remainingMs = updated.phaseDurationMs)
            startOrUpdateForeground(widgetId, updated.phaseDurationMs)
            scheduleTicks(widgetId, updated.phaseDurationMs)
            PomodoroWidgetUpdater.updateWidget(this, AppWidgetManager.getInstance(this), widgetId)
        } else {
            PomodoroWidgetUpdater.updateWidget(this, AppWidgetManager.getInstance(this), widgetId)
            stopCleanly()
        }
    }

    private fun startOrUpdateForeground(widgetId: Int, remainingMs: Long) {
        ensureChannels(this)
        val config = PomodoroPrefs.getConfig(this, widgetId)
        val whenMs = System.currentTimeMillis() + remainingMs

        val pauseIntent = Intent(this, PomodoroWidgetProvider::class.java).apply {
            action = PomodoroWidgetUpdater.ACTION_TOGGLE_PLAY_PAUSE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        val pausePending = PendingIntent.getBroadcast(
            this,
            84_000 + widgetId,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetIntent = Intent(this, PomodoroWidgetProvider::class.java).apply {
            action = PomodoroWidgetUpdater.ACTION_RESET
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        val resetPending = PendingIntent.getBroadcast(
            this,
            85_000 + widgetId,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_RUNNING_ID)
            .setSmallIcon(R.drawable.ic_phase_switch)
            .setContentTitle("${config.activeHeading} · Focus Timer")
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(whenMs)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(R.drawable.ic_pause_white, "Pause", pausePending)
            .addAction(R.drawable.ic_undo_reset, "Reset", resetPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_RUNNING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_RUNNING_ID, notification)
        }
    }

    private fun stopCleanly() {
        handler.removeCallbacksAndMessages(null)
        activeWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START = "com.qstile.coloros.action.POMO_SERVICE_START"
        const val ACTION_PAUSE = "com.qstile.coloros.action.POMO_SERVICE_PAUSE"
        const val ACTION_STOP = "com.qstile.coloros.action.POMO_SERVICE_STOP"

        private const val SAND_TICK_INTERVAL_MS = 15_000L
        private const val LEGACY_CHANNEL_RUNNING_ID = "pomodoro_running"
        private const val CHANNEL_RUNNING_ID = "pomodoro_running_v2"
        private const val CHANNEL_COMPLETE_ID = "pomodoro_complete"
        private const val NOTIF_RUNNING_ID = 92_001
        private const val NOTIF_COMPLETE_ID = 92_002

        fun start(context: Context, appWidgetId: Int) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_START
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context, appWidgetId: Int) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            context.startService(intent)
        }

        fun stopIfRunning(context: Context) {
            context.stopService(Intent(context, PomodoroTimerService::class.java))
        }

        private fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.deleteNotificationChannel(LEGACY_CHANNEL_RUNNING_ID)
            if (manager.getNotificationChannel(CHANNEL_RUNNING_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_RUNNING_ID,
                        "Focus Timer Active",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Shown only while a Pomodoro timer is ticking"
                        setSound(null, null)
                        enableVibration(false)
                        setShowBadge(false)
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_COMPLETE_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_COMPLETE_ID,
                        "Focus Timer Complete",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Alerts when a Focus or Break session finishes"
                        enableVibration(true)
                        setSound(
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                            null
                        )
                    }
                )
            }
        }

        private fun postCompletionNotification(
            context: Context,
            finished: PomodoroConfig,
            nextPhase: PomodoroPhase
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            ensureChannels(context)
            val title = "${finished.activeHeading} finished"
            val nextLabel = when (nextPhase) {
                PomodoroPhase.FOCUS -> finished.focusHeading
                PomodoroPhase.SHORT_BREAK -> "Short ${finished.breakHeading}"
                PomodoroPhase.LONG_BREAK -> "Long ${finished.breakHeading}"
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
                .setSmallIcon(R.drawable.ic_phase_switch)
                .setContentTitle(title)
                .setContentText("Up next: $nextLabel")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIF_COMPLETE_ID, notif) }
        }

        @Suppress("DEPRECATION")
        private fun playThreePulseHaptic(context: Context) {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            } ?: return
            if (!vibrator.hasVibrator()) return

            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 45L, 70L, 45L, 70L, 65L),
                    intArrayOf(0, 210, 0, 220, 0, 255),
                    -1
                )
            } else {
                VibrationEffect.createWaveform(longArrayOf(0L, 45L, 70L, 45L, 70L, 65L), -1)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    vibrator.vibrate(effect)
                }
            } catch (_: SecurityException) {
                // Safe OEM guard
            }
        }
    }
}
