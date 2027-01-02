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
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.tiles.HourlyChimeTileService
import com.qstile.coloros.ui.MainActivity
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

data class HourlyChimeConfig(
    val enabled: Boolean,
    val sourceType: String,
    val soundUri: String,
    val customFilePath: String,
    val soundTitle: String,
    val quietHoursEnabled: Boolean,
    val quietStartMinutes: Int,
    val quietEndMinutes: Int,
    val respectSilentVibrate: Boolean,
    val pulseOnVibrate: Boolean,
    val useAlarmClock: Boolean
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
    const val EXTRA_TARGET_HOUR_MS = "com.qstile.coloros.chime.EXTRA_TARGET_HOUR_MS"
    const val SOURCE_SYSTEM = "system"
    const val SOURCE_FILE = "file"

    private const val PREFS_NAME = "hourly_chime_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SOURCE_TYPE = "sourceType"
    private const val KEY_SOUND_URI = "soundUri"
    private const val KEY_CUSTOM_FILE_PATH = "customFilePath"
    private const val KEY_SOUND_TITLE = "soundTitle"
    private const val KEY_QUIET_ENABLED = "quietHoursEnabled"
    private const val KEY_QUIET_START = "quietStartMinutes"
    private const val KEY_QUIET_END = "quietEndMinutes"
    private const val KEY_RESPECT_SILENT_VIBRATE = "respectSilentVibrate"
    private const val KEY_PULSE_ON_VIBRATE = "pulseOnVibrate"
    private const val KEY_USE_ALARM_CLOCK = "useAlarmClock"
    private const val KEY_SCHEDULED_FOR_MS = "scheduledForMs"
    private const val KEY_SCHEDULED_EXACT = "scheduledExact"
    private const val KEY_SCHEDULED_ALARM_CLOCK = "scheduledAlarmClock"
    private const val KEY_LAST_CHIMED_HOUR_MS = "lastChimedHourMs"

    private const val CUSTOM_AUDIO_DIR = "chime_audio"
    private const val CUSTOM_AUDIO_FILENAME = "custom_chime_audio"
    private const val MAX_AUDIO_FILE_BYTES = 30L * 1024L * 1024L // 30 MB safety limit
    private const val MAX_PLAYBACK_MS = 15_000L // Cut off accidental long tracks after 15s

    private const val MAX_LATE_GRACE_MS = 10L * 60L * 1000L // Skip stale chimes delayed > 10 min by Doze

    private const val DEFAULT_SOUND_TITLE = "Default notification"
    private const val CUSTOM_SOUND_FALLBACK_TITLE = "Custom audio"
    private const val SILENT_SOUND_TITLE = "Silent (none)"
    private const val DEFAULT_QUIET_START = 23 * 60 // 23:00
    private const val DEFAULT_QUIET_END = 7 * 60    // 07:00

    private const val ALARM_REQUEST_CODE = 4401
    private const val NOTIF_CHANNEL_ALERT_ID = "hourly_chime_alerts"
    private const val NOTIF_CHANNEL_SILENT_ID = "hourly_chime_channel"
    private const val NOTIF_ID = 4402
    private const val NOTIF_TAP_REQUEST_CODE = 4403

    private val playerLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePlayer: MediaPlayer? = null
    private var cutoffRunnable: Runnable? = null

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
        val customFilePath = prefs.getString(KEY_CUSTOM_FILE_PATH, "") ?: ""
        val rawSourceType = prefs.getString(KEY_SOURCE_TYPE, SOURCE_SYSTEM) ?: SOURCE_SYSTEM
        val sourceType = if (rawSourceType == SOURCE_FILE && customFilePath.isNotBlank() && File(customFilePath).isFile) {
            SOURCE_FILE
        } else {
            SOURCE_SYSTEM
        }
        val soundTitle = prefs.getString(KEY_SOUND_TITLE, null)
            ?.takeIf { it.isNotBlank() }
            ?: when {
                sourceType == SOURCE_FILE -> CUSTOM_SOUND_FALLBACK_TITLE
                soundUri.isBlank() -> SILENT_SOUND_TITLE
                else -> DEFAULT_SOUND_TITLE
            }

        return HourlyChimeConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            sourceType = sourceType,
            soundUri = soundUri,
            customFilePath = customFilePath,
            soundTitle = soundTitle,
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_ENABLED, true),
            quietStartMinutes = prefs.getInt(KEY_QUIET_START, DEFAULT_QUIET_START).coerceIn(0, 1439),
            quietEndMinutes = prefs.getInt(KEY_QUIET_END, DEFAULT_QUIET_END).coerceIn(0, 1439),
            respectSilentVibrate = prefs.getBoolean(KEY_RESPECT_SILENT_VIBRATE, true),
            pulseOnVibrate = prefs.getBoolean(KEY_PULSE_ON_VIBRATE, false),
            useAlarmClock = prefs.getBoolean(KEY_USE_ALARM_CLOCK, false)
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
        clearCustomAudioFiles(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOURCE_TYPE, SOURCE_SYSTEM)
            .putString(KEY_SOUND_URI, uriString)
            .putString(KEY_CUSTOM_FILE_PATH, "")
            .putString(KEY_SOUND_TITLE, title)
            .apply()
        return getConfig(context)
    }

    /**
     * Copies a user-selected audio file into internal storage (zero storage permissions needed).
     * Call on Dispatchers.IO. Deletes any previous custom file first so disk space never grows.
     */
    fun importCustomAudio(context: Context, uri: Uri): Result<HourlyChimeConfig> {
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, CUSTOM_AUDIO_DIR)
        if (!dir.exists() && !dir.mkdirs()) {
            return Result.failure(IllegalStateException("Unable to create audio directory"))
        }

        val displayName = resolveDisplayName(appContext, uri)
        val tempFile = File(dir, "$CUSTOM_AUDIO_FILENAME.tmp")
        val destFile = File(dir, CUSTOM_AUDIO_FILENAME)

        return try {
            if (tempFile.exists()) tempFile.delete()
            var totalBytes = 0L
            val input = appContext.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Could not open selected audio file"))
            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_AUDIO_FILE_BYTES) {
                            throw IllegalArgumentException("Audio file is too large (max 30 MB)")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            if (totalBytes <= 0L) {
                tempFile.delete()
                return Result.failure(IllegalStateException("Selected audio file is empty"))
            }

            // Replace old custom files strictly after the new copy succeeds.
            dir.listFiles()?.forEach { existing ->
                if (existing.absolutePath != tempFile.absolutePath) {
                    existing.delete()
                }
            }
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SOURCE_TYPE, SOURCE_FILE)
                .putString(KEY_CUSTOM_FILE_PATH, destFile.absolutePath)
                .putString(KEY_SOUND_TITLE, displayName)
                .apply()

            Result.success(getConfig(appContext))
        } catch (t: Throwable) {
            if (tempFile.exists()) tempFile.delete()
            Result.failure(t)
        }
    }

    private fun clearCustomAudioFiles(context: Context) {
        try {
            val dir = File(context.applicationContext.filesDir, CUSTOM_AUDIO_DIR)
            dir.listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {
            // Safe cleanup
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrEmpty()) return name
                    }
                }
            }
        } catch (_: Throwable) {
            // Fall through to path segment fallback
        }
        return uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: CUSTOM_SOUND_FALLBACK_TITLE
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

    fun setUseAlarmClock(context: Context, enabled: Boolean): HourlyChimeConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_ALARM_CLOCK, enabled)
            .apply()
        if (isEnabled(context)) {
            scheduleNext(context)
        }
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

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

    /**
     * Re-arms the next top-of-the-hour alarm only if missing, expired, or scheduling mode
     * changed — so opening the Quick Settings shade never cancels a valid pending alarm.
     */
    fun ensureScheduled(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scheduledForMs = prefs.getLong(KEY_SCHEDULED_FOR_MS, 0L)
        val scheduledExact = prefs.getBoolean(KEY_SCHEDULED_EXACT, false)
        val scheduledAlarmClock = prefs.getBoolean(KEY_SCHEDULED_ALARM_CLOCK, false)
        val wantAlarmClock = prefs.getBoolean(KEY_USE_ALARM_CLOCK, false)
        val isExactNow = canScheduleExactAlarms(appContext)
        val nowMs = System.currentTimeMillis()
        val hasExisting = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            Intent(appContext, HourlyChimeReceiver::class.java).apply {
                action = ACTION_HOURLY_CHIME
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) != null
        if (
            !hasExisting ||
            scheduledForMs <= nowMs - MAX_LATE_GRACE_MS ||
            scheduledExact != isExactNow ||
            scheduledAlarmClock != wantAlarmClock
        ) {
            scheduleNext(appContext)
        }
    }

    fun scheduleNext(context: Context, baseMillis: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wantAlarmClock = prefs.getBoolean(KEY_USE_ALARM_CLOCK, false)
        val baseCal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        val targetCal = nextTopOfHourCalendar(baseCal)
        val triggerAtMillis = targetCal.timeInMillis
        val pendingIntent = alarmPendingIntent(appContext, triggerAtMillis)
        alarmManager.cancel(pendingIntent)

        var usedExact = false
        var usedAlarmClock = false
        val canExact = canScheduleExactAlarms(appContext)
        try {
            if (canExact && wantAlarmClock) {
                val showIntent = PendingIntent.getActivity(
                    appContext,
                    NOTIF_TAP_REQUEST_CODE,
                    Intent(appContext, MainActivity::class.java).apply {
                        putExtra(MainActivity.EXTRA_OPEN_SCREEN, MainActivity.SCREEN_QS_TILES)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                    pendingIntent
                )
                usedExact = true
                usedAlarmClock = true
            } else if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                usedExact = true
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (_: SecurityException) {
                return
            }
        }

        prefs.edit()
            .putLong(KEY_SCHEDULED_FOR_MS, triggerAtMillis)
            .putBoolean(KEY_SCHEDULED_EXACT, usedExact)
            .putBoolean(KEY_SCHEDULED_ALARM_CLOCK, usedAlarmClock)
            .apply()
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(alarmPendingIntent(appContext, 0L))
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SCHEDULED_FOR_MS, 0L)
            .putBoolean(KEY_SCHEDULED_EXACT, false)
            .putBoolean(KEY_SCHEDULED_ALARM_CLOCK, false)
            .apply()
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
     * Handles the top-of-the-hour wakeup. Always re-arms the next hour strictly after
     * maxOf(now, targetHourMs) so early firings never re-arm the same hour twice, and skips
     * stale chimes delayed past MAX_LATE_GRACE_MS by Doze (preventing e.g. a "10:00" chime at 10:58).
     */
    fun handleHourlyAlarm(context: Context, intent: Intent? = null) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val config = getConfig(appContext)
        if (!config.enabled) {
            requestTileRefresh(appContext)
            return
        }

        val nowMs = System.currentTimeMillis()
        val rawTargetMs = intent?.getLongExtra(EXTRA_TARGET_HOUR_MS, 0L) ?: 0L
        val targetMs = if (rawTargetMs > 0L) {
            rawTargetMs
        } else {
            Calendar.getInstance().apply {
                timeInMillis = nowMs
                if (get(Calendar.MINUTE) >= 30) add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // Re-arm immediately after whichever is later (now or target hour) so early wakeups jump to the next hour.
        scheduleNext(appContext, maxOf(nowMs, targetMs))
        requestTileRefresh(appContext)

        // Skip stale alarms that Doze held for > 10 minutes instead of chiming a wrong past hour.
        if (nowMs - targetMs > MAX_LATE_GRACE_MS) {
            return
        }

        // Never chime the same target hour twice.
        if (prefs.getLong(KEY_LAST_CHIMED_HOUR_MS, -1L) == targetMs) {
            return
        }

        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMs }
        if (isInQuietHours(config, targetCal)) {
            return
        }

        prefs.edit().putLong(KEY_LAST_CHIMED_HOUR_MS, targetMs).apply()
        executeChime(appContext, config, formatHourLabel(targetCal))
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

        playChimeAudio(context, config)
        playTwoBeatHaptic(context)
        postStatusNotification(context, timeLabel, silent = false)
        return ChimePreviewOutcome.PLAYED_NORMAL
    }

    /**
     * Multi-codec MediaPlayer playback supporting local custom audio files (.mp3, .opus, .m4a,
     * .ogg, .wav) and system content:// ringtone URIs. Always stops/releases any active player
     * first and enforces a 15-second max fade/cutoff so accidental songs never run endlessly.
     */
    private fun playChimeAudio(context: Context, config: HourlyChimeConfig) {
        val appContext = context.applicationContext
        val customFile = config.customFilePath
            .takeIf { config.sourceType == SOURCE_FILE && it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.isFile && it.length() > 0L }
        val systemUri = config.soundUri
            .takeIf { it.isNotBlank() }
            ?.let { Uri.parse(it) }

        if (customFile == null && systemUri == null) return

        stopAndReleaseActivePlayer()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attrs)
            var dataSourceSet = false
            if (customFile != null) {
                try {
                    player.setDataSource(customFile.absolutePath)
                    dataSourceSet = true
                } catch (_: Throwable) {
                    player.reset()
                    player.setAudioAttributes(attrs)
                }
            }
            if (!dataSourceSet) {
                val fallbackUri = systemUri ?: run {
                    player.release()
                    return
                }
                player.setDataSource(appContext, fallbackUri)
            }

            player.setOnCompletionListener { mp ->
                releaseIfCurrent(mp)
            }
            player.setOnErrorListener { mp, _, _ ->
                releaseIfCurrent(mp)
                true
            }
            player.setOnPreparedListener { mp ->
                val isCurrent = synchronized(playerLock) { activePlayer === mp }
                if (!isCurrent) {
                    try {
                        mp.release()
                    } catch (_: Throwable) {
                    }
                    return@setOnPreparedListener
                }
                try {
                    mp.start()
                    scheduleCutoff(mp)
                } catch (_: Throwable) {
                    releaseIfCurrent(mp)
                }
            }

            synchronized(playerLock) {
                activePlayer = player
            }
            player.prepareAsync()
        } catch (_: Throwable) {
            releaseIfCurrent(player)
        }
    }

    private fun scheduleCutoff(player: MediaPlayer) {
        val fadeSteps = Runnable {
            val isCurrent = synchronized(playerLock) { activePlayer === player }
            if (!isCurrent) return@Runnable
            try {
                player.setVolume(0.45f, 0.45f)
            } catch (_: Throwable) {
                releaseIfCurrent(player)
                return@Runnable
            }
            mainHandler.postDelayed({
                if (synchronized(playerLock) { activePlayer === player }) {
                    try {
                        player.setVolume(0.15f, 0.15f)
                    } catch (_: Throwable) {
                    }
                }
            }, 100L)
            mainHandler.postDelayed({
                releaseIfCurrent(player)
            }, 220L)
        }
        synchronized(playerLock) {
            cutoffRunnable?.let { mainHandler.removeCallbacks(it) }
            cutoffRunnable = fadeSteps
        }
        mainHandler.postDelayed(fadeSteps, MAX_PLAYBACK_MS)
    }

    private fun stopAndReleaseActivePlayer() {
        val toRelease: MediaPlayer?
        val toCancel: Runnable?
        synchronized(playerLock) {
            toCancel = cutoffRunnable
            cutoffRunnable = null
            toRelease = activePlayer
            activePlayer = null
        }
        toCancel?.let { mainHandler.removeCallbacks(it) }
        if (toRelease != null) {
            try {
                if (toRelease.isPlaying) {
                    toRelease.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                toRelease.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun releaseIfCurrent(player: MediaPlayer) {
        val shouldRelease: Boolean
        val toCancel: Runnable?
        synchronized(playerLock) {
            if (activePlayer === player) {
                activePlayer = null
                toCancel = cutoffRunnable
                cutoffRunnable = null
                shouldRelease = true
            } else {
                toCancel = null
                shouldRelease = false
            }
        }
        toCancel?.let { mainHandler.removeCallbacks(it) }
        if (shouldRelease) {
            try {
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                player.release()
            } catch (_: Throwable) {
            }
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

    private fun alarmPendingIntent(context: Context, targetHourMillis: Long): PendingIntent {
        val intent = Intent(context, HourlyChimeReceiver::class.java).apply {
            action = ACTION_HOURLY_CHIME
            if (targetHourMillis > 0L) {
                putExtra(EXTRA_TARGET_HOUR_MS, targetHourMillis)
            }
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
