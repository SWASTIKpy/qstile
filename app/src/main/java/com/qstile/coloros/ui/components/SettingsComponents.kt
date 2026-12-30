package com.qstile.coloros.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qstile.coloros.R
import com.qstile.coloros.core.TileHaptics
import com.qstile.coloros.ui.theme.LocalSettingsPalette
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GroupCardShape = RoundedCornerShape(20.dp)

/**
 * ColorOS 17 frosted-glass header capsule with directional liquid drag stretch,
 * subtle finger-tracking rim sheen drawn strictly behind content, and zero idle cost.
 */
@Composable
fun HeaderStarPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSettingsPalette.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnClick by rememberUpdatedState(onClick)

    // Precomputed pixel thresholds & draw dimensions (zero allocations in draw/gesture loops).
    val maxTxPx = remember(density) { with(density) { 14.dp.toPx() } }
    val maxTyPx = remember(density) { with(density) { 8.dp.toPx() } }
    val stretchHapticThresholdPx = remember(density) { with(density) { 10.dp.toPx() } }
    val originBiasRangePx = remember(density) { with(density) { 18.dp.toPx() } }
    val cancelMarginPx = remember(density) { with(density) { 48.dp.toPx() } }
    val glowRadiusPx = remember(density) { with(density) { 72.dp.toPx() } }
    val rimWidthPx = remember(density) { with(density) { 0.8.dp.toPx() } }

    // Colors tuned for ColorOS 17 dark frosted OLED glass (with clean light-mode fallback).
    val baseFillColor = if (palette.isDark) Color(0xFF1E2024) else Color(0xE0FFFFFF)
    val frostedTintColor = if (palette.isDark) Color.White.copy(alpha = 0.07f) else Color(0x081E2024)
    val restRimTop = if (palette.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.12f)
    val restRimBottom = if (palette.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val innerGlowBase = if (palette.isDark) Color.White else Color.Black
    val maxInnerGlowAlpha = if (palette.isDark) 0.13f else 0.06f
    val maxRimGlowAlpha = if (palette.isDark) 0.50f else 0.28f

    // GPU RenderThread-only state (0 recompositions per animation frame, 0% idle cost).
    val capsuleScaleX = remember { Animatable(1f) }
    val capsuleScaleY = remember { Animatable(1f) }
    val capsuleTx = remember { Animatable(0f) }
    val capsuleTy = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val starScale = remember { Animatable(0.6f) }
    val starRotation = remember { Animatable(-14f) }

    val originXState = remember { mutableFloatStateOf(0.5f) }
    val touchPosState = remember { mutableStateOf(Offset.Zero) }
    val capsuleWidthPx = remember { mutableFloatStateOf(0f) }

    var activeMotionJob by remember { mutableStateOf<Job?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }

    // One-shot playful entrance pop on the star icon, then completely stops.
    LaunchedEffect(Unit) {
        val starSpring = spring<Float>(dampingRatio = 0.38f, stiffness = 350f)
        launch { starScale.animateTo(1f, starSpring) }
        launch {
            starRotation.animateTo(10f, tween(durationMillis = 100, easing = FastOutSlowInEasing))
            starRotation.animateTo(0f, starSpring)
        }
    }

    // On confirmed tap: crisp gold star pop (+20°) alongside capsule rebound, then launch URL.
    LaunchedEffect(tapCount) {
        if (tapCount == 0) return@LaunchedEffect
        val starSpring = spring<Float>(dampingRatio = 0.38f, stiffness = 350f)
        launch {
            starScale.animateTo(1.24f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
            starScale.animateTo(1f, starSpring)
        }
        launch {
            starRotation.animateTo(20f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
            starRotation.animateTo(0f, starSpring)
        }
        delay(175L)
        currentOnClick()
    }

    Box(
        modifier = modifier
            .onSizeChanged { capsuleWidthPx.floatValue = it.width.toFloat() }
            .semantics {
                role = Role.Button
                semanticsOnClick {
                    TileHaptics.playActionTap(context)
                    tapCount++
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    activeMotionJob?.cancel()
                    down.consume()

                    val startPos = down.position
                    touchPosState.value = startPos
                    originXState.floatValue = 0.5f
                    var crossedStretchHaptic = false
                    var lastPos = startPos
                    var cancelledBySystem = false

                    TileHaptics.playToggleOff(context)

                    // Smoothly illuminate glass sheen and lift capsule to 1.02x on initial contact.
                    activeMotionJob = scope.launch {
                        val liftSpec = tween<Float>(durationMillis = 90, easing = FastOutSlowInEasing)
                        launch { glowAlpha.animateTo(1f, liftSpec) }
                        launch { capsuleScaleX.animateTo(1.02f, liftSpec) }
                        launch { capsuleScaleY.animateTo(1.02f, liftSpec) }
                    }

                    // Track live directional drag with opposite-edge anchoring and volume preservation.
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            lastPos = change.position
                            cancelledBySystem = change.isConsumed
                            change.consume()
                            break
                        }

                        change.consume()
                        lastPos = change.position
                        touchPosState.value = lastPos

                        val rawDx = lastPos.x - startPos.x
                        val rawDy = lastPos.y - startPos.y

                        if (!crossedStretchHaptic && hypot(rawDx, rawDy) > stretchHapticThresholdPx) {
                            crossedStretchHaptic = true
                            TileHaptics.playToggleOff(context)
                        }

                        // Bias TransformOrigin toward the opposite edge smoothly as user pulls.
                        val bias = (rawDx / originBiasRangePx).coerceIn(-1f, 1f)
                        originXState.floatValue = 0.5f - (bias * 0.35f)

                        val stretchX = (abs(rawDx) / 160f).coerceIn(0f, 0.13f)
                        val stretchY = (abs(rawDy) / 160f).coerceIn(0f, 0.08f)
                        val targetScaleX = 1.02f + stretchX - (stretchY * 0.35f)
                        val targetScaleY = 1.02f - (stretchX * 0.38f) + stretchY
                        val targetTx = (rawDx * 0.18f).coerceIn(-maxTxPx, maxTxPx)
                        val targetTy = (rawDy * 0.14f).coerceIn(-maxTyPx, maxTyPx)

                        activeMotionJob?.cancel()
                        activeMotionJob = scope.launch {
                            capsuleScaleX.snapTo(targetScaleX)
                            capsuleScaleY.snapTo(targetScaleY)
                            capsuleTx.snapTo(targetTx)
                            capsuleTy.snapTo(targetTy)
                            if (glowAlpha.value < 0.99f) glowAlpha.snapTo(1f)
                        }
                    }

                    // Elastic ColorOS under-damped snap-back to rest on release.
                    activeMotionJob?.cancel()
                    activeMotionJob = scope.launch {
                        val settleSpring = spring<Float>(dampingRatio = 0.42f, stiffness = 380f)
                        launch { capsuleScaleX.animateTo(1f, settleSpring) }
                        launch { capsuleScaleY.animateTo(1f, settleSpring) }
                        launch { capsuleTx.animateTo(0f, settleSpring) }
                        launch { capsuleTy.animateTo(0f, settleSpring) }
                        launch { glowAlpha.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing)) }
                    }

                    // Trigger star pop & link open unless finger was dragged far off to cancel.
                    val inBounds =
                        lastPos.x >= -cancelMarginPx &&
                            lastPos.x <= size.width + cancelMarginPx &&
                            lastPos.y >= -cancelMarginPx &&
                            lastPos.y <= size.height + cancelMarginPx

                    if (inBounds && !cancelledBySystem) {
                        TileHaptics.playActionTap(context)
                        tapCount++
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Layer 1 (Strictly behind text/icon): frosted glass capsule, inner glow & specular rim.
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(originXState.floatValue, 0.5f)
                    scaleX = capsuleScaleX.value
                    scaleY = capsuleScaleY.value
                    translationX = capsuleTx.value
                    translationY = capsuleTy.value
                }
                .drawBehind {
                    val radius = size.height / 2f
                    val cornerRadius = CornerRadius(radius, radius)
                    val halfStroke = rimWidthPx / 2f
                    val borderTopLeft = Offset(halfStroke, halfStroke)
                    val borderSize = Size(
                        (size.width - rimWidthPx).coerceAtLeast(0f),
                        (size.height - rimWidthPx).coerceAtLeast(0f)
                    )
                    val borderCorner = CornerRadius(
                        (radius - halfStroke).coerceAtLeast(0f),
                        (radius - halfStroke).coerceAtLeast(0f)
                    )
                    val glow = glowAlpha.value.coerceIn(0f, 1f)
                    val finger = touchPosState.value

                    // Frosted translucent charcoal-glass base fill.
                    drawRoundRect(
                        color = baseFillColor,
                        cornerRadius = cornerRadius
                    )
                    drawRoundRect(
                        color = frostedTintColor,
                        cornerRadius = cornerRadius
                    )

                    // Subtle localized frosted radial sheen centered at live finger position.
                    if (glow > 0.002f) {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    innerGlowBase.copy(alpha = maxInnerGlowAlpha * glow),
                                    Color.Transparent
                                ),
                                center = finger,
                                radius = glowRadiusPx
                            ),
                            cornerRadius = cornerRadius
                        )
                    }

                    // Rest top-lit refractive hairline border (0.8dp).
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(restRimTop, restRimBottom)
                        ),
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderCorner,
                        style = Stroke(width = rimWidthPx)
                    )

                    // Localized pearlescent rim highlight following the finger pull.
                    if (glow > 0.002f) {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    innerGlowBase.copy(alpha = maxRimGlowAlpha * glow),
                                    Color.Transparent
                                ),
                                center = finger,
                                radius = glowRadiusPx
                            ),
                            topLeft = borderTopLeft,
                            size = borderSize,
                            cornerRadius = borderCorner,
                            style = Stroke(width = rimWidthPx)
                        )
                    }
                }
        )

        // Layer 2 (Unstretched foreground): razor-sharp star icon + label tracking capsule center.
        Row(
            modifier = Modifier
                .graphicsLayer {
                    val anchorShift =
                        (0.5f - originXState.floatValue) *
                            capsuleWidthPx.floatValue *
                            (capsuleScaleX.value - 1f) *
                            0.55f
                    translationX = capsuleTx.value + anchorShift
                    translationY = capsuleTy.value
                }
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_star_small),
                contentDescription = null,
                tint = Color(0xFFFFD60A),
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        scaleX = starScale.value
                        scaleY = starScale.value
                        rotationZ = starRotation.value
                    }
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = palette.textPrimary
            )
        }
    }
}

/**
 * ColorOS 17 split squircle Bento navigation card (136dp tall, 24dp radius,
 * subtle top-lit glass border, GPU-only 0.96f press squish with haptic tick).
 */
@Composable
fun BentoHubCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 460f),
        label = "bento_scale"
    )
    val shape = RoundedCornerShape(24.dp)
    val badgeBg = if (palette.isDark) Color(0xFF26262A) else Color(0xFFF0F0F5)
    val topRim = if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Column(
        modifier = modifier
            .height(136.dp)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .clip(shape)
            .background(palette.cardSurface)
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(colors = listOf(topRim, Color.Transparent)),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.2).sp,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }
}

/**
 * ColorOS 17 circular back-button sub-menu header (matches AwayTimeActivity & LifeQuoteWidgetsActivity).
 */
@Composable
fun HubSubMenuTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val topHighlight = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(palette.cardSurface)
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(colors = listOf(topHighlight, Color.Transparent)),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = palette.rowRipple)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_back_arrow),
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )
    }
}

/**
 * Flat grouped card matching ColorOS 17 native Settings:
 * #1C1C1E (dark) / #FFFFFF (light), 20dp radius, zero elevation, no outer border.
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalSettingsPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(GroupCardShape)
            .background(palette.cardSurface),
        content = content
    )
}

/**
 * Inset 0.5dp internal hairline divider matching ColorOS 17 Settings row separation.
 */
@Composable
fun SettingsDivider() {
    val palette = LocalSettingsPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(palette.divider)
    )
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    highlightColor: Color = LocalSettingsPalette.current.accentBlue,
    highlightShape: Shape = RoundedCornerShape(10.dp)
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pulseAlpha = rememberPermissionPulseAlpha(highlighted && !checked)
    val density = LocalDensity.current
    val strokePx = remember(density) { with(density) { 1.5.dp.toPx() } }
    val strokePath = remember { Path() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawPermissionHighlight(
                    alpha = pulseAlpha.value,
                    highlightColor = highlightColor,
                    highlightShape = highlightShape,
                    strokePx = strokePx,
                    strokePath = strokePath
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        ColorOsSwitch(checked = checked)
    }
}

@Composable
fun SettingsStatusPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    allowedText: String,
    requiredText: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    highlightColor: Color = Color(0xFFFF2A3C),
    highlightShape: Shape = RoundedCornerShape(10.dp)
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pulseAlpha = rememberPermissionPulseAlpha(highlighted && !granted)
    val density = LocalDensity.current
    val strokePx = remember(density) { with(density) { 1.5.dp.toPx() } }
    val strokePath = remember { Path() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawPermissionHighlight(
                    alpha = pulseAlpha.value,
                    highlightColor = highlightColor,
                    highlightShape = highlightShape,
                    strokePx = strokePx,
                    strokePath = strokePath
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = if (granted) allowedText else requiredText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (granted) FontWeight.Normal else FontWeight.Medium
            ),
            color = if (granted) palette.trailingText else highlightColor
        )

        if (!granted) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = highlightColor.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun DrawScope.drawPermissionHighlight(
    alpha: Float,
    highlightColor: Color,
    highlightShape: Shape,
    strokePx: Float,
    strokePath: Path
) {
    if (alpha <= 0.005f) return
    val outline = highlightShape.createOutline(size, layoutDirection, this)
    if (outline !is Outline.Rounded) return

    val rr = outline.roundRect
    val half = strokePx / 2f
    fun inset(r: CornerRadius) = CornerRadius(
        (r.x - half).coerceAtLeast(0f),
        (r.y - half).coerceAtLeast(0f)
    )

    drawOutline(
        outline = outline,
        color = highlightColor.copy(alpha = 0.085f * alpha)
    )

    strokePath.reset()
    strokePath.addRoundRect(
        RoundRect(
            left = rr.left + half,
            top = rr.top + half,
            right = rr.right - half,
            bottom = rr.bottom - half,
            topLeftCornerRadius = inset(rr.topLeftCornerRadius),
            topRightCornerRadius = inset(rr.topRightCornerRadius),
            bottomRightCornerRadius = inset(rr.bottomRightCornerRadius),
            bottomLeftCornerRadius = inset(rr.bottomLeftCornerRadius)
        )
    )
    drawPath(
        path = strokePath,
        color = highlightColor.copy(alpha = 0.94f * alpha),
        style = Stroke(width = strokePx)
    )
}

/**
 * Finite 2-beat highlight pulse (~2.5s) drawn strictly via drawBehind with zero idle loops.
 */
@Composable
private fun rememberPermissionPulseAlpha(active: Boolean): Animatable<Float, *> {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            val ease = FastOutSlowInEasing
            alpha.animateTo(1f, tween(durationMillis = 220, easing = ease))
            alpha.animateTo(0.42f, tween(durationMillis = 420, easing = ease))
            alpha.animateTo(1f, tween(durationMillis = 420, easing = ease))
            alpha.animateTo(0.42f, tween(durationMillis = 420, easing = ease))
            alpha.animateTo(1f, tween(durationMillis = 420, easing = ease))
            alpha.animateTo(0f, tween(durationMillis = 580, easing = ease))
        } else {
            alpha.animateTo(0f, tween(durationMillis = 180))
        }
    }
    return alpha
}

@Composable
fun SettingsActionRow(
    title: String,
    subtitle: String,
    trailingText: String,
    onClick: () -> Unit
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = palette.trailingText
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = palette.trailingText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun SettingsInfoRow(
    title: String,
    subtitle: String
) {
    val palette = LocalSettingsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}

@Composable
fun SettingsHighlightTipCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    // High-contrast ink navy for crisp legibility over the bright pearl-ice / lavender mesh.
    val titleColor = Color(0xFF0A1938)
    val bodyColor = Color(0xFF1A2F56)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(GroupCardShape)
    ) {
        // Multi-radial mesh reproducing the uploaded cobalt -> sky -> blush-lavender -> aqua gradient
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Soft diagonal base wash
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1F5EFF),
                        Color(0xFF5DAEFF),
                        Color(0xFFD6EAFF),
                        Color(0xFFDDF9F8)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.85f, h)
                )
            )

            // Deep royal cobalt anchor at top-left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0C32D6),
                        Color(0xFF286BFF).copy(alpha = 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(0f, 0f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(0f, 0f)
            )

            // Soft cobalt arc along top-right perimeter
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3178FF).copy(alpha = 0.80f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.96f, h * 0.05f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.96f, h * 0.05f)
            )

            // Luminous ice-sky bloom keeping the entire title & text column bright and readable
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFDFF0FF),
                        Color(0xFFAAD7FF).copy(alpha = 0.82f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.48f, h * 0.44f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.48f, h * 0.44f)
            )

            // Warm blush-lavender pearl highlight at lower-right
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF3E4FC),
                        Color(0xFFE9E2FB).copy(alpha = 0.72f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.72f, h * 0.78f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.72f, h * 0.78f)
            )

            // Cool soft aqua-mint wash along bottom edge
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFCDF8F6),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.36f, h * 1.12f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.36f, h * 1.12f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_lock_small),
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = titleColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bodyColor
                )
            }
        }

        // Crisp subtle specular hairline drawn over the gradient edge
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.52f),
                            Color.White.copy(alpha = 0.20f)
                        )
                    ),
                    shape = GroupCardShape
                )
        )
    }
}

/**
 * ColorOS 17 Settings pill switch:
 * #1B77FF track when checked, #48484A when unchecked, crisp 20dp white thumb.
 */
@Composable
fun ColorOsSwitch(checked: Boolean) {
    val palette = LocalSettingsPalette.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.accentBlue else palette.switchOffTrack,
        animationSpec = tween(durationMillis = 150),
        label = "switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(durationMillis = 150),
        label = "switch_thumb"
    )

    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.switchThumb)
        )
    }
}
