package com.qstile.coloros.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qstile.coloros.R
import com.qstile.coloros.ui.theme.LocalSettingsPalette

private val GroupCardShape = RoundedCornerShape(20.dp)

/**
 * Compact header action pill matching ColorOS 17 Settings surface styling.
 */
@Composable
fun HeaderStarPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSettingsPalette.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = CircleShape

    Row(
        modifier = modifier
            .clip(shape)
            .background(palette.cardSurface)
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.headerBadgeHighlight,
                        Color.Transparent
                    )
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.rowRipple)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_star_small),
            contentDescription = null,
            tint = Color(0xFFFFD60A),
            modifier = Modifier.size(14.dp)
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

        Spacer(modifier = Modifier.width(16.dp))

        ColorOsSwitch(checked = checked)
    }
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
private fun ColorOsSwitch(checked: Boolean) {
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
