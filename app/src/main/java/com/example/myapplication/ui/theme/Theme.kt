package com.example.myapplication.ui.theme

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
    primary = VertPrincipal,
    secondary = VertClair,
    tertiary = Moutarde,
    background = Color(0xFF121212),
    surface = Color(0xFF121212),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = VertPrincipal,
    secondary = VertClair,
    tertiary = Moutarde,
    background = FondEcran,
    surface = Color.White,
    primaryContainer = Color(0xFFDDEBDB),
    onPrimaryContainer = Color(0xFF183622),
    secondaryContainer = Color(0xFFE3EDDF),
    onSecondaryContainer = Color(0xFF203A28),
    surfaceVariant = Color(0xFFE9EEE6),
    onSurfaceVariant = Color(0xFF455548),
    surfaceContainer = Color(0xFFF0F3EC),
    surfaceContainerLow = Color(0xFFF8FAF5),
    surfaceContainerHigh = Color(0xFFE6EDE3),
    outline = Color(0xFF657767),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.Black,
    onBackground = Color.Black,
    onSurface = Color.Black,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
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
