package com.habits.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.domain.usage.DayBarData
import com.habits.app.domain.usage.HourlySlotData
import com.habits.app.domain.usage.SlotAppBreakdown
import com.habits.app.domain.usage.TrackedAppItem
import com.habits.app.ui.components.AppDetailModal
import com.habits.app.ui.components.AppleHairlineDivider
import com.habits.app.ui.components.AppleInsetGroupedSection
import com.habits.app.ui.components.DailyGoalModal
import com.habits.app.ui.components.LiquidGlassPillButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.LiquidSegmentedTabs
import com.habits.app.ui.components.appleTactilePress
import com.habits.app.ui.components.liquidGlassInteractive
import com.habits.app.ui.components.liquidGlassSurface
import com.habits.app.ui.components.formatHrsMins
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun UsageDashboardScreen(
    uiState: HabitsUiState,
    onUpdateDailyGoal: (Int) -> Unit,
    onDismissInsight: () -> Unit,
    onNavigateToLimits: () -> Unit,
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    var chartTab by remember { mutableIntStateOf(0) }
    var showGoalModal by remember { mutableStateOf(false) }
    var selectedAppDetail by remember { mutableStateOf<TrackedAppItem?>(null) }

    val dashboard = uiState.dashboard
    val todayTotal = dashboard?.todayTotalMinutes ?: 0
    val goalMinutes = uiState.dailyGoalMinutes.coerceAtLeast(1)
    val totalSaved = dashboard?.totalPrevented ?: uiState.rules.sumOf { it.preventedCount }
    val todayDateText = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("MMM dd", Locale.US)).uppercase(Locale.US)
    }

    val windDownSchedule = remember(uiState.schedules) {
        uiState.schedules.firstOrNull { it.name.contains("Night", ignoreCase = true) || it.name.contains("Wind", ignoreCase = true) }
            ?: uiState.schedules.lastOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = topContentPadding + 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Open Apple-style Hero Screen Time Stage (borderless typography over ambient sky/mint glow)
        HeroScreenTimeCard(
            dateLabel = "TODAY · $todayDateText",
            todayMinutes = todayTotal,
            goalMinutes = goalMinutes,
            deltaPercent = dashboard?.deltaVsAvgPercent,
            savedCount = totalSaved,
            pickups = dashboard?.todayPickups ?: 0,
            diffractionBoost = uiState.diffractionBoost,
            onClick = { showGoalModal = true }
        )

        // 2. Analytics Inset Grouped Panel (Hourly | 7 Days | Attempts)
        AppleInsetGroupedSection(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiquidSegmentedTabs(
                    tabs = listOf("Hourly", "7 Days", "Attempts"),
                    selectedIndex = chartTab,
                    onSelect = { chartTab = it }
                )

                AnimatedContent(
                    targetState = chartTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "chartPanel"
                ) { idx ->
                    when (idx) {
                        0 -> HourlyChartPanel(
                            slots = dashboard?.hourlySlots.orEmpty(),
                            peakText = dashboard?.peakSlotText ?: "Peak · --"
                        )
                        1 -> WeeklyChartPanel(
                            days = dashboard?.weeklyDays.orEmpty(),
                            avgMinutes = dashboard?.weeklyAvgMinutes ?: 0
                        )
                        else -> AttemptsTrendPanel(
                            weeklyDays = dashboard?.weeklyDays.orEmpty(),
                            totalSaved = totalSaved
                        )
                    }
                }
            }
        }

        // 3. Dismissible Evening Wind-Down Insight Strip
        AnimatedVisibility(
            visible = !uiState.insightDismissedToday,
            exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
        ) {
            val startMin = windDownSchedule?.startMinuteOfDay ?: 22 * 60
            val windTime = "%02d:%02d".format(startMin / 60, startMin % 60)
            val lockedAppsCount = uiState.rules.count { it.isEnabled && it.method != EnforcementMethod.TURN_OFF }.coerceAtLeast(1)

            AppleInsetGroupedSection(
                cornerRadius = 18.dp,
                tintColor = HabitsColors.Primary.copy(alpha = 0.08f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(HabitsColors.Primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = HabitsColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = windDownSchedule?.name ?: "Evening Wind-Down",
                            style = MaterialTheme.typography.titleMedium,
                            color = HabitsColors.OnSurface
                        )
                        Text(
                            text = "Starts at $windTime · $lockedAppsCount apps auto-lock",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                    LiquidGlassPillButton(
                        onClick = onDismissInsight,
                        tone = LiquidGlassTone.REGULAR,
                        minHeight = 32.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Got it", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 4. Unified Apple Screen Time Inset Grouped Tracked Apps List
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRACKED APPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .appleTactilePress(onClick = onNavigateToLimits, pressScale = 0.94f)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Manage limits",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HabitsColors.Primary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = HabitsColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (uiState.trackedApps.isEmpty()) {
                AppleInsetGroupedSection(cornerRadius = 20.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appleTactilePress(onClick = onNavigateToLimits, pressScale = 0.985f)
                            .padding(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Grant Usage Access or select apps in Limits to track daily usage.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                AppleInsetGroupedSection(cornerRadius = 22.dp) {
                    uiState.trackedApps.forEachIndexed { idx, app ->
                        TrackedAppCard(
                            app = app,
                            onClick = { selectedAppDetail = app }
                        )
                        if (idx < uiState.trackedApps.lastIndex) {
                            AppleHairlineDivider(startIndent = 68.dp)
                        }
                    }
                }
            }
        }
    }

    if (showGoalModal) {
        DailyGoalModal(
            initialMinutes = uiState.dailyGoalMinutes,
            onDismiss = { showGoalModal = false },
            onSave = { mins ->
                onUpdateDailyGoal(mins)
                showGoalModal = false
            }
        )
    }

    selectedAppDetail?.let { app ->
        AppDetailModal(
            app = app,
            onDismiss = { selectedAppDetail = null },
            onConfigureLimit = {
                selectedAppDetail = null
                onNavigateToLimits()
            }
        )
    }
}

@Composable
private fun HeroScreenTimeCard(
    dateLabel: String,
    todayMinutes: Int,
    goalMinutes: Int,
    deltaPercent: Int?,
    savedCount: Int,
    pickups: Int,
    diffractionBoost: Boolean,
    onClick: () -> Unit
) {
    val ratio = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceAtLeast(0.03f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "goalProgress"
    )
    val remaining = goalMinutes - todayMinutes
    val deltaText = when {
        deltaPercent == null -> "No baseline"
        deltaPercent <= 0 -> "${deltaPercent}% vs avg"
        else -> "+${deltaPercent}% vs avg"
    }
    val deltaPositive = deltaPercent == null || deltaPercent <= 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .appleTactilePress(onClick = onClick, pressScale = 0.985f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diffractionBoost) HabitsColors.DiffractCyan else HabitsColors.OnSurfaceVariant
                    )
                    Text(
                        text = formatHrsMins(todayMinutes),
                        style = MaterialTheme.typography.displayLarge,
                        color = HabitsColors.OnSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (deltaPositive) HabitsColors.Primary.copy(alpha = 0.14f)
                                    else HabitsColors.Error.copy(alpha = 0.14f)
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = deltaText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (deltaPositive) HabitsColors.Primary else HabitsColors.Error
                            )
                        }
                        Text(
                            text = "${savedCount}× saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.Primary
                        )
                    }
                }

                // Apple-style Focus Budget Ring
                val pct = (ratio * 100f).toInt().coerceIn(0, 999)
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 7.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                if (remaining >= 0) listOf(HabitsColors.Primary, HabitsColors.DiffractCyan, HabitsColors.Primary)
                                else listOf(HabitsColors.DiffractAmber, HabitsColors.Error, HabitsColors.DiffractAmber)
                            ),
                            startAngle = -90f,
                            sweepAngle = animatedRatio * 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = HabitsColors.OnSurface
                        )
                        Text(
                            text = "goal",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Goal ${formatHrsMins(goalMinutes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnSurface
                    )
                    Text(
                        text = "Tap to adjust",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedRatio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    if (remaining >= 0) {
                                        listOf(HabitsColors.Primary, HabitsColors.DiffractCyan)
                                    } else {
                                        listOf(HabitsColors.DiffractAmber, HabitsColors.Error)
                                    }
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$pickups pickups",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnSurfaceVariant
                    )
                    Text(
                        text = if (remaining >= 0) "${formatHrsMins(remaining)} remaining today"
                        else "${formatHrsMins(-remaining)} over goal",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remaining >= 0) HabitsColors.Primary else HabitsColors.Error
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyChartPanel(
    slots: List<HourlySlotData>,
    peakText: String
) {
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var heldIdx by remember { mutableIntStateOf(-1) }

    val displaySlots = remember(slots) {
        if (slots.isNotEmpty()) slots else listOf(
            "00h", "03h", "06h", "09h", "12h", "15h", "18h", "21h"
        ).map { HourlySlotData(it, "$it – ...", 0, "None", emptyList()) }
    }
    val maxM = (displaySlots.maxOfOrNull { it.minutes } ?: 30).coerceAtLeast(30)
    val readoutSlot = displaySlots.getOrNull(if (heldIdx >= 0) heldIdx else selectedIdx)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hold bar to inspect apps",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnSurfaceVariant
            )
            Text(
                text = readoutSlot?.let { "${it.slotLabel} · ${it.minutes}m (${it.topAppName})" } ?: peakText,
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.Primary
            )
        }

        InteractiveBarHoldBox(
            itemCount = displaySlots.size,
            onTapBar = { idx -> selectedIdx = idx },
            onHoldBar = { idx ->
                heldIdx = idx
                if (idx >= 0) selectedIdx = idx
            }
        ) {
            ChartReferenceGridlines(modifier = Modifier.fillMaxSize().padding(top = 8.dp))
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                displaySlots.forEachIndexed { i, slot ->
                    val frac = (slot.minutes.toFloat() / maxM.toFloat()).coerceIn(0.10f, 1f)
                    val isHeld = heldIdx == i
                    val isDimmed = heldIdx >= 0 && !isHeld
                    val isSelected = selectedIdx == i || isHeld
                    val barAlpha by animateFloatAsState(if (isDimmed) 0.08f else 1f, tween(150), label = "barAlpha")
                    val barScale by animateFloatAsState(
                        if (isHeld) 1.05f else if (isDimmed) 0.94f else 1f,
                        tween(150),
                        label = "barScale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .alpha(barAlpha)
                            .scale(barScale),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        val barBrush = if (isSelected) {
                            Brush.verticalGradient(listOf(HabitsColors.Primary, HabitsColors.DiffractCyan))
                        } else {
                            Brush.verticalGradient(listOf(HabitsColors.SurfaceContainerHighest, HabitsColors.SurfaceContainerHigh))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                .background(barBrush)
                                .border(
                                    1.dp,
                                    if (isSelected) HabitsColors.Contour.copy(alpha = 0.75f)
                                    else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                                )
                        )
                    }
                }
            }

            if (heldIdx in displaySlots.indices) {
                val activeSlot = displaySlots[heldIdx]
                val alignRight = heldIdx < displaySlots.size / 2
                AnchoredHoldPopup(
                    alignRight = alignRight,
                    title = "${activeSlot.slotTime} · ${activeSlot.minutes}m",
                    apps = activeSlot.apps
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            displaySlots.forEach { slot ->
                Text(
                    text = slot.slotLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WeeklyChartPanel(
    days: List<DayBarData>,
    avgMinutes: Int
) {
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var heldIdx by remember { mutableIntStateOf(-1) }

    val displayDays = remember(days) {
        if (days.isNotEmpty()) days else listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { idx, d ->
            DayBarData(idx.toLong(), d, d, 0, true, emptyList())
        }
    }
    val maxM = (displayDays.maxOfOrNull { it.minutes } ?: 60).coerceAtLeast(60)
    val readoutDay = displayDays.getOrNull(if (heldIdx >= 0) heldIdx else selectedIdx)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hold day to inspect apps",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnSurfaceVariant
            )
            Text(
                text = readoutDay?.let { "${it.fullDate} · ${formatHrsMins(it.minutes)}" }
                    ?: "Avg ${formatHrsMins(avgMinutes)}/day",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.Primary
            )
        }

        InteractiveBarHoldBox(
            itemCount = displayDays.size,
            onTapBar = { idx -> selectedIdx = idx },
            onHoldBar = { idx ->
                heldIdx = idx
                if (idx >= 0) selectedIdx = idx
            }
        ) {
            ChartReferenceGridlines(modifier = Modifier.fillMaxSize().padding(top = 8.dp))
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                displayDays.forEachIndexed { i, day ->
                    val frac = (day.minutes.toFloat() / maxM.toFloat()).coerceIn(0.10f, 1f)
                    val isHeld = heldIdx == i
                    val isDimmed = heldIdx >= 0 && !isHeld
                    val barAlpha by animateFloatAsState(if (isDimmed) 0.08f else 1f, tween(150), label = "wAlpha")
                    val barScale by animateFloatAsState(
                        if (isHeld) 1.05f else if (isDimmed) 0.94f else 1f,
                        tween(150),
                        label = "wScale"
                    )
                    val barBrush = when {
                        isHeld -> Brush.verticalGradient(listOf(HabitsColors.InverseSurface, HabitsColors.Contour))
                        day.underLimit -> Brush.verticalGradient(listOf(HabitsColors.Primary, HabitsColors.PrimaryContainer))
                        else -> Brush.verticalGradient(listOf(HabitsColors.Tertiary, HabitsColors.TertiaryContainer))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .alpha(barAlpha)
                            .scale(barScale),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                .background(barBrush)
                                .border(
                                    1.dp,
                                    if (isHeld) HabitsColors.Contour else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                                )
                        )
                    }
                }
            }

            if (heldIdx in displayDays.indices) {
                val activeDay = displayDays[heldIdx]
                val alignRight = heldIdx < displayDays.size / 2
                AnchoredHoldPopup(
                    alignRight = alignRight,
                    title = "${activeDay.fullDate} · ${formatHrsMins(activeDay.minutes)}",
                    apps = activeDay.apps
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            displayDays.forEach { day ->
                Text(
                    text = day.shortDay,
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun InteractiveBarHoldBox(
    itemCount: Int,
    onTapBar: (Int) -> Unit,
    onHoldBar: (Int) -> Unit,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var containerWidthPx by remember { mutableIntStateOf(1) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
            .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(itemCount) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val count = itemCount.coerceAtLeast(1)
                    fun xToIdx(x: Float): Int =
                        ((x / containerWidthPx.toFloat()) * count).toInt().coerceIn(0, count - 1)

                    val initialIdx = xToIdx(down.position.x)
                    var isHoldMode = false
                    var movedBeforeHold = false
                    val startTime = System.currentTimeMillis()
                    var released = false

                    while (!released) {
                        val event = withTimeoutOrNull(45L) { awaitPointerEvent() }
                        val elapsed = System.currentTimeMillis() - startTime
                        if (!isHoldMode && !movedBeforeHold && elapsed >= 450L) {
                            isHoldMode = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHoldBar(initialIdx)
                        }
                        if (event == null) continue
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            released = true
                            if (isHoldMode) {
                                onHoldBar(-1)
                                change.consume()
                            } else if (!movedBeforeHold) {
                                onTapBar(xToIdx(change.position.x))
                            }
                        } else if (isHoldMode) {
                            onHoldBar(xToIdx(change.position.x))
                            change.consume()
                        } else {
                            val dist = (change.position - down.position).getDistance()
                            if (dist > 22f) {
                                // User is scrolling/dragging rather than holding stationary; yield to scroll
                                movedBeforeHold = true
                            }
                        }
                    }
                }
            },
        content = content
    )
}

@Composable
private fun ChartReferenceGridlines(modifier: Modifier = Modifier) {
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    Canvas(modifier = modifier) {
        val color = HabitsColors.ContourMuted.copy(alpha = 0.42f)
        drawLine(color = color, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        drawLine(color = color, start = Offset(0f, size.height * 0.5f), end = Offset(size.width, size.height * 0.5f), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        drawLine(color = HabitsColors.ContourMuted.copy(alpha = 0.7f), start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
    }
}

@Composable
private fun AnchoredHoldPopup(
    alignRight: Boolean,
    title: String,
    apps: List<SlotAppBreakdown>
) {
    Popup(
        alignment = if (alignRight) Alignment.TopEnd else Alignment.TopStart,
        offset = IntOffset(0, -10),
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = false
        )
    ) {
        FloatingBarHoldTooltip(title = title, apps = apps)
    }
}

@Composable
private fun FloatingBarHoldTooltip(
    title: String,
    apps: List<SlotAppBreakdown>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(178.dp)
            .shadow(18.dp, RoundedCornerShape(18.dp))
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                tone = LiquidGlassTone.ELEVATED,
                cornerRadiusDp = 18.dp,
                interactiveBoost = true
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = HabitsColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(color = HabitsColors.ContourMuted)
        if (apps.isEmpty()) {
            Text(
                text = "No app sessions logged",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = HabitsColors.OnSurfaceVariant
            )
        } else {
            apps.take(5).forEach { app ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = app.appName,
                        fontSize = 11.sp,
                        color = HabitsColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${app.minutes}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.Primary
                    )
                }
            }
        }
    }
}

@Composable
private fun AttemptsTrendPanel(
    weeklyDays: List<DayBarData>,
    totalSaved: Int
) {
    val points = remember(weeklyDays, totalSaved) {
        if (weeklyDays.isNotEmpty()) {
            weeklyDays.mapIndexed { idx, day ->
                val count = if (idx == weeklyDays.lastIndex) totalSaved else day.preventedCount
                day.shortDay to count
            }
        } else {
            listOf("Today" to totalSaved)
        }
    }
    var selectedNode by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val selected = points.getOrNull(selectedNode)
    val maxVal = (points.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(HabitsColors.Primary.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${totalSaved}× saved today",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.Primary
                )
            }
            Text(
                text = selected?.let { "${it.first}: ${it.second}× attempts" } ?: "Tap a node",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnSurface
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.035f))
                .border(0.6.dp, HabitsColors.Separator, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .pointerInput(points) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val count = points.size.coerceAtLeast(1)
                        val nearest = (0 until count).minByOrNull { idx ->
                            val nodeX = if (count == 1) w / 2f else (idx.toFloat() / (count - 1)) * w
                            abs(down.position.x - nodeX)
                        } ?: 0
                        selectedNode = nearest
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (points.size < 2) return@Canvas
                val path = Path()
                val offsets = points.mapIndexed { idx, (_, valInt) ->
                    val x = (idx.toFloat() / (points.size - 1).toFloat()) * size.width
                    val yRatio = (valInt.toFloat() / maxVal.toFloat()).coerceIn(0.15f, 0.95f)
                    val y = size.height * (1f - yRatio)
                    Offset(x, y)
                }
                offsets.forEachIndexed { idx, pt ->
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(HabitsColors.Tertiary, HabitsColors.DiffractAmber, HabitsColors.Primary)
                    ),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                offsets.forEachIndexed { idx, pt ->
                    val isSel = idx == selectedNode
                    drawCircle(
                        color = if (isSel) HabitsColors.InverseSurface else HabitsColors.Surface,
                        radius = if (isSel) 11f else 8f,
                        center = pt
                    )
                    drawCircle(
                        color = if (isSel) HabitsColors.Primary else HabitsColors.Tertiary,
                        radius = if (isSel) 6f else 4f,
                        center = pt
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.OnSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrackedAppCard(
    app: TrackedAppItem,
    onClick: () -> Unit
) {
    val progress = (app.usedMinutesToday.toFloat() / app.limitMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleTactilePress(onClick = onClick, pressScale = 0.985f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppIconBadge(packageName = app.packageName, appName = app.appName, size = 42.dp)

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = HabitsColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (app.preventedCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(HabitsColors.Primary.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${app.preventedCount}× saved",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = HabitsColors.Primary
                            )
                        }
                    }
                    Text(
                        text = "${app.usedMinutesToday}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (app.isTurnedOff) HabitsColors.Error else HabitsColors.OnSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceAtLeast(0.03f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                when {
                                    app.isTurnedOff || app.usedMinutesToday >= app.limitMinutes -> HabitsColors.Error
                                    else -> HabitsColors.Primary
                                }
                            )
                    )
                }
                Text(
                    text = "/ ${app.limitMinutes}m · ${app.methodLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (app.isTurnedOff) HabitsColors.Error else HabitsColors.OnSurfaceVariant
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = HabitsColors.Outline,
            modifier = Modifier.size(16.dp)
        )
    }
}

private val AppIconMemoryCache = ConcurrentHashMap<String, ImageBitmap>()

@Composable
internal fun AppIconBadge(
    packageName: String,
    appName: String,
    size: Dp = 40.dp
) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconMemoryCache[packageName]) }
    LaunchedEffect(packageName) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = context.packageManager
                        .getApplicationIcon(packageName)
                        .toBitmap(width = 96, height = 96)
                        .asImageBitmap()
                    AppIconMemoryCache[packageName] = bmp
                    bmp
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        val iconBmp = bitmap
        if (iconBmp != null) {
            Image(
                bitmap = iconBmp,
                contentDescription = appName,
                modifier = Modifier
                    .size(size - 8.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Text(
                text = appName.take(1).uppercase(Locale.US),
                style = MaterialTheme.typography.titleMedium,
                color = HabitsColors.Primary
            )
        }
    }
}
