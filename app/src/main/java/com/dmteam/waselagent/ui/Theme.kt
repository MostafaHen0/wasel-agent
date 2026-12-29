package com.dmteam.waselagent.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF070B14)
val CardDark = Color(0xFF111827)
val NeonCyan = Color(0xFF00E5FF)
val NeonViolet = Color(0xFF8B5CF6)
val SafeGreen = Color(0xFF10B981)
val WarnAmber = Color(0xFFF59E0B)

private val WaselColors = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonViolet,
    background = BgDark,
    surface = CardDark,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun WaselTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WaselColors, content = content)
}
