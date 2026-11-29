package com.lotoproba.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF064E3B),
    secondaryContainer = Color(0xFF065F46),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF78350F),
    background = Color(0xFF0B1120),
    surface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Immutable
data class LotoSemanticColors(
    val infoContainer: Color,
    val infoSubContainer: Color,
    val infoTitle: Color,
    val infoBody: Color,
    val infoMuted: Color,
    val infoAccent: Color,
    val warningContainer: Color,
    val warningSubContainer: Color,
    val warningBorder: Color,
    val warningTitle: Color,
    val warningBody: Color,
    val warningIcon: Color,
    val hotContainer: Color,
    val hotTitle: Color,
    val hotAccent: Color,
    val coldContainer: Color,
    val coldTitle: Color,
    val coldBody: Color,
    val coldAccent: Color,
    val successContainer: Color,
    val successText: Color,
    val successAccent: Color,
    val errorContainer: Color,
    val errorTitle: Color,
    val errorBody: Color,
    val innerCardSurface: Color,
    val neutralBadgeContainer: Color,
    val neutralBadgeText: Color,
    val dividerLine: Color
)

private val LightLotoColors = LotoSemanticColors(
    infoContainer = Color(0xFFEFF6FF),
    infoSubContainer = Color(0xFFDBEAFE),
    infoTitle = Color(0xFF1E293B),
    infoBody = Color(0xFF334155),
    infoMuted = Color(0xFF475569),
    infoAccent = Color(0xFF1D4ED8),
    warningContainer = Color(0xFFFEF3C7),
    warningSubContainer = Color(0xFFFDE68A),
    warningBorder = Color(0xFFF59E0B),
    warningTitle = Color(0xFF92400E),
    warningBody = Color(0xFF78350F),
    warningIcon = Color(0xFFB45309),
    hotContainer = Color(0xFFFEF2F2),
    hotTitle = Color(0xFF991B1B),
    hotAccent = Color(0xFFEF4444),
    coldContainer = Color(0xFFF0F9FF),
    coldTitle = Color(0xFF0369A1),
    coldBody = Color(0xFF075985),
    coldAccent = Color(0xFF0284C7),
    successContainer = Color(0xFFD1FAE5),
    successText = Color(0xFF065F46),
    successAccent = Color(0xFF059669),
    errorContainer = Color(0xFFFEF2F2),
    errorTitle = Color(0xFF991B1B),
    errorBody = Color(0xFFB91C1C),
    innerCardSurface = Color(0xFFFFFFFF),
    neutralBadgeContainer = Color(0xFFF1F5F9),
    neutralBadgeText = Color(0xFF475569),
    dividerLine = Color(0xFFCBD5E1)
)

private val DarkLotoColors = LotoSemanticColors(
    infoContainer = Color(0xFF172554),
    infoSubContainer = Color(0xFF1E3A8A),
    infoTitle = Color(0xFFF1F5F9),
    infoBody = Color(0xFFCBD5E1),
    infoMuted = Color(0xFF94A3B8),
    infoAccent = Color(0xFF93C5FD),
    warningContainer = Color(0xFF451A03),
    warningSubContainer = Color(0xFF78350F),
    warningBorder = Color(0xFFF59E0B),
    warningTitle = Color(0xFFFDE68A),
    warningBody = Color(0xFFFEF3C7),
    warningIcon = Color(0xFFFBBF24),
    hotContainer = Color(0xFF450A0A),
    hotTitle = Color(0xFFFCA5A5),
    hotAccent = Color(0xFFF87171),
    coldContainer = Color(0xFF082F49),
    coldTitle = Color(0xFF7DD3FC),
    coldBody = Color(0xFFBAE6FD),
    coldAccent = Color(0xFF38BDF8),
    successContainer = Color(0xFF064E3B),
    successText = Color(0xFFA7F3D0),
    successAccent = Color(0xFF34D399),
    errorContainer = Color(0xFF450A0A),
    errorTitle = Color(0xFFFCA5A5),
    errorBody = Color(0xFFFECACA),
    innerCardSurface = Color(0xFF0F172A),
    neutralBadgeContainer = Color(0xFF334155),
    neutralBadgeText = Color(0xFFE2E8F0),
    dividerLine = Color(0xFF475569)
)

val LocalLotoColors = staticCompositionLocalOf { LightLotoColors }

@Composable
fun lotoSemanticColors(): LotoSemanticColors = LocalLotoColors.current

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) DarkLotoColors else LightLotoColors

    CompositionLocalProvider(LocalLotoColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
