package com.example.ui.theme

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

private val DarkColorScheme =
  darkColorScheme(
    primary = ForestPrimaryLight,
    onPrimary = ForestOnPrimaryDark,
    primaryContainer = ForestPrimary,
    onPrimaryContainer = ForestContainer,
    secondary = SageSecondaryLight,
    onSecondary = ForestOnPrimaryDark,
    secondaryContainer = SageSecondary,
    onSecondaryContainer = SageContainer,
    background = DeepForestBackground,
    onBackground = Color(0xFFE5EAE7),
    surface = DeepForestSurface,
    onSurface = Color(0xFFE5EAE7),
    surfaceContainerLow = Color(0xFF1A2521),
    surfaceContainer = Color(0xFF202D28),
    surfaceContainerHigh = Color(0xFF283732),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = ForestOnContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = SageOnContainer,
    background = WarmCreamBackground,
    onBackground = Color(0xFF171D1B),
    surface = WarmCreamBackground,
    onSurface = Color(0xFF171D1B),
    surfaceContainerLow = Color(0xFFF4F1EB),
    surfaceContainer = Color(0xFFEEEAE2),
    surfaceContainerHigh = Color(0xFFE7E2D9),
  )

@Composable
fun CouchLoopTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
