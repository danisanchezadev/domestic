package com.majyd.casa.sync

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceSaveResult
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Creates synthetic metadata and real private-store bytes only in an explicitly opted-in QA profile. */
@RunWith(AndroidJUnit4::class)
class RealLocalWifiAttachmentSeederTest {
    @Test
    fun seedSyntheticCoverAndPdf() = runTest {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("casa_attachment_seed") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = EntryPointAccessors.fromApplication(context, SyncAppEntryPoint::class.java)
        val repository = entryPoint.tripRepository()
        val image = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888)
        val jpeg = java.io.ByteArrayOutputStream().use { output ->
            image.compress(Bitmap.CompressFormat.JPEG, 85, output)
            output.toByteArray()
        }
        image.recycle()
        val coverId = repository.importTripCover(jpeg)
        val today = LocalDate.now().toEpochDay()
        val trip = repository.saveTripWithCover(
            id = null,
            expectedVersion = null,
            name = "ARC03 QA ${System.currentTimeMillis()}",
            destination = "QA local",
            startDate = today + 3,
            endDate = today + 5,
            participantIds = emptySet(),
            notes = "Fixture sintético de sincronización",
            coverAttachmentId = coverId,
            cropScale = 1f,
            cropOffsetX = 0f,
            cropOffsetY = 0f,
        )
        assertNotNull(trip)

        val service = TripServiceItem(
            id = "",
            tripId = trip!!.id,
            type = com.majyd.casa.data.model.TripServiceType.OTHER,
            title = "Documento ARC03 QA",
        )
        assertTrue(repository.saveService(null, service) == TripServiceSaveResult.SAVED)
        val savedService = repository.observeServices(trip.id).first()
            .first { it.title == service.title }
        val pdfFile = File(context.cacheDir, "arc03-qa-${System.currentTimeMillis()}.pdf")
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(300, 180, 1).create())
            page.canvas.drawText("Domestic ARC03 QA", 24f, 60f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f })
            pdf.finishPage(page)
            pdfFile.outputStream().use(pdf::writeTo)
        } finally {
            pdf.close()
        }
        val pdfUri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val document = repository.addServiceDocument(savedService.id, pdfUri, pdfFile.name, "application/pdf")
        assertNotNull(document)

        println("ARC03_QA_ATTACHMENT tripId=${trip.id} coverId=$coverId documentId=${document!!.id} documentHash=${document.sha256} pdfBytes=${document.byteSize}")
    }
}
