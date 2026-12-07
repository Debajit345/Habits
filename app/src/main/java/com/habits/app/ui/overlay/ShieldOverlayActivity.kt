package com.habits.app.ui.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.ui.components.BreathingOrbSurface
import com.habits.app.ui.components.DiffractionBackdrop
import com.habits.app.ui.components.LiquidGlassCard
import com.habits.app.ui.components.LiquidGlassPillButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.LocalLiquidGlassBackdrop
import com.habits.app.ui.components.LocalReducedMotion
import com.habits.app.ui.components.rememberHabitsHaptics
import com.habits.app.ui.components.rememberSystemReducedMotion
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.theme.HabitsTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class ShieldOverlayPayload(
    val pkg: String,
    val appName: String,
    val title: String,
    val subtitle: String,
    val isFriction: Boolean,
    val isTurnedOff: Boolean
)

@AndroidEntryPoint
class ShieldOverlayActivity : FragmentActivity() {

    @Inject lateinit var rulesRepository: RulesRepository

    private var payloadState by mutableStateOf(
        ShieldOverlayPayload("", "App", "Take a deep breath", "", isFriction = false, isTurnedOff = false)
    )
    private var grantingPass = false

    private fun extractPayload(src: Intent?): ShieldOverlayPayload = ShieldOverlayPayload(
        pkg = src?.getStringExtra(EXTRA_PKG).orEmpty(),
        appName = src?.getStringExtra(EXTRA_APP_NAME) ?: "App",
        title = src?.getStringExtra(EXTRA_TITLE) ?: "Take a deep breath",
        subtitle = src?.getStringExtra(EXTRA_SUBTITLE) ?: "",
        isFriction = src?.getBooleanExtra(EXTRA_IS_FRICTION, false) ?: false,
        isTurnedOff = src?.getBooleanExtra(EXTRA_IS_TURNED_OFF, false) ?: false
    )

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        grantingPass = false
        payloadState = extractPayload(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setHideOverlayWindows(true) }
        }
        payloadState = extractPayload(intent)

        setContent {
            HabitsTheme {
                val reducedMotion = rememberSystemReducedMotion()
                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides null,
                    LocalReducedMotion provides reducedMotion
                ) {
                    val p = payloadState
                    val stayFocusedAndGoHome: () -> Unit = {
                        if (p.isFriction && p.pkg.isNotBlank()) {
                            lifecycleScope.launch {
                                runCatching { rulesRepository.recordPrevented(p.pkg) }
                            }
                        }
                        goHome()
                    }
                    BackHandler(onBack = stayFocusedAndGoHome)
                    ShieldOverlayScreen(
                        pkg = p.pkg,
                        appName = p.appName,
                        title = p.title,
                        subtitle = p.subtitle,
                        isFriction = p.isFriction,
                        isTurnedOff = p.isTurnedOff,
                        onStayFocused = stayFocusedAndGoHome,
                        onOpenFiveMin = {
                            if (!p.isTurnedOff && !grantingPass) {
                                grantingPass = true
                                lifecycleScope.launch {
                                    try {
                                        if (p.pkg.isNotBlank()) rulesRepository.grantFiveMinPass(p.pkg)
                                    } finally {
                                        finish()
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        finish()
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_APP_NAME = "app_name"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_IS_FRICTION = "is_friction"
        private const val EXTRA_IS_TURNED_OFF = "is_turned_off"

        fun createIntent(
            context: Context,
            packageName: String,
            appName: String,
            title: String,
            subtitle: String,
            isFriction: Boolean,
            isTurnedOff: Boolean
        ): Intent = Intent(context, ShieldOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_PKG, packageName)
            putExtra(EXTRA_APP_NAME, appName)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_IS_FRICTION, isFriction)
            putExtra(EXTRA_IS_TURNED_OFF, isTurnedOff)
        }
    }
}

@Composable
private fun ShieldOverlayScreen(
    pkg: String,
    appName: String,
    title: String,
    subtitle: String,
    isFriction: Boolean,
    isTurnedOff: Boolean,
    onStayFocused: () -> Unit,
    onOpenFiveMin: () -> Unit
) {
    val haptics = rememberHabitsHaptics()
    val reducedMotion = LocalReducedMotion.current
    var countdown by remember(pkg, isFriction) { mutableIntStateOf(if (isFriction) 4 else 0) }
    LaunchedEffect(pkg, isFriction) {
        while (countdown > 0) {
            delay(1_000L)
            countdown--
        }
    }

    val enterScale = remember(pkg) { Animatable(if (reducedMotion) 1f else 0.94f) }
    val enterAlpha = remember(pkg) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(pkg) {
        if (!reducedMotion) {
            enterScale.animateTo(1f, spring(0.80f, Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(pkg) {
        if (!reducedMotion) {
            enterAlpha.animateTo(1f, tween(180))
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        DiffractionBackdrop(boosted = !isTurnedOff)

        LiquidGlassCard(
            cornerRadius = 28.dp,
            tone = if (isTurnedOff) LiquidGlassTone.DANGER else LiquidGlassTone.ELEVATED,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                BreathingOrbSurface(isFriction = isFriction, isDanger = isTurnedOff)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = HabitsColors.OnSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitsColors.OnSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LiquidGlassPillButton(
                    onClick = {
                        haptics.confirm()
                        onStayFocused()
                    },
                    tone = LiquidGlassTone.PROMINENT,
                    minHeight = 50.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Stay Focused (Recommended)",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isTurnedOff) {
                    LiquidGlassPillButton(
                        onClick = {
                            if (countdown == 0) {
                                haptics.segmentTick()
                                onOpenFiveMin()
                            }
                        },
                        enabled = countdown == 0,
                        tone = LiquidGlassTone.REGULAR,
                        minHeight = 48.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Text(
                            text = if (countdown > 0) "Wait ${countdown}s..." else "Open $appName for 5m",
                            color = HabitsColors.OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
