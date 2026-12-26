package de.bltdefender.hiit

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Orange = Color(0xFFFF4F00)
val Ink = Color(0xFF111214)
val RestBg = Color(0xFF0D0E10)
val RestFg = Color(0xFFECEEF0)

@Composable
fun HiitTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) {
        darkColorScheme(
            primary = Orange,
            onPrimary = Ink,
            background = Color(0xFF141517),
            onBackground = Color(0xFFECEEF0),
            surface = Color(0xFF1E2024),
            onSurface = Color(0xFFECEEF0),
            surfaceVariant = Color(0xFF30343A),
            onSurfaceVariant = Color(0xFFA3A9B1),
            secondaryContainer = Color(0xFF30343A),
            onSecondaryContainer = Color(0xFFECEEF0),
            outline = Color(0xFF4A4F57),
        )
    } else {
        lightColorScheme(
            primary = Orange,
            onPrimary = Ink,
            background = Color(0xFFE9EAEC),
            onBackground = Ink,
            surface = Color(0xFFF7F8F9),
            onSurface = Ink,
            surfaceVariant = Color(0xFFD3D6DA),
            onSurfaceVariant = Color(0xFF555A62),
            secondaryContainer = Color(0xFFD3D6DA),
            onSecondaryContainer = Ink,
            outline = Color(0xFF8A9099),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Hintergrundfarbe der Muskelkarte für Nebenmuskeln. */
@Composable
fun secondaryMuscleColor(): Color = if (isSystemInDarkTheme()) Color(0xFF7B3414) else Color(0xFFFFC7A9)
