package io.github.mhdzli.jooje.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

// Fallback palette for Android 8–11: deep teal with a warm "nest" accent.
private val Light = lightColorScheme(
    primary = Color(0xFF2E6A63),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB4EFE6),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF8A5A1E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDDB8),
    onSecondaryContainer = Color(0xFF2D1600),
    tertiary = Color(0xFF6B5778),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3DAFF),
    onTertiaryContainer = Color(0xFF251431),
    background = Color(0xFFF6FAF8),
    onBackground = Color(0xFF171D1C),
    surface = Color(0xFFF6FAF8),
    onSurface = Color(0xFF171D1C),
    surfaceVariant = Color(0xFFDAE5E2),
    onSurfaceVariant = Color(0xFF3F4947),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C6),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF98D3CA),
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF10504A),
    onPrimaryContainer = Color(0xFFB4EFE6),
    secondary = Color(0xFFFFB961),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF6B4306),
    onSecondaryContainer = Color(0xFFFFDDB8),
    tertiary = Color(0xFFD7BEE4),
    onTertiary = Color(0xFF3B2948),
    tertiaryContainer = Color(0xFF523F5F),
    onTertiaryContainer = Color(0xFFF3DAFF),
    background = Color(0xFF0F1514),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0F1514),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C6),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4947),
)

/** Material 3 theme: wallpaper-based dynamic colour on Android 12+, follows the system light/dark setting. */
@Composable
fun JoojeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/**
 * Fixed colours that tell the kinds of measurement apart in the measurement list.
 * They are not taken from the (possibly dynamic) colour scheme, so they stay
 * distinct whatever the wallpaper; each pair has enough contrast on light and
 * dark surfaces.
 */
data class MeasureColors(val weight: Color, val height: Color, val head: Color, val age: Color)

private val MeasureLight = MeasureColors(
    weight = Color(0xFF1565C0), // blue
    height = Color(0xFF2E7D32), // green
    head = Color(0xFFB34700), // orange
    age = Color(0xFF7B1FA2), // purple
)
private val MeasureDark = MeasureColors(
    weight = Color(0xFF90CAF9),
    height = Color(0xFFA5D6A7),
    head = Color(0xFFFFB74D),
    age = Color(0xFFCE93D8),
)

/** Chooses by the surface colour, so it follows the app theme rather than guessing. */
@Composable
fun measureColors(): MeasureColors =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) MeasureDark else MeasureLight
