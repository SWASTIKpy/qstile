package com.qstile.coloros.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qstile.coloros.AwayTimeActivity
import com.qstile.coloros.R
import com.qstile.coloros.away.AwayTimeWidgetUpdater
import com.qstile.coloros.core.PermissionsHelper
import com.qstile.coloros.tiles.AlertSliderTileService
import com.qstile.coloros.tiles.CaffeineTileService
import com.qstile.coloros.tiles.ExtraDimTileService
import com.qstile.coloros.tiles.SoundEqTileService
import com.qstile.coloros.ui.components.HeaderStarPill
import com.qstile.coloros.ui.components.SettingsActionRow
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsHighlightTipCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import com.qstile.coloros.ui.theme.LocalSettingsPalette

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val darkTheme = isSystemInDarkTheme()
            ColorOsSettingsTheme(darkTheme = darkTheme) {
                QsTileSettingsScreen(activity = this)
            }
        }
    }
}

@Composable
private fun QsTileSettingsScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalSettingsPalette.current

    var permissions by remember { mutableStateOf(PermissionsHelper.snapshot(context)) }

    // Refresh permission switches instantaneously when returning from System Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionsHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val addText = stringResource(R.string.ui_action_add)
    val repoUrl = stringResource(R.string.ui_repo_url)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar: clean "QS Tiles" title + "Star the repo" pill
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.ui_header_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                HeaderStarPill(
                    label = stringResource(R.string.ui_star_repo),
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: ActivityNotFoundException) {
                            // No browser installed
                        }
                    }
                )
            }
        }

        // Group 1 — Permissions
        item(key = "permissions_group") {
            SettingsGroupCard {
                SettingsToggleRow(
                    title = stringResource(R.string.ui_perm_dnd_title),
                    subtitle = stringResource(R.string.ui_perm_dnd_desc),
                    checked = permissions.dndPolicyGranted,
                    onClick = { PermissionsHelper.openDndPolicySettings(context) }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.ui_perm_listener_title),
                    subtitle = stringResource(R.string.ui_perm_listener_desc),
                    checked = permissions.notificationListenerGranted,
                    onClick = { PermissionsHelper.openNotificationListenerSettings(context) }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.ui_perm_battery_title),
                    subtitle = stringResource(R.string.ui_perm_battery_desc),
                    checked = permissions.batteryUnrestricted,
                    onClick = { PermissionsHelper.openBatteryOptimizationSettings(context) }
                )
            }
        }

        // Group 2 — Quick Settings Tiles
        item(key = "tiles_group") {
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.tile_alert_slider_label),
                    subtitle = stringResource(R.string.ui_tile_alert_desc),
                    trailingText = addText,
                    onClick = {
                        PermissionsHelper.requestAddTile(
                            activity = activity,
                            tileClass = AlertSliderTileService::class.java,
                            labelRes = R.string.tile_alert_slider_label,
                            iconRes = R.drawable.ic_ring
                        )
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.tile_extra_dim_label),
                    subtitle = stringResource(R.string.ui_tile_extra_dim_desc),
                    trailingText = addText,
                    onClick = {
                        PermissionsHelper.requestAddTile(
                            activity = activity,
                            tileClass = ExtraDimTileService::class.java,
                            labelRes = R.string.tile_extra_dim_label,
                            iconRes = R.drawable.ic_extra_dim
                        )
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.tile_caffeine_label),
                    subtitle = stringResource(R.string.ui_tile_caffeine_desc),
                    trailingText = addText,
                    onClick = {
                        PermissionsHelper.requestAddTile(
                            activity = activity,
                            tileClass = CaffeineTileService::class.java,
                            labelRes = R.string.tile_caffeine_label,
                            iconRes = R.drawable.ic_caffeine
                        )
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.tile_sound_eq_label),
                    subtitle = stringResource(R.string.ui_tile_sound_eq_desc),
                    trailingText = addText,
                    onClick = {
                        PermissionsHelper.requestAddTile(
                            activity = activity,
                            tileClass = SoundEqTileService::class.java,
                            labelRes = R.string.tile_sound_eq_label,
                            iconRes = R.drawable.ic_sound_eq
                        )
                    }
                )
            }
        }

        // Group 3 — Away Time Tracker & Widgets
        item(key = "away_time_group") {
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.away_row_open_title),
                    subtitle = stringResource(R.string.away_row_open_desc),
                    trailingText = stringResource(R.string.away_row_open_action),
                    onClick = {
                        context.startActivity(Intent(context, AwayTimeActivity::class.java))
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.away_row_pin_daily_title),
                    subtitle = stringResource(R.string.away_row_pin_daily_desc),
                    trailingText = addText,
                    onClick = {
                        if (!AwayTimeWidgetUpdater.requestPinDailyWidget(context)) {
                            Toast.makeText(
                                context,
                                R.string.toast_widget_pin_unavailable,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.away_row_pin_weekly_title),
                    subtitle = stringResource(R.string.away_row_pin_weekly_desc),
                    trailingText = addText,
                    onClick = {
                        if (!AwayTimeWidgetUpdater.requestPinWeeklyWidget(context)) {
                            Toast.makeText(
                                context,
                                R.string.toast_widget_pin_unavailable,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }

        // Group 4 — Prominent Recents lock tip
        item(key = "recents_tip") {
            SettingsHighlightTipCard(
                title = stringResource(R.string.ui_recents_tip_title),
                subtitle = stringResource(R.string.ui_recents_tip_desc)
            )
        }
    }
}
