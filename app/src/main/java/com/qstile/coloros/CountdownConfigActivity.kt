package com.qstile.coloros

import android.Manifest
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.qstile.coloros.countdown.CountdownBitmaps
import com.qstile.coloros.countdown.CountdownConfig
import com.qstile.coloros.countdown.CountdownFormat
import com.qstile.coloros.countdown.CountdownPrefs
import com.qstile.coloros.countdown.CountdownRecurring
import com.qstile.coloros.countdown.CountdownReminderReceiver
import com.qstile.coloros.countdown.CountdownShape
import com.qstile.coloros.countdown.CountdownWidgetUpdater
import com.qstile.coloros.ui.components.SettingsActionRow
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import java.time.LocalDate

private val CdBg = Color(0xFF000000)
private val CdCard = Color(0xFF1C1C1E)
private val CdPill = Color(0xFF2C2C2E)
private val CdMuted = Color(0xFF8E8E93)
private val CdBlue = Color(0xFF1B77FF)

class CountdownConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appWidgetId = savedInstanceState?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            ColorOsSettingsTheme(darkTheme = true) {
                CountdownConfigScreen(
                    appWidgetId = appWidgetId,
                    onBack = { finish() },
                    onPrimary = { isDraft ->
                        if (!isDraft) {
                            val manager = AppWidgetManager.getInstance(this)
                            CountdownWidgetUpdater.updateWidget(this, manager, appWidgetId)
                            CountdownReminderReceiver.scheduleReminder(this, appWidgetId)
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            )
                            finish()
                        } else {
                            if (!CountdownWidgetUpdater.requestPin(this)) {
                                Toast.makeText(
                                    this,
                                    R.string.toast_widget_pin_unavailable,
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                finish()
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
}

@Composable
private fun CountdownConfigScreen(
    appWidgetId: Int,
    onBack: () -> Unit,
    onPrimary: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val isDraft = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
    val storageKey = remember(appWidgetId) { CountdownPrefs.storageKeyFor(appWidgetId) }
    val initial = remember(storageKey) { CountdownPrefs.getConfigByKey(context, storageKey, appWidgetId) }

    var name by remember { mutableStateOf(initial.name) }
    var targetDate by remember { mutableStateOf(initial.targetDate) }
    var format by remember { mutableStateOf(initial.format) }
    var shape by remember { mutableStateOf(initial.shape) }
    var showRemainingFirst by remember { mutableStateOf(initial.showRemainingOnFirstPage) }
    var recurring by remember { mutableStateOf(initial.recurring) }
    var reminderEnabled by remember { mutableStateOf(initial.reminderEnabled) }
    var showNameDialog by remember { mutableStateOf(false) }

    val saveCurrent: (Boolean) -> Unit = { rem ->
        CountdownPrefs.saveConfig(
            context = context,
            key = storageKey,
            name = name,
            targetDate = targetDate,
            format = format,
            shape = shape,
            showRemainingOnFirstPage = showRemainingFirst,
            recurring = recurring,
            reminderEnabled = rem
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        reminderEnabled = granted
        saveCurrent(granted)
    }

    val previewConfig = remember(name, targetDate, format, shape, showRemainingFirst, recurring, reminderEnabled) {
        CountdownConfig(
            appWidgetId = appWidgetId,
            name = name.ifBlank { "Event" },
            targetDate = targetDate,
            createdDate = initial.createdDate,
            format = format,
            shape = shape,
            showRemainingOnFirstPage = showRemainingFirst,
            showingRemainingPage = showRemainingFirst,
            recurring = recurring,
            reminderEnabled = reminderEnabled
        )
    }

    val previewBitmap = remember(previewConfig) {
        CountdownBitmaps.render(context, previewConfig, widthDp = 160f, heightDp = 160f).asImageBitmap()
    }

    val openDatePicker = {
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                targetDate = LocalDate.of(year, monthZero + 1, day)
                saveCurrent(reminderEnabled)
            },
            targetDate.year,
            targetDate.monthValue - 1,
            targetDate.dayOfMonth
        ).show()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CdBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Bar
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CdCard)
                        .border(
                            width = 0.8.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                            ),
                            shape = CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.08f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBack()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back_arrow),
                        contentDescription = stringResource(R.string.away_back_desc),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = stringResource(R.string.countdown_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CdBlue)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.2f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            saveCurrent(reminderEnabled)
                            onPrimary(isDraft)
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(
                            if (isDraft) R.string.photo_config_pin else R.string.photo_config_save
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }

        // Live Preview Card
        item(key = "preview") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(160.dp)
                )
            }
        }

        // Group 1 — General
        item(key = "general_header") {
            Text(
                text = stringResource(R.string.countdown_section_general),
                style = MaterialTheme.typography.bodyMedium,
                color = CdMuted,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }

        item(key = "general_card") {
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.countdown_opt_name),
                    subtitle = name,
                    trailingText = "Edit",
                    onClick = { showNameDialog = true }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.countdown_opt_date),
                    subtitle = if (previewConfig.isPastCountUp) "Count-up mode (past date)" else "Countdown target",
                    trailingText = previewConfig.formattedTargetDate(),
                    onClick = openDatePicker
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.countdown_opt_format),
                    subtitle = previewConfig.formattedValue(),
                    trailingText = format.label,
                    onClick = {
                        format = format.next()
                        saveCurrent(reminderEnabled)
                    }
                )
                SettingsDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.countdown_opt_shapes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(CountdownShape.entries, key = { it.key }) { itemShape ->
                            ShapePickerTile(
                                shape = itemShape,
                                selected = shape == itemShape,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    shape = itemShape
                                    saveCurrent(reminderEnabled)
                                }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.countdown_shapes_caption),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CdMuted,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }

        // Group 2 — Others
        item(key = "others_header") {
            Text(
                text = stringResource(R.string.countdown_section_others),
                style = MaterialTheme.typography.bodyMedium,
                color = CdMuted,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "others_card") {
            SettingsGroupCard {
                SettingsToggleRow(
                    title = stringResource(R.string.countdown_opt_show_first),
                    subtitle = stringResource(R.string.countdown_opt_show_first_desc),
                    checked = showRemainingFirst,
                    onClick = {
                        showRemainingFirst = !showRemainingFirst
                        saveCurrent(reminderEnabled)
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.countdown_opt_recurring),
                    subtitle = "Auto-advance target date after it passes",
                    trailingText = recurring.label,
                    onClick = {
                        recurring = recurring.next()
                        saveCurrent(reminderEnabled)
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.countdown_opt_reminder),
                    subtitle = stringResource(R.string.countdown_opt_reminder_desc),
                    checked = reminderEnabled,
                    onClick = {
                        val next = !reminderEnabled
                        if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            reminderEnabled = next
                            saveCurrent(next)
                        }
                    }
                )
            }
        }
    }

    if (showNameDialog) {
        CountdownNameDialog(
            initialName = name,
            onDismiss = { showNameDialog = false },
            onSave = { updated ->
                name = updated.ifBlank { "Event" }
                saveCurrent(reminderEnabled)
                showNameDialog = false
            }
        )
    }
}

@Composable
private fun ShapePickerTile(
    shape: CountdownShape,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tileShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(tileShape)
            .background(Color(0xFF26262A))
            .border(
                width = if (selected) 1.5.dp else 0.8.dp,
                color = if (selected) CdBlue else Color(0xFF3A3A3E),
                shape = tileShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.08f)),
                onClick = onClick
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = CountdownBitmaps.buildShapePath(
                shape = shape,
                bounds = RectF(0f, 0f, size.width, size.height)
            ).asComposePath()
            drawPath(path = path, color = if (selected) CdBlue else Color(0xFF8E8E93))
        }
    }
}

@Composable
private fun CountdownNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    val shape = RoundedCornerShape(24.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CdCard)
                .border(width = 1.dp, color = Color(0xFF2E2E32), shape = shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.countdown_opt_name),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF262629))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(28) },
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(CdBlue),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(CdPill)
                        .clickable { onDismiss() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Cancel", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(CdBlue)
                        .clickable { onSave(text.trim()) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Save", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
