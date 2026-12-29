package com.qstile.coloros

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qstile.coloros.away.AwayTimeSummary
import com.qstile.coloros.away.AwayTimeTracker
import com.qstile.coloros.away.AwayTimeWidgetUpdater
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private val OledBlack = Color(0xFF000000)
private val CardCharcoal = Color(0xFF1C1C1E)
private val TimePillSurface = Color(0xFF2C2C2E)
private val GuideLineColor = Color(0xFF3A3A3C)
private val MutedText = Color(0xFF8E8E93)
private val ColorOsBlue = Color(0xFF1B77FF)
private val DayLabelFmt = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

class AwayTimeActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Support launching as a Home Screen widget configuration / reconfiguration screen
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
            AwayTimeWidgetUpdater.refreshAll(this)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            ColorOsSettingsTheme(darkTheme = true) {
                AwayTimeScreen(
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
private fun AwayTimeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var summary by remember { mutableStateOf(AwayTimeTracker.getSummary(context)) }
    var selectedIndex by remember { mutableIntStateOf(6) } // Default to Today (index 6)

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                summary = AwayTimeTracker.getSummary(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun pickTime(initialMinutes: Int, onPicked: (Int) -> Unit) {
        val initHour = (initialMinutes / 60) % 24
        val initMin = initialMinutes % 60
        TimePickerDialog(
            context,
            android.R.style.Theme_DeviceDefault_Dialog_Alert,
            { _, hourOfDay, minute ->
                onPicked(hourOfDay * 60 + minute)
                summary = AwayTimeTracker.getSummary(context)
            },
            initHour,
            initMin,
            true
        ).show()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Bar: circular #1C1C1E back button + "Away Time" title
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CardCharcoal)
                        .border(
                            width = 0.8.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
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
                    text = stringResource(R.string.away_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }
        }

        // Card 1 — Weekly Away Time & Interactive 7-Day Dotted Graph
        item(key = "weekly_card") {
            WeeklyAwayGraphCard(
                summary = summary,
                selectedIndex = selectedIndex,
                onSelectDay = { idx ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedIndex = idx
                }
            )
        }

        // Card 2 — Active Hours
        item(key = "active_hours_header") {
            Text(
                text = stringResource(R.string.away_active_hours),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "active_hours_card") {
            SettingsGroupCard {
                ActiveHourRow(
                    title = stringResource(R.string.away_day_starts_at),
                    timeText = AwayTimeTracker.formatTimeMinutes(summary.dayStartMinutes),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pickTime(summary.dayStartMinutes) { newStart ->
                            AwayTimeTracker.setActiveHours(
                                context = context,
                                startMinutes = newStart,
                                endMinutes = summary.dayEndMinutes
                            )
                        }
                    }
                )
                SettingsDivider()
                ActiveHourRow(
                    title = stringResource(R.string.away_day_ends_at),
                    timeText = AwayTimeTracker.formatTimeMinutes(summary.dayEndMinutes),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pickTime(summary.dayEndMinutes) { newEnd ->
                            AwayTimeTracker.setActiveHours(
                                context = context,
                                startMinutes = summary.dayStartMinutes,
                                endMinutes = newEnd
                            )
                        }
                    }
                )
            }
        }

        // Card 3 — Indicator Needle Mode Toggle
        item(key = "needle_mode_header") {
            Text(
                text = stringResource(R.string.away_needle_section),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "needle_mode_card") {
            SettingsGroupCard {
                SettingsToggleRow(
                    title = stringResource(R.string.away_needle_time_title),
                    subtitle = stringResource(
                        if (summary.needleShowsCurrentTime) {
                            R.string.away_needle_time_desc_on
                        } else {
                            R.string.away_needle_time_desc_off
                        }
                    ),
                    checked = summary.needleShowsCurrentTime,
                    onClick = {
                        AwayTimeTracker.setNeedleShowsCurrentTime(
                            context = context,
                            showCurrentTime = !summary.needleShowsCurrentTime
                        )
                        summary = AwayTimeTracker.getSummary(context)
                    }
                )
            }
        }

        // Privacy Footer
        item(key = "privacy_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_info_circle),
                    contentDescription = null,
                    tint = MutedText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.away_privacy_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )
            }
        }
    }
}

@Composable
private fun WeeklyAwayGraphCard(
    summary: AwayTimeSummary,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val safeSelected = selectedIndex.coerceIn(0, (summary.last7Days.size - 1).coerceAtLeast(0))
    val selectedEntry = summary.last7Days.getOrNull(safeSelected)
    val isSelectedToday = safeSelected == summary.last7Days.lastIndex
    val rangeText = if (summary.last7Days.isNotEmpty()) {
        AwayTimeTracker.formatDateRange(
            summary.last7Days.first().date,
            summary.last7Days.last().date
        )
    } else {
        ""
    }

        // Subtle ColorOS 17 Living Flow dark card with Brand of Sacrifice crimson mark
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1D2434),
                            Color(0xFF151922),
                            Color(0xFF121318)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x363278FF), Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.12f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.16f, h * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x28E5283B), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.08f),
                        radius = w * 0.42f
                    ),
                    radius = w * 0.42f,
                    center = Offset(w * 0.92f, h * 0.08f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.away_weekly_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFA0A8B8)
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_brand_of_sacrifice),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = AwayTimeTracker.formatWeekly(summary.weeklyTotalMs),
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.8).sp
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = rangeText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Today's segmented Living Flow bar + crisp white Away Time progress needle
                TodaySegmentedBarPreview(summary = summary)

                Spacer(modifier = Modifier.height(14.dp))

                // Full-width frosted Day average pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 0.6.dp,
                            color = Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_sun_circle),
                        contentDescription = null,
                        tint = Color(0xFFA0A8B8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.away_day_average),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFA0A8B8),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = AwayTimeTracker.formatSpaced(summary.dailyAverageMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Selected day readout
                if (selectedEntry != null) {
                    val dayLabel = if (isSelectedToday) {
                        stringResource(R.string.away_today)
                    } else {
                        selectedEntry.date.format(DayLabelFmt)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelectedToday) Color.White else MutedText
                        )
                        Text(
                            text = AwayTimeTracker.formatCompact(selectedEntry.awayMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFF5EB2FF)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Interactive 7-day vertical dotted column graph
                val days = summary.last7Days
                val maxMs = max(days.maxOfOrNull { it.awayMs } ?: 0L, 60_000L * 60L).toFloat()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                    ) {
                        if (days.isEmpty()) return@Canvas
                        val colWidth = size.width / days.size
                        val topPad = 12.dp.toPx()
                        val bottomPad = 10.dp.toPx()
                        val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)

                        days.forEachIndexed { index, entry ->
                            val cx = colWidth * index + colWidth / 2f
                            val isToday = index == days.lastIndex
                            val isSelected = index == safeSelected

                            drawLine(
                                color = if (isSelected) ColorOsBlue.copy(alpha = 0.55f) else GuideLineColor,
                                start = Offset(cx, topPad),
                                end = Offset(cx, size.height - bottomPad),
                                strokeWidth = if (isSelected) 1.5.dp.toPx() else 1.2.dp.toPx(),
                                pathEffect = dash
                            )

                            if (entry.awayMs > 0L) {
                                val fraction = (entry.awayMs.toFloat() / maxMs).coerceIn(0.06f, 1f)
                                val cy = (size.height - bottomPad - 4.dp.toPx()) -
                                    (plotHeight - 8.dp.toPx()) * fraction
                                if (isToday || isSelected) {
                                    drawCircle(
                                        color = Color(0xFF3E9AFF).copy(alpha = 0.34f),
                                        radius = 9.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                }
                                drawCircle(
                                    color = if (isToday || isSelected) Color(0xFF5EB2FF) else ColorOsBlue,
                                    radius = if (isSelected) 4.8.dp.toPx() else 4.dp.toPx(),
                                    center = Offset(cx, cy)
                                )
                            } else if (isSelected) {
                                drawCircle(
                                    color = GuideLineColor,
                                    radius = 3.dp.toPx(),
                                    center = Offset(cx, size.height - bottomPad - 4.dp.toPx())
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        days.forEachIndexed { index, entry ->
                            val isToday = index == days.lastIndex
                            val isSelected = index == safeSelected
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectDay(index) },
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Text(
                                    text = entry.date.dayOfMonth.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = when {
                                        isToday || isSelected -> FontWeight.Bold
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isSelected -> Color(0xFF5EB2FF)
                                        isToday -> Color.White
                                        else -> MutedText
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Luminous top-lit hairline border over the Living Flow card
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 0.8.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF424A5E),
                                Color(0xFF23262E)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
            )
        }
    }

@Composable
private fun TodaySegmentedBarPreview(summary: AwayTimeSummary) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            val w = size.width
            val barHeight = 24.dp.toPx()
            val radius = 7.dp.toPx()
            val trackCorner = androidx.compose.ui.geometry.CornerRadius(radius, radius)

        val clipPath = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = w,
                    bottom = barHeight,
                    cornerRadius = trackCorner
                )
            )
        }
        drawRoundRect(
            color = Color(0xFF282C35),
            topLeft = Offset.Zero,
            size = androidx.compose.ui.geometry.Size(w, barHeight),
            cornerRadius = trackCorner
        )

        val flowBrush = Brush.linearGradient(
            colors = listOf(Color(0xFF63B4FF), Color(0xFF2483FF), Color(0xFF145CE0)),
            start = Offset.Zero,
            end = Offset(w, barHeight)
        )
        val segCorner = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
        val minSegW = 3.dp.toPx()

        drawContext.canvas.save()
        drawContext.canvas.clipPath(clipPath)
        if (summary.todaySegments.isNotEmpty()) {
            for (seg in summary.todaySegments) {
                val left = seg.startFraction.coerceIn(0f, 1f) * w
                val right = max(left + minSegW, seg.endFraction.coerceIn(0f, 1f) * w).coerceAtMost(w)
                drawRoundRect(
                    brush = flowBrush,
                    topLeft = Offset(left, 0f),
                    size = androidx.compose.ui.geometry.Size(right - left, barHeight),
                    cornerRadius = segCorner
                )
            }
        } else if (summary.todayRatio > 0f) {
            val fillW = max(minSegW * 2f, summary.todayRatio * w).coerceAtMost(w)
            drawRoundRect(
                brush = flowBrush,
                topLeft = Offset.Zero,
                size = androidx.compose.ui.geometry.Size(fillW, barHeight),
                cornerRadius = segCorner
            )
        }
        drawContext.canvas.restore()

            // Thin white vertical indicator needle bound to user's selected mode
            // (Away Time progress or current time of day)
            val needleProgress = summary.needleProgressRatio
            val needleStroke = 1.6.dp.toPx()
            val halfStroke = needleStroke / 2f
            val indX = (needleProgress * w).coerceIn(halfStroke, (w - halfStroke).coerceAtLeast(halfStroke))
            drawLine(
                color = Color.White,
                start = Offset(indX, barHeight + 6.dp.toPx()),
                end = Offset(indX, size.height),
                strokeWidth = needleStroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ActiveHourRow(
    title: String,
    timeText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.06f)),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(TimePillSurface)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp
                ),
                color = ColorOsBlue
            )
        }
    }
}
