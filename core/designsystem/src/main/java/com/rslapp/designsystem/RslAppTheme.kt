package ir.RSL.BefresBere.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DefaultBrandBlue = Color(0xFF315FE8)

private fun lightColors(primary: Color) = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7EDFF),
    onPrimaryContainer = Color(0xFF183477),
    secondary = Color(0xFF596579),
    onSecondary = Color.White,
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF172033),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF172033),
    surfaceVariant = Color(0xFFEBEFF5),
    onSurfaceVariant = Color(0xFF68758A),
    outline = Color(0xFFDCE2EC)
)

private fun darkColors(primary: Color) = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF101A32),
    primaryContainer = Color(0xFF263F78),
    onPrimaryContainer = Color(0xFFE2E9FF),
    secondary = Color(0xFFB7C2D6),
    onSecondary = Color(0xFF263246),
    background = Color(0xFF0D1422),
    surface = Color(0xFF151F30),
    surfaceVariant = Color(0xFF202C40),
    onSurface = Color(0xFFEEF2FA),
    onSurfaceVariant = Color(0xFFABB7CA),
    outline = Color(0xFF344157)
)

@Composable
fun BefresBereTheme(
    darkTheme: Boolean = false,
    primaryColor: Color = DefaultBrandBlue,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkColors(primaryColor) else lightColors(primaryColor),
        content = content
    )
}
