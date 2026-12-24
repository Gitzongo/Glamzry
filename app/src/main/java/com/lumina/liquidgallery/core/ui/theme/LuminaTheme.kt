package com.lumina.liquidgallery.core.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lumina.liquidgallery.core.common.ThemeMode

private val ObsidianDarkScheme = darkColorScheme(
    primary = Color(0xFF7CD4FD),
    onPrimary = Color(0xFF061620),
    secondary = Color(0xFFC4B5FD),
    background = Color(0xFF08090C),
    surface = Color(0xFF10131A),
    surfaceVariant = Color(0xFF1A1F2B),
    onBackground = Color(0xFFF3F6FC),
    onSurface = Color(0xFFF3F6FC),
    onSurfaceVariant = Color(0xFFAEB7C7)
)

private val AmoledDarkScheme = ObsidianDarkScheme.copy(
    background = Color.Black,
    surface = Color(0xFF0A0A0D),
    surfaceVariant = Color(0xFF16161C)
)

private val CrystalLightScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    secondary = Color(0xFF7C3AED),
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7ECF4),
    onBackground = Color(0xFF0E121B),
    onSurface = Color(0xFF0E121B),
    onSurfaceVariant = Color(0xFF4B5565)
)

private val LuminaTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun LuminaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        ThemeMode.DARK -> ObsidianDarkScheme
        ThemeMode.AMOLED -> AmoledDarkScheme
        ThemeMode.LIGHT -> CrystalLightScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = LuminaTypography
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
            content()
        }
    }
}
