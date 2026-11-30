package com.gamescheck.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandViolet = Color(0xFF5B46E8)
private val BrandVioletLight = Color(0xFF8B5CF6)
private val DoneGreen = Color(0xFF0DA271)
private val DoneGreenDark = Color(0xFF6FE0B0)

private val LightColors = lightColorScheme(
    primary = BrandViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DEFF),
    onPrimaryContainer = Color(0xFF1B1147),
    secondary = Color(0xFF5B5478),
    secondaryContainer = Color(0xFFE7E1F8),
    onSecondaryContainer = Color(0xFF1B1730),
    tertiary = Color(0xFF8A6A2F),
    tertiaryContainer = Color(0xFFFFEFD0),
    onTertiaryContainer = Color(0xFF4A3A16),
    background = Color(0xFFF8F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEECF4),
    onSurfaceVariant = Color(0xFF5D5A6B),
    outline = Color(0xFFB9B5C7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9A8FF),
    onPrimary = Color(0xFF2A1B66),
    primaryContainer = Color(0xFF3A2C7A),
    onPrimaryContainer = Color(0xFFE4DEFF),
    secondary = Color(0xFFC8C0E0),
    secondaryContainer = Color(0xFF3A3450),
    onSecondaryContainer = Color(0xFFE7E1F8),
    tertiary = Color(0xFFE8C88A),
    tertiaryContainer = Color(0xFF40331B),
    onTertiaryContainer = Color(0xFFFFEFD0),
    background = Color(0xFF121016),
    surface = Color(0xFF17151C),
    surfaceVariant = Color(0xFF262330),
    onSurfaceVariant = Color(0xFFB7B2C4),
    outline = Color(0xFF6E6880)
)

/** 「完成」语义色：绿勾、满进度等，和品牌紫区分开 */
@Composable
fun doneColor(): Color = if (isSystemInDarkTheme()) DoneGreenDark else DoneGreen

@Composable
fun GamesCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
