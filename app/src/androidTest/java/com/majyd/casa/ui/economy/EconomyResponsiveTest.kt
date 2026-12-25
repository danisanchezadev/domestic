package com.majyd.casa.ui.economy

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.unit.dp
import com.majyd.casa.ui.theme.CasaTheme
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyRefundDiagnostic
import com.majyd.casa.data.model.EconomyRefundIssue
import com.majyd.casa.test.TestComposeActivity
import java.io.File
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

    @Test
    fun overRefundWarningShowsAmountsAndReviewActionInEveryThemeMode() {
        var currentTheme by mutableStateOf(ColorTheme.GREEN)
        var currentDarkTheme by mutableStateOf(false)
        var reviewedParent by mutableStateOf<String?>(null)
        val original = EconomyMovement(
            "expense", EconomyMovementType.EXPENSE, 100_000, "home", 20_000,
            origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = 20_000,
        )
        val diagnostic = EconomyRefundDiagnostic(
            originalId = original.id,
            issue = EconomyRefundIssue.OVER_REFUNDED,
            refundIds = listOf("refund-a", "refund-b"),
            originalAmountCents = 100_000,
            registeredRefundCents = 130_000,
            appliedRefundCents = 100_000,
            excessCents = 30_000,
        )
        composeRule.setContent {
            CasaTheme(darkTheme = currentDarkTheme, colorTheme = currentTheme) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    MovementRow(
                        movement = original,
                        categories = listOf(EconomyCategory("home", EconomyMovementType.EXPENSE, "Otros gastos")),
                        onEdit = {},
                        onDelete = {},
                        refundDiagnostic = diagnostic,
                        onReviewRefunds = { reviewedParent = it },
                    )
                }
            }
        }
        ColorTheme.entries.forEach { theme ->
            listOf(false, true).forEach { dark ->
                currentTheme = theme
                currentDarkTheme = dark
                composeRule.waitForIdle()
                composeRule.onNodeWithText("superan en 300,00 €", substring = true).assertIsDisplayed()
                val originalAndRegistered = "Original: ${EconomyViewModel.formatCents(100_000)} · Registradas: ${EconomyViewModel.formatCents(130_000)}"
                composeRule.onNodeWithText(originalAndRegistered).performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithText("Aplicado al ahorro: ${EconomyViewModel.formatCents(100_000)}").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithText("Revisar devoluciones").performScrollTo().assertIsDisplayed().performClick()
                assertTrue("La acción debe conservar el ID del gasto en $theme / oscuro=$dark", reviewedParent == original.id)
                if (InstrumentationRegistry.getArguments().getString("via16cr1_capture") == "true") {
                    val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
                    val directory = composeRule.activity.getExternalFilesDir(null) ?: composeRule.activity.cacheDir
                    File(directory, "via16-c-r1-refund-${theme.name.lowercase()}-$dark.png").outputStream().use {
                        check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    image.recycle()
                }
            }
        }
    }
}
