package com.habits.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import com.habits.app.ui.components.formatHrsMins
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun UsageCalendarScreen(
    uiState: HabitsUiState,
    preventedFilterMode: Boolean,
    onStepMonth: (Long) -> Unit,
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val days = uiState.calendarDays
    var selectedEpochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }

    LaunchedEffect(uiState.calendarMonth, days) {
        if (days.isNotEmpty() && days.none { it.epochDay == selectedEpochDay }) {
            val todayItem = days.firstOrNull { it.isToday } ?: days.lastOrNull { !it.isFuture } ?: days.first()
            selectedEpochDay = todayItem.epochDay
        }
    }

    val selectedDay = days.firstOrNull { it.epochDay == selectedEpochDay }
        ?: days.firstOrNull { it.isToday }
        ?: days.firstOrNull()

    val loggedDays = days.filter { !it.isFuture && it.totalMinutes > 0 }
    val avgMins = if (loggedDays.isEmpty()) 0 else (loggedDays.sumOf { it.totalMinutes }.toDouble() / loggedDays.size).roundToInt()
    val avgSaved = if (loggedDays.isEmpty()) 0.0 else loggedDays.sumOf { it.preventedCount }.toDouble() / loggedDays.size
    val streak = remember(days, uiState.dailyGoalMinutes) {
        val pastDays = days.filter { !it.isFuture }.sortedByDescending { it.epochDay }
        // Start from today if logged, otherwise allow ongoing streak ending yesterday
        val startList = if (pastDays.firstOrNull()?.let { it.isToday && it.totalMinutes == 0 } == true) {
            pastDays.drop(1)
        } else {
            pastDays
        }
        startList.takeWhile { it.totalMinutes in 1..uiState.dailyGoalMinutes }.count()
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = topContentPadding + 8.dp, bottom = 124.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                CircleStepButton(icon = Icons.Rounded.ChevronLeft, onClick = { onStepMonth(-1) })
                CircleStepButton(icon = Icons.Rounded.ChevronRight, onClick = { onStepMonth(1) })
            }
        }

        // 2. Clean 2-Column Heatmap + Open Metrics Inset Grouped Panel
        AppleInsetGroupedSection(
            cornerRadius = 22.dp,
            modifier = Modifier.pointerInput(uiState.calendarMonth) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccum > 70f) onStepMonth(-1)
                        else if (dragAccum < -70f) onStepMonth(1)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left: 7-column compact GitHub heatmap grid
                    Column(
                        modifier = Modifier.weight(1.45f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val weekHeaders = listOf("S", "M", "T", "W", "T", "F", "S")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            weekHeaders.forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = HabitsColors.OnSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val leadingOffset = uiState.calendarMonth.atDay(1).dayOfWeek.value % 7
                        val cells: List<CalendarDayRecord?> = buildList {
                            repeat(leadingOffset) { add(null) }
                            addAll(days)
                            while (size % 7 != 0) add(null)
                        }

                        cells.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                        val selected = record.epochDay == selectedEpochDay

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .alpha(if (record.isFuture) 0.30f else 1f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(cellColor)
                                                .then(
                                                    if (selected) Modifier.border(1.5.dp, HabitsColors.InverseSurface, RoundedCornerShape(4.dp))
                                                    else Modifier.border(0.5.dp, HabitsColors.ContourMuted.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                                )
                                                .clickable(enabled = !record.isFuture) {
                                                    selectedEpochDay = record.epochDay
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right: Streak, Daily Avg, Legend
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactStatBlock(
                            label = "STREAK",
                            value = if (streak == 1) "1 day" else "$streak days",
                            valueColor = HabitsColors.Primary
                        )
                        AppleHairlineDivider(startIndent = 0.dp)
                        CompactStatBlock(label = "DAILY AVG", value = formatHrsMins(avgMins), valueColor = HabitsColors.OnSurface)
                        AppleHairlineDivider(startIndent = 0.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Less", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = HabitsColors.OnSurfaceVariant)
                                (0..4).forEach { lvl ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(calendarColorForLevel(lvl))
                                    )
                                }
                                Text("More", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = HabitsColors.OnSurfaceVariant)
                            }
                            Text(
                                text = "Slide left / right",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = HabitsColors.Outline
                            )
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

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(HabitsColors.Primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = HabitsColors.Primary,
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
    onClick: () -> Unit
) {
    LiquidGlassIconButton(
        icon = icon,
        contentDescription = null,
        onClick = onClick,
        size = 34.dp,
        iconSize = 18.dp,
        tone = LiquidGlassTone.REGULAR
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
