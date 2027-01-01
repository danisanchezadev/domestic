package com.majyd.casa.ui.plans

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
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
    val onAccent = if (palette.accent.luminance() > 0.5f) palette.background else palette.surface
    val onSecondary = if (palette.secondary.luminance() > 0.5f) palette.background else palette.surface
    return base.copy(
        primary = palette.accent,
        onPrimary = onAccent,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.onSurface,
        secondary = palette.secondary,
        onSecondary = onSecondary,
        secondaryContainer = palette.secondarySoft,
        onSecondaryContainer = palette.onSurface,
        tertiary = palette.accent,
        onTertiary = onAccent,
        background = palette.background,
        onBackground = palette.onSurface,
        surface = palette.surface,
        onSurface = palette.onSurface,
        surfaceVariant = palette.accentSoft,
        onSurfaceVariant = palette.onSurface.copy(alpha = 0.76f),
        outline = palette.border,
        outlineVariant = palette.border.copy(alpha = 0.65f),
    )
}
