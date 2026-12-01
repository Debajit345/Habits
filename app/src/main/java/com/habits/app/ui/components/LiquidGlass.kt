package com.habits.app.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.WindowManager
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.habits.app.ui.theme.HabitsColors
import kotlin.math.roundToInt

class LiquidGlassBackdropState(
    val layer: GraphicsLayer,
    val hostView: View,
    val rootOriginProvider: () -> Offset
)

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }

enum class LiquidGlassTone {
    REGULAR,
    SURFACE,
    ELEVATED,
    PROMINENT,
    PRIMARY,
    DANGER
}

// Real-time GPU Backdrop Refraction + Chromatic Side Aberration shader (API 33+):
// Pulls live background pixels inward from the curved sides via SDF meniscus normals,
// splits R/G/B wavelengths dynamically along moving edges (no opaque/white bevel!), and keeps interiors luminous.
private const val LIQUID_GLASS_REFRACT_AGSL = """
uniform shader content;
uniform float2 uGlassSize;
uniform float2 uOriginOffset;
uniform float uCornerRadius;
uniform float uRefractionPx;
uniform float uDispersionPx;
uniform float2 uTouch;
uniform float uPressed;
uniform float uMotion;
uniform float uMotionDir;
uniform float4 uTintColor;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = uGlassSize * 0.5;
    float2 center = uOriginOffset + halfSize;
    float2 p = fragCoord - center;
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float d = sdRoundBox(p, halfSize, r);

    if (d > 2.0) {
        return content.eval(fragCoord);
    }

    float2 q = abs(p) - halfSize + r;
    float2 sgn = float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    float2 n = length(max(q, 0.0)) > 0.001
        ? normalize(max(q, 0.0) * sgn)
        : (q.x > q.y ? float2(sgn.x, 0.0) : float2(0.0, sgn.y));

    float rimDepth = clamp(min(uGlassSize.x, uGlassSize.y) * 0.44, 14.0, 42.0);
    float t = clamp((-d) / rimDepth, 0.0, 1.0);
    float edgeSlope = pow(1.0 - t, 1.80);
    float activeEnergy = clamp(uMotion + uPressed * 0.85, 0.0, 1.6);

    // Pull surroundings inward along curved edge normal + subtle horizontal stretch when gliding
    float2 motionShift = float2(uMotionDir * (14.0 * activeEnergy * edgeSlope), 0.0);
    float2 refractPull = n * (edgeSlope * (uRefractionPx + 12.0 * activeEnergy)) + motionShift;
    float2 centerLens = -p * (0.045 * (1.0 - edgeSlope));

    float2 toTouch = fragCoord - (uOriginOffset + uTouch);
    float touchDist = length(toTouch);
    float touchWave = exp(-touchDist / 84.0) * uPressed;
    float2 touchBend = (touchDist > 0.001 ? toTouch / touchDist : float2(0.0)) * (touchWave * 12.0);

    float2 sampleCoord = fragCoord + refractPull + centerLens + touchBend;
    float2 minBound = float2(1.0);
    float2 maxBound = max(uOriginOffset * 2.0 + uGlassSize - float2(1.0), minBound + float2(1.0));

    // Wavelength-split RGB dispersion strongest on curved lateral edges and amplified by button movement
    float2 disp = n * (edgeSlope * uDispersionPx * (1.0 + 1.85 * activeEnergy))
                + float2(uMotionDir * 6.0 * activeEnergy * edgeSlope, 0.0);
    half3 rCol = content.eval(clamp(sampleCoord + disp, minBound, maxBound)).rgb;
    half4 gCol = content.eval(clamp(sampleCoord, minBound, maxBound));
    half3 bCol = content.eval(clamp(sampleCoord - disp, minBound, maxBound)).rgb;
    half3 refracted = half3(rCol.r, gCol.g, bCol.b);

    // Luminous crystal glass clarity (prevents pills from dulling down dark over dark slate)
    half3 crystal = refracted * 1.18 + half3(0.040, 0.044, 0.052);
    half3 tinted = mix(crystal, uTintColor.rgb, uTintColor.a);

    // True chromatic aberration along curved left/right optical edges (zero monochrome white bevel!)
    float sideCurve = pow(abs(n.x), 0.90) * 0.78 + 0.22;
    float rimBand = pow(edgeSlope, 2.35) * sideCurve;
    float shiftSide = (n.x * (uMotionDir >= 0.0 ? 1.0 : -1.0));
    float warmMask = clamp(0.5 + 0.5 * shiftSide, 0.0, 1.0);
    float coolMask = 1.0 - warmMask;

    half3 warmFringe = half3(1.0, 0.24, 0.48) * warmMask;
    half3 coolFringe = half3(0.22, 0.80, 1.0) * coolMask;
    half3 topMint = half3(0.20, 0.92, 0.52) * clamp(-n.y, 0.0, 1.0) * 0.35;
    float chromaStrength = 0.22 + 0.58 * activeEnergy;
    half3 chromaticEdge = (warmFringe + coolFringe + topMint) * (rimBand * chromaStrength);

    float touchGlow = touchWave * 0.12;
    half3 finalRgb = clamp(tinted + chromaticEdge + half3(touchGlow * 0.65, touchGlow * 0.9, touchGlow), 0.0, 1.0);
    return half4(finalRgb, 1.0);
}
"""

// Procedural chromatic side-aberration Liquid Glass fallback (dialogs, inline switchers, and layer 0 buttons):
// NO flat grey bevel — curved left & right edges split spectral wavelengths cleanly as buttons move/press.
private const val LIQUID_GLASS_AGSL = """
uniform float2 uSize;
uniform float2 uTouch;
uniform float uPressed;
uniform float uMotion;
uniform float uMotionDir;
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

    float2 q = abs(p) - halfSize + r;
    float2 sgn = float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    float2 n = length(max(q, 0.0)) > 0.001
        ? normalize(max(q, 0.0) * sgn)
        : (q.x > q.y ? float2(sgn.x, 0.0) : float2(0.0, sgn.y));

    float rimDepth = clamp(min(uSize.x, uSize.y) * 0.42, 8.0, 26.0);
    float t = clamp((-d) / rimDepth, 0.0, 1.0);
    float edgeSlope = pow(1.0 - t, 2.2);
    float activeEnergy = clamp(uMotion + uPressed * 0.90, 0.0, 1.6);

    float sideWeight = pow(abs(n.x), 0.95) * 0.78 + 0.22;
    float rimMask = edgeSlope * sideWeight;

    float shiftSide = n.x * (uMotionDir >= 0.0 ? 1.0 : -1.0);
    float leftPol = clamp(0.5 - 0.5 * shiftSide, 0.0, 1.0);
    float rightPol = 1.0 - leftPol;

    half3 chromaSide = half3(0.24, 0.82, 1.0) * (leftPol * 0.34)
                     + half3(1.0, 0.26, 0.52) * (rightPol * 0.34)
                     + half3(uAmbientA.rgb) * 0.14;
    float chromaBoost = (0.35 + 0.95 * activeEnergy);

    float distTouch = length(fragCoord - uTouch);
    float touchRadius = clamp(min(uSize.x, uSize.y) * 0.90, 24.0, 150.0);
    float touchGlow = exp(-distTouch / touchRadius) * uPressed;

    float3 col = uTintColor.rgb + chromaSide * (rimMask * chromaBoost) + mix(float3(1.0), uAmbientA.rgb, 0.35) * (0.22 * touchGlow);
    float alpha = clamp(uTintColor.a + rimMask * (0.22 + 0.30 * activeEnergy) + 0.10 * touchGlow, 0.0, 0.94);
    return half4(col * alpha, alpha);
}
"""

private fun toneTint(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> Color(0xFF9EB4DC).copy(alpha = 0.09f)
    LiquidGlassTone.SURFACE -> Color(0xFF282E3A).copy(alpha = 0.22f)
    LiquidGlassTone.ELEVATED -> Color(0xFF1D2028).copy(alpha = 0.84f)
    LiquidGlassTone.PROMINENT -> Color(0xFFF6F7FB).copy(alpha = 0.96f)
    LiquidGlassTone.PRIMARY -> Color(0xFF196838).copy(alpha = 0.26f)
    LiquidGlassTone.DANGER -> Color(0xFF8C202B).copy(alpha = 0.30f)
}

private fun toneAmbientA(tone: LiquidGlassTone, overrideA: Color?): Color = overrideA ?: when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractCyan
    LiquidGlassTone.SURFACE -> HabitsColors.DiffractSky
    LiquidGlassTone.ELEVATED -> HabitsColors.DiffractCyan
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractSky
    LiquidGlassTone.PRIMARY -> HabitsColors.Primary
    LiquidGlassTone.DANGER -> HabitsColors.Error
}

private fun toneAmbientB(tone: LiquidGlassTone, overrideB: Color?): Color = overrideB ?: when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractMagenta
    LiquidGlassTone.SURFACE -> HabitsColors.Primary
    LiquidGlassTone.ELEVATED -> HabitsColors.Primary
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractCyan
    LiquidGlassTone.PRIMARY -> HabitsColors.DiffractCyan
    LiquidGlassTone.DANGER -> HabitsColors.DiffractAmber
}

internal fun toneContentColor(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR, LiquidGlassTone.SURFACE, LiquidGlassTone.ELEVATED -> HabitsColors.OnSurface
    LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
    LiquidGlassTone.PRIMARY -> Color.White
    LiquidGlassTone.DANGER -> HabitsColors.OnErrorContainer
}

private fun hairlineOutlineBrush(tone: LiquidGlassTone, activeBoost: Boolean): Brush {
    val alpha = when {
        tone == LiquidGlassTone.PROMINENT -> 0.40f
        activeBoost -> 0.14f
        else -> 0.08f
    }
    return Brush.horizontalGradient(
        listOf(
            Color.White.copy(alpha = alpha * 1.35f),
            Color.White.copy(alpha = alpha * 0.35f),
            Color.White.copy(alpha = alpha * 1.35f)
        )
    )
}

/**
 * Real-time optical Liquid Glass surface.
 * On API 33+ floating layers (dock, top pills, banners), captures live backdrop pixels behind
 * the composable and bends/disperses them along the curved sides with AGSL RuntimeShader
 * and Gaussian frost blur (zero opaque bevels).
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    touchOffset: Offset? = null,
    interactiveBoost: Boolean = false,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null,
    refractionDp: Dp = 28.dp,
    dispersionDp: Dp = 10.dp,
    blurDp: Dp = 3.5.dp,
    tintAlphaOverride: Float? = null,
    motionEnergy: Float = 0f,
    motionDir: Float = 1f
): Modifier {
    val baseTintRaw = toneTint(tone)
    val baseTint = if (tintAlphaOverride != null) baseTintRaw.copy(alpha = tintAlphaOverride) else baseTintRaw
    val ambA = toneAmbientA(tone, ambientLeftColor)
    val ambB = toneAmbientB(tone, ambientRightColor)

    val backdropState = LocalLiquidGlassBackdrop.current
    val currentView = LocalView.current
    val activeBackdrop = backdropState?.takeIf {
        it.hostView === currentView && tone != LiquidGlassTone.PROMINENT
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activeBackdrop != null) {
        val density = LocalDensity.current
        val refractShader = remember { RuntimeShader(LIQUID_GLASS_REFRACT_AGSL) }
        val glassLayer = rememberGraphicsLayer()
        var originInBackdrop by remember { mutableStateOf(Offset.Zero) }
        val padPx = with(density) { 28.dp.toPx() }
        val refractPx = with(density) { refractionDp.toPx() }
        val dispPx = with(density) { dispersionDp.toPx() }
        val blurPx = with(density) { blurDp.toPx() }

        return this
            .onGloballyPositioned { coords ->
                originInBackdrop = coords.positionInWindow() - activeBackdrop.rootOriginProvider()
            }
            .clip(shape)
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w > 1f && h > 1f && activeBackdrop.layer.size.width > 0 && activeBackdrop.layer.size.height > 0) {
                    val pad = padPx.roundToInt()
                    val recW = (w.roundToInt() + pad * 2).coerceAtLeast(1)
                    val recH = (h.roundToInt() + pad * 2).coerceAtLeast(1)
                    val radiusPx = (cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f)).coerceAtLeast(1f)
                    val touch = touchOffset ?: Offset(w * 0.5f, h * 0.5f)
                    val pressedFloat = if (interactiveBoost) 1f else 0f

                    refractShader.setFloatUniform("uGlassSize", w, h)
                    refractShader.setFloatUniform("uOriginOffset", pad.toFloat(), pad.toFloat())
                    refractShader.setFloatUniform("uCornerRadius", radiusPx)
                    refractShader.setFloatUniform("uRefractionPx", refractPx)
                    refractShader.setFloatUniform("uDispersionPx", dispPx)
                    refractShader.setFloatUniform("uTouch", touch.x, touch.y)
                    refractShader.setFloatUniform("uPressed", pressedFloat)
                    refractShader.setFloatUniform("uMotion", motionEnergy)
                    refractShader.setFloatUniform("uMotionDir", motionDir)
                    refractShader.setFloatUniform("uTintColor", baseTint.red, baseTint.green, baseTint.blue, baseTint.alpha)

                    val refractFx = AndroidRenderEffect.createRuntimeShaderEffect(refractShader, "content")
                    val chained = if (blurPx > 0.5f) {
                        val blurFx = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                        AndroidRenderEffect.createChainEffect(refractFx, blurFx)
                    } else {
                        refractFx
                    }
                    glassLayer.renderEffect = chained.asComposeRenderEffect()
                    glassLayer.record(
                        density = this,
                        layoutDirection = layoutDirection,
                        size = IntSize(recW, recH)
                    ) {
                        translate(left = -originInBackdrop.x + pad, top = -originInBackdrop.y + pad) {
                            drawLayer(activeBackdrop.layer)
                        }
                    }
                    translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                        drawLayer(glassLayer)
                    }
                } else {
                    drawRect(baseTint)
                }
            }
    }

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
                        setFloatUniform("uMotion", motionEnergy)
                        setFloatUniform("uMotionDir", motionDir)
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

            val fallbackBodyBrush = Brush.horizontalGradient(
                listOf(
                    ambA.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.04f else 0.14f),
                    baseTint,
                    ambB.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.04f else 0.14f)
                )
            )
            val touchGlowBrush = Brush.radialGradient(
                colors = listOf(
                    ambA.copy(alpha = if (interactiveBoost) 0.22f else 0.04f),
                    Color.Transparent
                ),
                center = touch,
                radius = (size.maxDimension * 0.65f).coerceAtLeast(20f)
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
}

/**
 * Interactive floating glass capsule modifier (used on top menu pills and focal glass buttons).
 */
@Composable
fun Modifier.liquidGlassInteractive(
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    pressScale: Float = 0.965f,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    var touchPoint by remember { mutableStateOf<Offset?>(null) }

    val animScale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "lgScale"
    )
    val motionEnergy by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.0f else 0.08f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "lgMotion"
    )

    return this
        .graphicsLayer {
            scaleX = animScale
            scaleY = animScale
        }
        .alpha(if (enabled) 1f else 0.42f)
        .liquidGlassSurface(
            shape = shape,
            tone = tone,
            cornerRadiusDp = cornerRadiusDp,
            touchOffset = touchPoint,
            interactiveBoost = pressed && enabled,
            ambientLeftColor = ambientLeftColor,
            ambientRightColor = ambientRightColor,
            motionEnergy = motionEnergy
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
 * Apple Screen Time / Settings minimalist InsetGrouped container:
 * fast single-pass translucent dark slate fill with an ultra-delicate top light edge (zero heavy borders).
 */
@Composable
fun AppleInsetGroupedSection(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tintColor: Color = HabitsColors.SurfaceContainerLow.copy(alpha = 0.88f),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tintColor)
            .border(0.5.dp, Color.White.copy(alpha = 0.07f), shape),
        content = content
    )
}

@Composable
fun AppleHairlineDivider(startIndent: Dp = 16.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.6.dp)
            .background(HabitsColors.Separator)
    )
}

/**
 * Lightweight, fast interactive modifier for content buttons & list rows (no per-item RuntimeShader):
 * gives tactile Apple press-in compression + delicate specular sheen without slowing down scrolls.
 */
@Composable
fun Modifier.appleTactilePress(
    onClick: () -> Unit,
    enabled: Boolean = true,
    pressScale: Float = 0.965f
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "applePress"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .alpha(if (enabled) 1f else 0.42f)
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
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
 * Legacy-compatible thin glass card wrapper using lightweight Apple grouped chrome so long lists stay 60/120 FPS.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tone: LiquidGlassTone = LiquidGlassTone.SURFACE,
    ambientLeftColor: Color? = null,
    ambientRightColor: Color? = null,
    content: @Composable BoxScopeContent.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = when (tone) {
        LiquidGlassTone.PRIMARY -> Color(0xFF143522).copy(alpha = 0.72f)
        LiquidGlassTone.DANGER -> Color(0xFF3E161B).copy(alpha = 0.78f)
        else -> HabitsColors.SurfaceContainerLow.copy(alpha = 0.88f)
    }
    val edgeTop = when (tone) {
        LiquidGlassTone.PRIMARY -> HabitsColors.Primary.copy(alpha = 0.25f)
        LiquidGlassTone.DANGER -> HabitsColors.Error.copy(alpha = 0.28f)
        else -> (ambientLeftColor ?: Color.White).copy(alpha = 0.07f)
    }
    val edgeBottom = (ambientRightColor ?: Color.Transparent).copy(alpha = 0.04f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(
                0.5.dp,
                Brush.verticalGradient(listOf(edgeTop, Color.Transparent, edgeBottom)),
                shape
            )
    ) {
        BoxScopeContent(this).content()
    }
}

class BoxScopeContent(private val scope: BoxScope) : BoxScope by scope

/**
 * Clean non-glass inset grouping well inside cards/sheets (follows HIG "avoid glass on glass").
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
    val bg = when (tone) {
        LiquidGlassTone.PRIMARY -> HabitsColors.PrimaryContainer.copy(alpha = 0.55f)
        LiquidGlassTone.DANGER -> HabitsColors.ErrorContainer.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.055f)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .padding(padding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/**
 * Floating Apple iOS sheet/modal surface with real Android 12+ background blur and optical top meniscus.
 */
@Composable
fun LiquidGlassDialogCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tone: LiquidGlassTone = LiquidGlassTone.ELEVATED,
    ambientLeftColor: Color? = HabitsColors.DiffractCyan,
    ambientRightColor: Color? = HabitsColors.DiffractSky,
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
                blurBehindRadius = 42
            }
            win.setDimAmount(0.45f)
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
    size: Dp = 32.dp
) {
    LiquidGlassIconButton(
        icon = Icons.Rounded.Close,
        contentDescription = "Close",
        onClick = onClick,
        size = size,
        iconSize = 17.dp,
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
    size: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    iconTint: Color? = null,
    enabled: Boolean = true
) {
    val resolvedTint = iconTint ?: when (tone) {
        LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
        LiquidGlassTone.PRIMARY -> HabitsColors.Primary
        LiquidGlassTone.DANGER -> HabitsColors.Error
        else -> HabitsColors.OnSurface
    }
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (tone == LiquidGlassTone.PROMINENT) {
                    Modifier
                        .appleTactilePress(onClick = onClick, enabled = enabled, pressScale = 0.88f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.96f))
                } else {
                    Modifier.liquidGlassInteractive(
                        onClick = onClick,
                        enabled = enabled,
                        shape = CircleShape,
                        tone = tone,
                        pressScale = 0.88f
                    )
                }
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    minHeight: Dp = 46.dp,
    content: @Composable RowScope.() -> Unit
) {
    val fgColor by animateColorAsState(
        targetValue = when (tone) {
            LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
            LiquidGlassTone.PRIMARY -> HabitsColors.Primary
            LiquidGlassTone.DANGER -> HabitsColors.Error
            else -> HabitsColors.OnSurface
        },
        animationSpec = tween(150),
        label = "pillFg"
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .then(
                if (tone == LiquidGlassTone.PROMINENT) {
                    Modifier
                        .appleTactilePress(onClick = onClick, enabled = enabled, pressScale = 0.96f)
                        .clip(shape)
                        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE7EAEF))))
                } else {
                    Modifier.liquidGlassInteractive(
                        onClick = onClick,
                        enabled = enabled,
                        shape = shape,
                        tone = tone,
                        cornerRadiusDp = cornerRadiusDp,
                        pressScale = 0.96f
                    )
                }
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && dangerWhenSelected -> HabitsColors.Error.copy(alpha = 0.24f)
            selected -> Color.White.copy(alpha = 0.95f)
            else -> Color.White.copy(alpha = 0.07f)
        },
        animationSpec = tween(140),
        label = "chipBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected && dangerWhenSelected -> HabitsColors.Error
            selected -> HabitsColors.InverseOnSurface
            else -> HabitsColors.OnSurfaceVariant
        },
        animationSpec = tween(140),
        label = "chipFg"
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 30.dp)
            .appleTactilePress(onClick = onClick, pressScale = 0.94f)
            .clip(shape)
            .background(bgColor)
            .then(
                if (selected && dangerWhenSelected) {
                    Modifier.border(0.7.dp, HabitsColors.Error.copy(alpha = 0.5f), shape)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                content = { content() }
            )
        }
    }
}
