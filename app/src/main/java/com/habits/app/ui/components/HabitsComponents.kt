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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habits.app.ui.theme.HabitsColors

fun glassBorderBrush(highlighted: Boolean = false): Brush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = if (highlighted) 0.30f else 0.14f),
        HabitsColors.ContourMuted.copy(alpha = if (highlighted) 0.68f else 0.45f)
    )
)

@Composable
fun DiffractionBackdrop(
    boosted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val alphaScale = if (boosted) 1.3f else 0.85f
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(HabitsColors.Surface)
            .clipToBounds()
    ) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.DiffractCyan.copy(alpha = 0.09f * alphaScale), Color.Transparent),
                center = Offset(w * 0.18f, h * 0.04f),
                radius = w * 0.95f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(HabitsColors.Primary.copy(alpha = 0.07f * alphaScale), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.06f),
                radius = w * 0.90f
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
    grantedPermCount: Int,
    shieldOn: Boolean,
    rightActionIcon: ImageVector,
    rightActionDescription: String,
    onOpenPermissions: () -> Unit,
    onToggleShield: () -> Unit,
    onRightAction: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(HabitsColors.Surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenPermissions
                )
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HabitsWordmark()
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(HabitsColors.SurfaceContainer)
                    .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$grantedPermCount/3",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = HabitsColors.Primary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val shieldBg by animateColorAsState(
                targetValue = if (shieldOn) HabitsColors.SurfaceContainer else HabitsColors.ErrorContainer,
                label = "shieldBg"
            )
            val shieldBorder by animateColorAsState(
                targetValue = if (shieldOn) HabitsColors.ContourMuted else HabitsColors.Error,
                label = "shieldBorder"
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(shieldBg)
                    .border(1.dp, shieldBorder, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleShield
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (shieldOn) HabitsColors.Primary else HabitsColors.Error)
                )
                Text(
                    text = if (shieldOn) "Shield On" else "Shield Off",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = if (shieldOn) HabitsColors.OnSurface else HabitsColors.OnErrorContainer
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(HabitsColors.SurfaceContainer)
                    .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRightAction
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = rightActionIcon,
                    contentDescription = rightActionDescription,
                    tint = HabitsColors.OnSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        }
        }
        // Symmetrical fade-out skirt mirroring the bottom dock scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            HabitsColors.Surface,
                            HabitsColors.Surface.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
        )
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
                .clip(RoundedCornerShape(16.dp))
                .background(HabitsColors.ErrorContainer)
                .border(1.dp, HabitsColors.Error, RoundedCornerShape(16.dp))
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
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = HabitsColors.OnErrorContainer
            )
        }
    }
}

private fun Modifier.liquidGlassLensSurface(interactiveBoost: Boolean): Modifier =
    this
        .clip(CircleShape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (interactiveBoost) 0.30f else 0.22f),
                    Color(0xFF94A3B8).copy(alpha = 0.09f),
                    Color.White.copy(alpha = if (interactiveBoost) 0.20f else 0.14f)
                )
            )
        )
        .border(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (interactiveBoost) 0.78f else 0.56f),
                    Color.White.copy(alpha = 0.12f),
                    HabitsColors.DiffractCyan.copy(alpha = if (interactiveBoost) 0.45f else 0.26f)
                )
            ),
            CircleShape
        )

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
        trackBackground = Color(0xFF10131C).copy(alpha = 0.92f),
        trackBorder = glassBorderBrush(highlighted = false),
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
    trackBackground: Color,
    trackBorder: Brush,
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

    // Uniform dp bloom around all 4 sides keeps the pill circular caps strictly concentric
    // with the outer bar ends across both 2-tab and 3-tab controls.
    val targetBloomDp = when {
        isHolding || isDragging -> 6.dp
        travelDist > 0.04f -> 5.dp
        else -> 0.dp
    }
    val bloomDp by animateDpAsState(
        targetValue = targetBloomDp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "glassBloom"
    )

    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    // Note: intentionally NO .clip(CircleShape) on outer track so the Liquid Glass lens blooms beyond the bar!
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(trackBackground, CircleShape)
            .border(1.dp, trackBorder, CircleShape)
            .padding(4.dp)
    ) {
        val totalPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val slotPx = (totalPx / itemCount.coerceAtLeast(1)).coerceAtLeast(1f)
        val bloomPx = with(density) { bloomDp.toPx().roundToInt().coerceAtLeast(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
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
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull() ?: break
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
                        }
                    }
                }
        ) {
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
                    .liquidGlassLensSurface(interactiveBoost = isHolding || isDragging || travelDist > 0.04f)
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
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "switchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) HabitsColors.InverseSurface else HabitsColors.SurfaceContainerHigh,
        label = "switchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) HabitsColors.Contour else HabitsColors.ContourMuted,
        label = "switchBorder"
    )
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) HabitsColors.InverseOnSurface else HabitsColors.OnSurfaceVariant)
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
        barHeight = 58.dp,
        trackBackground = Color(0xFF0E1118).copy(alpha = 0.92f),
        trackBorder = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f))),
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .shadow(16.dp, CircleShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
    ) { idx, activeFraction ->
        val tab = HabitsNavTab.entries[idx]
        val proximity = (1f - abs(activeFraction - idx)).coerceIn(0f, 1f)
        val tint by animateColorAsState(
            targetValue = if (proximity > 0.5f) Color.White else HabitsColors.OnSurfaceVariant,
            animationSpec = tween(140),
            label = "dockTint"
        )
        val itemScale by animateFloatAsState(
            targetValue = 0.96f + 0.08f * proximity,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
            label = "dockItemScale"
        )
        Row(
            modifier = Modifier.graphicsLayer {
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
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
