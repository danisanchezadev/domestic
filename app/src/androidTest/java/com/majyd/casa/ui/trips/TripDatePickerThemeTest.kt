package com.majyd.casa.ui.trips

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.material3.Surface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import com.majyd.casa.ui.theme.CasaTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripDatePickerThemeTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    @Test
    fun datePickerUsesCasaThemeAcrossAllThemeAndBrightnessVariants() {
        val selectedEpochDay = LocalDate.of(2150, 6, 15).toEpochDay()
        var colorTheme by mutableStateOf(ColorTheme.GREEN)
        var darkTheme by mutableStateOf(false)
        var renderedPrimary by mutableStateOf(androidx.compose.ui.graphics.Color.Unspecified)
        var committedDate: Long? = null
        var dismissed = false

        rule.setContent {
            CasaTheme(darkTheme = darkTheme, colorTheme = colorTheme) {
                val primary = MaterialTheme.colorScheme.primary
                SideEffect { renderedPrimary = primary }
                Surface(Modifier.testTag("theme-test-host")) {
                    DomesticDatePickerDialog(
                        initialDateEpochDay = selectedEpochDay,
                        onDateSelected = { committedDate = it },
                        onDismiss = { dismissed = true },
                    )
                }
            }
        }

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                rule.runOnIdle {
                    colorTheme = theme
                    darkTheme = dark
                }
                rule.waitForIdle()
                rule.onNodeWithTag("domestic-date-picker-dialog").assertIsDisplayed()
                rule.onNodeWithTag("domestic-date-picker-calendar").assertIsDisplayed()
                rule.onNodeWithText("Aceptar").assertIsDisplayed()
                rule.onNodeWithText("Cancelar").assertIsDisplayed()
                assertEquals("Unexpected Domestic primary token for $theme dark=$dark", expectedPrimary(theme, dark), renderedPrimary)
            }
        }

        rule.onNodeWithText("Aceptar").performClick()
        rule.waitUntil(5_000) { dismissed }
        assertEquals(selectedEpochDay, committedDate)
    }

    @Test
    fun optionalDateCanBeClearedWithoutChangingPickerTheme() {
        var wasCleared = false
        var dismissed = false
        rule.setContent {
            CasaTheme {
                DomesticDatePickerDialog(
                    initialDateEpochDay = LocalDate.of(2150, 6, 15).toEpochDay(),
                    onDateSelected = {},
                    onClear = { wasCleared = true; dismissed = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        rule.onNodeWithText("Quitar fecha").assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { dismissed }
        assertTrue(wasCleared)
    }

    private fun expectedPrimary(theme: ColorTheme, dark: Boolean): Color = when (theme) {
        ColorTheme.GREEN -> if (dark) Color(0xFFB6D0B9) else Color(0xFF4F6F52)
        ColorTheme.PURPLE -> if (dark) Color(0xFFD5B9EC) else Color(0xFF76558F)
        ColorTheme.ULTRAMAR -> if (dark) Color(0xFFBBD3F0) else Color(0xFF315D8C)
    }

}
