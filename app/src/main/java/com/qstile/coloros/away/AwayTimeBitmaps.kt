package com.qstile.coloros.away

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.qstile.coloros.widgets.WidgetSizeHelper
import kotlin.math.max

/**
 * Lightweight Canvas bitmap renderers for RemoteViews Home Screen widgets.
 * Styled with ColorOS 17 Living Flow blue gradients inside dark obsidian capsules.
 */
object AwayTimeBitmaps {

    private const val COLOR_TRACK = 0xFF282C35.toInt()
    private const val COLOR_TRACK_BORDER = 0x1AFFFFFF
    private const val COLOR_FLOW_LIGHT = 0xFF63B4FF.toInt()
    private const val COLOR_FLOW_MID = 0xFF2483FF.toInt()
    private const val COLOR_FLOW_DEEP = 0xFF145CE0.toInt()
    private const val COLOR_BLUE_GLOW = 0x552E8BFF
    private const val COLOR_GUIDE = 0xFF343946.toInt()
    private const val COLOR_LABEL_MUTED = 0xFF8E95A4.toInt()
    private const val COLOR_WHITE = Color.WHITE

    /**
     * Renders the segmented Away Time timeline bar matching the reference design:
     * each screen-off -> unlock session is plotted as a crisp rounded vertical-pill Living Flow
     * blue segment clipped cleanly inside the rounded capsule track, with a thin white vertical
     * progress indicator needle aligned to today's actual Away Time ratio underneath.
     */
    fun renderDailySegmentedBarBitmap(
        context: Context,
        segments: List<AwaySegment>,
        fallbackRatio: Float,
        needleProgressRatio: Float,
        widthDp: Float = 280f,
        heightDp: Float = 72f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 120f,
            minHeightDp = 48f
        )
        val u = spec.unitPx
        val width = spec.widthPx
        val height = spec.heightPx

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val padH = 1f * u
        val barTop = 2f * u
        val barHeight = (height * 0.48f).coerceIn(22f * u, 36f * u)
        val barBottom = barTop + barHeight
        val outerRadius = 9f * u

        val trackRect = RectF(padH, barTop, width - padH, barBottom)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TRACK
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(trackRect, outerRadius, outerRadius, trackPaint)

        // Subtle inner-edge hairline on the capsule track
        val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TRACK_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * u
        }
        canvas.drawRoundRect(trackRect, outerRadius, outerRadius, trackBorderPaint)

        // Clip segments cleanly inside the rounded outer capsule
        val clipPath = Path().apply {
            addRoundRect(trackRect, outerRadius, outerRadius, Path.Direction.CW)
        }
        val flowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                padH,
                barTop,
                width - padH,
                barBottom,
                intArrayOf(COLOR_FLOW_LIGHT, COLOR_FLOW_MID, COLOR_FLOW_DEEP),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        val trackWidth = trackRect.width()
        val segRadius = 4f * u
        val minSegWidth = 2.6f * u

        canvas.save()
        canvas.clipPath(clipPath)

        if (segments.isNotEmpty()) {
            for (seg in segments) {
                val left = padH + seg.startFraction.coerceIn(0f, 1f) * trackWidth
                val rawRight = padH + seg.endFraction.coerceIn(0f, 1f) * trackWidth
                val right = max(left + minSegWidth, rawRight).coerceAtMost(trackRect.right)
                val segRect = RectF(left, barTop, right, barBottom)
                canvas.drawRoundRect(segRect, segRadius, segRadius, flowPaint)
            }
        } else if (fallbackRatio > 0f) {
            val clamped = fallbackRatio.coerceIn(0f, 1f)
            val fillRight = (padH + max(minSegWidth * 2f, trackWidth * clamped))
                .coerceAtMost(trackRect.right)
            val fillRect = RectF(padH, barTop, fillRight, barBottom)
            canvas.drawRoundRect(fillRect, segRadius, segRadius, flowPaint)
        }

        canvas.restore()

        // Crisp white vertical progress needle aligned to today's actual Away Time ratio
        val needleStroke = 1.6f * u
        val halfStroke = needleStroke / 2f
        val needleProgress = needleProgressRatio.coerceIn(0f, 1f)
        val indX = (padH + trackWidth * needleProgress)
            .coerceIn(padH + halfStroke, (trackRect.right - halfStroke).coerceAtLeast(padH + halfStroke))
        val indTop = barBottom + 8f * u
        val indBottom = (height - 2f * u).coerceAtLeast(indTop + 12f * u)
        val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            strokeWidth = needleStroke
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(indX, indTop, indX, indBottom, indicatorPaint)

        return bitmap
    }

    fun renderWeeklyGraphBitmap(
        context: Context,
        days: List<DayAwayEntry>,
        widthDp: Float = 280f,
        heightDp: Float = 132f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 140f,
            minHeightDp = 72f
        )
        val u = spec.unitPx
        val width = spec.widthPx
        val height = spec.heightPx

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (days.isEmpty()) return bitmap

        val topPad = 10f * u
        val labelSpace = 22f * u
        val plotBottom = height - labelSpace
        val plotHeight = max(1f, plotBottom - topPad)
        val sidePad = 18f * u
        val stepX = if (days.size > 1) (width - sidePad * 2f) / (days.size - 1) else 0f

        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GUIDE
            strokeWidth = 1.2f * u
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(2.5f * u, 4f * u), 0f)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FLOW_LIGHT
            style = Paint.Style.FILL
        }
        val todayDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FLOW_MID
            style = Paint.Style.FILL
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BLUE_GLOW
            style = Paint.Style.FILL
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LABEL_MUTED
            textAlign = Paint.Align.CENTER
            textSize = 11f * u
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val todayLabelPaint = Paint(labelPaint).apply {
            color = COLOR_WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val maxMs = max(days.maxOf { it.awayMs }, 60_000L * 60L).toFloat()

        days.forEachIndexed { index, entry ->
            val x = sidePad + index * stepX
            val isToday = index == days.lastIndex

            canvas.drawLine(x, topPad, x, plotBottom - 4f * u, guidePaint)

            if (entry.awayMs > 0L) {
                val fraction = (entry.awayMs.toFloat() / maxMs).coerceIn(0.06f, 1f)
                val y = (plotBottom - 8f * u) - (plotHeight - 12f * u) * fraction
                if (isToday) {
                    canvas.drawCircle(x, y, 8.2f * u, glowPaint)
                }
                canvas.drawCircle(x, y, 4f * u, if (isToday) todayDotPaint else dotPaint)
            }

            val textY = height - 4f * u
            canvas.drawText(
                entry.date.dayOfMonth.toString(),
                x,
                textY,
                if (isToday) todayLabelPaint else labelPaint
            )
        }

        return bitmap
    }
}
