package com.habits.app.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.habits.app.ui.theme.HabitsColors

enum class LiquidGlassTone {
    REGULAR,
    SURFACE,
    ELEVATED,
    PROMINENT,
    PRIMARY,
    DANGER
}

// Refined Apple Liquid Glass optical shader (API 33+):
// Samples capsule/round-rect SDF normals to refract & gather colors from surrounding UI light
// sources (uAmbientA / uAmbientB), adds double-bezel Fresnel rim compression, and illuminates
// dynamically from live touch coordinates.
private const val LIQUID_GLASS_AGSL = """
uniform float2 uSize;
uniform float2 uTouch;
uniform float uPressed;
uniform float uCornerRadius;
uniform float4 uTintColor;
uniform float4 uAmbientA;
uniform float4 uAmbientB;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float d = sdRoundBox(p, halfSize, r);

    // Analytic SDF gradient gives clean perpendicular bezel normals on pills & cards
    float2 q = abs(p) - halfSize + r;
    float2 sgn = float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    float2 n = length(max(q, 0.0)) > 0.001
        ? normalize(max(q, 0.0) * sgn)
        : (q.x > q.y ? float2(sgn.x, 0.0) : float2(0.0, sgn.y));

    float bevelSpan = clamp(min(uSize.x, uSize.y) * 0.34, 14.0, 44.0);
    float bendZone = smoothstep(-bevelSpan, 0.0, d);
    float innerDoubleBezel = smoothstep(-5.5, -2.2, d) * (1.0 - smoothstep(-2.2, -0.5, d));
    float outerFresnel = smoothstep(-3.0, -0.2, d);

    // Light bending: gather surrounding luminance across curved edges
    float topLeftAngle = clamp(dot(n, normalize(float2(-0.52, -0.85))), 0.0, 1.0);
    float bottomRightAngle = clamp(dot(n, normalize(float2(0.48, 0.88))), 0.0, 1.0);
    float sideSweep = 1.0 - abs(n.y) * 0.45;

    // Chromatic rim bending from nearby canvas & UI accents
    float3 bentLight = uAmbientA.rgb * (0.24 * topLeftAngle * bendZone + 0.10 * sideSweep * bendZone)
                     + uAmbientB.rgb * (0.20 * bottomRightAngle * bendZone + 0.08 * sideSweep * outerFresnel);

    // Specular meniscus highlight & double-bezel step
    float specular = pow(topLeftAngle, 2.2) * bendZone * 0.24
                   + outerFresnel * (0.14 * topLeftAngle + 0.06 * bottomRightAngle)
                   + innerDoubleBezel * 0.07;

    // Top-to-bottom natural daylight gradient inside crystal core
    float vGrad = 1.0 - clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);

    // Interactive touch point lens focus
    float distTouch = length(fragCoord - uTouch);
    float touchRadius = clamp(min(uSize.x, uSize.y) * 0.95, 28.0, 180.0);
    float touchGlow = exp(-distTouch / touchRadius) * uPressed;

    float3 col = uTintColor.rgb;
    col += float3(1.0, 1.0, 1.0) * (0.045 * vGrad + specular);
    col += bentLight;
    col += mix(float3(1.0), uAmbientA.rgb, 0.35) * (0.28 * touchGlow);

    float alpha = clamp(uTintColor.a + 0.11 * bendZone + 0.08 * outerFresnel + 0.12 * touchGlow, 0.0, 0.96);
    return half4(col * alpha, alpha);
}
"""

private fun toneTint(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> Color(0xFF343844).copy(alpha = 0.56f)
    LiquidGlassTone.SURFACE -> Color(0xFF282B34).copy(alpha = 0.72f)
    LiquidGlassTone.ELEVATED -> Color(0xFF313541).copy(alpha = 0.80f)
    LiquidGlassTone.PROMINENT -> Color(0xFFF3F5FA).copy(alpha = 0.92f)
    LiquidGlassTone.PRIMARY -> Color(0xFF155E4E).copy(alpha = 0.50f)
    LiquidGlassTone.DANGER -> Color(0xFF7F1D28).copy(alpha = 0.54f)
}

private fun toneAmbientA(tone: LiquidGlassTone, overrideA: Color?): Color = overrideA ?: when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractSky
    LiquidGlassTone.SURFACE -> HabitsColors.DiffractCyan
    LiquidGlassTone.ELEVATED -> HabitsColors.DiffractSky
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractCyan
    LiquidGlassTone.PRIMARY -> HabitsColors.Primary
    LiquidGlassTone.DANGER -> HabitsColors.Error
}

private fun toneAmbientB(tone: LiquidGlassTone, overrideB: Color?): Color = overrideB ?: when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractCyan
    LiquidGlassTone.SURFACE -> HabitsColors.DiffractMagenta
    LiquidGlassTone.ELEVATED -> HabitsColors.Primary
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractSky
    LiquidGlassTone.PRIMARY -> HabitsColors.DiffractCyan
    LiquidGlassTone.DANGER -> HabitsColors.DiffractAmber
}

internal fun toneContentColor(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR, LiquidGlassTone.SURFACE, LiquidGlassTone.ELEVATED -> HabitsColors.OnSurface
    LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
    LiquidGlassTone.PRIMARY -> Color.White
    LiquidGlassTone.DANGER -> HabitsColors.OnErrorContainer
}

private fun toneBorderBrush(
    tone: LiquidGlassTone,
    activeBoost: Boolean,
    ambientA: Color,
    ambientB: Color
): Brush {
    val topAlpha = when {
        tone == LiquidGlassTone.PROMINENT -> 0.92f
        activeBoost -> 0.68f
        else -> 0.34f
    }
    val midAlpha = if (activeBoost) 0.16f else 0.08f
    val bottomAlpha = if (activeBoost) 0.44f else 0.24f
    val bottomTint = when (tone) {
        LiquidGlassTone.DANGER -> HabitsColors.Error
        LiquidGlassTone.PRIMARY -> HabitsColors.Primary
        else -> ambientB
    }
    return Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = topAlpha),
            ambientA.copy(alpha = midAlpha),
            bottomTint.copy(alpha = bottomAlpha)
        )
    )
}

/**
 * Applies Apple Liquid Glass optical surface, double-bezel refraction rim, and surrounding light
 * bending. Backed by AGSL RuntimeShader on Android 13+ (API 33+) with matched Canvas fallback.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    touchOffset: Offset? = null,
    interactiveBoost: Boolean = false,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null
): Modifier {
    val baseTint = toneTint(tone)
    val ambA = toneAmbientA(tone, ambientLeftColor)
    val ambB = toneAmbientB(tone, ambientRightColor)

    return this
        .clip(shape)
        .drawWithCache {
            val resolvedRadiusPx = cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f)
            val touch = touchOffset ?: Offset(size.width * 0.28f, size.height * 0.22f)
            val pressedFloat = if (interactiveBoost) 1f else 0f

            val shaderBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
                        setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        setFloatUniform("uTouch", touch.x, touch.y)
                        setFloatUniform("uPressed", pressedFloat)
                        setFloatUniform("uCornerRadius", resolvedRadiusPx.coerceAtLeast(1f))
                        setFloatUniform("uTintColor", baseTint.red, baseTint.green, baseTint.blue, baseTint.alpha)
                        setFloatUniform("uAmbientA", ambA.red, ambA.green, ambA.blue, ambA.alpha)
                        setFloatUniform("uAmbientB", ambB.red, ambB.green, ambB.blue, ambB.alpha)
                    }
                    ShaderBrush(shader)
                }.getOrNull()
            } else {
                null
            }

            val fallbackBodyBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.96f else if (interactiveBoost) 0.22f else 0.13f),
                    baseTint,
                    ambB.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.06f else 0.10f)
                )
            )
            val topEdgeHighlight = Brush.horizontalGradient(
                listOf(
                    ambA.copy(alpha = if (interactiveBoost) 0.24f else 0.12f),
                    Color.White.copy(alpha = if (interactiveBoost) 0.20f else 0.09f),
                    ambB.copy(alpha = if (interactiveBoost) 0.22f else 0.10f)
                )
            )
            val touchGlowBrush = Brush.radialGradient(
                colors = listOf(
                    ambA.copy(alpha = if (interactiveBoost) 0.30f else 0.07f),
                    Color.White.copy(alpha = if (interactiveBoost) 0.14f else 0.03f),
                    Color.Transparent
                ),
                center = touch,
                radius = (size.maxDimension * 0.68f).coerceAtLeast(24f)
            )

            onDrawBehind {
                if (shaderBrush != null) {
                    drawRect(brush = shaderBrush)
                } else {
                    drawRect(brush = fallbackBodyBrush)
                    drawRect(brush = topEdgeHighlight)
                    drawRect(brush = touchGlowBrush)
                }
            }
        }
        .border(1.dp, toneBorderBrush(tone, interactiveBoost, ambA, ambB), shape)
}

@Composable
fun Modifier.liquidGlassInteractive(
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    pressScale: Float = 1.05f,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null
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
            interactiveBoost = pressed && enabled,
            ambientLeftColor = ambientLeftColor,
            ambientRightColor = ambientRightColor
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

/**
 * Full-card Apple double-bezel Liquid Glass container for dashboard metrics, rules, calendars,
 * and sheets, bending surrounding spatial accents along its curved perimeter.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tone: LiquidGlassTone = LiquidGlassTone.SURFACE,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null,
    content: @Composable BoxScopeContent.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadius,
                ambientLeftColor = ambientLeftColor,
                ambientRightColor = ambientRightColor
            )
    ) {
        BoxScopeContent(this).content()
    }
}

class BoxScopeContent(private val scope: androidx.compose.foundation.layout.BoxScope) :
    androidx.compose.foundation.layout.BoxScope by scope

/**
 * Nested grouped glass well inside cards or dialogs for Apple Settings-like visual hierarchy.
 */
@Composable
fun LiquidGlassInnerWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    padding: PaddingValues = PaddingValues(12.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(6.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadius
            )
            .padding(padding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/**
 * Frosted Apple glass modal container with system background blur-behind (API 31+)
 * and refractive perimeter rim.
 */
@Composable
fun LiquidGlassDialogCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tone: LiquidGlassTone = LiquidGlassTone.ELEVATED,
    ambientLeftColor: Color? = HabitsColors.DiffractSky,
    ambientRightColor: Color? = HabitsColors.Primary,
    padding: PaddingValues = PaddingValues(20.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val view = LocalView.current
        SideEffect {
            val win = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            win.attributes = win.attributes.apply {
                blurBehindRadius = 38
            }
            win.setDimAmount(0.40f)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadius,
                interactiveBoost = true,
                ambientLeftColor = ambientLeftColor,
                ambientRightColor = ambientRightColor
            )
            .padding(padding),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
        content = content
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
