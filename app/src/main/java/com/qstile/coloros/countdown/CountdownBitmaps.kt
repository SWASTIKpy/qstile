package com.qstile.coloros.countdown

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextUtils
import android.text.TextPaint
import com.qstile.coloros.widgets.WidgetSizeHelper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Android Canvas renderer for the Countdown / Count-Up widget.
 * Draws crisp geometric silhouettes with bottom-to-top Living Flow blue gradient fills
 * inside a ColorOS 17 #1C1C1E dark glass squircle at exact 1:1 aspect ratio.
 */
object CountdownBitmaps {

    private const val COLOR_CARD_TOP = 0xFF1F2024.toInt()
    private const val COLOR_CARD_BOTTOM = 0xFF161618.toInt()
    private const val COLOR_RIM_TOP = 0xFF35363C.toInt()
    private const val COLOR_RIM_BOTTOM = 0xFF232326.toInt()
    private const val COLOR_SILHOUETTE_TRACK = 0xFF2E2F35.toInt()
    private const val COLOR_FLOW_TOP = 0xFF63B4FF.toInt()
    private const val COLOR_FLOW_MID = 0xFF1B77FF.toInt()
    private const val COLOR_FLOW_BOT = 0xFF1256D4.toInt()
    private const val COLOR_TEXT_MUTED = 0xFFA0A8B8.toInt()
    private const val COLOR_BTN_GLASS_FILL = 0xFF28292E.toInt()
    private const val COLOR_BTN_GLASS_RIM = 0x26FFFFFF
    private const val COLOR_GEAR_ICON = 0xFF8E8E93.toInt()

    fun render(
        context: Context,
        config: CountdownConfig,
        widthDp: Float,
        heightDp: Float
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 110f,
            minHeightDp = 110f
        )
        val maxSide = 680
        val downScale = (maxSide.toFloat() / max(spec.widthPx, spec.heightPx)).coerceAtMost(1f)
        val w = max(2, (spec.widthPx * downScale).toInt())
        val h = max(2, (spec.heightPx * downScale).toInt())
        val u = spec.unitPx * downScale

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Card surface (#1C1C1E dark glass + 0.8dp top-lit specular border)
        val rimW = 0.85f * u
        val halfRim = rimW / 2f
        val radius = (24f * u).coerceAtMost(min(wf, hf) / 2f)
        val outerRect = RectF(halfRim, halfRim, wf - halfRim, hf - halfRim)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, wf, hf, COLOR_CARD_TOP, COLOR_CARD_BOTTOM, Shader.TileMode.CLAMP)
            style = Paint.Style.FILL
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, hf, COLOR_RIM_TOP, COLOR_RIM_BOTTOM, Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = rimW
        }
        canvas.drawRoundRect(outerRect, radius, radius, cardPaint)
        canvas.drawRoundRect(outerRect, radius, radius, rimPaint)

        // Proportional top-right frosted settings gear circle (matches Focus widget)
        val minSide = min(wf, hf)
        val pad = minSide * 0.085f
        val gearD = minSide * 0.15f
        val gearR = gearD / 2f
        val gearCx = wf - pad - gearR
        val gearCy = pad + gearR
        drawGlassCircle(canvas, gearCx, gearCy, gearR, (minSide * 0.006f).coerceAtLeast(1.1f))
        drawGearIcon(canvas, gearCx, gearCy, gearR * 0.50f, COLOR_GEAR_ICON)

        // Centered geometric shape silhouette clear of top-right gear & bottom readout
        val padH = 14f * u
        val topPad = max(12f * u, gearCy + gearR * 0.55f)
        val bottomTextReserve = 34f * u
        val availH = (hf - topPad - bottomTextReserve).coerceAtLeast(36f * u)
        val availW = (wf - padH * 2f).coerceAtLeast(36f * u)
        val shapeSize = min(availW, availH)
        val shapeLeft = (wf - shapeSize) / 2f
        val shapeTop = topPad + (availH - shapeSize) / 2f
        val shapeBounds = RectF(shapeLeft, shapeTop, shapeLeft + shapeSize, shapeTop + shapeSize)

        val shapePath = buildShapePath(config.shape, shapeBounds)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SILHOUETTE_TRACK
            style = Paint.Style.FILL
        }
        canvas.drawPath(shapePath, trackPaint)

        // Bottom-to-top liquid ColorOS #1B77FF Living Flow gradient fill clipped to silhouette
        val progress = config.progress.coerceIn(0.05f, 1f)
        val fillTop = shapeBounds.bottom - shapeBounds.height() * progress
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                shapeBounds.left,
                fillTop,
                shapeBounds.right,
                shapeBounds.bottom,
                intArrayOf(COLOR_FLOW_TOP, COLOR_FLOW_MID, COLOR_FLOW_BOT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.clipPath(shapePath)
        canvas.drawRect(shapeBounds.left, fillTop, shapeBounds.right, shapeBounds.bottom, fillPaint)
        canvas.restore()

        // Bottom crisp ColorOS SansSerif tabular readout (Page 1: remaining time | Page 2: event + date)
        val textCenterY = hf - 19f * u
        if (config.showingRemainingPage) {
            val valueText = config.formattedValue()
            val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (20f * u).coerceAtMost(wf * 0.19f)
                textAlign = Paint.Align.CENTER
                fontFeatureSettings = "tnum"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val fm = valuePaint.fontMetrics
            canvas.drawText(valueText, wf / 2f, textCenterY - (fm.ascent + fm.descent) / 2f, valuePaint)
        } else {
            val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TEXT_MUTED
                textSize = (12.5f * u).coerceAtMost(wf * 0.11f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val maxTextW = (wf - 20f * u).coerceAtLeast(24f)
            val ellipsized = TextUtils.ellipsize(
                config.eventCaption(),
                captionPaint,
                maxTextW,
                TextUtils.TruncateAt.END
            ).toString()
            val fm = captionPaint.fontMetrics
            canvas.drawText(ellipsized, wf / 2f, textCenterY - (fm.ascent + fm.descent) / 2f, captionPaint)
        }

        return bitmap
    }

    /**
     * Reusable geometric Path builder shared between the live Home Screen widget
     * and the 5-shape picker tiles inside CountdownConfigActivity.
     */
    fun buildShapePath(shape: CountdownShape, bounds: RectF): Path {
        val path = Path()
        val w = bounds.width()
        val h = bounds.height()
        val cx = bounds.centerX()
        val cy = bounds.centerY()

        when (shape) {
            CountdownShape.DOUBLE_PILL -> {
                // Two wide rounded capsules stacked & softly fused at the waist
                val r = h * 0.24f
                val topRect = RectF(bounds.left + w * 0.04f, bounds.top + h * 0.05f, bounds.right - w * 0.04f, cy + h * 0.02f)
                val botRect = RectF(bounds.left + w * 0.04f, cy - h * 0.02f, bounds.right - w * 0.04f, bounds.bottom - h * 0.05f)
                path.addRoundRect(topRect, r, r, Path.Direction.CW)
                path.addRoundRect(botRect, r, r, Path.Direction.CW)
            }

            CountdownShape.CLOVER -> {
                // Four overlapping rounded lobes (quatrefoil)
                val lobeR = min(w, h) * 0.285f
                val offset = min(w, h) * 0.19f
                path.addCircle(cx - offset, cy - offset, lobeR, Path.Direction.CW)
                path.addCircle(cx + offset, cy - offset, lobeR, Path.Direction.CW)
                path.addCircle(cx - offset, cy + offset, lobeR, Path.Direction.CW)
                path.addCircle(cx + offset, cy + offset, lobeR, Path.Direction.CW)
            }

            CountdownShape.HOURGLASS -> {
                // Rounded-corner geometric hourglass pinched symmetrically at the middle
                val l = bounds.left + w * 0.10f
                val r = bounds.right - w * 0.10f
                val t = bounds.top + h * 0.06f
                val b = bounds.bottom - h * 0.06f
                val waist = w * 0.15f
                val corner = h * 0.10f
                path.moveTo(l + corner, t)
                path.lineTo(r - corner, t)
                path.quadTo(r, t, r - w * 0.02f, t + corner * 1.4f)
                path.quadTo(cx + waist, cy, r - w * 0.02f, b - corner * 1.4f)
                path.quadTo(r, b, r - corner, b)
                path.lineTo(l + corner, b)
                path.quadTo(l, b, l + w * 0.02f, b - corner * 1.4f)
                path.quadTo(cx - waist, cy, l + w * 0.02f, t + corner * 1.4f)
                path.quadTo(l, t, l + corner, t)
                path.close()
            }

            CountdownShape.SCALLOP_8 -> {
                // Smooth 8-petal scalloped flower
                val baseR = min(w, h) * 0.37f
                val amp = min(w, h) * 0.085f
                val steps = 96
                for (i in 0..steps) {
                    val angle = (2.0 * PI * i) / steps
                    val rad = baseR + amp * cos(8.0 * angle).toFloat()
                    val x = cx + rad * cos(angle).toFloat()
                    val y = cy + rad * sin(angle).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            CountdownShape.ARCH -> {
                // Rounded top dome arch with flat base
                val l = bounds.left + w * 0.08f
                val r = bounds.right - w * 0.08f
                val t = bounds.top + h * 0.06f
                val b = bounds.bottom - h * 0.06f
                val domeR = (r - l) / 2f
                val baseCorner = min(w, h) * 0.08f
                path.moveTo(l, b - baseCorner)
                path.lineTo(l, t + domeR)
                path.arcTo(RectF(l, t, r, t + domeR * 2f), 180f, 180f, false)
                path.lineTo(r, b - baseCorner)
                path.quadTo(r, b, r - baseCorner, b)
                path.lineTo(l + baseCorner, b)
                path.quadTo(l, b, l, b - baseCorner)
                path.close()
            }
        }
        return path
    }

    private fun drawGlassCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, strokeW: Float) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BTN_GLASS_FILL
            style = Paint.Style.FILL
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BTN_GLASS_RIM
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        }
        canvas.drawCircle(cx, cy, r, fillPaint)
        canvas.drawCircle(cx, cy, r - strokeW / 2f, rimPaint)
    }

    private fun drawGearIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val stroke = (r * 0.24f).coerceAtLeast(1.2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawCircle(cx, cy, r * 0.56f, paint)
        canvas.drawCircle(cx, cy, r * 0.20f, paint)
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val x1 = cx + cos(angle).toFloat() * r * 0.72f
            val y1 = cy + sin(angle).toFloat() * r * 0.72f
            val x2 = cx + cos(angle).toFloat() * r * 0.98f
            val y2 = cy + sin(angle).toFloat() * r * 0.98f
            canvas.drawLine(x1, y1, x2, y2, paint)
        }
    }
}
