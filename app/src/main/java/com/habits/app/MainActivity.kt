package com.habits.app

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.FilterList
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habits.app.service.HabitsShieldService
import com.habits.app.util.PermissionHelper
import com.habits.app.ui.components.BreathingFrictionModal
import com.habits.app.ui.components.DiffractionBackdrop
import com.habits.app.ui.components.HabitsBottomDock
import com.habits.app.ui.components.HabitsHeader
import com.habits.app.ui.components.HabitsNavTab
import com.habits.app.ui.components.LiquidGlassBackdropState
import com.habits.app.ui.components.LocalLiquidGlassBackdrop
import com.habits.app.ui.components.PermissionsAndAboutModal
import com.habits.app.ui.components.ShieldOffBanner
import com.habits.app.ui.components.UpdateAvailableModal
import com.habits.app.ui.screens.LimitsFocusScreen
import com.habits.app.ui.screens.UsageCalendarScreen
import com.habits.app.ui.screens.UsageDashboardScreen
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.theme.HabitsTheme
import com.habits.app.ui.viewmodel.HabitsViewModel
import com.habits.app.ui.viewmodel.UpdateUiState
import dagger.hilt.android.AndroidEntryPoint
import androidx.fragment.app.FragmentActivity
import kotlin.math.roundToInt

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: HabitsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (viewModel.uiState.value.shieldOn && PermissionHelper.hasAll(applicationContext)) {
            HabitsShieldService.start(applicationContext)
        }

        setContent {
            HabitsTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var currentTab by rememberSaveable { mutableStateOf(HabitsNavTab.USAGE) }

                var pendingPermsGate by rememberSaveable {
                    mutableStateOf(!PermissionHelper.hasAll(applicationContext))
                }
                var showPermsModal by rememberSaveable {
                    mutableStateOf(!PermissionHelper.hasAll(applicationContext))
                }
                var showHeaderBreathing by remember { mutableStateOf(false) }
                var preventedFilterMode by remember { mutableStateOf(false) }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshAll()
                            val freshPerms = PermissionHelper.getState(applicationContext)
                            if (freshPerms.allGranted) {
                                if (pendingPermsGate) {
                                    pendingPermsGate = false
                                    showPermsModal = false
                                }
                                if (viewModel.uiState.value.shieldOn) {
                                    HabitsShieldService.start(applicationContext)
                                }
                            } else {
                                pendingPermsGate = true
                                showPermsModal = true
                                HabitsShieldService.stop(applicationContext)
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val rightIcon = when (currentTab) {
                    HabitsNavTab.USAGE -> Icons.Rounded.BlurOn
                    HabitsNavTab.LIMITS -> Icons.Rounded.Air
                    HabitsNavTab.CALENDAR -> Icons.Rounded.FilterList
                }
                val rightDesc = when (currentTab) {
                    HabitsNavTab.USAGE -> "Toggle diffraction boost"
                    HabitsNavTab.LIMITS -> "Breathing friction test"
                    HabitsNavTab.CALENDAR -> "Filter calendar metric"
                }

                val upd = uiState.updateState
                val showUpdateModal = !showPermsModal && uiState.permissions.allGranted && (
                    (upd is UpdateUiState.Available && upd.showDialog) ||
                        upd is UpdateUiState.Downloading ||
                        upd is UpdateUiState.ReadyToInstall ||
                        (upd is UpdateUiState.Failed && upd.info != null)
                    )
                val backdropBlurPx by animateFloatAsState(
                    targetValue = if (showPermsModal || showHeaderBreathing || showUpdateModal) 22f else 0f,
                    animationSpec = tween(220),
                    label = "modalBackdropBlur"
                )

                val backdropLayer = rememberGraphicsLayer()
                val hostView = LocalView.current
                var backdropRootOrigin by remember { mutableStateOf(Offset.Zero) }
                val backdropState = remember(backdropLayer, hostView) {
                    LiquidGlassBackdropState(
                        layer = backdropLayer,
                        hostView = hostView,
                        rootOriginProvider = { backdropRootOrigin }
                    )
                }

                val density = LocalDensity.current
                val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                var headerHeightPx by remember { mutableIntStateOf(0) }
                val topContentPadding = if (headerHeightPx > 0) {
                    with(density) { headerHeightPx.toDp() }
                } else {
                    statusTopDp + 62.dp
                }

                CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropBlurPx > 0.5f) {
                                        renderEffect = AndroidRenderEffect.createBlurEffect(
                                            backdropBlurPx,
                                            backdropBlurPx,
                                            Shader.TileMode.CLAMP
                                        ).asComposeRenderEffect()
                                    }
                                }
                        ) {
                            // Layer 0: Live Edge-to-Edge Content & Backdrop recorded into backdropLayer
                            // (LocalLiquidGlassBackdrop is nulled inside Layer 0 to prevent any RenderNode cycle).
                            CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onGloballyPositioned { coords ->
                                            backdropRootOrigin = coords.positionInWindow()
                                        }
                                        .drawWithContent {
                                            backdropLayer.record(
                                                density = this,
                                                layoutDirection = layoutDirection,
                                                size = IntSize(
                                                    size.width.roundToInt().coerceAtLeast(1),
                                                    size.height.roundToInt().coerceAtLeast(1)
                                                )
                                            ) {
                                                this@drawWithContent.drawContent()
                                            }
                                            drawLayer(backdropLayer)
                                        }
                                ) {
                                    DiffractionBackdrop(boosted = uiState.diffractionBoost)

                                    AnimatedContent(
                                        targetState = currentTab,
                                        transitionSpec = {
                                            val from = initialState.ordinal
                                            val to = targetState.ordinal
                                            val dir = if (to >= from) 1 else -1
                                            (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it / 10 * dir } +
                                                scaleIn(initialScale = 0.985f, animationSpec = tween(220)) +
                                                fadeIn(tween(180, delayMillis = 30))) togetherWith
                                                (slideOutHorizontally(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { -it / 10 * dir } +
                                                    scaleOut(targetScale = 0.985f, animationSpec = tween(150)) +
                                                    fadeOut(tween(110)))
                                        },
                                        label = "mainTabSwitch",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                            .drawWithContent {
                                                drawContent()
                                                // Smooth Apple-style top edge feather so scrolling content softly dissolves below Habits with zero cut line
                                                val h = size.height.coerceAtLeast(1f)
                                                val fallbackHeaderPx = with(this) { (statusTopDp + 62.dp).toPx() }
                                                val activeHeaderPx = if (headerHeightPx > 0) headerHeightPx.toFloat() else fallbackHeaderPx
                                                val featherStart = (activeHeaderPx * 0.78f).coerceIn(0f, h * 0.40f)
                                                val featherEnd = (activeHeaderPx + with(this) { 36.dp.toPx() }).coerceIn(featherStart + 1f, h * 0.60f)
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        colorStops = arrayOf(
                                                            0.0f to Color.Transparent,
                                                            (featherStart / h) to Color.Transparent,
                                                            (featherEnd / h) to Color.Black,
                                                            1.0f to Color.Black
                                                        ),
                                                        startY = 0f,
                                                        endY = h
                                                    ),
                                                    blendMode = BlendMode.DstIn
                                                )
                                            }
                                            .alpha(if (uiState.shieldOn) 1f else 0.72f)
                                    ) { tab ->
                                        when (tab) {
                                            HabitsNavTab.USAGE -> UsageDashboardScreen(
                                                uiState = uiState,
                                                onUpdateDailyGoal = viewModel::updateDailyGoal,
                                                onDismissInsight = viewModel::dismissInsightToday,
                                                onNavigateToLimits = { currentTab = HabitsNavTab.LIMITS },
                                                topContentPadding = topContentPadding
                                            )
                                            HabitsNavTab.LIMITS -> LimitsFocusScreen(
                                                uiState = uiState,
                                                onToggleFocus = viewModel::toggleFocusSession,
                                                onSetFocusDuration = viewModel::setFocusDuration,
                                                onAdjustRuleLimit = viewModel::adjustRuleLimit,
                                                onToggleRuleEnabled = viewModel::toggleRuleEnabled,
                                                onSetRuleMethod = viewModel::setRuleMethod,
                                                onCycleNotifSeverity = viewModel::cycleRuleNotifSeverity,
                                                onToggleAllTimeApp = viewModel::toggleAllTimeApp,
                                                onAddCustomSchedule = viewModel::addCustomSchedule,
                                                onUpdateSchedule = viewModel::updateSchedule,
                                                onToggleSchedule = viewModel::toggleSchedule,
                                                topContentPadding = topContentPadding
                                            )
                                            HabitsNavTab.CALENDAR -> UsageCalendarScreen(
                                                uiState = uiState,
                                                preventedFilterMode = preventedFilterMode,
                                                onStepMonth = viewModel::stepCalendarMonth,
                                                topContentPadding = topContentPadding
                                            )
                                        }
                                    }
                                }
                            }

                            // Layer 1: Floating Liquid Glass Navigation & Control Chrome (refracts live Layer 0 pixels)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .onSizeChanged { headerHeightPx = it.height }
                            ) {
                                HabitsHeader(
                                    allPermissionsGranted = uiState.permissions.allGranted,
                                    shieldOn = uiState.shieldOn,
                                    rightActionIcon = rightIcon,
                                    rightActionDescription = rightDesc,
                                    onOpenPermissions = { showPermsModal = true },
                                    onToggleShield = {
                                        if (!PermissionHelper.hasAll(applicationContext)) {
                                            pendingPermsGate = true
                                            showPermsModal = true
                                        } else {
                                            viewModel.toggleShield()
                                        }
                                    },
                                    onRightAction = {
                                        when (currentTab) {
                                            HabitsNavTab.USAGE -> viewModel.toggleDiffractionBoost()
                                            HabitsNavTab.LIMITS -> showHeaderBreathing = true
                                            HabitsNavTab.CALENDAR -> preventedFilterMode = !preventedFilterMode
                                        }
                                    }
                                )
                                ShieldOffBanner(visible = !uiState.shieldOn)
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                HabitsColors.SurfaceCanvasBottom.copy(alpha = 0.08f),
                                                HabitsColors.SurfaceCanvasBottom.copy(alpha = 0.22f)
                                            )
                                        )
                                    )
                                    .navigationBarsPadding()
                            ) {
                                HabitsBottomDock(
                                    selectedTab = currentTab,
                                    onSelect = { tab -> currentTab = tab }
                                )
                            }
                        }

                    if (showPermsModal) {
                        PermissionsAndAboutModal(
                            permState = uiState.permissions,
                            requireVerification = !uiState.permissions.allGranted,
                            updateState = uiState.updateState,
                            onCheckUpdates = viewModel::checkForUpdates,
                            onOpenAvailableUpdate = {
                                showPermsModal = false
                                viewModel.openUpdateConfirmationDialog()
                            },
                            onDismiss = {
                                if (uiState.permissions.allGranted) {
                                    pendingPermsGate = false
                                    showPermsModal = false
                                    if (uiState.shieldOn) {
                                        HabitsShieldService.start(applicationContext)
                                    }
                                }
                            }
                        )
                    } else if (showUpdateModal) {
                        UpdateAvailableModal(
                            updateState = upd,
                            onUpdateNow = viewModel::confirmUpdateNow,
                            onPostponeLater = viewModel::postponeUpdateLater,
                            onInstallReady = viewModel::installDownloadedApk
                        )
                    }

                    if (showHeaderBreathing) {
                        BreathingFrictionModal(
                            appName = "Focus Shield",
                            subtitle = "Take a mindful breath before switching context.",
                            onStayFocused = { showHeaderBreathing = false },
                            onOpenFiveMin = { showHeaderBreathing = false }
                        )
                    }
                }
                }
            }
        }
    }
}
