package com.habits.app.ui.components

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.LruCache
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.habits.app.ui.theme.HabitsColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reports child dialog/modal visibility up to [MainActivity] so live Layer 0 blurs behind ALL dialogs cleanly.
 */
val LocalModalBlurReporter = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Mirrors system Settings.Global.ANIMATOR_DURATION_SCALE == 0f for accessibility reduced-motion compliance.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    var reduced by remember(context) { mutableStateOf(isReducedMotionEnabled(context)) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = isReducedMotionEnabled(context)
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    return reduced
}

fun isReducedMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

class HabitsHaptics(private val view: View) {
    fun toggle(checked: Boolean) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun segmentTick() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun frequentTick() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun longPress() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun confirm() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun reject() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

@Composable
fun rememberHabitsHaptics(): HabitsHaptics {
    val view = LocalView.current
    return remember(view) { HabitsHaptics(view) }
}

/**
 * Automatically blurs the host Layer 0 backdrop while this modal is composed.
 */
@Composable
fun HabitsModalBlurAnchor() {
    val report = LocalModalBlurReporter.current
    DisposableEffect(report) {
        report(true)
        onDispose { report(false) }
    }
}

/**
 * Character-by-character vertical rolling counter using tabular numerals (`tnum`) so timers,
 * percentages, and goal numbers animate cleanly with zero horizontal jitter.
 */
@Composable
fun HabitsRollingNumber(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        Text(text = text, style = style, color = color, modifier = modifier, maxLines = 1)
        return
    }
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = text
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { idx, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
                        ) { it / 2 } + fadeIn(tween(110))) togetherWith
                            (slideOutVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
                            ) { -it / 2 } + fadeOut(tween(90)))
                    },
                    label = "rollDigit_$idx"
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = style,
                        color = color,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = ch.toString(),
                    style = style,
                    color = color,
                    maxLines = 1
                )
            }
        }
    }
}

private val AppIconLruCache = object : LruCache<String, ImageBitmap>(64) {}

/**
 * Shared full-color launcher icon badge backed by a bounded 64-entry [LruCache].
 * Uses [decorative] = true when paired next to an adjacent app name label so TalkBack
 * does not double-read the app name.
 */
@Composable
fun AppIconBadge(
    packageName: String,
    appName: String,
    size: Dp = 40.dp,
    decorative: Boolean = true
) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconLruCache.get(packageName)) }
    LaunchedEffect(packageName) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = context.packageManager
                        .getApplicationIcon(packageName)
                        .toBitmap(width = 96, height = 96)
                        .asImageBitmap()
                    AppIconLruCache.put(packageName, bmp)
                    bmp
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .then(
                if (decorative) Modifier.clearAndSetSemantics {} else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val iconBmp = bitmap
        if (iconBmp != null) {
            Image(
                bitmap = iconBmp,
                contentDescription = if (decorative) null else appName,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Text(
                text = appName.take(1).uppercase(),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = HabitsColors.Primary
            )
        }
    }
}

private val WeekdayNames = listOf(
    "M" to "Monday",
    "T" to "Tuesday",
    "W" to "Wednesday",
    "T" to "Thursday",
    "F" to "Friday",
    "S" to "Saturday",
    "S" to "Sunday"
)

/**
 * Shared M-S weekday bitmask selector with accessible 48dp minimum touch targets and day-name semantics.
 */
@Composable
fun WeekdaySelectorRow(
    daysMask: Int,
    onToggleDayBit: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHabitsHaptics()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        WeekdayNames.forEachIndexed { idx, (letter, fullName) ->
            val bit = 1 shl idx
            val active = (daysMask and bit) != 0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .background(if (active) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.07f))
                    .toggleable(
                        value = active,
                        role = Role.Checkbox,
                        onValueChange = {
                            haptics.segmentTick()
                            onToggleDayBit(bit)
                        }
                    )
                    .semantics { contentDescription = fullName }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = if (active) HabitsColors.InverseOnSurface else HabitsColors.OnSurfaceVariant
                )
            }
        }
    }
}

/**
 * Shared breathing orb used cleanly across both [BreathingFrictionModal] and [ShieldOverlayActivity].
 */
@Composable
fun BreathingOrbSurface(
    isFriction: Boolean,
    isDanger: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (isFriction && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "breatheOrb")
        val anim by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(3_000, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "orbScale"
        )
        anim
    } else {
        1f
    }
    val accent = if (isDanger) HabitsColors.Error else HabitsColors.Primary
    Box(
        modifier = modifier
            .size(96.dp)
            .scale(pulse)
            .liquidGlassSurface(
                shape = CircleShape,
                tone = if (isDanger) LiquidGlassTone.DANGER else LiquidGlassTone.PRIMARY,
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
}
