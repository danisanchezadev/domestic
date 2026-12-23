package com.majyd.casa.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.majyd.casa.data.repository.TripRepository
import com.majyd.casa.sync.transport.NearbyDevice
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** End-to-end file transfer between two installed apps via the isolated QA AVD host bridge. */
@RunWith(AndroidJUnit4::class)
class RealLocalWifiAttachmentTransferE2eTest {
    @Test
    fun syncsCoverAndPdfAndOpensTheLocalCopy() = runTest {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("casa_attachment_e2e") == "true")
        val host = args.getString("casa_host") ?: error("casa_host es obligatorio")
        val port = args.getString("casa_port")?.toIntOrNull() ?: error("casa_port es obligatorio")
        val hostDeviceId = args.getString("casa_device_id") ?: error("casa_device_id es obligatorio")
        val householdId = args.getString("casa_household_id") ?: error("casa_household_id es obligatorio")
        val tripId = args.getString("casa_trip_id") ?: error("casa_trip_id es obligatorio")
        val coverId = args.getString("casa_cover_id") ?: error("casa_cover_id es obligatorio")
        val documentId = args.getString("casa_document_id") ?: error("casa_document_id es obligatorio")
        val documentSha256 = args.getString("casa_document_sha256") ?: error("casa_document_sha256 es obligatorio")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = EntryPointAccessors.fromApplication(context, SyncAppEntryPoint::class.java)
        val local = entryPoint.deviceManager().ensureDevice()
        assertEquals(householdId, local.householdId)

        val attempt = entryPoint.syncCoordinator().synchronizeManually(
            preferredDevice = NearbyDevice("ARC03-QA-bridge", host, port, householdId, hostDeviceId),
        )
        val fileResult = requireNotNull(attempt.result.attachmentSync) { "No se negoció el canal ARC03" }
        println("ARC03_QA_TRANSFER_RESULT state=${fileResult.state} received=${fileResult.received} sent=${fileResult.sent} unavailable=${fileResult.unavailable} rejected=${fileResult.rejected} batches=${fileResult.batches}")

        val trips = entryPoint.tripRepository().observeTrips().first()
        assertTrue(trips.any { it.id == tripId && it.coverAttachmentId == coverId })
        assertTrue(entryPoint.tripRepository().verifyLocalAttachment(coverId))
        assertTrue(entryPoint.tripRepository().verifyLocalAttachment(documentId))
        val service = entryPoint.tripRepository().observeServices(tripId).first().first { it.documentCount > 0 }
        val document = entryPoint.tripRepository().observeServiceDocuments(service.id).first().first { it.id == documentId }
        assertEquals(documentSha256, document.sha256)
        val opened = entryPoint.tripRepository().openServiceDocument(documentId)
        assertTrue("El PDF recibido no se abre desde el almacén local", opened is TripRepository.ServiceDocumentOpenResult.Ready)
        val uri = (opened as TripRepository.ServiceDocumentOpenResult.Ready).uri
        val prefix = context.contentResolver.openInputStream(uri)!!.use { input -> ByteArray(8).also { input.read(it) } }
        assertEquals("%PDF-1.4", prefix.toString(Charsets.US_ASCII))

        println("ARC03_QA_TRANSFER coverVerified=true pdfVerified=true household=$householdId")
    }

    @Test
    fun receivedAttachmentRemainsLocallyAvailable() = runTest {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("casa_attachment_e2e") == "true")
        val coverId = args.getString("casa_cover_id") ?: error("casa_cover_id es obligatorio")
        val documentId = args.getString("casa_document_id") ?: error("casa_document_id es obligatorio")
        val documentSha256 = args.getString("casa_document_sha256") ?: error("casa_document_sha256 es obligatorio")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = EntryPointAccessors.fromApplication(context, SyncAppEntryPoint::class.java)
        assertTrue(entryPoint.tripRepository().verifyLocalAttachment(coverId))
        assertTrue(entryPoint.tripRepository().verifyLocalAttachment(documentId))
        val repository = entryPoint.tripRepository()
        val trip = repository.observeTrips().first().first { it.coverAttachmentId == coverId }
        val service = repository.observeServices(trip.id).first().first { it.documentCount > 0 }
        val document = repository.observeServiceDocuments(service.id).first().first { it.id == documentId }
        assertTrue("El documento local no está marcado disponible", document.availableLocal)
        assertEquals(documentSha256, document.sha256)
        val opened = repository.openServiceDocument(documentId)
        assertTrue("El PDF no se abre desde el almacén local", opened is TripRepository.ServiceDocumentOpenResult.Ready)
        val uri = (opened as TripRepository.ServiceDocumentOpenResult.Ready).uri
        val prefix = context.contentResolver.openInputStream(uri)!!.use { input -> ByteArray(8).also { input.read(it) } }
        assertEquals("%PDF-1.4", prefix.toString(Charsets.US_ASCII))
    }
}
