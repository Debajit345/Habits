package com.habits.app.ui.components

import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter as AndroidColorMatrixColorFilter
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.roundToInt

private val VibrancyRenderColorFilter by lazy {
    val cm = AndroidColorMatrix().apply { setSaturation(1.45f) }
    AndroidColorMatrixColorFilter(cm)
}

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

// Apple iOS 26 / Water-Droplet Adaptive Frost + SDF Lens Shader with 7-band chromatic dispersion (API 33+).
// Center interior smoothly frosts and dims underneath text (localBlur -> interiorBlurPx, frostTint) so upper
// foreground labels stay crisp; curved outer lining drops blur & tint toward 0 so text touching the rim
// bends along circleMap() and disperses cleanly into live flowing 7-band rainbow wavelengths.
internal const val LIQUID_GLASS_REFRACT_AGSL = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float cornerRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;
uniform float interiorBlurPx;
uniform float4 frostTint;

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(clamp(1.0 - x * x, 0.0, 1.0));
}

// Dual-ring 13-tap frosted Poisson kernel prevents double-text ghosting while softening underneath labels cleanly
half4 sampleFrosted(float2 p, float blurR) {
    if (blurR <= 0.75) {
        return content.eval(p);
    }
    float r1 = blurR * 0.48;
    float d2 = blurR * 0.7071;
    half4 acc = content.eval(p) * 0.16;
    acc += content.eval(p + float2( r1, 0.0)) * 0.09;
    acc += content.eval(p + float2(-r1, 0.0)) * 0.09;
    acc += content.eval(p + float2(0.0,  r1)) * 0.09;
    acc += content.eval(p + float2(0.0, -r1)) * 0.09;
    acc += content.eval(p + float2( blurR, 0.0)) * 0.06;
    acc += content.eval(p + float2(-blurR, 0.0)) * 0.06;
    acc += content.eval(p + float2(0.0,  blurR)) * 0.06;
    acc += content.eval(p + float2(0.0, -blurR)) * 0.06;
    acc += content.eval(p + float2( d2,  d2)) * 0.06;
    acc += content.eval(p + float2(-d2,  d2)) * 0.06;
    acc += content.eval(p + float2( d2, -d2)) * 0.06;
    acc += content.eval(p + float2(-d2, -d2)) * 0.06;
    return acc;
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (sd > 2.0) {
        return content.eval(coord);
    }

    float depth = max(-sd, 0.0);
    float normDepth = clamp(depth / max(refractionHeight, 1.0), 0.0, 1.0);
    float edgeFactor = 1.0 - normDepth;

    if (depth >= refractionHeight || refractionHeight <= 0.5) {
        half4 frosted = sampleFrosted(coord, interiorBlurPx);
        return half4(mix(frosted.rgb, frostTint.rgb, frostTint.a), frosted.a);
    }

    float localBlur = interiorBlurPx * smoothstep(0.10, 0.90, normDepth);
    float d = circleMap(edgeFactor) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 centerDir = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0);
    float2 grad = normalize(rawGrad + 0.35 * centerDir);

    float2 refractedCoord = coord + d * grad;

    half4 baseSample;
    if (chromaticAberration <= 0.01) {
        baseSample = sampleFrosted(refractedCoord, localBlur);
    } else {
        // Uniformly flows around ALL curved edges (top, bottom, left, right, corners)
        // as real underneath text touches the pill lining!
        float2 dispersedCoord = grad * (d * chromaticAberration * (0.35 + 0.65 * edgeFactor));
        float rimBlur = localBlur * 0.25;

        half4 color = half4(0.0);

        half4 red = sampleFrosted(refractedCoord + dispersedCoord, rimBlur);
        color.r += red.r / 3.5;
        color.a += red.a / 7.0;

        half4 orange = sampleFrosted(refractedCoord + dispersedCoord * (2.0 / 3.0), rimBlur);
        color.r += orange.r / 3.5;
        color.g += orange.g / 7.0;
        color.a += orange.a / 7.0;

        half4 yellow = sampleFrosted(refractedCoord + dispersedCoord * (1.0 / 3.0), rimBlur);
        color.r += yellow.r / 3.5;
        color.g += yellow.g / 3.5;
        color.a += yellow.a / 7.0;

        half4 green = sampleFrosted(refractedCoord, rimBlur);
        color.g += green.g / 3.5;
        color.a += green.a / 7.0;

        half4 cyan = sampleFrosted(refractedCoord - dispersedCoord * (1.0 / 3.0), rimBlur);
        color.g += cyan.g / 3.5;
        color.b += cyan.b / 3.0;
        color.a += cyan.a / 7.0;

        half4 blue = sampleFrosted(refractedCoord - dispersedCoord * (2.0 / 3.0), rimBlur);
        color.b += blue.b / 3.0;
        color.a += blue.a / 7.0;

        half4 purple = sampleFrosted(refractedCoord - dispersedCoord, rimBlur);
        color.r += purple.r / 7.0;
        color.b += purple.b / 3.0;
        color.a += purple.a / 7.0;

        baseSample = color;
    }

    // Center adopts frostTint cleanly to keep upper text legible; outer water-droplet rim stays crystal clear
    float localTintAlpha = frostTint.a * smoothstep(0.05, 0.72, normDepth);
    half3 rgb = mix(baseSample.rgb, frostTint.rgb, localTintAlpha);
    return half4(rgb, baseSample.a);
}
"""

// Crisp foreground optical chromatic-aberration micro-fringe for upper labels/icons over frosted glass:
// leaves interior glyph strokes 100% razor sharp while adding subtle R/B optical edge separation outside alpha=0.
internal const val TEXT_CHROMA_AGSL = """
uniform shader content;
uniform float shiftPx;

half4 main(float2 coord) {
    half4 c = content.eval(coord);
    half r = content.eval(coord + float2(shiftPx, 0.0)).r;
    half b = content.eval(coord - float2(shiftPx, 0.0)).b;
    float edgeFringe = (1.0 - c.a) * 0.45;
    half rOut = max(c.r, r * edgeFringe);
    half gOut = c.g;
    half bOut = max(c.b, b * edgeFringe);
    float aOut = max(c.a, max(r, b) * edgeFringe);
    return half4(rOut, gOut, bOut, aOut);
}
"""

// Apple 45-degree specular rim highlight shader (blended with BlendMode.Plus along a hairline Stroke).
internal const val LIQUID_GLASS_HIGHLIGHT_AGSL = """
uniform float2 size;
uniform float cornerRadius;
uniform float angle;
uniform float falloff;

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    return half4(1.0, 1.0, 1.0, 1.0) * intensity;
}
"""

// Clean translucent Liquid Glass fallback for Dialog/Popup windows & Layer 0 inline controls.
private const val LIQUID_GLASS_AGSL = """
uniform float2 uSize;
uniform float2 uTouch;
uniform float uPressed;
uniform float4 uTintColor;
uniform float4 uAmbientA;

half4 main(float2 fragCoord) {
    float vSheen = 1.0 - clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);
    float distTouch = length(fragCoord - uTouch);
    float touchRadius = clamp(min(uSize.x, uSize.y) * 0.90, 24.0, 150.0);
    float touchGlow = exp(-distTouch / touchRadius) * uPressed;

    float3 col = uTintColor.rgb + float3(1.0) * (0.04 * vSheen) + mix(float3(1.0), uAmbientA.rgb, 0.25) * (0.18 * touchGlow);
    float alpha = clamp(uTintColor.a + 0.08 * touchGlow, 0.0, 0.92);
    return half4(col * alpha, alpha);
}
"""

private fun toneTint(tone: LiquidGlassTone): Color = when (tone) {
    LiquidGlassTone.REGULAR -> Color(0xFF12151E).copy(alpha = 0.56f)
    LiquidGlassTone.SURFACE -> Color(0xFF141720).copy(alpha = 0.62f)
    LiquidGlassTone.ELEVATED -> Color(0xFF1A1D26).copy(alpha = 0.86f)
    LiquidGlassTone.PROMINENT -> Color(0xFFF6F7FB).copy(alpha = 0.96f)
    LiquidGlassTone.PRIMARY -> Color(0xFF143C24).copy(alpha = 0.50f)
    LiquidGlassTone.DANGER -> Color(0xFF54141C).copy(alpha = 0.54f)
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
 * Adds a crisp 1.15dp optical R/B chromatic micro-fringe outside foreground glyphs & icons
 * on API 33+ without blurring stroke interiors, making upper pill text stand out cleanly over frosted glass.
 */
@Composable
fun Modifier.chromaticForegroundText(shiftDp: Dp = 1.15.dp): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val density = LocalDensity.current
    val shader = remember { RuntimeShader(TEXT_CHROMA_AGSL) }
    val shiftPx = with(density) { shiftDp.toPx() }
    return this.graphicsLayer {
        shader.setFloatUniform("shiftPx", shiftPx)
        renderEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}

/**
 * Real optical Liquid Glass surface modeled directly on Apple iOS 26 / Water-Droplet SDF optics:
 * vibrancy() -> adaptive 13-tap frosted interior blur + crystal-clear curved rim refraction &
 * flowing 7-band chromatic dispersion around all edges -> 45-degree additive specular glint.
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
    refractionHeightDp: Dp = 12.dp,
    refractionAmountDp: Dp = 20.dp,
    interiorBlurDp: Dp = 12.dp,
    tintAlphaOverride: Float? = null,
    tintColorOverride: Color? = null,
    chromaticStrength: Float = 0.85f,
    highlightAlpha: Float = 0.34f,
    extraBackdropLayer: GraphicsLayer? = null,
    extraBackdropOriginInBackdrop: (() -> Offset)? = null
): Modifier {
    val baseTintRaw = tintColorOverride ?: toneTint(tone)
    val baseTint = if (tintAlphaOverride != null) baseTintRaw.copy(alpha = tintAlphaOverride) else baseTintRaw
    val ambA = toneAmbientA(tone, ambientLeftColor)

    val backdropState = LocalLiquidGlassBackdrop.current
    val currentView = LocalView.current
    val activeBackdrop = backdropState?.takeIf {
        it.hostView === currentView && tone != LiquidGlassTone.PROMINENT
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activeBackdrop != null) {
        val density = LocalDensity.current
        val refractShader = remember { RuntimeShader(LIQUID_GLASS_REFRACT_AGSL) }
        val highlightShader = remember { RuntimeShader(LIQUID_GLASS_HIGHLIGHT_AGSL) }
        val glassLayer = rememberGraphicsLayer()
        var originInBackdrop by remember { mutableStateOf(Offset.Zero) }
        val padPx = with(density) { 26.dp.toPx() }
        val refrHeightPx = with(density) { refractionHeightDp.toPx() }
        val refrAmountPx = with(density) { refractionAmountDp.toPx() }
        val interiorBlurPx = with(density) { interiorBlurDp.toPx() }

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

                    refractShader.setFloatUniform("size", w, h)
                    refractShader.setFloatUniform("offset", -pad.toFloat(), -pad.toFloat())
                    refractShader.setFloatUniform("cornerRadius", radiusPx)
                    refractShader.setFloatUniform("refractionHeight", refrHeightPx.coerceAtMost(size.minDimension * 0.5f))
                    refractShader.setFloatUniform("refractionAmount", -refrAmountPx)
                    refractShader.setFloatUniform("chromaticAberration", chromaticStrength)
                    refractShader.setFloatUniform("interiorBlurPx", interiorBlurPx)
                    refractShader.setFloatUniform("frostTint", baseTint.red, baseTint.green, baseTint.blue, baseTint.alpha)

                    val vibrancyFx = AndroidRenderEffect.createColorFilterEffect(VibrancyRenderColorFilter)
                    val refractFx = AndroidRenderEffect.createRuntimeShaderEffect(refractShader, "content")
                    glassLayer.renderEffect = AndroidRenderEffect.createChainEffect(refractFx, vibrancyFx).asComposeRenderEffect()
                    glassLayer.record(
                        density = this,
                        layoutDirection = layoutDirection,
                        size = IntSize(recW, recH)
                    ) {
                        translate(left = -originInBackdrop.x + pad, top = -originInBackdrop.y + pad) {
                            drawLayer(activeBackdrop.layer)
                        }
                        if (extraBackdropLayer != null && extraBackdropOriginInBackdrop != null) {
                            val extraOrg = extraBackdropOriginInBackdrop()
                            translate(
                                left = extraOrg.x - originInBackdrop.x + pad,
                                top = extraOrg.y - originInBackdrop.y + pad
                            ) {
                                drawLayer(extraBackdropLayer)
                            }
                        }
                    }
                    translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                        drawLayer(glassLayer)
                    }
                } else if (baseTint.alpha > 0.005f) {
                    drawRect(baseTint)
                }
                if (highlightAlpha > 0.01f) {
                    val radiusPx = (cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f)).coerceAtLeast(1f)
                    highlightShader.setFloatUniform("size", w, h)
                    highlightShader.setFloatUniform("cornerRadius", radiusPx)
                    highlightShader.setFloatUniform("angle", (45f * PI / 180f).toFloat())
                    highlightShader.setFloatUniform("falloff", 1.15f)
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = ShaderBrush(highlightShader),
                        alpha = highlightAlpha,
                        style = Stroke(width = 1.dp.toPx()),
                        blendMode = BlendMode.Plus
                    )
                }
            }
    }

    return this
        .clip(shape)
        .drawWithCache {
            val touch = touchOffset ?: Offset(size.width * 0.28f, size.height * 0.22f)
            val pressedFloat = if (interactiveBoost) 1f else 0f
            val radiusPx = (cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f)).coerceAtLeast(1f)

            val shaderBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
                        setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        setFloatUniform("uTouch", touch.x, touch.y)
                        setFloatUniform("uPressed", pressedFloat)
                        setFloatUniform("uTintColor", baseTint.red, baseTint.green, baseTint.blue, baseTint.alpha)
                        setFloatUniform("uAmbientA", ambA.red, ambA.green, ambA.blue, ambA.alpha)
                    }
                    ShaderBrush(shader)
                }.getOrNull()
            } else {
                null
            }

            val hlBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && highlightAlpha > 0.01f && tone != LiquidGlassTone.PROMINENT) {
                runCatching {
                    val hShader = RuntimeShader(LIQUID_GLASS_HIGHLIGHT_AGSL).apply {
                        setFloatUniform("size", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        setFloatUniform("cornerRadius", radiusPx)
                        setFloatUniform("angle", (45f * PI / 180f).toFloat())
                        setFloatUniform("falloff", 1.15f)
                    }
                    ShaderBrush(hShader)
                }.getOrNull()
            } else {
                null
            }

            val outline = shape.createOutline(size, layoutDirection, this)
            val fallbackBodyBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.98f else baseTint.alpha + 0.05f),
                    baseTint
                )
            )
            val strokeFallbackBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = highlightAlpha * 0.55f),
                    Color.Transparent,
                    Color.Transparent,
                    Color.White.copy(alpha = highlightAlpha * 0.35f)
                )
            )

            onDrawBehind {
                if (shaderBrush != null) {
                    drawRect(brush = shaderBrush)
                } else {
                    drawRect(brush = fallbackBodyBrush)
                }
                if (highlightAlpha > 0.01f && tone != LiquidGlassTone.PROMINENT) {
                    drawOutline(
                        outline = outline,
                        brush = hlBrush ?: strokeFallbackBrush,
                        alpha = if (hlBrush != null) highlightAlpha else 1f,
                        style = Stroke(width = 1.dp.toPx()),
                        blendMode = BlendMode.Plus
                    )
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
            refractionHeightDp = 11.dp,
            refractionAmountDp = if (pressed) 24.dp else 18.dp,
            interiorBlurDp = 12.dp,
            chromaticStrength = if (pressed && enabled) 1.40f else 0.90f,
            highlightAlpha = if (pressed && enabled) 0.58f else 0.34f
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
