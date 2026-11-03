package com.myai.uvs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF17211F)
private val Paper = Color(0xFFF7F5F1)
private val Teal = Color(0xFF1F4E4A)
private val Amber = Color(0xFFB26A3C)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color(0xFFF9F7F2),
    primaryContainer = Color(0xFFD6E7E2),
    onPrimaryContainer = Color(0xFF0B2A27),
    secondary = Amber,
    onSecondary = Color(0xFFFFFBF7),
    secondaryContainer = Color(0xFFF6E2D4),
    onSecondaryContainer = Color(0xFF3B1D0C),
    tertiary = Color(0xFF44586B),
    onTertiary = Color(0xFFF7FAFF),
    tertiaryContainer = Color(0xFFD8E4F0),
    onTertiaryContainer = Color(0xFF12212D),
    background = Paper,
    onBackground = Ink,
    surface = Color(0xFFFFFDF9),
    onSurface = Ink,
    surfaceVariant = Color(0xFFECE7DE),
    onSurfaceVariant = Color(0xFF4C534F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF8F3),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFEDE8E0),
    surfaceContainerHighest = Color(0xFFE7E1D8),
    outline = Color(0xFFC9C2B6),
    outlineVariant = Color(0xFFE0DACE),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD3C6),
    onPrimary = Color(0xFF06201D),
    primaryContainer = Color(0xFF23403B),
    onPrimaryContainer = Color(0xFFC9E9E2),
    secondary = Color(0xFFE0A97F),
    onSecondary = Color(0xFF2A1507),
    secondaryContainer = Color(0xFF452C19),
    onSecondaryContainer = Color(0xFFF7E0CE),
    background = Color(0xFF0F1413),
    onBackground = Color(0xFFE6EAE7),
    surface = Color(0xFF151A19),
    onSurface = Color(0xFFE6EAE7),
    surfaceVariant = Color(0xFF262C2A),
    onSurfaceVariant = Color(0xFFBFC7C3),
    outline = Color(0xFF5A615E),
    outlineVariant = Color(0xFF343B38),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF5F1B17),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.3.sp),
)

@Composable
fun UvsTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
