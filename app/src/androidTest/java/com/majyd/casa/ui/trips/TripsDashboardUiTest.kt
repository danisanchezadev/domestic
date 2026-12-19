package com.majyd.casa.ui.trips

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.performClick
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.theme.CasaTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

class TripsDashboardUiTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    @Test fun dashboardAndTripSettingsRenderAcrossThemes() {
        var preferences by mutableStateOf(AppPreferences())
        rule.runOnIdle {
            rule.activity.setContent {
                CasaTheme(preferences.darkMode, preferences.colorTheme) {
                    Surface(Modifier.testTag("via08-screen")) {
                        TripsScreen(preferences = preferences, onBack = {})
                    }
                }
            }
        }

        rule.onNodeWithContentDescription("Nuevo viaje").assertIsDisplayed()
        rule.onNodeWithText("En preparación").assertIsDisplayed()
        rule.onNodeWithText("Realizados").assertIsDisplayed()
        for (theme in ColorTheme.entries) {
            rule.runOnIdle { preferences = preferences.copy(colorTheme = theme, darkMode = false) }
            rule.waitForIdle()
            capture("via08-trips-${theme.name.lowercase()}")
        }

        rule.runOnIdle { preferences = preferences.copy(colorTheme = ColorTheme.GREEN, darkMode = false) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
        rule.onNodeWithText("Ajustes de viajes").assertIsDisplayed()
        rule.onNodeWithText("En curso · siempre se muestran todos").assertIsDisplayed()
        capture("via08-settings-green")

        rule.onAllNodesWithText("3")[0].performClick()
        rule.onNodeWithText("Todos").assertIsDisplayed()
        capture("via08-settings-dropdown-green")
    }

    private fun capture(name: String) {
        val bitmap = rule.onNodeWithTag("via08-screen").captureToImage().asAndroidBitmap()
        val directory = requireNotNull(rule.activity.getExternalFilesDir(null))
        File(directory, "$name.png").outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }
}
