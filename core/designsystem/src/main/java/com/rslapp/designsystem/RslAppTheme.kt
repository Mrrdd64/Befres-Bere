package com.rslapp.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ElectricBlue = Color(0xFF2563EB)
private val LightColors = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF102B63),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF101828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFE9EEF7),
    onSurfaceVariant = Color(0xFF526078),
    outline = Color(0xFFD5DCE8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF82A9FF),
    onPrimary = Color(0xFF06245F),
    primaryContainer = Color(0xFF173B80),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = Color(0xFFB7C4DA),
    background = Color(0xFF0B1020),
    surface = Color(0xFF121A2B),
    surfaceVariant = Color(0xFF202B40),
    onSurface = Color(0xFFE8EDF7),
    onSurfaceVariant = Color(0xFFB4C0D4),
    outline = Color(0xFF34425B)
)

@Composable
fun RslAppTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}