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
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import com.qstile.coloros.water.WaterPrefs
import com.qstile.coloros.water.WaterSnapshot
import com.qstile.coloros.water.WaterUnit
import com.qstile.coloros.water.WaterWidgetUpdater
import kotlin.math.max

private val WtBg = Color(0xFF000000)
private val WtCard = Color(0xFF1C1C1E)
private val WtPill = Color(0xFF2C2C2E)
private val WtMuted = Color(0xFF8E8E93)
private val WtBlue = Color(0xFF1B77FF)

private val GOAL_PRESETS = listOf(2000, 2500, 3000, 3500)
private val GLASS_PRESETS = listOf(200, 250, 300, 500, 1000)

class WaterConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
            WaterWidgetUpdater.refreshAll(this)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            ColorOsSettingsTheme(darkTheme = true) {
                WaterConfigScreen(
                    isConfiguring = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                    onBack = { finish() },
                    onPrimary = {
                        WaterWidgetUpdater.refreshAll(this)
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            )
                            finish()
                        } else {
                            if (!WaterWidgetUpdater.requestPin(this)) {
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
}

@Composable
private fun WaterConfigScreen(
    isConfiguring: Boolean,
    onBack: () -> Unit,
    onPrimary: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var snapshot by remember { mutableStateOf(WaterPrefs.getSnapshot(context)) }
    var showCustomGoal by remember { mutableStateOf(false) }
    var showCustomGlass by remember { mutableStateOf(false) }

    val refresh: () -> Unit = {
        snapshot = WaterPrefs.getSnapshot(context)
        WaterWidgetUpdater.refreshAll(context)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WtBg)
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
                        .background(WtCard)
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
                    text = stringResource(R.string.water_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(WtBlue)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.2f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrimary()
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(
                            if (isConfiguring) R.string.photo_config_save else R.string.photo_config_pin
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }

        // Last 7 days summary chart card
        item(key = "weekly_card") {
            WaterWeeklyCard(snapshot = snapshot)
        }

        // Section: Daily Goal
        item(key = "goal_header") {
            Text(
                text = stringResource(R.string.water_section_goal),
                style = MaterialTheme.typography.bodyMedium,
                color = WtMuted,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }

        item(key = "goal_card") {
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GOAL_PRESETS.forEach { preset ->
                            WaterPresetChip(
                                label = "${preset}",
                                selected = snapshot.dailyGoalMl == preset,
                                modifier = Modifier.weight(1f)
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                WaterPrefs.setDailyGoalMl(context, preset)
                                refresh()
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
                                showCustomGoal = true
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom daily goal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${snapshot.dailyGoalMl} ml ›",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = WtBlue
                        )
                    }
                }
            }
        }

        // Section: Glass Size & Behavior
        item(key = "glass_header") {
            Text(
                text = stringResource(R.string.water_section_options),
                style = MaterialTheme.typography.bodyMedium,
                color = WtMuted,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "options_card") {
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.water_opt_glass_size),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GLASS_PRESETS.forEach { preset ->
                            WaterPresetChip(
                                label = if (preset == 1000) "1 L" else "${preset} ml",
                                selected = snapshot.glassSizeMl == preset,
                                modifier = Modifier.weight(1f)
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                WaterPrefs.setGlassSizeMl(context, preset)
                                refresh()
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
                                showCustomGlass = true
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom glass size",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Text(
                            text = if (snapshot.glassSizeMl == 1000) "1 L ›" else "${snapshot.glassSizeMl} ml ›",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = WtBlue
                        )
                    }
                }
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.water_opt_reset_undo),
                    subtitle = if (snapshot.resetSubtractsOne) {
                        "Tap ↺ to subtract one glass"
                    } else {
                        "Tap ↺ to reset today back to 0"
                    },
                    checked = snapshot.resetSubtractsOne,
                    onClick = {
                        WaterPrefs.setResetSubtractsOne(context, !snapshot.resetSubtractsOne)
                        refresh()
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
                        text = stringResource(R.string.water_opt_unit),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WaterPresetChip(
                            label = "ML",
                            selected = snapshot.unit == WaterUnit.ML,
                            modifier = Modifier.width(64.dp)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            WaterPrefs.setUnit(context, WaterUnit.ML)
                            refresh()
                        }
                        WaterPresetChip(
                            label = "OZ",
                            selected = snapshot.unit == WaterUnit.OZ,
                            modifier = Modifier.width(64.dp)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            WaterPrefs.setUnit(context, WaterUnit.OZ)
                            refresh()
                        }
                    }
                }
            }
        }
    }

    if (showCustomGoal) {
        CustomGoalDialog(
            title = "Custom daily goal (ml)",
            subtitle = "Enter a goal between 500 and 10000 ml",
            currentValue = snapshot.dailyGoalMl,
            minValue = 500,
            maxValue = 10_000,
            onDismiss = { showCustomGoal = false },
            onSave = { goal ->
                WaterPrefs.setDailyGoalMl(context, goal)
                refresh()
                showCustomGoal = false
            }
        )
    }

    if (showCustomGlass) {
        CustomGoalDialog(
            title = "Custom glass size (ml)",
            subtitle = "Enter a size between 50 and 2000 ml",
            currentValue = snapshot.glassSizeMl,
            minValue = 50,
            maxValue = 2_000,
            onDismiss = { showCustomGlass = false },
            onSave = { glassMl ->
                WaterPrefs.setGlassSizeMl(context, glassMl)
                refresh()
                showCustomGlass = false
            }
        )
    }
}

@Composable
private fun WaterWeeklyCard(snapshot: WaterSnapshot) {
    val days = snapshot.last7Days
    val maxMl = max(snapshot.dailyGoalMl, days.maxOfOrNull { it.intakeMl } ?: 2000).toFloat()
    val cardShape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(WtCard)
            .border(width = 0.8.dp, color = Color(0xFF2E2E32), shape = cardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "Last 7 days",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WtMuted
                )
                Text(
                    text = "${snapshot.todayHeadline()} ${snapshot.todayUnitCaption()}",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "Goal ${snapshot.formatValue(snapshot.dailyGoalMl)} ${snapshot.unit.key}",
                style = MaterialTheme.typography.bodyMedium,
                color = WtBlue
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            if (days.isEmpty()) return@Canvas
            val colW = size.width / days.size
            val barW = (colW * 0.44f).coerceAtMost(24.dp.toPx())
            val maxBarH = size.height - 8.dp.toPx()

            days.forEachIndexed { idx, entry ->
                val left = colW * idx + (colW - barW) / 2f
                drawRoundRect(
                    color = Color(0xFF2C2C2E),
                    topLeft = Offset(left, 4.dp.toPx()),
                    size = Size(barW, maxBarH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                val ratio = (entry.intakeMl / maxMl).coerceIn(0f, 1f)
                if (ratio > 0.01f) {
                    val fillH = (maxBarH * ratio).coerceAtLeast(barW * 0.6f)
                    drawRoundRect(
                        color = if (idx == days.lastIndex) WtBlue else Color(0xFF4C8DFF),
                        topLeft = Offset(left, 4.dp.toPx() + maxBarH - fillH),
                        size = Size(barW, fillH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEachIndexed { idx, entry ->
                Text(
                    text = entry.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (idx == days.lastIndex) Color.White else WtMuted,
                    fontWeight = if (idx == days.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WaterPresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) WtBlue else WtPill)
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
private fun CustomGoalDialog(
    title: String,
    subtitle: String,
    currentValue: Int,
    minValue: Int,
    maxValue: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember(currentValue) { mutableStateOf(currentValue.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in minValue..maxValue
    val shape = RoundedCornerShape(24.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(WtCard)
                .border(width = 1.dp, color = Color(0xFF2E2E32), shape = shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WtMuted
                )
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
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(5) },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(WtBlue),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        .background(WtPill)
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
                        .background(if (valid) WtBlue else WtBlue.copy(alpha = 0.4f))
                        .clickable(enabled = valid) { parsed?.let(onSave) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Save", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
