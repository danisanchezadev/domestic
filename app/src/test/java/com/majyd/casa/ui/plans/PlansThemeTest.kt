package com.majyd.casa.ui.plans

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.ui.home.homePalette
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansThemeTest {
    @Test
    fun allSixThemeVariantsProvideReadableForegroundsAndVisibleControlOutlines() {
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

            assertTrue("Primary content contrast $theme / dark=$dark", contrastRatio(result.primary, result.onPrimary) >= 4.5)
            assertTrue("Secondary content contrast $theme / dark=$dark", contrastRatio(result.secondary, result.onSecondary) >= 4.5)
            assertTrue("Body text on background $theme / dark=$dark", contrastRatio(result.background, result.onBackground) >= 4.5)
            assertTrue("Body text on surface $theme / dark=$dark", contrastRatio(result.surface, result.onSurface) >= 4.5)
            assertTrue("Body text on selected surface $theme / dark=$dark", contrastRatio(result.surfaceContainerHigh, result.onSurface) >= 4.5)
            assertTrue("Field/control outline $theme / dark=$dark", contrastRatio(result.surface, result.outline) >= 3.0)
            assertTrue(result.surfaceContainer == palette.surface)
        }
    }
}
