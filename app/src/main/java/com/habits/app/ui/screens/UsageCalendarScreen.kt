package com.habits.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habits.app.domain.usage.CalendarDayRecord
import com.habits.app.ui.components.AppleHairlineDivider
import com.habits.app.ui.components.AppleInsetGroupedSection
import com.habits.app.ui.components.LiquidGlassIconButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.LocalReducedMotion
import com.habits.app.ui.components.formatHrsMins
import com.habits.app.ui.components.rememberHabitsHaptics
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageCalendarScreen(
    uiState: HabitsUiState,
    preventedFilterMode: Boolean,
    onStepMonth: (Long) -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 124.dp,
    modifier: Modifier = Modifier
) {
    val days = uiState.calendarDays
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val haptics = rememberHabitsHaptics()
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(uiState.calendarMonth, days) {
        if (days.isNotEmpty() && days.none { it.epochDay == selectedEpochDay }) {
            val todayItem = days.firstOrNull { it.isToday } ?: days.lastOrNull { !it.isFuture } ?: days.first()
            selectedEpochDay = todayItem.epochDay
        }
    }

    val selectedDay = days.firstOrNull { it.epochDay == selectedEpochDay }
        ?: days.firstOrNull { it.isToday }
        ?: days.firstOrNull()

    val loggedDays = remember(days) { days.filter { !it.isFuture && it.totalMinutes > 0 } }
    val avgMins = if (loggedDays.isEmpty()) 0 else (loggedDays.sumOf { it.totalMinutes }.toDouble() / loggedDays.size).roundToInt()
    val avgSaved = if (loggedDays.isEmpty()) 0.0 else loggedDays.sumOf { it.preventedCount }.toDouble() / loggedDays.size
    val streak = uiState.streakDays

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
            .padding(top = topContentPadding + 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Open Month Header + Lightweight Stepper Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = uiState.calendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                    style = MaterialTheme.typography.headlineLarge,
                    color = HabitsColors.OnSurface
                )
                Text(
                    text = "${loggedDays.size}d logged · ${if (preventedFilterMode) "Preventions" else "Screen Time"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.diffractionBoost) HabitsColors.DiffractCyan else HabitsColors.Primary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircleStepButton(
                    icon = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous month",
                    onClick = {
                        haptics.segmentTick()
                        onStepMonth(-1)
                    }
                )
                CircleStepButton(
                    icon = Icons.Rounded.ChevronRight,
                    contentDescription = "Next month",
                    onClick = {
                        haptics.segmentTick()
                        onStepMonth(1)
                    }
                )
            }
        }

        // 2. Spacious Apple Health-style Heatmap Matrix + Summary Telemetry Strip
        AppleInsetGroupedSection(
            cornerRadius = 22.dp,
            modifier = Modifier.pointerInput(uiState.calendarMonth) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccum > 70f) {
                            haptics.segmentTick()
                            onStepMonth(-1)
                        } else if (dragAccum < -70f) {
                            haptics.segmentTick()
                            onStepMonth(1)
                        }
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount }
                )
            }
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactStatBlock(
                        label = "STREAK",
                        value = if (streak == 1) "1 day" else "$streak days",
                        valueColor = HabitsColors.Primary
                    )
                    CompactStatBlock(
                        label = "DAILY AVG",
                        value = formatHrsMins(avgMins),
                        valueColor = HabitsColors.OnSurface
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            contentDescription = "Heatmap intensity scale from Low to Peak"
                        }
                    ) {
                        Text(
                            text = if (preventedFilterMode) "SAVED INTENSITY" else "FOCUS INTENSITY",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = HabitsColors.OnSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Low", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = HabitsColors.Outline)
                            (0..4).forEach { lvl ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(calendarColorForLevel(lvl))
                                )
                            }
                            Text("Peak", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = HabitsColors.Outline)
                        }
                    }
                }

                AppleHairlineDivider(startIndent = 0.dp)

                AnimatedContent(
                    targetState = uiState.calendarMonth,
                    contentKey = { it },
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                        } else {
                            val dir = if (targetState.isAfter(initialState)) 1 else -1
                            (slideInHorizontally(tween(220)) { (it * 0.14f).toInt() * dir } +
                                fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(180)) { (-it * 0.14f).toInt() * dir } +
                                    fadeOut(tween(140)))
                        }
                    },
                    label = "calendarMonthGrid"
                ) { monthVal ->
                    val monthDays = remember(monthVal, uiState.calendarDays) {
                        val matching = uiState.calendarDays.filter {
                            val d = LocalDate.ofEpochDay(it.epochDay)
                            d.year == monthVal.year && d.monthValue == monthVal.monthValue
                        }
                        if (matching.isNotEmpty()) {
                            matching
                        } else {
                            val today = LocalDate.now()
                            (1..monthVal.lengthOfMonth()).map { dom ->
                                val d = monthVal.atDay(dom)
                                CalendarDayRecord(
                                    epochDay = d.toEpochDay(),
                                    dayOfMonth = dom,
                                    totalMinutes = 0,
                                    preventedCount = 0,
                                    topAppText = "Loading...",
                                    focusScorePercent = 100,
                                    intensityLevel = 0,
                                    isToday = d == today,
                                    isFuture = d.isAfter(today)
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val weekHeaders = listOf("Sun" to "S", "Mon" to "M", "Tue" to "T", "Wed" to "W", "Thu" to "T", "Fri" to "F", "Sat" to "S")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            weekHeaders.forEach { (fullDay, shortDay) ->
                                Text(
                                    text = shortDay,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = HabitsColors.OnSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { contentDescription = fullDay }
                                )
                            }
                        }

                        val leadingOffset = monthVal.atDay(1).dayOfWeek.value % 7
                        val cells: List<CalendarDayRecord?> = buildList {
                            repeat(leadingOffset) { add(null) }
                            addAll(monthDays)
                            while (size % 7 != 0) add(null)
                        }

                        cells.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weekRow.forEach { record ->
                                    if (record == null) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                        )
                                    } else {
                                        val level = if (preventedFilterMode) {
                                            when {
                                                record.preventedCount <= 0 -> 0
                                                record.preventedCount <= 3 -> 1
                                                record.preventedCount <= 8 -> 2
                                                record.preventedCount <= 15 -> 3
                                                else -> 4
                                            }
                                        } else {
                                            record.intensityLevel
                                        }
                                        val cellColor = calendarColorForLevel(level)
                                        val textColor = calendarTextColorForLevel(level)
                                        val isSelected = record.epochDay == selectedEpochDay
                                        val overGoal = !record.isFuture && record.totalMinutes > uiState.dailyGoalMinutes
                                        val hasActivity = !record.isFuture && (record.totalMinutes > 0 || record.preventedCount > 0)
                                        val dateLabel = LocalDate.ofEpochDay(record.epochDay)
                                            .format(DateTimeFormatter.ofPattern("MMMM d", Locale.US))
                                        val metricLabel = if (record.isFuture) {
                                            "Upcoming day"
                                        } else {
                                            "${formatHrsMins(record.totalMinutes)} screen time, ${record.preventedCount} preventions"
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
                                                .alpha(if (record.isFuture) 0.30f else 1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(cellColor)
                                                .then(
                                                    when {
                                                        isSelected -> Modifier.border(2.dp, HabitsColors.InverseSurface, RoundedCornerShape(8.dp))
                                                        record.isToday -> Modifier.border(1.2.dp, HabitsColors.Primary.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                                        else -> Modifier.border(0.5.dp, HabitsColors.ContourMuted.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                                    }
                                                )
                                                .clickable(enabled = !record.isFuture) {
                                                    haptics.segmentTick()
                                                    selectedEpochDay = record.epochDay
                                                }
                                                .semantics(mergeDescendants = true) {
                                                    selected = isSelected
                                                    role = Role.Button
                                                    contentDescription = "$dateLabel, $metricLabel"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = record.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected || record.isToday) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = textColor
                                            )
                                            if (hasActivity) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(3.dp)
                                                        .size(4.5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                overGoal -> HabitsColors.Error
                                                                level >= 3 -> HabitsColors.OnPrimary
                                                                else -> HabitsColors.Primary
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Selected Day Inspector + Annual Prediction Grouped Summary
        val totalSavedToday = uiState.rules.sumOf { it.preventedCount }
        val annualSaved = (avgSaved * 365.0).roundToInt().coerceAtLeast(totalSavedToday * 30)
        val dailySurplusMins = if (loggedDays.isEmpty()) 0 else (uiState.dailyGoalMinutes - avgMins).coerceAtLeast(0)
        val annualHoursFromSurplus = (dailySurplusMins * 365) / 60
        val annualHoursFromBlocks = ((annualSaved * 4.0) / 60.0).roundToInt()
        val annualHoursSaved = annualHoursFromSurplus + annualHoursFromBlocks
        val annualWeeksText = if (annualHoursSaved >= 168) {
            String.format(Locale.US, "%.1f wks", annualHoursSaved / 168.0)
        } else {
            "${annualHoursSaved}h"
        }

        AppleInsetGroupedSection(cornerRadius = 22.dp) {
            selectedDay?.let { day ->
                val dateObj = LocalDate.ofEpochDay(day.epochDay)
                val dateTitle = dateObj.format(DateTimeFormatter.ofPattern("MMM dd", Locale.US)).uppercase(Locale.US)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (day.isToday) "$dateTitle · TODAY" else dateTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.Primary
                        )
                        Text(
                            text = "${formatHrsMins(day.totalMinutes)} · ${day.preventedCount}× saved",
                            style = MaterialTheme.typography.headlineMedium,
                            color = HabitsColors.OnSurface
                        )
                        Text(
                            text = day.topAppText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }

                    val underGoal = day.totalMinutes <= uiState.dailyGoalMinutes
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background((if (underGoal) HabitsColors.Primary else HabitsColors.Error).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (underGoal) Icons.Rounded.Verified else Icons.Rounded.Warning,
                            contentDescription = if (underGoal) "Under daily goal" else "Over daily goal",
                            tint = if (underGoal) HabitsColors.Primary else HabitsColors.Error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                AppleHairlineDivider(startIndent = 16.dp)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Annual Forecast", style = MaterialTheme.typography.titleMedium, color = HabitsColors.OnSurface)
                    Text("365-day pace", style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnSurfaceVariant)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PredictionTile(
                        label = "Preventions",
                        value = "%,d×".format(Locale.US, annualSaved),
                        accentColor = HabitsColors.Primary,
                        modifier = Modifier.weight(1f)
                    )
                    PredictionTile(
                        label = "Time reclaimed",
                        value = annualWeeksText,
                        accentColor = HabitsColors.DiffractCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CircleStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    LiquidGlassIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        size = 42.dp,
        iconSize = 20.dp,
        tone = LiquidGlassTone.REGULAR,
        modifier = Modifier.minimumInteractiveComponentSize()
    )
}

@Composable
private fun CompactStatBlock(label: String, value: String, valueColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = HabitsColors.OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
private fun PredictionTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineLarge, color = accentColor)
    }
}

private fun calendarColorForLevel(level: Int): Color = when (level) {
    0 -> HabitsColors.Calendar0
    1 -> HabitsColors.Calendar1
    2 -> HabitsColors.Calendar2
    3 -> HabitsColors.Calendar3
    else -> HabitsColors.Calendar4
}

private fun calendarTextColorForLevel(level: Int): Color = when (level) {
    0, 1 -> Color(0xFFDCE1EC)
    2 -> Color.White
    else -> HabitsColors.OnPrimary
}
