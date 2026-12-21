package com.hamedsate.stfilemanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PurpleNight = darkColorScheme(
    primary = Color(0xFFC5A8FF),
    onPrimary = Color(0xFF24113F),
    primaryContainer = Color(0xFF4A3272),
    onPrimaryContainer = Color(0xFFEBDDFF),
    secondary = Color(0xFFD0BCEB),
    onSecondary = Color(0xFF34264A),
    background = Color(0xFF100E15),
    onBackground = Color(0xFFEAE3F2),
    surface = Color(0xFF191620),
    onSurface = Color(0xFFEAE3F2),
    surfaceVariant = Color(0xFF292332),
    onSurfaceVariant = Color(0xFFCCC2D8),
    outline = Color(0xFF756B80),
    error = Color(0xFFFFB4AB)
)

@Composable
fun STFileManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PurpleNight, content = content)
}
