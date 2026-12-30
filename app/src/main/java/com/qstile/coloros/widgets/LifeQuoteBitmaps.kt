package com.qstile.coloros.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import com.qstile.coloros.R
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Android Canvas bitmap renderers for the Time to Live, Time to Die, and Quote widgets.
 * Strictly binds real raster photographs for the Quote widget (never procedural black holes).
 */
object LifeQuoteBitmaps {

    private const val COLOR_BOARD_FILL = 0x0DFFFFFF       // rgba(255, 255, 255, 0.05)
    private const val COLOR_BOARD_BORDER = 0x14FFFFFF     // rgba(255, 255, 255, 0.08)
    private const val COLOR_DOT_FILLED = Color.WHITE      // #FFFFFF
    private const val COLOR_DOT_DIM = 0x26FFFFFF          // rgba(255, 255, 255, 0.15)

    // Navy-blue tint overlay (~30% blend) matching the slate-navy widget card palette
    private const val COLOR_TINT_NAVY = 0x4D1B3B7B
    private const val COLOR_TINT_BLUE = 0x3D2575FC

    /**
     * Renders the recessed dark rounded dot board spanning the top area of both lifespan widgets.
     * - Time to Live: filledDots = remainingYears (white), dimmed = lived years
     * - Time to Die:  filledDots = currentAge (white), dimmed = remaining years
     */
    fun renderLifespanDotBoardBitmap(
        context: Context,
        totalDots: Int,
        filledDots: Int,
        widthDp: Float = 280f,
        heightDp: Float = 56f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 120f,
            minHeightDp = 42f
        )
        val u = spec.unitPx
        val width = spec.widthPx
        val height = spec.heightPx

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val borderPx = 1f * u
        val halfBorder = borderPx / 2f
        val outerRadius = 11f * u

        val rect = RectF(halfBorder, halfBorder, width - halfBorder, height - halfBorder)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BOARD_FILL
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BOARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = borderPx
        }
        canvas.drawRoundRect(rect, outerRadius, outerRadius, fillPaint)
        canvas.drawRoundRect(rect, outerRadius, outerRadius, borderPaint)

        val safeTotal = totalDots.coerceAtLeast(1)
        val safeFilled = filledDots.coerceIn(0, safeTotal)

        val padH = 10f * u
        val padV = 7.5f * u
        val innerW = (width - padH * 2f).coerceAtLeast(1f)
        val innerH = (height - padV * 2f).coerceAtLeast(1f)

        // Choose balanced columns/rows for the board aspect ratio so dots look generous & crisp
        val targetAspect = innerW / innerH
        var bestCols = 20
        var bestRows = ceil(safeTotal / 20.0).toInt()
        var bestScore = Float.MAX_VALUE

        val approxCols = sqrt(safeTotal * targetAspect).roundToInt().coerceIn(5, safeTotal)
        for (c in (approxCols - 6).coerceAtLeast(5)..(approxCols + 8).coerceAtMost(safeTotal)) {
            val r = ceil(safeTotal / c.toDouble()).toInt()
            val cellW = innerW / c
            val cellH = innerH / r
            // Prefer squarish cells and minimal trailing empty slots
            val aspectPenalty = kotlin.math.abs((cellW / cellH) - 1f) * 2.2f
            val emptySlots = (c * r - safeTotal).toFloat() / safeTotal.toFloat()
            val score = aspectPenalty + emptySlots * 1.6f
            if (score < bestScore) {
                bestScore = score
                bestCols = c
                bestRows = r
            }
        }

        val cellW = innerW / bestCols
        val cellH = innerH / bestRows
        val dotRadius = (min(cellW, cellH) * 0.34f).coerceIn(1.8f * u, 5.5f * u)

        val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_FILLED
            style = Paint.Style.FILL
        }
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DOT_DIM
            style = Paint.Style.FILL
        }

        for (i in 0 until safeTotal) {
            val col = i % bestCols
            val row = i / bestCols
            val cx = padH + cellW * (col + 0.5f)
            val cy = padV + cellH * (row + 0.5f)
            canvas.drawCircle(cx, cy, dotRadius, if (i < safeFilled) filledPaint else dimPaint)
        }

        return bitmap
    }

    /**
     * Renders the real photographic background layer for the Quote widget:
     * - Left ~60% reading area stays completely transparent over the deep slate-navy card surface
     * - Right ~40-50% displays the real photo (gargantua.jpg, m87.jpg @ 2.4x crop, or user photo)
     * - Applies ~30% navy/blue tint blend and smooth multi-directional alpha fade toward the
     *   reading area and outer rounded card borders.
     *
     * Kept at 480x236px (~453 KB ARGB_8888) to stay safely under Android's 1 MB RemoteViews limit.
     */
    fun renderQuotePhotoBitmap(
        context: Context,
        preset: QuoteImagePreset,
        customPhotoPath: String?,
        outWidth: Int = 480,
        outHeight: Int = 236
    ): Bitmap {
        val safeW = max(120, outWidth)
        val safeH = max(80, outHeight)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val w = safeW.toFloat()
        val h = safeH.toFloat()

        val source = loadRealSourceBitmap(context, preset, customPhotoPath) ?: return output

        // Render photo + navy tint + multi-directional alpha fade inside an offscreen layer
        val layerId = canvas.saveLayer(0f, 0f, w, h, null)

        val zoneLeft = w * 0.34f
        val zoneRect = RectF(zoneLeft, 0f, w, h)
        val drawMatrix = Matrix()

        when (preset) {
            QuoteImagePreset.M87 -> {
                // Programmatic 2.4x zoom centered on the glowing EHT M87* ring so outer black borders vanish
                val baseScale = max(
                    zoneRect.width() / source.width.toFloat(),
                    zoneRect.height() / source.height.toFloat()
                )
                val zoomedScale = baseScale * 2.4f
                val focalX = source.width * 0.50f
                val focalY = source.height * 0.45f
                val targetCenterX = zoneLeft + zoneRect.width() * 0.56f
                val targetCenterY = h * 0.50f
                drawMatrix.postScale(zoomedScale, zoomedScale)
                drawMatrix.postTranslate(
                    targetCenterX - focalX * zoomedScale,
                    targetCenterY - focalY * zoomedScale
                )
            }

            QuoteImagePreset.GARGANTUA -> {
                // Real Interstellar Gargantua aspectFill biased slightly toward the luminous disk
                val scale = max(
                    zoneRect.width() / source.width.toFloat(),
                    zoneRect.height() / source.height.toFloat()
                )
                val scaledW = source.width * scale
                val scaledH = source.height * scale
                val tx = zoneLeft - (scaledW - zoneRect.width()) * 0.68f
                val ty = (h - scaledH) * 0.50f
                drawMatrix.postScale(scale, scale)
                drawMatrix.postTranslate(tx, ty)
            }

            QuoteImagePreset.CUSTOM -> {
                // User gallery photo centered via aspectFill in the right image zone
                val scale = max(
                    zoneRect.width() / source.width.toFloat(),
                    zoneRect.height() / source.height.toFloat()
                )
                val scaledW = source.width * scale
                val scaledH = source.height * scale
                val tx = zoneLeft - (scaledW - zoneRect.width()) * 0.50f
                val ty = (h - scaledH) * 0.50f
                drawMatrix.postScale(scale, scale)
                drawMatrix.postTranslate(tx, ty)
            }
        }

        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, drawMatrix, photoPaint)
        source.recycle()

        // Navy-blue color tint overlay (~30% blend) strictly over the photo pixels
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            shader = LinearGradient(
                zoneLeft,
                0f,
                w,
                h,
                COLOR_TINT_NAVY,
                COLOR_TINT_BLUE,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, tintPaint)

        // Multi-directional alpha fade mask:
        // 1) Horizontal: 100% transparent across left text area -> smooth reveal -> subtle right-edge feather
        val horizontalMask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(
                0f,
                0f,
                w,
                0f,
                intArrayOf(
                    0x00FFFFFF,
                    0x00FFFFFF,
                    0x99FFFFFF.toInt(),
                    0xFFFFFFFF.toInt(),
                    0xFFFFFFFF.toInt(),
                    0x9EFFFFFF.toInt()
                ),
                floatArrayOf(0f, 0.36f, 0.54f, 0.68f, 0.88f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, horizontalMask)

        // 2) Vertical feathering so photo softens cleanly into the top/bottom rounded card borders
        val verticalMask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                intArrayOf(
                    0x8FFFFFFF.toInt(),
                    0xFFFFFFFF.toInt(),
                    0xFFFFFFFF.toInt(),
                    0x8FFFFFFF.toInt()
                ),
                floatArrayOf(0f, 0.16f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, verticalMask)

        canvas.restoreToCount(layerId)
        return output
    }

    private fun loadRealSourceBitmap(
        context: Context,
        preset: QuoteImagePreset,
        customPhotoPath: String?
    ): Bitmap? {
        if (preset == QuoteImagePreset.CUSTOM && !customPhotoPath.isNullOrBlank()) {
            val file = File(customPhotoPath)
            if (file.isFile) {
                return BitmapFactory.decodeFile(file.absolutePath)
            }
        }
        val resId = when (preset) {
            QuoteImagePreset.M87 -> R.drawable.m87
            else -> R.drawable.gargantua
        }
        return BitmapFactory.decodeResource(context.resources, resId)
    }
}
