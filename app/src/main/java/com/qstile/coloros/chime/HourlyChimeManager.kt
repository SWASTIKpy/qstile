package com.qstile.coloros.chime

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.tiles.HourlyChimeTileService
import com.qstile.coloros.ui.MainActivity
import java.util.Calendar
import java.util.Locale

data class HourlyChimeConfig(
    val enabled: Boolean,
    val soundUri: String,
    val soundTitle: String,
    val quietHoursEnabled: Boolean,
    val quietStartMinutes: Int,
    val quietEndMinutes: Int,
    val respectSilentVibrate: Boolean,
    val pulseOnVibrate: Boolean
)

enum class ChimePreviewOutcome {
    PLAYED_NORMAL,
    VIBRATE_PULSE_ONLY,
    SILENT_NOTIF_ONLY
}

/**
 * Zero-battery-drain Hourly Chime scheduler and native system-ringtone player.
 *
 * - Schedules only the single next top-of-the-hour wakeup via AlarmManager.setAndAllowWhileIdle()
 *   (no SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM, no foreground service, no polling).
 * - Uses Android's native RingtoneManager (no synthetic audio, no bundled MP3s).
 * - When Respect Vibrate & Silent is ON and phone is on Vibrate/Silent: zero sound, zero haptics,
 *   silent low-importance notification only (if POST_NOTIFICATIONS is granted).
 */
object HourlyChimeManager {

    const val ACTION_HOURLY_CHIME = "com.qstile.coloros.chime.ACTION_HOURLY_CHIME"

    private const val PREFS_NAME = "hourly_chime_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SOUND_URI = "soundUri"
    private const val KEY_SOUND_TITLE = "soundTitle"
    private const val KEY_QUIET_ENABLED = "quietHoursEnabled"
    private const val KEY_QUIET_START = "quietStartMinutes"
    private const val KEY_QUIET_END = "quietEndMinutes"
    private const val KEY_RESPECT_SILENT_VIBRATE = "respectSilentVibrate"
    private const val KEY_PULSE_ON_VIBRATE = "pulseOnVibrate"

    private const val DEFAULT_SOUND_TITLE = "Default notification"
    private const val SILENT_SOUND_TITLE = "Silent (none)"
    private const val DEFAULT_QUIET_START = 23 * 60 // 23:00
    private const val DEFAULT_QUIET_END = 7 * 60    // 07:00

    private const val ALARM_REQUEST_CODE = 4401
    private const val NOTIF_CHANNEL_ALERT_ID = "hourly_chime_alerts"
    private const val NOTIF_CHANNEL_SILENT_ID = "hourly_chime_channel"
    private const val NOTIF_ID = 4402
    private const val NOTIF_TAP_REQUEST_CODE = 4403

    fun defaultNotificationUriString(): String =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.toString() ?: ""

    fun getConfig(context: Context): HourlyChimeConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultUri = defaultNotificationUriString()
        val soundUri = if (prefs.contains(KEY_SOUND_URI)) {
            prefs.getString(KEY_SOUND_URI, "") ?: ""
        } else {
            defaultUri
        }
        val soundTitle = prefs.getString(KEY_SOUND_TITLE, null)
            ?.takeIf { it.isNotBlank() }
            ?: if (soundUri.isBlank()) SILENT_SOUND_TITLE else DEFAULT_SOUND_TITLE

        return HourlyChimeConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            soundUri = soundUri,
            soundTitle = soundTitle,
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_ENABLED, true),
            quietStartMinutes = prefs.getInt(KEY_QUIET_START, DEFAULT_QUIET_START).coerceIn(0, 1439),
            quietEndMinutes = prefs.getInt(KEY_QUIET_END, DEFAULT_QUIET_END).coerceIn(0, 1439),
            respectSilentVibrate = prefs.getBoolean(KEY_RESPECT_SILENT_VIBRATE, true),
            pulseOnVibrate = prefs.getBoolean(KEY_PULSE_ON_VIBRATE, false)
        )
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        if (enabled) {
            scheduleNext(context)
        } else {
            cancel(context)
        }
        requestTileRefresh(context)
        return getConfig(context)
    }

    fun setSound(context: Context, pickedUri: Uri?): HourlyChimeConfig {
        val uriString = pickedUri?.toString() ?: ""
        val title = resolveSoundTitle(context, pickedUri)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOUND_URI, uriString)
            .putString(KEY_SOUND_TITLE, title)
            .apply()
        return getConfig(context)
    }

    fun resolveSoundTitle(context: Context, uri: Uri?): String {
        if (uri == null || uri.toString().isBlank()) return SILENT_SOUND_TITLE
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (defaultUri != null && uri == defaultUri) return DEFAULT_SOUND_TITLE
        return try {
            RingtoneManager.getRingtone(context, uri)
                ?.getTitle(context)
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_SOUND_TITLE
        } catch (_: Throwable) {
            DEFAULT_SOUND_TITLE
        }
    }

    fun setQuietHoursEnabled(context: Context, enabled: Boolean): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_QUIET_ENABLED, enabled)
            .apply()
        return getConfig(context)
    }

    fun setQuietHoursRange(context: Context, startMinutes: Int, endMinutes: Int): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_QUIET_START, startMinutes.coerceIn(0, 1439))
            .putInt(KEY_QUIET_END, endMinutes.coerceIn(0, 1439))
            .apply()
        return getConfig(context)
    }

    fun setRespectSilentVibrate(context: Context, respect: Boolean): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RESPECT_SILENT_VIBRATE, respect)
            .apply()
        return getConfig(context)
    }

    fun setPulseOnVibrate(context: Context, pulse: Boolean): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PULSE_ON_VIBRATE, pulse)
            .apply()
        return getConfig(context)
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = ((totalMinutes % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    fun formatHourLabel(calendar: Calendar): String =
        String.format(Locale.US, "%02d:00", calendar.get(Calendar.HOUR_OF_DAY))

    fun nextTopOfHourCalendar(now: Calendar = Calendar.getInstance()): Calendar =
        (now.clone() as Calendar).apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    fun getNextHourLabel(now: Calendar = Calendar.getInstance()): String =
        formatHourLabel(nextTopOfHourCalendar(now))

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val triggerAtMillis = nextTopOfHourCalendar().timeInMillis
        val pendingIntent = alarmPendingIntent(appContext)
        alarmManager.cancel(pendingIntent)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            // Safe guard if an OEM policy blocks wakeup alarms
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(alarmPendingIntent(appContext))
    }

    fun requestTileRefresh(context: Context) {
        try {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, HourlyChimeTileService::class.java)
            )
        } catch (_: Throwable) {
            // Ignore if SystemUI has not bound the tile yet
        }
    }

    fun isInQuietHours(config: HourlyChimeConfig, now: Calendar = Calendar.getInstance()): Boolean {
        if (!config.quietHoursEnabled) return false
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = config.quietStartMinutes
        val end = config.quietEndMinutes
        return when {
            start == end -> false
            start < end -> currentMinutes in start until end
            else -> currentMinutes >= start || currentMinutes < end
        }
    }

    /**
     * Handles the top-of-the-hour wakeup. Always re-arms the next hour first so the chain
     * never breaks on quiet hours, silent mode, or Doze delays.
     */
    fun handleHourlyAlarm(context: Context) {
        val appContext = context.applicationContext
        val config = getConfig(appContext)
        if (!config.enabled) {
            requestTileRefresh(appContext)
            return
        }

        // Re-arm immediately before checks/playback.
        scheduleNext(appContext)
        requestTileRefresh(appContext)

        val now = Calendar.getInstance()
        if (isInQuietHours(config, now)) {
            return
        }

        executeChime(appContext, config, formatHourLabel(now))
    }

    /**
     * Previews the selected system ringtone & current Silent/Vibrate respect behavior immediately.
     */
    fun playPreview(context: Context): ChimePreviewOutcome {
        val appContext = context.applicationContext
        val config = getConfig(appContext)
        val now = Calendar.getInstance()
        val timeLabel = formatMinutes(now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE))
        return executeChime(appContext, config, timeLabel)
    }

    private fun executeChime(
        context: Context,
        config: HourlyChimeConfig,
        timeLabel: String
    ): ChimePreviewOutcome {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        if (config.respectSilentVibrate) {
            if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
                // Zero sound, zero haptics — silent status notification only if permitted.
                postStatusNotification(context, timeLabel, silent = true)
                return ChimePreviewOutcome.SILENT_NOTIF_ONLY
            }
            if (ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                if (config.pulseOnVibrate) {
                    playTwoBeatHaptic(context)
                    postStatusNotification(context, timeLabel, silent = true)
                    return ChimePreviewOutcome.VIBRATE_PULSE_ONLY
                }
                postStatusNotification(context, timeLabel, silent = true)
                return ChimePreviewOutcome.SILENT_NOTIF_ONLY
            }
        }

        playSystemRingtone(context, config.soundUri)
        playTwoBeatHaptic(context)
        postStatusNotification(context, timeLabel, silent = false)
        return ChimePreviewOutcome.PLAYED_NORMAL
    }

    private fun playSystemRingtone(context: Context, soundUri: String) {
        if (soundUri.isBlank()) return
        try {
            val uri = Uri.parse(soundUri)
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.audioAttributes = audioAttributes
            ringtone.play()
        } catch (_: Throwable) {
            // Safe guard if URI was deleted or restricted
        }
    }

    private fun playTwoBeatHaptic(context: Context) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return
        val effect = when {
            vibrator.hasAmplitudeControl() -> VibrationEffect.createWaveform(
                longArrayOf(0L, 18L, 85L, 24L),
                intArrayOf(0, 175, 0, 230),
                -1
            )
            else -> VibrationEffect.createWaveform(
                longArrayOf(0L, 18L, 85L, 24L),
                -1
            )
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect)
            }
        } catch (_: SecurityException) {
            // Safe guard if OEM blocks vibration
        }
    }

    private fun postStatusNotification(context: Context, timeLabel: String, silent: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        ensureNotificationChannels(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_SCREEN, MainActivity.SCREEN_QS_TILES)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_TAP_REQUEST_CODE,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.chime_notif_title, timeLabel)
        val channelId = if (silent) NOTIF_CHANNEL_SILENT_ID else NOTIF_CHANNEL_ALERT_ID
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_tile_chime)
            .setContentTitle(title)
            .setPriority(if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)

        if (silent) {
            builder
                .setSilent(true)
                .setSound(null)
                .setVibrate(null)
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, builder.build())
        } catch (_: SecurityException) {
            // Safe guard if permission is revoked mid-call
        }
    }

    private fun ensureNotificationChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(NOTIF_CHANNEL_ALERT_ID) == null) {
            val alertChannel = NotificationChannel(
                NOTIF_CHANNEL_ALERT_ID,
                context.getString(R.string.chime_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.chime_channel_desc)
                // Sound & haptics are played directly by HourlyChimeManager so picked ringtones never double-play
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(alertChannel)
        }
        if (manager.getNotificationChannel(NOTIF_CHANNEL_SILENT_ID) == null) {
            val silentChannel = NotificationChannel(
                NOTIF_CHANNEL_SILENT_ID,
                context.getString(R.string.chime_channel_silent_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.chime_channel_silent_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(silentChannel)
        }
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HourlyChimeReceiver::class.java).apply {
            action = ACTION_HOURLY_CHIME
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
}
