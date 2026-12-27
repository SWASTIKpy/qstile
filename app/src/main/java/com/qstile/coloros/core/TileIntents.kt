package com.qstile.coloros.core

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService
import android.widget.Toast
import com.qstile.coloros.R

object TileIntents {
    private const val ACTION_REDUCE_BRIGHT_COLORS_SETTINGS =
        "android.settings.REDUCE_BRIGHT_COLORS_SETTINGS"

    // ColorOS / OxygenOS / Realme UI native Sound Effects actions (note ColorOS literal typo "OREALTY")
    private const val ACTION_OPLUS_DOLBY_MAIN = "oplus.intent.action.settings.DOLBY_MAIN"
    private const val ACTION_OPLUS_OREALTY_MAIN = "oplus.intent.action.settings.OREALTY_MAIN"
    private const val ACTION_OPLUS_SOUND_EFFECTS_MAIN =
        "oplus.intent.action.settings.SOUND_EFFECTS_MAIN"

    private const val PKG_DOLBY_DAX = "com.dolby.daxappUI"
    private const val PKG_OPLUS_DOLBY = "com.oplus.dolby"
    private const val PKG_MUSIC_FX = "com.android.musicfx"

    fun extraDimIntent(): Intent = Intent(ACTION_REDUCE_BRIGHT_COLORS_SETTINGS)

    fun accessibilityFallbackIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun soundSettingsIntent(): Intent = Intent(Settings.ACTION_SOUND_SETTINGS)

    fun displaySettingsIntent(): Intent = Intent(Settings.ACTION_DISPLAY_SETTINGS)

    fun dndPolicySettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    /**
     * Builds an ordered list of Sound EQ / Sound Effects targets without touching MusicFX:
     * 1. Dolby Atmos (native ColorOS Dolby activity or standalone Dolby app, if launchable).
     * 2. OReality / ColorOS native Sound Effects settings (uses normal-level LAUNCH_FOR_EXPORT).
     * 3. ColorOS SOUND_EFFECTS_MAIN (if launchable without signature permission).
     * 4. Native Android/ColorOS Sound & Vibration settings menu.
     */
    fun soundEqCandidates(context: Context): List<Intent> {
        val pm = context.packageManager
        val list = mutableListOf<Intent>()

        list.add(Intent(ACTION_OPLUS_DOLBY_MAIN))
        pm.getLaunchIntentForPackage(PKG_OPLUS_DOLBY)?.let { list.add(it) }
        pm.getLaunchIntentForPackage(PKG_DOLBY_DAX)?.let { list.add(it) }
        list.add(Intent(ACTION_OPLUS_OREALTY_MAIN))
        list.add(Intent(ACTION_OPLUS_SOUND_EFFECTS_MAIN))
        list.add(soundSettingsIntent())

        return list
    }

    /**
     * Checks both that an Activity resolves AND that our app holds any permission protecting it
     * (ColorOS marks some Settings activities exported=true but protected by signature permissions).
     * Also explicitly skips com.android.musicfx.
     */
    private fun isLaunchable(context: Context, intent: Intent): Boolean {
        val pm = context.packageManager
        val resolveInfo = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return false
        val activityInfo = resolveInfo.activityInfo ?: return false
        if (!activityInfo.exported) return false
        if (activityInfo.packageName == PKG_MUSIC_FX) return false

        val requiredPerm = activityInfo.permission
        if (!requiredPerm.isNullOrEmpty() &&
            context.checkSelfPermission(requiredPerm) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return true
    }

    fun resolveFirstLaunchable(context: Context, candidates: List<Intent>): Intent? {
        for (candidate in candidates) {
            if (isLaunchable(context, candidate)) {
                return candidate
            }
        }
        return null
    }

    /**
     * Resolves [primary] first (because startActivityAndCollapse(PendingIntent) won't throw
     * synchronously if an OEM removes or signature-locks an action), falling back to [fallback].
     */
    fun resolveTargetIntent(
        context: Context,
        primary: Intent,
        fallback: Intent? = null
    ): Intent? {
        val candidates = if (fallback != null) listOf(primary, fallback) else listOf(primary)
        return resolveFirstLaunchable(context, candidates)
    }

    /**
     * Android 14+ / 15 / 16 / 17 compliant activity launch from a [TileService].
     * Always wraps the intent in an immutable [PendingIntent] with FLAG_ACTIVITY_NEW_TASK.
     */
    fun launchFromTile(
        service: TileService,
        requestCode: Int,
        candidates: List<Intent>
    ) {
        val resolved = resolveFirstLaunchable(service, candidates)
        if (resolved == null) {
            Toast.makeText(service, R.string.toast_no_settings_target, Toast.LENGTH_SHORT).show()
            return
        }

        val target = Intent(resolved).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                service,
                requestCode,
                target,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                service.startActivityAndCollapse(pendingIntent)
            } catch (_: RuntimeException) {
                val remaining = candidates.dropWhile { it !== resolved }.drop(1)
                if (remaining.isNotEmpty()) {
                    launchFromTile(service, requestCode + 100, remaining)
                } else {
                    Toast.makeText(service, R.string.toast_no_settings_target, Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            launchLegacyFromTile(service, target)
        }
    }

    fun launchFromTile(
        service: TileService,
        requestCode: Int,
        primary: Intent,
        fallback: Intent? = null
    ) {
        val candidates = if (fallback != null) listOf(primary, fallback) else listOf(primary)
        launchFromTile(service, requestCode, candidates)
    }

    @Suppress("DEPRECATION")
    private fun launchLegacyFromTile(service: TileService, intent: Intent) {
        try {
            service.startActivityAndCollapse(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(service, R.string.toast_no_settings_target, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(service, R.string.toast_no_settings_target, Toast.LENGTH_SHORT).show()
        }
    }

    fun launchSafely(context: Context, candidates: List<Intent>) {
        for (candidate in candidates) {
            if (!isLaunchable(context, candidate)) continue
            try {
                context.startActivity(Intent(candidate).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
                // Try next candidate
            } catch (_: SecurityException) {
                // Try next candidate
            }
        }
        Toast.makeText(context, R.string.toast_no_settings_target, Toast.LENGTH_SHORT).show()
    }

    fun launchSafely(
        context: Context,
        primary: Intent,
        fallback: Intent? = null
    ) {
        val candidates = if (fallback != null) listOf(primary, fallback) else listOf(primary)
        launchSafely(context, candidates)
    }
}
