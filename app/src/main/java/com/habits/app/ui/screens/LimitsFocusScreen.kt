package com.habits.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.local.NotificationSeverity
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.usage.InstalledApp
import com.habits.app.ui.components.AppIconBadge
import com.habits.app.ui.components.AppleHairlineDivider
import com.habits.app.ui.components.AppleInsetGroupedSection
import com.habits.app.ui.components.HabitUnlockModal
import com.habits.app.ui.components.HabitsRollingNumber
import com.habits.app.ui.components.HabitsSwitch
import com.habits.app.ui.components.LiquidGlassChip
import com.habits.app.ui.components.LiquidGlassCloseButton
import com.habits.app.ui.components.LiquidGlassDialogCard
import com.habits.app.ui.components.LiquidGlassIconButton
import com.habits.app.ui.components.LiquidGlassPillButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.LiquidSegmentedTabs
import com.habits.app.ui.components.LocalReducedMotion
import com.habits.app.ui.components.WeekdaySelectorRow
import com.habits.app.ui.components.appleTactilePress
import com.habits.app.ui.components.liquidGlassInteractive
import com.habits.app.ui.components.rememberHabitsHaptics
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.HabitsUiState
import kotlinx.coroutines.flow.StateFlow

private val BUILTIN_SCHEDULE_NAMES = setOf("Morning Focus", "Night Focus")

private fun FocusScheduleEntity.hasStrictBlockMethod(): Boolean =
    RuleEvaluator.parseAppMethods(appMethodsSerialized).values.any { it == EnforcementMethod.TURN_OFF }

private sealed interface PendingRuleUnlock {
    val appName: String
    val targetLabel: String

    data class ChangeMethod(val rule: AppRuleEntity, val targetMethod: EnforcementMethod) : PendingRuleUnlock {
        override val appName: String get() = rule.appName
        override val targetLabel: String get() = targetMethod.label
    }

    data class DisableRule(val rule: AppRuleEntity) : PendingRuleUnlock {
        override val appName: String get() = rule.appName
        override val targetLabel: String get() = "Disabled"
    }

    data class RemoveAppRule(val app: InstalledApp) : PendingRuleUnlock {
        override val appName: String get() = app.appName
        override val targetLabel: String get() = "Removed from Limits"
    }

    data class DisableSchedule(val schedule: FocusScheduleEntity) : PendingRuleUnlock {
        override val appName: String get() = schedule.name
        override val targetLabel: String get() = "Pause Window"
    }

    data class DeleteSchedule(val schedule: FocusScheduleEntity) : PendingRuleUnlock {
        override val appName: String get() = schedule.name
        override val targetLabel: String get() = "Delete Focus Window"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LimitsFocusScreen(
    uiState: HabitsUiState,
    focusSecondsFlow: StateFlow<Long>,
    onToggleFocus: () -> Unit,
    onSetFocusDuration: (Int) -> Unit,
    onAdjustRuleLimit: (AppRuleEntity, Int) -> Unit,
    onToggleRuleEnabled: (AppRuleEntity, Boolean) -> Unit,
    onSetRuleMethod: (AppRuleEntity, EnforcementMethod) -> Unit,
    onCycleNotifSeverity: (AppRuleEntity) -> Unit,
    onToggleAllTimeApp: (InstalledApp) -> Unit,
    onAddCustomSchedule: (String, Int, Int, Int, Map<String, EnforcementMethod>) -> Unit,
    onUpdateSchedule: (FocusScheduleEntity) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    hasUnlockPin: () -> Boolean = { false },
    pinLockoutRemainingMs: () -> Long = { 0L },
    onSetUnlockPin: (String) -> Unit = {},
    onVerifyUnlockPin: (String) -> Boolean = { false },
    listState: LazyListState = rememberLazyListState(),
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 124.dp,
    modifier: Modifier = Modifier
) {
    var rulesTab by rememberSaveable { mutableIntStateOf(0) }
    var showAllTimePicker by rememberSaveable { mutableStateOf(false) }
    var pendingUnlock by remember { mutableStateOf<PendingRuleUnlock?>(null) }
    var editingScheduleId by rememberSaveable { mutableStateOf<Long?>(null) }
    var schedulePendingDelete by remember { mutableStateOf<FocusScheduleEntity?>(null) }
    val haptics = rememberHabitsHaptics()

    val todayMap = uiState.dashboard?.appUsageTodayMap.orEmpty()
    val editingSchedule = editingScheduleId?.let { id -> uiState.schedules.firstOrNull { it.id == id } }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topContentPadding + 8.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "deep_work_focus_card") {
            DeepWorkFocusCard(
                focusSecondsFlow = focusSecondsFlow,
                focusRunning = uiState.focusRunning,
                onToggleFocus = {
                    haptics.confirm()
                    onToggleFocus()
                },
                onSetFocusDuration = { mins ->
                    haptics.segmentTick()
                    onSetFocusDuration(mins)
                }
            )
        }

        item(key = "rules_schedules_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnSurfaceVariant
                    )
                }

                LiquidSegmentedTabs(
                    tabs = listOf("All-Time", "Scheduled"),
                    selectedIndex = rulesTab,
                    onSelect = { rulesTab = it }
                )
            }
        }

        if (rulesTab == 0) {
            item(key = "select_all_time_apps_btn") {
                LiquidGlassPillButton(
                    onClick = { showAllTimePicker = true },
                    tone = LiquidGlassTone.REGULAR,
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
            }

            if (uiState.rules.isEmpty()) {
                item(key = "all_time_empty_state") {
                    AppleInsetGroupedSection(cornerRadius = 20.dp) {
                        Text(
                            text = "No all-time app limits configured. Tap Select Device Apps above to add apps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(uiState.rules, key = { it.packageName }) { rule ->
                    val usedMins = ((todayMap[rule.packageName]?.foregroundMs ?: 0L) / 60_000L).toInt()
                    AllTimeRuleCard(
                        rule = rule,
                        usedMinutesToday = usedMins,
                        onAdjustLimit = { delta ->
                            haptics.segmentTick()
                            onAdjustRuleLimit(rule, delta)
                        },
                        onToggleEnabled = { enabled ->
                            if (rule.method == EnforcementMethod.TURN_OFF && rule.isEnabled && !enabled) {
                                pendingUnlock = PendingRuleUnlock.DisableRule(rule)
                            } else {
                                onToggleRuleEnabled(rule, enabled)
                            }
                        },
                        onSelectMethod = { targetMethod ->
                            if (rule.method == EnforcementMethod.TURN_OFF && targetMethod != EnforcementMethod.TURN_OFF) {
                                pendingUnlock = PendingRuleUnlock.ChangeMethod(rule, targetMethod)
                            } else {
                                haptics.segmentTick()
                                onSetRuleMethod(rule, targetMethod)
                            }
                        },
                        onCycleNotifSeverity = {
                            haptics.segmentTick()
                            onCycleNotifSeverity(rule)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        } else {
            item(key = "custom_window_creator") {
                CustomWindowCreatorCard(
                    installedApps = uiState.installedApps,
                    rules = uiState.rules,
                    onAddCustomSchedule = { name, start, end, mask, apps ->
                        haptics.confirm()
                        onAddCustomSchedule(name, start, end, mask, apps)
                    }
                )
            }

            item(key = "saved_windows_header") {
                Text(
                    text = "SAVED WINDOWS",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            if (uiState.schedules.isEmpty()) {
                item(key = "saved_windows_empty") {
                    AppleInsetGroupedSection(cornerRadius = 20.dp) {
                        Text(
                            text = "No saved focus windows yet. Create a custom window above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(uiState.schedules, key = { it.id }) { sched ->
                    ScheduleWindowCard(
                        schedule = sched,
                        onEdit = { editingScheduleId = sched.id },
                        onToggle = { enabled ->
                            if (!enabled && sched.isEnabled && sched.hasStrictBlockMethod()) {
                                pendingUnlock = PendingRuleUnlock.DisableSchedule(sched)
                            } else {
                                onToggleSchedule(sched.id, enabled)
                            }
                        },
                        onRequestDelete = {
                            haptics.segmentTick()
                            if (sched.isEnabled && sched.hasStrictBlockMethod()) {
                                pendingUnlock = PendingRuleUnlock.DeleteSchedule(sched)
                            } else {
                                schedulePendingDelete = sched
                            }
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }

    if (showAllTimePicker) {
        DeviceAppsPickerModal(
            title = "Select Device Apps",
            installedApps = uiState.installedApps,
            selectedPackages = uiState.rules.map { it.packageName }.toSet(),
            onToggleApp = { app ->
                val existing = uiState.rules.firstOrNull { it.packageName == app.packageName }
                if (existing != null && existing.isEnabled && existing.method == EnforcementMethod.TURN_OFF) {
                    pendingUnlock = PendingRuleUnlock.RemoveAppRule(app)
                } else {
                    haptics.segmentTick()
                    onToggleAllTimeApp(app)
                }
            },
            onDismiss = { showAllTimePicker = false }
        )
    }

    pendingUnlock?.let { action ->
        HabitUnlockModal(
            appName = action.appName,
            targetMethodLabel = action.targetLabel,
            hasUnlockPin = hasUnlockPin(),
            pinLockoutRemainingMs = pinLockoutRemainingMs,
            onSetPin = onSetUnlockPin,
            onVerifyPin = onVerifyUnlockPin,
            onDismiss = { pendingUnlock = null },
            onVerified = {
                when (action) {
                    is PendingRuleUnlock.ChangeMethod -> onSetRuleMethod(action.rule, action.targetMethod)
                    is PendingRuleUnlock.DisableRule -> onToggleRuleEnabled(action.rule, false)
                    is PendingRuleUnlock.RemoveAppRule -> onToggleAllTimeApp(action.app)
                    is PendingRuleUnlock.DisableSchedule -> onToggleSchedule(action.schedule.id, false)
                    is PendingRuleUnlock.DeleteSchedule -> schedulePendingDelete = action.schedule
                }
                pendingUnlock = null
            }
        )
    }

    editingSchedule?.let { sched ->
        ScheduleEditorModal(
            schedule = sched,
            installedApps = uiState.installedApps,
            rules = uiState.rules,
            hasUnlockPin = hasUnlockPin,
            pinLockoutRemainingMs = pinLockoutRemainingMs,
            onSetUnlockPin = onSetUnlockPin,
            onVerifyUnlockPin = onVerifyUnlockPin,
            onDismiss = { editingScheduleId = null },
            onSave = { updated ->
                haptics.confirm()
                onUpdateSchedule(updated)
                editingScheduleId = null
            },
            onRequestDelete = {
                haptics.segmentTick()
                editingScheduleId = null
                if (sched.isEnabled && sched.hasStrictBlockMethod()) {
                    pendingUnlock = PendingRuleUnlock.DeleteSchedule(sched)
                } else {
                    schedulePendingDelete = sched
                }
            }
        )
    }

    schedulePendingDelete?.let { sched ->
        DeleteScheduleConfirmDialog(
            scheduleName = sched.name,
            onDismiss = { schedulePendingDelete = null },
            onConfirmDelete = {
                haptics.confirm()
                onDeleteSchedule(sched.id)
                schedulePendingDelete = null
            }
        )
    }
}

@Composable
private fun DeepWorkFocusCard(
    focusSecondsFlow: StateFlow<Long>,
    focusRunning: Boolean,
    onToggleFocus: () -> Unit,
    onSetFocusDuration: (Int) -> Unit
) {
    val secs by focusSecondsFlow.collectAsStateWithLifecycle()
    var focusTargetMins by rememberSaveable {
        mutableIntStateOf(((secs + 30L) / 60L).toInt().coerceAtLeast(25))
    }
    val reducedMotion = LocalReducedMotion.current
    val denomSecs = (focusTargetMins.coerceAtLeast(5) * 60f).coerceAtLeast(secs.toFloat()).coerceAtLeast(1f)
    val rawRingFraction = (secs.toFloat() / denomSecs).coerceIn(0.03f, 1f)
    val animatedRingFraction by animateFloatAsState(
        targetValue = rawRingFraction,
        animationSpec = if (reducedMotion) tween(0) else tween(320),
        label = "focusDialProgress"
    )
    val sweepBrush = remember {
        Brush.sweepGradient(listOf(HabitsColors.Primary, HabitsColors.DiffractCyan, HabitsColors.Primary))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DEEP WORK SHIELD",
                style = MaterialTheme.typography.labelSmall,
                color = HabitsColors.Primary
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (focusRunning) HabitsColors.Primary.copy(alpha = 0.16f)
                        else Color.White.copy(alpha = 0.08f)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (focusRunning) "Active" else "Paused",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focusRunning) HabitsColors.Primary else HabitsColors.OnSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitsRollingNumber(
                    text = "%02d:%02d".format(secs / 60L, secs % 60L),
                    style = MaterialTheme.typography.displayLarge,
                    color = HabitsColors.OnSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 45, 90).forEach { mins ->
                        val activePreset = if (focusRunning) {
                            focusTargetMins == mins
                        } else {
                            ((secs + 30L) / 60L).toInt() == mins
                        }
                        LiquidGlassChip(
                            selected = activePreset,
                            onClick = {
                                focusTargetMins = mins
                                onSetFocusDuration(mins)
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                                .minimumInteractiveComponentSize()
                                .semantics {
                                    contentDescription = "$mins minute focus preset"
                                }
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Deep Work Focus countdown, ${secs / 60L} minutes ${secs % 60L} seconds remaining"
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 6.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = 0.10f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    rotate(degrees = -90f) {
                        drawArc(
                            brush = sweepBrush,
                            startAngle = 0f,
                            sweepAngle = animatedRingFraction * 360f,
                            useCenter = false,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "${((secs + 30L) / 60L).coerceAtLeast(1)}m",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = HabitsColors.OnSurface
                )
            }
        }

        Text(
            text = if (focusRunning) {
                "Focus active · Notifications paused and distracting apps intercepted."
            } else {
                "Start Focus to silence distractions and pause before opening social apps."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = HabitsColors.OnSurfaceVariant
        )

        LiquidGlassPillButton(
            onClick = onToggleFocus,
            tone = if (focusRunning) LiquidGlassTone.PRIMARY else LiquidGlassTone.PROMINENT,
            modifier = Modifier.fillMaxWidth()
        ) {
            val atFullPreset = secs >= (focusTargetMins * 60L - 5L)
            Text(
                text = when {
                    focusRunning -> "Pause Focus"
                    atFullPreset -> "Start Focus"
                    else -> "Resume Focus"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun AllTimeRuleCard(
    rule: AppRuleEntity,
    usedMinutesToday: Int,
    onAdjustLimit: (Int) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMethod: (EnforcementMethod) -> Unit,
    onCycleNotifSeverity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTurnedOff = rule.method == EnforcementMethod.TURN_OFF

    AppleInsetGroupedSection(
        cornerRadius = 22.dp,
        tintColor = if (isTurnedOff && rule.isEnabled) {
            HabitsColors.Error.copy(alpha = 0.08f)
        } else {
            HabitsColors.SurfaceContainerLow.copy(alpha = 0.88f)
        },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconBadge(packageName = rule.packageName, appName = rule.appName, size = 40.dp, decorative = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = rule.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = HabitsColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!rule.isEnabled) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Paused",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = HabitsColors.OnSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        !rule.isEnabled -> "Paused · ${usedMinutesToday}m today"
                        isTurnedOff -> "Blocked 24/7 · Biometric lock active"
                        else -> "${usedMinutesToday}m today · ${rule.method.label}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isTurnedOff && rule.isEnabled) HabitsColors.Error else HabitsColors.OnSurfaceVariant
                )
            }
            HabitsSwitch(
                checked = rule.isEnabled,
                onCheckedChange = onToggleEnabled,
                contentDescription = "Toggle ${rule.appName} limit"
            )
        }

        AppleHairlineDivider(startIndent = 14.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Daily allowance",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = HabitsColors.OnSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Decrease ${rule.appName} daily allowance by 5 minutes",
                    onClick = { onAdjustLimit(-5) },
                    size = 40.dp,
                    iconSize = 18.dp,
                    tone = LiquidGlassTone.REGULAR,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                Text(
                    text = "${rule.dailyLimitMinutes}m",
                    style = MaterialTheme.typography.labelLarge,
                    color = HabitsColors.OnSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Increase ${rule.appName} daily allowance by 5 minutes",
                    onClick = { onAdjustLimit(5) },
                    size = 40.dp,
                    iconSize = 18.dp,
                    tone = LiquidGlassTone.REGULAR,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.055f))
                .border(0.6.dp, HabitsColors.Separator, RoundedCornerShape(12.dp))
                .padding(3.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            EnforcementMethod.entries.forEach { m ->
                val active = rule.method == m
                val isDanger = m == EnforcementMethod.TURN_OFF
                val bgColor by animateColorAsState(
                    targetValue = when {
                        active && isDanger -> HabitsColors.Error.copy(alpha = 0.24f)
                        active -> Color.White.copy(alpha = 0.14f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(140),
                    label = "ruleModeBg"
                )
                val textColor by animateColorAsState(
                    targetValue = when {
                        active && isDanger -> HabitsColors.OnErrorContainer
                        active -> Color.White
                        else -> HabitsColors.OnSurfaceVariant
                    },
                    animationSpec = tween(140),
                    label = "ruleModeFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bgColor)
                        .appleTactilePress(onClick = { onSelectMethod(m) }, pressScale = 0.94f)
                        .semantics {
                            selected = active
                            role = Role.Tab
                            contentDescription = "${m.label} enforcement for ${rule.appName}"
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = m.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AppleHairlineDivider(startIndent = 14.dp)

        val notifStatusText = when (rule.notifSeverity) {
            NotificationSeverity.AUTO -> when (rule.method) {
                EnforcementMethod.TURN_OFF, EnforcementMethod.HARD_BLOCK -> "Blocked Always (Strict)"
                EnforcementMethod.SCHEDULE -> "Blocked in Schedule"
                EnforcementMethod.FRICTION -> "Blocked After Limit"
            }
            NotificationSeverity.BLOCK_ALL -> "Blocked Always (Custom)"
            NotificationSeverity.LOCKED_ONLY -> "Blocked When Locked"
            NotificationSeverity.ALLOW -> "Allowed"
        }
        val notifBlocking = rule.isEnabled && rule.notifSeverity != NotificationSeverity.ALLOW
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .appleTactilePress(
                    onClick = onCycleNotifSeverity,
                    pressScale = 0.985f
                )
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Notifications policy for ${rule.appName}: $notifStatusText. Double tap to cycle."
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Notifications",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = HabitsColors.OnSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = notifStatusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (notifBlocking) HabitsColors.Primary else HabitsColors.OnSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = HabitsColors.Outline,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ScheduleWindowCard(
    schedule: FocusScheduleEntity,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val methodsMap = RuleEvaluator.parseAppMethods(schedule.appMethodsSerialized)
    val isCustom = schedule.name !in BUILTIN_SCHEDULE_NAMES
    val overnight = schedule.endMinuteOfDay < schedule.startMinuteOfDay
    val daySummary = formatDaysSummary(schedule.daysMask)

    AppleInsetGroupedSection(cornerRadius = 20.dp, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .appleTactilePress(onClick = onEdit, pressScale = 0.985f)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Edit ${schedule.name}, $daySummary, ${formatMinuteOfDay(schedule.startMinuteOfDay)} to ${formatMinuteOfDay(schedule.endMinuteOfDay)}, ${methodsMap.size} apps"
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(HabitsColors.Primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = HabitsColors.Primary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = schedule.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = HabitsColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (overnight) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(HabitsColors.DiffractCyan.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Next day",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = HabitsColors.DiffractCyan
                            )
                        }
                    }
                }
                Text(
                    text = "$daySummary · ${formatMinuteOfDay(schedule.startMinuteOfDay)} – ${formatMinuteOfDay(schedule.endMinuteOfDay)} · ${methodsMap.size} apps",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isCustom) {
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${schedule.name}",
                        tint = HabitsColors.Error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HabitsSwitch(
                checked = schedule.isEnabled,
                onCheckedChange = onToggle,
                contentDescription = "Toggle ${schedule.name}"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun CustomWindowCreatorCard(
    installedApps: List<InstalledApp>,
    rules: List<AppRuleEntity>,
    onAddCustomSchedule: (String, Int, Int, Int, Map<String, EnforcementMethod>) -> Unit
) {
    var windowName by rememberSaveable { mutableStateOf("Custom Focus") }
    var startMin by rememberSaveable { mutableIntStateOf(14 * 60) }
    var endMin by rememberSaveable { mutableIntStateOf(17 * 60) }
    var daysMask by rememberSaveable { mutableIntStateOf(0b0011111) }
    val selectedApps = remember { mutableStateMapOf<String, EnforcementMethod>() }

    var showStartPicker by rememberSaveable { mutableStateOf(false) }
    var showEndPicker by rememberSaveable { mutableStateOf(false) }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    var chipMethodApp by remember { mutableStateOf<String?>(null) }
    val haptics = rememberHabitsHaptics()

    val allTimeBlockedPkgs = remember(rules) {
        rules.filter { it.isEnabled && it.method != EnforcementMethod.SCHEDULE }
            .map { it.packageName }
            .toSet()
    }

    AppleInsetGroupedSection(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "CREATE WINDOW",
                style = MaterialTheme.typography.labelSmall,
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
                    focusedLabelColor = HabitsColors.Primary,
                    unfocusedLabelColor = HabitsColors.OnSurfaceVariant,
                    focusedBorderColor = HabitsColors.Contour,
                    unfocusedBorderColor = HabitsColors.ContourMuted,
                    cursorColor = HabitsColors.Primary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            WeekdaySelectorRow(
                daysMask = daysMask,
                onToggleDayBit = { bit -> daysMask = daysMask xor bit }
            )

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

            if (endMin < startMin) {
                Text(
                    text = "Overnight window · ends the next day at ${formatMinuteOfDay(endMin)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.DiffractCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap chip to change enforcement",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant
                )
                LiquidGlassPillButton(
                    onClick = { showAppPicker = true },
                    tone = LiquidGlassTone.REGULAR,
                    minHeight = 48.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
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
                    selectedApps.toList().forEach { (pkg, method) ->
                        val appLabel = installedApps.firstOrNull { it.packageName == pkg }?.appName
                            ?: pkg.substringAfterLast('.')
                        val blockedAllTime = pkg in allTimeBlockedPkgs
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (method == EnforcementMethod.TURN_OFF) HabitsColors.ErrorContainer
                                    else HabitsColors.SurfaceContainerHigh
                                )
                                .border(
                                    0.8.dp,
                                    if (blockedAllTime) HabitsColors.ContourMuted else HabitsColors.Contour,
                                    CircleShape
                                )
                                .alpha(if (blockedAllTime) 0.55f else 1f)
                                .combinedClickable(
                                    enabled = !blockedAllTime,
                                    onClick = { chipMethodApp = pkg },
                                    onLongClick = { chipMethodApp = pkg }
                                )
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (blockedAllTime) "$appLabel (All-Time)" else "$appLabel · ${method.shortLabel}",
                                fontSize = 11.sp,
                                color = if (method == EnforcementMethod.TURN_OFF) HabitsColors.OnErrorContainer else HabitsColors.OnSurface
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove $appLabel",
                                tint = HabitsColors.OnSurfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.segmentTick()
                                        selectedApps.remove(pkg)
                                    }
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }

            val cleanName = windowName.trim()
            val invalidReason = when {
                cleanName.isEmpty() -> "Enter a name for this custom window."
                startMin == endMin -> "Start and end times must be different."
                selectedApps.isEmpty() -> "Select at least 1 app above to create a window."
                daysMask == 0 -> "Choose at least 1 day of the week."
                else -> null
            }
            if (invalidReason != null) {
                Text(
                    text = invalidReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.OnSurfaceVariant
                )
            }

            LiquidGlassPillButton(
                onClick = {
                    onAddCustomSchedule(cleanName, startMin, endMin, daysMask.coerceAtLeast(1), selectedApps.toMap())
                    selectedApps.clear()
                    windowName = "Custom Focus"
                },
                enabled = invalidReason == null,
                tone = LiquidGlassTone.PROMINENT,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add Custom Window", style = MaterialTheme.typography.labelLarge)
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
            installedApps = installedApps,
            selectedPackages = selectedApps.keys,
            onToggleApp = { app ->
                haptics.segmentTick()
                if (selectedApps.containsKey(app.packageName)) selectedApps.remove(app.packageName)
                else selectedApps[app.packageName] = EnforcementMethod.HARD_BLOCK
            },
            onDismiss = { showAppPicker = false }
        )
    }

    chipMethodApp?.let { pkg ->
        val name = installedApps.firstOrNull { it.packageName == pkg }?.appName ?: pkg
        ScheduleMethodDialog(
            appName = name,
            current = selectedApps[pkg] ?: EnforcementMethod.HARD_BLOCK,
            onDismiss = { chipMethodApp = null },
            onSelect = { m ->
                haptics.segmentTick()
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
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.6.dp, HabitsColors.Separator, RoundedCornerShape(12.dp))
            .appleTactilePress(onClick = onClick, pressScale = 0.96f)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$label time ${formatMinuteOfDay(minuteOfDay)}"
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = HabitsColors.OnSurfaceVariant)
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
    val haptics = rememberHabitsHaptics()
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60).coerceIn(0, 23),
        initialMinute = (initialMinute % 60).coerceIn(0, 59),
        is24Hour = true
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .imePadding()
                .padding(20.dp)
                .heightIn(max = 580.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = HabitsColors.SurfaceContainerHighest,
                        clockDialSelectedContentColor = HabitsColors.OnPrimary,
                        clockDialUnselectedContentColor = HabitsColors.OnSurface,
                        selectorColor = HabitsColors.Primary,
                        containerColor = HabitsColors.SurfaceContainerHigh,
                        periodSelectorBorderColor = HabitsColors.Separator,
                        periodSelectorSelectedContainerColor = HabitsColors.PrimaryContainer,
                        periodSelectorUnselectedContainerColor = Color.Transparent,
                        periodSelectorSelectedContentColor = HabitsColors.OnPrimaryContainer,
                        periodSelectorUnselectedContentColor = HabitsColors.OnSurfaceVariant,
                        timeSelectorSelectedContainerColor = HabitsColors.PrimaryContainer,
                        timeSelectorUnselectedContainerColor = HabitsColors.SurfaceContainerHighest,
                        timeSelectorSelectedContentColor = HabitsColors.OnPrimaryContainer,
                        timeSelectorUnselectedContentColor = HabitsColors.OnSurface
                    )
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassPillButton(onClick = onDismiss, tone = LiquidGlassTone.REGULAR, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                LiquidGlassPillButton(
                    onClick = {
                        haptics.confirm()
                        onConfirm(state.hour * 60 + state.minute)
                    },
                    tone = LiquidGlassTone.PROMINENT,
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
        LiquidGlassDialogCard(
            modifier = Modifier.heightIn(max = 540.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("SCHEDULED ENFORCEMENT", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                Text(appName, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                options.forEach { method ->
                    val active = current == method
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .liquidGlassInteractive(
                                onClick = { onSelect(method) },
                                shape = RoundedCornerShape(14.dp),
                                cornerRadiusDp = 14.dp,
                                tone = if (active) LiquidGlassTone.PRIMARY else LiquidGlassTone.REGULAR,
                                pressScale = 0.98f
                            )
                            .semantics(mergeDescendants = true) {
                                selected = active
                                role = Role.RadioButton
                            }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(method.label, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
                        if (active) Text("Selected", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                    }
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
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    var savedIndexBeforeSearch by rememberSaveable { mutableIntStateOf(0) }
    var savedOffsetBeforeSearch by rememberSaveable { mutableIntStateOf(0) }
    var wasSearching by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(installedApps, query) {
        val q = query.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    LaunchedEffect(query.trim().isNotEmpty()) {
        val searching = query.trim().isNotEmpty()
        if (searching && !wasSearching) {
            savedIndexBeforeSearch = listState.firstVisibleItemIndex
            savedOffsetBeforeSearch = listState.firstVisibleItemScrollOffset
            wasSearching = true
        } else if (!searching && wasSearching) {
            wasSearching = false
            if (filtered.isNotEmpty()) {
                val safeIdx = savedIndexBeforeSearch.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))
                listState.scrollToItem(safeIdx, savedOffsetBeforeSearch.coerceAtLeast(0))
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .imePadding()
                .padding(16.dp)
                .heightIn(max = 620.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                LiquidGlassCloseButton(onClick = onDismiss, size = 36.dp)
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search installed apps...", color = HabitsColors.OnSurfaceVariant) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = HabitsColors.OnSurfaceVariant)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = HabitsColors.OnSurface,
                    unfocusedTextColor = HabitsColors.OnSurface,
                    focusedBorderColor = HabitsColors.Contour,
                    unfocusedBorderColor = HabitsColors.ContourMuted,
                    cursorColor = HabitsColors.Primary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    item(key = "apps_picker_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (installedApps.isEmpty()) "No launcher apps found." else "No apps matching \"$query\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HabitsColors.OnSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.packageName }) { app ->
                        val isPaymentProtected = RuleEvaluator.isPaymentOrBankingApp(app.packageName)
                        val added = !isPaymentProtected && app.packageName in selectedPackages
                        val rowBg = when {
                            isPaymentProtected -> Color.White.copy(alpha = 0.03f)
                            added -> HabitsColors.Primary.copy(alpha = 0.14f)
                            else -> Color.White.copy(alpha = 0.055f)
                        }
                        val rowBorder = when {
                            isPaymentProtected -> HabitsColors.Separator.copy(alpha = 0.45f)
                            added -> HabitsColors.Primary.copy(alpha = 0.45f)
                            else -> HabitsColors.Separator
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(rowBg)
                                .border(0.75.dp, rowBorder, RoundedCornerShape(16.dp))
                                .alpha(if (isPaymentProtected) 0.65f else 1f)
                                .then(
                                    if (!isPaymentProtected) {
                                        Modifier
                                            .appleTactilePress(onClick = { onToggleApp(app) }, pressScale = 0.985f)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Checkbox
                                                selected = added
                                            }
                                    } else {
                                        Modifier.semantics(mergeDescendants = true) {
                                            contentDescription = "${app.appName}, Banking or UPI app, always allowed"
                                        }
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIconBadge(packageName = app.packageName, appName = app.appName, size = 36.dp, decorative = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HabitsColors.OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPaymentProtected) "Banking / UPI app · Always allowed" else app.packageName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = HabitsColors.OnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isPaymentProtected -> Color.White.copy(alpha = 0.08f)
                                            added -> Color.White.copy(alpha = 0.94f)
                                            else -> Color.White.copy(alpha = 0.10f)
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = when {
                                        isPaymentProtected -> "Safe"
                                        added -> "Added"
                                        else -> "Add"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (added) HabitsColors.InverseOnSurface else HabitsColors.OnSurface
                                )
                            }
                        }
                    }
                }
            }

            LiquidGlassPillButton(
                onClick = onDismiss,
                tone = LiquidGlassTone.PROMINENT,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ScheduleEditorModal(
    schedule: FocusScheduleEntity,
    installedApps: List<InstalledApp>,
    rules: List<AppRuleEntity>,
    hasUnlockPin: () -> Boolean,
    pinLockoutRemainingMs: () -> Long,
    onSetUnlockPin: (String) -> Unit,
    onVerifyUnlockPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (FocusScheduleEntity) -> Unit,
    onRequestDelete: () -> Unit
) {
    var scheduleName by rememberSaveable(schedule.id) { mutableStateOf(schedule.name) }
    var startMin by rememberSaveable(schedule.id) { mutableIntStateOf(schedule.startMinuteOfDay) }
    var endMin by rememberSaveable(schedule.id) { mutableIntStateOf(schedule.endMinuteOfDay) }
    var daysMask by rememberSaveable(schedule.id) { mutableIntStateOf(schedule.daysMask) }

    val savedMethods = remember(schedule.id, schedule.appMethodsSerialized) {
        RuleEvaluator.parseAppMethods(schedule.appMethodsSerialized)
    }
    var appMapState by rememberSaveable(schedule.id) { mutableStateOf(schedule.appMethodsSerialized) }
    val appMap = remember(appMapState) { RuleEvaluator.parseAppMethods(appMapState).toMutableMap() }
    var candidatesSerialized by rememberSaveable(schedule.id) {
        mutableStateOf((savedMethods.keys + rules.map { it.packageName }).distinct().joinToString("|"))
    }
    val candidatePkgs = remember(candidatesSerialized) {
        if (candidatesSerialized.isBlank()) emptyList() else candidatesSerialized.split("|").distinct()
    }
    fun updateAppMap(mutator: (MutableMap<String, EnforcementMethod>) -> Unit) {
        val copy = appMap.toMutableMap()
        mutator(copy)
        appMapState = RuleEvaluator.serializeAppMethods(copy)
    }
    fun prependCandidate(pkg: String) {
        if (pkg !in candidatePkgs) {
            candidatesSerialized = (listOf(pkg) + candidatePkgs).joinToString("|")
        }
    }

    var pendingProtectedAction by remember { mutableStateOf<Pair<String, EnforcementMethod?>?>(null) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showAppsPicker by remember { mutableStateOf(false) }
    val appListState = rememberLazyListState()
    val haptics = rememberHabitsHaptics()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .imePadding()
                .padding(16.dp)
                .heightIn(max = 660.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("EDIT SCHEDULE WINDOW", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                    Text(
                        text = scheduleName.ifBlank { schedule.name },
                        style = MaterialTheme.typography.headlineMedium,
                        color = HabitsColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LiquidGlassCloseButton(onClick = onDismiss, size = 36.dp)
            }

            OutlinedTextField(
                value = scheduleName,
                onValueChange = { scheduleName = it },
                singleLine = true,
                label = { Text("Window Name") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = HabitsColors.OnSurface,
                    unfocusedTextColor = HabitsColors.OnSurface,
                    focusedLabelColor = HabitsColors.Primary,
                    unfocusedLabelColor = HabitsColors.OnSurfaceVariant,
                    focusedBorderColor = HabitsColors.Contour,
                    unfocusedBorderColor = HabitsColors.ContourMuted,
                    cursorColor = HabitsColors.Primary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            WeekdaySelectorRow(
                daysMask = daysMask,
                onToggleDayBit = { bit -> daysMask = daysMask xor bit }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeFieldButton("START", startMin, { showStartPicker = true }, Modifier.weight(1f))
                TimeFieldButton("END", endMin, { showEndPicker = true }, Modifier.weight(1f))
            }

            if (endMin < startMin) {
                Text(
                    text = "Overnight schedule · ends next day at ${formatMinuteOfDay(endMin)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.DiffractCyan
                )
            } else if (endMin == startMin) {
                Text(
                    text = "Start and end times must be different.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.Error
                )
            }

            HorizontalDivider(color = HabitsColors.ContourMuted)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "APPS IN WINDOW (${appMap.size} ACTIVE)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HabitsColors.OnSurfaceVariant
                )
                LiquidGlassPillButton(
                    onClick = { showAppsPicker = true },
                    tone = LiquidGlassTone.REGULAR,
                    minHeight = 48.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = HabitsColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add / Remove Apps", fontSize = 12.sp, color = HabitsColors.OnSurface)
                }
            }

            LazyColumn(
                state = appListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (candidatePkgs.isEmpty()) {
                    item(key = "schedule_editor_no_apps") {
                        Text(
                            text = "No apps in this schedule yet. Tap Add / Remove Apps above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(candidatePkgs, key = { it }) { pkg ->
                        val appName = rules.firstOrNull { it.packageName == pkg }?.appName
                            ?: installedApps.firstOrNull { it.packageName == pkg }?.appName
                            ?: pkg.substringAfterLast('.')
                        val currentMethod = appMap[pkg]
                        val isTurnedOff = currentMethod == EnforcementMethod.TURN_OFF
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isTurnedOff) HabitsColors.Error.copy(alpha = 0.12f)
                                    else Color.White.copy(alpha = 0.055f)
                                )
                                .border(
                                    0.75.dp,
                                    if (isTurnedOff) HabitsColors.Error.copy(alpha = 0.45f) else HabitsColors.Separator,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AppIconBadge(packageName = pkg, appName = appName, size = 32.dp, decorative = true)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = HabitsColors.OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when (currentMethod) {
                                                null -> "Excluded (Allowed)"
                                                EnforcementMethod.TURN_OFF -> "Blocked during window"
                                                else -> currentMethod.label
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (isTurnedOff) HabitsColors.Error else HabitsColors.OnSurfaceVariant
                                        )
                                    }
                                }
                                HabitsSwitch(
                                    checked = currentMethod != null,
                                    onCheckedChange = { included ->
                                        if (included) {
                                            updateAppMap { it[pkg] = savedMethods[pkg] ?: EnforcementMethod.HARD_BLOCK }
                                        } else if (schedule.isEnabled && savedMethods[pkg] == EnforcementMethod.TURN_OFF) {
                                            pendingProtectedAction = pkg to null
                                        } else {
                                            updateAppMap { it.remove(pkg) }
                                        }
                                    },
                                    contentDescription = "Include $appName in ${schedule.name}"
                                )
                            }

                            if (currentMethod != null) {
                                val methodOptions = listOf(
                                    EnforcementMethod.HARD_BLOCK,
                                    EnforcementMethod.FRICTION,
                                    EnforcementMethod.TURN_OFF
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.045f))
                                        .padding(2.dp)
                                        .selectableGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    methodOptions.forEach { method ->
                                        val selectedMethod = currentMethod == method
                                        val danger = method == EnforcementMethod.TURN_OFF
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    when {
                                                        selectedMethod && danger -> HabitsColors.Error.copy(alpha = 0.26f)
                                                        selectedMethod -> Color.White.copy(alpha = 0.16f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .appleTactilePress(
                                                    onClick = {
                                                        if (schedule.isEnabled && currentMethod == EnforcementMethod.TURN_OFF && method != EnforcementMethod.TURN_OFF) {
                                                            pendingProtectedAction = pkg to method
                                                        } else {
                                                            haptics.segmentTick()
                                                            updateAppMap { it[pkg] = method }
                                                        }
                                                    },
                                                    pressScale = 0.96f
                                                )
                                                .semantics {
                                                    selected = selectedMethod
                                                    role = Role.Tab
                                                    contentDescription = "${method.label} for $appName"
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = method.shortLabel,
                                                fontSize = 11.sp,
                                                fontWeight = if (selectedMethod) FontWeight.SemiBold else FontWeight.Medium,
                                                color = when {
                                                    selectedMethod && danger -> HabitsColors.OnErrorContainer
                                                    selectedMethod -> Color.White
                                                    else -> HabitsColors.OnSurfaceVariant
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassPillButton(
                    onClick = onRequestDelete,
                    tone = LiquidGlassTone.DANGER,
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text("Delete", style = MaterialTheme.typography.labelLarge)
                }
                LiquidGlassPillButton(
                    onClick = {
                        onSave(
                            schedule.copy(
                                name = scheduleName.trim().ifEmpty { schedule.name },
                                startMinuteOfDay = startMin,
                                endMinuteOfDay = endMin,
                                daysMask = daysMask.coerceAtLeast(1),
                                appMethodsSerialized = RuleEvaluator.serializeAppMethods(appMap)
                            )
                        )
                    },
                    enabled = daysMask != 0 && startMin != endMin,
                    tone = LiquidGlassTone.PROMINENT,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Save Changes", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    pendingProtectedAction?.let { (pkg, nextMethod) ->
        val name = installedApps.firstOrNull { it.packageName == pkg }?.appName ?: pkg
        HabitUnlockModal(
            appName = name,
            targetMethodLabel = nextMethod?.label ?: "Excluded from ${schedule.name}",
            hasUnlockPin = hasUnlockPin(),
            pinLockoutRemainingMs = pinLockoutRemainingMs,
            onSetPin = onSetUnlockPin,
            onVerifyPin = onVerifyUnlockPin,
            onDismiss = { pendingProtectedAction = null },
            onVerified = {
                updateAppMap {
                    if (nextMethod == null) it.remove(pkg) else it[pkg] = nextMethod
                }
                pendingProtectedAction = null
            }
        )
    }

    if (showAppsPicker) {
        DeviceAppsPickerModal(
            title = "${scheduleName.ifBlank { schedule.name }} Apps",
            installedApps = installedApps,
            selectedPackages = appMap.keys,
            onToggleApp = { app ->
                haptics.segmentTick()
                if (appMap.containsKey(app.packageName)) {
                    if (schedule.isEnabled && savedMethods[app.packageName] == EnforcementMethod.TURN_OFF) {
                        pendingProtectedAction = app.packageName to null
                    } else {
                        updateAppMap { it.remove(app.packageName) }
                    }
                } else {
                    updateAppMap { it[app.packageName] = savedMethods[app.packageName] ?: EnforcementMethod.HARD_BLOCK }
                    prependCandidate(app.packageName)
                }
            },
            onDismiss = { showAppsPicker = false }
        )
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

@Composable
private fun DeleteScheduleConfirmDialog(
    scheduleName: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassDialogCard(
            modifier = Modifier.heightIn(max = 540.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "DELETE SCHEDULE",
                    style = MaterialTheme.typography.labelSmall,
                    color = HabitsColors.Error
                )
                Text(
                    text = "Delete \"$scheduleName\"?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HabitsColors.OnSurface
                )
                Text(
                    text = "Apps in this window will no longer be restricted by \"$scheduleName\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HabitsColors.OnSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPillButton(
                        onClick = onDismiss,
                        tone = LiquidGlassTone.REGULAR,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    LiquidGlassPillButton(
                        onClick = onConfirmDelete,
                        tone = LiquidGlassTone.DANGER,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Delete")
                    }
                }
            }
        }
    }
}

private fun formatMinuteOfDay(minuteOfDay: Int): String =
    "%02d:%02d".format((minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59))

private fun formatDaysSummary(daysMask: Int): String {
    val masked = daysMask and 0b1111111
    return when (masked) {
        0b1111111 -> "Daily"
        0b0011111 -> "Mon–Fri"
        0b1100000 -> "Weekends"
        0 -> "No days"
        else -> {
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            names.filterIndexed { idx, _ -> (masked and (1 shl idx)) != 0 }.joinToString(", ")
        }
    }
}
