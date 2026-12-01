package com.habits.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habits.app.ui.theme.HabitsColors

fun glassBorderBrush(highlighted: Boolean = false): Brush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = if (highlighted) 0.42f else 0.24f),
        Color.White.copy(alpha = 0.08f),
        HabitsColors.ContourMuted
    )
)

@Composable
fun DiffractionBackdrop(
    boosted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val alphaScale = if (boosted) 1.25f else 0.90f
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        HabitsColors.SurfaceCanvasTop,
                        HabitsColors.Surface,
                        HabitsColors.SurfaceCanvasBottom
                    )
                )
            )
            .clipToBounds()
    ) {
        val w = size.width
        val h = size.height
        // Apple Music-inspired hero ambient wash at top, letting content & glass tabs breathe
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.DiffractSky.copy(alpha = 0.14f * alphaScale), Color.Transparent),
                center = Offset(w * 0.18f, h * 0.06f),
                radius = w * 0.92f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.Primary.copy(alpha = 0.12f * alphaScale), Color.Transparent),
                center = Offset(w * 0.84f, h * 0.12f),
                radius = w * 0.86f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.DiffractSky.copy(alpha = 0.085f * alphaScale), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.90f),
                radius = w * 0.85f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.Primary.copy(alpha = 0.075f * alphaScale), Color.Transparent),
                center = Offset(w * 0.78f, h * 0.92f),
                radius = w * 0.85f
            )
        )
    }
}

@Composable
fun CardDiffractionGlow(
    boosted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val phase by rememberInfiniteTransition(label = "glassFlow").animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "glassPhase"
    )
    val baseAlpha = if (boosted) 0.24f else 0.15f
    Canvas(modifier = modifier.clipToBounds()) {
        val dx = sin(phase) * (size.width * 0.05f)
        val dy = cos(phase) * (size.height * 0.05f)
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.DiffractCyan.copy(alpha = baseAlpha), Color.Transparent),
                center = Offset(size.width * 0.18f + dx, size.height * 0.22f + dy),
                radius = size.width * 0.72f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.DiffractMagenta.copy(alpha = baseAlpha * 0.75f), Color.Transparent),
                center = Offset(size.width * 0.85f - dx, size.height * 0.30f + dy),
                radius = size.width * 0.62f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.Primary.copy(alpha = baseAlpha * 0.90f), Color.Transparent),
                center = Offset(size.width * 0.48f + dy, size.height * 0.92f - dx * 0.5f),
                radius = size.width * 0.68f
            )
        )
    }
}

@Composable
fun HabitsWordmark(modifier: Modifier = Modifier) {
    val period = 180f
    val shift by rememberInfiniteTransition(label = "rgbFlow").animateFloat(
        initialValue = 0f,
        targetValue = period,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "rgbOffset"
    )
    // Shift vector (shift, shift) matches gradient vector (period, period) for a seamless TileMode.Repeated loop
    val rgbBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFF3366),
            Color(0xFFFFB84D),
            Color(0xFF4ADE80),
            Color(0xFF22D3EE),
            Color(0xFFA78BFA),
            Color(0xFFFF3366)
        ),
        start = Offset(shift, shift),
        end = Offset(shift + period, shift + period),
        tileMode = TileMode.Repeated
    )
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = HabitsColors.OnSurface)) { append("H") }
            withStyle(SpanStyle(brush = rgbBrush)) { append("a") }
            withStyle(SpanStyle(color = HabitsColors.OnSurface)) { append("bits") }
        },
        style = MaterialTheme.typography.headlineLarge,
        modifier = modifier
    )
}

@Composable
fun HabitsHeader(
    allPermissionsGranted: Boolean,
    shieldOn: Boolean,
    rightActionIcon: ImageVector,
    rightActionDescription: String,
    onOpenPermissions: () -> Unit,
    onToggleShield: () -> Unit,
    onRightAction: () -> Unit
) {
    val shieldActive = shieldOn && allPermissionsGranted
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            HabitsColors.SurfaceCanvasTop.copy(alpha = 0.72f),
                            HabitsColors.SurfaceCanvasTop.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .appleTactilePress(onClick = onOpenPermissions, pressScale = 0.96f)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    HabitsWordmark()
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .liquidGlassInteractive(
                                onClick = onToggleShield,
                                shape = CircleShape,
                                tone = if (shieldActive) LiquidGlassTone.REGULAR else LiquidGlassTone.DANGER,
                                pressScale = 1.05f
                            )
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (shieldActive) HabitsColors.Primary else HabitsColors.Error)
                        )
                        Text(
                            text = if (shieldActive) "Shield On" else "Shield Off",
                            style = MaterialTheme.typography.labelSmall.copy(
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.68f),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 6f
                                )
                            ),
                            color = if (shieldActive) Color.White else HabitsColors.OnErrorContainer,
                            modifier = Modifier.chromaticForegroundText(shiftDp = 1.05.dp)
                        )
                    }

                    LiquidGlassIconButton(
                        icon = rightActionIcon,
                        contentDescription = rightActionDescription,
                        onClick = onRightAction,
                        size = 38.dp,
                        iconSize = 18.dp,
                        tone = LiquidGlassTone.REGULAR
                    )
                }
            }
        }
    }
}

@Composable
fun ShieldOffBanner(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + expandVertically(),
        exit = fadeOut(tween(180)) + shrinkVertically()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tone = LiquidGlassTone.DANGER,
                    cornerRadiusDp = 18.dp,
                    interactiveBoost = true,
                    refractionHeightDp = 12.dp,
                    refractionAmountDp = 18.dp,
                    interiorBlurDp = 12.dp,
                    tintAlphaOverride = 0.48f,
                    chromaticStrength = 0.90f,
                    highlightAlpha = 0.35f
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GppBad,
                contentDescription = null,
                tint = HabitsColors.OnErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Shield Off — All app limits & focus features paused",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnErrorContainer
            )
        }
    }
}

@Composable
private fun Modifier.liquidGlassLensSurface(
    pressProgress: Float,
    refractBackdropTrack: Boolean,
    tabsBackdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer?,
    tabsOriginInBackdrop: () -> Offset,
    touchOffset: Offset? = null
): Modifier {
    val active = pressProgress > 0.02f
    if (!refractBackdropTrack) {
        return this
            .clip(CircleShape)
            .background(Color.White.copy(alpha = lerp(0.14f, 0.22f, pressProgress)))
    }
    return this.liquidGlassSurface(
        shape = CircleShape,
        tone = LiquidGlassTone.REGULAR,
        touchOffset = touchOffset,
        interactiveBoost = active,
        refractionHeightDp = lerp(9f, 13.5f, pressProgress).dp,
        refractionAmountDp = lerp(13f, 20f, pressProgress).dp,
        interiorBlurDp = lerp(11f, 2.5f, pressProgress).dp,
        tintColorOverride = Color(0xFF28303F),
        tintAlphaOverride = lerp(0.46f, 0.22f, pressProgress),
        chromaticStrength = lerp(0.90f, 1.45f, pressProgress),
        highlightAlpha = lerp(0.32f, 0.72f, pressProgress),
        extraBackdropLayer = if (active) tabsBackdropLayer else null,
        extraBackdropOriginInBackdrop = tabsOriginInBackdrop
    )
}

@Composable
fun LiquidSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSwitcherTrack(
        itemCount = tabs.size,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        barHeight = 44.dp,
        trackTone = LiquidGlassTone.SURFACE,
        refractBackdropTrack = false,
        modifier = modifier
    ) { idx, activeFraction ->
        val proximity = (1f - abs(activeFraction - idx)).coerceIn(0f, 1f)
        val textColor by animateColorAsState(
            targetValue = if (proximity > 0.5f) Color.White else HabitsColors.OnSurfaceVariant,
            animationSpec = tween(140),
            label = "tabText"
        )
        Text(
            text = tabs[idx],
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun LiquidGlassSwitcherTrack(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    barHeight: androidx.compose.ui.unit.Dp,
    trackTone: LiquidGlassTone,
    refractBackdropTrack: Boolean,
    modifier: Modifier = Modifier,
    itemContent: @Composable androidx.compose.foundation.layout.RowScope.(index: Int, activeFraction: Float) -> Unit
) {
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedIdx by rememberUpdatedState(selectedIndex)
    val scope = rememberCoroutineScope()
    val lensPos = remember { Animatable(selectedIndex.toFloat()) }
    var isHolding by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var pointerTouch by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            lensPos.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val activeFraction = (if (isDragging) dragRatio else lensPos.value)
        .coerceIn(0f, (itemCount - 1).coerceAtLeast(0).toFloat())
    val travelDist = abs(selectedIndex.toFloat() - activeFraction)
    val pressProgress by animateFloatAsState(
        targetValue = if (isHolding || isDragging || travelDist > 0.04f) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "lensPressProgress"
    )

    val targetBloomDp = 6.dp * pressProgress
    val bloomDp by animateDpAsState(
        targetValue = targetBloomDp,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMedium),
        label = "glassBloom"
    )

    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val backdropState = LocalLiquidGlassBackdrop.current
    val tabsBackdropLayer = rememberGraphicsLayer()
    var tabsOriginInBackdrop by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (refractBackdropTrack) {
                        Modifier.liquidGlassSurface(
                            shape = CircleShape,
                            tone = trackTone,
                            refractionHeightDp = 18.dp,
                            refractionAmountDp = 22.dp,
                            interiorBlurDp = 14.dp,
                            tintColorOverride = Color(0xFF0E1117),
                            tintAlphaOverride = 0.58f,
                            chromaticStrength = 0.92f,
                            highlightAlpha = 0.34f
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    }
                )
        )

        val totalPx = with(density) { (maxWidth - 8.dp).coerceAtLeast(1.dp).toPx() }
        val slotPx = (totalPx / itemCount.coerceAtLeast(1)).coerceAtLeast(1f)
        val bloomPx = with(density) { bloomDp.toPx().roundToInt().coerceAtLeast(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .pointerInput(itemCount, totalPx, touchSlop) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchedIdx = ((down.position.x / totalPx) * itemCount)
                            .toInt()
                            .coerceIn(0, itemCount - 1)
                        val startFraction = currentSelectedIdx.toFloat()
                        val startedOnSelected = touchedIdx == currentSelectedIdx
                        isHolding = true
                        isDragging = false
                        pointerTouch = down.position
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull() ?: break
                                pointerTouch = ch.position
                                if (!ch.pressed) {
                                    if (isDragging) {
                                        val finalIdx = dragRatio.roundToInt().coerceIn(0, itemCount - 1)
                                        val snapPos = dragRatio
                                        isDragging = false
                                        isHolding = false
                                        scope.launch {
                                            lensPos.snapTo(snapPos)
                                            lensPos.animateTo(
                                                finalIdx.toFloat(),
                                                spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                        if (finalIdx != currentSelectedIdx) {
                                            currentOnSelect(finalIdx)
                                        }
                                    } else {
                                        isHolding = false
                                        if (touchedIdx != currentSelectedIdx) {
                                            currentOnSelect(touchedIdx)
                                        }
                                    }
                                    ch.consume()
                                    break
                                } else {
                                    val dx = ch.position.x - down.position.x
                                    if (!isDragging && abs(dx) > touchSlop) {
                                        isDragging = true
                                    }
                                    if (isDragging) {
                                        val nextRatio = if (startedOnSelected) {
                                            val effectiveDx = dx - sign(dx) * touchSlop
                                            startFraction + effectiveDx / slotPx
                                        } else {
                                            (ch.position.x / totalPx) * itemCount - 0.5f
                                        }
                                        dragRatio = nextRatio.coerceIn(0f, (itemCount - 1).toFloat())
                                        val hoverIdx = dragRatio.roundToInt().coerceIn(0, itemCount - 1)
                                        if (hoverIdx != currentSelectedIdx) {
                                            currentOnSelect(hoverIdx)
                                        }
                                    }
                                    ch.consume()
                                }
                            }
                        } finally {
                            isHolding = false
                            isDragging = false
                            pointerTouch = null
                        }
                    }
                }
        ) {
            // Hidden magnified accent layer recorded exclusively for optical droplet refraction while pressing/sliding
            if (refractBackdropTrack) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            val rootOrg = backdropState?.rootOriginProvider?.invoke() ?: Offset.Zero
                            tabsOriginInBackdrop = coords.positionInWindow() - rootOrg
                        }
                        .drawWithContent {
                            tabsBackdropLayer.colorFilter = ColorFilter.tint(HabitsColors.Primary)
                            tabsBackdropLayer.record(
                                density = this,
                                layoutDirection = layoutDirection,
                                size = IntSize(
                                    size.width.roundToInt().coerceAtLeast(1),
                                    size.height.roundToInt().coerceAtLeast(1)
                                )
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        .graphicsLayer {
                            val zoom = lerp(1f, 1.16f, pressProgress)
                            scaleX = zoom
                            scaleY = zoom
                        }
                ) {
                    for (idx in 0 until itemCount) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            itemContent(idx, activeFraction)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val slotW = constraints.maxWidth.toFloat() / itemCount.coerceAtLeast(1)
                        val leftPx = (slotW * activeFraction).roundToInt()
                        val rightPx = (slotW * (activeFraction + 1f)).roundToInt()
                        val lensW = (rightPx - leftPx + bloomPx * 2).coerceAtLeast(1)
                        val lensH = (constraints.maxHeight + bloomPx * 2).coerceAtLeast(1)
                        val placeable = measurable.measure(Constraints.fixed(lensW, lensH))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.placeRelative(leftPx - bloomPx, -bloomPx)
                        }
                    }
                    .graphicsLayer {
                        scaleX = 1f + (pressProgress * 0.04f)
                    }
                    .liquidGlassLensSurface(
                        pressProgress = pressProgress,
                        refractBackdropTrack = refractBackdropTrack,
                        tabsBackdropLayer = if (refractBackdropTrack) tabsBackdropLayer else null,
                        tabsOriginInBackdrop = { tabsOriginInBackdrop },
                        touchOffset = pointerTouch?.let { pt ->
                            val leftPx = ((totalPx / itemCount.coerceAtLeast(1)) * activeFraction)
                            Offset(pt.x - leftPx + bloomPx, pt.y + bloomPx)
                        }
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                for (idx in 0 until itemCount) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemContent(idx, activeFraction)
                    }
                }
            }
        }
    }
}

@Composable
fun HabitsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "switchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) HabitsColors.Primary else Color(0xFF353844),
        animationSpec = tween(durationMillis = 180),
        label = "switchTrack"
    )
    Box(
        modifier = modifier
            .width(50.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.6.dp, Color.White.copy(alpha = if (checked) 0.20f else 0.10f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(elevation = 4.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun Modifier.liquidStretchPress(): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scaleX by animateFloatAsState(
        targetValue = if (pressed) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "stretchX"
    )
    val scaleY by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "stretchY"
    )
    return this.graphicsLayer {
        this.scaleX = scaleX
        this.scaleY = scaleY
    }
}

enum class HabitsNavTab(
    val route: String,
    val label: String,
    val iconOutline: ImageVector,
    val iconFilled: ImageVector
) {
    USAGE("usage", "Usage", Icons.Outlined.DonutLarge, Icons.Rounded.DonutLarge),
    LIMITS("limits", "Limits", Icons.Outlined.Shield, Icons.Rounded.Shield),
    CALENDAR("calendar", "Calendar", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth)
}

@Composable
fun HabitsBottomDock(
    selectedTab: HabitsNavTab,
    onSelect: (HabitsNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIdx = HabitsNavTab.entries.indexOf(selectedTab).coerceAtLeast(0)
    LiquidGlassSwitcherTrack(
        itemCount = HabitsNavTab.entries.size,
        selectedIndex = selectedIdx,
        onSelect = { idx -> onSelect(HabitsNavTab.entries[idx]) },
        barHeight = 56.dp,
        trackTone = LiquidGlassTone.REGULAR,
        refractBackdropTrack = true,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) { idx, activeFraction ->
        val tab = HabitsNavTab.entries[idx]
        val proximity = (1f - abs(activeFraction - idx)).coerceIn(0f, 1f)
        val tint by animateColorAsState(
            targetValue = if (proximity > 0.5f) Color.White else Color(0xFFBDC4D1),
            animationSpec = tween(140),
            label = "dockTint"
        )
        val itemScale by animateFloatAsState(
            targetValue = 0.96f + 0.08f * proximity,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
            label = "dockItemScale"
        )
        Row(
            modifier = Modifier
                .chromaticForegroundText(shiftDp = 1.15.dp)
                .graphicsLayer {
                    scaleX = itemScale
                    scaleY = itemScale
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (proximity > 0.5f) tab.iconFilled else tab.iconOutline,
                contentDescription = tab.label,
                tint = if (proximity > 0.5f) HabitsColors.Primary else tint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.70f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 6f
                    )
                ),
                color = if (proximity > 0.5f) Color.White else tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
