package com.majyd.casa.ui.trips

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.theme.CasaTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripCoverPanoramaTest {
    @get:org.junit.Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    @Test
    fun portraitLandscapeAndSquareSourcesAllRenderAtTheSamePanoramaRatio() {
        listOf(160 to 320, 320 to 160, 240 to 240).forEach { (width, height) ->
            val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val rendered = TripCoverBitmapCache.render(
                    source = source,
                    scale = 1.4f,
                    offsetX = .15f,
                    offsetY = -.1f,
                    outputWidth = 600,
                )
                assertEquals(600, rendered.width)
                assertEquals(200, rendered.height)
                rendered.recycle()
            } finally {
                source.recycle()
            }
        }
    }

    @Test
    fun cropControlsAreAccessibleAndApplyZoomPanAndReset() {
        val source = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888)
        var accepted: TripCoverImageDraft? = null
        rule.setContent {
            CasaTheme(darkTheme = false, colorTheme = ColorTheme.GREEN) {
                Surface {
                    TripCoverCropDialog(
                        sessionKey = "crop-accessibility-test",
                        bitmap = source,
                        initialScale = 1.5f,
                        initialOffsetX = 0f,
                        initialOffsetY = 0f,
                        onAccept = { accepted = it },
                        onDismiss = {},
                    )
                }
            }
        }

        val zoomOut = rule.onNodeWithContentDescription("Alejar fotografía")
        zoomOut.assertIsDisplayed()
        assertAtLeast48Dp(zoomOut)
        val zoomIn = rule.onNodeWithContentDescription("Acercar fotografía")
        zoomIn.assertIsDisplayed()
        assertAtLeast48Dp(zoomIn)
        val reset = rule.onNodeWithContentDescription("Restablecer encuadre")
        reset.assertIsDisplayed()
        assertAtLeast48Dp(reset)
        rule.onNodeWithContentDescription("Mover fotografía a la izquierda").performClick()
        rule.onNodeWithContentDescription("Mover fotografía abajo").performClick()
        reset.performClick()
        rule.onNodeWithContentDescription("Alejar fotografía").performClick()
        rule.onNodeWithContentDescription("Mover fotografía a la derecha").performClick()
        rule.onNodeWithText("Usar foto").performClick()
        rule.waitUntil(5_000) { accepted != null }

        assertEquals(1f, requireNotNull(accepted).scale, 0.001f)
        assertEquals(.08f, requireNotNull(accepted).offsetX, 0.001f)
        assertEquals(0f, requireNotNull(accepted).offsetY, 0.001f)
    }

    private fun assertAtLeast48Dp(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().touchBoundsInRoot
        val minimum = with(rule.density) { 48.dp.toPx() }
        assert(bounds.width >= minimum && bounds.height >= minimum) {
            "Interactive bounds ${bounds.width}x${bounds.height}px are smaller than 48dp (${minimum}px)"
        }
    }
}
