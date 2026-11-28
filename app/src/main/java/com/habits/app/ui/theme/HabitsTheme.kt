package com.habits.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object HabitsColors {
    val Primary = Color(0xFF62DF7D)
    val OnPrimary = Color(0xFF003914)
    val PrimaryContainer = Color(0xFF005320)
    val OnPrimaryContainer = Color(0xFFC5FFC8)

    val Secondary = Color(0xFFA1D3A4)
    val Tertiary = Color(0xFFFF86A0)
    val TertiaryContainer = Color(0xFF660027)
    val OnTertiaryContainer = Color(0xFFFFD9DE)

    val Error = Color(0xFFFFB4AB)
    val ErrorContainer = Color(0xFF93000A)
    val OnErrorContainer = Color(0xFFFFDAD6)

    val Surface = Color(0xFF090A0D)
    val SurfaceContainerLow = Color(0xFF12151B)
    val SurfaceContainer = Color(0xFF181C24)
    val SurfaceContainerHigh = Color(0xFF202530)
    val SurfaceContainerHighest = Color(0xFF2A303E)

    val OnSurface = Color(0xFFF4F6F8)
    val OnSurfaceVariant = Color(0xFFA8B0BE)
    val Outline = Color(0xFF5A6270)

    val Contour = Color(0xFFE2E8F0)
    val ContourMuted = Color(0xFF323846)

    val InverseSurface = Color(0xFFF8FAFC)
    val InverseOnSurface = Color(0xFF090A0D)

    val Calendar0 = Color(0xFF181C24)
    val Calendar1 = Color(0xFF003914)
    val Calendar2 = Color(0xFF006E2D)
    val Calendar3 = Color(0xFF1CA64D)
    val Calendar4 = Color(0xFF62DF7D)

    val DiffractCyan = Color(0xFF38BDF8)
    val DiffractMagenta = Color(0xFFF43F5E)
    val DiffractAmber = Color(0xFFF59E0B)
}

private val HabitsDarkScheme = darkColorScheme(
    primary = HabitsColors.Primary,
    onPrimary = HabitsColors.OnPrimary,
    primaryContainer = HabitsColors.PrimaryContainer,
    onPrimaryContainer = HabitsColors.OnPrimaryContainer,
    secondary = HabitsColors.Secondary,
    tertiary = HabitsColors.Tertiary,
    tertiaryContainer = HabitsColors.TertiaryContainer,
    onTertiaryContainer = HabitsColors.OnTertiaryContainer,
    error = HabitsColors.Error,
    errorContainer = HabitsColors.ErrorContainer,
    onErrorContainer = HabitsColors.OnErrorContainer,
    background = HabitsColors.Surface,
    onBackground = HabitsColors.OnSurface,
    surface = HabitsColors.Surface,
    onSurface = HabitsColors.OnSurface,
    surfaceVariant = HabitsColors.SurfaceContainer,
    onSurfaceVariant = HabitsColors.OnSurfaceVariant,
    outline = HabitsColors.ContourMuted
)

val HabitsTypography = Typography(
    displayLarge = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.15).sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal
    )
)

@Composable
fun HabitsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HabitsDarkScheme,
        typography = HabitsTypography,
        content = content
    )
}
