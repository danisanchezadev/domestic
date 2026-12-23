package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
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
    private val bootstrapMutex = Mutex()
    private val batchSelector = AttachmentBatchSelector()

    suspend fun ensureLegacyMetadataOperations(householdId: String) {
        bootstrapMutex.withLock {
        val device = deviceManager.ensureDevice()
        if (device.householdId != householdId) return
        val dao = database.tripDao()
        val operationDao = database.syncOperationDao()
        for (trip in dao.getTripsWithCovers(householdId)) {
            val attachment = dao.getAttachment(trip.coverAttachmentId ?: continue) ?: continue
            database.withTransaction {
                val current = dao.getActiveTripForHousehold(trip.id, householdId) ?: return@withTransaction
                val currentAttachment = dao.getAttachment(current.coverAttachmentId ?: return@withTransaction) ?: return@withTransaction
                if (currentAttachment.id != attachment.id || currentAttachment.deleted || currentAttachment.cleanupPending) return@withTransaction
                val latest = operationDao.latestForEntity(householdId, "trip", current.id)
                    ?.let { TripSyncPayloadCodec.decode(it.payload) }
                if (latest?.coverAttachmentSpecified == true && latest.coverAttachmentId == currentAttachment.id && latest.version == current.version) {
                    return@withTransaction
                }
                val updated = current.copy(updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
                dao.upsertTrip(updated)
                val payload = TripSyncPayload(
                    kind = "trip", id = updated.id, householdId = householdId, name = updated.name,
                    destination = updated.destination, startDate = updated.startDate, endDate = updated.endDate,
                    participantIdsJson = updated.participantIdsJson, notes = updated.notes, deleted = false,
                    createdAt = updated.createdAt, updatedAt = updated.updatedAt, version = updated.version,
                    updatedByDevice = updated.updatedByDevice, coverAttachmentId = currentAttachment.id,
                    coverAttachmentSpecified = true, coverDisplayName = currentAttachment.displayName,
                    coverMimeType = currentAttachment.mimeType, coverByteSize = currentAttachment.byteSize,
                    coverSha256 = currentAttachment.sha256, coverCropAttachmentId = currentAttachment.id,
                    coverCropScale = updated.coverCropScale, coverCropOffsetX = updated.coverCropOffsetX,
                    coverCropOffsetY = updated.coverCropOffsetY,
                )
                operationRepository.enqueue(
                    householdId, device.deviceId, "trip", updated.id, TripSyncPayloadCodec.encode(payload),
                    updated.version, updated.updatedAt, false, "ATTACHMENT_METADATA", System.currentTimeMillis(),
                )
            }
        }
        for (snapshot in dao.getActiveServiceDocumentsForHousehold(householdId)) {
            database.withTransaction {
                val document = dao.getServiceDocument(snapshot.id)
                    ?.takeIf { it.tripId == snapshot.tripId && it.serviceId == snapshot.serviceId && !it.deleted && !it.cleanupPending }
                    ?: return@withTransaction
                val service = dao.getService(document.serviceId)
                    ?.takeIf { it.tripId == document.tripId && !it.deleted }
                    ?: return@withTransaction
                val trip = dao.getActiveTripForHousehold(document.tripId, householdId) ?: return@withTransaction
                val attachment = dao.getAttachment(document.attachmentId)
                    ?.takeIf { it.householdId == householdId && !it.deleted && !it.cleanupPending && it.id == document.id }
                    ?: return@withTransaction
                if (attachment.byteSize != document.byteSize || attachment.mimeType != document.mimeType ||
                    !attachment.sha256.equals(document.sha256, ignoreCase = true)
                ) return@withTransaction
                val latest = operationDao.latestServiceOperationContaining(householdId, service.id, document.id)
                    ?.let { TripSyncPayloadCodec.decode(it.payload)?.serviceDocument }
                if (latest?.id == document.id && latest.version == document.version && !latest.deleted &&
                    latest.sha256.equals(document.sha256, ignoreCase = true)
                ) return@withTransaction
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
                    "ARC03_BOOTSTRAP", System.currentTimeMillis(),
                )
            }
        }
        }
    }

    suspend fun missingFileIds(householdId: String): List<String> {
        val dao = database.tripDao()
        val count = dao.countActiveAttachments(householdId)
        if (count == 0) {
            batchSelector.reset(householdId)
            return emptyList()
        }
        val windowSize = MAX_FILES_PER_SESSION
        val start = batchSelector.nextStart(householdId, count, windowSize)
        val selected = ArrayList<TripAttachmentEntity>(windowSize)
        var offset = start
        var remaining = minOf(windowSize, count)
        while (selected.size < windowSize && remaining > 0) {
            val take = minOf(remaining, count - offset)
            selected += dao.getActiveAttachmentWindow(householdId, take, offset)
            offset = (offset + take) % count
            remaining -= take
        }
        val missing = ArrayList<String>(windowSize)
        for (attachment in selected) {
            if (attachment.byteSize !in 1..TripAttachmentStore.MAX_BYTES || !attachment.sha256.matches(SHA256_PATTERN)) continue
            if (!store.verifyIntegrity(attachment.id, attachment.byteSize, attachment.sha256)) missing += attachment.id
        }
        return missing
    }

    suspend fun activeAttachmentCount(householdId: String): Int = database.tripDao().countActiveAttachments(householdId)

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

internal class AttachmentBatchSelector {
    private val offsets = ConcurrentHashMap<String, Int>()

    fun nextStart(householdId: String, itemCount: Int, batchSize: Int): Int {
        require(itemCount > 0 && batchSize > 0)
        val start = AtomicInteger()
        offsets.compute(householdId) { _, previous ->
            val current = (previous ?: 0) % itemCount
            start.set(current)
            (current + minOf(itemCount, batchSize)) % itemCount
        }
        return start.get()
    }

    fun reset(householdId: String) {
        offsets.remove(householdId)
    }
}
