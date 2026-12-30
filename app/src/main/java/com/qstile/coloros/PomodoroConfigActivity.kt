package com.qstile.coloros

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.qstile.coloros.pomodoro.PomodoroAccent
import com.qstile.coloros.pomodoro.PomodoroBitmaps
import com.qstile.coloros.pomodoro.PomodoroPrefs
import com.qstile.coloros.pomodoro.PomodoroStyle
import com.qstile.coloros.pomodoro.PomodoroWidgetUpdater
import com.qstile.coloros.ui.components.SettingsActionRow
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import java.util.Locale

private val PmBg = Color(0xFF000000)
private val PmCard = Color(0xFF1C1C1E)
private val PmPill = Color(0xFF2C2C2E)
private val PmMuted = Color(0xFF8E8E93)
private val PmBlue = Color(0xFF1B77FF)
private val PmCrimson = Color(0xFFE11D48)

private val FOCUS_PRESETS = listOf(15, 25, 45, 50, 60)
private val SHORT_PRESETS = listOf(5, 10, 15)
private val LONG_PRESETS = listOf(15, 20, 30)

class PomodoroConfigActivity : ComponentActivity() {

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
                PomodoroConfigScreen(
                    appWidgetId = appWidgetId,
                    onBack = { finish() },
                    onPrimary = { isDraft ->
                        if (!isDraft) {
                            PomodoroWidgetUpdater.updateWidget(
                                this,
                                AppWidgetManager.getInstance(this),
                                appWidgetId
                            )
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            )
                            finish()
                        } else {
                            if (!PomodoroWidgetUpdater.requestPin(this)) {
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
private fun PomodoroConfigScreen(
    appWidgetId: Int,
    onBack: () -> Unit,
    onPrimary: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val isDraft = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
    val storageKey = remember(appWidgetId) { PomodoroPrefs.storageKeyFor(appWidgetId) }
    val initial = remember(storageKey) { PomodoroPrefs.getConfigByKey(context, storageKey, appWidgetId) }

    var focusHeading by remember { mutableStateOf(initial.focusHeading) }
    var breakHeading by remember { mutableStateOf(initial.breakHeading) }
    var style by remember { mutableStateOf(initial.style) }
    var tapCenter by remember { mutableStateOf(initial.tapCenterSwitchesView) }
    var accent by remember { mutableStateOf(initial.focusAccent) }
    var focusMin by remember { mutableIntStateOf(initial.focusMinutes) }
    var shortMin by remember { mutableIntStateOf(initial.shortBreakMinutes) }
    var longMin by remember { mutableIntStateOf(initial.longBreakMinutes) }
    var sessionsLong by remember { mutableIntStateOf(initial.sessionsBeforeLong) }
    var autoStart by remember { mutableStateOf(initial.autoStartNext) }
    var alerts by remember { mutableStateOf(initial.completionAlerts) }

    var headingDialogTarget by remember { mutableStateOf<String?>(null) } // "focus" or "break"
    var minutesDialogTarget by remember { mutableStateOf<String?>(null) } // "focus", "short", "long"

    val save: () -> Unit = {
        PomodoroPrefs.saveSettings(
            context = context,
            key = storageKey,
            focusHeading = focusHeading,
            breakHeading = breakHeading,
            style = style,
            tapCenterSwitchesView = tapCenter,
            focusAccent = accent,
            focusMinutes = focusMin,
            shortBreakMinutes = shortMin,
            longBreakMinutes = longMin,
            sessionsBeforeLong = sessionsLong,
            autoStartNext = autoStart,
            completionAlerts = alerts
        )
    }

    val accentColorInt = accent.colorInt
    val gradTopInt = accent.gradTopInt
    val gradBotInt = accent.gradBottomInt

    val bgBitmap = remember(accentColorInt) {
        PomodoroBitmaps.renderCardBackground(context, accentColorInt, 168f, 168f).asImageBitmap()
    }
    val dotBitmap = remember(accentColorInt) {
        PomodoroBitmaps.renderStatusDot(context, accentColorInt).asImageBitmap()
    }
    val sandBitmap = remember(gradTopInt, gradBotInt) {
        PomodoroBitmaps.renderSandClock(context, 0.34f, gradTopInt, gradBotInt, isRunning = true, 102f, 80f).asImageBitmap()
    }
    val barBitmap = remember(gradTopInt, gradBotInt) {
        PomodoroBitmaps.renderDigitalProgressBar(context, 0.34f, gradTopInt, gradBotInt, 96f, 9f).asImageBitmap()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PmBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top bar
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
                        .background(PmCard)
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
                    text = stringResource(R.string.pomo_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PmBlue)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.2f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            save()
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

        // Live Interactive Widget Preview
        item(key = "preview") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(168.dp)) {
                    Image(
                        bitmap = bgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = dotBitmap,
                                contentDescription = null,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = focusHeading.uppercase(Locale.US),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp,
                                color = Color(0xFFD1D1D6),
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF28292E))
                                    .border(0.8.dp, Color(0x26FFFFFF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_settings_gear),
                                    contentDescription = null,
                                    tint = PmMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    style = style.toggled()
                                    save()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (style == PomodoroStyle.SAND_CLOCK) {
                                Image(
                                    bitmap = sandBitmap,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = 102.dp, height = 80.dp)
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = String.format(Locale.US, "%02d:00", focusMin),
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.9).sp,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Image(
                                        bitmap = barBitmap,
                                        contentDescription = null,
                                        modifier = Modifier.size(width = 96.dp, height = 9.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF28292E))
                                    .border(0.8.dp, Color(0x26FFFFFF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_undo_reset),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color(gradTopInt), Color(gradBotInt))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_play_white),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF28292E))
                                    .border(0.8.dp, Color(0x26FFFFFF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_phase_switch),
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

        // Group 1 — Headings & Display
        item(key = "g1_header") {
            Text(
                text = stringResource(R.string.pomo_section_display),
                style = MaterialTheme.typography.bodyMedium,
                color = PmMuted,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }

        item(key = "g1_card") {
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.pomo_opt_focus_heading),
                    subtitle = focusHeading,
                    trailingText = "Edit",
                    onClick = { headingDialogTarget = "focus" }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.pomo_opt_break_heading),
                    subtitle = breakHeading,
                    trailingText = "Edit",
                    onClick = { headingDialogTarget = "break" }
                )
                SettingsDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.pomo_opt_style),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PmChip(
                            label = "Glass Sand Clock",
                            selected = style == PomodoroStyle.SAND_CLOCK,
                            modifier = Modifier.weight(1f)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            style = PomodoroStyle.SAND_CLOCK
                            save()
                        }
                        PmChip(
                            label = "Digital Timer",
                            selected = style == PomodoroStyle.DIGITAL,
                            modifier = Modifier.weight(1f)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            style = PomodoroStyle.DIGITAL
                            save()
                        }
                    }
                }
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.pomo_opt_tap_center),
                    subtitle = "Switch between Sand Clock & Digital on tap",
                    checked = tapCenter,
                    onClick = {
                        tapCenter = !tapCenter
                        save()
                    }
                )
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.pomo_opt_accent),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentDotChip("Crimson", PmCrimson, accent == PomodoroAccent.CRIMSON) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            accent = PomodoroAccent.CRIMSON
                            save()
                        }
                        AccentDotChip("Blue", PmBlue, accent == PomodoroAccent.BLUE) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            accent = PomodoroAccent.BLUE
                            save()
                        }
                    }
                }
            }
        }

        // Group 2 — Durations
        item(key = "g2_header") {
            Text(
                text = stringResource(R.string.pomo_section_durations),
                style = MaterialTheme.typography.bodyMedium,
                color = PmMuted,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "g2_card") {
            SettingsGroupCard {
                DurationRow("Focus duration", focusMin, FOCUS_PRESETS, {
                    focusMin = it; save()
                }, { minutesDialogTarget = "focus" })
                SettingsDivider()
                DurationRow("Short break", shortMin, SHORT_PRESETS, {
                    shortMin = it; save()
                }, { minutesDialogTarget = "short" })
                SettingsDivider()
                DurationRow("Long break", longMin, LONG_PRESETS, {
                    longMin = it; save()
                }, { minutesDialogTarget = "long" })
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sessions before long break",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PmStepper("−") {
                            if (sessionsLong > 1) {
                                sessionsLong--
                                save()
                            }
                        }
                        Text(
                            text = sessionsLong.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = PmBlue,
                            modifier = Modifier.width(20.dp),
                            textAlign = TextAlign.Center
                        )
                        PmStepper("+") {
                            if (sessionsLong < 10) {
                                sessionsLong++
                                save()
                            }
                        }
                    }
                }
            }
        }

        // Group 3 — Alerts & Automation
        item(key = "g3_header") {
            Text(
                text = stringResource(R.string.pomo_section_alerts),
                style = MaterialTheme.typography.bodyMedium,
                color = PmMuted,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "g3_card") {
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Auto-start next phase",
                    subtitle = "Continue automatically between Focus and Break",
                    checked = autoStart,
                    onClick = {
                        autoStart = !autoStart
                        save()
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = "Completion haptics & sound",
                    subtitle = "3-pulse haptic and chime when timer hits 00:00",
                    checked = alerts,
                    onClick = {
                        alerts = !alerts
                        save()
                    }
                )
            }
        }
    }

    headingDialogTarget?.let { target ->
        val isFocus = target == "focus"
        PmTextDialog(
            title = if (isFocus) "Focus heading" else "Break heading",
            initial = if (isFocus) focusHeading else breakHeading,
            onDismiss = { headingDialogTarget = null },
            onSave = { value ->
                val clean = value.trim().ifBlank { if (isFocus) "WORK" else "BREAK" }.uppercase(Locale.US)
                if (isFocus) focusHeading = clean else breakHeading = clean
                save()
                headingDialogTarget = null
            }
        )
    }

    minutesDialogTarget?.let { target ->
        val (title, currentVal, maxVal) = when (target) {
            "focus" -> Triple("Focus duration (min)", focusMin, 180)
            "short" -> Triple("Short break (min)", shortMin, 60)
            else -> Triple("Long break (min)", longMin, 90)
        }
        PmNumberDialog(
            title = title,
            initial = currentVal,
            maxVal = maxVal,
            onDismiss = { minutesDialogTarget = null },
            onSave = { value ->
                when (target) {
                    "focus" -> focusMin = value
                    "short" -> shortMin = value
                    else -> longMin = value
                }
                save()
                minutesDialogTarget = null
            }
        )
    }
}

@Composable
private fun DurationRow(
    title: String,
    currentMinutes: Int,
    presets: List<Int>,
    onSelect: (Int) -> Unit,
    onCustomClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Text(
                text = "${currentMinutes}m ›",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = PmBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCustomClick()
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { min ->
                PmChip(
                    label = "${min}m",
                    selected = currentMinutes == min,
                    modifier = Modifier.weight(1f)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(min)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF262629))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCustomClick()
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Custom ${title.lowercase(Locale.US)}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
            Text(
                text = "${currentMinutes} min ›",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = PmBlue
            )
        }
    }
}

@Composable
private fun PmChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) PmBlue else PmPill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = if (selected) Color.White else Color(0xFFD0D5DD),
            maxLines = 1
        )
    }
}

@Composable
private fun AccentDotChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(PmPill)
            .border(
                width = if (selected) 1.5.dp else 0.8.dp,
                color = if (selected) color else Color(0xFF3A3A3E),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = Color.White
        )
    }
}

@Composable
private fun PmStepper(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(PmPill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PmTextDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial) }
    val shape = RoundedCornerShape(24.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PmCard)
                .border(1.dp, Color(0xFF2E2E32), shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = Color.White)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF262629))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(14) },
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(PmBlue),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(PmPill)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Cancel", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(PmBlue)
                        .clickable { onSave(text) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun PmNumberDialog(
    title: String,
    initial: Int,
    maxVal: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in 1..maxVal
    val shape = RoundedCornerShape(24.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PmCard)
                .border(1.dp, Color(0xFF2E2E32), shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = Color.White)
                Text("Enter 1 to $maxVal minutes", style = MaterialTheme.typography.bodyMedium, color = PmMuted)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF262629))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(3) },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(PmBlue),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(PmPill)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Cancel", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (valid) PmBlue else PmBlue.copy(alpha = 0.4f))
                        .clickable(enabled = valid) { parsed?.let(onSave) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}
