package com.pixelpro.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PixelBlack = Color(0xFF000000)
val PixelSurface = Color(0xFF131316)
val PixelSurfaceElevated = Color(0xFF1E1F25)
val PixelBlue = Color(0xFFA8C7FA)
val PixelAmber = Color(0xFFFDD663)
val PixelRed = Color(0xFFEA4335)
val PixelGreen = Color(0xFF81C995)
val PixelTextPrimary = Color(0xFFF1F3F4)
val PixelTextSecondary = Color(0xFF9AA0A6)

private val PixelDarkColorScheme = darkColorScheme(
    primary = PixelBlue,
    onPrimary = Color(0xFF062E6F),
    secondary = PixelAmber,
    onSecondary = Color(0xFF281A00),
    background = PixelBlack,
    onBackground = PixelTextPrimary,
    surface = PixelSurface,
    onSurface = PixelTextPrimary,
    surfaceVariant = PixelSurfaceElevated,
    onSurfaceVariant = PixelTextSecondary,
    error = PixelRed
)

@Composable
fun PixelProCameraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PixelDarkColorScheme,
        content = content
    )
}
