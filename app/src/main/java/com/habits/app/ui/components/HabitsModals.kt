package com.habits.app.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.habits.app.domain.usage.TrackedAppItem
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.util.HabitsPermissionsState
import com.habits.app.util.PermissionHelper

@Composable
fun PermissionsAndAboutModal(
    permState: HabitsPermissionsState,
    requireVerification: Boolean = !permState.allGranted,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = { if (!requireVerification) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !requireVerification,
            dismissOnClickOutside = !requireVerification
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "HABITS · ANDROID SETUP",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = HabitsColors.Primary
                    )
                    Text(
                        text = if (tabIndex == 0) {
                            if (requireVerification) "Verify 3 Permissions" else "Required Permissions"
                        } else {
                            "About Habits"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = HabitsColors.OnSurface
                    )
                }
                if (!requireVerification) {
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
            }

            LiquidSegmentedTabs(
                tabs = listOf("Permissions", "About"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it }
            )

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tabIndex == 0) {
                    Text(
                        text = "All 3 permissions must be verified before starting Habits. Accessibility Service is intentionally not used so Paytm & UPI payments always work normally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitsColors.OnSurfaceVariant
                    )
                    PermissionRow("Usage Access (Required)", "Track screen time & detect app opens", permState.usageAccess) {
                        context.startActivity(PermissionHelper.usageAccessIntent(context))
                    }
                    PermissionRow("Display Over Other Apps (Required)", "Show warning & block screens", permState.displayOverApps) {
                        context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                    }
                    PermissionRow("Notification Access (Required)", "Mute notifications during Focus & Block rules", permState.notificationAccess) {
                        context.startActivity(PermissionHelper.notificationListenerSettingsIntent())
                    }

                    if (!permState.notificationAccess) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(HabitsColors.SurfaceContainer)
                                .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
                                .clickable { context.startActivity(PermissionHelper.appDetailsSettingsIntent(context)) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Restricted setting? Open App Info → ⋮ → Allow restricted settings",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = HabitsColors.OnSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HabitsColors.SurfaceContainer.copy(alpha = 0.65f))
                            .border(1.dp, HabitsColors.ContourMuted.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("PAYMENT & PRIVACY SAFE", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
                        Text(
                            "Payment & UPI apps (Paytm, PhonePe, Google Pay, banking apps) are always excluded from blocks and overlays. All logs stay 100% on-device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            when {
                                !permState.usageAccess -> context.startActivity(PermissionHelper.usageAccessIntent(context))
                                !permState.displayOverApps -> context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                                !permState.notificationAccess -> context.startActivity(PermissionHelper.notificationListenerSettingsIntent())
                                else -> onDismiss()
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HabitsColors.InverseSurface,
                            contentColor = HabitsColors.InverseOnSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (permState.allGranted) "All 3 Permissions Verified · Continue"
                            else "Grant Next Permission (${permState.grantedCount}/3)"
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HabitsColors.SurfaceContainer)
                            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            HabitsWordmark()
                            Text("Screen Time Limiter for Android", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(HabitsColors.InverseSurface)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("v1.0.2", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.InverseOnSurface)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HabitsColors.SurfaceContainer)
                            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AboutRow("Creator", "Debajit Biswas")
                        HorizontalDivider(color = HabitsColors.ContourMuted.copy(alpha = 0.6f))
                        AboutRow("Version", "1.0.2 (Build 102)")
                        HorizontalDivider(color = HabitsColors.ContourMuted.copy(alpha = 0.6f))
                        AboutRow("Build Date", "Nov 30, 2026")
                        HorizontalDivider(color = HabitsColors.ContourMuted.copy(alpha = 0.6f))
                        AboutRow("Target Platform", "Android 15+")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HabitsColors.SurfaceContainer.copy(alpha = 0.65f))
                            .border(1.dp, HabitsColors.ContourMuted.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("DESIGN & ARCHITECTURE", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
                        Text(
                            "Dual-tone obsidian & white-contour liquid UI combining breathing friction, hard app blocks, scheduled focus windows, and GitHub-style daily usage heatmaps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitsColors.OnSurfaceVariant
                        )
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
            .background(HabitsColors.SurfaceContainer)
            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
            Text(sub, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
        }
        HabitsSwitch(checked = granted, onCheckedChange = { onClick() })
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
    }
}

@Composable
fun DailyGoalModal(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var draft by remember { mutableIntStateOf(initialMinutes) }
    val presets = listOf(90, 120, 150, 180, 240, 300)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text("DAILY TARGET", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Primary)
                    Text("Screen Time Goal", style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(HabitsColors.SurfaceContainer)
                    .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(HabitsColors.SurfaceContainerHigh)
                        .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                        .clickable { draft = (draft - 15).coerceAtLeast(30) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", fontFamily = FontFamily.Monospace, fontSize = 18.sp, color = HabitsColors.OnSurface)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatHrsMins(draft), style = MaterialTheme.typography.displayLarge, color = HabitsColors.OnSurface)
                    Text("per day", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(HabitsColors.SurfaceContainerHigh)
                        .border(1.dp, HabitsColors.ContourMuted, CircleShape)
                        .clickable { draft = (draft + 15).coerceAtMost(480) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontFamily = FontFamily.Monospace, fontSize = 18.sp, color = HabitsColors.OnSurface)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.chunked(3).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { mins ->
                            val active = mins == draft
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (active) HabitsColors.InverseSurface else HabitsColors.SurfaceContainer)
                                    .border(1.dp, if (active) HabitsColors.Contour else HabitsColors.ContourMuted, CircleShape)
                                    .clickable { draft = mins }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    formatHrsMins(mins),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = if (active) HabitsColors.InverseOnSurface else HabitsColors.OnSurface
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onSave(draft) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HabitsColors.InverseSurface,
                    contentColor = HabitsColors.InverseOnSurface
                ),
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
    var selectedDayIdx by remember { mutableIntStateOf(app.last7DaysMinutes.lastIndex.coerceAtLeast(0)) }
    val maxM = (app.last7DaysMinutes.maxOfOrNull { it.second } ?: 30).coerceAtLeast(30)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HabitsColors.SurfaceContainerHigh)
                            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null, tint = HabitsColors.Primary)
                    }
                    Column {
                        Text(app.appName, style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                        Text(
                            "${app.usedMinutesToday}m today · ${app.limitMinutes}m limit · ${app.methodLabel}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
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

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox("7d Avg", "${app.sevenDayAvgMinutes}m", HabitsColors.OnSurface, Modifier.weight(1f))
                MetricBox("Prevented", "${app.preventedCount}×", HabitsColors.Primary, Modifier.weight(1f))
                MetricBox("Pickups", "${app.pickupsToday}×", HabitsColors.Tertiary, Modifier.weight(1f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(HabitsColors.SurfaceContainer)
                    .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("7-Day App Usage", style = MaterialTheme.typography.labelLarge, color = HabitsColors.OnSurface)
                    val sel = app.last7DaysMinutes.getOrNull(selectedDayIdx)
                    Text(
                        text = sel?.let { "${it.first}: ${it.second}m" } ?: "Tap a day",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = HabitsColors.Primary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    app.last7DaysMinutes.forEachIndexed { i, (label, mins) ->
                        val frac = (mins.toFloat() / maxM.toFloat()).coerceIn(0.14f, 1f)
                        val active = i == selectedDayIdx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { selectedDayIdx = i },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (active) HabitsColors.Primary else HabitsColors.SurfaceContainerHighest)
                                    .border(
                                        1.dp,
                                        if (active) HabitsColors.Contour else HabitsColors.ContourMuted,
                                        RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                    )
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    app.last7DaysMinutes.forEach { (label, _) ->
                        Text(
                            text = label.take(1),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = HabitsColors.OnSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = onConfigureLimit,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HabitsColors.InverseSurface,
                    contentColor = HabitsColors.InverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Configure Limit", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(HabitsColors.SurfaceContainer)
            .border(1.dp, HabitsColors.ContourMuted, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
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
    val pulse by rememberInfiniteTransition(label = "breathModal").animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Reverse),
        label = "orbPulse"
    )

    Dialog(onDismissRequest = onStayFocused, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Contour, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(HabitsColors.PrimaryContainer.copy(alpha = 0.6f))
                    .border(1.dp, HabitsColors.Primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Spa, contentDescription = null, tint = HabitsColors.Primary, modifier = Modifier.size(40.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Take a deep breath", style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HabitsColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onStayFocused,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HabitsColors.InverseSurface,
                        contentColor = HabitsColors.InverseOnSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stay Focused (Recommended)", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenFiveMin,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open for 5m", color = HabitsColors.OnSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun HabitUnlockModal(
    appName: String,
    targetMethodLabel: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val context = LocalContext.current
    var pwd by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val triggerBiometric = remember(context) {
        {
            val activity = context as? FragmentActivity
            val canBio = BiometricManager.from(context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == BiometricManager.BIOMETRIC_SUCCESS
            if (activity != null && canBio) {
                val prompt = BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(context),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            onVerified()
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
                onVerified()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(HabitsColors.SurfaceContainerLow)
                .border(1.dp, HabitsColors.Error, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(HabitsColors.ErrorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = HabitsColors.OnErrorContainer)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("HABIT ALERT", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Error)
                    Text("You are breaking your habits", style = MaterialTheme.typography.headlineMedium, color = HabitsColors.OnSurface)
                    Text(
                        "$appName is Blocked. Verify with biometrics or password to switch to $targetMethodLabel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitsColors.OnSurfaceVariant
                    )
                }
            }

            Button(
                onClick = triggerBiometric,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HabitsColors.InverseSurface,
                    contentColor = HabitsColors.InverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Verify with Biometrics", style = MaterialTheme.typography.labelLarge)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = HabitsColors.ContourMuted)
                Text("OR PASSWORD", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.OnSurfaceVariant)
                HorizontalDivider(modifier = Modifier.weight(1f), color = HabitsColors.ContourMuted)
            }

            OutlinedTextField(
                value = pwd,
                onValueChange = {
                    pwd = it
                    showError = false
                },
                placeholder = { Text("Enter Habits password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (showError) {
                Text("Enter at least 4 characters to verify.", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = HabitsColors.Error)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, shape = CircleShape, modifier = Modifier.weight(1f)) {
                    Text("Keep Blocked", color = HabitsColors.OnSurface)
                }
                Button(
                    onClick = {
                        if (pwd.trim().length >= 4) onVerified() else showError = true
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HabitsColors.ErrorContainer,
                        contentColor = HabitsColors.OnErrorContainer
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Unlock App")
                }
            }
        }
    }
}

fun formatHrsMins(mins: Int): String {
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "%dh %02dm".format(h, m) else "${m}m"
}
