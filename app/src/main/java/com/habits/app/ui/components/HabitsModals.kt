package com.habits.app.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.habits.app.BuildConfig
import com.habits.app.domain.usage.TrackedAppItem
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.viewmodel.UpdateUiState
import com.habits.app.util.HabitsPermissionsState
import com.habits.app.util.PermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PermissionsAndAboutModal(
    permState: HabitsPermissionsState,
    requireVerification: Boolean = !permState.allGranted,
    updateState: UpdateUiState = UpdateUiState.Idle,
    onCheckUpdates: () -> Unit = {},
    onOpenAvailableUpdate: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = { if (!requireVerification) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !requireVerification,
            dismissOnClickOutside = !requireVerification
        )
    ) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 640.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (tabIndex == 0) {
                        if (requireVerification) "Verify Permissions" else "Required Permissions"
                    } else {
                        "About Habits"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = HabitsColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!requireVerification) {
                    LiquidGlassCloseButton(onClick = onDismiss, size = 36.dp)
                }
            }

            LiquidSegmentedTabs(
                tabs = listOf("Permissions", "About"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it }
            )

            val reducedMotion = LocalReducedMotion.current
            AnimatedContent(
                targetState = tabIndex,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    } else {
                        val dir = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(spring(0.84f, Spring.StiffnessMediumLow)) { it / 8 * dir } + fadeIn(tween(160))) togetherWith
                            (slideOutHorizontally(spring(0.84f, Spring.StiffnessMediumLow)) { -it / 8 * dir } + fadeOut(tween(120)))
                    }
                },
                label = "permsAboutTab",
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) { currentTab ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (currentTab == 0) {
                        Text(
                            text = "All 3 permissions must be verified before starting Habits. Accessibility Service is intentionally not used so Paytm & UPI payments always work normally.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant
                        )
                        PermissionRow("Usage Access", "Track screen time & detect app opens", permState.usageAccess) {
                            context.startActivity(PermissionHelper.usageAccessIntent(context))
                        }
                        PermissionRow("Display Over Other Apps", "Show warning & block screens", permState.displayOverApps) {
                            context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                        }
                        PermissionRow("Notification Access", "Mute notifications during Focus & Block rules", permState.notificationAccess) {
                            context.startActivity(PermissionHelper.notificationListenerSettingsIntent())
                        }

                        if (!permState.notificationAccess) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(0.6.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
                                    .appleTactilePress(
                                        onClick = { context.startActivity(PermissionHelper.appDetailsSettingsIntent(context)) },
                                        pressScale = 0.985f,
                                        onClickLabel = "Open App Info"
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Restricted setting? Open App Info → ⋮ → Allow restricted settings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HabitsColors.OnSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = HabitsColors.Outline,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        LiquidGlassPillButton(
                            onClick = {
                                when {
                                    !permState.usageAccess -> context.startActivity(PermissionHelper.usageAccessIntent(context))
                                    !permState.displayOverApps -> context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                                    !permState.notificationAccess -> context.startActivity(PermissionHelper.notificationListenerSettingsIntent())
                                    else -> onDismiss()
                                }
                            },
                            tone = if (permState.allGranted) LiquidGlassTone.PROMINENT else LiquidGlassTone.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (permState.allGranted) "All Verified · Continue" else "Grant Next Permission",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        LiquidGlassInnerWell(padding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    HabitsWordmark()
                                    Text("Screen Time Limiter for Android", style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnSurfaceVariant)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.94f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = HabitsColors.InverseOnSurface)
                                }
                            }
                        }

                        LiquidGlassInnerWell(padding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AboutRow("Creator", "Debajit Biswas")
                            HorizontalDivider(color = HabitsColors.ContourMuted)
                            AboutRow("Version", "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                            HorizontalDivider(color = HabitsColors.ContourMuted)
                            AboutRow("Package", BuildConfig.APPLICATION_ID)
                            HorizontalDivider(color = HabitsColors.ContourMuted)
                            AboutRow("Platform", "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
                        }

                        LiquidGlassInnerWell(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("GITHUB UPDATES", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                            val statusMsg = when (updateState) {
                                UpdateUiState.Checking -> "Checking github.com/Debajit345/Habits..."
                                UpdateUiState.UpToDate -> "You are running the latest version (v${BuildConfig.VERSION_NAME})."
                                is UpdateUiState.Available -> "Update ${updateState.info.tagName} is available on GitHub."
                                is UpdateUiState.Downloading -> "Downloading update (${updateState.progress}%)..."
                                is UpdateUiState.ReadyToInstall -> "Downloaded ${updateState.info.tagName} and ready to install."
                                is UpdateUiState.Failed -> updateState.message
                                UpdateUiState.Idle -> "Check GitHub Releases for newer versions."
                            }
                            Text(statusMsg, style = MaterialTheme.typography.bodyMedium, color = HabitsColors.OnSurfaceVariant)
                            LiquidGlassPillButton(
                                onClick = {
                                    if (updateState is UpdateUiState.Available) onOpenAvailableUpdate()
                                    else onCheckUpdates()
                                },
                                enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
                                tone = if (updateState is UpdateUiState.Available) LiquidGlassTone.PRIMARY else LiquidGlassTone.REGULAR,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    when (updateState) {
                                        is UpdateUiState.Available -> "Review Update (${updateState.info.tagName})"
                                        UpdateUiState.Checking -> "Checking..."
                                        else -> "Check for Updates"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, sub: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (granted) HabitsColors.PrimaryContainer.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f))
            .border(
                0.6.dp,
                if (granted) HabitsColors.Primary.copy(alpha = 0.35f) else HabitsColors.ContourMuted,
                RoundedCornerShape(16.dp)
            )
            .toggleable(value = granted, role = Role.Switch, onValueChange = { onClick() })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = HabitsColors.OnSurfaceVariant)
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (granted) HabitsColors.Primary.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = if (granted) "Granted" else "Grant",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) HabitsColors.Primary else HabitsColors.OnSurface
            )
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = HabitsColors.OnSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            color = HabitsColors.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
fun DailyGoalModal(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val haptics = rememberHabitsHaptics()
    var draft by rememberSaveable { mutableIntStateOf(initialMinutes) }
    val presets = listOf(90, 120, 150, 180, 240, 300)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DAILY TARGET", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                    Text("Screen Time Goal", style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                }
                LiquidGlassCloseButton(onClick = onDismiss, size = 36.dp)
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiquidGlassInnerWell(padding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Decrease goal by 15 minutes",
                            onClick = {
                                haptics.segmentTick()
                                draft = (draft - 15).coerceAtLeast(30)
                            },
                            size = 44.dp,
                            iconSize = 20.dp,
                            tone = LiquidGlassTone.REGULAR
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            HabitsRollingNumber(
                                text = formatHrsMins(draft),
                                style = MaterialTheme.typography.displayLarge,
                                color = HabitsColors.OnSurface
                            )
                            Text("per day", style = MaterialTheme.typography.bodyMedium, color = HabitsColors.OnSurfaceVariant)
                        }
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Increase goal by 15 minutes",
                            onClick = {
                                haptics.segmentTick()
                                draft = (draft + 15).coerceAtMost(480)
                            },
                            size = 44.dp,
                            iconSize = 20.dp,
                            tone = LiquidGlassTone.REGULAR
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { mins ->
                                val active = mins == draft
                                LiquidGlassChip(
                                    selected = active,
                                    onClick = {
                                        haptics.segmentTick()
                                        draft = mins
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        formatHrsMins(mins),
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LiquidGlassPillButton(
                onClick = {
                    haptics.confirm()
                    onSave(draft)
                },
                tone = LiquidGlassTone.PROMINENT,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Daily Goal", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun AppDetailModal(
    app: TrackedAppItem,
    onDismiss: () -> Unit,
    onConfigureLimit: () -> Unit
) {
    val haptics = rememberHabitsHaptics()
    var selectedDayIdx by rememberSaveable { mutableIntStateOf(app.last7DaysMinutes.lastIndex.coerceAtLeast(0)) }
    val maxM = (app.last7DaysMinutes.maxOfOrNull { it.second } ?: 30).coerceAtLeast(30)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AppIconBadge(packageName = app.packageName, appName = app.appName, size = 42.dp)
                    Column {
                        Text(
                            app.appName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = HabitsColors.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${app.usedMinutesToday}m today · ${app.limitMinutes}m limit · ${app.methodLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = HabitsColors.OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LiquidGlassCloseButton(onClick = onDismiss, size = 36.dp)
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricBox("7d Avg", "${app.sevenDayAvgMinutes}m", HabitsColors.OnSurface, Modifier.weight(1f))
                    MetricBox("Prevented", "${app.preventedCount}×", HabitsColors.Primary, Modifier.weight(1f))
                    MetricBox("Pickups", "${app.pickupsToday}×", HabitsColors.Tertiary, Modifier.weight(1f))
                }

                LiquidGlassInnerWell(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("7-Day App Usage", style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
                        val sel = app.last7DaysMinutes.getOrNull(selectedDayIdx)
                        Text(
                            text = sel?.let { "${it.first}: ${it.second}m" } ?: "Tap a day",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.Primary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        app.last7DaysMinutes.forEachIndexed { i, (dayLbl, mins) ->
                            val targetFrac = if (mins <= 0) 0.04f else (mins.toFloat() / maxM.toFloat()).coerceIn(0.10f, 1f)
                            val frac by animateFloatAsState(
                                targetValue = targetFrac,
                                animationSpec = spring(0.76f, Spring.StiffnessMediumLow),
                                label = "detailBar_$i"
                            )
                            val active = i == selectedDayIdx
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(onClickLabel = "Inspect $dayLbl usage") {
                                        haptics.frequentTick()
                                        selectedDayIdx = i
                                    }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "$dayLbl: $mins minutes"
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(frac)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(
                                            when {
                                                mins <= 0 -> Color.White.copy(alpha = 0.08f)
                                                active -> HabitsColors.Primary
                                                else -> Color.White.copy(alpha = 0.16f)
                                            }
                                        )
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        app.last7DaysMinutes.forEachIndexed { i, (label, _) ->
                            Text(
                                text = label.take(1),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (i == selectedDayIdx) HabitsColors.Primary else HabitsColors.OnSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            LiquidGlassPillButton(
                onClick = onConfigureLimit,
                tone = LiquidGlassTone.PROMINENT,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Configure Limit", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    LiquidGlassInnerWell(
        modifier = modifier,
        cornerRadius = 14.dp,
        padding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
fun BreathingFrictionModal(
    appName: String = "Instagram",
    subtitle: String = "Take a pause before opening $appName. Still want to continue?",
    onStayFocused: () -> Unit,
    onOpenFiveMin: () -> Unit
) {
    Dialog(onDismissRequest = onStayFocused, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .padding(24.dp)
                .heightIn(max = 560.dp),
            padding = PaddingValues(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            ambientLeftColor = HabitsColors.DiffractCyan
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                BreathingOrbSurface(isFriction = true, isDanger = false)

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Take a deep breath",
                        style = MaterialTheme.typography.headlineMedium,
                        color = HabitsColors.OnSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitsColors.OnSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LiquidGlassPillButton(
                    onClick = onStayFocused,
                    tone = LiquidGlassTone.PROMINENT,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Stay Focused (Recommended)",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LiquidGlassPillButton(
                    onClick = onOpenFiveMin,
                    tone = LiquidGlassTone.REGULAR,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open for 5m", color = HabitsColors.OnSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun HabitUnlockModal(
    appName: String,
    targetMethodLabel: String,
    hasUnlockPin: Boolean,
    pinLockoutRemainingMs: () -> Long = { 0L },
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberHabitsHaptics()
    val scope = rememberCoroutineScope()
    var pwd by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutMs by remember { mutableLongStateOf(pinLockoutRemainingMs()) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(lockoutMs) {
        if (lockoutMs > 0L) {
            delay(1_000L)
            lockoutMs = pinLockoutRemainingMs()
        }
    }

    val reducedMotion = LocalReducedMotion.current
    fun triggerReject(msg: String) {
        errorMsg = msg
        haptics.reject()
        if (!reducedMotion) {
            scope.launch {
                for (delta in listOf(-14f, 14f, -10f, 10f, -4f, 0f)) {
                    shakeOffset.animateTo(delta, spring(0.55f, Spring.StiffnessHigh))
                }
            }
        }
    }

    val canBio = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val triggerBiometric = remember(context, canBio) {
        {
            val activity = context as? FragmentActivity
            if (activity != null && canBio) {
                val prompt = BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(context),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            haptics.confirm()
                            onVerified()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                            ) {
                                triggerReject(errString.toString())
                            }
                        }

                        override fun onAuthenticationFailed() {
                            triggerReject("Biometric verification failed. Try again or use PIN.")
                        }
                    }
                )
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Habit Unlock Verification")
                    .setSubtitle("Verify identity to switch $appName to $targetMethodLabel")
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()
                prompt.authenticate(info)
            } else {
                triggerReject("Biometrics unavailable on this device. Use your Habits PIN below.")
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .imePadding()
                .padding(20.dp)
                .heightIn(max = 580.dp)
                .graphicsLayer { translationX = shakeOffset.value },
            tone = LiquidGlassTone.DANGER,
            ambientLeftColor = HabitsColors.Error,
            secureWindow = true,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassSurface(shape = CircleShape, tone = LiquidGlassTone.DANGER, interactiveBoost = true),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = HabitsColors.OnErrorContainer)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Text("HABIT ALERT", style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnErrorContainer)
                        Text("You are breaking your habits", style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                        Text(
                            "$appName is protected. Verify with ${if (canBio) "biometrics or " else ""}your Habits PIN to switch to $targetMethodLabel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                }

                if (canBio) {
                    LiquidGlassPillButton(
                        onClick = triggerBiometric,
                        tone = LiquidGlassTone.PROMINENT,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Verify with Biometrics", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = HabitsColors.ContourMuted)
                        Text("OR PIN", style = MaterialTheme.typography.labelSmall, color = HabitsColors.OnSurfaceVariant)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = HabitsColors.ContourMuted)
                    }
                }

                OutlinedTextField(
                    value = pwd,
                    onValueChange = {
                        pwd = it
                        errorMsg = null
                    },
                    placeholder = {
                        Text(
                            if (hasUnlockPin) "Enter Habits PIN" else "Create Habits PIN (min 4 chars)",
                            color = HabitsColors.OnSurfaceVariant
                        )
                    },
                    singleLine = true,
                    enabled = lockoutMs <= 0L,
                    visualTransformation = PasswordVisualTransformation(),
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
                val statusError = if (lockoutMs > 0L) {
                    "Too many attempts. Try again in ${(lockoutMs / 1000L).coerceAtLeast(1)}s."
                } else errorMsg
                if (statusError != null) {
                    Text(
                        statusError,
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnErrorContainer,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassPillButton(onClick = onDismiss, tone = LiquidGlassTone.REGULAR, modifier = Modifier.weight(1f)) {
                        Text("Keep Blocked", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    LiquidGlassPillButton(
                        enabled = lockoutMs <= 0L,
                        onClick = {
                            val trimmed = pwd.trim()
                            val remLock = pinLockoutRemainingMs()
                            if (remLock > 0L) {
                                lockoutMs = remLock
                                triggerReject("Locked out. Wait ${(remLock / 1000L).coerceAtLeast(1)}s.")
                            } else if (trimmed.length < 4) {
                                triggerReject("Enter at least 4 characters.")
                            } else if (!hasUnlockPin) {
                                onSetPin(trimmed)
                                haptics.confirm()
                                onVerified()
                            } else if (onVerifyPin(trimmed)) {
                                haptics.confirm()
                                onVerified()
                            } else {
                                lockoutMs = pinLockoutRemainingMs()
                                triggerReject(
                                    if (lockoutMs > 0L) "Too many failed attempts. Locked for ${(lockoutMs / 1000L).coerceAtLeast(1)}s."
                                    else "Incorrect Habits PIN."
                                )
                            }
                        },
                        tone = LiquidGlassTone.DANGER,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (hasUnlockPin) "Unlock" else "Save & Unlock", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

fun formatHrsMins(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) String.format(Locale.US, "%dh %02dm", h, m) else "${m}m"
}

@Composable
fun UpdateAvailableModal(
    updateState: UpdateUiState,
    onUpdateNow: () -> Unit,
    onPostponeLater: () -> Unit,
    onInstallReady: () -> Unit
) {
    val info = when (updateState) {
        is UpdateUiState.Available -> updateState.info
        is UpdateUiState.Downloading -> updateState.info
        is UpdateUiState.ReadyToInstall -> updateState.info
        is UpdateUiState.Failed -> updateState.info
        else -> null
    } ?: return

    val isDownloading = updateState is UpdateUiState.Downloading
    val sizeMb = if (info.assetSizeBytes > 0L) {
        String.format(Locale.US, "%.1f MB", info.assetSizeBytes / (1024f * 1024f))
    } else "APK"

    Dialog(
        onDismissRequest = { if (!isDownloading) onPostponeLater() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        )
    ) {
        LiquidGlassDialogCard(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GITHUB RELEASE · UPDATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.Primary
                    )
                    Text(
                        text = "${info.title} Available",
                        style = MaterialTheme.typography.headlineMedium,
                        color = HabitsColors.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → v${info.versionName} · $sizeMb",
                        style = MaterialTheme.typography.labelSmall,
                        color = HabitsColors.OnSurfaceVariant
                    )
                }
                if (!isDownloading) {
                    LiquidGlassCloseButton(onClick = onPostponeLater, size = 36.dp)
                }
            }

            LiquidGlassInnerWell(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("WHAT'S NEW", style = MaterialTheme.typography.labelSmall, color = HabitsColors.Primary)
                Text(
                    text = info.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HabitsColors.OnSurfaceVariant
                )
            }

            when (updateState) {
                is UpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (updateState.progress / 100f).coerceIn(0f, 1f) },
                            color = HabitsColors.Primary,
                            trackColor = HabitsColors.SurfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "Downloading ${info.tagName} (${updateState.progress}%)...",
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    Text(
                        text = if (updateState.needsUnknownSourcesPerm) {
                            "Enable 'Install unknown apps' for Habits, then tap Install APK."
                        } else {
                            "APK downloaded. Tap Install APK to confirm update."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitsColors.Primary
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassPillButton(
                            onClick = onPostponeLater,
                            tone = LiquidGlassTone.REGULAR,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Later")
                        }
                        LiquidGlassPillButton(
                            onClick = onInstallReady,
                            tone = LiquidGlassTone.PRIMARY,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Install APK")
                        }
                    }
                }
                else -> {
                    if (updateState is UpdateUiState.Failed) {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = HabitsColors.Error
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassPillButton(
                            onClick = onPostponeLater,
                            tone = LiquidGlassTone.REGULAR,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Later")
                        }
                        LiquidGlassPillButton(
                            onClick = onUpdateNow,
                            tone = LiquidGlassTone.PROMINENT,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Update Now")
                        }
                    }
                }
            }
        }
    }
}
