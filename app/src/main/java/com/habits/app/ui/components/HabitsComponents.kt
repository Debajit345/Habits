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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.habits.app.ui.theme.HabitsColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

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

private val WordmarkRainbowColors = listOf(
    Color(0xFFFF3366),
    Color(0xFFFFB84D),
    Color(0xFF4ADE80),
    Color(0xFF22D3EE),
    Color(0xFFA78BFA),
    Color(0xFFFF3366)
)

@Composable
fun HabitsWordmark(modifier: Modifier = Modifier) {
    val reducedMotion = LocalReducedMotion.current
    val shift = if (reducedMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "rgbFlow").animateFloat(
            initialValue = 0f,
            targetValue = 180f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "rgbOffset"
        )
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "H",
            style = MaterialTheme.typography.headlineLarge,
            color = HabitsColors.OnSurface
        )
        Text(
            text = "a",
            style = MaterialTheme.typography.headlineLarge,
            color = HabitsColors.OnSurface,
            modifier = Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val s = shift.value
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = WordmarkRainbowColors,
                            start = Offset(s, s),
                            end = Offset(s + 180f, s + 180f),
                            tileMode = TileMode.Repeated
                        ),
                        blendMode = BlendMode.SrcIn
                    )
                }
        )
        Text(
            text = "bits",
            style = MaterialTheme.typography.headlineLarge,
            color = HabitsColors.OnSurface
        )
    }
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
    val haptics = rememberHabitsHaptics()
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
                        .minimumInteractiveComponentSize()
                        .appleTactilePress(
                            onClick = onOpenPermissions,
                            pressScale = 0.96f,
                            role = Role.Button,
                            onClickLabel = "Open permissions and about"
                        )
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
                            .minimumInteractiveComponentSize()
                            .liquidGlassInteractive(
                                onClick = {
                                    haptics.toggle(!shieldActive)
                                    onToggleShield()
                                },
                                shape = CircleShape,
                                tone = if (shieldActive) LiquidGlassTone.REGULAR else LiquidGlassTone.DANGER,
                                pressScale = 0.96f,
                                role = Role.Switch,
                                onClickLabel = if (shieldActive) "Pause Habits shield" else "Enable Habits shield"
                            )
                            .semantics {
                                stateDescription = if (shieldActive) "Shield active" else "Shield paused"
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            style = MaterialTheme.typography.labelSmall,
                            color = if (shieldActive) Color.White else HabitsColors.OnErrorContainer
                        )
                    }

                    LiquidGlassIconButton(
                        icon = rightActionIcon,
                        contentDescription = rightActionDescription,
                        onClick = {
                            haptics.segmentTick()
                            onRightAction()
                        },
                        size = 40.dp,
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
    refractBackdropTrack: Boolean
): Modifier {
    val activeFill = if (refractBackdropTrack) {
        HabitsColors.GlassLensBottom.copy(alpha = lerp(0.78f, 0.92f, pressProgress))
    } else {
        HabitsColors.SegmentedLensBottom.copy(alpha = lerp(0.86f, 0.95f, pressProgress))
    }
    val topSpecAlpha = lerp(0.24f, 0.44f, pressProgress)
    return this
        .clip(CircleShape)
        .background(
            Brush.verticalGradient(
                listOf(
                    HabitsColors.GlassLensTop.copy(alpha = activeFill.alpha),
                    activeFill
                )
            )
        )
        .border(
            width = 0.6.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = topSpecAlpha),
                    Color.White.copy(alpha = 0.04f)
                )
            ),
            shape = CircleShape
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
        barMinHeight = 48.dp,
        trackTone = LiquidGlassTone.SURFACE,
        refractBackdropTrack = false,
        itemLabels = tabs,
        modifier = modifier
    ) { idx, activeFraction ->
        val proximity = (1f - abs(activeFraction - idx)).coerceIn(0f, 1f)
        val textColor = lerp(HabitsColors.OnSurfaceVariant, Color.White, proximity)
        Text(
            text = tabs[idx],
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiquidGlassSwitcherTrack(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    barMinHeight: androidx.compose.ui.unit.Dp,
    trackTone: LiquidGlassTone,
    refractBackdropTrack: Boolean,
    itemLabels: List<String>,
    externalFraction: Float? = null,
    modifier: Modifier = Modifier,
    itemContent: @Composable androidx.compose.foundation.layout.RowScope.(index: Int, activeFraction: Float) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberHabitsHaptics()
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedIdx by rememberUpdatedState(selectedIndex)
    val scope = rememberCoroutineScope()
    val lensPos = remember { Animatable(selectedIndex.toFloat()) }
    var isHolding by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, reducedMotion) {
        if (!isDragging && externalFraction == null) {
            if (reducedMotion) {
                lensPos.snapTo(selectedIndex.toFloat())
            } else {
                lensPos.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        } else if (externalFraction == null && !isDragging) {
            lensPos.snapTo(selectedIndex.toFloat())
        }
    }

    LaunchedEffect(externalFraction) {
        if (externalFraction != null && !isDragging && !isHolding) {
            lensPos.snapTo(externalFraction)
        }
    }

    val rawFraction = when {
        isDragging -> dragRatio
        externalFraction != null -> externalFraction
        else -> lensPos.value
    }
    val activeFraction = rawFraction.coerceIn(0f, (itemCount - 1).coerceAtLeast(0).toFloat())
    val travelDist = abs(selectedIndex.toFloat() - activeFraction)
    val pressProgress by animateFloatAsState(
        targetValue = if (isHolding || isDragging || travelDist > 0.04f) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "lensPressProgress"
    )

    val touchSlop = LocalViewConfiguration.current.touchSlop

    val innerMinH = (barMinHeight - 8.dp).coerceAtLeast(36.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = barMinHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (refractBackdropTrack) {
                        Modifier.liquidGlassSurface(
                            shape = CircleShape,
                            tone = trackTone,
                            refractionHeightDp = 14.dp,
                            refractionAmountDp = 18.dp,
                            interiorBlurDp = 12.dp,
                            tintColorOverride = HabitsColors.GlassTrackDark,
                            tintAlphaOverride = 0.66f,
                            chromaticStrength = 0.90f,
                            highlightAlpha = 0.34f
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    }
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .pointerInput(itemCount, touchSlop) {
                    val totalPx = size.width.toFloat().coerceAtLeast(1f)
                    val slotPx = (totalPx / itemCount.coerceAtLeast(1)).coerceAtLeast(1f)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchedIdx = ((down.position.x / totalPx) * itemCount)
                            .toInt()
                            .coerceIn(0, itemCount - 1)
                        val startFraction = currentSelectedIdx.toFloat()
                        val startedOnSelected = touchedIdx == currentSelectedIdx
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var lastHapticIdx = currentSelectedIdx
                        isHolding = true
                        isDragging = false
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull() ?: break
                                velocityTracker.addPosition(ch.uptimeMillis, ch.position)
                                if (!ch.pressed) {
                                    if (isDragging) {
                                        val vxSlots = velocityTracker.calculateVelocity().x / slotPx
                                        val projectedIdx = (dragRatio + vxSlots * 0.14f)
                                            .roundToInt()
                                            .coerceIn(0, itemCount - 1)
                                        val snapPos = dragRatio
                                        isDragging = false
                                        isHolding = false
                                        scope.launch {
                                            lensPos.snapTo(snapPos)
                                            lensPos.animateTo(
                                                targetValue = projectedIdx.toFloat(),
                                                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                                                initialVelocity = vxSlots
                                            )
                                        }
                                        if (projectedIdx != currentSelectedIdx) {
                                            haptics.segmentTick()
                                            currentOnSelect(projectedIdx)
                                        }
                                    } else {
                                        isHolding = false
                                        if (touchedIdx != currentSelectedIdx) {
                                            haptics.segmentTick()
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
                                        if (hoverIdx != lastHapticIdx) {
                                            lastHapticIdx = hoverIdx
                                            haptics.segmentTick()
                                        }
                                    }
                                    ch.consume()
                                }
                            }
                        } finally {
                            isHolding = false
                            isDragging = false
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else 300
                        val slotW = (maxW.toFloat() / itemCount.coerceAtLeast(1)).roundToInt().coerceAtLeast(1)
                        val placeable = measurable.measure(constraints.copy(minWidth = slotW, maxWidth = slotW))
                        layout(maxW, placeable.height) {
                            placeable.placeWithLayer(0, 0) {
                                val exactSlotW = maxW.toFloat() / itemCount.coerceAtLeast(1)
                                translationX = exactSlotW * activeFraction
                                scaleX = 1f + (pressProgress * 0.03f)
                                scaleY = 1f + (pressProgress * 0.04f)
                            }
                        }
                    }
                    .liquidGlassLensSurface(
                        pressProgress = pressProgress,
                        refractBackdropTrack = refractBackdropTrack
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerMinH)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (idx in 0 until itemCount) {
                    val isSel = idx == selectedIndex
                    val tabLabel = itemLabels.getOrNull(idx)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = innerMinH)
                            .selectable(
                                selected = isSel,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSel) {
                                        haptics.segmentTick()
                                        currentOnSelect(idx)
                                    }
                                }
                            )
                            .semantics {
                                if (tabLabel != null) {
                                    stateDescription = if (isSel) "$tabLabel, selected" else tabLabel
                                }
                            },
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
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val haptics = rememberHabitsHaptics()
    val density = LocalDensity.current
    var pressed by remember { mutableStateOf(false) }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) {
            if (pressed) 18.dp else 22.dp
        } else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "switchThumb"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 26.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "switchWidth"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) HabitsColors.Primary else HabitsColors.SwitchOffTrack,
        animationSpec = tween(durationMillis = 180),
        label = "switchTrack"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(50.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked) HabitsColors.OnPrimary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.16f),
                shape = CircleShape
            )
            .pointerInput(checked) {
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
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { next ->
                    haptics.toggle(next)
                    onCheckedChange(next)
                }
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbOffsetPx = with(density) { thumbOffset.toPx() }
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = thumbOffsetPx }
                .width(thumbWidth)
                .height(22.dp)
                .shadow(elevation = 4.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White)
                .border(0.6.dp, HabitsColors.OnPrimary.copy(alpha = 0.28f), CircleShape)
        )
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
    pagerPositionFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    val selectedIdx = HabitsNavTab.entries.indexOf(selectedTab).coerceAtLeast(0)
    LiquidGlassSwitcherTrack(
        itemCount = HabitsNavTab.entries.size,
        selectedIndex = selectedIdx,
        onSelect = { idx -> onSelect(HabitsNavTab.entries[idx]) },
        barMinHeight = 56.dp,
        trackTone = LiquidGlassTone.REGULAR,
        refractBackdropTrack = true,
        itemLabels = HabitsNavTab.entries.map { it.label },
        externalFraction = pagerPositionFraction,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) { idx, activeFraction ->
        val tab = HabitsNavTab.entries[idx]
        val proximity = (1f - abs(activeFraction - idx)).coerceIn(0f, 1f)
        val labelColor = lerp(Color(0xFFBDC4D1), Color.White, proximity)
        val iconColor = lerp(Color(0xFFBDC4D1), HabitsColors.Primary, proximity)
        val itemScale = 0.97f + 0.05f * proximity
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = itemScale
                    scaleY = itemScale
                }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (proximity > 0.5f) tab.iconFilled else tab.iconOutline,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
