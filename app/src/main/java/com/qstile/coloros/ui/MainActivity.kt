package com.qstile.coloros.ui

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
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
import com.qstile.coloros.CountdownConfigActivity
import com.qstile.coloros.LifeQuoteWidgetsActivity
import com.qstile.coloros.PomodoroConfigActivity
import com.qstile.coloros.R
import com.qstile.coloros.WaterConfigActivity
import com.qstile.coloros.away.AwayTimeWidgetUpdater
import com.qstile.coloros.chime.ChimePreviewOutcome
import com.qstile.coloros.chime.HourlyChimeConfig
import com.qstile.coloros.chime.HourlyChimeManager
import com.qstile.coloros.countdown.CountdownWidgetUpdater
import com.qstile.coloros.photo.PhotoWidgetUpdater
import com.qstile.coloros.pomodoro.PomodoroWidgetUpdater
import com.qstile.coloros.water.WaterWidgetUpdater
import com.qstile.coloros.widgets.LifeQuoteWidgetUpdater
import com.qstile.coloros.widgets.YearDotsWidgetUpdater
import com.qstile.coloros.core.PermissionsHelper
import com.qstile.coloros.core.UpdateChecker
import com.qstile.coloros.core.UpdateInfo
import com.qstile.coloros.tiles.AlertSliderTileService
import com.qstile.coloros.tiles.CaffeineTileService
import com.qstile.coloros.tiles.ExtraDimTileService
import com.qstile.coloros.tiles.HourlyChimeTileService
import com.qstile.coloros.tiles.SoundEqTileService
import com.qstile.coloros.ui.components.BentoHubCard
import com.qstile.coloros.ui.components.ColorOsSwitch
import com.qstile.coloros.ui.components.HeaderStarPill
import com.qstile.coloros.ui.components.HubSubMenuTopBar
import com.qstile.coloros.ui.components.SettingsActionRow
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsHighlightTipCard
import com.qstile.coloros.ui.components.SettingsStatusPermissionRow
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import com.qstile.coloros.ui.theme.LocalSettingsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val openScreenRequest = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openScreenRequest.value = intent?.getStringExtra(EXTRA_OPEN_SCREEN)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        setContent {
            val darkTheme = isSystemInDarkTheme()
            ColorOsSettingsTheme(darkTheme = darkTheme) {
                QsTileSettingsScreen(
                    activity = this,
                    requestedScreen = openScreenRequest.value,
                    onConsumeRequestedScreen = { openScreenRequest.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_SCREEN)?.let { target ->
            openScreenRequest.value = target
        }
    }

    companion object {
        const val EXTRA_OPEN_SCREEN = "extra_open_screen"
        const val SCREEN_QS_TILES = "qs_tiles"
    }
}

private enum class UpdateCheckUiState {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    FAILED,
    AVAILABLE
}

private enum class HubScreen {
    HOME,
    QS_TILES,
    WIDGETS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QsTileSettingsScreen(
    activity: ComponentActivity,
    requestedScreen: String?,
    onConsumeRequestedScreen: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var currentScreen by remember { mutableStateOf(HubScreen.HOME) }
    var chimeConfig by remember { mutableStateOf(HourlyChimeManager.getConfig(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(HourlyChimeManager.canScheduleExactAlarms(context)) }
    var permissions by remember { mutableStateOf(PermissionsHelper.snapshot(context)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkState by remember { mutableStateOf(UpdateCheckUiState.IDLE) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showRestrictedSettingsSheet by remember { mutableStateOf(false) }
    var showSafeRingerTipSheet by remember { mutableStateOf(false) }
    var showChimeSourceSheet by remember { mutableStateOf(false) }
    var highlightNotifications by remember { mutableStateOf(false) }
    var highlightDndAndShade by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()

    LaunchedEffect(requestedScreen) {
        if (requestedScreen == MainActivity.SCREEN_QS_TILES) {
            currentScreen = HubScreen.QS_TILES
            onConsumeRequestedScreen()
        }
    }

    BackHandler(enabled = currentScreen != HubScreen.HOME) {
        currentScreen = HubScreen.HOME
    }
    val uiPrefs = remember(context) {
        context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissions = PermissionsHelper.snapshot(context)
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri = result.data?.let { data ->
                IntentCompat.getParcelableExtra(
                    data,
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java
                )
            }
            chimeConfig = HourlyChimeManager.setSound(context, pickedUri)
        }
    }

    val audioFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    HourlyChimeManager.importCustomAudio(context, pickedUri)
                }
                result.onSuccess { updated ->
                    chimeConfig = updated
                    Toast.makeText(
                        context,
                        context.getString(R.string.chime_audio_saved_toast, updated.soundTitle),
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.message ?: context.getString(R.string.chime_audio_error_toast),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (!permissions.notificationsGranted &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionsHelper.isPostNotificationsRuntimeGranted(context)
        ) {
            val hasAsked = uiPrefs.getBoolean("asked_post_notifications", false)
            val canShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (!hasAsked || canShowRationale) {
                uiPrefs.edit().putBoolean("asked_post_notifications", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                PermissionsHelper.openNotificationSettings(context)
            }
        } else {
            PermissionsHelper.openNotificationSettings(context)
        }
    }

    // Auto-prompt Android 13+ POST_NOTIFICATIONS on launch when not yet granted
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionsHelper.isPostNotificationsRuntimeGranted(context)
        ) {
            uiPrefs.edit().putBoolean("asked_post_notifications", true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Auto-reset temporary permission highlight glows after 2.5s (no infinite loops)
    LaunchedEffect(highlightNotifications) {
        if (highlightNotifications) {
            delay(2500L)
            highlightNotifications = false
        }
    }
    LaunchedEffect(highlightDndAndShade) {
        if (highlightDndAndShade) {
            delay(2500L)
            highlightDndAndShade = false
        }
    }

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

    // Refresh permission switches & Hourly Chime state when returning from System Settings or shade
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionsHelper.snapshot(context)
                val latestChime = HourlyChimeManager.getConfig(context)
                chimeConfig = latestChime
                exactAlarmAllowed = HourlyChimeManager.canScheduleExactAlarms(context)
                if (latestChime.enabled) {
                    HourlyChimeManager.ensureScheduled(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val addText = stringResource(R.string.ui_action_add)
    val pinText = stringResource(R.string.ui_action_pin)
    val repoUrl = stringResource(R.string.ui_repo_url)
    val visibleUpdate = updateInfo?.takeIf { it.isUpdateAvailable && !it.isDismissed }

    val versionTrailingText = when (checkState) {
        UpdateCheckUiState.CHECKING -> stringResource(R.string.update_status_checking)
        UpdateCheckUiState.UP_TO_DATE -> stringResource(R.string.update_status_up_to_date)
        UpdateCheckUiState.FAILED -> stringResource(R.string.update_status_failed)
        UpdateCheckUiState.AVAILABLE -> stringResource(R.string.update_status_available)
        UpdateCheckUiState.IDLE -> stringResource(
            R.string.update_status_check,
            BuildConfig.VERSION_NAME,
            BuildConfig.FLAVOR
        )
    }

    val slideSpring = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 380f)
    val fadeSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 380f)

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            val forward = targetState != HubScreen.HOME
            val enterSlide = slideInHorizontally(animationSpec = slideSpring) { fullWidth ->
                if (forward) (fullWidth * 0.28f).toInt() else -(fullWidth * 0.22f).toInt()
            } + fadeIn(animationSpec = fadeSpring)
            val exitSlide = slideOutHorizontally(animationSpec = slideSpring) { fullWidth ->
                if (forward) -(fullWidth * 0.18f).toInt() else (fullWidth * 0.24f).toInt()
            } + fadeOut(animationSpec = fadeSpring)
            enterSlide togetherWith exitSlide
        },
        label = "hub_screen_transition",
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) { screen ->
        when (screen) {
            HubScreen.HOME -> {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header bar: clean hub title + elastic "Star the project" pill
                    item(key = "header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, top = 6.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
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

                    // Card 1 — Permissions
                    item(key = "permissions_group") {
                        SettingsGroupCard {
                            SettingsToggleRow(
                                title = stringResource(R.string.ui_perm_dnd_title),
                                subtitle = stringResource(R.string.ui_perm_dnd_desc),
                                checked = permissions.dndPolicyGranted,
                                highlighted = highlightDndAndShade,
                                highlightColor = palette.accentBlue,
                                highlightShape = RoundedCornerShape(
                                    topStart = 20.dp,
                                    topEnd = 20.dp,
                                    bottomStart = 4.dp,
                                    bottomEnd = 4.dp
                                ),
                                onClick = { PermissionsHelper.openDndPolicySettings(context) }
                            )
                            if (BuildConfig.HAS_SHADE_SYNC) {
                                SettingsDivider()
                                SettingsToggleRow(
                                    title = stringResource(R.string.ui_perm_listener_title),
                                    subtitle = stringResource(R.string.ui_perm_listener_desc),
                                    checked = permissions.notificationListenerGranted,
                                    highlighted = highlightDndAndShade,
                                    highlightColor = palette.accentBlue,
                                    highlightShape = RoundedCornerShape(4.dp),
                                    onClick = {
                                        if (!permissions.notificationListenerGranted) {
                                            showRestrictedSettingsSheet = true
                                        } else {
                                            PermissionsHelper.openNotificationListenerSettings(context)
                                        }
                                    }
                                )
                            }
                            SettingsDivider()
                            SettingsStatusPermissionRow(
                                title = stringResource(R.string.ui_perm_notifications_title),
                                subtitle = stringResource(R.string.ui_perm_notifications_desc),
                                granted = permissions.notificationsGranted,
                                allowedText = stringResource(R.string.ui_perm_status_allowed),
                                requiredText = stringResource(R.string.ui_perm_status_required),
                                highlighted = highlightNotifications,
                                highlightColor = Color(0xFFFF2A3C),
                                highlightShape = RoundedCornerShape(4.dp),
                                onClick = requestNotificationPermission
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

                    // 2-Column Split Squircle Bento Hub
                    item(key = "bento_hub") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoHubCard(
                                title = stringResource(R.string.hub_qs_tiles_title),
                                subtitle = stringResource(R.string.hub_qs_tiles_subtitle),
                                iconRes = R.drawable.ic_qs_grid,
                                iconTint = Color.Unspecified,
                                onClick = { currentScreen = HubScreen.QS_TILES },
                                modifier = Modifier.weight(1f)
                            )
                            BentoHubCard(
                                title = stringResource(R.string.hub_widgets_title),
                                subtitle = stringResource(R.string.hub_widgets_subtitle),
                                iconRes = R.drawable.ic_brand_of_sacrifice,
                                iconTint = Color.Unspecified,
                                onClick = { currentScreen = HubScreen.WIDGETS },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Footer pair — Version & Updates grouped directly above Recents lock tip
                    item(key = "footer_group") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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

                            SettingsHighlightTipCard(
                                title = stringResource(R.string.ui_recents_tip_title),
                                subtitle = stringResource(R.string.ui_recents_tip_desc)
                            )
                        }
                    }
                }
            }

            HubScreen.QS_TILES -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "qs_header") {
                        HubSubMenuTopBar(
                            title = stringResource(R.string.hub_qs_tiles_title),
                            onBack = { currentScreen = HubScreen.HOME }
                        )
                    }

                    item(key = "tiles_group") {
                        SettingsGroupCard {
                            SettingsActionRow(
                                title = stringResource(R.string.tile_alert_slider_label),
                                subtitle = stringResource(R.string.ui_tile_alert_desc),
                                trailingText = addText,
                                onClick = {
                                    if (!BuildConfig.HAS_SHADE_SYNC) {
                                        showSafeRingerTipSheet = true
                                    } else {
                                        PermissionsHelper.requestAddTile(
                                            activity = activity,
                                            tileClass = AlertSliderTileService::class.java,
                                            labelRes = R.string.tile_alert_slider_label,
                                            iconRes = R.drawable.ic_ring
                                        )
                                        if (!permissions.dndPolicyGranted || !permissions.notificationListenerGranted) {
                                            currentScreen = HubScreen.HOME
                                            highlightDndAndShade = true
                                            scope.launch {
                                                delay(60L)
                                                lazyListState.animateScrollToItem(0)
                                            }
                                        }
                                    }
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
                                    if (!permissions.notificationsGranted) {
                                        currentScreen = HubScreen.HOME
                                        highlightNotifications = true
                                        scope.launch {
                                            delay(60L)
                                            lazyListState.animateScrollToItem(0)
                                        }
                                        requestNotificationPermission()
                                    }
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
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.tile_hourly_chime_label),
                                subtitle = stringResource(R.string.ui_tile_chime_desc),
                                trailingText = addText,
                                onClick = {
                                    PermissionsHelper.requestAddTile(
                                        activity = activity,
                                        tileClass = HourlyChimeTileService::class.java,
                                        labelRes = R.string.tile_hourly_chime_label,
                                        iconRes = R.drawable.ic_tile_chime
                                    )
                                }
                            )
                        }
                    }

                    item(key = "hourly_chime_header") {
                        Text(
                            text = stringResource(R.string.chime_section_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                        )
                    }

                    item(key = "hourly_chime_settings") {
                        HourlyChimeSettingsCard(
                            config = chimeConfig,
                            onToggleEnabled = {
                                chimeConfig = HourlyChimeManager.setEnabled(context, !chimeConfig.enabled)
                            },
                            onTestClick = {
                                when (HourlyChimeManager.playPreview(context)) {
                                    ChimePreviewOutcome.SILENT_NOTIF_ONLY -> {
                                        Toast.makeText(
                                            context,
                                            R.string.chime_preview_muted_toast,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    ChimePreviewOutcome.VIBRATE_PULSE_ONLY -> {
                                        Toast.makeText(
                                            context,
                                            R.string.chime_preview_pulse_toast,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    ChimePreviewOutcome.PLAYED_NORMAL -> Unit
                                }
                            },
                            onPickSound = {
                                showChimeSourceSheet = true
                            },
                            onToggleRespectSilentVibrate = {
                                chimeConfig = HourlyChimeManager.setRespectSilentVibrate(
                                    context,
                                    !chimeConfig.respectSilentVibrate
                                )
                            },
                            exactAlarmAllowed = exactAlarmAllowed,
                            onOpenExactAlarmSettings = {
                                try {
                                    context.startActivity(HourlyChimeManager.buildExactAlarmSettingsIntent(context))
                                } catch (_: Throwable) {
                                    Toast.makeText(
                                        context,
                                        R.string.toast_no_settings_target,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onToggleUseAlarmClock = {
                                chimeConfig = HourlyChimeManager.setUseAlarmClock(
                                    context,
                                    !chimeConfig.useAlarmClock
                                )
                            },
                            onTogglePulseOnVibrate = {
                                chimeConfig = HourlyChimeManager.setPulseOnVibrate(
                                    context,
                                    !chimeConfig.pulseOnVibrate
                                )
                            },
                            onToggleQuietHours = {
                                chimeConfig = HourlyChimeManager.setQuietHoursEnabled(
                                    context,
                                    !chimeConfig.quietHoursEnabled
                                )
                            },
                            onPickQuietStart = {
                                val startH = chimeConfig.quietStartMinutes / 60
                                val startM = chimeConfig.quietStartMinutes % 60
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        chimeConfig = HourlyChimeManager.setQuietHoursRange(
                                            context,
                                            hour * 60 + minute,
                                            chimeConfig.quietEndMinutes
                                        )
                                    },
                                    startH,
                                    startM,
                                    true
                                ).show()
                            },
                            onPickQuietEnd = {
                                val endH = chimeConfig.quietEndMinutes / 60
                                val endM = chimeConfig.quietEndMinutes % 60
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        chimeConfig = HourlyChimeManager.setQuietHoursRange(
                                            context,
                                            chimeConfig.quietStartMinutes,
                                            hour * 60 + minute
                                        )
                                    },
                                    endH,
                                    endM,
                                    true
                                ).show()
                            }
                        )
                    }
                }
            }

            HubScreen.WIDGETS -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "widgets_header") {
                        HubSubMenuTopBar(
                            title = stringResource(R.string.hub_widgets_title),
                            onBack = { currentScreen = HubScreen.HOME }
                        )
                    }

                    // Group 1 — Away Time Card
                    item(key = "away_header") {
                        Text(
                            text = stringResource(R.string.hub_away_section),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                        )
                    }

                    item(key = "away_time_group") {
                        SettingsGroupCard {
                            SettingsActionRow(
                                title = stringResource(R.string.away_row_open_title),
                                subtitle = stringResource(R.string.hub_away_row_desc),
                                trailingText = stringResource(R.string.away_row_open_action),
                                onClick = {
                                    context.startActivity(Intent(context, AwayTimeActivity::class.java))
                                }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.hub_away_daily_title),
                                subtitle = stringResource(R.string.away_row_pin_daily_desc),
                                trailingText = pinText,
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
                                title = stringResource(R.string.hub_away_weekly_title),
                                subtitle = stringResource(R.string.away_row_pin_weekly_desc),
                                trailingText = pinText,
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

                    // Group 2 — Life & Quote Widgets Card
                    item(key = "life_header") {
                        Text(
                            text = stringResource(R.string.hub_life_section),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                        )
                    }

                    item(key = "life_quote_widgets_group") {
                        SettingsGroupCard {
                            SettingsActionRow(
                                title = stringResource(R.string.hub_life_config_title),
                                subtitle = stringResource(R.string.hub_life_config_desc),
                                trailingText = stringResource(R.string.away_row_open_action),
                                onClick = {
                                    context.startActivity(Intent(context, LifeQuoteWidgetsActivity::class.java))
                                }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.hub_life_ttl_title),
                                subtitle = stringResource(R.string.life_widgets_pin_ttl_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!LifeQuoteWidgetUpdater.requestPinTimeToLive(context)) {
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
                                title = stringResource(R.string.hub_life_ttd_title),
                                subtitle = stringResource(R.string.life_widgets_pin_ttd_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!LifeQuoteWidgetUpdater.requestPinTimeToDie(context)) {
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
                                title = stringResource(R.string.hub_life_quote_title),
                                subtitle = stringResource(R.string.life_widgets_pin_quote_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!LifeQuoteWidgetUpdater.requestPinQuote(context)) {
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
                                title = stringResource(R.string.hub_life_progress_title),
                                subtitle = stringResource(R.string.life_widgets_pin_progress_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!LifeQuoteWidgetUpdater.requestPinLifeProgress(context)) {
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
                                title = stringResource(R.string.hub_year_dots_title),
                                subtitle = stringResource(R.string.hub_year_dots_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!YearDotsWidgetUpdater.requestPin(context)) {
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

                    // Group 3 — Photo Widgets Card
                    item(key = "photo_header") {
                        Text(
                            text = stringResource(R.string.hub_photo_section),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                        )
                    }

                    item(key = "photo_widgets_group") {
                        SettingsGroupCard {
                            SettingsActionRow(
                                title = stringResource(R.string.hub_photo_squircle_title),
                                subtitle = stringResource(R.string.hub_photo_squircle_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!PhotoWidgetUpdater.requestPinSquircle(context)) {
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
                                title = stringResource(R.string.hub_photo_circle_title),
                                subtitle = stringResource(R.string.hub_photo_circle_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!PhotoWidgetUpdater.requestPinCircle(context)) {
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

                    // Group 4 — Countdown & Hydration Widgets
                    item(key = "countdown_water_header") {
                        Text(
                            text = stringResource(R.string.hub_countdown_water_section),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                        )
                    }

                    item(key = "countdown_water_group") {
                        SettingsGroupCard {
                            SettingsActionRow(
                                title = stringResource(R.string.hub_countdown_config_title),
                                subtitle = stringResource(R.string.hub_countdown_config_desc),
                                trailingText = stringResource(R.string.away_row_open_action),
                                onClick = {
                                    context.startActivity(Intent(context, CountdownConfigActivity::class.java))
                                }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.hub_countdown_pin_title),
                                subtitle = stringResource(R.string.hub_countdown_pin_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!CountdownWidgetUpdater.requestPin(context)) {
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
                                title = stringResource(R.string.hub_water_config_title),
                                subtitle = stringResource(R.string.hub_water_config_desc),
                                trailingText = stringResource(R.string.away_row_open_action),
                                onClick = {
                                    context.startActivity(Intent(context, WaterConfigActivity::class.java))
                                }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.hub_water_pin_title),
                                subtitle = stringResource(R.string.hub_water_pin_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!WaterWidgetUpdater.requestPin(context)) {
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
                                title = stringResource(R.string.hub_pomo_config_title),
                                subtitle = stringResource(R.string.hub_pomo_config_desc),
                                trailingText = stringResource(R.string.away_row_open_action),
                                onClick = {
                                    context.startActivity(Intent(context, PomodoroConfigActivity::class.java))
                                }
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = stringResource(R.string.hub_pomo_pin_title),
                                subtitle = stringResource(R.string.hub_pomo_pin_desc),
                                trailingText = pinText,
                                onClick = {
                                    if (!PomodoroWidgetUpdater.requestPin(context)) {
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
                }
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

    // ColorOS 17 Hourly Chime sound source sheet (System ringtones or custom local audio file)
    if (showChimeSourceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        val rimColor = if (palette.isDark) Color(0xFF2E2E32) else palette.divider

        ModalBottomSheet(
            onDismissRequest = { showChimeSourceSheet = false },
            sheetState = sheetState,
            containerColor = palette.cardSurface,
            shape = sheetShape,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = rimColor, shape = sheetShape)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 22.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xFF48484A) else Color(0xFFD1D1D6))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.chime_sound_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = palette.textPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                SettingsGroupCard {
                    ChimeSourceOptionRow(
                        title = stringResource(R.string.chime_source_system_title),
                        subtitle = stringResource(R.string.chime_source_system_desc),
                        selected = chimeConfig.sourceType == HourlyChimeManager.SOURCE_SYSTEM,
                        onClick = {
                            showChimeSourceSheet = false
                            val existingUri = chimeConfig.soundUri
                                .takeIf { it.isNotBlank() }
                                ?.let { Uri.parse(it) }
                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, context.getString(R.string.chime_sound_title))
                                putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                )
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                            }
                            try {
                                ringtonePickerLauncher.launch(pickerIntent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(
                                    context,
                                    R.string.toast_no_settings_target,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    SettingsDivider()
                    ChimeSourceOptionRow(
                        title = stringResource(R.string.chime_source_file_title),
                        subtitle = stringResource(R.string.chime_source_file_desc),
                        selected = chimeConfig.sourceType == HourlyChimeManager.SOURCE_FILE,
                        onClick = {
                            showChimeSourceSheet = false
                            try {
                                audioFilePickerLauncher.launch(arrayOf("audio/*"))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(
                                    context,
                                    R.string.toast_no_settings_target,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }
        }
    }

    // ColorOS 17 "Get Full APK" tip sheet shown only in the `safe` flavor when adding the Ringer tile
    if (!BuildConfig.HAS_SHADE_SYNC && showSafeRingerTipSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        val rimColor = if (palette.isDark) Color(0xFF2E2E32) else palette.divider
        val secondaryBtnColor = if (palette.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

        ModalBottomSheet(
            onDismissRequest = { showSafeRingerTipSheet = false },
            sheetState = sheetState,
            containerColor = palette.cardSurface,
            shape = sheetShape,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = rimColor, shape = sheetShape)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 22.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xFF48484A) else Color(0xFFD1D1D6))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.safe_ringer_tip_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = palette.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.safe_ringer_tip_body),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = palette.textSecondary
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(secondaryBtnColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = palette.rowRipple)
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSafeRingerTipSheet = false
                                PermissionsHelper.requestAddTile(
                                    activity = activity,
                                    tileClass = AlertSliderTileService::class.java,
                                    labelRes = R.string.tile_alert_slider_label,
                                    iconRes = R.drawable.ic_ring
                                )
                                if (!permissions.dndPolicyGranted) {
                                    currentScreen = HubScreen.HOME
                                    highlightDndAndShade = true
                                    scope.launch {
                                        delay(60L)
                                        lazyListState.animateScrollToItem(0)
                                    }
                                }
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.safe_ringer_tip_add),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1.15f)
                            .clip(CircleShape)
                            .background(palette.accentBlue)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = Color.White.copy(alpha = 0.2f))
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSafeRingerTipSheet = false
                                val releasesUrl = "$repoUrl/releases/latest"
                                val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(releasesUrl))
                                try {
                                    context.startActivity(openIntent)
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(
                                        context,
                                        R.string.toast_no_settings_target,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.safe_ringer_tip_get_full),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    // ColorOS 17 "Restricted settings" helper sheet before opening Notification Access (full edition only)
    if (BuildConfig.HAS_SHADE_SYNC && showRestrictedSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        val rimColor = if (palette.isDark) Color(0xFF2E2E32) else palette.divider
        val secondaryBtnColor = if (palette.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

        ModalBottomSheet(
            onDismissRequest = { showRestrictedSettingsSheet = false },
            sheetState = sheetState,
            containerColor = palette.cardSurface,
            shape = sheetShape,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = rimColor, shape = sheetShape)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 22.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xFF48484A) else Color(0xFFD1D1D6))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.ui_restricted_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = palette.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.ui_restricted_body),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = palette.textSecondary
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(secondaryBtnColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = palette.rowRipple)
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showRestrictedSettingsSheet = false
                                PermissionsHelper.openAppInfoSettings(context)
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.ui_restricted_open_app_info),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1.25f)
                            .clip(CircleShape)
                            .background(palette.accentBlue)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = Color.White.copy(alpha = 0.2f))
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showRestrictedSettingsSheet = false
                                PermissionsHelper.openNotificationListenerSettings(context)
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.ui_restricted_continue),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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

@Composable
private fun ChimeSourceOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 5.5.dp else 1.5.dp,
                    color = if (selected) Color(0xFF1B77FF) else palette.textSecondary.copy(alpha = 0.55f),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun HourlyChimeSettingsCard(
    config: HourlyChimeConfig,
    exactAlarmAllowed: Boolean,
    onToggleEnabled: () -> Unit,
    onTestClick: () -> Unit,
    onPickSound: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onToggleUseAlarmClock: () -> Unit,
    onToggleRespectSilentVibrate: () -> Unit,
    onTogglePulseOnVibrate: () -> Unit,
    onToggleQuietHours: () -> Unit,
    onPickQuietStart: () -> Unit,
    onPickQuietEnd: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val pillBg = if (palette.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

    val subtitle = if (config.enabled) {
        stringResource(R.string.chime_subtitle_on, HourlyChimeManager.getNextHourLabel())
    } else {
        stringResource(R.string.chime_row_desc)
    }

    SettingsGroupCard {
        // Row 1: Master toggle + trailing "Test ›" pill button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = palette.rowRipple)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleEnabled()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tile_hourly_chime_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = palette.rowRipple)
                    ) {
                        onTestClick()
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.chime_test_action),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textPrimary
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            ColorOsSwitch(checked = config.enabled)
        }

        SettingsDivider()

        // Row 2: Native System Ringtone Picker
        SettingsActionRow(
            title = stringResource(R.string.chime_sound_title),
            subtitle = stringResource(R.string.chime_sound_desc),
            trailingText = config.soundTitle,
            onClick = onPickSound
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.chime_exact_alarm_title),
                subtitle = stringResource(
                    if (exactAlarmAllowed) R.string.chime_exact_alarm_desc_allowed
                    else R.string.chime_exact_alarm_desc_off
                ),
                trailingText = stringResource(
                    if (exactAlarmAllowed) R.string.chime_exact_alarm_allowed
                    else R.string.chime_exact_alarm_off
                ),
                onClick = onOpenExactAlarmSettings
            )
            if (exactAlarmAllowed) {
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.chime_alarm_clock_title),
                    subtitle = stringResource(R.string.chime_alarm_clock_desc),
                    checked = config.useAlarmClock,
                    onClick = onToggleUseAlarmClock
                )
            }
        }

        SettingsDivider()

        // Row 3: Respect Vibrate & Silent toggle (default ON)
        SettingsToggleRow(
            title = stringResource(R.string.chime_respect_ringer_title),
            subtitle = stringResource(R.string.chime_respect_ringer_desc),
            checked = config.respectSilentVibrate,
            onClick = onToggleRespectSilentVibrate
        )

        if (config.respectSilentVibrate) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(R.string.chime_pulse_vibrate_title),
                subtitle = stringResource(R.string.chime_pulse_vibrate_desc),
                checked = config.pulseOnVibrate,
                onClick = onTogglePulseOnVibrate
            )
        }

        SettingsDivider()

        // Row 4: Quiet hours toggle + interactive start/end #2C2C2E time pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = palette.rowRipple)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleQuietHours()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chime_quiet_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.chime_quiet_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                ColorOsSwitch(checked = config.quietHoursEnabled)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeRangePill(
                    label = HourlyChimeManager.formatMinutes(config.quietStartMinutes),
                    enabled = config.quietHoursEnabled,
                    pillBg = pillBg,
                    onClick = onPickQuietStart
                )
                Text(
                    text = "→",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                TimeRangePill(
                    label = HourlyChimeManager.formatMinutes(config.quietEndMinutes),
                    enabled = config.quietHoursEnabled,
                    pillBg = pillBg,
                    onClick = onPickQuietEnd
                )
            }
        }
    }
}

@Composable
private fun TimeRangePill(
    label: String,
    enabled: Boolean,
    pillBg: Color,
    onClick: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val textColor = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.6f)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pillBg.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = textColor
        )
    }
}
