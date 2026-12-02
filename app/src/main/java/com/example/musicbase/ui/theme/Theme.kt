package com.example.musicbase.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundDark = Color(0xFF0C0E13)
val SurfaceDark = Color(0xFF14171D)
val TextPrimary = Color(0xFFE8EAED)
val TextMuted = Color(0xFFA3A8B3)
val AccentOrange = Color(0xFFF08A4B)
val OutlineDark = Color(0xFF262B36)

private val MusicBaseDarkColors = darkColorScheme(
    primary = AccentOrange,
    onPrimary = BackgroundDark,
    secondary = AccentOrange,
    onSecondary = BackgroundDark,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = TextMuted,
    surfaceContainer = SurfaceDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark,
)

@Composable
fun MusicBaseTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MusicBaseDarkColors,
        content = content,
    )
}
