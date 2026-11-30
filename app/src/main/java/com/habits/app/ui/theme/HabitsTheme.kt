package com.habits.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.habits.app.R

object HabitsColors {
    // Apple Space-Grey / Graphite neutral palette + vibrant optical accents
    val Primary = Color(0xFF4ADE80)
    val OnPrimary = Color(0xFF042F16)
    val PrimaryContainer = Color(0xFF14422B)
    val OnPrimaryContainer = Color(0xFFD1FAE5)

    val Secondary = Color(0xFF93C5FD)
    val Tertiary = Color(0xFFFB7185)
    val TertiaryContainer = Color(0xFF4C1D2A)
    val OnTertiaryContainer = Color(0xFFFFE4E6)

    val Error = Color(0xFFFF6B72)
    val ErrorContainer = Color(0xFF5A1A22)
    val OnErrorContainer = Color(0xFFFFE4E6)

    // Graphite Grey Canvas & Translucent Frosted Surfaces
    val Surface = Color(0xFF1E2025)
    val SurfaceCanvasTop = Color(0xFF24272E)
    val SurfaceCanvasBottom = Color(0xFF181A1F)
    val SurfaceContainerLow = Color(0xFF272A32)
    val SurfaceContainer = Color(0xFF2F333D)
    val SurfaceContainerHigh = Color(0xFF393E4A)
    val SurfaceContainerHighest = Color(0xFF464C5A)

    val OnSurface = Color(0xFFF6F7FB)
    val OnSurfaceVariant = Color(0xFFB5BCCB)
    val Outline = Color(0xFF6B7280)

    val Contour = Color(0x52FFFFFF)
    val ContourMuted = Color(0x26FFFFFF)

    val InverseSurface = Color(0xFFF8FAFC)
    val InverseOnSurface = Color(0xFF181A1F)

    val Calendar0 = Color(0xFF2F333D)
    val Calendar1 = Color(0xFF14532D)
    val Calendar2 = Color(0xFF15803D)
    val Calendar3 = Color(0xFF22C55E)
    val Calendar4 = Color(0xFF4ADE80)

    // Ambient optical dispersion light sources
    val DiffractCyan = Color(0xFF5EEAD4)
    val DiffractSky = Color(0xFF60A5FA)
    val DiffractMagenta = Color(0xFFF472B6)
    val DiffractAmber = Color(0xFFFBBF24)
}

@OptIn(ExperimentalTextApi::class)
val HabitsSans = FontFamily(
    Font(
        resId = R.font.habits_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.habits_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.habits_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.habits_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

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
    displayLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.9).sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 25.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.55.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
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
