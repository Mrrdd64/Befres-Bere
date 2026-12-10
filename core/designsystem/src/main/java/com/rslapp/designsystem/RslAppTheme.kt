package com.rslapp.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF315C74),
    onPrimary = Color.White,
    secondary = Color(0xFF527A72),
    background = Color(0xFFF6F8FA),
    surface = Color.White
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CCBE2),
    secondary = Color(0xFFA8D0C5)
)

@Composable
fun RslAppTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
