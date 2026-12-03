package com.serveeasy.ops.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private val light =
    lightColorScheme(
        primary = Color(0xFF285343),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDDE9DF),
        onPrimaryContainer = Color(0xFF183A2B),
        secondary = Color(0xFF64736A),
        background = Color(0xFFF6F7F5),
        onBackground = Color(0xFF1C2420),
        surface = Color.White,
        surfaceVariant = Color(0xFFEFF2EE),
        onSurface = Color(0xFF1C2420),
        outlineVariant = Color(0xFFDDE4DC),
    )
private val dark =
    darkColorScheme(
        primary = Color(0xFFA8D5B5),
        onPrimary = Color(0xFF123426),
        primaryContainer = Color(0xFF284B38),
        onPrimaryContainer = Color(0xFFDDEFE0),
        secondary = Color(0xFFB7C8BC),
        background = Color(0xFF141A16),
        onBackground = Color(0xFFE6EDE7),
        surface = Color(0xFF1D2520),
        surfaceVariant = Color(0xFF29342D),
        onSurface = Color(0xFFE6EDE7),
        outlineVariant = Color(0xFF3F4E43),
    )

@Composable
fun ServeEasyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}

@Composable
fun AppBackground(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        content = content,
    )
}
