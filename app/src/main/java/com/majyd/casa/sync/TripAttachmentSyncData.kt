package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import kotlinx.coroutines.flow.first
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable

@Serializable
data class SharedFileManifest(
    val id: String,
    val householdId: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
)

@Singleton
class TripAttachmentSyncData @Inject constructor(
    private val database: CasaDatabase,
    private val store: TripAttachmentStore,
    private val operationRepository: SyncOperationRepository,
    private val deviceManager: DeviceManager,
) {
    suspend fun ensureLegacyMetadataOperations(householdId: String) {
        val device = deviceManager.ensureDevice()
        if (device.householdId != householdId) return
        val dao = database.tripDao()
        val history = operationRepository.observeAll(householdId).first()
        for (trip in dao.getTripsWithCovers(householdId)) {
            val attachment = dao.getAttachment(trip.coverAttachmentId ?: continue) ?: continue
            val currentRepresentation = history.asSequence()
                .filter { it.entityType == "trip" && it.entityId == trip.id }
                .mapNotNull { TripSyncPayloadCodec.decode(it.payload) }
                .any { it.coverAttachmentSpecified && it.coverAttachmentId == trip.coverAttachmentId && it.version == trip.version }
            if (!currentRepresentation) {
                database.withTransaction {
                    val current = dao.getTripForHousehold(trip.id, householdId) ?: return@withTransaction
                    if (current.deleted || current.coverAttachmentId != attachment.id) return@withTransaction
                    val updated = current.copy(updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
                    dao.upsertTrip(updated)
                    val payload = TripSyncPayload(
                        kind = "trip", id = updated.id, householdId = householdId, name = updated.name,
                        destination = updated.destination, startDate = updated.startDate, endDate = updated.endDate,
                        participantIdsJson = updated.participantIdsJson, notes = updated.notes, deleted = false,
                        createdAt = updated.createdAt, updatedAt = updated.updatedAt, version = updated.version,
                        updatedByDevice = updated.updatedByDevice, coverAttachmentId = attachment.id,
                        coverAttachmentSpecified = true, coverDisplayName = attachment.displayName,
                        coverMimeType = attachment.mimeType, coverByteSize = attachment.byteSize,
                        coverSha256 = attachment.sha256, coverCropAttachmentId = attachment.id,
                        coverCropScale = updated.coverCropScale, coverCropOffsetX = updated.coverCropOffsetX,
                        coverCropOffsetY = updated.coverCropOffsetY,
                    )
                    operationRepository.enqueue(
                        householdId, device.deviceId, "trip", updated.id, TripSyncPayloadCodec.encode(payload),
                        updated.version, updated.updatedAt, false, "ATTACHMENT_METADATA", updated.createdAt,
                    )
                }
            }
        }
        val currentOperations = operationRepository.observeAll(householdId).first()
        val activeDocs = dao.getActiveServiceDocumentsForHousehold(householdId)
        for (document in activeDocs) {
            val represented = currentOperations.asSequence()
                .filter { it.entityType == "trip_service" }
                .mapNotNull { TripSyncPayloadCodec.decode(it.payload)?.serviceDocument }
                .any { it.id == document.id && it.version == document.version && !it.deleted && it.sha256.equals(document.sha256, true) }
            if (represented) continue
            val service = dao.getService(document.serviceId) ?: continue
            val record = ServiceDocumentSyncRecord(
                document.id, document.tripId, document.serviceId, document.displayName, document.mimeType,
                document.byteSize, document.sha256, document.deleted, document.createdAt,
                document.updatedAt, document.version, document.updatedByDevice.ifBlank { device.deviceId },
            )
            val payload = TripSyncPayload(
                kind = "service", id = service.id, householdId = householdId, tripId = service.tripId,
                title = service.title, serviceType = service.serviceType, provider = service.provider,
                confirmationCode = service.confirmationCode, serviceStartDate = service.startDate,
                serviceEndDate = service.endDate, serviceStartMinutes = service.startMinutes,
                serviceEndMinutes = service.endMinutes, location = service.location, contactPhone = service.contactPhone,
                contactEmail = service.contactEmail, notes = service.notes, serviceParticipantIdsJson = service.participantsJson,
                currencyCode = service.currencyCode, totalAmountMinor = service.totalAmountMinor,
                paidAmountMinor = service.paidAmountMinor, paymentDueDate = service.paymentDueDate,
                cancellationInfo = service.cancellationInfo, linksJson = service.linksJson,
                relatedActivityIdsJson = service.relatedActivityIdsJson, relatedPreparationIdsJson = service.relatedPreparationIdsJson,
                serviceDocument = record,
                deleted = service.deleted, createdAt = service.createdAt, updatedAt = service.updatedAt,
                version = service.version, updatedByDevice = service.updatedByDevice.ifBlank { device.deviceId },
            )
            operationRepository.enqueue(
                householdId, payload.updatedByDevice, "trip_service", service.id,
                TripSyncPayloadCodec.encode(payload), service.version, service.updatedAt, service.deleted,
                "ARC03_BOOTSTRAP", service.createdAt,
            )
        }
    }

    suspend fun activeFiles(householdId: String): List<SharedFileManifest> =
        database.tripDao().getActiveAttachments(householdId)
            .filter { it.byteSize in 1..TripAttachmentStore.MAX_BYTES && it.sha256.matches(SHA256_PATTERN) }
            .map { it.toManifest() }

    suspend fun missingFileIds(householdId: String): List<String> =
        activeFiles(householdId).filterNot { store.verifyIntegrity(it.id, it.byteSize, it.sha256) }
            .map { it.id }
            .take(MAX_FILES_PER_SESSION)

    suspend fun openSource(householdId: String, id: String): Pair<SharedFileManifest, InputStream>? {
        val dao = database.tripDao()
        val attachment = dao.getAttachment(id) ?: return null
        if (attachment.householdId != householdId || attachment.deleted || attachment.cleanupPending || dao.countLiveAttachmentReferences(id) == 0) return null
        val manifest = attachment.toManifest()
        if (manifest.byteSize !in 1..TripAttachmentStore.MAX_BYTES || !manifest.sha256.matches(SHA256_PATTERN)) return null
        return manifest to store.openVerified(attachment.localReference, manifest.byteSize, manifest.sha256)
    }

    suspend fun receive(householdId: String, manifest: SharedFileManifest, input: InputStream): Boolean {
        if (manifest.householdId != householdId || manifest.id.isBlank()) {
            input.close()
            return false
        }
        val dao = database.tripDao()
        val before = dao.getAttachment(manifest.id)
        if (before == null || before.householdId != householdId || before.deleted || before.cleanupPending ||
            before.byteSize != manifest.byteSize || before.mimeType != manifest.mimeType ||
            !before.sha256.equals(manifest.sha256, ignoreCase = true) || dao.countLiveAttachmentReferences(manifest.id) == 0
        ) {
            input.close()
            return false
        }
        store.receiveVerified(manifest.id, manifest.byteSize, manifest.mimeType, manifest.sha256, input)
        val stillActive = database.withTransaction {
            val current = dao.getAttachment(manifest.id)
            current != null && current.householdId == householdId && !current.deleted && !current.cleanupPending &&
                current.byteSize == manifest.byteSize && current.sha256.equals(manifest.sha256, ignoreCase = true) &&
                dao.countLiveAttachmentReferences(manifest.id) > 0
        }
        if (!stillActive) {
            if (dao.countLiveAttachmentReferences(manifest.id) == 0) runCatching { store.delete(manifest.id) }
            return false
        }
        return store.verifyIntegrity(manifest.id, manifest.byteSize, manifest.sha256)
    }

    private fun TripAttachmentEntity.toManifest() = SharedFileManifest(id, householdId, displayName, mimeType, byteSize, sha256)

    companion object {
        const val MAX_FILES_PER_SESSION = 32
        private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
    }
}
