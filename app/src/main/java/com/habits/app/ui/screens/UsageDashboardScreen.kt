package com.habits.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.domain.usage.DayBarData
import com.habits.app.domain.usage.HourlySlotData
import com.habits.app.domain.usage.SlotAppBreakdown
import com.habits.app.domain.usage.TrackedAppItem
import com.habits.app.ui.components.AppDetailModal
import com.habits.app.ui.components.AppIconBadge
import com.habits.app.ui.components.AppleHairlineDivider
import com.habits.app.ui.components.AppleInsetGroupedSection
import com.habits.app.ui.components.DailyGoalModal
import com.habits.app.ui.components.HabitsRollingNumber
import com.habits.app.ui.components.LiquidGlassPillButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.LiquidSegmentedTabs
import com.habits.app.ui.components.LocalReducedMotion
import com.habits.app.ui.components.appleTactilePress
import com.habits.app.ui.components.formatHrsMins
import com.habits.app.ui.components.liquidGlassSurface
import com.habits.app.ui.components.rememberHabitsHaptics
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun UsageDashboardScreen(
    uiState: HabitsUiState,
    onUpdateDailyGoal: (Int) -> Unit,
    onDismissInsight: () -> Unit,
    onNavigateToLimits: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 124.dp,
    modifier: Modifier = Modifier
) {
    var chartTab by rememberSaveable { mutableIntStateOf(0) }
    var showGoalModal by rememberSaveable { mutableStateOf(false) }
    var selectedAppPkg by rememberSaveable { mutableStateOf<String?>(null) }

    val dashboard = uiState.dashboard
    val todayTotal = dashboard?.todayTotalMinutes ?: 0
    val goalMinutes = uiState.dailyGoalMinutes.coerceAtLeast(1)
    val totalSaved = dashboard?.totalPrevented ?: uiState.rules.sumOf { it.preventedCount }
    val todayDateText = remember(todayTotal, dashboard?.weeklyDays?.size) {
        LocalDate.now().format(DateTimeFormatter.ofPattern("MMM dd", Locale.US)).uppercase(Locale.US)
    }
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberHabitsHaptics()

    val windDownSchedule = remember(uiState.schedules) {
        uiState.schedules.firstOrNull { it.name.contains("Night", ignoreCase = true) || it.name.contains("Wind", ignoreCase = true) }
            ?: uiState.schedules.lastOrNull()
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topContentPadding + 8.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "heroScreenTime") {
            HeroScreenTimeCard(
                dateLabel = "TODAY · $todayDateText",
                todayMinutes = todayTotal,
                goalMinutes = goalMinutes,
                deltaPercent = dashboard?.deltaVsAvgPercent,
                savedCount = totalSaved,
                pickups = dashboard?.todayPickups ?: 0,
                diffractionBoost = uiState.diffractionBoost,
                onClick = {
                    haptics.segmentTick()
                    showGoalModal = true
                }
            )
        }

        item(key = "analyticsPanel") {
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
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                            } else {
                                val dir = if (targetState >= initialState) 1 else -1
                                (slideInHorizontally(spring(0.84f, Spring.StiffnessMediumLow)) { it / 8 * dir } +
                                    fadeIn(tween(160))) togetherWith
                                    (slideOutHorizontally(spring(0.84f, Spring.StiffnessMediumLow)) { -it / 8 * dir } +
                                        fadeOut(tween(120)))
                            }
                        },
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
        }

        if (!uiState.insightDismissedToday) {
            item(key = "windDownInsight") {
                val startMin = windDownSchedule?.startMinuteOfDay ?: 22 * 60
                val windTime = String.format(Locale.US, "%02d:%02d", startMin / 60, startMin % 60)
                val lockedAppsCount = uiState.rules.count { it.isEnabled && it.method != EnforcementMethod.TURN_OFF }
                val appsSummary = when (lockedAppsCount) {
                    0 -> "Scheduled focus window"
                    1 -> "1 app auto-locks"
                    else -> "$lockedAppsCount apps auto-lock"
                }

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
                                color = HabitsColors.OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Starts at $windTime · $appsSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = HabitsColors.OnSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LiquidGlassPillButton(
                            onClick = onDismissInsight,
                            tone = LiquidGlassTone.REGULAR,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Got it", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }

        item(key = "trackedHeader") {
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
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .appleTactilePress(
                            onClick = onNavigateToLimits,
                            pressScale = 0.94f,
                            role = Role.Button,
                            onClickLabel = "Manage app limits"
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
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
        }

        if (uiState.trackedApps.isEmpty()) {
            item(key = "trackedEmpty") {
                AppleInsetGroupedSection(cornerRadius = 20.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appleTactilePress(
                                onClick = onNavigateToLimits,
                                pressScale = 0.985f,
                                onClickLabel = "Open Limits tab to add apps"
                            )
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
            }
        } else {
            item(key = "trackedAppsCard") {
                AppleInsetGroupedSection(cornerRadius = 22.dp) {
                    uiState.trackedApps.forEachIndexed { idx, app ->
                        androidx.compose.runtime.key(app.packageName) {
                            TrackedAppCard(
                                app = app,
                                onClick = { selectedAppPkg = app.packageName }
                            )
                        }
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

    selectedAppPkg?.let { pkg ->
        val app = uiState.trackedApps.firstOrNull { it.packageName == pkg }
        if (app != null) {
            AppDetailModal(
                app = app,
                onDismiss = { selectedAppPkg = null },
                onConfigureLimit = {
                    selectedAppPkg = null
                    onNavigateToLimits()
                }
            )
        } else {
            selectedAppPkg = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val reducedMotion = LocalReducedMotion.current
    val rawRatio = todayMinutes.toFloat() / goalMinutes.coerceAtLeast(1).toFloat()
    val clampedRing = rawRatio.coerceIn(0f, 1f)
    val animatedRing by animateFloatAsState(
        targetValue = if (todayMinutes > 0) clampedRing.coerceAtLeast(0.03f) else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow),
        label = "goalProgress"
    )
    val remaining = goalMinutes - todayMinutes
    val deltaText = when {
        deltaPercent == null -> "No baseline"
        deltaPercent <= 0 -> "${deltaPercent}% vs avg"
        else -> "+${deltaPercent}% vs avg"
    }
    val deltaPositive = deltaPercent == null || deltaPercent <= 0
    val actualPct = (rawRatio * 100f).toInt().coerceIn(0, 999)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .appleTactilePress(
                onClick = onClick,
                pressScale = 0.985f,
                role = Role.Button,
                onClickLabel = "Edit daily screen time goal"
            )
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
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diffractionBoost) HabitsColors.DiffractCyan else HabitsColors.OnSurfaceVariant
                    )
                    HabitsRollingNumber(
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
                                color = if (deltaPositive) HabitsColors.Primary else HabitsColors.OnErrorContainer
                            )
                        }
                        Text(
                            text = "${savedCount}× saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.Primary,
                            maxLines = 1
                        )
                    }
                }

                // Precision Instrument Circular Focus Budget Dial (24 subtle calibration ticks)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Daily goal progress: $actualPct percent"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 7.5.dp.toPx()
                        val tickCount = 24
                        val outerR = size.minDimension * 0.5f - stroke * 0.1f
                        val innerTickR = outerR - 3.dp.toPx()
                        for (t in 0 until tickCount) {
                            val angleRad = ((t.toFloat() / tickCount) * 2.0 * PI) - PI / 2.0
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            val center = Offset(size.width * 0.5f, size.height * 0.5f)
                            drawLine(
                                color = Color.White.copy(alpha = if (t % 6 == 0) 0.24f else 0.09f),
                                start = Offset(center.x + cosA * innerTickR, center.y + sinA * innerTickR),
                                end = Offset(center.x + cosA * outerR, center.y + sinA * outerR),
                                strokeWidth = if (t % 6 == 0) 1.5.dp.toPx() else 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        if (animatedRing > 0.005f) {
                            rotate(degrees = -90f) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        if (remaining >= 0) listOf(HabitsColors.Primary, HabitsColors.DiffractCyan, HabitsColors.Primary)
                                        else listOf(HabitsColors.DiffractAmber, HabitsColors.Error, HabitsColors.DiffractAmber)
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = animatedRing * 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        HabitsRollingNumber(
                            text = "$actualPct%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (remaining >= 0) HabitsColors.OnSurface else HabitsColors.Error
                        )
                        Text(
                            text = "goal",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$pickups pickups",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant
                )
                Text(
                    text = "Target ${formatHrsMins(goalMinutes)} · Edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurface
                )
                Text(
                    text = if (remaining >= 0) "${formatHrsMins(remaining)} left"
                    else "${formatHrsMins(-remaining)} over",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (remaining >= 0) HabitsColors.Primary else HabitsColors.Error
                )
            }
        }
    }
}

private data class ChartBarModel(
    val shortLabel: String,
    val accessibleDesc: String,
    val minutes: Int,
    val brush: Brush,
    val popupTitle: String,
    val apps: List<SlotAppBreakdown>
)

@Composable
private fun HourlyChartPanel(
    slots: List<HourlySlotData>,
    peakText: String
) {
    val displaySlots = remember(slots) {
        if (slots.isNotEmpty()) slots else listOf(
            "00h", "03h", "06h", "09h", "12h", "15h", "18h", "21h"
        ).map { HourlySlotData(it, "$it – ...", 0, "None", emptyList()) }
    }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var heldIdx by remember { mutableIntStateOf(-1) }
    val maxM = (displaySlots.maxOfOrNull { it.minutes } ?: 30).coerceAtLeast(30)
    val readoutSlot = displaySlots.getOrNull(if (heldIdx >= 0) heldIdx else selectedIdx)

    val bars = remember(displaySlots, selectedIdx, heldIdx) {
        displaySlots.mapIndexed { i, slot ->
            val isSelected = selectedIdx == i || heldIdx == i
            val brush = when {
                slot.minutes <= 0 -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.06f)))
                isSelected -> Brush.verticalGradient(listOf(HabitsColors.Primary, HabitsColors.DiffractCyan))
                else -> Brush.verticalGradient(listOf(HabitsColors.SurfaceContainerHighest, HabitsColors.SurfaceContainerHigh))
            }
            ChartBarModel(
                shortLabel = slot.slotLabel,
                accessibleDesc = "${slot.slotTime}: ${slot.minutes} minutes, top app ${slot.topAppName}",
                minutes = slot.minutes,
                brush = brush,
                popupTitle = "${slot.slotTime} · ${slot.minutes}m",
                apps = slot.apps
            )
        }
    }

    UsageBarChartContent(
        hintLabel = "Hold or tap bar to inspect",
        readoutText = readoutSlot?.let { "${it.slotLabel} · ${it.minutes}m (${it.topAppName})" } ?: peakText,
        bars = bars,
        maxM = maxM,
        maxLabel = "${maxM}m",
        midLabel = "${maxM / 2}m",
        barSpacing = 8.dp,
        heldIdx = heldIdx,
        onTapBar = { selectedIdx = it },
        onHoldBar = { idx ->
            heldIdx = idx
            if (idx >= 0) selectedIdx = idx
        }
    )
}

@Composable
private fun WeeklyChartPanel(
    days: List<DayBarData>,
    avgMinutes: Int
) {
    val displayDays = remember(days) {
        if (days.isNotEmpty()) days else listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { idx, d ->
            DayBarData(idx.toLong(), d, d, 0, true, emptyList())
        }
    }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var heldIdx by remember { mutableIntStateOf(-1) }
    val maxM = (displayDays.maxOfOrNull { it.minutes } ?: 60).coerceAtLeast(60)
    val readoutDay = displayDays.getOrNull(if (heldIdx >= 0) heldIdx else selectedIdx)

    val bars = remember(displayDays, heldIdx) {
        displayDays.mapIndexed { i, day ->
            val isHeld = heldIdx == i
            val brush = when {
                day.minutes <= 0 -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.06f)))
                isHeld -> Brush.verticalGradient(listOf(HabitsColors.InverseSurface, HabitsColors.Contour))
                day.underLimit -> Brush.verticalGradient(listOf(HabitsColors.Primary, HabitsColors.PrimaryContainer))
                else -> Brush.verticalGradient(listOf(HabitsColors.Tertiary, HabitsColors.TertiaryContainer))
            }
            val goalTag = if (day.underLimit) "under goal" else "over goal"
            ChartBarModel(
                shortLabel = day.shortDay,
                accessibleDesc = "${day.fullDate}: ${formatHrsMins(day.minutes)}, $goalTag",
                minutes = day.minutes,
                brush = brush,
                popupTitle = "${day.fullDate} · ${formatHrsMins(day.minutes)} ($goalTag)",
                apps = day.apps
            )
        }
    }

    UsageBarChartContent(
        hintLabel = "Hold or tap day to inspect",
        readoutText = readoutDay?.let {
            val tag = if (it.underLimit) "Under" else "Over"
            "${it.fullDate} · ${formatHrsMins(it.minutes)} ($tag)"
        } ?: "Avg ${formatHrsMins(avgMinutes)}/day",
        bars = bars,
        maxM = maxM,
        maxLabel = formatHrsMins(maxM),
        midLabel = formatHrsMins(maxM / 2),
        barSpacing = 10.dp,
        heldIdx = heldIdx,
        onTapBar = { selectedIdx = it },
        onHoldBar = { idx ->
            heldIdx = idx
            if (idx >= 0) selectedIdx = idx
        }
    )
}

@Composable
private fun UsageBarChartContent(
    hintLabel: String,
    readoutText: String,
    bars: List<ChartBarModel>,
    maxM: Int,
    maxLabel: String,
    midLabel: String,
    barSpacing: Dp,
    heldIdx: Int,
    onTapBar: (Int) -> Unit,
    onHoldBar: (Int) -> Unit
) {
    val haptics = rememberHabitsHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = hintLabel,
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = readoutText,
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.2f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            InteractiveBarHoldBox(
                itemCount = bars.size,
                onTapBar = { idx ->
                    haptics.frequentTick()
                    onTapBar(idx)
                },
                onHoldBar = onHoldBar,
                modifier = Modifier.weight(1f)
            ) {
                ChartReferenceGridlines(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(barSpacing),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val reducedMotion = LocalReducedMotion.current
                    bars.forEachIndexed { i, bar ->
                        val targetFrac = if (bar.minutes <= 0) 0.02f else (bar.minutes.toFloat() / maxM.toFloat()).coerceIn(0.06f, 1f)
                        val frac by animateFloatAsState(
                            targetValue = targetFrac,
                            animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                            label = "barH_$i"
                        )
                        val isHeld = heldIdx == i
                        val isDimmed = heldIdx >= 0 && !isHeld
                        val barAlpha by animateFloatAsState(if (isDimmed) 0.18f else 1f, tween(if (reducedMotion) 0 else 130), label = "barA_$i")
                        val barScale by animateFloatAsState(
                            targetValue = if (isHeld) 1.05f else if (isDimmed) 0.94f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "barS_$i"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .alpha(barAlpha)
                                .graphicsLayer {
                                    scaleX = barScale
                                    scaleY = barScale
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                }
                                .semantics {
                                    contentDescription = bar.accessibleDesc
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(bar.brush)
                                    .border(
                                        0.8.dp,
                                        if (isHeld) HabitsColors.Contour.copy(alpha = 0.75f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                    )
                            )
                        }
                    }
                }

                if (heldIdx in bars.indices) {
                    val activeBar = bars[heldIdx]
                    AnchoredHoldPopup(
                        alignRight = heldIdx < bars.size / 2,
                        title = activeBar.popupTitle,
                        apps = activeBar.apps
                    )
                }
            }

            Column(
                modifier = Modifier
                    .height(144.dp)
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = maxLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.OnSurfaceVariant
                )
                Text(
                    text = midLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.OnSurfaceVariant
                )
                Text(
                    text = "0m",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.Outline
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(barSpacing)
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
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
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val haptics = rememberHabitsHaptics()
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var containerWidthPx by remember { mutableIntStateOf(1) }

    Box(
        modifier = modifier
            .height(144.dp)
            .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(itemCount, touchSlop) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val count = itemCount.coerceAtLeast(1)
                    fun xToIdx(x: Float): Int =
                        ((x / containerWidthPx.toFloat()) * count).toInt().coerceIn(0, count - 1)

                    val initialIdx = xToIdx(down.position.x)
                    var lastScrubIdx = initialIdx
                    var isHoldMode = false
                    var movedBeforeHold = false
                    val startTime = System.currentTimeMillis()
                    var released = false
                    try {
                        while (!released) {
                            val event = withTimeoutOrNull(40L) { awaitPointerEvent() }
                            val elapsed = System.currentTimeMillis() - startTime
                            if (!isHoldMode && !movedBeforeHold && elapsed >= 260L) {
                                isHoldMode = true
                                haptics.longPress()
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
                                val nextIdx = xToIdx(change.position.x)
                                if (nextIdx != lastScrubIdx) {
                                    lastScrubIdx = nextIdx
                                    haptics.frequentTick()
                                    onHoldBar(nextIdx)
                                }
                                change.consume()
                            } else {
                                val dist = (change.position - down.position).getDistance()
                                if (dist > touchSlop) {
                                    movedBeforeHold = true
                                }
                            }
                        }
                    } finally {
                        if (isHoldMode) onHoldBar(-1)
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
        drawLine(HabitsColors.ContourMuted.copy(alpha = 0.7f), start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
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
    val reducedMotion = LocalReducedMotion.current
    val enterScale = remember { Animatable(if (reducedMotion) 1f else 0.92f) }
    val enterAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            enterScale.animateTo(1f, spring(0.78f, Spring.StiffnessMedium))
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            enterAlpha.animateTo(1f, tween(110))
        }
    }
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = enterScale.value
                scaleY = enterScale.value
                alpha = enterAlpha.value
            }
            .width(184.dp)
            .shadow(18.dp, RoundedCornerShape(18.dp))
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                tone = LiquidGlassTone.ELEVATED,
                cornerRadiusDp = 18.dp,
                interactiveBoost = true,
                tintAlphaOverride = 0.94f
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
                style = MaterialTheme.typography.labelSmall,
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
                        style = MaterialTheme.typography.bodySmall,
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
    val haptics = rememberHabitsHaptics()
    val touchSlop = LocalViewConfiguration.current.touchSlop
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
    var selectedNode by rememberSaveable(points.size) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val clampedIdx = selectedNode.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val selected = points.getOrNull(clampedIdx)
    val maxVal = (points.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    var canvasWidthPx by remember { mutableIntStateOf(1) }
    var canvasHeightPx by remember { mutableIntStateOf(1) }

    val targetDot = remember(points, clampedIdx, canvasWidthPx, canvasHeightPx, maxVal) {
        val count = points.size.coerceAtLeast(1)
        val x = ((clampedIdx + 0.5f) / count.toFloat()) * canvasWidthPx.toFloat()
        val valInt = points.getOrNull(clampedIdx)?.second ?: 0
        val yRatio = (valInt.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 0.94f)
        val y = canvasHeightPx.toFloat() * (1f - yRatio)
        Offset(x, y)
    }
    val reducedMotion = LocalReducedMotion.current
    val animDot by animateOffsetAsState(
        targetValue = targetDot,
        animationSpec = if (reducedMotion) tween(0) else spring(0.75f, Spring.StiffnessMedium),
        label = "trendDot"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    color = HabitsColors.Primary,
                    maxLines = 1
                )
            }
            Text(
                text = selected?.let { "${it.first}: ${it.second}× attempts" } ?: "Tap a node",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.035f))
                .border(0.6.dp, HabitsColors.Separator, RoundedCornerShape(16.dp))
                .padding(horizontal = 8.dp, vertical = 18.dp)
                .semantics {
                    contentDescription = selected?.let { "${it.first}: ${it.second} blocked attempts" } ?: "Blocked attempts trend"
                }
                .pointerInput(points, touchSlop) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val count = points.size.coerceAtLeast(1)
                        fun selectNearest(x: Float) {
                            val idx = (0 until count).minByOrNull { i ->
                                val nodeX = ((i + 0.5f) / count.toFloat()) * w
                                abs(x - nodeX)
                            } ?: 0
                            if (idx != selectedNode) {
                                selectedNode = idx
                                haptics.frequentTick()
                            }
                        }
                        var trackingHorizontal = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            val dx = abs(ch.position.x - down.position.x)
                            val dy = abs(ch.position.y - down.position.y)
                            if (!trackingHorizontal && (dx > touchSlop || dy > touchSlop)) {
                                if (dx >= dy) trackingHorizontal = true else break
                            }
                            if (trackingHorizontal) {
                                selectNearest(ch.position.x)
                                ch.consume()
                            }
                            if (!ch.pressed) {
                                if (!trackingHorizontal && dx <= touchSlop && dy <= touchSlop) {
                                    selectNearest(ch.position.x)
                                }
                                break
                            }
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        canvasWidthPx = it.width.coerceAtLeast(1)
                        canvasHeightPx = it.height.coerceAtLeast(1)
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val count = points.size
                val offsets = points.mapIndexed { idx, (_, valInt) ->
                    val x = ((idx + 0.5f) / count.toFloat()) * size.width
                    val yRatio = (valInt.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 0.94f)
                    val y = size.height * (1f - yRatio)
                    Offset(x, y)
                }
                if (offsets.size >= 2) {
                    val linePath = Path()
                    val areaPath = Path()
                    linePath.moveTo(offsets.first().x, offsets.first().y)
                    areaPath.moveTo(offsets.first().x, size.height)
                    areaPath.lineTo(offsets.first().x, offsets.first().y)
                    for (i in 0 until offsets.lastIndex) {
                        val p0 = offsets[i]
                        val p1 = offsets[i + 1]
                        val cx = (p0.x + p1.x) * 0.5f
                        linePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        areaPath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                    areaPath.lineTo(offsets.last().x, size.height)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            listOf(
                                HabitsColors.Primary.copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(
                            listOf(HabitsColors.Tertiary, HabitsColors.DiffractAmber, HabitsColors.Primary)
                        ),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }

                drawLine(
                    color = HabitsColors.Primary.copy(alpha = 0.35f),
                    start = Offset(animDot.x, 0f),
                    end = Offset(animDot.x, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )

                offsets.forEachIndexed { idx, pt ->
                    val isSel = idx == clampedIdx
                    drawCircle(
                        color = if (isSel) HabitsColors.InverseSurface else HabitsColors.Surface,
                        radius = if (isSel) 9f else 7f,
                        center = pt
                    )
                    drawCircle(
                        color = if (isSel) HabitsColors.Primary else HabitsColors.Tertiary,
                        radius = if (isSel) 5f else 3.5f,
                        center = pt
                    )
                }
                drawCircle(
                    color = HabitsColors.Primary.copy(alpha = 0.26f),
                    radius = 16f,
                    center = animDot
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            points.forEachIndexed { idx, (label, _) ->
                val isSel = idx == clampedIdx
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSel) HabitsColors.Primary else HabitsColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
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
    val targetProgress = (app.usedMinutesToday.toFloat() / app.limitMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress.coerceAtLeast(0.03f),
        animationSpec = spring(0.76f, Spring.StiffnessMediumLow),
        label = "appProgress"
    )
    val overLimit = app.isTurnedOff || app.usedMinutesToday >= app.limitMinutes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleTactilePress(
                onClick = onClick,
                pressScale = 0.985f,
                role = Role.Button,
                onClickLabel = "Inspect ${app.appName} details"
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppIconBadge(packageName = app.packageName, appName = app.appName, size = 42.dp, decorative = true)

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
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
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
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = HabitsColors.Primary
                            )
                        }
                    }
                    if (overLimit) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(HabitsColors.ErrorContainer)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (app.isTurnedOff) "Blocked" else "Limit reached",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = HabitsColors.OnErrorContainer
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
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (overLimit) HabitsColors.Error else HabitsColors.Primary)
                    )
                }
                Text(
                    text = "/ ${app.limitMinutes}m · ${app.methodLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (app.isTurnedOff) HabitsColors.OnErrorContainer else HabitsColors.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
