package com.example.foldersync.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF65D99A),
    onPrimary = Color(0xFF0B1A12),
    primaryContainer = Color(0xFF2C4A3A),
    onPrimaryContainer = Color(0xFFB8F2D2),
    background = Color(0xFF101714),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C2922),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF243029),
    onSurfaceVariant = Color(0xFFA5B5AA),
    outline = Color(0xFF3A4A41),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2A0A0A)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2E7D5B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8EBD8),
    onPrimaryContainer = Color(0xFF0D2E1F),
    background = Color(0xFFF5F9F6),
    onBackground = Color(0xFF141A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141A16),
    surfaceVariant = Color(0xFFE7F0EA),
    onSurfaceVariant = Color(0xFF4A5A50),
    outline = Color(0xFFC2CEC6),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun FolderSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}