package com.majyd.casa.ui.plans

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.ui.home.HomePalette
import com.majyd.casa.ui.home.homePalette

@Composable
internal fun PlansTheme(theme: ColorTheme, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val palette = homePalette(theme, base.background.luminance() < 0.5f)
    MaterialTheme(
        colorScheme = planColorScheme(base, palette),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

internal fun planColorScheme(base: ColorScheme, palette: HomePalette): ColorScheme {
    val onAccent = bestContrast(palette.accent, palette.onSurface, palette.surface)
    return base.copy(
        primary = palette.accent,
        onPrimary = onAccent,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.onSurface,
        secondary = palette.accent,
        onSecondary = onAccent,
        secondaryContainer = palette.secondarySoft,
        onSecondaryContainer = palette.onSurface,
        tertiary = palette.accent,
        onTertiary = onAccent,
        background = palette.background,
        onBackground = palette.onSurface,
        surface = palette.surface,
        onSurface = palette.onSurface,
        surfaceVariant = palette.accentSoft,
        onSurfaceVariant = palette.onSurface,
        outline = bestContrast(palette.surface, palette.border, palette.accent),
        outlineVariant = bestContrast(palette.surface, palette.border, palette.accent),
        surfaceContainerLowest = palette.surface,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.accentSoft,
        surfaceContainerHighest = palette.accentSoft,
    )
}

internal fun bestContrast(background: Color, first: Color, second: Color): Color =
    if (contrastRatio(background, first) >= contrastRatio(background, second)) first else second

internal fun contrastRatio(first: Color, second: Color): Double {
    val firstLuminance = first.luminance().toDouble()
    val secondLuminance = second.luminance().toDouble()
    val lighter = maxOf(firstLuminance, secondLuminance)
    val darker = minOf(firstLuminance, secondLuminance)
    return (lighter + 0.05) / (darker + 0.05)
}
