package com.qstile.coloros

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.qstile.coloros.photo.PhotoShape
import com.qstile.coloros.photo.PhotoWidgetBitmaps
import com.qstile.coloros.photo.PhotoWidgetPrefs
import com.qstile.coloros.photo.PhotoWidgetUpdater
import com.qstile.coloros.photo.ShuffleMode
import com.qstile.coloros.ui.components.SettingsDivider
import com.qstile.coloros.ui.components.SettingsGroupCard
import com.qstile.coloros.ui.components.SettingsToggleRow
import com.qstile.coloros.ui.theme.ColorOsSettingsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val OledBlack = Color(0xFF000000)
private val CardBg = Color(0xFF1C1C1E)
private val MutedText = Color(0xFF8E8E93)
private val AccentBlue = Color(0xFF1B77FF)

class PhotoWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var shape: PhotoShape = PhotoShape.SQUIRCLE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appWidgetId = savedInstanceState?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val explicitShape = savedInstanceState?.getString(PhotoWidgetUpdater.EXTRA_WIDGET_SHAPE)
            ?: intent?.getStringExtra(PhotoWidgetUpdater.EXTRA_WIDGET_SHAPE)
        shape = if (!explicitShape.isNullOrBlank()) {
            PhotoShape.fromKey(explicitShape)
        } else if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            PhotoWidgetUpdater.resolveShape(this, appWidgetId)
        } else {
            PhotoShape.SQUIRCLE
        }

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
                PhotoWidgetConfigScreen(
                    activity = this,
                    appWidgetId = appWidgetId,
                    shape = shape,
                    onBack = { finish() },
                    onPrimaryAction = {
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val manager = AppWidgetManager.getInstance(this)
                            PhotoWidgetUpdater.updateWidget(this, manager, appWidgetId, shape)
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            )
                            finish()
                        } else {
                            val pinned = if (shape == PhotoShape.CIRCLE) {
                                PhotoWidgetUpdater.requestPinCircle(this)
                            } else {
                                PhotoWidgetUpdater.requestPinSquircle(this)
                            }
                            if (!pinned) {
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
        outState.putString(PhotoWidgetUpdater.EXTRA_WIDGET_SHAPE, shape.key)
    }
}

@Composable
private fun PhotoWidgetConfigScreen(
    activity: ComponentActivity,
    appWidgetId: Int,
    shape: PhotoShape,
    onBack: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val isDraftMode = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
    val storageKey = remember(appWidgetId) { PhotoWidgetPrefs.storageKeyFor(appWidgetId) }
    val initial = remember(storageKey) { PhotoWidgetPrefs.getConfigByKey(context, storageKey, appWidgetId) }

    var savedPhotoPaths by remember { mutableStateOf(initial.photoPaths) }
    var shuffleMode by remember { mutableStateOf(initial.shuffleMode) }
    var grayscale by remember { mutableStateOf(initial.grayscale) }
    var frameEnabled by remember { mutableStateOf(initial.frameEnabled) }
    var isImporting by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // Reload from disk/prefs when returning from picker or if Activity was recreated
    DisposableEffect(lifecycleOwner, storageKey) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val latest = PhotoWidgetPrefs.getConfigByKey(context, storageKey, appWidgetId)
                savedPhotoPaths = latest.photoPaths
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val persistOptions: (ShuffleMode, Boolean, Boolean) -> Unit = { s, g, f ->
        PhotoWidgetPrefs.saveDisplayOptions(context, storageKey, s, g, f)
        if (!isDraftMode) {
            val manager = AppWidgetManager.getInstance(context)
            PhotoWidgetUpdater.updateWidget(context, manager, appWidgetId, shape)
        }
    }

    // Use Activity lifecycleScope (NOT Composable scope) so disk copy never cancels on recomposition
    val handlePickedUris: (List<Uri>) -> Unit = { uris ->
        if (uris.isEmpty()) {
            Toast.makeText(context, R.string.photo_picker_empty, Toast.LENGTH_SHORT).show()
        } else {
            isImporting = true
            activity.lifecycleScope.launch(Dispatchers.IO) {
                val result = PhotoWidgetPrefs.importPhotos(
                    context = activity.applicationContext,
                    storageKey = storageKey,
                    uris = uris
                )
                val reloaded = PhotoWidgetPrefs.getConfigByKey(
                    context = activity.applicationContext,
                    storageKey = storageKey,
                    appWidgetId = appWidgetId
                )
                withContext(Dispatchers.Main) {
                    savedPhotoPaths = reloaded.photoPaths
                    refreshTick++
                    isImporting = false
                    if (result.firstError != null) {
                        Toast.makeText(context, result.firstError, Toast.LENGTH_SHORT).show()
                    } else if (result.addedPaths.isEmpty()) {
                        Toast.makeText(context, R.string.photo_import_failed, Toast.LENGTH_SHORT).show()
                    }
                    if (!isDraftMode) {
                        val manager = AppWidgetManager.getInstance(activity.applicationContext)
                        PhotoWidgetUpdater.updateWidget(activity.applicationContext, manager, appWidgetId, shape)
                    }
                }
            }
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
        onResult = handlePickedUris
    )

    val fallbackDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = handlePickedUris
    )

    val previewBitmap = remember(savedPhotoPaths, grayscale, frameEnabled, shape, refreshTick) {
        val activePath = savedPhotoPaths.firstOrNull()
        val wDp = if (shape == PhotoShape.CIRCLE) 164f else 260f
        val hDp = 164f
        PhotoWidgetBitmaps.render(
            context = context,
            shape = shape,
            photoPath = activePath,
            grayscale = grayscale,
            frameEnabled = frameEnabled,
            widthDp = wDp,
            heightDp = hDp
        ).asImageBitmap()
    }

    val shuffleSubtitle = when (shuffleMode) {
        ShuffleMode.OFF -> stringResource(R.string.photo_shuffle_off)
        ShuffleMode.ON_UNLOCK -> stringResource(R.string.photo_shuffle_on_unlock)
        ShuffleMode.HOURLY -> stringResource(R.string.photo_shuffle_hourly)
    }

    val primaryButtonLabel = stringResource(
        if (isDraftMode) R.string.photo_config_pin else R.string.photo_config_save
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top bar: Back circle + "Photo" + Save / Pin pill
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
                        .background(CardBg)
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
                    text = stringResource(R.string.photo_config_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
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
                            persistOptions(shuffleMode, grayscale, frameEnabled)
                            onPrimaryAction()
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = primaryButtonLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }

        // Live Interactive Preview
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
                    modifier = Modifier
                        .height(164.dp)
                        .width(if (shape == PhotoShape.CIRCLE) 164.dp else 260.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (savedPhotoPaths.isEmpty() && !isImporting) {
                                multiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                )
            }
        }

        // Section 1 — Photo selection
        item(key = "photo_selection_header") {
            Text(
                text = stringResource(R.string.photo_section_selection),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }

        item(key = "photo_selection_card") {
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            enabled = !isImporting,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.06f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            multiPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isImporting) {
                                stringResource(R.string.photo_importing)
                            } else {
                                stringResource(R.string.photo_add_action)
                            },
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = AccentBlue
                        )
                        if (savedPhotoPaths.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${savedPhotoPaths.size} selected",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedText
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                SettingsDivider()

                // Fallback file-provider picker for OEM gallery quirks
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            enabled = !isImporting,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White.copy(alpha = 0.06f))
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            fallbackDocPicker.launch(arrayOf("image/*"))
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.photo_browse_files),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(15.dp)
                    )
                }

                if (savedPhotoPaths.isNotEmpty()) {
                    SettingsDivider()
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items = savedPhotoPaths, key = { it }) { path ->
                            PhotoThumbnailTile(
                                path = path,
                                onRemove = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    PhotoWidgetPrefs.removePhoto(context, storageKey, path)
                                    savedPhotoPaths = PhotoWidgetPrefs.getConfigByKey(
                                        context,
                                        storageKey,
                                        appWidgetId
                                    ).photoPaths
                                    refreshTick++
                                    if (!isDraftMode) {
                                        PhotoWidgetUpdater.updateWidget(
                                            context,
                                            AppWidgetManager.getInstance(context),
                                            appWidgetId,
                                            shape
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Section 2 — Display options
        item(key = "display_options_header") {
            Text(
                text = stringResource(R.string.photo_section_display),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }

        item(key = "display_options_card") {
            SettingsGroupCard {
                SettingsToggleRow(
                    title = stringResource(R.string.photo_opt_shuffle_title),
                    subtitle = shuffleSubtitle,
                    checked = shuffleMode != ShuffleMode.OFF,
                    onClick = {
                        val next = shuffleMode.next()
                        shuffleMode = next
                        persistOptions(next, grayscale, frameEnabled)
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.photo_opt_grayscale_title),
                    subtitle = stringResource(R.string.photo_opt_grayscale_desc),
                    checked = grayscale,
                    onClick = {
                        val next = !grayscale
                        grayscale = next
                        persistOptions(shuffleMode, next, frameEnabled)
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.photo_opt_frame_title),
                    subtitle = stringResource(R.string.photo_opt_frame_desc),
                    checked = frameEnabled,
                    onClick = {
                        val next = !frameEnabled
                        frameEnabled = next
                        persistOptions(shuffleMode, grayscale, next)
                    }
                )
            }
        }

        // Footer hint
        item(key = "footer_hint") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_info_circle),
                    contentDescription = null,
                    tint = MutedText,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp)
                )
                Text(
                    text = stringResource(R.string.photo_footer_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )
            }
        }
    }
}

@Composable
private fun PhotoThumbnailTile(
    path: String,
    onRemove: () -> Unit
) {
    val thumbBitmap = remember(path) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }

    Box(modifier = Modifier.size(64.dp)) {
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2C2C2E))
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                    onClick = onRemove
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "×",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 13.sp
            )
        }
    }
}
