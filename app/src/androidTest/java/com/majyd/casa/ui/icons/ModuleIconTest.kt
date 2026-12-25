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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModuleIconTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    private fun capture(name: String, dialog: Boolean = false) {
        if (InstrumentationRegistry.getArguments().getString("ico02") != "true") return
        val node = if (dialog) rule.onNode(isDialog()) else rule.onNodeWithTag("preview")
        val image = node.captureToImage().asAndroidBitmap()
        File(rule.activity.cacheDir, "ico02-$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun themedCatalogue() {
        var prefs by mutableStateOf(AppPreferences())
        rule.runOnIdle {
            rule.activity.setContent {
                CasaTheme(prefs.darkMode, prefs.colorTheme) {
                    Surface(Modifier.testTag("preview")) {
                        Column {
                            DomesticIcons.entries.chunked(5).forEach { icons ->
                                Row {
                                    icons.forEach {
                                        DomesticIcon(it, it.name, Modifier.padding(4.dp).size(28.dp), androidx.compose.material3.MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (dark in listOf(false, true)) for (theme in ColorTheme.entries) {
            rule.runOnIdle { prefs = prefs.copy(colorTheme = theme, darkMode = dark) }
            rule.onNodeWithContentDescription("Back").assertIsDisplayed()
            rule.onNodeWithContentDescription("Collapse").assertIsDisplayed()
            capture("${theme.name}-$dark")
        }
    }

    @Test fun moduleNavigation() {
        lateinit var nav: NavHostController
        var prefs by mutableStateOf(AppPreferences(setupCompleted = true))
        var compact by mutableStateOf(false)
        rule.runOnIdle {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, if (compact) 1.2f else 1f)) {
                    CasaTheme(prefs.darkMode, prefs.colorTheme) {
                        nav = rememberNavController()
                        Surface(Modifier.size(if (compact) 320.dp else 400.dp, 840.dp).testTag("preview")) {
                            CasaNavHost(preferences = prefs, navController = nav)
                        }
                    }
                }
            }
        }
        fun checkRoute(route: String) {
            rule.runOnIdle { assertEquals(route, nav.currentDestination?.route) }
        }
        fun click(label: String) = rule.onNodeWithContentDescription(label).performClick()
        val routes = listOf("shopping", "tasks", "calendar", "recipe_book", "menu", "economy", "contacts", "trips", "settings", "sync")
        routes.forEachIndexed { index, route ->
            rule.runOnIdle {
                compact = index % 2 == 1
                prefs = prefs.copy(colorTheme = ColorTheme.entries[index % 3], darkMode = index % 2 == 1)
                nav.navigate(route)
            }
            checkRoute(route)
            capture(route)
            when (route) {
                "shopping" -> {
                    rule.onNodeWithText("Crear lista").performClick()
                    rule.onNodeWithContentDescription("Adjuntar imagen").assertIsDisplayed()
                    capture("create")
                }
                "calendar" -> {
                    click("Mes siguiente")
                    click("Mes anterior")
                    click("Ajustes de agenda")
                    checkRoute("calendar_settings")
                    capture("calendar-settings")
                    click("Volver")
                    checkRoute(route)
                }
                "economy" -> {
                    click("Mes siguiente")
                    click("Mes anterior")
                    val liquidityHelp = hasContentDescription("Ayuda sobre liquidez")
                    rule.waitUntil(10_000) {
                        runCatching {
                            rule.onNode(hasScrollAction()).performScrollToNode(liquidityHelp)
                            rule.onNode(liquidityHelp).assertIsDisplayed()
                            true
                        }.getOrDefault(false)
                    }
                    rule.onNode(liquidityHelp).performClick()
                    capture("help", dialog = true)
                    rule.onNodeWithText("Entendido").performClick()
                }
                "contacts" -> {
                    click("Anadir contacto")
                    capture("contact-form", dialog = true)
                    rule.onNodeWithText("Cancelar").performClick()
                    click("Gestionar categorias")
                    rule.onNodeWithText("Cerrar").performClick()
                }
                "trips" -> {
                    val newTrip = hasContentDescription("Nuevo viaje")
                    rule.waitUntil(10_000) {
                        runCatching {
                            rule.onNode(hasScrollAction()).performScrollToNode(newTrip)
                            rule.onNode(newTrip, useUnmergedTree = true).assertExists()
                            true
                        }.getOrDefault(false)
                    }
                    rule.onNodeWithContentDescription("Nuevo viaje", useUnmergedTree = true).performClick()
                    capture("trip-form")
                    click("Volver")
                    rule.onNodeWithContentDescription("Nuevo viaje", useUnmergedTree = true).assertIsDisplayed()
                }
                "menu" -> {
                    rule.onNodeWithText("Catalogo de platos").performClick()
                    checkRoute("dishes")
                    click("Volver")
                    checkRoute(route)
                }
            }
            click("Volver")
            checkRoute("home")
        }
    }
}
