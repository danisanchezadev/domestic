package com.majyd.casa.ui.economy

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.majyd.casa.ui.theme.CasaTheme
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.test.TestComposeActivity
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class EconomyResponsiveTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<TestComposeActivity>()

    @Test
    fun movementButtonsStayVisibleAndInsideBoundsAcrossWidthsAndFontScales() {
        var currentWidth by mutableStateOf(320)
        var currentFontScale by mutableStateOf(1f)
        var currentTheme by mutableStateOf(ColorTheme.GREEN)
        var currentDarkTheme by mutableStateOf(false)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, currentFontScale)) {
                CasaTheme(darkTheme = currentDarkTheme, colorTheme = currentTheme) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.width(currentWidth.dp)) {
                            EconomyEntryButtons(onSelect = {}, onExtraordinary = {})
                        }
                    }
                }
            }
        }
        ColorTheme.entries.forEach { theme ->
            listOf(false, true).forEach { dark ->
                listOf(320, 360, 393, 411).forEach { width ->
                    listOf(1f, 1.3f, 1.5f).forEach { fontScale ->
                        currentTheme = theme
                        currentDarkTheme = dark
                        currentWidth = width
                        currentFontScale = fontScale
                        composeRule.waitForIdle()
                        listOf("Ingreso", "Gasto", "Inversión").forEach { label ->
                            val bounds = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
                            composeRule.onNodeWithText(label).assertIsDisplayed()
                            assertTrue("$label sale por la izquierda a $theme / oscuro=$dark / $width dp / $fontScale", bounds.left >= -0.5f)
                            assertTrue("$label sale por la derecha a $theme / oscuro=$dark / $width dp / $fontScale", bounds.right <= width + 0.5f)
                            assertTrue("$label no tiene ancho visible", bounds.width > 0f)
                        }
                        val extraordinary = composeRule.onNodeWithText("extraordinario", substring = true, ignoreCase = true)
                        val extraordinaryBounds = extraordinary.fetchSemanticsNode().boundsInRoot
                        extraordinary.assertIsDisplayed()
                        assertTrue("Gasto extraordinario sale por la izquierda a $theme / oscuro=$dark / $width dp / $fontScale", extraordinaryBounds.left >= -0.5f)
                        assertTrue("Gasto extraordinario sale por la derecha a $theme / oscuro=$dark / $width dp / $fontScale", extraordinaryBounds.right <= width + 0.5f)
                        assertTrue("Gasto extraordinario no tiene ancho visible", extraordinaryBounds.width > 0f)
                    }
                }
            }
        }
    }
}
