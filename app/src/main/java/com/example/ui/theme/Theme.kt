package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = VodafoneCrimson,
    onPrimary = Color.White,
    primaryContainer = VodafoneRoseDark,
    onPrimaryContainer = VodafoneSoftRose,
    secondary = SignalEmerald,
    onSecondary = Color.Black,
    secondaryContainer = SignalEmeraldDark,
    onSecondaryContainer = SignalEmeraldContainer,
    tertiary = SignalAmber,
    onTertiary = Color.Black,
    tertiaryContainer = SignalAmberDark,
    onTertiaryContainer = SignalAmberContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    outline = ObsidianOutline,
    error = Color(0xFFFF5252),
    onError = Color.Black,
)

private val LightColorScheme = lightColorScheme(
    primary = VodafoneCrimson,
    onPrimary = Color.White,
    primaryContainer = VodafoneSoftRose,
    onPrimaryContainer = VodafoneRoseDark,
    secondary = Color(0xFF008738),
    onSecondary = Color.White,
    secondaryContainer = SignalEmeraldContainer,
    onSecondaryContainer = Color(0xFF00210B),
    tertiary = Color(0xFFC75B00),
    onTertiary = Color.White,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = Color(0xFF331500),
    background = AlabasterBg,
    onBackground = TextPrimaryLight,
    surface = AlabasterSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    outline = AlabasterOutline,
    error = VodafoneDeepRed,
    onError = Color.White,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RedCounterTheme(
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
