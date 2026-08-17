package com.agenticseek.app.ui.theme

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

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF0B1220),
    primaryContainer = Color(0xFF1F3350),
    onPrimaryContainer = Color(0xFFD7E3FC),
    background = Color(0xFF0D0D11),
    surface = Color(0xFF14141A),
    surfaceVariant = Color(0xFF1E1E27)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2C5FBF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E3FC),
    onPrimaryContainer = Color(0xFF0B1220),
    background = Color(0xFFFAFAFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEEFF3)
)

@Composable
fun AgenticSeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = when {
        // Material You on Android 12+, falling back to the palette above.
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
