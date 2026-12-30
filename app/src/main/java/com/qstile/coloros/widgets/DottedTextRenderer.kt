package com.qstile.coloros.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Zero-bloat procedural 5×7 LED dot-matrix text renderer inspired by Nothing OS dotted typography.
 * Dynamically solves the largest dot pitch that fits the live widget width & height so resizing
 * from 4×2 to 4×3 / 4×4 visibly scales dotted quotes up while staying strictly under 320 KB.
 */
object DottedTextRenderer {

    private const val GLYPH_W = 5
    private const val GLYPH_H = 7
    private const val MAX_BITMAP_PIXELS = 80_000f // <= ~320 KB ARGB_8888

    // Compact 5×7 uppercase bitmap font (each row is a 5-bit mask, MSB = left column).
    private val GLYPHS: Map<Char, IntArray> = mapOf(
        'A' to intArrayOf(0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001),
        'B' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10001, 0b10001, 0b11110),
        'C' to intArrayOf(0b01110, 0b10001, 0b10000, 0b10000, 0b10000, 0b10001, 0b01110),
        'D' to intArrayOf(0b11110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b11110),
        'E' to intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b11111),
        'F' to intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b10000),
        'G' to intArrayOf(0b01110, 0b10001, 0b10000, 0b10111, 0b10001, 0b10001, 0b01111),
        'H' to intArrayOf(0b10001, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001),
        'I' to intArrayOf(0b01110, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
        'J' to intArrayOf(0b00111, 0b00010, 0b00010, 0b00010, 0b10010, 0b10010, 0b01100),
        'K' to intArrayOf(0b10001, 0b10010, 0b10100, 0b11000, 0b10100, 0b10010, 0b10001),
        'L' to intArrayOf(0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b11111),
        'M' to intArrayOf(0b10001, 0b11011, 0b10101, 0b10101, 0b10001, 0b10001, 0b10001),
        'N' to intArrayOf(0b10001, 0b11001, 0b10101, 0b10011, 0b10001, 0b10001, 0b10001),
        'O' to intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110),
        'P' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10000, 0b10000, 0b10000),
        'Q' to intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10101, 0b10010, 0b01101),
        'R' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10100, 0b10010, 0b10001),
        'S' to intArrayOf(0b01111, 0b10000, 0b10000, 0b01110, 0b00001, 0b00001, 0b11110),
        'T' to intArrayOf(0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100),
        'U' to intArrayOf(0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110),
        'V' to intArrayOf(0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01010, 0b00100),
        'W' to intArrayOf(0b10001, 0b10001, 0b10001, 0b10101, 0b10101, 0b11011, 0b10001),
        'X' to intArrayOf(0b10001, 0b10001, 0b01010, 0b00100, 0b01010, 0b10001, 0b10001),
        'Y' to intArrayOf(0b10001, 0b10001, 0b01010, 0b00100, 0b00100, 0b00100, 0b00100),
        'Z' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b10000, 0b11111),
        '0' to intArrayOf(0b01110, 0b10011, 0b10101, 0b10101, 0b11001, 0b10001, 0b01110),
        '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
        '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
        '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
        '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
        '5' to intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b00001, 0b00001, 0b11110),
        '6' to intArrayOf(0b01110, 0b10000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110),
        '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
        '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
        '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00001, 0b01110),
        '.' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b01100),
        ',' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00100, 0b00100, 0b01000),
        '!' to intArrayOf(0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00000, 0b00100),
        '?' to intArrayOf(0b01110, 0b10001, 0b00010, 0b00100, 0b00100, 0b00000, 0b00100),
        '\'' to intArrayOf(0b00100, 0b00100, 0b01000, 0b00000, 0b00000, 0b00000, 0b00000),
        '"' to intArrayOf(0b01010, 0b01010, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000),
        '-' to intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000),
        '—' to intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000),
        ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
        ';' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b01000),
        '/' to intArrayOf(0b00001, 0b00010, 0b00010, 0b00100, 0b01000, 0b01000, 0b10000),
        '(' to intArrayOf(0b00010, 0b00100, 0b01000, 0b01000, 0b01000, 0b00100, 0b00010),
        ')' to intArrayOf(0b01000, 0b00100, 0b00010, 0b00010, 0b00010, 0b00100, 0b01000),
        '&' to intArrayOf(0b01100, 0b10010, 0b10100, 0b01000, 0b10101, 0b10010, 0b01101),
        ' ' to intArrayOf(0, 0, 0, 0, 0, 0, 0)
    )

    fun render(
        context: Context,
        text: String,
        maxWidthDp: Float = 256f,
        maxHeightDp: Float = 86f,
        maxLines: Int = 16,
        dotColor: Int = 0xFFF5F5F7.toInt()
    ): Bitmap? = try {
        val availW = maxWidthDp.coerceAtLeast(120f)
        val availH = maxHeightDp.coerceAtLeast(48f)
        val pxPerDp = minOf(2.0f, sqrt(MAX_BITMAP_PIXELS / (availW * availH)))
        val bufW = (availW * pxPerDp).roundToInt().coerceIn(180, 560)
        val bufH = (availH * pxPerDp).roundToInt().coerceIn(72, 420)

        val normalized = text
            .uppercase()
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace('…', '.')
            .trim()
            .ifEmpty { "QUOTE" }

        // Keep short quotes bold without turning a 1-word quote into a wall-sized banner.
        val minCols = if (availH >= 150f) 9 else 11
        val maxCols = 30
        var chosenLines: List<String> = emptyList()
        var chosenUnit = 1.6f
        var chosenNeededH = bufH.toFloat()

        var found = false
        for (cols in minCols..maxCols) {
            val unitSpan = (bufW.toFloat() - 4f) / (cols * (GLYPH_W + 1.5f))
            val dotR = (unitSpan * 0.42f).coerceAtLeast(0.8f)
            val pad = dotR * 1.35f
            val lineStepY = (GLYPH_H + 3.2f) * unitSpan
            val shadowOffset = (unitSpan * 0.35f).coerceAtLeast(0.6f)
            val usableCols = max(6, ((bufW - pad * 2f - shadowOffset) / ((GLYPH_W + 1.5f) * unitSpan)).toInt())

            val lines = wrapText(normalized, usableCols, maxLines = 99)
            val neededH = lines.size * lineStepY - 2.2f * unitSpan + pad * 2f + shadowOffset
            if (lines.size <= maxLines && neededH <= bufH) {
                chosenLines = lines
                chosenUnit = unitSpan
                chosenNeededH = neededH
                found = true
                break
            }
        }

        if (!found) {
            val unitSpan = (bufW.toFloat() - 4f) / (maxCols * (GLYPH_W + 1.5f))
            val dotR = (unitSpan * 0.42f).coerceAtLeast(0.8f)
            val pad = dotR * 1.35f
            val lineStepY = (GLYPH_H + 3.2f) * unitSpan
            val shadowOffset = (unitSpan * 0.35f).coerceAtLeast(0.6f)
            val usableCols = max(6, ((bufW - pad * 2f - shadowOffset) / ((GLYPH_W + 1.5f) * unitSpan)).toInt())
            val fitLines = max(1, ((bufH - pad * 2f - shadowOffset + 2.2f * unitSpan) / lineStepY).toInt())
                .coerceAtMost(maxLines)
            chosenLines = wrapText(normalized, usableCols, maxLines = fitLines)
            chosenUnit = unitSpan
            chosenNeededH = chosenLines.size * lineStepY - 2.2f * unitSpan + pad * 2f + shadowOffset
        }

        val charAdvance = (GLYPH_W + 1.5f) * chosenUnit
        val lineStepY = (GLYPH_H + 3.2f) * chosenUnit
        val dotR = (chosenUnit * 0.42f).coerceAtLeast(0.8f)
        val pad = dotR * 1.35f
        val shadowOffset = (chosenUnit * 0.35f).coerceAtLeast(0.6f)

        // Exact buffer width ensures match_parent + adjustViewBounds maps 1:1 to widget dp width.
        val h = ceil(chosenNeededH).toInt().coerceIn(24, bufH)
        val bitmap = Bitmap.createBitmap(bufW, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x8C000000.toInt()
            style = Paint.Style.FILL
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xD9000000.toInt()
            style = Paint.Style.FILL
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            style = Paint.Style.FILL
        }

        chosenLines.forEachIndexed { lineIdx, line ->
            val baseY = pad + lineIdx * lineStepY
            var cursorX = pad
            for (ch in line) {
                val glyph = GLYPHS[ch] ?: GLYPHS[' ']!!
                for (row in 0 until GLYPH_H) {
                    val bits = glyph[row]
                    if (bits == 0) continue
                    val cy = baseY + row * chosenUnit
                    for (col in 0 until GLYPH_W) {
                        if ((bits and (1 shl (GLYPH_W - 1 - col))) != 0) {
                            val cx = cursorX + col * chosenUnit
                            if (cx + dotR <= bufW && cy + dotR <= h) {
                                canvas.drawCircle(cx, cy + shadowOffset, dotR * 1.32f, haloPaint)
                                canvas.drawCircle(cx, cy + shadowOffset, dotR, shadowPaint)
                                canvas.drawCircle(cx, cy, dotR, dotPaint)
                            }
                        }
                    }
                }
                cursorX += charAdvance
                if (cursorX > bufW) break
            }
        }

        bitmap
    } catch (_: Throwable) {
        null
    }

    private fun wrapText(text: String, maxChars: Int, maxLines: Int): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            if (lines.size >= maxLines) break
            if (current.isEmpty()) {
                current.append(if (word.length > maxChars) word.take(maxChars) else word)
            } else if (current.length + 1 + word.length <= maxChars) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(if (word.length > maxChars) word.take(maxChars) else word)
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        // Append subtle ellipsis if truncated
        val joinedOriginal = words.joinToString(" ")
        val joinedWrapped = lines.joinToString(" ")
        if (joinedWrapped.length < joinedOriginal.length && lines.isNotEmpty()) {
            val last = lines.last()
            lines[lines.lastIndex] = if (last.length >= maxChars) {
                last.dropLast(1) + "."
            } else {
                min(last.length, maxChars).let { "$last.." }.take(maxChars)
            }
        }
        return lines
    }
}
