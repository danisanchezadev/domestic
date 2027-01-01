package com.majyd.casa.ui.plans

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.ui.home.homePalette
import org.junit.Assert.assertEquals
import org.junit.Test

class PlansThemeTest {
    @Test
    fun allThemeVariantsUseTheirOwnHomePaletteForMaterialRoles() {
        listOf(
            ColorTheme.GREEN to false,
            ColorTheme.GREEN to true,
            ColorTheme.PURPLE to false,
            ColorTheme.PURPLE to true,
            ColorTheme.ULTRAMAR to false,
            ColorTheme.ULTRAMAR to true,
        ).forEach { (theme, dark) ->
            val palette = homePalette(theme, dark)
            val base = if (dark) darkColorScheme() else lightColorScheme()
            val result = planColorScheme(base, palette)

            assertEquals(palette.accent, result.primary)
            assertEquals(palette.secondary, result.secondary)
            assertEquals(palette.background, result.background)
            assertEquals(palette.surface, result.surface)
            assertEquals(palette.accentSoft, result.primaryContainer)
            assertEquals(palette.secondarySoft, result.secondaryContainer)
        }
    }
}
