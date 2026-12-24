package com.majyd.casa.ui.icons

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.ui.navigation.CasaNavHost
import com.majyd.casa.ui.theme.CasaTheme
import java.io.File
import androidx.compose.ui.text.TextLayoutResult
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.ui.tasks.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VisualAuditTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    private fun capture(name: String, dialog: Boolean = false) {
        val args = InstrumentationRegistry.getArguments()
        val captureRequested = args.getString("ico04") == "true" ||
            (args.getString("ico04DarkDishScreens") == "true" &&
                (name.startsWith("recipe_book-") || name.startsWith("dishes-")))
        if (!captureRequested) return
        val node = if (dialog) rule.onNode(isDialog()) else rule.onNodeWithTag("preview")
        val image = node.captureToImage().asAndroidBitmap()
        val evidenceDir = rule.activity.getExternalFilesDir(null) ?: rule.activity.cacheDir
        File(evidenceDir, "ico04-$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private val counts = mapOf("Mis tareas" to "12", "Sin dueño" to "1", "Ver todas" to "125", "Todos" to "0")

    private fun singleLine(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(results) }
        val result = results.single()
        assertTrue("$text: ${result.lineCount} lines, ${result.size}, width overflow=${result.didOverflowWidth}, height overflow=${result.didOverflowHeight}",
            result.lineCount == 1 && !result.didOverflowHeight && !result.isLineEllipsized(0) &&
                result.getLineEnd(0, visibleEnd = true) == text.length &&
                result.getLineLeft(0) >= -1f && result.getLineRight(0) <= result.size.width + 1f)
    }

    @Test fun taskMatrix() {
        var width by mutableIntStateOf(320)
        var scale by mutableFloatStateOf(1f)
        var prefs by mutableStateOf(AppPreferences())
        val state = TasksUiState(
            household = HouseholdState(assignedPersonId = "test"),
            minePending = 12, unassignedPending = 1, totalPending = 125, everyonePending = 0,
        )
        rule.runOnIdle {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                    CasaTheme(prefs.darkMode, prefs.colorTheme) {
                        Surface(Modifier.size(width.dp, 840.dp).testTag("preview")) {
                            Column {
                                TasksHeader({}, {})
                                Box(Modifier.padding(16.dp)) { TaskOverview(state, {}, {}, {}) }
                            }
                        }
                    }
                }
            }
        }
        for (dark in listOf(false, true)) for (theme in ColorTheme.entries) {
            for (w in listOf(320, 360, 400)) for (font in listOf(1f, 1.2f, 1.5f)) {
                rule.runOnIdle {
                    prefs = prefs.copy(colorTheme = theme, darkMode = dark)
                    width = w
                    scale = font
                }
                if (theme == ColorTheme.GREEN && !dark) capture("matrix-$w-$font")
                singleLine("Tareas")
                singleLine("Archivar completadas")
                counts.forEach { (label, count) ->
                    singleLine(label)
                    singleLine(count)
                    val a = rule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    val b = rule.onNodeWithText(count, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    assertTrue("$label $count at $w/$font", a.right <= b.left && a.top < b.bottom && a.bottom > b.top)
                }
                if (w == 320 && font == 1.5f || w == 400 && font == 1f) capture("counts-$theme-$dark-$w")
            }
        }
    }

    @Test fun illustratedRoutes() {
        lateinit var nav: NavHostController
        var width by mutableIntStateOf(320)
        var scale by mutableFloatStateOf(1f)
        var prefs by mutableStateOf(AppPreferences(setupCompleted = true))
        rule.runOnIdle {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                    CasaTheme(prefs.darkMode, prefs.colorTheme) {
                        nav = rememberNavController()
                        Surface(Modifier.size(width.dp, 840.dp).testTag("preview")) {
                            CasaNavHost(preferences = prefs, navController = nav)
                        }
                    }
                }
            }
        }
        val full = InstrumentationRegistry.getArguments().getString("ico04") == "true"
        for (route in listOf("trips", "calendar", "calendar_settings", "recipe_book", "economy", "dishes")) {
            rule.runOnIdle { nav.navigate(route) }
            if (route == "trips") {
                rule.waitUntil(10_000) {
                    rule.onAllNodesWithContentDescription("Nuevo viaje", useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                rule.onNodeWithContentDescription("Nuevo viaje", useUnmergedTree = true).performClick()
            }
            for (dark in listOf(false, true)) for ((i, theme) in ColorTheme.entries.withIndex()) {
                if (!full && (i != 0 || !dark)) continue
                rule.runOnIdle {
                    prefs = prefs.copy(colorTheme = theme, darkMode = dark)
                    width = listOf(320, 360, 400)[i]
                    scale = listOf(1.5f, 1.2f, 1f)[i]
                }
                rule.waitForIdle()
                if (route == "trips") rule.onNodeWithText("Nuevo viaje").assertIsDisplayed()
                if (route == "recipe_book") singleLine("Recetario")
                if (route == "economy") rule.waitUntil(10_000) {
                    rule.onAllNodesWithText("Ingresos").fetchSemanticsNodes().isNotEmpty()
                }
                capture("$route-$theme-$dark")
            }
            rule.runOnIdle { nav.popBackStack() }
        }
    }
}
