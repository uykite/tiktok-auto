package com.tiktokauto.scheduler.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BgDark = Color(0xFF0F1115)
val SurfaceDark = Color(0xFF14171D)
val CardDark = Color(0xFF181B22)
val CardElevated = Color(0xFF21252E)
val BorderDark = Color(0xFF2B303B)
val TikTokCyan = Color(0xFF25F4EE)
val TikTokRed = Color(0xFFFE2C55)
val SuccessGreen = Color(0xFF22C55E)
val WarningAmber = Color(0xFFF59E0B)
val ErrorRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF4F6FA)
val TextSecondary = Color(0xFF9AA3B2)

private val AppDarkColorScheme = darkColorScheme(
    primary = TikTokRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3E1520),
    onPrimaryContainer = Color(0xFFFFD8DF),
    secondary = TikTokCyan,
    onSecondary = Color(0xFF071E1D),
    secondaryContainer = Color(0xFF0F3534),
    onSecondaryContainer = Color(0xFFB7FFFC),
    tertiary = WarningAmber,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BgDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = CardDark,
    surfaceContainerHigh = CardElevated,
    surfaceContainerHighest = Color(0xFF2A2F3A),
    outline = BorderDark,
    outlineVariant = Color(0xFF222630),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFF3C1618),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        color = TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun TikTokAutoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
