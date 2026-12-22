package com.majyd.casa.ui.trips

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import android.content.Context
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.theme.CasaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking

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
                val maximumNativeWidth = kotlin.math.ceil(minOf(width.toFloat(), height * 3f) / 1.4f).toInt()
                assertEquals(minOf(600, maximumNativeWidth), rendered.width)
                assertEquals(rendered.width / 3, rendered.height)
                rendered.recycle()
            } finally {
                source.recycle()
            }
        }
    }

    @Test
    fun pickerImageBoundsProbeDoesNotTreatExpectedNullDecodeAsUnreadable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "trip-cover-picker-${System.nanoTime()}.jpg")
        val source = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888)
        try {
            FileOutputStream(file).use { output -> check(source.compress(Bitmap.CompressFormat.JPEG, 90, output)) }
            val decoded = decodeTripCover(context, Uri.fromFile(file))
            try {
                assertEquals(480, decoded.width)
                assertEquals(320, decoded.height)
            } finally {
                decoded.recycle()
            }
        } finally {
            source.recycle()
            file.delete()
        }
    }

    @Test
    fun mediaStorePngAndJpegUrisDecodeThroughContentResolver() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val source = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888)
        try {
            listOf(
                Triple("png", "image/png", Bitmap.CompressFormat.PNG),
                Triple("jpg", "image/jpeg", Bitmap.CompressFormat.JPEG),
            ).forEach { (extension, mimeType, format) ->
                val uri = requireNotNull(resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "domestic-cover-test-${System.nanoTime()}.$extension")
                        put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DomesticTest")
                    },
                ))
                try {
                    resolver.openOutputStream(uri)?.use { output ->
                        check(source.compress(format, 90, output))
                    } ?: error("MediaStore no abrió el destino de prueba")

                    val decoded = decodeTripCover(context, uri)
                    try {
                        assertEquals(480, decoded.width)
                        assertEquals(320, decoded.height)
                    } finally {
                        decoded.recycle()
                    }
                } finally {
                    resolver.delete(uri, null, null)
                }
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun cropControlsAreAccessibleAndApplyZoomPanAndReset() {
        val source = Bitmap.createBitmap(800, 200, Bitmap.Config.ARGB_8888)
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

    @Test
    fun portraitCropPanReachesBothEdgesWithoutEmptyPixels() {
        val source = Bitmap.createBitmap(20, 160, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until source.height) {
                val color = when {
                    y < 50 -> android.graphics.Color.RED
                    y < 110 -> android.graphics.Color.GREEN
                    else -> android.graphics.Color.BLUE
                }
                for (x in 0 until source.width) source.setPixel(x, y, color)
            }
            val limits = tripCoverPanLimits(source.width, source.height, 1f)
            assertTrue("Vertical travel should exceed the old +/-1 limit", limits.y > 1f)

            val top = TripCoverBitmapCache.render(source, 1f, 0f, limits.y, 120)
            val bottom = TripCoverBitmapCache.render(source, 1f, 0f, -limits.y, 120)
            try {
                val topCenterX = top.width / 2
                val topCenterY = top.height / 2
                val bottomCenterX = bottom.width / 2
                val bottomCenterY = bottom.height / 2
                assertEquals(android.graphics.Color.RED, top.getPixel(topCenterX, topCenterY))
                assertEquals(android.graphics.Color.BLUE, bottom.getPixel(bottomCenterX, bottomCenterY))
                assertTrue((0 until top.height).all { y -> top.getPixel(topCenterX, y) != android.graphics.Color.TRANSPARENT })
                assertTrue((0 until bottom.height).all { y -> bottom.getPixel(bottomCenterX, y) != android.graphics.Color.TRANSPARENT })
            } finally {
                top.recycle()
                bottom.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun smallCoverRenderDoesNotCreateBitmapLargerThanAvailableCropPixels() {
        val source = Bitmap.createBitmap(60, 30, Bitmap.Config.ARGB_8888)
        try {
            val rendered = TripCoverBitmapCache.render(source, 1f, 0f, 0f, 600)
            try {
                assertEquals(60, rendered.width)
                assertEquals(20, rendered.height)
            } finally {
                rendered.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun cropEditorCapturesAllThemeBrightnessCombinations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val selectedTheme = mutableStateOf(ColorTheme.GREEN)
        val selectedDarkMode = mutableStateOf(false)
        val source = Bitmap.createBitmap(480, 960, Bitmap.Config.ARGB_8888)
        source.eraseColor(android.graphics.Color.rgb(205, 132, 72))
        rule.setContent {
            CasaTheme(darkTheme = selectedDarkMode.value, colorTheme = selectedTheme.value) {
                Surface {
                    TripCoverCropDialog(
                        sessionKey = "crop-visual-${selectedTheme.value.name}-${selectedDarkMode.value}",
                        bitmap = source,
                        initialScale = 1f,
                        initialOffsetX = 0f,
                        initialOffsetY = 0f,
                        onAccept = {},
                        onDismiss = {},
                    )
                }
            }
        }
        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                rule.runOnIdle {
                    selectedTheme.value = theme
                    selectedDarkMode.value = dark
                }
                rule.waitForIdle()
                rule.onNodeWithText("Ajustar carátula").assertIsDisplayed()
                rule.onNodeWithText("Usar foto").assertIsDisplayed()
                rule.onNodeWithContentDescription("Acercar fotografía").assertIsDisplayed()
                val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
                try {
                    val file = File(context.cacheDir, "arc02r2-crop-${theme.name.lowercase()}-${if (dark) "dark" else "light"}.png")
                    file.outputStream().use { output -> check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output)) }
                } finally {
                    screenshot.recycle()
                }
            }
        }
    }

    private fun assertAtLeast48Dp(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().touchBoundsInRoot
        val minimum = with(rule.density) { 48.dp.toPx() }
        assert(bounds.width >= minimum && bounds.height >= minimum) {
            "Interactive bounds ${bounds.width}x${bounds.height}px are smaller than 48dp (${minimum}px)"
        }
    }
}
