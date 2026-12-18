package com.majyd.casa.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.DashboardCard
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.navigation.AppDestination
import com.majyd.casa.ui.navigation.toDestination
import com.majyd.casa.ui.theme.CasaTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeIconTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    @Test fun themedHome() {
        var prefs by mutableStateOf(AppPreferences())
        var summary by mutableStateOf(HomeSummaryState(pendingTasks = 12, upcomingEvents = 3))
        var width by mutableStateOf(400)
        var scale by mutableStateOf(1f)
        var route = ""
        var syncs = 0
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                CasaTheme(prefs.darkMode, prefs.colorTheme) {
                    Surface(Modifier.size(width.dp, 940.dp).testTag("home")) {
                        HomeContent(prefs, summary, { route = it }) { syncs++ }
                    }
                }
            }
        }
        fun capture(name: String) {
            if (InstrumentationRegistry.getArguments().getString("ico01") != "true") return
            val bitmap = rule.onNodeWithTag("home").captureToImage().asAndroidBitmap()
            File(rule.activity.cacheDir, "ico01-$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        for (dark in listOf(false, true)) for (theme in ColorTheme.entries) {
            rule.runOnIdle { prefs = prefs.copy(colorTheme = theme, darkMode = dark) }
            rule.onNodeWithContentDescription("Compra").assertIsDisplayed()
            rule.onNodeWithText("0").assertDoesNotExist()
            rule.onNodeWithText("12").assertIsDisplayed()
            rule.onNodeWithText("3").assertIsDisplayed()
            capture("${theme.name}-$dark")
        }
        rule.onNodeWithContentDescription("Ajustes").performClick()
        rule.runOnIdle { assertEquals("settings", route) }
        rule.onNodeWithContentDescription("Sincronizar").performClick()
        rule.onNodeWithContentDescription("Sincronizando").assertExists()
        rule.runOnIdle { assertEquals(1, syncs); summary = summary.copy(lastSyncAt = 1L) }
        rule.onNodeWithContentDescription("Sincronizar").assertExists()
        for (card in prefs.dashboardCards) {
            val destination = card.toDestination()
            val node = when (destination) {
                AppDestination.Shopping, AppDestination.Tasks, AppDestination.Calendar ->
                    rule.onNodeWithContentDescription(destination.title)
                AppDestination.Economy -> rule.onNodeWithText("Economía del mes")
                else -> rule.onNodeWithText(destination.title)
            }
            node.performScrollTo().performClick()
            rule.runOnIdle { assertEquals(destination.route, route) }
        }
        rule.runOnIdle {
            width = 320
            scale = 1.2f
            prefs = prefs.copy(hideEconomyOnHome = true, dashboardCards = listOf(
                DashboardCard.TASKS, DashboardCard.SHOPPING, DashboardCard.TRASH, DashboardCard.ECONOMY,
            ))
        }
        rule.onNodeWithContentDescription("Agenda").assertDoesNotExist()
        rule.onNodeWithText("Papelera").assertDoesNotExist()
        rule.onNodeWithText("Economía del mes").assertDoesNotExist()
        val left = rule.onNodeWithContentDescription("Tareas").fetchSemanticsNode().boundsInRoot.left
        assertTrue(left < rule.onNodeWithContentDescription("Compra").fetchSemanticsNode().boundsInRoot.left)
        rule.onNodeWithText("Abrir Economia").performScrollTo().performClick()
        rule.runOnIdle { assertEquals("economy", route) }
        capture("compact")
    }

    @Test fun vectorsLoad() {
        val icons = DomesticIcons.entries
        assertTrue(icons.isNotEmpty())
        icons.forEach {
            val drawable = requireNotNull(rule.activity.getDrawable(it.resource))
            assertTrue(drawable.intrinsicWidth > 0)
            if (it in listOf(DomesticIcons.Back, DomesticIcons.ChevronLeft, DomesticIcons.ChevronRight)) {
                assertTrue(drawable.isAutoMirrored)
            }
            assertEquals(drawable.intrinsicWidth, drawable.intrinsicHeight)
        }
        assertEquals(DomesticIcons.Household, AppDestination.Appliances.icon)
        AppDestination::class.java.declaredClasses.filter {
            AppDestination::class.java.isAssignableFrom(it)
        }.forEach { type ->
            val destination = type.getField("INSTANCE").get(null) as AppDestination
            assertTrue(destination.route, destination.icon in icons)
        }
    }
}
