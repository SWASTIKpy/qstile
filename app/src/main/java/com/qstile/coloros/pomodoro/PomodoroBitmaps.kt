package com.qstile.coloros.pomodoro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import com.qstile.coloros.widgets.WidgetSizeHelper
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Full-card proportional ColorOS 17 Living Flow glass renderer for the Pomodoro widget.
 * Every padding, button, font, and hourglass dimension scales strictly off minSide = min(w, h)
 * so both 2x2 and 4x4 look balanced with zero edge clipping or tiny huddled controls.
 */
object PomodoroBitmaps {

    private const val COLOR_CARD_TOP = 0xFF1E2026.toInt()
    private const val COLOR_CARD_BOTTOM = 0xFF121318.toInt()
    private const val COLOR_RIM_TOP = 0x42FFFFFF
    private const val COLOR_RIM_BOTTOM = 0x16FFFFFF
    private const val COLOR_GLASS_FILL = 0x14FFFFFF
    private const val COLOR_GLASS_BORDER_TOP = 0x33FFFFFF
    private const val COLOR_GLASS_BORDER_BOT = 0x12FFFFFF
    private const val COLOR_BTN_GLASS_FILL = 0xFF28292E.toInt()
    private const val COLOR_BTN_GLASS_RIM = 0x26FFFFFF

    fun renderFullWidgetCard(
        context: Context,
        config: PomodoroConfig,
        elapsedFraction: Float,
        widthDp: Float,
        heightDp: Float
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(context, widthDp, heightDp, 110f, 110f)
        // Binder-safe budget (~640 KB ARGB_8888 max) preserving exact 1:1 aspect ratio
        val maxPixels = 160_000f
        val areaScale = if (spec.widthPx.toFloat() * spec.heightPx.toFloat() > maxPixels) {
            sqrt(maxPixels / (spec.widthPx.toFloat() * spec.heightPx.toFloat()))
        } else {
            1f
        }
        val w = max(2, (spec.widthPx * areaScale).toInt())
        val h = max(2, (spec.heightPx * areaScale).toInt())
        val wf = w.toFloat()
        val hf = h.toFloat()
        val minSide = min(wf, hf)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accent = config.activeAccentColor
        val gradTop = config.activeGradTop
        val gradBot = config.activeGradBottom

        // 1. Card glass surface + Living Flow diagonal ambient glow + specular rim
        val rimW = (minSide * 0.006f).coerceAtLeast(1.1f)
        val halfRim = rimW / 2f
        val cornerR = minSide * 0.165f
        val cardRect = RectF(halfRim, halfRim, wf - halfRim, hf - halfRim)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, wf, hf, COLOR_CARD_TOP, COLOR_CARD_BOTTOM, Shader.TileMode.CLAMP)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, basePaint)

        val rgb = accent and 0x00FFFFFF
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.24f,
                hf * 0.18f,
                max(wf, hf) * 0.72f,
                0x2B000000 or rgb,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        val cardClip = Path().apply { addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(cardClip)
        canvas.drawRoundRect(cardRect, cornerR, cornerR, glowPaint)
        canvas.restore()

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, hf, COLOR_RIM_TOP, COLOR_RIM_BOTTOM, Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = rimW
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, rimPaint)

        // 2. Proportional safe inset padding (clears 26dp corners completely on 2x2!)
        val pad = minSide * 0.085f

        // 3. Top Header Band (aligned horizontally on gear centerline)
        val gearD = minSide * 0.15f
        val gearR = gearD / 2f
        val gearCx = wf - pad - gearR
        val headerCy = pad + gearR
        val topHeaderBottom = headerCy + gearR

        // Status dot with soft ambient glow
        val dotR = minSide * 0.022f
        val dotCx = pad + dotR * 1.4f
        val dotGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(dotCx, headerCy, dotR * 2.4f, 0x70000000 or rgb, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(dotCx, headerCy, dotR * 2.4f, dotGlow)
        val dotCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.FILL
        }
        canvas.drawCircle(dotCx, headerCy, dotR, dotCore)

        // Heading text (scales crisply from 2x2 up to 4x4)
        val headingLeft = dotCx + dotR * 2.1f
        val headingMaxW = (gearCx - gearR - pad * 0.5f - headingLeft).coerceAtLeast(16f)
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD1D1D6.toInt()
            textSize = (minSide * 0.072f).coerceAtLeast(10f)
            letterSpacing = 0.08f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val ellipsizedHeading = TextUtils.ellipsize(
            config.activeHeading.uppercase(),
            headingPaint,
            headingMaxW,
            TextUtils.TruncateAt.END
        ).toString()
        val hfm = headingPaint.fontMetrics
        canvas.drawText(
            ellipsizedHeading,
            headingLeft,
            headerCy - (hfm.ascent + hfm.descent) / 2f,
            headingPaint
        )

        // Top-right frosted settings gear circle
        drawGlassCircle(canvas, gearCx, headerCy, gearR, rimW)
        drawGearIcon(canvas, gearCx, headerCy, gearR * 0.50f, 0xFF8E8E93.toInt())

        // 4. Bottom Control Row Band (generous horizontal spread + zero clipping)
        val playD = minSide * 0.21f
        val playR = playD / 2f
        val sideD = minSide * 0.175f
        val sideR = sideD / 2f
        val btnCy = hf - pad - playR
        val bottomControlsTop = btnCy - playR

        val playCx = wf * 0.50f
        val leftCx = (wf * 0.24f).coerceAtLeast(pad + sideR)
        val rightCx = (wf * 0.76f).coerceAtMost(wf - pad - sideR)

        // Left button: Reset
        drawGlassCircle(canvas, leftCx, btnCy, sideR, rimW)
        drawResetIcon(canvas, leftCx, btnCy, sideR * 0.44f, Color.WHITE)

        // Center primary button: Play / Pause (luminous gradient + subtle specular top sheen)
        val playPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                playCx,
                btnCy - playR,
                playCx,
                btnCy + playR,
                gradTop,
                gradBot,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawCircle(playCx, btnCy, playR, playPaint)
        val playSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                playCx,
                btnCy - playR,
                playCx,
                btnCy,
                0x36FFFFFF,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = (rimW * 1.15f).coerceAtLeast(1.1f)
        }
        canvas.drawCircle(playCx, btnCy, playR - rimW * 0.6f, playSheen)
        if (config.isRunning) {
            drawPauseIcon(canvas, playCx, btnCy, playR * 0.42f, Color.WHITE)
        } else {
            drawPlayIcon(canvas, playCx, btnCy, playR * 0.44f, Color.WHITE)
        }

        // Right button: Phase / Timer switch
        drawGlassCircle(canvas, rightCx, btnCy, sideR, rimW)
        drawStopwatchIcon(canvas, rightCx, btnCy, sideR * 0.45f, Color.WHITE)

        // 5. Center Hourglass / Digital Progress Pill Safe Zone
        val zoneTop = topHeaderBottom + hf * 0.05f
        val zoneBottom = bottomControlsTop - hf * 0.06f
        val availH = (zoneBottom - zoneTop).coerceAtLeast(minSide * 0.16f)
        val zoneCy = (zoneTop + zoneBottom) / 2f

        if (config.style == PomodoroStyle.SAND_CLOCK) {
            val hourglassMaxH = min(availH, hf * 0.44f)
            val hourglassMaxW = (wf - pad * 2f) * 0.68f
            drawLiquidGlassHourglass(
                canvas = canvas,
                cx = wf / 2f,
                cy = zoneCy,
                maxW = hourglassMaxW,
                maxH = hourglassMaxH,
                elapsedFraction = elapsedFraction,
                gradTopColor = gradTop,
                gradBottomColor = gradBot,
                isRunning = config.isRunning,
                minSide = minSide
            )
        } else {
            // Digital Mode: XML Chronometer/TextView sits centered in this band;
            // Canvas draws the luminous 55%-width pill progress bar cleanly beneath the digits.
            val barW = wf * 0.55f
            val barH = (minSide * 0.030f).coerceIn(4f, 11f)
            val barCy = (zoneBottom - barH * 0.8f).coerceAtLeast(zoneCy + availH * 0.30f)
            drawDigitalProgressPill(
                canvas = canvas,
                cx = wf / 2f,
                cy = barCy,
                width = barW,
                height = barH,
                progress = elapsedFraction,
                gradTopColor = gradTop,
                gradBottomColor = gradBot
            )
        }

        return bitmap
    }

    /**
     * 3D frosted blown-glass hourglass vessel with a continuous connected hollow neck
     * and granular sand funnel/dune physics (concave crater, peaked mound, falling grains,
     * and deterministic quartz micro-grain stipple texture).
     */
    private fun drawLiquidGlassHourglass(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        maxW: Float,
        maxH: Float,
        elapsedFraction: Float,
        gradTopColor: Int,
        gradBottomColor: Int,
        isRunning: Boolean,
        minSide: Float
    ) {
        val vesselH = maxH.coerceAtLeast(24f)
        val vesselW = min(maxW, vesselH * 0.72f).coerceAtLeast(18f)
        val halfW = vesselW / 2f
        val topY = cy - vesselH / 2f
        val botY = cy + vesselH / 2f
        val neckHalfW = vesselW * 0.07f // Connected hollow neck = 14% of vessel width
        val cornerR = vesselW * 0.08f

        val outerVessel = buildHourglassVesselPath(cx, topY, botY, halfW, neckHalfW, cornerR)

        // Inner sand chamber inset so the thick frosted glass wall wraps cleanly around the sand
        val inset = vesselW * 0.045f
        val innerHalfW = (halfW - inset).coerceAtLeast(6f)
        val innerTopY = topY + inset * 0.92f
        val innerBotY = botY - inset * 0.92f
        val innerNeckHalfW = (neckHalfW - inset * 0.35f).coerceAtLeast(vesselW * 0.032f)
        val innerCornerR = (cornerR * 0.65f).coerceAtLeast(1.5f)
        val innerChamber = buildHourglassVesselPath(cx, innerTopY, innerBotY, innerHalfW, innerNeckHalfW, innerCornerR)

        val accentRgb = gradBottomColor and 0x00FFFFFF
        val isBluePhase = Color.blue(gradBottomColor) > Color.red(gradBottomColor)
        val sandEdgeColor = if (isBluePhase) 0xFF155EEF.toInt() else 0xFFC81E45.toInt()
        val sandCoreColor = if (isBluePhase) 0xFF58C7FF.toInt() else 0xFFFF7A59.toInt()
        val grainLightColor = 0x55FFFFFF
        val grainDarkColor = 0x35000000

        // 1. Ambient outer aura (soft 14% accent glow behind the vessel)
        val auraRadius = (minSide * 0.04f).coerceIn(2f, 14f)
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (0x24 shl 24) or accentRgb // ~14% alpha
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter(auraRadius, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(outerVessel, auraPaint)

        // 2. Deep dark glass interior base
        val glassInteriorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, topY, cx, botY,
                0xFF191C24.toInt(),
                0xFF12141A.toInt(),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(outerVessel, glassInteriorPaint)

        // 3. Inner frosted glass wall depth (clipped soft thick perimeter glow)
        canvas.save()
        canvas.clipPath(outerVessel)
        val frostBlur = (vesselW * 0.042f).coerceIn(1.5f, 12f)
        val frostWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x29FFFFFF // ~16% white
            style = Paint.Style.STROKE
            strokeWidth = vesselW * 0.10f
            maskFilter = BlurMaskFilter(frostBlur, BlurMaskFilter.Blur.NORMAL)
        }
        val frostAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (0x33 shl 24) or accentRgb // ~20% accent tint
            style = Paint.Style.STROKE
            strokeWidth = vesselW * 0.09f
            maskFilter = BlurMaskFilter(frostBlur * 1.15f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(outerVessel, frostAccentPaint)
        canvas.drawPath(outerVessel, frostWhitePaint)
        canvas.restore()

        // 4. Granular sand physics (strictly clipped inside the inset inner chamber)
        val clampedElapsed = elapsedFraction.coerceIn(0f, 1f)
        val remaining = (1f - clampedElapsed).coerceIn(0f, 1f)
        val innerBulbH = (cy - innerTopY).coerceAtLeast(8f)
        val sandVolumePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - innerHalfW, cy, cx + innerHalfW, cy,
                intArrayOf(sandEdgeColor, sandCoreColor, sandEdgeColor),
                floatArrayOf(0.06f, 0.50f, 0.94f),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        val sandRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x52FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = (vesselW * 0.013f).coerceIn(0.8f, 1.8f)
            strokeCap = Paint.Cap.ROUND
        }

        // Upper bulb: draining concave funnel crater
        if (remaining > 0.012f) {
            val fillHeight = innerBulbH * remaining
            val wallSandY = (cy - fillHeight).coerceIn(innerTopY + 1f, cy - 1.5f)
            val funnelDepth = min(
                fillHeight * 0.62f,
                innerBulbH * (0.09f + (1f - remaining) * 0.14f)
            )
            val craterBottomY = (wallSandY + funnelDepth).coerceAtMost(cy + innerNeckHalfW * 0.15f)

            val upperSandPath = Path().apply {
                moveTo(cx - innerHalfW - 4f, cy + innerNeckHalfW * 0.35f)
                lineTo(cx - innerHalfW - 4f, wallSandY)
                quadTo(cx, craterBottomY, cx + innerHalfW + 4f, wallSandY)
                lineTo(cx + innerHalfW + 4f, cy + innerNeckHalfW * 0.35f)
                close()
            }
            val upperRim = Path().apply {
                moveTo(cx - innerHalfW, wallSandY)
                quadTo(cx, craterBottomY, cx + innerHalfW, wallSandY)
            }

            canvas.save()
            canvas.clipPath(innerChamber)
            canvas.clipPath(upperSandPath)
            canvas.drawRect(cx - innerHalfW - 4f, wallSandY - 2f, cx + innerHalfW + 4f, cy + 4f, sandVolumePaint)
            drawMicroGrainStipple(
                canvas = canvas,
                left = cx - innerHalfW,
                top = wallSandY,
                right = cx + innerHalfW,
                bottom = cy,
                count = 48,
                grainRadius = (vesselW * 0.0085f).coerceIn(0.65f, 1.4f),
                seed = 42,
                lightColor = grainLightColor,
                darkColor = grainDarkColor
            )
            canvas.restore()

            canvas.save()
            canvas.clipPath(innerChamber)
            canvas.drawPath(upperRim, sandRimPaint)
            canvas.restore()
        }

        // Lower bulb: peaked conical sand dune pile
        var moundPeakY = innerBotY
        if (clampedElapsed > 0.012f) {
            val fillHeight = innerBulbH * clampedElapsed
            val wallSandY = (innerBotY - fillHeight * 0.86f).coerceIn(cy + 2f, innerBotY - 1f)
            val duneLift = min(
                innerBulbH * 0.30f,
                innerBulbH * (0.14f + (1f - clampedElapsed * 0.45f) * 0.16f)
            )
            moundPeakY = (wallSandY - duneLift).coerceAtLeast(cy + innerNeckHalfW * 1.1f)

            val lowerSandPath = Path().apply {
                moveTo(cx - innerHalfW - 4f, innerBotY + 4f)
                lineTo(cx - innerHalfW - 4f, wallSandY)
                cubicTo(
                    cx - innerHalfW * 0.48f, wallSandY - duneLift * 0.16f,
                    cx - innerHalfW * 0.18f, moundPeakY,
                    cx, moundPeakY
                )
                cubicTo(
                    cx + innerHalfW * 0.18f, moundPeakY,
                    cx + innerHalfW * 0.48f, wallSandY - duneLift * 0.16f,
                    cx + innerHalfW + 4f, wallSandY
                )
                lineTo(cx + innerHalfW + 4f, innerBotY + 4f)
                close()
            }
            val lowerRim = Path().apply {
                moveTo(cx - innerHalfW, wallSandY)
                cubicTo(
                    cx - innerHalfW * 0.48f, wallSandY - duneLift * 0.16f,
                    cx - innerHalfW * 0.18f, moundPeakY,
                    cx, moundPeakY
                )
                cubicTo(
                    cx + innerHalfW * 0.18f, moundPeakY,
                    cx + innerHalfW * 0.48f, wallSandY - duneLift * 0.16f,
                    cx + innerHalfW, wallSandY
                )
            }

            canvas.save()
            canvas.clipPath(innerChamber)
            canvas.clipPath(lowerSandPath)
            canvas.drawRect(cx - innerHalfW - 4f, moundPeakY - 2f, cx + innerHalfW + 4f, innerBotY + 4f, sandVolumePaint)
            drawMicroGrainStipple(
                canvas = canvas,
                left = cx - innerHalfW,
                top = moundPeakY,
                right = cx + innerHalfW,
                bottom = innerBotY,
                count = 54,
                grainRadius = (vesselW * 0.0085f).coerceIn(0.65f, 1.4f),
                seed = 108,
                lightColor = grainLightColor,
                darkColor = grainDarkColor
            )
            canvas.restore()

            canvas.save()
            canvas.clipPath(innerChamber)
            canvas.drawPath(lowerRim, sandRimPaint)
            canvas.restore()
        }

        // 5. Discrete falling sand grains (18 particles + splash grains, zero solid line/beam)
        if (isRunning && remaining > 0.012f && moundPeakY > cy + 2f) {
            canvas.save()
            canvas.clipPath(innerChamber)
            val streamStartY = cy - innerNeckHalfW * 0.2f
            val streamEndY = moundPeakY
            val streamSpan = (streamEndY - streamStartY).coerceAtLeast(1f)
            val jitterMax = (vesselW * 0.018f).coerceIn(0.9f, 2.2f)
            val grainBaseR = (vesselW * 0.011f).coerceIn(0.75f, 1.6f)
            val streamRng = Random(77)
            val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

            // 18 falling particles staggered organically, denser near neck & dune tip
            for (i in 0 until 18) {
                val linearT = i / 17f
                val t = if (i < 5) {
                    linearT * 0.55f
                } else if (i > 12) {
                    0.70f + ((i - 13) / 5f) * 0.30f
                } else {
                    linearT
                }
                val py = streamStartY + streamSpan * t
                val spreadScale = 0.5f + t * 0.65f
                val px = cx + (streamRng.nextFloat() * 2f - 1f) * jitterMax * spreadScale
                val pr = grainBaseR * (0.78f + streamRng.nextFloat() * 0.44f)
                val isBright = i % 3 == 0
                grainPaint.color = if (isBright) sandCoreColor else (0xD8 shl 24) or (sandCoreColor and 0x00FFFFFF)
                canvas.drawCircle(px, py, pr, grainPaint)
            }

            // 3 tiny splash grains right above the conical impact peak
            val splashOffsets = floatArrayOf(-jitterMax * 1.9f, jitterMax * 1.7f, -jitterMax * 0.9f)
            val splashLift = floatArrayOf(grainBaseR * 2.2f, grainBaseR * 1.8f, grainBaseR * 3.1f)
            grainPaint.color = sandCoreColor
            for (k in splashOffsets.indices) {
                canvas.drawCircle(
                    cx + splashOffsets[k],
                    (moundPeakY - splashLift[k]).coerceAtLeast(streamStartY),
                    grainBaseR * 0.85f,
                    grainPaint
                )
            }
            canvas.restore()
        }

        // 6. Crisp outer specular glass rim highlight (bright top/bottom, softer along waist)
        val rimStrokeW = (minSide * 0.0095f).coerceIn(1.1f, 2.2f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, topY, cx, botY,
                intArrayOf(0x70FFFFFF, 0x28FFFFFF, 0x28FFFFFF, 0x70FFFFFF),
                floatArrayOf(0f, 0.42f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = rimStrokeW
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(outerVessel, rimPaint)

        // Two subtle curved vertical specular reflection streaks inside the left glass shoulders
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x22FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = (vesselW * 0.022f).coerceIn(1.1f, 2.8f)
            strokeCap = Paint.Cap.ROUND
        }
        val upperStreak = Path().apply {
            moveTo(cx - halfW * 0.81f, topY + vesselH * 0.08f)
            cubicTo(
                cx - halfW * 0.80f, topY + vesselH * 0.21f,
                cx - halfW * 0.58f, topY + vesselH * 0.30f,
                cx - halfW * 0.36f, topY + vesselH * 0.38f
            )
        }
        val lowerStreak = Path().apply {
            moveTo(cx - halfW * 0.36f, botY - vesselH * 0.38f)
            cubicTo(
                cx - halfW * 0.58f, botY - vesselH * 0.30f,
                cx - halfW * 0.80f, botY - vesselH * 0.21f,
                cx - halfW * 0.81f, botY - vesselH * 0.08f
            )
        }
        canvas.drawPath(upperStreak, streakPaint)
        canvas.drawPath(lowerStreak, streakPaint)
    }

    /**
     * Unified symmetrical blown-glass hourglass vessel path with rounded flat bases,
     * short vertical outer walls (~18% of each bulb), and smooth cubic curves into a connected neck.
     */
    private fun buildHourglassVesselPath(
        cx: Float,
        topY: Float,
        botY: Float,
        halfW: Float,
        neckHalfW: Float,
        cornerR: Float
    ): Path {
        val bulbH = (botY - topY) / 2f
        val cy = (topY + botY) / 2f
        val wallEnd = bulbH * 0.18f
        val leftX = cx - halfW
        val rightX = cx + halfW
        val cR = cornerR.coerceAtMost(min(halfW * 0.35f, wallEnd * 0.9f))

        return Path().apply {
            // Flat top base
            moveTo(leftX + cR, topY)
            lineTo(rightX - cR, topY)
            quadTo(rightX, topY, rightX, topY + cR)
            // Short vertical upper-right wall
            lineTo(rightX, topY + wallEnd)
            // Smooth curve into connected right waist
            cubicTo(
                rightX, cy - bulbH * 0.36f,
                cx + neckHalfW * 1.15f, cy - bulbH * 0.20f,
                cx + neckHalfW, cy
            )
            // Smooth curve out to lower-right wall
            cubicTo(
                cx + neckHalfW * 1.15f, cy + bulbH * 0.20f,
                rightX, cy + bulbH * 0.36f,
                rightX, botY - wallEnd
            )
            // Short vertical lower-right wall
            lineTo(rightX, botY - cR)
            quadTo(rightX, botY, rightX - cR, botY)
            // Flat bottom base
            lineTo(leftX + cR, botY)
            quadTo(leftX, botY, leftX, botY - cR)
            // Short vertical lower-left wall
            lineTo(leftX, botY - wallEnd)
            // Smooth curve into connected left waist
            cubicTo(
                leftX, cy + bulbH * 0.36f,
                cx - neckHalfW * 1.15f, cy + bulbH * 0.20f,
                cx - neckHalfW, cy
            )
            // Smooth curve out to upper-left wall
            cubicTo(
                cx - neckHalfW * 1.15f, cy - bulbH * 0.20f,
                leftX, cy - bulbH * 0.36f,
                leftX, topY + wallEnd
            )
            // Short vertical upper-left wall
            lineTo(leftX, topY + cR)
            quadTo(leftX, topY, leftX + cR, topY)
            close()
        }
    }

    /**
     * Deterministic tactile quartz micro-grain stipple overlay clipped strictly inside sand paths.
     */
    private fun drawMicroGrainStipple(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        count: Int,
        grainRadius: Float,
        seed: Int,
        lightColor: Int,
        darkColor: Int
    ) {
        val w = (right - left).coerceAtLeast(1f)
        val h = (bottom - top).coerceAtLeast(1f)
        val rng = Random(seed)
        val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lightColor
            style = Paint.Style.FILL
        }
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkColor
            style = Paint.Style.FILL
        }
        for (i in 0 until count) {
            val gx = left + rng.nextFloat() * w
            val gy = top + rng.nextFloat() * h
            val r = grainRadius * (0.7f + rng.nextFloat() * 0.65f)
            canvas.drawCircle(gx, gy, r, if (i % 2 == 0) lightPaint else darkPaint)
        }
    }

    private fun drawDigitalProgressPill(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        width: Float,
        height: Float,
        progress: Float,
        gradTopColor: Int,
        gradBottomColor: Int
    ) {
        val left = cx - width / 2f
        val right = cx + width / 2f
        val top = cy - height / 2f
        val bottom = cy + height / 2f
        val r = height / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(left, top, right, bottom), r, r, trackPaint)

        val p = progress.coerceIn(0f, 1f)
        if (p > 0.005f) {
            val fillW = (width * p).coerceAtLeast(height).coerceAtMost(width)
            val fillRight = left + fillW
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(left, top, fillRight, bottom, gradTopColor, gradBottomColor, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(RectF(left, top, fillRight, bottom), r, r, fillPaint)

            val rgb = gradTopColor and 0x00FFFFFF
            val tipCx = (fillRight - r).coerceIn(left + r, right - r)
            val glowR = height * 1.4f
            val tipGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(tipCx, cy, glowR, (0x80 shl 24) or rgb, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(tipCx, cy, glowR, tipGlow)
            val tipCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xEEFFFFFF.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawCircle(tipCx, cy, (height * 0.30f).coerceAtLeast(1.2f), tipCore)
        }
    }

    private fun drawGlassCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, strokeW: Float) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BTN_GLASS_FILL
            style = Paint.Style.FILL
        }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BTN_GLASS_RIM
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        }
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r - strokeW / 2f, rim)
    }

    private fun drawPlayIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val path = Path().apply {
            val shiftX = r * 0.14f
            moveTo(cx - r * 0.68f + shiftX, cy - r * 0.88f)
            lineTo(cx + r * 0.88f + shiftX, cy)
            lineTo(cx - r * 0.68f + shiftX, cy + r * 0.88f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, paint)
    }

    private fun drawPauseIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val barW = r * 0.50f
        val barH = r * 1.65f
        val gap = r * 0.42f
        val corner = barW * 0.36f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(cx - gap / 2f - barW, cy - barH / 2f, cx - gap / 2f, cy + barH / 2f), corner, corner, paint)
        canvas.drawRoundRect(RectF(cx + gap / 2f, cy - barH / 2f, cx + gap / 2f + barW, cy + barH / 2f), corner, corner, paint)
    }

    private fun drawResetIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val stroke = (r * 0.25f).coerceAtLeast(1.4f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(oval, -145f, 285f, false, paint)

        // Arrowhead at top-left end of arc
        val ax = cx - r * 0.82f
        val ay = cy - r * 0.56f
        val arrow = Path().apply {
            moveTo(ax, ay - r * 0.44f)
            lineTo(ax, ay + r * 0.08f)
            lineTo(ax + r * 0.52f, ay + r * 0.08f)
        }
        canvas.drawPath(arrow, paint)
    }

    private fun drawStopwatchIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val stroke = (r * 0.23f).coerceAtLeast(1.3f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dialCy = cy + r * 0.12f
        val dialR = r * 0.82f
        canvas.drawCircle(cx, dialCy, dialR, paint)
        canvas.drawLine(cx - r * 0.34f, cy - r * 0.96f, cx + r * 0.34f, cy - r * 0.96f, paint)
        canvas.drawLine(cx, dialCy, cx, dialCy - dialR * 0.50f, paint)
        canvas.drawLine(cx, dialCy, cx + dialR * 0.38f, dialCy + dialR * 0.22f, paint)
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

    private fun buildRoundedConePath(
        cx: Float,
        wideY: Float,
        apexY: Float,
        halfWideW: Float,
        cornerR: Float,
        apexR: Float
    ): Path {
        val dir = if (apexY > wideY) 1f else -1f
        val leftX = cx - halfWideW
        val rightX = cx + halfWideW
        val edgeInset = cornerR * 0.92f
        val slopeInset = cornerR * 0.62f
        return Path().apply {
            moveTo(leftX + edgeInset, wideY)
            lineTo(rightX - edgeInset, wideY)
            quadTo(rightX, wideY, rightX - slopeInset * 0.48f, wideY + dir * cornerR * 0.85f)
            lineTo(cx + apexR * 0.78f, apexY - dir * apexR * 0.62f)
            quadTo(cx, apexY + dir * apexR * 0.16f, cx - apexR * 0.78f, apexY - dir * apexR * 0.62f)
            lineTo(leftX + slopeInset * 0.48f, wideY + dir * cornerR * 0.85f)
            quadTo(leftX, wideY, leftX + edgeInset, wideY)
            close()
        }
    }

    // Legacy helpers retained for PomodoroConfigActivity live preview
    fun renderCardBackground(context: Context, accentColor: Int, widthDp: Float, heightDp: Float): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(context, widthDp, heightDp, 110f, 110f)
        val bitmap = Bitmap.createBitmap(spec.widthPx, spec.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val wf = spec.widthPx.toFloat()
        val hf = spec.heightPx.toFloat()
        val u = spec.unitPx
        val rimW = 0.85f * u
        val half = rimW / 2f
        val radius = (26f * u).coerceAtMost(min(wf, hf) / 2f)
        val rect = RectF(half, half, wf - half, hf - half)

        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, wf, hf, COLOR_CARD_TOP, COLOR_CARD_BOTTOM, Shader.TileMode.CLAMP)
            }
        )
        val rgb = accentColor and 0x00FFFFFF
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(wf * 0.24f, hf * 0.18f, max(wf, hf) * 0.72f, 0x2B000000 or rgb, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
        )
        canvas.restore()
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, hf, COLOR_RIM_TOP, COLOR_RIM_BOTTOM, Shader.TileMode.CLAMP)
                style = Paint.Style.STROKE
                strokeWidth = rimW
            }
        )
        return bitmap
    }

    fun renderStatusDot(context: Context, accentColor: Int): Bitmap {
        val size = max(12, (12f * context.resources.displayMetrics.density).toInt())
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val rgb = accentColor and 0x00FFFFFF
        canvas.drawCircle(c, c, c, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(c, c, c, 0x6E000000 or rgb, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        canvas.drawCircle(c, c, c * 0.46f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        return bitmap
    }

    fun renderSandClock(
        context: Context,
        elapsedFraction: Float,
        gradTopColor: Int,
        gradBottomColor: Int,
        isRunning: Boolean,
        widthDp: Float = 96f,
        heightDp: Float = 76f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(context, widthDp, heightDp, 56f, 52f)
        val bitmap = Bitmap.createBitmap(spec.widthPx, spec.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawLiquidGlassHourglass(
            canvas = canvas,
            cx = spec.widthPx / 2f,
            cy = spec.heightPx / 2f,
            maxW = spec.widthPx * 0.90f,
            maxH = spec.heightPx * 0.94f,
            elapsedFraction = elapsedFraction,
            gradTopColor = gradTopColor,
            gradBottomColor = gradBottomColor,
            isRunning = isRunning,
            minSide = min(spec.widthPx, spec.heightPx).toFloat() * 1.6f
        )
        return bitmap
    }

    fun renderDigitalProgressBar(
        context: Context,
        elapsedFraction: Float,
        gradTopColor: Int,
        gradBottomColor: Int,
        widthDp: Float = 92f,
        heightDp: Float = 9f
    ): Bitmap {
        val spec = WidgetSizeHelper.toBitmapSpec(context, widthDp, heightDp, 56f, 8f)
        val bitmap = Bitmap.createBitmap(spec.widthPx, spec.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawDigitalProgressPill(
            canvas = canvas,
            cx = spec.widthPx / 2f,
            cy = spec.heightPx / 2f,
            width = spec.widthPx * 0.92f,
            height = (5f * spec.unitPx).coerceAtMost(spec.heightPx * 0.62f),
            progress = elapsedFraction,
            gradTopColor = gradTopColor,
            gradBottomColor = gradBottomColor
        )
        return bitmap
    }
}
