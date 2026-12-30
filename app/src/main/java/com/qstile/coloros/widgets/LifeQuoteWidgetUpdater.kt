package com.qstile.coloros.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import com.qstile.coloros.LifeQuoteWidgetsActivity
import com.qstile.coloros.R

object LifeQuoteWidgetUpdater {

    const val ACTION_NEXT_QUOTE = "com.qstile.coloros.action.QUOTE_NEXT"

    internal data class QuoteTextSizing(
        val textSizeSp: Float,
        val markSizeSp: Float,
        val maxLines: Int
    )

    internal fun getQuoteWidgetSizeDp(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        optionsOverride: Bundle? = null
    ): WidgetSizeDp {
        val options = optionsOverride ?: manager.getAppWidgetOptions(appWidgetId)
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)

        // Android 12+ / ColorOS 17 launchers may report live grid sizes via OPTION_APPWIDGET_SIZES.
        val portraitFromSizes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            sizes?.maxByOrNull { it.height }
        } else {
            null
        }

        val widthDp = portraitFromSizes?.width?.takeIf { it > 0f }
            ?: minW.takeIf { it > 0 }?.toFloat()
            ?: 300f
        val heightDp = portraitFromSizes?.height?.takeIf { it > 0f }
            ?: maxH.takeIf { it > 0 }?.toFloat()
            ?: minH.takeIf { it > 0 }?.toFloat()
            ?: 150f

        Log.d(
            "QuoteWidget",
            "id=$appWidgetId size=${widthDp}x${heightDp}dp (minW=$minW maxH=$maxH minH=$minH hasSizes=${portraitFromSizes != null})"
        )
        return WidgetSizeDp(widthDp = widthDp, heightDp = heightDp)
    }

    internal fun computeQuoteTextSizing(
        text: String,
        fontStyle: QuoteFontStyle,
        widthDp: Float,
        heightDp: Float
    ): QuoteTextSizing {
        val areaSqrt = kotlin.math.sqrt((widthDp * heightDp).toFloat())
        val sizeScale = (areaSqrt / 212f).coerceIn(0.95f, 2.15f)
        val len = text.trim().length
        val baseSp = when {
            len < 40 -> 24f
            len <= 90 -> 20f
            len <= 160 -> 17f
            else -> 14.5f
        }
        val finalSp = (baseSp * sizeScale).let {
            if (fontStyle == QuoteFontStyle.MINIMAL_MONO) it * 0.80f else it
        }.coerceIn(13f, 40f)
        val maxLines = if (heightDp >= 210f) 14 else 8
        return QuoteTextSizing(
            textSizeSp = finalSp,
            markSizeSp = (finalSp * 1.3f).coerceAtLeast(18f),
            maxLines = maxLines
        )
    }

    fun refreshAll(context: Context) {
        refreshLifespanWidgets(context)
        refreshQuoteWidgets(context)
    }

    fun refreshLifespanWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val ttlIds = manager.getAppWidgetIds(
            ComponentName(appContext, TimeToLiveWidgetProvider::class.java)
        )
        if (ttlIds.isNotEmpty()) {
            updateTimeToLiveWidgets(appContext, manager, ttlIds)
        }

        val ttdIds = manager.getAppWidgetIds(
            ComponentName(appContext, TimeToDieWidgetProvider::class.java)
        )
        if (ttdIds.isNotEmpty()) {
            updateTimeToDieWidgets(appContext, manager, ttdIds)
        }

        val progressIds = manager.getAppWidgetIds(
            ComponentName(appContext, LifeProgressWidgetProvider::class.java)
        )
        if (progressIds.isNotEmpty()) {
            updateLifeProgressWidgets(appContext, manager, progressIds)
        }
    }

    fun refreshQuoteWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val quoteIds = manager.getAppWidgetIds(
            ComponentName(appContext, QuoteWidgetProvider::class.java)
        )
        if (quoteIds.isNotEmpty()) {
            updateQuoteWidgets(appContext, manager, quoteIds)
        }
    }

    fun notifyQuoteDataChangedAndRefresh(context: Context) {
        refreshQuoteWidgets(context)
    }

    fun onUserPresent(context: Context) {
        if (LifeQuotePrefs.maybeRotateDaily(context)) {
            refreshQuoteWidgets(context)
        }
    }

    fun updateTimeToLiveWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val snapshot = LifeQuotePrefs.getLifespanSnapshot(context)
        val openIntent = buildOpenConfigIntent(context, requestCode = 601)
        val valueText = "${snapshot.currentAge}y"

        for (id in widgetIds) {
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 148f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            // Padding 16dp*2 = 32dp H; vertical chrome: padding 32 + label/value ~47 + margin 10 = 89dp
            val dotBitmap = LifeQuoteBitmaps.renderLifespanDotBoardBitmap(
                context = context,
                totalDots = snapshot.expectedDeathAge,
                filledDots = snapshot.currentAge,
                widthDp = (size.widthDp - 32f).coerceAtLeast(120f),
                heightDp = (size.heightDp - 89f).coerceAtLeast(42f)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_time_to_live).apply {
                setImageViewBitmap(R.id.widget_ttl_dots, dotBitmap)
                setTextViewText(R.id.widget_ttl_value, valueText)
                setOnClickPendingIntent(R.id.widget_ttl_root, openIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateTimeToDieWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val snapshot = LifeQuotePrefs.getLifespanSnapshot(context)
        val openIntent = buildOpenConfigIntent(context, requestCode = 602)
        val valueText = "${snapshot.remainingYears}y"

        for (id in widgetIds) {
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 148f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            val dotBitmap = LifeQuoteBitmaps.renderLifespanDotBoardBitmap(
                context = context,
                totalDots = snapshot.expectedDeathAge,
                filledDots = snapshot.remainingYears,
                widthDp = (size.widthDp - 32f).coerceAtLeast(120f),
                heightDp = (size.heightDp - 89f).coerceAtLeast(42f)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_time_to_die).apply {
                setImageViewBitmap(R.id.widget_ttd_dots, dotBitmap)
                setTextViewText(R.id.widget_ttd_value, valueText)
                setOnClickPendingIntent(R.id.widget_ttd_root, openIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateQuoteWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val snapshot = LifeQuotePrefs.getQuoteSnapshot(context)

        for (id in widgetIds) {
            val size = getQuoteWidgetSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )
            val innerSpec = WidgetSizeHelper.toBitmapSpec(
                context = context,
                widthDp = size.widthDp.coerceAtLeast(120f),
                heightDp = size.heightDp.coerceAtLeast(72f)
            )
            // Keep background photo <= ~420 KB so total RemoteViews (photo + dotted text) stays well under 1 MB.
            val maxBgPixels = 105_000f
            val rawBgPixels = innerSpec.widthPx.toFloat() * innerSpec.heightPx.toFloat()
            val bgScale = if (rawBgPixels > maxBgPixels) kotlin.math.sqrt(maxBgPixels / rawBgPixels) else 1f
            val bgBitmap = LifeQuoteBitmaps.renderQuotePhotoBitmap(
                context = context,
                preset = snapshot.preset,
                customPhotoPath = snapshot.customPhotoPath,
                outWidth = (innerSpec.widthPx * bgScale).toInt().coerceAtLeast(120),
                outHeight = (innerSpec.heightPx * bgScale).toInt().coerceAtLeast(80)
            )

            val nextIntent = Intent(context, QuoteWidgetProvider::class.java).apply {
                action = ACTION_NEXT_QUOTE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                62_000 + id,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Only the top-right gear button (& single/empty state) opens Settings
            val settingsPending = buildOpenConfigIntent(
                context = context,
                requestCode = 64_000 + id,
                appWidgetId = id
            )

            val activeEntry = snapshot.quotes.getOrNull(snapshot.activeIndex)
            val activeText = activeEntry?.text ?: context.getString(R.string.widget_quote_empty_placeholder)
            val activeAuthor = activeEntry?.author.orEmpty().trim()
            val fontStyle = snapshot.fontStyle

            val views = RemoteViews(context.packageName, R.layout.widget_quote).apply {
                setImageViewBitmap(R.id.widget_quote_photo, bgBitmap)

                setViewVisibility(R.id.quote_text_serif, if (fontStyle == QuoteFontStyle.EDITORIAL_SERIF) android.view.View.VISIBLE else android.view.View.GONE)
                setViewVisibility(R.id.quote_text_thin, if (fontStyle == QuoteFontStyle.MODERN_THIN) android.view.View.VISIBLE else android.view.View.GONE)
                setViewVisibility(R.id.quote_text_mono, if (fontStyle == QuoteFontStyle.MINIMAL_MONO) android.view.View.VISIBLE else android.view.View.GONE)
                setViewVisibility(R.id.quote_text_dotted, if (fontStyle == QuoteFontStyle.NOTHING_DOTTED) android.view.View.VISIBLE else android.view.View.GONE)

                val sizing = computeQuoteTextSizing(activeText, fontStyle, size.widthDp, size.heightDp)

                when (fontStyle) {
                    QuoteFontStyle.EDITORIAL_SERIF -> {
                        setTextViewText(R.id.quote_text_serif, activeText)
                        setTextColor(R.id.quote_text_serif, 0xFFF5F5F7.toInt())
                        setTextViewTextSize(R.id.quote_text_serif, TypedValue.COMPLEX_UNIT_SP, sizing.textSizeSp)
                        setInt(R.id.quote_text_serif, "setMaxLines", sizing.maxLines)
                    }
                    QuoteFontStyle.MODERN_THIN -> {
                        setTextViewText(R.id.quote_text_thin, activeText)
                        setTextColor(R.id.quote_text_thin, 0xFFF5F5F7.toInt())
                        setTextViewTextSize(R.id.quote_text_thin, TypedValue.COMPLEX_UNIT_SP, sizing.textSizeSp)
                        setInt(R.id.quote_text_thin, "setMaxLines", sizing.maxLines)
                    }
                    QuoteFontStyle.MINIMAL_MONO -> {
                        setTextViewText(R.id.quote_text_mono, activeText)
                        setTextColor(R.id.quote_text_mono, 0xFFE5E5EA.toInt())
                        setTextViewTextSize(R.id.quote_text_mono, TypedValue.COMPLEX_UNIT_SP, sizing.textSizeSp)
                        setInt(R.id.quote_text_mono, "setMaxLines", sizing.maxLines)
                    }
                    QuoteFontStyle.NOTHING_DOTTED -> {
                        val dottedWidthDp = (size.widthDp - 44f).coerceAtLeast(140f)
                        val dottedHeightDp = (size.heightDp - 72f).coerceAtLeast(58f)
                        val dottedBmp = DottedTextRenderer.render(
                            context = context,
                            text = activeText,
                            maxWidthDp = dottedWidthDp,
                            maxHeightDp = dottedHeightDp
                        )
                        if (dottedBmp != null) {
                            setImageViewBitmap(R.id.quote_text_dotted, dottedBmp)
                            setInt(R.id.quote_text_dotted, "setImageAlpha", 255)
                        }
                    }
                }

                if (activeAuthor.isNotEmpty()) {
                    setTextViewText(R.id.quote_author, "— $activeAuthor")
                    setTextColor(R.id.quote_author, 0xB3FFFFFF.toInt())
                    setViewVisibility(R.id.quote_author, android.view.View.VISIBLE)
                } else {
                    setViewVisibility(R.id.quote_author, android.view.View.GONE)
                }

                setTextColor(R.id.quote_mark, 0x80FFFFFF.toInt())
                setTextViewTextSize(R.id.quote_mark, TypedValue.COMPLEX_UNIT_SP, sizing.markSizeSp)
                setOnClickPendingIntent(R.id.tap_next_quote, nextPending)
                setOnClickPendingIntent(R.id.btn_quote_settings, settingsPending)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateLifeProgressWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        optionsOverride: Bundle? = null
    ) {
        val snapshot = LifeProgressCalculator.calculate(context)

        for (id in widgetIds) {
            val openIntent = buildOpenConfigIntent(context, requestCode = 65_000 + id, appWidgetId = id)
            val size = WidgetSizeHelper.getContainerSizeDp(
                context = context,
                manager = manager,
                appWidgetId = id,
                defaultWidthDp = 312f,
                defaultHeightDp = 290f,
                optionsOverride = if (widgetIds.size == 1) optionsOverride else null
            )

            val isWide = size.heightDp < 210f && size.widthDp >= 240f
            val views = if (isWide) {
                val wideTicks = LifeProgressCalculator.renderWatchTickGauge(
                    context = context,
                    fraction = snapshot.yearMetric.fraction,
                    widthDp = ((size.widthDp - 64f) * 0.40f).coerceAtLeast(88f),
                    heightDp = 14f
                )
                RemoteViews(context.packageName, R.layout.widget_life_progress_wide).apply {
                    setTextViewText(R.id.wp_year_label, snapshot.year.toString())
                    setTextViewText(R.id.wp_year_context, snapshot.yearMetric.contextText)
                    setTextViewText(R.id.wp_year_value, snapshot.yearMetric.numberOnlyText)
                    if (wideTicks != null) {
                        setImageViewBitmap(R.id.wp_year_ticks, wideTicks)
                    }

                    setTextViewText(R.id.wp_day_value, snapshot.dayMetric.percentText)
                    setProgressBar(R.id.wp_day_bar, 1000, snapshot.dayMetric.progressInt, false)

                    setTextViewText(R.id.wp_week_value, snapshot.weekMetric.percentText)
                    setProgressBar(R.id.wp_week_bar, 1000, snapshot.weekMetric.progressInt, false)

                    setTextViewText(R.id.wp_month_value, snapshot.monthMetric.percentText)
                    setProgressBar(R.id.wp_month_bar, 1000, snapshot.monthMetric.progressInt, false)

                    setTextViewText(R.id.wp_life_value, snapshot.lifeMetric.percentText)
                    setProgressBar(R.id.wp_life_bar, 1000, snapshot.lifeMetric.progressInt, false)

                    setOnClickPendingIntent(R.id.widget_progress_root, openIntent)
                }
            } else {
                val tallTicks = LifeProgressCalculator.renderWatchTickGauge(
                    context = context,
                    fraction = snapshot.yearMetric.fraction,
                    widthDp = (size.widthDp - 40f).coerceAtLeast(160f),
                    heightDp = 18f
                )
                RemoteViews(context.packageName, R.layout.widget_life_progress).apply {
                    setTextViewText(R.id.wp_year_label, snapshot.year.toString())
                    setTextViewText(R.id.wp_year_context, snapshot.yearMetric.contextText)
                    setTextViewText(R.id.wp_year_value, snapshot.yearMetric.numberOnlyText)
                    if (tallTicks != null) {
                        setImageViewBitmap(R.id.wp_year_ticks, tallTicks)
                    }

                    setTextViewText(R.id.wp_day_ctx, snapshot.dayMetric.contextText)
                    setTextViewText(R.id.wp_day_value, snapshot.dayMetric.percentText)
                    setProgressBar(R.id.wp_day_bar, 1000, snapshot.dayMetric.progressInt, false)

                    setTextViewText(R.id.wp_week_ctx, snapshot.weekMetric.contextText)
                    setTextViewText(R.id.wp_week_value, snapshot.weekMetric.percentText)
                    setProgressBar(R.id.wp_week_bar, 1000, snapshot.weekMetric.progressInt, false)

                    setTextViewText(R.id.wp_month_ctx, snapshot.monthMetric.contextText)
                    setTextViewText(R.id.wp_month_value, snapshot.monthMetric.percentText)
                    setProgressBar(R.id.wp_month_bar, 1000, snapshot.monthMetric.progressInt, false)

                    setTextViewText(R.id.wp_quarter_ctx, snapshot.quarterMetric.contextText)
                    setTextViewText(R.id.wp_quarter_value, snapshot.quarterMetric.percentText)
                    setProgressBar(R.id.wp_quarter_bar, 1000, snapshot.quarterMetric.progressInt, false)

                    setTextViewText(R.id.wp_life_ctx, snapshot.lifeMetric.contextText)
                    setTextViewText(R.id.wp_life_value, snapshot.lifeMetric.percentText)
                    setProgressBar(R.id.wp_life_bar, 1000, snapshot.lifeMetric.progressInt, false)

                    setOnClickPendingIntent(R.id.widget_progress_root, openIntent)
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun requestPinTimeToLive(context: Context): Boolean =
        requestPin(context, TimeToLiveWidgetProvider::class.java)

    fun requestPinTimeToDie(context: Context): Boolean =
        requestPin(context, TimeToDieWidgetProvider::class.java)

    fun requestPinQuote(context: Context): Boolean =
        requestPin(context, QuoteWidgetProvider::class.java)

    fun requestPinLifeProgress(context: Context): Boolean =
        requestPin(context, LifeProgressWidgetProvider::class.java)

    private fun requestPin(context: Context, providerClass: Class<*>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, providerClass), null, null)
    }

    private fun buildOpenConfigIntent(
        context: Context,
        requestCode: Int,
        appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    ): PendingIntent {
        val intent = Intent(context, LifeQuoteWidgetsActivity::class.java).apply {
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
