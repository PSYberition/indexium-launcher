package com.psyberition.indexium.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Deep navy, deliberately not pure black. */
val NavyBackground = Color(0xFF0B1426)

private val IndexiumColors = darkColorScheme(
    primary = Color.White,
    background = NavyBackground,
    onBackground = Color.White,
    surface = NavyBackground,
    onSurface = Color.White,
)

@Composable
fun IndexiumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = IndexiumColors, content = content)
}
