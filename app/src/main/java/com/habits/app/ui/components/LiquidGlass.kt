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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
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

// Apple iOS 26 / Water-Droplet Curved Meniscus Refraction & Dispersion Shader (API 33+).
// Runs over the live backdrop ONLY along the outer curved glass rim (normDepth < 0.42), while a separate
// hardware Skia Gaussian Blur layer provides silky, zero-ghosting frosted interior contrast underneath labels.
internal const val LIQUID_GLASS_REFRACT_AGSL = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float2 bufSize;
uniform float cornerRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float2 pos = max(cornerCoord, 0.0);
    float len = length(pos);
    if (len > 0.0005) {
        return sign(coord) * (pos / len);
    }
    float gradX = step(cornerCoord.y, cornerCoord.x);
    return sign(coord) * float2(gradX, 1.0 - gradX);
}

float circleMap(float x) {
    return 1.0 - sqrt(clamp(1.0 - x * x, 0.0, 1.0));
}

half4 sampleClamped(float2 p) {
    float2 c = clamp(p, float2(1.0), max(bufSize - float2(2.0), float2(2.0)));
    return content.eval(c);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (sd > 0.5 || refractionHeight <= 0.5) {
        return half4(0.0);
    }

    float depth = max(-sd, 0.0);
    float normDepth = clamp(depth / max(refractionHeight, 1.0), 0.0, 1.0);
    // Smooth optical transition: 100% live curved refraction at the bezel -> 0% inside frosted core
    float rimMask = smoothstep(0.44, 0.0, normDepth);
    if (rimMask <= 0.004) {
        return half4(0.0);
    }

    float edgeFactor = clamp(1.0 - normDepth, 0.0, 1.0);
    float safeRefract = clamp(refractionAmount, -min(halfSize.x, halfSize.y) * 0.55, min(halfSize.x, halfSize.y) * 0.55);
    float d = circleMap(edgeFactor) * safeRefract;

    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, radius);
    float2 centerDir = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0);
    float2 grad = normalize(rawGrad + 0.28 * centerDir);
    float2 refractedCoord = coord + d * grad;

    half4 baseSample;
    if (chromaticAberration <= 0.01) {
        baseSample = sampleClamped(refractedCoord);
    } else {
        // Balanced 7-band spectral dispersion (equal unit sum per R/G/B channel, subtle meniscus spread)
        float spreadPx = min(abs(d) * 0.16 * chromaticAberration * (0.45 + 0.55 * edgeFactor), 4.5);
        float2 disp = grad * spreadPx;

        half4 b0 = sampleClamped(refractedCoord + disp);
        half4 b1 = sampleClamped(refractedCoord + disp * (2.0 / 3.0));
        half4 b2 = sampleClamped(refractedCoord + disp * (1.0 / 3.0));
        half4 b3 = sampleClamped(refractedCoord);
        half4 b4 = sampleClamped(refractedCoord - disp * (1.0 / 3.0));
        half4 b5 = sampleClamped(refractedCoord - disp * (2.0 / 3.0));
        half4 b6 = sampleClamped(refractedCoord - disp);

        half r = (b0.r * 1.0 + b1.r * 0.6 + b2.r * 0.2) / 1.8;
        half g = (b2.g * 0.4 + b3.g * 1.0 + b4.g * 0.4) / 1.8;
        half b = (b4.b * 0.2 + b5.b * 0.6 + b6.b * 1.0) / 1.8;
        half a = (b0.a + b1.a + b2.a + b3.a + b4.a + b5.a + b6.a) / 7.0;
        baseSample = half4(min(half3(r, g, b), half3(a)), a);
    }

    float outAlpha = clamp(baseSample.a * rimMask, 0.0, 1.0);
    return half4(min(baseSample.rgb * rimMask, half3(outAlpha)), outAlpha);
}
"""

// Apple 45-degree specular rim highlight shader (blended with BlendMode.Plus along an inset hairline Stroke).
internal const val LIQUID_GLASS_HIGHLIGHT_AGSL = """
uniform float2 size;
uniform float cornerRadius;
uniform float angle;
uniform float falloff;

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float2 pos = max(cornerCoord, 0.0);
    float len = length(pos);
    if (len > 0.0005) {
        return sign(coord) * (pos / len);
    }
    float gradX = step(cornerCoord.y, cornerCoord.x);
    return sign(coord) * float2(gradX, 1.0 - gradX);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, radius);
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
    LiquidGlassTone.REGULAR -> Color(0xFF12151E).copy(alpha = 0.64f)
    LiquidGlassTone.SURFACE -> Color(0xFF141720).copy(alpha = 0.68f)
    LiquidGlassTone.ELEVATED -> Color(0xFF1A1D26).copy(alpha = 0.90f)
    LiquidGlassTone.PROMINENT -> Color(0xFFF6F7FB).copy(alpha = 0.96f)
    LiquidGlassTone.PRIMARY -> Color(0xFF143C24).copy(alpha = 0.56f)
    LiquidGlassTone.DANGER -> Color(0xFF54141C).copy(alpha = 0.64f)
}

private fun toneAmbientA(tone: LiquidGlassTone, overrideA: Color?): Color = overrideA ?: when (tone) {
    LiquidGlassTone.REGULAR -> HabitsColors.DiffractCyan
    LiquidGlassTone.SURFACE -> HabitsColors.DiffractSky
    LiquidGlassTone.ELEVATED -> HabitsColors.DiffractCyan
    LiquidGlassTone.PROMINENT -> HabitsColors.DiffractSky
    LiquidGlassTone.PRIMARY -> HabitsColors.Primary
    LiquidGlassTone.DANGER -> HabitsColors.Error
}

/**
 * Real optical Liquid Glass surface modeled on Apple iOS 26 / Water-Droplet SDF optics:
 * Hardware-accelerated Skia Gaussian frosted interior + live curved meniscus refraction & dispersion rim
 * + inset 45-degree additive specular glint, with RenderEffect chains cached outside draw passes.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = CircleShape,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    cornerRadiusDp: Dp? = null,
    touchOffset: Offset? = null,
    interactiveBoost: Boolean = false,
    ambientLeftColor: Color? = null,
    refractionHeightDp: Dp = 12.dp,
    refractionAmountDp: Dp = 20.dp,
    interiorBlurDp: Dp = 12.dp,
    tintAlphaOverride: Float? = null,
    tintColorOverride: Color? = null,
    chromaticStrength: Float = 0.85f,
    highlightAlpha: Float = 0.34f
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
        val highlightBrush = remember(highlightShader) { ShaderBrush(highlightShader) }
        val frostLayer = rememberGraphicsLayer()
        val refractRimLayer = rememberGraphicsLayer()
        var originInBackdrop by remember { mutableStateOf(Offset.Zero) }
        val padPx = with(density) { 20.dp.toPx() }
        val refrHeightPx = with(density) { refractionHeightDp.toPx() }
        val refrAmountPx = with(density) { refractionAmountDp.toPx() }
        val interiorBlurPx = with(density) { interiorBlurDp.toPx() }.coerceAtLeast(1f)

        val vibrancyFx = remember { AndroidRenderEffect.createColorFilterEffect(VibrancyRenderColorFilter) }
        val frostRenderEffect = remember(interiorBlurPx, vibrancyFx) {
            val blurFx = AndroidRenderEffect.createBlurEffect(interiorBlurPx, interiorBlurPx, Shader.TileMode.CLAMP)
            AndroidRenderEffect.createChainEffect(blurFx, vibrancyFx).asComposeRenderEffect()
        }
        val refractRenderEffect = remember(refractShader, vibrancyFx) {
            val refractFx = AndroidRenderEffect.createRuntimeShaderEffect(refractShader, "content")
            AndroidRenderEffect.createChainEffect(refractFx, vibrancyFx).asComposeRenderEffect()
        }
        val tintWashBrush = remember(baseTint) {
            Brush.verticalGradient(
                listOf(
                    baseTint.copy(alpha = (baseTint.alpha + 0.04f).coerceAtMost(0.92f)),
                    baseTint
                )
            )
        }

        return this
            .onGloballyPositioned { coords ->
                originInBackdrop = coords.positionInWindow() - activeBackdrop.rootOriginProvider()
            }
            .clip(shape)
            .drawBehind {
                val w = size.width
                val h = size.height
                val radiusPx = (cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f))
                    .coerceIn(1f, (size.minDimension * 0.5f).coerceAtLeast(1f))
                if (w > 1f && h > 1f && activeBackdrop.layer.size.width > 0 && activeBackdrop.layer.size.height > 0) {
                    val pad = padPx.roundToInt()
                    val recW = (w.roundToInt() + pad * 2).coerceAtLeast(2)
                    val recH = (h.roundToInt() + pad * 2).coerceAtLeast(2)

                    frostLayer.renderEffect = frostRenderEffect
                    frostLayer.record(
                        density = this,
                        layoutDirection = layoutDirection,
                        size = IntSize(recW, recH)
                    ) {
                        drawRect(HabitsColors.Surface)
                        translate(left = -originInBackdrop.x + pad, top = -originInBackdrop.y + pad) {
                            drawLayer(activeBackdrop.layer)
                        }
                    }
                    translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                        drawLayer(frostLayer)
                    }

                    if (baseTint.alpha > 0.005f) {
                        drawRect(tintWashBrush)
                    }

                    refractShader.setFloatUniform("size", w, h)
                    refractShader.setFloatUniform("offset", -pad.toFloat(), -pad.toFloat())
                    refractShader.setFloatUniform("bufSize", recW.toFloat(), recH.toFloat())
                    refractShader.setFloatUniform("cornerRadius", radiusPx)
                    refractShader.setFloatUniform("refractionHeight", refrHeightPx.coerceAtMost(size.minDimension * 0.48f))
                    refractShader.setFloatUniform("refractionAmount", -refrAmountPx)
                    refractShader.setFloatUniform("chromaticAberration", chromaticStrength)

                    refractRimLayer.renderEffect = refractRenderEffect
                    refractRimLayer.record(
                        density = this,
                        layoutDirection = layoutDirection,
                        size = IntSize(recW, recH)
                    ) {
                        drawRect(HabitsColors.Surface)
                        translate(left = -originInBackdrop.x + pad, top = -originInBackdrop.y + pad) {
                            drawLayer(activeBackdrop.layer)
                        }
                    }
                    translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                        drawLayer(refractRimLayer)
                    }
                } else if (baseTint.alpha > 0.005f) {
                    drawRect(baseTint)
                }

                if (highlightAlpha > 0.01f) {
                    highlightShader.setFloatUniform("size", w, h)
                    highlightShader.setFloatUniform("cornerRadius", radiusPx)
                    highlightShader.setFloatUniform("angle", (45f * PI / 180f).toFloat())
                    highlightShader.setFloatUniform("falloff", 1.15f)
                    val strokeW = 1.dp.toPx()
                    val halfS = strokeW * 0.5f
                    val insetRadius = (radiusPx - halfS).coerceAtLeast(1f)
                    drawRoundRect(
                        brush = highlightBrush,
                        topLeft = Offset(halfS, halfS),
                        size = Size((w - strokeW).coerceAtLeast(1f), (h - strokeW).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(insetRadius, insetRadius),
                        alpha = highlightAlpha,
                        style = Stroke(width = strokeW),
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
            val radiusPx = (cornerRadiusDp?.toPx() ?: (size.minDimension * 0.5f))
                .coerceIn(1f, (size.minDimension * 0.5f).coerceAtLeast(1f))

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

            val fallbackBodyBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (tone == LiquidGlassTone.PROMINENT) 0.98f else (baseTint.alpha + 0.05f).coerceAtMost(0.95f)),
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
            val strokeW = 1.dp.toPx()
            val halfS = strokeW * 0.5f
            val insetRadius = (radiusPx - halfS).coerceAtLeast(1f)

            onDrawBehind {
                if (shaderBrush != null) {
                    drawRect(brush = shaderBrush)
                } else {
                    drawRect(brush = fallbackBodyBrush)
                }
                if (highlightAlpha > 0.01f && tone != LiquidGlassTone.PROMINENT) {
                    drawRoundRect(
                        brush = hlBrush ?: strokeFallbackBrush,
                        topLeft = Offset(halfS, halfS),
                        size = Size((size.width - strokeW).coerceAtLeast(1f), (size.height - strokeW).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(insetRadius, insetRadius),
                        alpha = if (hlBrush != null) highlightAlpha else 1f,
                        style = Stroke(width = strokeW),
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
    role: Role = Role.Button,
    onClickLabel: String? = null
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val reducedMotion = LocalReducedMotion.current

    val animScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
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
            refractionHeightDp = 11.dp,
            refractionAmountDp = if (pressed) 24.dp else 18.dp,
            interiorBlurDp = 12.dp,
            chromaticStrength = if (pressed && enabled) 1.40f else 0.90f,
            highlightAlpha = if (pressed && enabled) 0.58f else 0.34f
        )
        .pointerInput(enabled, touchSlop) {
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
                        if (!ch.pressed || ch.isConsumed || (ch.position - down.position).getDistance() > touchSlop) {
                            break
                        }
                    }
                } finally {
                    pressed = false
                }
            }
        }
        .clickable(
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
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
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tone: LiquidGlassTone = LiquidGlassTone.REGULAR,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadius,
                interactiveBoost = true,
                tintAlphaOverride = 0.90f
            ),
        content = content
    )
}

@Composable
fun LiquidGlassInnerWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    padding: PaddingValues = PaddingValues(14.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    AppleInsetGroupedSection(
        cornerRadius = cornerRadius,
        tintColor = HabitsColors.SurfaceContainer.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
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
    pressScale: Float = 0.965f,
    role: Role? = Role.Button,
    onClickLabel: String? = null
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "applePress"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .alpha(if (enabled) 1f else 0.42f)
        .pointerInput(enabled, touchSlop) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressed = true
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
                        if (!ch.pressed || ch.isConsumed || (ch.position - down.position).getDistance() > touchSlop) {
                            break
                        }
                    }
                } finally {
                    pressed = false
                }
            }
        }
        .clickable(
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
}

/**
 * Floating Apple iOS sheet/modal surface with spring entrance, host backdrop blur sync, and optional FLAG_SECURE.
 */
@Composable
fun LiquidGlassDialogCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tone: LiquidGlassTone = LiquidGlassTone.ELEVATED,
    ambientLeftColor: Color? = HabitsColors.DiffractCyan,
    secureWindow: Boolean = false,
    padding: PaddingValues = PaddingValues(20.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    HabitsModalBlurAnchor()

    val view = LocalView.current
    DisposableEffect(view, secureWindow) {
        val win = (view.parent as? DialogWindowProvider)?.window
        if (win != null) {
            win.setDimAmount(0.52f)
            if (secureWindow) {
                win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { win.setHideOverlayWindows(true) }
                }
            }
        }
        onDispose {
            if (secureWindow) {
                win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val reducedMotion = LocalReducedMotion.current
    val enterScale = remember { Animatable(if (reducedMotion) 1f else 0.94f) }
    val enterAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            enterScale.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            enterAlpha.animateTo(1f, tween(160))
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val fallbackOpaqueAlpha = 0.92f
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = enterScale.value
                scaleY = enterScale.value
                alpha = enterAlpha.value
            }
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = shape,
                tone = tone,
                cornerRadiusDp = cornerRadius,
                interactiveBoost = true,
                ambientLeftColor = ambientLeftColor,
                tintAlphaOverride = fallbackOpaqueAlpha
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
    size: Dp = 36.dp
) {
    LiquidGlassIconButton(
        icon = Icons.Rounded.Close,
        contentDescription = "Close",
        onClick = onClick,
        size = size,
        iconSize = 18.dp,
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
    val resolvedTint = iconTint ?: when (tone) {
        LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
        LiquidGlassTone.PRIMARY -> HabitsColors.Primary
        LiquidGlassTone.DANGER -> HabitsColors.OnErrorContainer
        else -> HabitsColors.OnSurface
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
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
    minHeight: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit
) {
    val fgColor by animateColorAsState(
        targetValue = when (tone) {
            LiquidGlassTone.PROMINENT -> HabitsColors.InverseOnSurface
            LiquidGlassTone.PRIMARY -> HabitsColors.Primary
            LiquidGlassTone.DANGER -> HabitsColors.OnErrorContainer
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
            selected && dangerWhenSelected -> HabitsColors.OnErrorContainer
            selected -> HabitsColors.InverseOnSurface
            else -> HabitsColors.OnSurfaceVariant
        },
        animationSpec = tween(140),
        label = "chipFg"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 38.dp)
            .clip(shape)
            .background(bgColor)
            .then(
                if (selected && dangerWhenSelected) {
                    Modifier.border(0.7.dp, HabitsColors.Error.copy(alpha = 0.55f), shape)
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() }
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
