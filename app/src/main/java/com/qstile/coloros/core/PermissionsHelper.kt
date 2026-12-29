package com.qstile.coloros.core

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qstile.coloros.R

data class PermissionSnapshot(
    val dndPolicyGranted: Boolean,
    val notificationListenerGranted: Boolean,
    val notificationsGranted: Boolean,
    val batteryUnrestricted: Boolean
)

object PermissionsHelper {

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        dndPolicyGranted = isDndPolicyGranted(context),
        notificationListenerGranted = isNotificationListenerEnabled(context),
        notificationsGranted = areNotificationsGranted(context),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context)
    )

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(context.packageName)
    }

    fun openNotificationListenerSettings(context: Context) {
        TileIntents.launchSafely(
            context = context,
            primary = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun isDndPolicyGranted(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            ?.isNotificationPolicyAccessGranted == true

    fun isPostNotificationsRuntimeGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun areNotificationsGranted(context: Context): Boolean =
        isPostNotificationsRuntimeGranted(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun openDndPolicySettings(context: Context) {
        TileIntents.launchSafely(
            context = context,
            primary = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            fallback = Intent(Settings.ACTION_SOUND_SETTINGS)
        )
    }

    fun openNotificationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        TileIntents.launchSafely(context, primary, fallback)
    }

    fun openAppInfoSettings(context: Context) {
        val primary = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        TileIntents.launchSafely(context, primary, Intent(Settings.ACTION_SETTINGS))
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        TileIntents.launchSafely(context, primary, fallback)
    }

    /**
     * Triggers the native Android 13+ (API 33+) "Add Tile" sheet so users can place tiles
     * straight into Quick Settings without opening the edit drawer manually.
     */
    fun requestAddTile(
        activity: Activity,
        tileClass: Class<out TileService>,
        @StringRes labelRes: Int,
        @DrawableRes iconRes: Int
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(activity, R.string.toast_tile_add_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        val statusBarManager = activity.getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            Toast.makeText(activity, R.string.toast_tile_add_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        val componentName = ComponentName(activity, tileClass)
        val label = activity.getString(labelRes)
        val icon = Icon.createWithResource(activity, iconRes)

        statusBarManager.requestAddTileService(
            componentName,
            label,
            icon,
            activity.mainExecutor
        ) { result ->
            val msgRes = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.toast_tile_added
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.toast_tile_already_added
                else -> null
            }
            if (msgRes != null) {
                Toast.makeText(activity, msgRes, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
