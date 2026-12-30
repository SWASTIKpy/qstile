package com.qstile.coloros.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.qstile.coloros.widgets.WidgetSizeHelper
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Android Canvas renderer for Squircle and Circle Photo Widgets.
 * Renders at exact 1:1 aspect ratio so photos never stretch and circles stay perfectly round.
 */
object PhotoWidgetBitmaps {

    private const val COLOR_FRAME_FILL = 0xFF1C1C1E.toInt()
    private const val COLOR_FRAME_RIM = 0xFF2E2E32.toInt()
    private const val COLOR_FULLBLEED_RIM = 0x2EFFFFFF // subtle top-lit 0.8dp glass edge
    private const val COLOR_EMPTY_TEXT = 0xFF8E8E93.toInt()

    fun render(
        context: Context,
        shape: PhotoShape,
        photoPath: String?,
        grayscale: Boolean,
        frameEnabled: Boolean,
        widthDp: Float,
        heightDp: Float
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            minWidthDp = 100f,
            minHeightDp = 100f
        )
        val u = spec.unitPx
        val w = spec.widthPx.toFloat()
        val h = spec.heightPx.toFloat()

        // Strict Binder-safe budget: widthPx * heightPx <= 160_000 (~640 KB ARGB_8888 max)
        // while strictly preserving exact 1:1 widget aspect ratio so shapes never stretch.
        val maxPixels = 160_000f
        val pixelCount = w * h
        val areaScale = if (pixelCount > maxPixels) {
            kotlin.math.sqrt(maxPixels / pixelCount)
        } else {
            1f
        }
        val outW = max(2, (w * areaScale).toInt())
        val outH = max(2, (h * areaScale).toInt())
        val su = u * areaScale

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val photoBitmap = photoPath
            ?.let { path -> File(path) }
            ?.takeIf { it.exists() && it.length() > 0L }
            ?.let { file ->
                runCatching {
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    )
                }.getOrNull()
            }

        when (shape) {
            PhotoShape.SQUIRCLE -> drawSquircle(
                canvas = canvas,
                width = outW.toFloat(),
                height = outH.toFloat(),
                u = su,
                photo = photoBitmap,
                grayscale = grayscale,
                frameEnabled = frameEnabled
            )

            PhotoShape.CIRCLE -> drawCircle(
                canvas = canvas,
                width = outW.toFloat(),
                height = outH.toFloat(),
                u = su,
                photo = photoBitmap,
                grayscale = grayscale,
                frameEnabled = frameEnabled
            )
        }

        photoBitmap?.recycle()
        return bitmap
    }

    private fun drawSquircle(
        canvas: Canvas,
        width: Float,
        height: Float,
        u: Float,
        photo: Bitmap?,
        grayscale: Boolean,
        frameEnabled: Boolean
    ) {
        val rimWidth = 0.8f * u
        val halfRim = rimWidth / 2f
        val outerRadius = (24f * u).coerceAtMost(min(width, height) / 2f)
        val outerRect = RectF(halfRim, halfRim, width - halfRim, height - halfRim)

        if (photo == null) {
            drawEmptyCard(canvas, outerRect, outerRadius, rimWidth, u, width / 2f, height / 2f)
            return
        }

        val photoPaint = buildPhotoPaint(grayscale)

        if (frameEnabled) {
            // Matte #1C1C1E ColorOS frame + 0.8dp #2E2E32 outer rim + 16dp inner photo corners
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_FILL
                style = Paint.Style.FILL
            }
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_RIM
                style = Paint.Style.STROKE
                strokeWidth = rimWidth
            }
            canvas.drawRoundRect(outerRect, outerRadius, outerRadius, framePaint)
            canvas.drawRoundRect(outerRect, outerRadius, outerRadius, rimPaint)

            val pad = (10f * u).coerceAtMost(min(width, height) * 0.14f)
            val innerRect = RectF(pad, pad, width - pad, height - pad)
            val innerRadius = (16f * u).coerceAtMost(min(innerRect.width(), innerRect.height()) / 2f)
            val innerClip = Path().apply {
                addRoundRect(innerRect, innerRadius, innerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(innerClip)
            drawCenterCrop(canvas, photo, innerRect, photoPaint)
            canvas.restore()
        } else {
            val fullRect = RectF(0f, 0f, width, height)
            val clip = Path().apply {
                addRoundRect(fullRect, outerRadius, outerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clip)
            drawCenterCrop(canvas, photo, fullRect, photoPaint)
            canvas.restore()

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FULLBLEED_RIM
                style = Paint.Style.STROKE
                strokeWidth = rimWidth
            }
            canvas.drawRoundRect(outerRect, outerRadius, outerRadius, rimPaint)
        }
    }

    private fun drawCircle(
        canvas: Canvas,
        width: Float,
        height: Float,
        u: Float,
        photo: Bitmap?,
        grayscale: Boolean,
        frameEnabled: Boolean
    ) {
        val diameter = min(width, height)
        val cx = width / 2f
        val cy = height / 2f
        val rimWidth = 0.8f * u
        val outerRadius = (diameter / 2f - rimWidth / 2f).coerceAtLeast(1f)

        if (photo == null) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_FILL
                style = Paint.Style.FILL
            }
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_RIM
                style = Paint.Style.STROKE
                strokeWidth = rimWidth
            }
            canvas.drawCircle(cx, cy, outerRadius, fillPaint)
            canvas.drawCircle(cx, cy, outerRadius, rimPaint)
            drawEmptyContent(canvas, cx, cy, u)
            return
        }

        val photoPaint = buildPhotoPaint(grayscale)

        if (frameEnabled) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_FILL
                style = Paint.Style.FILL
            }
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FRAME_RIM
                style = Paint.Style.STROKE
                strokeWidth = rimWidth
            }
            canvas.drawCircle(cx, cy, outerRadius, ringPaint)
            canvas.drawCircle(cx, cy, outerRadius, rimPaint)

            val pad = (10f * u).coerceAtMost(diameter * 0.14f)
            val innerRadius = (outerRadius - pad).coerceAtLeast(1f)
            val innerRect = RectF(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius)
            val innerClip = Path().apply {
                addCircle(cx, cy, innerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(innerClip)
            drawCenterCrop(canvas, photo, innerRect, photoPaint)
            canvas.restore()
        } else {
            val fullRadius = (diameter / 2f).coerceAtLeast(1f)
            val fullRect = RectF(cx - fullRadius, cy - fullRadius, cx + fullRadius, cy + fullRadius)
            val clip = Path().apply {
                addCircle(cx, cy, fullRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clip)
            drawCenterCrop(canvas, photo, fullRect, photoPaint)
            canvas.restore()

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_FULLBLEED_RIM
                style = Paint.Style.STROKE
                strokeWidth = rimWidth
            }
            canvas.drawCircle(cx, cy, outerRadius, rimPaint)
        }
    }

    private fun drawEmptyCard(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        rimWidth: Float,
        u: Float,
        cx: Float,
        cy: Float
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FRAME_FILL
            style = Paint.Style.FILL
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FRAME_RIM
            style = Paint.Style.STROKE
            strokeWidth = rimWidth
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
        drawEmptyContent(canvas, cx, cy, u)
    }

    private fun drawEmptyContent(canvas: Canvas, cx: Float, cy: Float, u: Float) {
        val plusHalf = 9f * u
        val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 2f * u
            strokeCap = Paint.Cap.ROUND
        }
        val iconCenterY = cy - 10f * u
        canvas.drawLine(cx - plusHalf, iconCenterY, cx + plusHalf, iconCenterY, plusPaint)
        canvas.drawLine(cx, iconCenterY - plusHalf, cx, iconCenterY + plusHalf, plusPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMPTY_TEXT
            textSize = 12.5f * u
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText("Add photos", cx, cy + 16f * u, textPaint)
    }

    private fun buildPhotoPaint(grayscale: Boolean): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (grayscale) {
                // Monochrome saturation=0 + subtle 1.05x contrast boost for filmic clarity
                val contrast = 1.05f
                val translate = (-0.5f * contrast + 0.5f) * 255f
                val desat = ColorMatrix().apply { setSaturation(0f) }
                val contrastMatrix = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                desat.postConcat(contrastMatrix)
                colorFilter = ColorMatrixColorFilter(desat)
            }
        }

    private fun drawCenterCrop(canvas: Canvas, source: Bitmap, dest: RectF, paint: Paint) {
        val scale = max(dest.width() / source.width.toFloat(), dest.height() / source.height.toFloat())
        val scaledW = source.width * scale
        val scaledH = source.height * scale
        val dx = dest.left + (dest.width() - scaledW) / 2f
        val dy = dest.top + (dest.height() - scaledH) / 2f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        canvas.drawBitmap(source, matrix, paint)
    }
}
