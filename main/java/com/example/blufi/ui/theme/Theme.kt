package com.example.blufi.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = MeshAccent,
    primaryContainer = MeshAccent.copy(alpha = 0.18f),
    secondary = MeshAccentSecondary,
    tertiary = MeshAccentTertiary,
    background = MeshDarkBackground,
    surface = MeshDarkSurface,
    surfaceVariant = MeshDarkSurfaceAlt,
    onPrimary = Color(0xFF081108),
    onBackground = Color(0xFFF5F8FC),
    onSurface = Color(0xFFF5F8FC),
    onSurfaceVariant = Color(0xFFA9B5C7),
    outline = MeshDarkStroke
)

private val LightColorScheme = lightColorScheme(
    primary = MeshAccentTertiary,
    primaryContainer = MeshAccent.copy(alpha = 0.14f),
    secondary = MeshAccentSecondary,
    tertiary = MeshAccent,
    background = MeshLightBackground,
    surface = MeshLightSurface,
    surfaceVariant = MeshLightSurfaceAlt,
    onPrimary = Color.White,
    onBackground = Color(0xFF0E1824),
    onSurface = Color(0xFF0E1824),
    onSurfaceVariant = Color(0xFF5C6A7D),
    outline = MeshLightStroke
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun MeshSecureTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
