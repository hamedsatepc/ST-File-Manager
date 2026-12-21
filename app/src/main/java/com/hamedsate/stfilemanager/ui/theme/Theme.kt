package com.hamedsate.stfilemanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PsychedelicNight = darkColorScheme(
    primary = Color(0xFFFF4FD8),
    onPrimary = Color(0xFF2B0928),
    primaryContainer = Color(0xFF6D1A66),
    onPrimaryContainer = Color(0xFFFFD7F7),
    secondary = Color(0xFF55F5D0),
    onSecondary = Color(0xFF00382E),
    secondaryContainer = Color(0xFF075548),
    onSecondaryContainer = Color(0xFFB5FFEC),
    tertiary = Color(0xFFFFD34E),
    onTertiary = Color(0xFF3B2A00),
    background = Color(0xFF100B19),
    onBackground = Color(0xFFFFF0FC),
    surface = Color(0xFF1B1025),
    onSurface = Color(0xFFFFF0FC),
    surfaceVariant = Color(0xFF30203D),
    onSurfaceVariant = Color(0xFFE6C9EA),
    outline = Color(0xFF9B6BA4),
    error = Color(0xFFFFB4AB)
)

@Composable
fun STFileManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PsychedelicNight,
        typography = MaterialTheme.typography,
        content = content
    )
}
