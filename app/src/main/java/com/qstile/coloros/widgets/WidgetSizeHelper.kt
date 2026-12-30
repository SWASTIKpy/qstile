package com.qstile.coloros.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import kotlin.math.max
import kotlin.math.roundToInt

data class WidgetSizeDp(
    val widthDp: Float,
    val heightDp: Float
)

data class WidgetBitmapSpec(
    val widthDp: Float,
    val heightDp: Float,
    val widthPx: Int,
    val heightPx: Int,
    val unitPx: Float
)

/**
 * Shared dynamic sizing utility for all Canvas-rendered AppWidgets.
 * Reads live launcher bounds from AppWidgetOptions and preserves exact 1:1 aspect ratio
 * so circles never flatten into ovals and text never stretches during resizes.
 */
object WidgetSizeHelper {

    private const val MAX_BITMAP_SIDE_PX = 1200

    fun getContainerSizeDp(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        defaultWidthDp: Float,
        defaultHeightDp: Float,
        optionsOverride: Bundle? = null
    ): WidgetSizeDp {
        val options = optionsOverride ?: manager.getAppWidgetOptions(appWidgetId)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val rawW = if (isLandscape) {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
                .takeIf { it > 0 } ?: options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        } else {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        }
        val rawH = if (isLandscape) {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                .takeIf { it > 0 } ?: options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        } else {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        }

        val widthDp = if (rawW > 0) rawW.toFloat() else defaultWidthDp
        val heightDp = if (rawH > 0) rawH.toFloat() else defaultHeightDp
        return WidgetSizeDp(widthDp = widthDp, heightDp = heightDp)
    }

    /**
     * Converts logical dp bounds into pixel dimensions capped at MAX_BITMAP_SIDE_PX
     * while strictly preserving widthDp : heightDp aspect ratio.
     * unitPx equals the effective pixels-per-dp scale factor for Canvas drawing.
     */
    fun toBitmapSpec(
        context: Context,
        widthDp: Float,
        heightDp: Float,
        minWidthDp: Float = 80f,
        minHeightDp: Float = 36f
    ): WidgetBitmapSpec {
        val safeW = max(minWidthDp, widthDp)
        val safeH = max(minHeightDp, heightDp)
        val density = context.resources.displayMetrics.density
        val maxDpSide = max(safeW, safeH)
        val maxAllowedScale = MAX_BITMAP_SIDE_PX.toFloat() / maxDpSide
        val effectiveScale = density.coerceAtMost(maxAllowedScale).coerceAtLeast(1f)

        val widthPx = max(2, (safeW * effectiveScale).roundToInt())
        val heightPx = max(2, (safeH * effectiveScale).roundToInt())

        return WidgetBitmapSpec(
            widthDp = safeW,
            heightDp = safeH,
            widthPx = widthPx,
            heightPx = heightPx,
            unitPx = effectiveScale
        )
    }
}
