package com.gamescheck.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7D5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCBEFDD),
    onPrimaryContainer = Color(0xFF06281B),
    secondary = Color(0xFF4E6355),
    secondaryContainer = Color(0xFFD8EBE1),
    onSecondaryContainer = Color(0xFF10231A),
    tertiary = Color(0xFF8A6A2F),
    tertiaryContainer = Color(0xFFFFEFD0),
    onTertiaryContainer = Color(0xFF4A3A16),
    background = Color(0xFFF7F8FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEDEFF2),
    onSurfaceVariant = Color(0xFF5A6064),
    outline = Color(0xFFB6BCC0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD1AE),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF1F4E3D),
    onPrimaryContainer = Color(0xFFD5F5E6),
    secondary = Color(0xFFB4CCBC),
    secondaryContainer = Color(0xFF33453B),
    onSecondaryContainer = Color(0xFFD8EBE1),
    tertiary = Color(0xFFE8C88A),
    tertiaryContainer = Color(0xFF40331B),
    onTertiaryContainer = Color(0xFFFFEFD0),
    background = Color(0xFF101214),
    surface = Color(0xFF16191C),
    surfaceVariant = Color(0xFF23282B),
    onSurfaceVariant = Color(0xFFB3B9BD),
    outline = Color(0xFF6E7679)
)

@Composable
fun GamesCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
