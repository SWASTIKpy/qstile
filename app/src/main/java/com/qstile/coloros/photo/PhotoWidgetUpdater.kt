package com.qstile.coloros.photo

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.qstile.coloros.PhotoWidgetConfigActivity
import com.qstile.coloros.R
import com.qstile.coloros.widgets.WidgetSizeHelper

/**
 * Crash-proof RemoteViews updater for both Squircle and Circle Photo Widgets.
 * Uses only a FrameLayout + ImageView + Left 35% / Right 65% tap hotspots
 * (zero AdapterViewFlipper / RemoteViewsService) and enforces a strict <= 640 KB bitmap cap.
 */
object PhotoWidgetUpdater {

    const val ACTION_NEXT_PHOTO = "com.qstile.coloros.action.PHOTO_WIDGET_NEXT"
    const val ACTION_PREV_PHOTO = "com.qstile.coloros.action.PHOTO_WIDGET_PREV"
    const val EXTRA_WIDGET_SHAPE = "extra_widget_shape"
    private const val ONE_HOUR_MS = 60L * 60L * 1000L

    fun onUserPresent(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        handleUnlockForProvider(
            context = appContext,
            manager = manager,
            providerClass = SquirclePhotoWidgetProvider::class.java,
            shape = PhotoShape.SQUIRCLE,
            nowMs = nowMs
        )
        handleUnlockForProvider(
            context = appContext,
            manager = manager,
            providerClass = CirclePhotoWidgetProvider::class.java,
            shape = PhotoShape.CIRCLE,
            nowMs = nowMs
        )
    }

    private fun handleUnlockForProvider(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<*>,
        shape: PhotoShape,
        nowMs: Long
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
        for (id in ids) {
            val config = PhotoWidgetPrefs.getConfig(context, id)
            if (config.photoPaths.size <= 1) continue
            val shouldShuffle = when (config.shuffleMode) {
                ShuffleMode.ON_UNLOCK -> true
                ShuffleMode.HOURLY -> nowMs - config.lastShuffleMs >= ONE_HOUR_MS
                ShuffleMode.OFF -> false
            }
            if (shouldShuffle && PhotoWidgetPrefs.stepPhoto(context, id, delta = 1, randomShuffle = true, nowMs = nowMs)) {
                updateWidget(context, manager, id, shape)
            }
        }
    }

    fun updateWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        shape: PhotoShape,
        optionsOverride: Bundle? = null
    ) {
        for (id in widgetIds) {
            PhotoWidgetPrefs.migrateDraftIfNeeded(context, id)
            updateWidget(
                context = context,
                manager = manager,
                appWidgetId = id,
                shape = shape,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
        }
    }

    fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        shape: PhotoShape,
        optionsOverride: Bundle? = null
    ) {
        val defaultW = if (shape == PhotoShape.CIRCLE) 148f else 250f
        val defaultH = 148f

        try {
            PhotoWidgetPrefs.migrateDraftIfNeeded(context, appWidgetId)
            val config = PhotoWidgetPrefs.getConfig(context, appWidgetId)
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = appWidgetId,
                defaultWidthDp = defaultW,
                defaultHeightDp = defaultH,
                optionsOverride = optionsOverride
            )

            val bitmap = PhotoWidgetBitmaps.render(
                context = context,
                shape = shape,
                photoPath = config.activePhotoPath,
                grayscale = config.grayscale,
                frameEnabled = config.frameEnabled,
                widthDp = size.widthDp,
                heightDp = size.heightDp
            )

            val views = RemoteViews(context.packageName, R.layout.widget_photo).apply {
                setImageViewBitmap(R.id.widget_photo_image, bitmap)
                if (config.photoPaths.size >= 2) {
                    setOnClickPendingIntent(
                        R.id.tap_prev,
                        buildStepBroadcast(context, appWidgetId, shape, ACTION_PREV_PHOTO, requestBase = 30_000)
                    )
                    setOnClickPendingIntent(
                        R.id.tap_next,
                        buildStepBroadcast(context, appWidgetId, shape, ACTION_NEXT_PHOTO, requestBase = 20_000)
                    )
                } else {
                    val cfg = buildConfigIntent(context, appWidgetId, shape)
                    setOnClickPendingIntent(R.id.tap_prev, cfg)
                    setOnClickPendingIntent(R.id.tap_next, cfg)
                }
            }
            manager.updateAppWidget(appWidgetId, views)
        } catch (_: Throwable) {
            // Safe fallback card: never let ColorOS Launcher show "An error occurred when loading widget"
            runCatching {
                val fallbackBitmap = PhotoWidgetBitmaps.render(
                    context = context,
                    shape = shape,
                    photoPath = null,
                    grayscale = false,
                    frameEnabled = true,
                    widthDp = defaultW,
                    heightDp = defaultH
                )
                val cfg = buildConfigIntent(context, appWidgetId, shape)
                val fallbackViews = RemoteViews(context.packageName, R.layout.widget_photo).apply {
                    setImageViewBitmap(R.id.widget_photo_image, fallbackBitmap)
                    setOnClickPendingIntent(R.id.tap_prev, cfg)
                    setOnClickPendingIntent(R.id.tap_next, cfg)
                }
                manager.updateAppWidget(appWidgetId, fallbackViews)
            }
        }
    }

    fun resolveShape(context: Context, appWidgetId: Int): PhotoShape {
        val manager = AppWidgetManager.getInstance(context)
        val info = manager.getAppWidgetInfo(appWidgetId)
        return if (info?.provider?.className == CirclePhotoWidgetProvider::class.java.name) {
            PhotoShape.CIRCLE
        } else {
            PhotoShape.SQUIRCLE
        }
    }

    fun requestPinSquircle(context: Context): Boolean =
        requestPin(context, SquirclePhotoWidgetProvider::class.java)

    fun requestPinCircle(context: Context): Boolean =
        requestPin(context, CirclePhotoWidgetProvider::class.java)

    private fun requestPin(context: Context, providerClass: Class<*>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, providerClass), null, null)
    }

    private fun buildConfigIntent(context: Context, appWidgetId: Int, shape: PhotoShape): PendingIntent {
        val intent = Intent(context, PhotoWidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_WIDGET_SHAPE, shape.key)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            10_000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildStepBroadcast(
        context: Context,
        appWidgetId: Int,
        shape: PhotoShape,
        actionName: String,
        requestBase: Int
    ): PendingIntent {
        val receiverClass = if (shape == PhotoShape.CIRCLE) {
            CirclePhotoWidgetProvider::class.java
        } else {
            SquirclePhotoWidgetProvider::class.java
        }
        val intent = Intent(context, receiverClass).apply {
            action = actionName
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestBase + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
