package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentTheme(
    val displayName: String,
    val gradientStart: Color,
    val gradientEnd: Color,
    val tertiaryAccent: Color
) {
    OCEAN(
        displayName = "Ocean Aurora",
        gradientStart = OceanGradientStart,
        gradientEnd = OceanGradientEnd,
        tertiaryAccent = OceanTertiaryLight
    ),
    EMERALD(
        displayName = "Emerald Spark",
        gradientStart = EmeraldGradientStart,
        gradientEnd = EmeraldGradientEnd,
        tertiaryAccent = EmeraldTertiaryLight
    ),
    SUNSET(
        displayName = "Sunset Coral",
        gradientStart = SunsetGradientStart,
        gradientEnd = SunsetGradientEnd,
        tertiaryAccent = SunsetTertiaryLight
    ),
    VIOLET(
        displayName = "Royal Violet",
        gradientStart = VioletGradientStart,
        gradientEnd = VioletGradientEnd,
        tertiaryAccent = VioletTertiaryLight
    )
}

@Immutable
data class ApurboPalette(
    val accentTheme: AccentTheme,
    val isDark: Boolean,
    val gradientStart: Color,
    val gradientEnd: Color,
    val subtleBorder: Color,
    val codeBackground: Color,
    val codeHeaderBackground: Color,
    val codeText: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val brandBadgeBackground: Color
) {
    val accentBrush: Brush
        get() = Brush.linearGradient(colors = listOf(gradientStart, gradientEnd))

    val horizontalAccentBrush: Brush
        get() = Brush.horizontalGradient(colors = listOf(gradientStart, gradientEnd))
}

val LocalApurboPalette = staticCompositionLocalOf {
    ApurboPalette(
        accentTheme = AccentTheme.OCEAN,
        isDark = false,
        gradientStart = OceanGradientStart,
        gradientEnd = OceanGradientEnd,
        subtleBorder = LightBorder,
        codeBackground = Color(0xFF0F172A),
        codeHeaderBackground = Color(0xFF1E293B),
        codeText = Color(0xFFE2E8F0),
        glowPrimary = OceanGradientStart.copy(alpha = 0.14f),
        glowSecondary = OceanGradientEnd.copy(alpha = 0.12f),
        brandBadgeBackground = BrandBlack
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private fun buildColorScheme(accent: AccentTheme, dark: Boolean): ColorScheme {
    return if (dark) {
        val (primary, secondary, tertiary) = when (accent) {
            AccentTheme.OCEAN -> Triple(OceanPrimaryDark, OceanSecondaryDark, OceanTertiaryDark)
            AccentTheme.EMERALD -> Triple(EmeraldPrimaryDark, EmeraldSecondaryDark, EmeraldTertiaryDark)
            AccentTheme.SUNSET -> Triple(SunsetPrimaryDark, SunsetSecondaryDark, SunsetTertiaryDark)
            AccentTheme.VIOLET -> Triple(VioletPrimaryDark, VioletSecondaryDark, VioletTertiaryDark)
        }
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF061020),
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = secondary,
            onSecondary = Color(0xFF061020),
            secondaryContainer = secondary.copy(alpha = 0.20f),
            onSecondaryContainer = Color(0xFFF8FAFC),
            tertiary = tertiary,
            onTertiary = Color(0xFF0F0A1A),
            background = DarkBackground,
            onBackground = DarkTextPrimary,
            surface = DarkSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainerLowest = DarkBackground,
            surfaceContainerLow = DarkSurface,
            surfaceContainer = DarkSurfaceVariant,
            surfaceContainerHigh = DarkSurfaceContainer,
            surfaceContainerHighest = Color(0xFF283246),
            outline = DarkBorder,
            outlineVariant = DarkBorder.copy(alpha = 0.65f),
            error = DarkError,
            onError = Color(0xFF450A0A),
            errorContainer = DarkErrorContainer,
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        val (primary, secondary, tertiary) = when (accent) {
            AccentTheme.OCEAN -> Triple(OceanPrimaryLight, OceanSecondaryLight, OceanTertiaryLight)
            AccentTheme.EMERALD -> Triple(EmeraldPrimaryLight, EmeraldSecondaryLight, EmeraldTertiaryLight)
            AccentTheme.SUNSET -> Triple(SunsetPrimaryLight, SunsetSecondaryLight, SunsetTertiaryLight)
            AccentTheme.VIOLET -> Triple(VioletPrimaryLight, VioletSecondaryLight, VioletTertiaryLight)
        }
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.13f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.12f),
            onSecondaryContainer = secondary,
            tertiary = tertiary,
            onTertiary = Color.White,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = LightSurface,
            surfaceContainer = LightSurfaceVariant,
            surfaceContainerHigh = LightSurfaceContainer,
            surfaceContainerHighest = Color(0xFFDFE6F1),
            outline = LightBorder,
            outlineVariant = LightBorder.copy(alpha = 0.7f),
            error = LightError,
            onError = Color.White,
            errorContainer = LightErrorContainer,
            onErrorContainer = Color(0xFF991B1B)
        )
    }
}

@Composable
fun ApurboTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentTheme: AccentTheme = AccentTheme.OCEAN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = buildColorScheme(accent = accentTheme, dark = isDark)
    val palette = ApurboPalette(
        accentTheme = accentTheme,
        isDark = isDark,
        gradientStart = accentTheme.gradientStart,
        gradientEnd = accentTheme.gradientEnd,
        subtleBorder = if (isDark) DarkBorder else LightBorder,
        codeBackground = if (isDark) Color(0xFF0D111A) else Color(0xFF0F172A),
        codeHeaderBackground = if (isDark) Color(0xFF171E2E) else Color(0xFF1E293B),
        codeText = Color(0xFFE2E8F0),
        glowPrimary = accentTheme.gradientStart.copy(alpha = if (isDark) 0.22f else 0.13f),
        glowSecondary = accentTheme.gradientEnd.copy(alpha = if (isDark) 0.18f else 0.11f),
        brandBadgeBackground = BrandBlack
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalApurboPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
