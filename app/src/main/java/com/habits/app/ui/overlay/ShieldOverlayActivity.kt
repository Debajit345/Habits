package com.habits.app.ui.overlay

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.ui.components.DiffractionBackdrop
import com.habits.app.ui.components.LiquidGlassCard
import com.habits.app.ui.components.LiquidGlassPillButton
import com.habits.app.ui.components.LiquidGlassTone
import com.habits.app.ui.components.liquidGlassSurface
import com.habits.app.ui.theme.HabitsColors
import com.habits.app.ui.theme.HabitsTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ShieldOverlayActivity : FragmentActivity() {

    @Inject lateinit var rulesRepository: RulesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "App"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Take a deep breath"
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""
        val isFriction = intent.getBooleanExtra(EXTRA_IS_FRICTION, false)
        val isTurnedOff = intent.getBooleanExtra(EXTRA_IS_TURNED_OFF, false)

        setContent {
            HabitsTheme {
                BackHandler { goHome() }
                ShieldOverlayScreen(
                    appName = appName,
                    title = title,
                    subtitle = subtitle,
                    isFriction = isFriction,
                    isTurnedOff = isTurnedOff,
                    onStayFocused = { goHome() },
                    onOpenFiveMin = {
                        MainScope().launch {
                            if (pkg.isNotBlank()) rulesRepository.grantFiveMinPass(pkg)
                            finish()
                        }
                    }
                )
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
    appName: String,
    title: String,
    subtitle: String,
    isFriction: Boolean,
    isTurnedOff: Boolean,
    onStayFocused: () -> Unit,
    onOpenFiveMin: () -> Unit
) {
    var countdown by remember { mutableIntStateOf(if (isFriction) 4 else 0) }
    LaunchedEffect(isFriction) {
        while (countdown > 0) {
            delay(1_000L)
            countdown--
        }
    }

    val pulse by rememberInfiniteTransition(label = "breatheOrb").animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(3_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "orbScale"
    )

    val accent = if (isTurnedOff) HabitsColors.Error else HabitsColors.Primary

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        DiffractionBackdrop(boosted = true)

        LiquidGlassCard(
            cornerRadius = 28.dp,
            tone = if (isTurnedOff) LiquidGlassTone.DANGER else LiquidGlassTone.ELEVATED,
            ambientLeftColor = if (isTurnedOff) HabitsColors.Error else HabitsColors.DiffractSky,
            ambientRightColor = if (isTurnedOff) HabitsColors.DiffractAmber else HabitsColors.Primary,
            modifier = Modifier.padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(if (isFriction) pulse else 1f)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            tone = if (isTurnedOff) LiquidGlassTone.DANGER else LiquidGlassTone.PRIMARY,
                            interactiveBoost = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFriction) Icons.Rounded.Spa else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(40.dp)
                    )
                }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HabitsColors.OnSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = HabitsColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            LiquidGlassPillButton(
                onClick = onStayFocused,
                tone = LiquidGlassTone.PROMINENT,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Stay Focused (Recommended)", fontWeight = FontWeight.SemiBold)
            }

                if (!isTurnedOff) {
                    LiquidGlassPillButton(
                        onClick = onOpenFiveMin,
                        enabled = countdown == 0,
                        tone = LiquidGlassTone.REGULAR,
                        minHeight = 48.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (countdown > 0) "Wait ${countdown}s..." else "Open $appName for 5m",
                            color = HabitsColors.OnSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
