package com.first.fileexplorer.ui.theme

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
    primary = Color(0xFFD3B27C),
    secondary = Color(0xFFB49A7E),
    tertiary = Color(0xFFC79384),
    background = Color(0xFF141517),
    surface = Color(0xFF1D1F22),
    surfaceVariant = Color(0xFF292B2F),
    onPrimary = Color(0xFF241B0F),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6D5B45),
    secondary = Color(0xFF90785E),
    tertiary = Color(0xFFA5715F),
    background = Color(0xFFFAF8F4),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEE9E0),
    onPrimary = Color.White,
)

@Composable
fun FileExplorerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        content = content,
    )
}
