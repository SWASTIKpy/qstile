package com.qstile.coloros.water

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.qstile.coloros.widgets.WidgetSizeHelper
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Android Canvas renderer for the circular hydration ring (#2E2E32 track,
 * #1B77FF rounded-cap arc, centered bold white tabular percentage).
 */
object WaterBitmaps {

    private const val COLOR_RING_TRACK = 0xFF2E2E32.toInt()
    private const val COLOR_RING_BLUE = 0xFF1B77FF.toInt()

    fun renderProgressRing(
        context: Context,
        progress: Float,
        percentText: String,
        sizeDp: Float = 66f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = sizeDp,
            heightDp = sizeDp,
            minWidthDp = 44f,
            minHeightDp = 44f
        )
        val dim = min(spec.widthPx, spec.heightPx)
        val u = spec.unitPx
        val bitmap = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokeW = (5.8f * u).coerceAtLeast(3f)
        val inset = strokeW / 2f + 1f * u
        val oval = RectF(inset, inset, dim - inset, dim - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_RING_TRACK
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_RING_BLUE
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }

        canvas.drawOval(oval, trackPaint)

        val sweep = (progress.coerceIn(0f, 1f) * 360f)
        if (sweep > 0.5f) {
            canvas.drawArc(oval, -90f, sweep, false, arcPaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (14.5f * u).coerceAtMost(dim * 0.25f)
            textAlign = Paint.Align.CENTER
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val fm = textPaint.fontMetrics
        val baseline = dim / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(percentText, dim / 2f, max(baseline, fm.descent), textPaint)

        return bitmap
    }
}
