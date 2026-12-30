package com.qstile.coloros.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.qstile.coloros.LifeQuoteWidgetsActivity
import com.qstile.coloros.R
import com.qstile.coloros.core.TileHaptics
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class QuoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        LifeQuotePrefs.maybeRotateDaily(context)
        LifeQuoteWidgetUpdater.updateQuoteWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        LifeQuoteWidgetUpdater.updateQuoteWidgets(
            context = context,
            manager = appWidgetManager,
            widgetIds = intArrayOf(appWidgetId),
            optionsOverride = newOptions
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            LifeQuoteWidgetUpdater.ACTION_NEXT_QUOTE -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                val snapshot = LifeQuotePrefs.getQuoteSnapshot(context)
                val quotes = snapshot.quotes
                if (quotes.size <= 1) {
                    TileHaptics.playActionTap(context)
                    val configIntent = Intent(context, LifeQuoteWidgetsActivity::class.java).apply {
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    context.startActivity(configIntent)
                    return
                }

                if (!isAnimating.compareAndSet(false, true)) return

                TileHaptics.playActionTap(context)
                val nextIndex = LifeQuotePrefs.stepQuote(context, 1)
                val nextEntry = quotes[nextIndex]
                val fontStyle = snapshot.fontStyle
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val targetIds = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    intArrayOf(appWidgetId)
                } else {
                    manager.getAppWidgetIds(ComponentName(appContext, QuoteWidgetProvider::class.java))
                }
                if (targetIds.isEmpty()) {
                    isAnimating.set(false)
                    return
                }

                val activeTextId = when (fontStyle) {
                    QuoteFontStyle.EDITORIAL_SERIF -> R.id.quote_text_serif
                    QuoteFontStyle.MODERN_THIN -> R.id.quote_text_thin
                    QuoteFontStyle.MINIMAL_MONO -> R.id.quote_text_mono
                    QuoteFontStyle.NOTHING_DOTTED -> null
                }
                val baseRgb = if (fontStyle == QuoteFontStyle.MINIMAL_MONO) 0xE5 else 0xF5
                val baseB = if (fontStyle == QuoteFontStyle.MINIMAL_MONO) 0xEA else 0xF7
                val widgetSize = LifeQuoteWidgetUpdater.getQuoteWidgetSizeDp(
                    context = appContext,
                    manager = manager,
                    appWidgetId = targetIds.first()
                )
                val nextSizing = LifeQuoteWidgetUpdater.computeQuoteTextSizing(
                    text = nextEntry.text,
                    fontStyle = fontStyle,
                    widthDp = widgetSize.widthDp,
                    heightDp = widgetSize.heightDp
                )
                val nextDotted = if (fontStyle == QuoteFontStyle.NOTHING_DOTTED) {
                    DottedTextRenderer.render(
                        context = appContext,
                        text = nextEntry.text,
                        maxWidthDp = (widgetSize.widthDp - 44f).coerceAtLeast(140f),
                        maxHeightDp = (widgetSize.heightDp - 72f).coerceAtLeast(58f)
                    )
                } else {
                    null
                }

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.Main.immediate).launch {
                    try {
                        // Step 1 — Fade out (0ms -> ~80ms)
                        for (alpha in intArrayOf(0x99, 0x33, 0x00)) {
                            val rv = RemoteViews(appContext.packageName, R.layout.widget_quote).apply {
                                if (activeTextId != null) {
                                    setTextColor(activeTextId, Color.argb(alpha, baseRgb, baseRgb, baseB))
                                } else {
                                    setInt(R.id.quote_text_dotted, "setImageAlpha", alpha)
                                }
                                setTextColor(R.id.quote_author, Color.argb((alpha * 0.6f).toInt(), 255, 255, 255))
                            }
                            for (id in targetIds) {
                                manager.partiallyUpdateAppWidget(id, rv)
                            }
                            delay(38L)
                        }

                        // Step 2 — Swap quote text & optional author while invisible (0% alpha)
                        val swapRv = RemoteViews(appContext.packageName, R.layout.widget_quote).apply {
                            setTextViewTextSize(R.id.quote_mark, TypedValue.COMPLEX_UNIT_SP, nextSizing.markSizeSp)
                            if (activeTextId != null) {
                                setTextColor(activeTextId, Color.argb(0x00, baseRgb, baseRgb, baseB))
                                setTextViewText(activeTextId, nextEntry.text)
                                setTextViewTextSize(activeTextId, TypedValue.COMPLEX_UNIT_SP, nextSizing.textSizeSp)
                                setInt(activeTextId, "setMaxLines", nextSizing.maxLines)
                            } else if (nextDotted != null) {
                                setInt(R.id.quote_text_dotted, "setImageAlpha", 0)
                                setImageViewBitmap(R.id.quote_text_dotted, nextDotted)
                            }
                            val cleanAuthor = nextEntry.author.trim()
                            if (cleanAuthor.isNotEmpty()) {
                                setTextViewText(R.id.quote_author, "— $cleanAuthor")
                                setTextColor(R.id.quote_author, Color.argb(0, 255, 255, 255))
                                setViewVisibility(R.id.quote_author, View.VISIBLE)
                            } else {
                                setViewVisibility(R.id.quote_author, View.GONE)
                            }
                        }
                        for (id in targetIds) {
                            manager.partiallyUpdateAppWidget(id, swapRv)
                        }

                        // Step 3 — Fade in (80ms -> ~200ms)
                        for (alpha in intArrayOf(0x44, 0x99, 0xFF)) {
                            val rv = RemoteViews(appContext.packageName, R.layout.widget_quote).apply {
                                if (activeTextId != null) {
                                    setTextColor(activeTextId, Color.argb(alpha, baseRgb, baseRgb, baseB))
                                } else {
                                    setInt(R.id.quote_text_dotted, "setImageAlpha", alpha)
                                }
                                setTextColor(R.id.quote_author, Color.argb((alpha * 0.6f).toInt(), 255, 255, 255))
                            }
                            for (id in targetIds) {
                                manager.partiallyUpdateAppWidget(id, rv)
                            }
                            if (alpha != 0xFF) delay(38L)
                        }

                        // Final clean full update so all PendingIntents remain intact
                        LifeQuoteWidgetUpdater.updateQuoteWidgets(appContext, manager, targetIds)
                    } finally {
                        isAnimating.set(false)
                        try {
                            pendingResult.finish()
                        } catch (_: IllegalStateException) {
                            // Ignore if already finished
                        }
                    }
                }
            }

            Intent.ACTION_DATE_CHANGED -> {
                LifeQuotePrefs.maybeRotateDaily(context)
                LifeQuoteWidgetUpdater.refreshQuoteWidgets(context)
            }
        }
    }

    private companion object {
        val isAnimating = AtomicBoolean(false)
    }
}
