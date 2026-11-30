package com.sakib.mymoviehouse.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val PillShape = RoundedCornerShape(50)

/**
 * Apple VisionOS "Liquid Glass Neumorphism" container:
 * - Translucent vertical glass sheen
 * - Optional blurred backdrop glow layer (keeps child text/posters crisp)
 * - 1dp translucent rim + top specular highlight + bottom neumorphic rim
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    blur: Dp = 18.dp,
    contentPadding: Dp = 16.dp,
    fillBrush: Brush = Brush.verticalGradient(
        listOf(GlassColors.GlassFillStrong, GlassColors.GlassFill)
    ),
    borderColor: Color = GlassColors.GlassBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val baseModifier = modifier
        .shadow(
            elevation = 12.dp,
            shape = shape,
            ambientColor = GlassColors.Shadow,
            spotColor = GlassColors.Shadow,
            clip = false,
        )
        .clip(shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Box(modifier = baseModifier) {
        // Frosted inner mist layer (blurred independently so foreground text remains razor sharp)
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(blur)
                .background(fillBrush)
        )
        // Specular rim & neumorphic highlight + content
        Box(
            modifier = Modifier
                .border(BorderStroke(1.dp, borderColor), shape)
                .drawWithContent {
                    drawContent()
                    drawLine(
                        color = GlassColors.GlassHighlight,
                        start = Offset(size.width * 0.06f, 0.5f),
                        end = Offset(size.width * 0.94f, 0.5f),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                    drawLine(
                        color = GlassColors.GlassBottomRim,
                        start = Offset(size.width * 0.08f, size.height - 0.5f),
                        end = Offset(size.width * 0.92f, size.height - 0.5f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(contentPadding),
            content = content,
        )
    }
}

/** Translucent Liquid Glass pill button. */
@Composable
fun GlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = GlassColors.GlassFillStrong,
    borderColor: Color = GlassColors.GlassBorderBright,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = PillShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 8.dp,
        modifier = modifier,
    ) { content() }
}

/** Glowing Cobalt-Blue VisionOS primary pill CTA button. */
@Composable
fun AccentPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = PillShape,
        color = GlassColors.Accent.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        shadowElevation = 12.dp,
        modifier = modifier,
    ) { content() }
}
