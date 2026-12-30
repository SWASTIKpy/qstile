package com.qstile.coloros

import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.qstile.coloros.ui.components.SettingsActionRow
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import com.qstile.coloros.widgets.DottedTextRenderer
import com.qstile.coloros.widgets.LifeQuoteBitmaps
import com.qstile.coloros.widgets.LifeQuotePrefs
import com.qstile.coloros.widgets.LifeQuoteWidgetUpdater
import com.qstile.coloros.widgets.LifespanSnapshot
import com.qstile.coloros.widgets.QuoteFontStyle
import com.qstile.coloros.widgets.QuoteImagePreset
import com.qstile.coloros.widgets.QuoteWidgetSnapshot
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val OledBg = Color(0xFF000000)
private val CardBg = Color(0xFF1C1C1E)
private val PillBg = Color(0xFF2C2C2E)
private val MutedGray = Color(0xFF8E8E93)
private val AccentBlue = Color(0xFF1B77FF)
private val DateDisplayFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

class LifeQuoteWidgetsActivity : ComponentActivity() {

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
            LifeQuoteWidgetUpdater.refreshAll(this)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            ColorOsSettingsTheme(darkTheme = true) {
                LifeQuoteWidgetsScreen(activity = this, onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LifeQuoteWidgetsScreen(activity: ComponentActivity, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var lifespan by remember { mutableStateOf(LifeQuotePrefs.getLifespanSnapshot(context)) }
    var quote by remember { mutableStateOf(LifeQuotePrefs.getQuoteSnapshot(context)) }
    var photoVersion by remember { mutableIntStateOf(0) }
    var isImportingPhoto by remember { mutableStateOf(false) }
    var showAgeDialog by remember { mutableStateOf(false) }
    var showAddQuoteDialog by remember { mutableStateOf(false) }
    var editingQuoteIndex by remember { mutableStateOf<Int?>(null) }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri == null) {
            Toast.makeText(context, R.string.photo_picker_empty, Toast.LENGTH_SHORT).show()
        } else {
            isImportingPhoto = true
            activity.lifecycleScope.launch(Dispatchers.IO) {
                val error = LifeQuotePrefs.saveCustomPhoto(activity.applicationContext, uri)
                val updated = LifeQuotePrefs.getQuoteSnapshot(activity.applicationContext)
                withContext(Dispatchers.Main) {
                    isImportingPhoto = false
                    if (error == null) {
                        quote = updated
                        photoVersion++
                    } else {
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )

    val fallbackDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handlePickedUri
    )

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lifespan = LifeQuotePrefs.getLifespanSnapshot(context)
                quote = LifeQuotePrefs.getQuoteSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openDatePicker = {
        val current = lifespan.birthDate
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                LifeQuotePrefs.setBirthDate(context, LocalDate.of(year, monthZero + 1, day))
                lifespan = LifeQuotePrefs.getLifespanSnapshot(context)
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    val addText = stringResource(R.string.ui_action_add)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Bar
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CardBg)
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
                    text = stringResource(R.string.life_widgets_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }
        }

        // Live Preview: Quote Widget (Real Photo + Blue Border Fade)
        item(key = "preview_quote") {
            QuoteWidgetPreviewCard(
                snapshot = quote,
                photoVersion = photoVersion
            )
        }

        // Section: Lifespan Settings
        item(key = "lifespan_header") {
            Text(
                text = stringResource(R.string.life_widgets_section_lifespan),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedGray,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "lifespan_card") {
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.06f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openDatePicker()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.life_widgets_birth_date),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PillBg)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = lifespan.birthDate.format(DateDisplayFmt),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = AccentBlue
                        )
                    }
                }
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.life_widgets_expected_age),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StepperPill(label = "−") {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            LifeQuotePrefs.setExpectedDeathAge(context, lifespan.expectedDeathAge - 1)
                            lifespan = LifeQuotePrefs.getLifespanSnapshot(context)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(PillBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color.White.copy(alpha = 0.08f))
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAgeDialog = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${lifespan.expectedDeathAge}y",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = AccentBlue
                            )
                        }
                        StepperPill(label = "+") {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            LifeQuotePrefs.setExpectedDeathAge(context, lifespan.expectedDeathAge + 1)
                            lifespan = LifeQuotePrefs.getLifespanSnapshot(context)
                        }
                    }
                }
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.life_widgets_pin_ttl),
                    subtitle = stringResource(R.string.life_widgets_pin_ttl_desc),
                    trailingText = addText,
                    onClick = {
                        if (!LifeQuoteWidgetUpdater.requestPinTimeToLive(context)) {
                            Toast.makeText(context, R.string.toast_widget_pin_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.life_widgets_pin_ttd),
                    subtitle = stringResource(R.string.life_widgets_pin_ttd_desc),
                    trailingText = addText,
                    onClick = {
                        if (!LifeQuoteWidgetUpdater.requestPinTimeToDie(context)) {
                            Toast.makeText(context, R.string.toast_widget_pin_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.life_widgets_pin_progress),
                    subtitle = stringResource(R.string.life_widgets_pin_progress_desc),
                    trailingText = addText,
                    onClick = {
                        if (!LifeQuoteWidgetUpdater.requestPinLifeProgress(context)) {
                            Toast.makeText(context, R.string.toast_widget_pin_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        // Section: Quote Widget Settings
        item(key = "quote_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.life_widgets_section_quote),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedGray
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AccentBlue)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.2f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAddQuoteDialog = true
                        }
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.quote_add_action),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White
                    )
                }
            }
        }

        // Saved Quotes Grouped Card
        item(key = "saved_quotes_card") {
            SettingsGroupCard {
                if (quote.quotes.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = Color.White.copy(alpha = 0.06f))
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAddQuoteDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.widget_quote_empty_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MutedGray
                        )
                        Text(
                            text = stringResource(R.string.quote_add_action),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = AccentBlue
                        )
                    }
                } else {
                    quote.quotes.forEachIndexed { idx, entry ->
                        val isActive = idx == quote.activeIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color.White.copy(alpha = 0.06f)),
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        LifeQuotePrefs.setActiveQuoteIndex(context, idx)
                                        quote = LifeQuotePrefs.getQuoteSnapshot(context)
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        editingQuoteIndex = idx
                                    }
                                )
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) AccentBlue else Color(0xFF3A3A3E))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp
                                ),
                                color = if (isActive) Color.White else Color(0xFFD1D1D6),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(color = Color.White.copy(alpha = 0.1f))
                                    ) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        LifeQuotePrefs.deleteQuote(context, idx)
                                        quote = LifeQuotePrefs.getQuoteSnapshot(context)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "×",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = MutedGray
                                )
                            }
                        }
                        if (idx < quote.quotes.lastIndex) {
                            SettingsDivider()
                        }
                    }
                }
            }
            if (quote.quotes.isNotEmpty()) {
                Text(
                    text = "Tap a quote to preview it · Hold to edit",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MutedGray.copy(alpha = 0.78f),
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                )
            }
        }

        // Daily Rotation & Font Style Card
        item(key = "quote_rotation_card") {
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.quote_font_style_title),
                    subtitle = stringResource(R.string.quote_font_style_desc),
                    trailingText = quote.fontStyle.label,
                    onClick = {
                        LifeQuotePrefs.cycleQuoteFontStyle(context)
                        quote = LifeQuotePrefs.getQuoteSnapshot(context)
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.quote_rotate_daily_title),
                    subtitle = stringResource(R.string.quote_rotate_daily_desc),
                    checked = quote.rotateDaily,
                    onClick = {
                        LifeQuotePrefs.setRotateDaily(context, !quote.rotateDaily)
                        quote = LifeQuotePrefs.getQuoteSnapshot(context)
                    }
                )
            }
        }

        item(key = "quote_card") {
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.life_widgets_background),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedGray
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PhotoPresetChip(
                            label = stringResource(R.string.life_widgets_preset_gargantua),
                            selected = quote.preset == QuoteImagePreset.GARGANTUA,
                            modifier = Modifier.weight(1f)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            LifeQuotePrefs.setQuotePreset(context, QuoteImagePreset.GARGANTUA)
                            quote = LifeQuotePrefs.getQuoteSnapshot(context)
                            photoVersion++
                        }
                        PhotoPresetChip(
                            label = stringResource(R.string.life_widgets_preset_m87),
                            selected = quote.preset == QuoteImagePreset.M87,
                            modifier = Modifier.weight(1f)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            LifeQuotePrefs.setQuotePreset(context, QuoteImagePreset.M87)
                            quote = LifeQuotePrefs.getQuoteSnapshot(context)
                            photoVersion++
                        }
                        PhotoPresetChip(
                            label = if (isImportingPhoto) "Loading…" else stringResource(R.string.life_widgets_preset_gallery),
                            selected = quote.preset == QuoteImagePreset.CUSTOM,
                            modifier = Modifier.weight(1f)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            try {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            } catch (_: Throwable) {
                                fallbackDocPicker.launch(arrayOf("image/*"))
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.photo_browse_files),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = AccentBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                fallbackDocPicker.launch(arrayOf("image/*"))
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.life_widgets_pin_quote),
                    subtitle = stringResource(R.string.life_widgets_pin_quote_desc),
                    trailingText = addText,
                    onClick = {
                        if (!LifeQuoteWidgetUpdater.requestPinQuote(context)) {
                            Toast.makeText(context, R.string.toast_widget_pin_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    if (showAgeDialog) {
        ExpectedLifespanDialog(
            currentAge = lifespan.expectedDeathAge,
            onDismiss = { showAgeDialog = false },
            onConfirm = { newAge ->
                LifeQuotePrefs.setExpectedDeathAge(context, newAge)
                lifespan = LifeQuotePrefs.getLifespanSnapshot(context)
                showAgeDialog = false
            }
        )
    }

    if (showAddQuoteDialog) {
        QuoteEditorDialog(
            title = "Add quote",
            initialText = "",
            initialAuthor = "",
            onDismiss = { showAddQuoteDialog = false },
            onSave = { newText, newAuthor ->
                LifeQuotePrefs.addQuote(context, newText, newAuthor)
                quote = LifeQuotePrefs.getQuoteSnapshot(context)
                showAddQuoteDialog = false
            }
        )
    }

    editingQuoteIndex?.let { editIdx ->
        val existing = quote.quotes.getOrNull(editIdx)
        if (existing != null) {
            QuoteEditorDialog(
                title = "Edit quote",
                initialText = existing.text,
                initialAuthor = existing.author,
                onDismiss = { editingQuoteIndex = null },
                onSave = { updatedText, updatedAuthor ->
                    LifeQuotePrefs.updateQuote(context, editIdx, updatedText, updatedAuthor, selectAsActive = true)
                    quote = LifeQuotePrefs.getQuoteSnapshot(context)
                    editingQuoteIndex = null
                }
            )
        } else {
            editingQuoteIndex = null
        }
    }
}

@Composable
private fun QuoteEditorDialog(
    title: String,
    initialText: String,
    initialAuthor: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    var author by remember(initialAuthor) { mutableStateOf(initialAuthor) }
    val isValid = text.trim().isNotEmpty()
    val shape = RoundedCornerShape(24.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CardBg)
                .border(width = 1.dp, color = Color(0xFF2E2E32), shape = shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                color = Color.White
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF262629))
                    .border(width = 1.dp, color = Color(0xFF3A3A3E), shape = RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.life_widgets_quote_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MutedGray
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { input -> text = input.take(160) },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(AccentBlue),
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF262629))
                    .border(width = 1.dp, color = Color(0xFF3A3A3E), shape = RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                if (author.isEmpty()) {
                    Text(
                        text = stringResource(R.string.quote_author_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedGray
                    )
                }
                BasicTextField(
                    value = author,
                    onValueChange = { input -> author = input.take(40) },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(AccentBlue),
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
                        .background(PillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.08f)),
                            onClick = onDismiss
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isValid) AccentBlue else AccentBlue.copy(alpha = 0.4f))
                        .clickable(
                            enabled = isValid,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.16f))
                        ) {
                            onSave(text.trim(), author.trim())
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpectedLifespanDialog(
    currentAge: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var text by remember(currentAge) { mutableStateOf(currentAge.toString()) }
    val parsed = text.toIntOrNull()
    val isValid = parsed != null && parsed in LifeQuotePrefs.MIN_DEATH_AGE..LifeQuotePrefs.MAX_DEATH_AGE
    val shape = RoundedCornerShape(24.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CardBg)
                .border(width = 1.dp, color = Color(0xFF2E2E32), shape = shape)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.life_widgets_expected_age),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = Color.White
                )
                Text(
                    text = "Enter an age between ${LifeQuotePrefs.MIN_DEATH_AGE} and ${LifeQuotePrefs.MAX_DEATH_AGE}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedGray
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF262629))
                    .border(
                        width = 1.dp,
                        color = if (isValid || text.isEmpty()) Color(0xFF3A3A3E) else Color(0xFFE5283B),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isDigit() }.take(3)
                    },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(AccentBlue),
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
                        .background(PillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.08f)),
                            onClick = onDismiss
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isValid) AccentBlue else AccentBlue.copy(alpha = 0.4f))
                        .clickable(
                            enabled = isValid,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.16f))
                        ) {
                            parsed?.let(onConfirm)
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun QuoteWidgetPreviewCard(
    snapshot: QuoteWidgetSnapshot,
    photoVersion: Int
) {
    val context = LocalContext.current
    val photoBitmap = remember(snapshot.preset, snapshot.customPhotoPath, photoVersion) {
        LifeQuoteBitmaps.renderQuotePhotoBitmap(
            context = context,
            preset = snapshot.preset,
            customPhotoPath = snapshot.customPhotoPath
        ).asImageBitmap()
    }
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(cardShape)
            .border(width = 1.dp, color = Color(0x14FFFFFF), shape = cardShape)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF1B2A42), Color(0xFF0D0F15)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        }

        // Real photo + navy tint + multi-directional alpha fade strictly inside 1dp border
        Image(
            bitmap = photoBitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        )

        // Bottom-left cinematic editorial composition with active font & subtle opening quote mark
        val dottedBitmap = remember(snapshot.fontStyle, snapshot.quoteText) {
            if (snapshot.fontStyle == QuoteFontStyle.NOTHING_DOTTED) {
                DottedTextRenderer.render(context = context, text = snapshot.quoteText, maxWidthDp = 220f, maxLines = 4)
                    ?.asImageBitmap()
            } else {
                null
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, top = 14.dp, end = 18.dp, bottom = 20.dp)
        ) {
            Column(modifier = Modifier.weight(0.78f)) {
                Text(
                    text = "“",
                    fontFamily = FontFamily.Serif,
                    fontSize = 26.sp,
                    color = Color(0x66FFFFFF),
                    modifier = Modifier.height(20.dp)
                )
                if (snapshot.fontStyle == QuoteFontStyle.NOTHING_DOTTED && dottedBitmap != null) {
                    Image(
                        bitmap = dottedBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                } else {
                    val textStyle = when (snapshot.fontStyle) {
                        QuoteFontStyle.EDITORIAL_SERIF -> TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            color = Color(0xFFF5F5F7)
                        )
                        QuoteFontStyle.MODERN_THIN -> TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Light,
                            fontSize = 19.sp,
                            lineHeight = 23.sp,
                            color = Color(0xFFF5F5F7)
                        )
                        QuoteFontStyle.MINIMAL_MONO -> TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFFE5E5EA)
                        )
                        QuoteFontStyle.NOTHING_DOTTED -> TextStyle.Default
                    }
                    Text(
                        text = snapshot.quoteText,
                        style = textStyle,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (snapshot.quoteAuthor.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "— ${snapshot.quoteAuthor}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Light,
                        color = Color(0x99FFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.weight(0.22f))
        }

        // Discreet top-right gear indicator matching widget
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0x1A000000)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_quote_gear),
                contentDescription = null,
                tint = Color(0x61FFFFFF),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun StepperPill(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(PillBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.08f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
    }
}

@Composable
private fun PhotoPresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) AccentBlue else PillBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = if (selected) Color.White else Color(0xFFD0D5DD),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
