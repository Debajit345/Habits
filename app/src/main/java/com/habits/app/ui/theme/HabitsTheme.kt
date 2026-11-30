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
    // Apple Dark System Colors — crisp, balanced contrast without flat grey mud
    val Primary = Color(0xFF30D158) // iOS System Green
    val OnPrimary = Color(0xFF04290E)
    val PrimaryContainer = Color(0xFF123620)
    val OnPrimaryContainer = Color(0xFFBCF7CA)

    val Secondary = Color(0xFF0A84FF) // iOS System Blue
    val Tertiary = Color(0xFFFF375F) // Apple Music / Health Coral Pink
    val TertiaryContainer = Color(0xFF471422)
    val OnTertiaryContainer = Color(0xFFFFD9E1)

    val Error = Color(0xFFFF453A) // iOS System Red
    val ErrorContainer = Color(0xFF4B1618)
    val OnErrorContainer = Color(0xFFFFD9D6)

    // Smoked Slate Canvas + Minimal Inset Grouped Surfaces (Apple Screen Time style)
    val Surface = Color(0xFF121317)
    val SurfaceCanvasTop = Color(0xFF17191F)
    val SurfaceCanvasBottom = Color(0xFF0E0F13)
    val SurfaceContainerLow = Color(0xFF1A1C22)
    val SurfaceContainer = Color(0xFF21242C)
    val SurfaceContainerHigh = Color(0xFF2B2F39)
    val SurfaceContainerHighest = Color(0xFF383D4A)

    val OnSurface = Color(0xFFFFFFFF)
    val OnSurfaceVariant = Color(0xFF989CA8) // Apple secondaryLabel
    val Outline = Color(0xFF636773)

    // Delicate Apple hairline separators (no bulky solid boxes)
    val Separator = Color(0x18FFFFFF)
    val Contour = Color(0x38FFFFFF)
    val ContourMuted = Color(0x1CFFFFFF)

    val InverseSurface = Color(0xFFFFFFFF)
    val InverseOnSurface = Color(0xFF121317)

    val Calendar0 = Color(0xFF242730)
    val Calendar1 = Color(0xFF144224)
    val Calendar2 = Color(0xFF1D7339)
    val Calendar3 = Color(0xFF25A84A)
    val Calendar4 = Color(0xFF30D158)

    // Vivid Apple-style optical accents for radial hero washes & glass rim refraction
    val DiffractCyan = Color(0xFF64D2FF)
    val DiffractSky = Color(0xFF0A84FF)
    val DiffractMagenta = Color(0xFFBF5AF2)
    val DiffractAmber = Color(0xFFFF9F0A)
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
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-1.1).sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.55).sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.35).sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.25).sp,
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
        lineHeight = 18.5.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.15).sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = HabitsSans,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp,
        fontWeight = FontWeight.Medium,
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
