package com.habits.app.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.habits.app.ui.theme.HabitsColors

enum class LiquidGlassTone {
    REGULAR,
    PROMINENT,
    PRIMARY,
    DANGER
}

// Apple Liquid Glass inspired AGSL shader (API 33+):
// computes capsule/circle signed distance bezel bending, chromatic rim dispersion,
// directional top-left key reflection, bottom-right caustic glint, and touch-origin lens glow.
private const val LIQUID_GLASS_AGSL = """
uniform float2 uSize;
uniform float2 uTouch;
uniform float uPressed;
uniform float uCornerRadius;
uniform float4 uTintColor;
uniform float4 uAccentColor;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float d = sdRoundBox(p, halfSize, r);

    float2 n = normalize(p + float2(0.0001, 0.0001));
    float edgeBand = smoothstep(-r * 0.62, 0.0, d);
    float rim = smoothstep(-4.5, -0.4, d) * (1.0 - smoothstep(0.0, 1.5, d));

    // Simulated light bending across curved capsule surface
    float topLeftKey = clamp(dot(n, normalize(float2(-0.55, -0.83))), 0.0, 1.0);
    float bottomRightCaustic = clamp(dot(n, normalize(float2(0.45, 0.89))), 0.0, 1.0);

    // Chromatic dispersion micro-fringing along optical bezel
    float cyanRim = pow(topLeftKey, 1.6) * edgeBand;
    float magentaRim = pow(bottomRightCaustic, 2.0) * edgeBand;

    // Interactive touch point lens illumination
    float distTouch = length(fragCoord - uTouch);
    float touchGlow = exp(-distTouch / max(min(uSize.x, uSize.y) * 1.15, 24.0)) * uPressed;

    float3 col = uTintColor.rgb;
    col += float3(1.0, 1.0, 1.0) * (0.22 * pow(topLeftKey, 2.0) * edgeBand + 0.16 * rim * topLeftKey);
    col += uAccentColor.rgb * (0.28 * cyanRim + 0.22 * touchGlow);
    col += float3(0.65, 0.54, 0.98) * (0.14 * magentaRim);
    col += float3(1.0, 1.0, 1.0) * (0.24 * touchGlow);

    float alpha = clamp(uTintColor.a + 0.14 * edgeBand + 0.12 * touchGlow, 0.0, 0.96);
    return half4(col * alpha, alpha);
}
"""

private fun toneTint(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> Color(0xFF1A2233).copy(alpha = 0.52f)
    LiquidGlassTone.PROMINENT -> Color(0xFFF1F5F9).copy(alpha = 0.92f)
    LiquidGlassTone.PRIMARY -> Color(0xFF0E7490).copy(alpha = 0.36f)
    LiquidGlassTone.DANGER -> Color(0xFF991B1B).copy(alpha = 0.48f)
}

private fun toneAccent(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractCyan
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractCyan
    LiquidGlassTone.PRIMARY -> HabitsColors.Primary
    LiquidGlassTone.DANGER -> HabitsColors.Error
}

internal fun toneContentColor(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.OnSurface
    LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
    LiquidGlassTone.PRIMARY -> Color.White
    LiquidGlassTone.DANGER -> HabitsColors.OnErrorContainer
}

private fun toneBorderBrush(tone: LiquidGlassTone, activeBoost: Boolean): Brush {
    val topAlpha = if (activeBoost) 0.78f else 0.46f
    val accentColor = when (tone) {
        LiquidGlassTone.DANGER -> HabitsColors.Error.copy(alpha = if (activeBoost) 0.85f else 0.58f)
        LiquidGlassTone.PRIMARY -> HabitsColors.Primary.copy(alpha = if (activeBoost) 0.85f else 0.55f)
        LiquidGlassTone.PROMINENT -> Color.White.copy(alpha = if (activeBoost) 0.95f else 0.75f)
        LiquidGlassTone.REGULAR -> HabitsColors.DiffractCyan.copy(alpha = if (activeBoost) 0.48f else 0.24f)
    }
    return Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = topAlpha),
            Color.White.copy(alpha = 0.10f),
            accentColor
        )
    )
}

/**
 * Draws Apple-style Liquid Glass optical body, bezel light bending, chromatic specular rim,
 * and touch-point lens illumination, backed by AGSL RuntimeShader on Android 13+ (API 33+)
 * with matched layered Canvas fallback on API 26-32.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    touchOffset: Offset? = null,
    interactiveBoost: Boolean = false
): Modifier {
    val baseTint = toneTint(tone)
    val accent = toneAccent(tone)

    return this
        .clip(shape)
        .drawWithCache {
            val resolvedRadiusPx = cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f)
            val touch = touchOffset ?: Offset(size.width * 0.3f, size.height * 0.25f)
            val pressedFloat = if (interactiveBoost) 1f else 0f

            val shaderBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
                        setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        setFloatUniform("uTouch", touch.x, touch.y)
                        setFloatUniform("uPressed", pressedFloat)
                        setFloatUniform("uCornerRadius", resolvedRadiusPx.coerceAtLeast(1f))
                        setFloatUniform("uTintColor", baseTint.red, baseTint.green, baseTint.blue, baseTint.alpha)
                        setFloatUniform("uAccentColor", accent.red, accent.green, accent.blue, accent.alpha)
                    }
                    ShaderBrush(shader)
                }.getOrNull()
            } else {
                null
            }

            val fallbackBodyBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.96f else if (interactiveBoost) 0.26f else 0.18f),
                    baseTint,
                    Color.White.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.85f else if (interactiveBoost) 0.16f else 0.10f)
                )
            )
            val touchGlowBrush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (interactiveBoost) 0.34f else 0.10f),
                    Color.White.copy(alpha = if (interactiveBoost) 0.16f else 0.04f),
                    Color.Transparent
                ),
                center = touch,
                radius = (size.maxDimension * 0.72f).coerceAtLeast(24f)
            )

            onDrawBehind {
                if (shaderBrush != null) {
                    drawRect(brush = shaderBrush)
                } else {
                    drawRect(brush = fallbackBodyBrush)
                    drawRect(brush = touchGlowBrush)
                }
            }
        }
        .border(1.dp, toneBorderBrush(tone, interactiveBoost), shape)
}

@Composable
fun Modifier.liquidGlassInteractive(
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    pressScale: Float = 1.05f
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    var touchPoint by remember { mutableStateOf<Offset?>(null) }

    val animScale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
        label = "lgScale"
    )
    val contentAlpha = if (enabled) 1f else 0.45f

    return this
        .graphicsLayer {
            scaleX = animScale
            scaleY = animScale
        }
        .alpha(contentAlpha)
        .liquidGlassSurface(
            shape = shape,
            tone = tone,
            cornerRadiusDp = cornerRadiusDp,
            touchOffset = touchPoint,
            interactiveBoost = pressed && enabled
        )
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressed = true
                touchPoint = down.position
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
                        touchPoint = ch.position
                        if (!ch.pressed) break
                    }
                } finally {
                    pressed = false
                }
            }
        }
        .clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
}

@Composable
fun LiquidGlassCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    LiquidGlassIconButton(
        icon = Icons.Rounded.Close,
        contentDescription = "Close",
        onClick = onClick,
        size = size,
        tone = LiquidGlassTone.REGULAR,
        modifier = modifier
    )
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    iconTint: Color? = null,
    enabled: Boolean = true
) {
    val resolvedTint = iconTint ?: toneContentColor(tone)
    Box(
        modifier = modifier
            .size(size)
            .liquidGlassInteractive(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                tone = tone,
                pressScale = 1.12f
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: LiquidGlassTone = LiquidGlassTone.PROMINENT,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    cornerRadiusDp: Dp? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    minHeight: Dp = 46.dp,
    content: @Composable RowScope.() -> Unit
) {
    val fgColor by animateColorAsState(
        targetValue = toneContentColor(tone),
        animationSpec = tween(150),
        label = "pillFg"
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .liquidGlassInteractive(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadiusDp,
                pressScale = 1.035f
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                content = { content() }
            )
        }
    }
}

@Composable
fun LiquidGlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dangerWhenSelected: Boolean = false,
    shape: Shape = CircleShape,
    cornerRadiusDp: Dp? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tone = when {
        selected && dangerWhenSelected -> LiquidGlassTone.DANGER
        selected -> LiquidGlassTone.PROMINENT
        else -> LiquidGlassTone.REGULAR
    }
    LiquidGlassPillButton(
        onClick = onClick,
        tone = tone,
        shape = shape,
        cornerRadiusDp = cornerRadiusDp,
        contentPadding = contentPadding,
        minHeight = 32.dp,
        modifier = modifier,
        content = content
    )
}
