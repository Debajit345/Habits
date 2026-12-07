package com.habits.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habits.app.service.HabitsShieldService
import com.habits.app.ui.components.BreathingFrictionModal
import com.habits.app.ui.components.DiffractionBackdrop
import com.habits.app.ui.components.HabitUnlockModal
import com.habits.app.ui.components.HabitsBottomDock
import com.habits.app.ui.components.HabitsHeader
import com.habits.app.ui.components.HabitsNavTab
import com.habits.app.ui.components.LiquidGlassBackdropState
import com.habits.app.ui.components.LocalLiquidGlassBackdrop
import com.habits.app.ui.components.LocalModalBlurReporter
import com.habits.app.ui.components.LocalReducedMotion
import com.habits.app.ui.components.PermissionsAndAboutModal
import com.habits.app.ui.components.ShieldOffBanner
import com.habits.app.ui.components.UpdateAvailableModal
import com.habits.app.ui.components.rememberSystemReducedMotion
import com.habits.app.ui.screens.LimitsFocusScreen
import com.habits.app.ui.screens.UsageCalendarScreen
import com.habits.app.ui.screens.UsageDashboardScreen
import com.habits.app.ui.theme.HabitsTheme
import com.habits.app.ui.viewmodel.HabitsViewModel
import com.habits.app.ui.viewmodel.UpdateUiState
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: HabitsViewModel by viewModels()

    @OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setHideOverlayWindows(true) }
        }
        if (viewModel.isShieldReady()) {
            HabitsShieldService.start(applicationContext)
        }

        setContent {
            HabitsTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val reducedMotion = rememberSystemReducedMotion()
                val coroutineScope = rememberCoroutineScope()

                val pagerState = rememberPagerState(
                    initialPage = HabitsNavTab.USAGE.ordinal,
                    pageCount = { HabitsNavTab.entries.size }
                )
                val currentTab = HabitsNavTab.entries[
                    pagerState.currentPage.coerceIn(0, HabitsNavTab.entries.lastIndex)
                ]
                val usageListState = rememberLazyListState()
                val limitsListState = rememberLazyListState()
                val calendarScrollState = rememberScrollState()

                var pendingPermsGate by rememberSaveable {
                    mutableStateOf(!PermissionHelper.hasAll(applicationContext))
                }
                var showPermsModal by rememberSaveable {
                    mutableStateOf(!PermissionHelper.hasAll(applicationContext))
                }
                var requestedPostNotifs by rememberSaveable { mutableStateOf(false) }
                var showHeaderBreathing by remember { mutableStateOf(false) }
                var pendingShieldPauseUnlock by remember { mutableStateOf(false) }
                var preventedFilterMode by rememberSaveable { mutableStateOf(false) }
                var activeChildModals by remember { mutableIntStateOf(0) }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { /* User choice respected gracefully; foreground service keeps running */ }

                LaunchedEffect(uiState.permissions.allGranted) {
                    if (
                        uiState.permissions.allGranted &&
                        !requestedPostNotifs &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        requestedPostNotifs = true
                        if (ContextCompat.checkSelfPermission(
                                applicationContext,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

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
                val anyModalOpen = showPermsModal || showHeaderBreathing || showUpdateModal ||
                    pendingShieldPauseUnlock || activeChildModals > 0
                val backdropBlurPx by animateFloatAsState(
                    targetValue = if (anyModalOpen) 22f else 0f,
                    animationSpec = if (reducedMotion) tween(80) else tween(220),
                    label = "modalBackdropBlur"
                )

                val modalBlurReporter = remember {
                    { opened: Boolean ->
                        activeChildModals = (activeChildModals + if (opened) 1 else -1).coerceAtLeast(0)
                    }
                }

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
                var headerChromeHeightPx by remember { mutableIntStateOf(0) }
                var headerBarHeightPx by remember { mutableIntStateOf(0) }
                var dockHeightPx by remember { mutableIntStateOf(0) }
                var pagerHeightPx by remember { mutableIntStateOf(0) }

                val rawTopPadding = if (headerChromeHeightPx > 0) {
                    with(density) { headerChromeHeightPx.toDp() }
                } else {
                    statusTopDp + 62.dp
                }
                val topContentPadding by animateDpAsState(
                    targetValue = rawTopPadding,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "topPadding"
                )
                val imeVisible = WindowInsets.isImeVisible
                val bottomContentPadding = if (imeVisible) {
                    16.dp
                } else if (dockHeightPx > 0) {
                    with(density) { dockHeightPx.toDp() } + 16.dp
                } else {
                    118.dp
                }
                val shieldAlpha by animateFloatAsState(
                    targetValue = if (uiState.shieldOn) 1f else 0.72f,
                    animationSpec = tween(220),
                    label = "shieldAlpha"
                )
                val topFeatherBrush = remember(pagerHeightPx, headerBarHeightPx, statusTopDp, density) {
                    if (pagerHeightPx < 64) {
                        null
                    } else {
                        val h = pagerHeightPx.toFloat()
                        val fallbackHeaderPx = with(density) { (statusTopDp + 58.dp).toPx() }
                        val baseBarPx = if (headerBarHeightPx > 0) headerBarHeightPx.toFloat() else fallbackHeaderPx
                        val statusPx = with(density) { statusTopDp.toPx() }
                        val featherStart = (statusPx + with(density) { 6.dp.toPx() }).coerceIn(0f, h * 0.30f)
                        val maxEnd = (h * 0.45f).coerceAtLeast(featherStart + 1f).coerceAtMost(h)
                        val featherEnd = (baseBarPx + with(density) { 14.dp.toPx() }).coerceIn(featherStart + 1f, maxEnd)
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                (featherStart / h).coerceIn(0f, 1f) to Color.Transparent,
                                (featherEnd / h).coerceIn(0f, 1f) to Color.Black,
                                1.0f to Color.Black
                            ),
                            startY = 0f,
                            endY = h
                        )
                    }
                }

                var dockDrivenTarget by remember { mutableStateOf<Int?>(null) }
                val pagerPositionFraction = if (pagerState.isScrollInProgress && dockDrivenTarget == null) {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, (HabitsNavTab.entries.size - 1).toFloat())
                } else {
                    null
                }

                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides backdropState,
                    LocalModalBlurReporter provides modalBlurReporter,
                    LocalReducedMotion provides reducedMotion
                ) {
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

                                    HorizontalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 2,
                                        key = { idx -> HabitsNavTab.entries[idx].name },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .onSizeChanged { pagerHeightPx = it.height }
                                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                            .drawWithContent {
                                                drawContent()
                                                topFeatherBrush?.let {
                                                    drawRect(
                                                        brush = it,
                                                        blendMode = BlendMode.DstIn
                                                    )
                                                }
                                            }
                                            .alpha(shieldAlpha)
                                    ) { pageIndex ->
                                        when (HabitsNavTab.entries[pageIndex]) {
                                            HabitsNavTab.USAGE -> UsageDashboardScreen(
                                                uiState = uiState,
                                                onUpdateDailyGoal = viewModel::updateDailyGoal,
                                                onDismissInsight = viewModel::dismissInsightToday,
                                                onNavigateToLimits = {
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage(HabitsNavTab.LIMITS.ordinal)
                                                    }
                                                },
                                                listState = usageListState,
                                                topContentPadding = topContentPadding,
                                                bottomContentPadding = bottomContentPadding
                                            )
                                            HabitsNavTab.LIMITS -> LimitsFocusScreen(
                                                uiState = uiState,
                                                focusSecondsFlow = viewModel.focusSecondsRemaining,
                                                onToggleFocus = viewModel::toggleFocusSession,
                                                onSetFocusDuration = viewModel::setFocusDuration,
                                                onAdjustRuleLimit = viewModel::adjustRuleLimit,
                                                onToggleRuleEnabled = viewModel::toggleRuleEnabled,
                                                onSetRuleMethod = viewModel::setRuleMethod,
                                                onCycleNotifSeverity = viewModel::cycleRuleNotifSeverity,
                                                onToggleAllTimeApp = viewModel::toggleAllTimeApp,
                                                onAddCustomSchedule = viewModel::addCustomSchedule,
                                                onUpdateSchedule = viewModel::updateSchedule,
                                                onDeleteSchedule = viewModel::deleteSchedule,
                                                onToggleSchedule = viewModel::toggleSchedule,
                                                hasUnlockPin = viewModel::hasUnlockPin,
                                                pinLockoutRemainingMs = viewModel::pinLockoutRemainingMs,
                                                onSetUnlockPin = viewModel::setUnlockPin,
                                                onVerifyUnlockPin = viewModel::verifyUnlockPin,
                                                listState = limitsListState,
                                                topContentPadding = topContentPadding,
                                                bottomContentPadding = bottomContentPadding
                                            )
                                            HabitsNavTab.CALENDAR -> UsageCalendarScreen(
                                                uiState = uiState,
                                                preventedFilterMode = preventedFilterMode,
                                                onStepMonth = viewModel::stepCalendarMonth,
                                                scrollState = calendarScrollState,
                                                topContentPadding = topContentPadding,
                                                bottomContentPadding = bottomContentPadding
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
                                    .onSizeChanged { headerChromeHeightPx = it.height }
                            ) {
                                Box(modifier = Modifier.onSizeChanged { headerBarHeightPx = it.height }) {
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
                                            } else if (uiState.shieldOn) {
                                                pendingShieldPauseUnlock = true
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
                                }
                                ShieldOffBanner(visible = !uiState.shieldOn)
                            }

                            AnimatedVisibility(
                                visible = !imeVisible,
                                enter = slideInVertically { it } + fadeIn(tween(160)),
                                exit = slideOutVertically { it } + fadeOut(tween(120)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .onSizeChanged { dockHeightPx = it.height }
                            ) {
                                HabitsBottomDock(
                                    selectedTab = currentTab,
                                    pagerPositionFraction = pagerPositionFraction,
                                    onSelect = { tab ->
                                        coroutineScope.launch {
                                            dockDrivenTarget = tab.ordinal
                                            try {
                                                pagerState.animateScrollToPage(tab.ordinal)
                                            } finally {
                                                dockDrivenTarget = null
                                            }
                                        }
                                    }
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

                        if (pendingShieldPauseUnlock) {
                            HabitUnlockModal(
                                appName = "Habits Shield",
                                targetMethodLabel = "Shield Off (Pause Protection)",
                                hasUnlockPin = viewModel.hasUnlockPin(),
                                pinLockoutRemainingMs = viewModel::pinLockoutRemainingMs,
                                onSetPin = viewModel::setUnlockPin,
                                onVerifyPin = viewModel::verifyUnlockPin,
                                onDismiss = { pendingShieldPauseUnlock = false },
                                onVerified = {
                                    viewModel.toggleShield()
                                    pendingShieldPauseUnlock = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
