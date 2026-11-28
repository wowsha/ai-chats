package com.wowsha.repilot

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF6F5CF6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E4FF),
    onPrimaryContainer = Color(0xFF2A1F8F),
    secondary = Color(0xFF5C5C70),
    onSecondary = Color.White,
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF14141C),
    surface = Color.White,
    onSurface = Color(0xFF14141C),
    surfaceVariant = Color(0xFFEEEEF5),
    onSurfaceVariant = Color(0xFF5C5C70),
    outline = Color(0xFFD0D0DC),
    outlineVariant = Color(0xFFE4E4EE),
    error = Color(0xFFD93B4B),
    errorContainer = Color(0xFFFDE7EA),
    onErrorContainer = Color(0xFF8C1D2B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9D8CFF),
    onPrimary = Color(0xFF1B1240),
    primaryContainer = Color(0xFF2D2570),
    onPrimaryContainer = Color(0xFFE4DEFF),
    secondary = Color(0xFFA9A9BD),
    onSecondary = Color(0xFF14141C),
    background = Color(0xFF0A0A0F),
    onBackground = Color(0xFFEDEDF5),
    surface = Color(0xFF12121A),
    onSurface = Color(0xFFEDEDF5),
    surfaceVariant = Color(0xFF1D1D29),
    onSurfaceVariant = Color(0xFFA9A9BD),
    outline = Color(0xFF3A3A4D),
    outlineVariant = Color(0xFF272735),
    error = Color(0xFFFF6B7A),
    errorContainer = Color(0xFF3A1820),
    onErrorContainer = Color(0xFFFFB3BD)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** mode: "system", "light" (white) or "dark". */
@Composable
fun RepilotTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    // Keep the status bar and navigation bar icons readable in the chosen theme.
    val activity = LocalContext.current as? ComponentActivity
    DisposableEffect(dark) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) {
            SystemBarStyle.dark(transparent)
        } else {
            SystemBarStyle.light(transparent, transparent)
        }
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }

    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = AppShapes,
        content = content
    )
}
