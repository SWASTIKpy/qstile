package com.qstile.coloros.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qstile.coloros.AwayTimeActivity
import com.qstile.coloros.BuildConfig
import com.qstile.coloros.R
import com.qstile.coloros.away.AwayTimeWidgetUpdater
import com.qstile.coloros.core.PermissionsHelper
import com.qstile.coloros.core.UpdateChecker
import com.qstile.coloros.core.UpdateInfo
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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        setContent {
            val darkTheme = isSystemInDarkTheme()
            ColorOsSettingsTheme(darkTheme = darkTheme) {
                QsTileSettingsScreen(activity = this)
            }
        }
    }
}

private enum class UpdateCheckUiState {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    FAILED,
    AVAILABLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QsTileSettingsScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var permissions by remember { mutableStateOf(PermissionsHelper.snapshot(context)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkState by remember { mutableStateOf(UpdateCheckUiState.IDLE) }
    var showNotesSheet by remember { mutableStateOf(false) }

    // 7-day-cached check runs strictly when the user opens MainActivity (zero background polling)
    LaunchedEffect(Unit) {
        val result = UpdateChecker.check(context, force = false)
        if (result != null) {
            updateInfo = result
            if (result.isUpdateAvailable) {
                checkState = UpdateCheckUiState.AVAILABLE
            }
        }
    }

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
    val visibleUpdate = updateInfo?.takeIf { it.isUpdateAvailable && !it.isDismissed }

    val versionTrailingText = when (checkState) {
        UpdateCheckUiState.CHECKING -> stringResource(R.string.update_status_checking)
        UpdateCheckUiState.UP_TO_DATE -> stringResource(R.string.update_status_up_to_date)
        UpdateCheckUiState.FAILED -> stringResource(R.string.update_status_failed)
        UpdateCheckUiState.AVAILABLE -> stringResource(R.string.update_status_available)
        UpdateCheckUiState.IDLE -> stringResource(
            R.string.update_status_check,
            BuildConfig.VERSION_NAME
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar: clean "QS Tiles" title + "Star the project" pill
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

        // Animated In-App Update Notification Banner (visible only when a newer release exists)
        item(key = "update_banner") {
            AnimatedVisibility(
                visible = visibleUpdate != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (visibleUpdate != null) {
                    UpdateNotificationBanner(
                        info = visibleUpdate,
                        onCardClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNotesSheet = true
                        },
                        onUpdateClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            UpdateChecker.openDownload(context, visibleUpdate.downloadUrl)
                        }
                    )
                }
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

        // Group 5 — Version & Manual Update Check Row
        item(key = "version_row") {
            SettingsGroupCard {
                VersionCheckRow(
                    title = stringResource(R.string.update_row_version),
                    trailingText = versionTrailingText,
                    onClick = {
                        if (checkState == UpdateCheckUiState.CHECKING) return@VersionCheckRow
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        checkState = UpdateCheckUiState.CHECKING
                        scope.launch {
                            val result = UpdateChecker.check(context, force = true)
                            if (result == null) {
                                checkState = UpdateCheckUiState.FAILED
                            } else {
                                updateInfo = result
                                checkState = if (result.isUpdateAvailable) {
                                    UpdateCheckUiState.AVAILABLE
                                } else {
                                    UpdateCheckUiState.UP_TO_DATE
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    // ColorOS 17 release notes bottom sheet
    if (showNotesSheet && visibleUpdate != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            sheetState = sheetState,
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(color = palette.accentBlue)
                    }
                    Text(
                        text = stringResource(R.string.update_banner_title, visibleUpdate.tag),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = palette.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = visibleUpdate.releaseNotes.ifBlank {
                        stringResource(R.string.update_notes_fallback)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = palette.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .verticalScroll(rememberScrollState())
                )

                Spacer(modifier = Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accentBlue)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNotesSheet = false
                            UpdateChecker.openDownload(context, visibleUpdate.downloadUrl)
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.update_download_action),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            UpdateChecker.dismissVersion(context, visibleUpdate.tag)
                            updateInfo = visibleUpdate.copy(isDismissed = true)
                            showNotesSheet = false
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.update_dismiss_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateNotificationBanner(
    info: UpdateInfo,
    onCardClick: () -> Unit,
    onUpdateClick: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    val shape = RoundedCornerShape(20.dp)
    val previewNotes = info.releaseNotes
        .lineSequence()
        .map { it.trim().removePrefix("#").removePrefix("-").removePrefix("*").trim() }
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString(" · ")
        .ifBlank { stringResource(R.string.update_notes_fallback) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardSurface)
            .border(width = 1.dp, color = palette.accentBlue, shape = shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = palette.rowRipple),
                onClick = onCardClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(color = palette.accentBlue)
                }
                Text(
                    text = stringResource(R.string.update_banner_title, info.tag),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = previewNotes,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.accentBlue)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                    onClick = onUpdateClick
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.update_action),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = Color.White
            )
        }
    }
}

@Composable
private fun VersionCheckRow(
    title: String,
    trailingText: String,
    onClick: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = palette.rowRipple),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = palette.trailingText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            androidx.compose.material3.Icon(
                painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = palette.trailingText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
