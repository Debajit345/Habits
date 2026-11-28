package com.habits.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.local.NotificationSeverity
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.usage.InstalledApp
import com.habits.app.ui.components.BreathingFrictionModal
import com.habits.app.ui.components.CardDiffractionGlow
import com.habits.app.ui.components.HabitUnlockModal
import com.habits.app.ui.components.HabitsSwitch
import com.habits.app.ui.components.LiquidSegmentedTabs
import com.habits.app.ui.components.glassBorderBrush
import com.habits.app.ui.components.liquidStretchPress
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState

@Composable
fun LimitsFocusScreen(
    uiState: HabitsUiState,
    onToggleFocus: () -> Unit,
    onSetFocusDuration: (Int) -> Unit,
    onAdjustRuleLimit: (AppRuleEntity, Int) -> Unit,
    onToggleRuleEnabled: (AppRuleEntity, Boolean) -> Unit,
    onSetRuleMethod: (AppRuleEntity, EnforcementMethod) -> Unit,
    onCycleNotifSeverity: (AppRuleEntity) -> Unit,
    onToggleAllTimeApp: (InstalledApp) -> Unit,
    onAddCustomSchedule: (String, Int, Int, Int, Map<String, EnforcementMethod>) -> Unit,
    onUpdateSchedule: (FocusScheduleEntity) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var rulesTab by remember { mutableIntStateOf(0) }
    var showBreathingTest by remember { mutableStateOf(false) }
    var showAllTimePicker by remember { mutableStateOf(false) }
    var pendingUnlock by remember { mutableStateOf<Pair<AppRuleEntity, EnforcementMethod>?>(null) }
    var editingSchedule by remember { mutableStateOf<FocusScheduleEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. DEEP WORK SHIELD Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, glassBorderBrush(highlighted = true), RoundedCornerShape(24.dp))
        ) {
            CardDiffractionGlow(
                boosted = uiState.diffractionBoost,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DEEP WORK SHIELD",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = HabitsColors.Primary
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (uiState.focusRunning) HabitsColors.PrimaryContainer.copy(alpha = 0.7f)
                                else HabitsColors.SurfaceContainerHigh
                            )
                            .border(
                                1.dp,
                                if (uiState.focusRunning) HabitsColors.Primary else HabitsColors.ContourMuted,
                                CircleShape
                            )
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (uiState.focusRunning) "Active" else "Paused",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (uiState.focusRunning) HabitsColors.Primary else HabitsColors.OnSurfaceVariant
                        )
                    }
                }

                val secs = uiState.focusSecondsRemaining
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "%02d:%02d".format(secs / 60L, secs % 60L),
                            style = MaterialTheme.typography.displayLarge,
                            color = HabitsColors.OnSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(25, 45, 90).forEach { mins ->
                                val activePreset = ((secs + 30L) / 60L).toInt() == mins
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (activePreset) HabitsColors.InverseSurface
                                            else HabitsColors.SurfaceContainerHigh.copy(alpha = 0.75f)
                                        )
                                        .border(
                                            1.dp,
                                            if (activePreset) HabitsColors.Contour else Color.White.copy(alpha = 0.10f),
                                            CircleShape
                                        )
                                        .clickable { onSetFocusDuration(mins) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${mins}m",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (activePreset) HabitsColors.InverseOnSurface else HabitsColors.OnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    val ringFraction = (secs.toFloat() / (90f * 60f)).coerceIn(0.05f, 1f)
                    Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sw = 6.dp.toPx()
                            drawArc(
                                color = HabitsColors.SurfaceContainerHigh,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(HabitsColors.Primary, HabitsColors.DiffractCyan, HabitsColors.Primary)
                                ),
                                startAngle = -90f,
                                sweepAngle = ringFraction * 360f,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(secs / 60L).coerceAtLeast(1)}m",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HabitsColors.OnSurface
                        )
                    }
                }

                Text(
                    text = if (uiState.focusRunning) {
                        "Focus Mode active · All device notifications paused and social apps show a warning."
                    } else {
                        "Resume Focus to pause all device notifications and warn before opening social apps."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = HabitsColors.OnSurfaceVariant
                )

                Button(
                    onClick = onToggleFocus,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HabitsColors.InverseSurface,
                        contentColor = HabitsColors.InverseOnSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (uiState.focusRunning) "Pause Focus" else "Resume Focus",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // 2. Rules & Schedules Header + Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rules & Schedules",
                style = MaterialTheme.typography.titleMedium,
                color = HabitsColors.OnSurface
            )
            Text(
                text = "${uiState.rules.size} All-Time · ${uiState.schedules.size} Scheduled",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = HabitsColors.OnSurfaceVariant
            )
        }

        LiquidSegmentedTabs(
            tabs = listOf("All-Time", "Scheduled"),
            selectedIndex = rulesTab,
            onSelect = { rulesTab = it }
        )

        AnimatedContent(
            targetState = rulesTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "limitsTab"
        ) { tab ->
            if (tab == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { showAllTimePicker = true },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = HabitsColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Select Device Apps", color = HabitsColors.OnSurface)
                    }

                    val todayMap = uiState.dashboard?.appUsageTodayMap.orEmpty()
                    uiState.rules.forEach { rule ->
                        val usedMins = ((todayMap[rule.packageName]?.foregroundMs ?: 0L) / 60_000L).toInt()
                        AllTimeRuleCard(
                            rule = rule,
                            usedMinutesToday = usedMins,
                            onAdjustLimit = { delta -> onAdjustRuleLimit(rule, delta) },
                            onToggleEnabled = { enabled -> onToggleRuleEnabled(rule, enabled) },
                            onSelectMethod = { targetMethod ->
                                if (rule.method == EnforcementMethod.TURN_OFF && targetMethod != EnforcementMethod.TURN_OFF) {
                                    pendingUnlock = rule to targetMethod
                                } else {
                                    onSetRuleMethod(rule, targetMethod)
                                }
                            },
                            onCycleNotifSeverity = { onCycleNotifSeverity(rule) }
                        )
                    }
                }
            } else {
                ScheduledLimitsPanel(
                    uiState = uiState,
                    onAddCustomSchedule = onAddCustomSchedule,
                    onToggleSchedule = onToggleSchedule,
                    onEditSchedule = { editingSchedule = it }
                )
            }
        }
    }

    if (showBreathingTest) {
        BreathingFrictionModal(
            appName = "Instagram",
            subtitle = "Take a deep breath before opening Instagram. Mindful pause preview.",
            onStayFocused = { showBreathingTest = false },
            onOpenFiveMin = { showBreathingTest = false }
        )
    }

    if (showAllTimePicker) {
        DeviceAppsPickerModal(
            title = "Select Device Apps",
            installedApps = uiState.installedApps,
            selectedPackages = uiState.rules.map { it.packageName }.toSet(),
            onToggleApp = onToggleAllTimeApp,
            onDismiss = { showAllTimePicker = false }
        )
    }

    pendingUnlock?.let { (rule, targetMethod) ->
        HabitUnlockModal(
            appName = rule.appName,
            targetMethodLabel = targetMethod.label,
            onDismiss = { pendingUnlock = null },
            onVerified = {
                onSetRuleMethod(rule, targetMethod)
                pendingUnlock = null
            }
        )
    }

    editingSchedule?.let { sched ->
        ScheduleEditorModal(
            schedule = sched,
            installedApps = uiState.installedApps,
            rules = uiState.rules,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                onUpdateSchedule(updated)
                editingSchedule = null
            }
        )
    }
}

@Composable
private fun AllTimeRuleCard(
    rule: AppRuleEntity,
    usedMinutesToday: Int,
    onAdjustLimit: (Int) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMethod: (EnforcementMethod) -> Unit,
    onCycleNotifSeverity: () -> Unit
) {
    val isTurnedOff = rule.method == EnforcementMethod.TURN_OFF

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HabitsColors.SurfaceContainerLow)
            .then(
                if (isTurnedOff) Modifier.border(1.dp, HabitsColors.Error, RoundedCornerShape(20.dp))
                else Modifier.border(1.dp, glassBorderBrush(highlighted = false), RoundedCornerShape(20.dp))
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconBadge(packageName = rule.packageName, appName = rule.appName, size = 40.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = rule.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = HabitsColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTurnedOff) "Blocked 24/7 · Biometric lock active"
                    else "${usedMinutesToday}m today · ${rule.method.label}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = if (isTurnedOff) HabitsColors.Error else HabitsColors.OnSurfaceVariant
                )
            }
            HabitsSwitch(checked = rule.isEnabled, onCheckedChange = onToggleEnabled)
        }

        // Daily limit stepper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(HabitsColors.SurfaceContainer)
                .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(HabitsColors.SurfaceContainerHigh)
                    .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                    .clickable { onAdjustLimit(-5) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "-5m", tint = HabitsColors.OnSurface, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "${rule.dailyLimitMinutes}m / day",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HabitsColors.OnSurface
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(HabitsColors.SurfaceContainerHigh)
                    .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                    .clickable { onAdjustLimit(5) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "+5m", tint = HabitsColors.OnSurface, modifier = Modifier.size(16.dp))
            }
        }

        // 4-mode pill selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EnforcementMethod.entries.forEach { m ->
                val active = rule.method == m
                val pillBg = when {
                    active && m == EnforcementMethod.TURN_OFF -> HabitsColors.ErrorContainer
                    active -> HabitsColors.InverseSurface
                    else -> HabitsColors.SurfaceContainer
                }
                val pillText = when {
                    active && m == EnforcementMethod.TURN_OFF -> HabitsColors.OnErrorContainer
                    active -> HabitsColors.InverseOnSurface
                    else -> HabitsColors.OnSurfaceVariant
                }
                val pillBorder = when {
                    active && m == EnforcementMethod.TURN_OFF -> HabitsColors.Error
                    active -> HabitsColors.Contour
                    else -> HabitsColors.ContourMuted
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidStretchPress()
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.dp, pillBorder, CircleShape)
                        .clickable { onSelectMethod(m) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = m.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = pillText,
                        maxLines = 1
                    )
                }
            }
        }

        // Severity-aware notification blocker status chip
        val notifStatusText = when (rule.notifSeverity) {
            NotificationSeverity.AUTO -> when (rule.method) {
                EnforcementMethod.TURN_OFF, EnforcementMethod.HARD_BLOCK -> "Notifs: Blocked Always (Strict)"
                EnforcementMethod.SCHEDULE -> "Notifs: Blocked in Schedule"
                EnforcementMethod.FRICTION -> "Notifs: Blocked After Limit"
            }
            NotificationSeverity.BLOCK_ALL -> "Notifs: Blocked Always (Custom)"
            NotificationSeverity.LOCKED_ONLY -> "Notifs: Blocked When Locked"
            NotificationSeverity.ALLOW -> "Notifs: Allowed"
        }
        val notifBlocking = rule.isEnabled && rule.notifSeverity != NotificationSeverity.ALLOW
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (notifBlocking) HabitsColors.SurfaceContainer else HabitsColors.SurfaceContainerHigh
                )
                .border(
                    1.dp,
                    if (notifBlocking) HabitsColors.Primary.copy(alpha = 0.45f) else HabitsColors.ContourMuted,
                    RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onCycleNotifSeverity)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = notifStatusText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = if (notifBlocking) HabitsColors.Primary else HabitsColors.OnSurfaceVariant
            )
            Text(
                text = "Tap to change",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = HabitsColors.OnSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ScheduledLimitsPanel(
    uiState: HabitsUiState,
    onAddCustomSchedule: (String, Int, Int, Int, Map<String, EnforcementMethod>) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onEditSchedule: (FocusScheduleEntity) -> Unit
) {
    var windowName by remember { mutableStateOf("Custom Focus") }
    var startMin by remember { mutableIntStateOf(14 * 60) }
    var endMin by remember { mutableIntStateOf(17 * 60) }
    var daysMask by remember { mutableIntStateOf(0b0011111) } // Mon-Fri
    val selectedApps = remember { mutableStateMapOf<String, EnforcementMethod>() }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var chipMethodApp by remember { mutableStateOf<String?>(null) }

    val allTimeBlockedPkgs = remember(uiState.rules) {
        uiState.rules.filter { it.isEnabled && it.method != EnforcementMethod.SCHEDULE }
            .map { it.packageName }
            .toSet()
    }
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Custom Time Window Builder
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "CREATE WINDOW",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = HabitsColors.Primary
            )
            Text(
                text = "Custom Time Window",
                style = MaterialTheme.typography.titleMedium,
                color = HabitsColors.OnSurface
            )

            OutlinedTextField(
                value = windowName,
                onValueChange = { windowName = it },
                singleLine = true,
                label = { Text("Window Name") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = HabitsColors.OnSurface,
                    unfocusedTextColor = HabitsColors.OnSurface,
                    focusedBorderColor = HabitsColors.Contour,
                    unfocusedBorderColor = HabitsColors.ContourMuted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Day pills M..S
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dayLetters.forEachIndexed { idx, letter ->
                    val bit = 1 shl idx
                    val active = (daysMask and bit) != 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (active) HabitsColors.InverseSurface else HabitsColors.SurfaceContainer)
                            .border(
                                1.dp,
                                if (active) HabitsColors.Contour else HabitsColors.ContourMuted,
                                CircleShape
                            )
                            .clickable { daysMask = daysMask xor bit },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) HabitsColors.InverseOnSurface else HabitsColors.OnSurfaceVariant
                        )
                    }
                }
            }

            // Start & End Time selectors
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeFieldButton(
                    label = "START",
                    minuteOfDay = startMin,
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f)
                )
                TimeFieldButton(
                    label = "END",
                    minuteOfDay = endMin,
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f)
                )
            }

            // + Select Apps button + chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap/hold chip for method",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = HabitsColors.OnSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showAppPicker = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = HabitsColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Select Apps", fontSize = 12.sp, color = HabitsColors.OnSurface)
                }
            }

            if (selectedApps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedApps.forEach { (pkg, method) ->
                        val appLabel = uiState.installedApps.firstOrNull { it.packageName == pkg }?.appName
                            ?: pkg.substringAfterLast('.')
                        val blockedAllTime = pkg in allTimeBlockedPkgs
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (method == EnforcementMethod.TURN_OFF) HabitsColors.ErrorContainer
                                    else HabitsColors.SurfaceContainerHigh
                                )
                                .border(
                                    1.dp,
                                    if (blockedAllTime) HabitsColors.ContourMuted else HabitsColors.Contour,
                                    CircleShape
                                )
                                .alpha(if (blockedAllTime) 0.55f else 1f)
                                .combinedClickable(
                                    enabled = !blockedAllTime,
                                    onClick = { chipMethodApp = pkg },
                                    onLongClick = { chipMethodApp = pkg }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (blockedAllTime) "$appLabel (All-Time)" else "$appLabel · ${method.shortLabel}",
                                fontSize = 11.sp,
                                color = if (method == EnforcementMethod.TURN_OFF) HabitsColors.OnErrorContainer else HabitsColors.OnSurface
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val cleanName = windowName.trim().ifEmpty { "Custom Focus" }
                    val fallbackApps = if (selectedApps.isEmpty()) {
                        uiState.rules.take(2).associate { it.packageName to EnforcementMethod.HARD_BLOCK }
                    } else selectedApps.toMap()
                    onAddCustomSchedule(cleanName, startMin, endMin, daysMask.coerceAtLeast(1), fallbackApps)
                    selectedApps.clear()
                    windowName = "Custom Focus"
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HabitsColors.InverseSurface,
                    contentColor = HabitsColors.InverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add Custom Window", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Saved Scheduled Windows
        Text(
            text = "Saved Scheduled Windows",
            style = MaterialTheme.typography.titleMedium,
            color = HabitsColors.OnSurface
        )

        uiState.schedules.forEach { sched ->
            val methodsMap = RuleEvaluator.parseAppMethods(sched.appMethodsSerialized)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(HabitsColors.SurfaceContainerLow)
                    .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(20.dp))
                    .clickable { onEditSchedule(sched) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HabitsColors.SurfaceContainerHigh)
                        .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = HabitsColors.Primary)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = sched.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = HabitsColors.OnSurface
                    )
                    Text(
                        text = "${formatMinuteOfDay(sched.startMinuteOfDay)} – ${formatMinuteOfDay(sched.endMinuteOfDay)} · ${methodsMap.size} apps · Tap to edit",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = HabitsColors.OnSurfaceVariant
                    )
                }

                HabitsSwitch(
                    checked = sched.isEnabled,
                    onCheckedChange = { onToggleSchedule(sched.id, it) }
                )
            }
        }
    }

    if (showStartPicker) {
        MaterialTimePickerModal(
            title = "Start Time",
            initialMinute = startMin,
            onDismiss = { showStartPicker = false },
            onConfirm = {
                startMin = it
                showStartPicker = false
            }
        )
    }

    if (showEndPicker) {
        MaterialTimePickerModal(
            title = "End Time",
            initialMinute = endMin,
            onDismiss = { showEndPicker = false },
            onConfirm = {
                endMin = it
                showEndPicker = false
            }
        )
    }

    if (showAppPicker) {
        DeviceAppsPickerModal(
            title = "Select Window Apps",
            installedApps = uiState.installedApps,
            selectedPackages = selectedApps.keys,
            onToggleApp = { app ->
                if (selectedApps.containsKey(app.packageName)) selectedApps.remove(app.packageName)
                else selectedApps[app.packageName] = EnforcementMethod.HARD_BLOCK
            },
            onDismiss = { showAppPicker = false }
        )
    }

    chipMethodApp?.let { pkg ->
        val name = uiState.installedApps.firstOrNull { it.packageName == pkg }?.appName ?: pkg
        ScheduleMethodDialog(
            appName = name,
            current = selectedApps[pkg] ?: EnforcementMethod.HARD_BLOCK,
            onDismiss = { chipMethodApp = null },
            onSelect = { m ->
                selectedApps[pkg] = m
                chipMethodApp = null
            }
        )
    }
}

@Composable
private fun TimeFieldButton(
    label: String,
    minuteOfDay: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(HabitsColors.SurfaceContainer)
            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = HabitsColors.OnSurfaceVariant)
        Text(formatMinuteOfDay(minuteOfDay), style = MaterialTheme.typography.titleMedium, color = HabitsColors.OnSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialTimePickerModal(
    title: String,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60).coerceIn(0, 23),
        initialMinute = (initialMinute % 60).coerceIn(0, 59),
        is24Hour = true
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
            TimePicker(state = state)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, shape = CircleShape, modifier = Modifier.weight(1f)) {
                    Text("Cancel", color = HabitsColors.OnSurface)
                }
                Button(
                    onClick = { onConfirm(state.hour * 60 + state.minute) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HabitsColors.InverseSurface,
                        contentColor = HabitsColors.InverseOnSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Set Time")
                }
            }
        }
    }
}

@Composable
private fun ScheduleMethodDialog(
    appName: String,
    current: EnforcementMethod,
    onDismiss: () -> Unit,
    onSelect: (EnforcementMethod) -> Unit
) {
    val options = listOf(EnforcementMethod.HARD_BLOCK, EnforcementMethod.FRICTION, EnforcementMethod.TURN_OFF)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("SCHEDULED ENFORCEMENT", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
            Text(appName, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
            options.forEach { method ->
                val active = current == method
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) HabitsColors.SurfaceContainerHigh else HabitsColors.SurfaceContainer)
                        .border(1.dp, if (active) HabitsColors.Contour else HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
                        .clickable { onSelect(method) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(method.label, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
                    if (active) Text("Selected", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
                }
            }
        }
    }
}

@Composable
private fun DeviceAppsPickerModal(
    title: String,
    installedApps: List<InstalledApp>,
    selectedPackages: Set<String>,
    onToggleApp: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        val q = query.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 620.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HabitsColors.SurfaceContainer)
                        .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = HabitsColors.OnSurface, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search installed apps...") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = HabitsColors.OnSurface,
                    unfocusedTextColor = HabitsColors.OnSurface,
                    focusedBorderColor = HabitsColors.Contour,
                    unfocusedBorderColor = HabitsColors.ContourMuted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val added = app.packageName in selectedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HabitsColors.SurfaceContainer)
                            .border(1.dp, if (added) HabitsColors.Primary else HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
                            .clickable { onToggleApp(app) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppIconBadge(packageName = app.packageName, appName = app.appName, size = 36.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface, maxLines = 1)
                            Text(app.packageName, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = HabitsColors.OnSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (added) HabitsColors.InverseSurface else HabitsColors.SurfaceContainerHigh)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (added) "Added" else "Add",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (added) HabitsColors.InverseOnSurface else HabitsColors.OnSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleEditorModal(
    schedule: FocusScheduleEntity,
    installedApps: List<InstalledApp>,
    rules: List<AppRuleEntity>,
    onDismiss: () -> Unit,
    onSave: (FocusScheduleEntity) -> Unit
) {
    var startMin by remember { mutableIntStateOf(schedule.startMinuteOfDay) }
    var endMin by remember { mutableIntStateOf(schedule.endMinuteOfDay) }
    var daysMask by remember { mutableIntStateOf(schedule.daysMask) }
    val appMap = remember {
        mutableStateMapOf<String, EnforcementMethod>().apply {
            putAll(RuleEvaluator.parseAppMethods(schedule.appMethodsSerialized))
        }
    }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 620.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("EDIT SCHEDULE WINDOW", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
                    Text(schedule.name, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HabitsColors.SurfaceContainer)
                        .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = HabitsColors.OnSurface, modifier = Modifier.size(18.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayLetters.forEachIndexed { idx, letter ->
                    val bit = 1 shl idx
                    val active = (daysMask and bit) != 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (active) HabitsColors.InverseSurface else HabitsColors.SurfaceContainer)
                            .border(1.dp, if (active) HabitsColors.Contour else HabitsColors.ContourMuted, CircleShape)
                            .clickable { daysMask = daysMask xor bit },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (active) HabitsColors.InverseOnSurface else HabitsColors.OnSurfaceVariant
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeFieldButton("START", startMin, { showStartPicker = true }, Modifier.weight(1f))
                TimeFieldButton("END", endMin, { showEndPicker = true }, Modifier.weight(1f))
            }

            HorizontalDivider(color = HabitsColors.ContourMuted)
            Text("APPS IN WINDOW (ON = ALLOWED, OFF = BLOCKED)", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = HabitsColors.OnSurfaceVariant)

            val candidatePkgs = remember(appMap.keys.toList(), rules) {
                (appMap.keys + rules.map { it.packageName }).distinct()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                candidatePkgs.forEach { pkg ->
                    val appName = rules.firstOrNull { it.packageName == pkg }?.appName
                        ?: installedApps.firstOrNull { it.packageName == pkg }?.appName
                        ?: pkg.substringAfterLast('.')
                    val currentMethod = appMap[pkg]
                    val isTurnedOff = currentMethod == EnforcementMethod.TURN_OFF
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HabitsColors.SurfaceContainer)
                            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(appName, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
                            Text(
                                text = when (currentMethod) {
                                    null -> "Allowed (Excluded)"
                                    EnforcementMethod.TURN_OFF -> "Blocked during window"
                                    else -> currentMethod.label
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = if (isTurnedOff) HabitsColors.Error else HabitsColors.OnSurfaceVariant
                            )
                        }
                        HabitsSwitch(
                            checked = currentMethod != null,
                            onCheckedChange = { included ->
                                if (included) appMap[pkg] = EnforcementMethod.HARD_BLOCK
                                else appMap.remove(pkg)
                            }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSave(
                        schedule.copy(
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            daysMask = daysMask.coerceAtLeast(1),
                            appMethodsSerialized = RuleEvaluator.serializeAppMethods(appMap)
                        )
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HabitsColors.InverseSurface,
                    contentColor = HabitsColors.InverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Changes", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showStartPicker) {
        MaterialTimePickerModal("Start Time", startMin, { showStartPicker = false }) {
            startMin = it
            showStartPicker = false
        }
    }
    if (showEndPicker) {
        MaterialTimePickerModal("End Time", endMin, { showEndPicker = false }) {
            endMin = it
            showEndPicker = false
        }
    }
}

private fun formatMinuteOfDay(minuteOfDay: Int): String =
    "%02d:%02d".format((minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59))
