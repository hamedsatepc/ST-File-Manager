package com.hamedsate.stfilemanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PurpleNight = darkColorScheme(
    primary = Color(0xFFD0B4FF),
    onPrimary = Color(0xFF2A1745),
    primaryContainer = Color(0xFF4C3475),
    onPrimaryContainer = Color(0xFFF0E5FF),
    secondary = Color(0xFFD7C0F2),
    onSecondary = Color(0xFF352449),
    background = Color(0xFF100E15),
    onBackground = Color(0xFFF0EAF6),
    surface = Color(0xFF191620),
    onSurface = Color(0xFFF0EAF6),
    surfaceVariant = Color(0xFF292332),
    onSurfaceVariant = Color(0xFFD0C5DD),
    outline = Color(0xFF756B80),
    error = Color(0xFFFFB4AB)
)

@Composable
fun STFileManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PurpleNight,
        typography = MaterialTheme.typography,
        content = content
    )
}
