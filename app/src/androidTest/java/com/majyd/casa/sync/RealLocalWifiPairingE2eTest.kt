package com.majyd.casa.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.majyd.casa.data.repository.TripRepository
import com.majyd.casa.sync.transport.NearbyDevice
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in real-device pairing for two-installation environments with an explicit TCP bridge. */
@RunWith(AndroidJUnit4::class)
class RealLocalWifiPairingE2eTest {
    @Test
    fun pairsRealAppUsingExplicitHostBridge() = runTest {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("casa_pair_e2e") == "true")
        val host = arguments.getString("casa_host") ?: error("casa_host es obligatorio")
        val port = arguments.getString("casa_port")?.toIntOrNull() ?: error("casa_port es obligatorio")
        val hostDeviceId = arguments.getString("casa_device_id") ?: error("casa_device_id es obligatorio")
        val householdId = arguments.getString("casa_household_id") ?: error("casa_household_id es obligatorio")
        val pairingCode = arguments.getString("casa_pairing_code") ?: error("casa_pairing_code es obligatorio")
        val tripId = arguments.getString("casa_trip_id")
        val coverId = arguments.getString("casa_cover_id")
        val documentId = arguments.getString("casa_document_id")
        val documentSha256 = arguments.getString("casa_document_sha256")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = EntryPointAccessors.fromApplication(context, SyncAppEntryPoint::class.java)
        val local = entryPoint.deviceManager().ensureDevice()
        assertNotEquals("El peer de prueba no puede ser el dispositivo local", local.deviceId, hostDeviceId)

        val result = entryPoint.syncCoordinator().pairDevice(
            peer = NearbyDevice(
                serviceName = "ARC03-QA-bridge",
                host = host,
                port = port,
                householdId = householdId,
                deviceId = hostDeviceId,
            ),
            pairingCode = pairingCode,
        )

        assertEquals(householdId, entryPoint.deviceManager().ensureDevice().householdId)
        assertNotNull(result.attachmentSync)
        println("ARC03_PAIR_RESULT received=${result.received} applied=${result.applied} attachments=${result.attachmentSync}")
        assertTrue(result.attachmentSync?.state in setOf(AttachmentSyncState.COMPLETE, AttachmentSyncState.PENDING, AttachmentSyncState.PARTIAL))
        if (tripId != null && coverId != null && documentId != null) {
            val repository = entryPoint.tripRepository()
            assertTrue(repository.observeTrips().first().any { it.id == tripId && it.coverAttachmentId == coverId })
            assertTrue(repository.verifyLocalAttachment(coverId))
            assertTrue(repository.verifyLocalAttachment(documentId))
            if (documentSha256 != null) {
                val service = repository.observeServices(tripId).first().first { it.documentCount > 0 }
                val document = repository.observeServiceDocuments(service.id).first().first { it.id == documentId }
                assertEquals(documentSha256, document.sha256)
            }
            val opened = repository.openServiceDocument(documentId)
            assertTrue(opened is TripRepository.ServiceDocumentOpenResult.Ready)
        }
    }
}
