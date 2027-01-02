package com.majyd.casa.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.majyd.casa.data.local.dao.TripDao
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.local.entities.TripServiceDocumentEntity
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import com.majyd.casa.data.local.entities.TripAdditionalExpenseEntity
import com.majyd.casa.data.local.entities.TripInformationEntity
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripActivityRules
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripCoverCropRules
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripLuggageCategories
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceType
import com.majyd.casa.data.model.TripServiceLink
import com.majyd.casa.data.model.TripServiceRules
import com.majyd.casa.data.model.TripServiceSaveResult
import com.majyd.casa.data.model.TripActivitySaveResult
import com.majyd.casa.data.model.ActivityCaptureActivityType
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.ActivityCaptureCommit
import com.majyd.casa.data.model.TripPackingCatalog
import com.majyd.casa.data.model.TripServiceDocumentItem
import com.majyd.casa.data.model.TripAttachmentAvailability
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.model.TripDateRules
import com.majyd.casa.data.model.TripAdditionalExpenseItem
import com.majyd.casa.data.model.TripAdditionalExpenseSaveResult
import com.majyd.casa.data.model.TripInformationItem
import com.majyd.casa.data.model.TripInformationSaveResult
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.TripSyncPayload
import com.majyd.casa.sync.TripSyncPayloadCodec
import com.majyd.casa.sync.ServiceDocumentSyncRecord
import com.majyd.casa.util.Normalizer
import java.util.UUID
import java.util.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomTripRepository @Inject constructor(
    private val database: CasaDatabase,
    private val dao: TripDao,
    private val deviceManager: DeviceManager,
    private val syncOperationRepository: SyncOperationRepository,
    private val attachmentStore: TripAttachmentStore,
    private val captureRepository: RoomActivityCaptureRepository,
) : TripRepository {
    @Volatile private var lastOrphanSweepAt = 0L
    override fun observeTrips(): Flow<List<TripItem>> = deviceManager.observeDevice().flatMapLatest { device ->
        if (device == null) flowOf(emptyList()) else dao.observeTrips(device.householdId).onEach { retryPendingAttachmentCleanup() }.map { list -> list.map { it.toModel() } }
    }
    override fun observePreparation(tripId: String): Flow<List<TripPreparationItem>> = dao.observePreparation(tripId).map { list -> list.map { it.toModel() } }
    override fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>> = dao.observeLuggage(tripId).map { list -> list.map { TripLuggageItem(it.id, it.tripId, it.name, it.quantity, it.prepared, it.sourceKey, it.category, it.version) } }
    override fun observeActivities(tripId: String): Flow<List<TripActivityItem>> = dao.observeActivities(tripId).onEach { retryPendingAttachmentCleanup() }.map { list -> list.map { it.toActivityItem() } }
    override fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionItem>> = dao.observeCatalogDecisions(tripId).map { list -> list.map { TripCatalogDecisionItem(it.tripId, it.catalogId, it.state, it.version) } }
    override fun observeServices(tripId: String): Flow<List<TripServiceItem>> = dao.observeServices(tripId).onEach { retryPendingAttachmentCleanup() }.map { rows ->
        rows.map { row -> row.service.toServiceItem().copy(documentCount = row.activeDocumentCount) }
    }
    override fun observeInformation(tripId: String): Flow<List<TripInformationItem>> = dao.observeInformation(tripId).map { rows ->
        rows.map { TripInformationItem(it.id, it.tripId, it.name, it.information, it.position, it.version) }
    }

    override suspend fun saveInformation(
        existing: TripInformationItem?,
        tripId: String,
        name: String,
        information: String,
    ): TripInformationSaveResult = database.withTransaction {
        if (name.isBlank() || information.isBlank()) return@withTransaction TripInformationSaveResult.INVALID
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId)
            ?: return@withTransaction TripInformationSaveResult.INVALID
        val current = existing?.id?.let { dao.getInformation(it) }
        if (existing != null && (current == null || current.deleted || current.tripId != tripId || current.version != existing.version)) {
            return@withTransaction TripInformationSaveResult.STALE
        }
        val now = System.currentTimeMillis()
        val updated = TripInformationEntity(
            id = current?.id ?: UUID.randomUUID().toString(),
            tripId = trip.id,
            name = name,
            information = information,
            position = current?.position ?: dao.nextInformationPosition(tripId),
            deleted = false,
            createdAt = current?.createdAt ?: now,
            updatedAt = now,
            version = (current?.version ?: 0L) + 1L,
            updatedByDevice = device.deviceId,
        )
        dao.upsertInformation(updated)
        enqueueInformation(updated, trip.householdId, if (current == null) "CREATE" else "UPDATE")
        TripInformationSaveResult.SAVED
    }

    override suspend fun deleteInformation(item: TripInformationItem): TripInformationSaveResult = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val current = dao.getInformation(item.id)
            ?: return@withTransaction TripInformationSaveResult.STALE
        if (current.deleted || current.tripId != item.tripId || current.version != item.version ||
            dao.getActiveTripForHousehold(current.tripId, device.householdId) == null
        ) return@withTransaction TripInformationSaveResult.STALE
        val deleted = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1L, updatedByDevice = device.deviceId)
        dao.upsertInformation(deleted)
        enqueueInformation(deleted, device.householdId, "DELETE")
        TripInformationSaveResult.SAVED
    }

    override suspend fun reorderInformation(tripId: String, orderedItems: List<TripInformationItem>): Boolean = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId) ?: return@withTransaction false
        val current = dao.getActiveInformation(tripId)
        if (orderedItems.map { it.id }.toSet().size != orderedItems.size ||
            current.map { it.id }.toSet() != orderedItems.map { it.id }.toSet() ||
            orderedItems.any { requested -> current.firstOrNull { it.id == requested.id }?.version != requested.version }
        ) return@withTransaction false

        val now = System.currentTimeMillis()
        orderedItems.forEachIndexed { index, requested ->
            val stored = current.first { it.id == requested.id }
            if (stored.position != index) {
                val updated = stored.copy(position = index, updatedAt = now, version = stored.version + 1L, updatedByDevice = device.deviceId)
                dao.upsertInformation(updated)
                enqueueInformation(updated, trip.householdId, "UPDATE")
            }
        }
        true
    }
    override fun observeAdditionalExpenses(tripId: String): Flow<List<TripAdditionalExpenseItem>> =
        dao.observeAdditionalExpenses(tripId).map { rows -> rows.map { it.toModel() } }
    override fun observeServiceDocuments(serviceId: String): Flow<List<TripServiceDocumentItem>> = dao.observeServiceDocuments(serviceId).onEach { retryPendingAttachmentCleanup() }.map { rows ->
        buildList {
            for (row in rows) {
                val available = attachmentStore.verifyIntegrity(row.localPath, row.byteSize, row.sha256)
                val availability = when {
                    available -> TripAttachmentAvailability.LOCAL
                    attachmentStore.exists(row.localPath) -> TripAttachmentAvailability.DAMAGED
                    else -> TripAttachmentAvailability.PENDING
                }
                add(row.toDocumentItem(available, availability))
            }
        }
    }

    override suspend fun addServiceDocument(serviceId: String, uri: Uri, displayName: String, mimeType: String): TripServiceDocumentItem? {
        val stored = attachmentStore.importUri(uri, displayName, mimeType)
        try {
            val saved = database.withTransaction {
                val device = deviceManager.ensureDevice()
                val service = dao.getService(serviceId) ?: return@withTransaction null
                val trip = dao.getActiveTripForHousehold(service.tripId, device.householdId)
                if (service.deleted || trip == null) return@withTransaction null
                dao.upsertAttachment(TripAttachmentEntity(stored.id, device.householdId, stored.displayName, stored.mimeType, stored.byteSize, stored.sha256, stored.localPath, System.currentTimeMillis(), false, false))
                val now = System.currentTimeMillis()
                val entity = TripServiceDocumentEntity(
                    id = stored.id,
                    tripId = service.tripId,
                    serviceId = service.id,
                    displayName = stored.displayName,
                    mimeType = stored.mimeType,
                    byteSize = stored.byteSize,
                    sha256 = stored.sha256,
                    localPath = stored.localPath,
                    attachmentId = stored.id,
                    createdAt = now,
                    deleted = false,
                    version = 1,
                    updatedAt = now,
                    updatedByDevice = device.deviceId,
                )
                dao.upsertServiceDocument(entity)
                enqueueServiceDocument(entity, device.householdId, "CREATE")
                entity
            }
            if (saved == null) {
                attachmentStore.delete(stored.localPath)
                return null
            }
            return saved.toDocumentItem(available = true)
        } catch (error: Exception) {
            attachmentStore.delete(stored.localPath)
            throw error
        }
    }

    override suspend fun openServiceDocument(documentId: String): TripRepository.ServiceDocumentOpenResult {
        fun failure(reason: TripRepository.ServiceDocumentOpenResult.Reason) =
            TripRepository.ServiceDocumentOpenResult.Failed(reason)
        return try {
            val device = deviceManager.ensureDevice()
            val document = dao.getServiceDocument(documentId)
                ?: return failure(TripRepository.ServiceDocumentOpenResult.Reason.NOT_FOUND)
            if (document.deleted) return failure(TripRepository.ServiceDocumentOpenResult.Reason.NOT_FOUND)
            val service = dao.getService(document.serviceId)
            val trip = dao.getActiveTripForHousehold(document.tripId, device.householdId)
            if (service == null || service.deleted || service.tripId != document.tripId || trip == null) {
                return failure(TripRepository.ServiceDocumentOpenResult.Reason.NOT_AUTHORIZED)
            }
            val attachment = dao.getAttachment(document.attachmentId)
                ?: return failure(TripRepository.ServiceDocumentOpenResult.Reason.MISSING)
            if (attachment.householdId != device.householdId || attachment.deleted) {
                return failure(TripRepository.ServiceDocumentOpenResult.Reason.NOT_AUTHORIZED)
            }
            if (document.localPath != attachment.localReference || document.byteSize != attachment.byteSize ||
                !document.sha256.equals(attachment.sha256, ignoreCase = true) || document.mimeType != attachment.mimeType
            ) return failure(TripRepository.ServiceDocumentOpenResult.Reason.INVALID_REFERENCE)
            if (!attachmentStore.exists(attachment.localReference)) return failure(TripRepository.ServiceDocumentOpenResult.Reason.MISSING)
            if (!attachmentStore.verifyIntegrity(attachment.localReference, attachment.byteSize, attachment.sha256)) {
                return failure(TripRepository.ServiceDocumentOpenResult.Reason.DAMAGED)
            }
            val uri = attachmentStore.contentUri(attachment.localReference)
            TripRepository.ServiceDocumentOpenResult.Ready(uri)
        } catch (_: SecurityException) {
            failure(TripRepository.ServiceDocumentOpenResult.Reason.NOT_AUTHORIZED)
        } catch (_: IllegalArgumentException) {
            failure(TripRepository.ServiceDocumentOpenResult.Reason.INVALID_REFERENCE)
        } catch (_: java.io.IOException) {
            failure(TripRepository.ServiceDocumentOpenResult.Reason.READ_ERROR)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure(TripRepository.ServiceDocumentOpenResult.Reason.READ_ERROR)
        }
    }

    override suspend fun importTripCover(bytes: ByteArray): String {
        val stored = attachmentStore.importImageBytes(bytes)
        try {
            val device = deviceManager.ensureDevice()
            database.tripDao().upsertAttachment(TripAttachmentEntity(stored.id, device.householdId, stored.displayName, stored.mimeType, stored.byteSize, stored.sha256, stored.localPath, System.currentTimeMillis(), false, false))
            return stored.id
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw cancelled
        } catch (error: Exception) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw error
        }
    }

    override suspend fun importActivityPhoto(bytes: ByteArray): String {
        val stored = attachmentStore.importImageBytes(bytes, "Foto de actividad.jpg")
        try {
            val device = deviceManager.ensureDevice()
            database.withTransaction {
                dao.upsertAttachment(TripAttachmentEntity(stored.id, device.householdId, stored.displayName, stored.mimeType, stored.byteSize, stored.sha256, stored.localPath, System.currentTimeMillis(), false, false))
            }
            return stored.id
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw cancelled
        } catch (error: Exception) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw error
        }
    }

    override suspend fun importActivityPhotoDraft(id: String): String = importActivityPhoto(attachmentStore.readCoverDraft(id))

    override suspend fun discardActivityPhoto(id: String) {
        database.withTransaction {
            if (dao.countActiveAttachmentReferences(id) == 0) dao.markAttachmentCleanupPending(id)
        }
        retryAttachmentCleanup(id)
    }

    override suspend fun persistTripCoverDraft(bytes: ByteArray): String = attachmentStore.writeCoverDraft(bytes)
    override fun localTripCoverDraftUri(id: String): Uri? = runCatching { attachmentStore.coverDraftUri(id) }.getOrNull()
    override fun retainTripCoverDraft(id: String) { attachmentStore.retainCoverDraft(id) }
    override suspend fun discardTripCoverDraft(id: String) = attachmentStore.deleteCoverDraft(id)
    override suspend fun importTripCoverDraft(id: String): String = importTripCover(attachmentStore.readCoverDraft(id))

    override suspend fun discardTripCover(id: String) {
        database.withTransaction {
            if (dao.countActiveAttachmentReferences(id) == 0) dao.markAttachmentCleanupPending(id)
        }
        retryAttachmentCleanup(id)
    }

    override fun localAttachmentUri(id: String): Uri? = runCatching { attachmentStore.contentUri(id) }.getOrNull()
    override suspend fun verifyLocalAttachment(id: String, byteSize: Long, sha256: String): Boolean = attachmentStore.verifyIntegrity(id, byteSize, sha256)
    override suspend fun verifyLocalAttachment(id: String): Boolean {
        val device = deviceManager.ensureDevice()
        val attachment = dao.getAttachment(id) ?: return false
        return attachment.householdId == device.householdId && !attachment.deleted && attachmentStore.verifyIntegrity(attachment.localReference, attachment.byteSize, attachment.sha256)
    }

    override suspend fun deleteServiceDocument(id: String): Boolean {
        val removed = database.withTransaction {
            val current = dao.getServiceDocument(id) ?: return@withTransaction null
            if (current.deleted) return@withTransaction null
            val device = deviceManager.ensureDevice()
            val service = dao.getService(current.serviceId) ?: return@withTransaction null
            if (service.deleted || dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction null
            val deleted = current.copy(
                deleted = true,
                cleanupPending = true,
                version = current.version + 1,
                updatedAt = System.currentTimeMillis(),
                updatedByDevice = device.deviceId,
            )
            dao.upsertServiceDocument(deleted)
            enqueueServiceDocument(deleted, device.householdId, "DELETE")
            if (dao.countActiveAttachmentReferences(current.attachmentId) == 0) dao.markAttachmentCleanupPending(current.attachmentId)
            current.attachmentId
        } ?: return false
        retryAttachmentCleanup(removed)
        return true
    }

    override suspend fun saveService(existing: TripServiceItem?, draft: TripServiceItem): TripServiceSaveResult = database.withTransaction {
        val title = draft.title.trim()
        val type = draft.type.name
        val currency = draft.currencyCode.trim().uppercase()
        if (!TripServiceRules.hasValidStructure(title, currency, draft.startDate, draft.endDate, draft.startMinutes, draft.endMinutes, draft.totalAmountMinor, draft.paidAmountMinor, draft.paymentDueDate, draft.links)) return@withTransaction TripServiceSaveResult.INVALID
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(draft.tripId, device.householdId) ?: return@withTransaction TripServiceSaveResult.INVALID
        val current = existing?.id?.let { dao.getService(it) }
        if (existing != null && (current == null || current.deleted || current.tripId != draft.tripId || current.version != existing.version)) return@withTransaction TripServiceSaveResult.STALE
        if (current != null && current.tripId != draft.tripId) return@withTransaction TripServiceSaveResult.INVALID
        if (current == null && currency != "EUR") return@withTransaction TripServiceSaveResult.INVALID
        if (current != null && current.currencyCode != "EUR" && currency != current.currencyCode && currency != "EUR") return@withTransaction TripServiceSaveResult.INVALID
        if (current != null && current.currencyCode == "EUR" && currency != "EUR") return@withTransaction TripServiceSaveResult.INVALID
        if (current != null && current.currencyCode != currency) {
            val hasActivePayments = database.economyDao().countActiveMovementsForTripService(device.householdId, draft.tripId, current.id) > 0
            if (hasActivePayments || (current.paidAmountMinor ?: 0L) > 0L) return@withTransaction TripServiceSaveResult.INVALID
        }
        val participants = decode(trip.participantIdsJson)
        if (draft.participantIds.any { it !in participants }) return@withTransaction TripServiceSaveResult.INVALID
        if (draft.relatedActivityIds.any { dao.getActiveActivityId(draft.tripId, it) == null } || draft.relatedPreparationIds.any { dao.getActivePreparationId(draft.tripId, it) == null }) return@withTransaction TripServiceSaveResult.INVALID
        val now = System.currentTimeMillis()
        val item = TripServiceEntity(
            id = current?.id ?: UUID.randomUUID().toString(), tripId = draft.tripId, serviceType = type, title = title,
            provider = draft.provider.trim(), confirmationCode = draft.confirmationCode.trim(), startDate = draft.startDate, endDate = draft.endDate,
            startMinutes = draft.startMinutes, endMinutes = draft.endMinutes, location = draft.location.trim(), contactPhone = draft.contactPhone.trim(),
            contactEmail = draft.contactEmail.trim(), notes = draft.notes.trim(), participantsJson = encode(draft.participantIds), currencyCode = currency,
            totalAmountMinor = draft.totalAmountMinor, paidAmountMinor = if (current != null) current.paidAmountMinor else draft.paidAmountMinor, paymentDueDate = draft.paymentDueDate,
            cancellationInfo = draft.cancellationInfo.trim(), linksJson = Json.encodeToString(ListSerializer(TripServiceLink.serializer()), draft.links),
            relatedActivityIdsJson = encode(draft.relatedActivityIds), relatedPreparationIdsJson = encode(draft.relatedPreparationIds), deleted = false,
            createdAt = current?.createdAt ?: now, updatedAt = now, version = (current?.version ?: 0) + 1, updatedByDevice = device.deviceId,
            detailsJson = Json.encodeToString(MapSerializer(String.serializer(), String.serializer()), draft.details.filterValues { it.isNotBlank() }),
            cancelled = draft.cancelled,
            legacyPaidReconciledMinor = current?.legacyPaidReconciledMinor ?: 0L,
        )
        dao.upsertService(item)
        enqueueService(item, if (current == null) "CREATE" else "UPDATE")
        TripServiceSaveResult.SAVED
    }

    override suspend fun deleteService(id: String): Boolean {
        val attachmentIds = database.withTransaction {
            val current = dao.getService(id) ?: return@withTransaction null
            if (current.deleted) return@withTransaction emptyList()
            val device = deviceManager.ensureDevice()
            if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction null
            val updated = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
            dao.upsertService(updated)
            enqueueService(updated, "DELETE")
            val documents = dao.getActiveServiceDocuments(id)
            documents.forEach {
                val deletedDocument = it.copy(deleted = true, cleanupPending = true, version = it.version + 1, updatedAt = updated.updatedAt, updatedByDevice = device.deviceId)
                dao.upsertServiceDocument(deletedDocument)
                enqueueServiceDocument(deletedDocument, device.householdId, "DELETE")
            }
            documents.map { it.attachmentId }.distinct().onEach { attachmentId ->
                if (dao.countActiveAttachmentReferences(attachmentId) == 0) dao.markAttachmentCleanupPending(attachmentId)
            }
        } ?: return false
        attachmentIds.forEach { retryAttachmentCleanup(it) }
        return true
    }

    private suspend fun retryAttachmentCleanup(id: String) {
        val attachment = dao.getAttachment(id) ?: return
        if (!attachment.cleanupPending || dao.countActiveAttachmentReferences(id) != 0) return
        try {
            attachmentStore.delete(attachment.localReference)
            database.withTransaction {
                dao.clearAttachmentCleanupPending(id)
                dao.clearDocumentCleanupPending(id)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Room retains the cleanup marker; a later observation retries it.
        }
    }

    private suspend fun retryPendingAttachmentCleanup() {
        dao.getPendingAttachmentCleanup(CLEANUP_BATCH_SIZE).forEach { retryAttachmentCleanup(it.id) }
        attachmentStore.removeStaleTemporaryFiles(CLEANUP_BATCH_SIZE)
        val now = System.currentTimeMillis()
        if (now - lastOrphanSweepAt < ORPHAN_SWEEP_INTERVAL_MS) return
        lastOrphanSweepAt = now
        dao.getOldOrphanAttachments(now - TripAttachmentStore.STALE_FILE_AGE_MS, CLEANUP_BATCH_SIZE).forEach { attachment ->
            dao.markAttachmentCleanupPending(attachment.id)
            retryAttachmentCleanup(attachment.id)
        }
        attachmentStore.findOldOrphanFileIds(CLEANUP_BATCH_SIZE, TripAttachmentStore.STALE_FILE_AGE_MS).forEach { id ->
            if (dao.countAnyAttachmentReferences(id) == 0 && dao.getAttachment(id) == null) runCatching { attachmentStore.delete(id) }
        }
    }

    override suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem? = database.withTransaction {
        if (name.isBlank() || destination.isBlank() || !TripDateRules.isValidInterval(startDate, endDate)) return@withTransaction null
        val device = deviceManager.ensureDevice()
        val current = id?.let { dao.getTrip(it) }
        if (current != null && (current.householdId != device.householdId || current.deleted)) return@withTransaction null
        val now = System.currentTimeMillis()
        val entity = TripEntity(current?.id ?: UUID.randomUUID().toString(), device.householdId, name.trim(), destination.trim(), startDate, endDate, encode(participantIds), current?.coverImageBase64, notes.trim(), false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId, current?.coverAttachmentId, current?.coverCropScale ?: 1f, current?.coverCropOffsetX ?: 0f, current?.coverCropOffsetY ?: 0f, current?.legacyBudgetAmountMinor, current?.legacyBudgetCurrencyCode ?: "EUR")
        dao.upsertTrip(entity)
        enqueueTrip(entity, if (current == null) "CREATE" else "UPDATE")
        entity.toModel()
    }

    override suspend fun getTripForEdit(id: String): TripItem? {
        val device = deviceManager.ensureDevice()
        return dao.getTripForHousehold(id, device.householdId)?.takeUnless { it.deleted }?.toModel()
    }

    override suspend fun saveTripWithCover(id: String?, expectedVersion: Long?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String, coverAttachmentId: String?, cropScale: Float, cropOffsetX: Float, cropOffsetY: Float): TripItem? {
        if (cropScale !in TripCoverCropRules.MIN_SCALE..TripCoverCropRules.MAX_SCALE ||
            cropOffsetX !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET ||
            cropOffsetY !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET
        ) return null
        val device = deviceManager.ensureDevice()
        val before = id?.let { dao.getTripForHousehold(it, device.householdId) }
        if (coverAttachmentId != null) {
            val attachment = dao.getAttachment(coverAttachmentId) ?: return null
            if (attachment.householdId != device.householdId || attachment.deleted || !attachmentStore.verifyIntegrity(attachment.localReference, attachment.byteSize, attachment.sha256)) return null
        }
        val saved = database.withTransaction {
            if (name.isBlank() || destination.isBlank() || !TripDateRules.isValidInterval(startDate, endDate)) return@withTransaction null
            val current = id?.let { dao.getTripForHousehold(it, device.householdId) }
            if (id != null && (current == null || current.deleted || expectedVersion == null || current.version != expectedVersion)) return@withTransaction null
            val attachment = coverAttachmentId?.let { dao.getAttachment(it) }
            if (coverAttachmentId != null && (attachment == null || attachment.householdId != device.householdId || attachment.deleted)) return@withTransaction null
            val now = System.currentTimeMillis()
            val entity = TripEntity(current?.id ?: UUID.randomUUID().toString(), device.householdId, name.trim(), destination.trim(), startDate, endDate, encode(participantIds), current?.coverImageBase64, notes.trim(), false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId, coverAttachmentId, cropScale, cropOffsetX, cropOffsetY, current?.legacyBudgetAmountMinor, current?.legacyBudgetCurrencyCode ?: "EUR")
            dao.upsertTrip(entity)
            val oldCover = current?.coverAttachmentId
            if (oldCover != null && oldCover != coverAttachmentId && dao.countActiveAttachmentReferences(oldCover) == 0) dao.markAttachmentCleanupPending(oldCover)
            enqueueTrip(entity, if (current == null) "CREATE" else "UPDATE")
            entity.toModel()
        }
        before?.coverAttachmentId?.takeIf { it != coverAttachmentId }?.let { retryAttachmentCleanup(it) }
        return saved
    }

    override suspend fun deleteTrip(id: String) {
        val attachmentIds = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val trip = dao.getTripForHousehold(id, device.householdId) ?: return@withTransaction emptyList()
        if (trip.deleted) return@withTransaction emptyList()
        val now = System.currentTimeMillis()
        val updatedTrip = trip.copy(deleted = true, updatedAt = now, version = trip.version + 1, updatedByDevice = device.deviceId)
        dao.upsertTrip(updatedTrip)
        enqueueTrip(updatedTrip, "DELETE")
        dao.getAllPreparation(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, activeCatalogKey = null, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertPreparation(deleted)
            enqueuePreparation(deleted, "DELETE")
        }
        dao.getAllLuggage(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, activeSourceKey = null, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertLuggage(deleted)
            enqueueLuggage(deleted, "DELETE")
        }
        val captureFiles = captureRepository.tombstoneForTrip(id, device.deviceId, now)
        dao.getAllActivities(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertActivity(deleted)
            enqueueActivity(deleted, "DELETE")
        }
        dao.getAllAdditionalExpensesForTrip(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertAdditionalExpense(deleted)
            enqueueAdditionalExpense(deleted, "DELETE")
        }
        dao.getAllServicesForTrip(id).filterNot { it.deleted }.forEach { service ->
            val deleted = service.copy(deleted = true, updatedAt = now, version = service.version + 1, updatedByDevice = device.deviceId)
            dao.upsertService(deleted)
            enqueueService(deleted, "DELETE")
        }
        val documents = dao.getActiveServiceDocumentsForTrip(id)
        documents.forEach {
            val deletedDocument = it.copy(deleted = true, cleanupPending = true, version = it.version + 1, updatedAt = now, updatedByDevice = device.deviceId)
            dao.upsertServiceDocument(deletedDocument)
            enqueueServiceDocument(deletedDocument, device.householdId, "DELETE")
        }
        val ids = (documents.map { it.attachmentId } + listOfNotNull(trip.coverAttachmentId) + captureFiles).distinct()
        ids.forEach { if (dao.countActiveAttachmentReferences(it) == 0) dao.markAttachmentCleanupPending(it) }
        ids
        }
        attachmentIds.forEach { retryAttachmentCleanup(it) }
    }

    override suspend fun saveAdditionalExpense(id: String, tripId: String, concept: String, amountMinor: Long, currencyCode: String, dateEpochDay: Long, notes: String, expectedVersion: Long): TripAdditionalExpenseSaveResult = database.withTransaction {
        val cleanConcept = concept.trim()
        val currency = currencyCode.trim().uppercase()
        if (cleanConcept.isBlank() || amountMinor < 0L || !isValidCurrency(currency) || !TripDateRules.isValidEpochDay(dateEpochDay) || notes.length > 2000) return@withTransaction TripAdditionalExpenseSaveResult.INVALID
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(tripId, device.householdId) == null) return@withTransaction TripAdditionalExpenseSaveResult.INVALID
        val current = dao.getAdditionalExpense(id)
        if (current == null || current.deleted || current.tripId != tripId || current.version != expectedVersion) return@withTransaction TripAdditionalExpenseSaveResult.STALE
        val now = System.currentTimeMillis()
        val item = TripAdditionalExpenseEntity(
            id = current.id, tripId = tripId, concept = cleanConcept,
            amountMinor = amountMinor, currencyCode = currency, dateEpochDay = dateEpochDay, notes = notes.trim(),
            deleted = false, createdAt = current.createdAt, updatedAt = now,
            version = current.version + 1L, updatedByDevice = device.deviceId,
        )
        dao.upsertAdditionalExpense(item)
        enqueueAdditionalExpense(item, "UPDATE")
        TripAdditionalExpenseSaveResult.SAVED
    }

    override suspend fun deleteAdditionalExpense(id: String): Boolean = database.withTransaction {
        val current = dao.getAdditionalExpense(id) ?: return@withTransaction false
        if (current.deleted) return@withTransaction false
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction false
        val updated = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertAdditionalExpense(updated)
        enqueueAdditionalExpense(updated, "DELETE")
        true
    }

    private fun isValidCurrency(code: String): Boolean = code.length == 3 && runCatching { Currency.getInstance(code) }.isSuccess

    override suspend fun savePreparation(
        id: String?,
        expectedVersion: Long?,
        expectedCatalogDecisionVersion: Long?,
        tripId: String,
        name: String,
        category: String,
        completed: Boolean,
        catalogId: String?,
        dueDate: Long?,
        assignedPersonId: String?,
        notes: String,
    ): TripPreparationSaveResult = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank() || (dueDate != null && !TripDateRules.isValidEpochDay(dueDate))) return@withTransaction TripPreparationSaveResult.INVALID
        val now = System.currentTimeMillis()
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId) ?: return@withTransaction TripPreparationSaveResult.INVALID
        val current = id?.let { dao.getPreparation(it) }
        if (id != null && (current == null || current.tripId != tripId || current.deleted || expectedVersion == null || current.version != expectedVersion)) {
            return@withTransaction TripPreparationSaveResult.STALE
        }
        if (id == null && (expectedVersion != null || catalogId != null)) return@withTransaction TripPreparationSaveResult.INVALID
        if (current != null && current.catalogId != catalogId) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId != null && current.catalogId != catalogId) return@withTransaction TripPreparationSaveResult.INVALID
        val selectedCatalogEntry = current?.catalogId?.let(TripCatalog.entryById::get)
        if (current?.catalogId != null && selectedCatalogEntry == null) return@withTransaction TripPreparationSaveResult.INVALID
        if (selectedCatalogEntry != null && (TripCatalog.categoryId(category) != selectedCatalogEntry.categoryId || TripCatalog.categoryId(current.category) != selectedCatalogEntry.categoryId)) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId == null && TripCatalog.categoryId(category) !in TripCatalog.categoryById) return@withTransaction TripPreparationSaveResult.INVALID
        val participantIds = decode(trip.participantIdsJson)
        if (assignedPersonId != null && assignedPersonId != current?.assignedPersonId && assignedPersonId !in participantIds) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId != null) {
            val decision = dao.getCatalogDecision(tripId, current.catalogId)
            if (decision == null || decision.deleted || decision.state != TripCatalogStates.REQUIRED || expectedCatalogDecisionVersion == null || decision.version != expectedCatalogDecisionVersion) {
                return@withTransaction TripPreparationSaveResult.STALE
            }
        }
        val effectiveCompleted = if (current?.catalogId == TripCatalog.PACKING_PREPARATION_ID) packingCompleted(tripId) else current?.completed ?: completed
        val item = if (current == null) {
            TripPreparationEntity(UUID.randomUUID().toString(), tripId, cleanName, category, notes.trim(), dueDate, effectiveCompleted, null, null, false, now, now, 1, device.deviceId, assignedPersonId)
        } else {
            current.copy(
                name = cleanName,
                category = selectedCatalogEntry?.category ?: category,
                description = notes.trim(),
                dueDate = dueDate,
                completed = effectiveCompleted,
                assignedPersonId = assignedPersonId,
                updatedAt = now,
                version = current.version + 1,
                updatedByDevice = device.deviceId,
            )
        }
        dao.upsertPreparation(item)
        enqueuePreparation(item, if (current == null) "CREATE" else "UPDATE")
        TripPreparationSaveResult.SAVED
    }
    override suspend fun setPreparationCompleted(id: String, completed: Boolean) = database.withTransaction {
        val current = dao.getPreparation(id) ?: return@withTransaction
        if (current.deleted || current.completed == completed) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        if (current.catalogId == TripCatalog.PACKING_PREPARATION_ID) return@withTransaction
        val updated = current.copy(completed = completed, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "UPDATE")
    }
    override suspend fun deletePreparation(id: String) = database.withTransaction {
        val current = dao.getPreparation(id) ?: return@withTransaction
        if (current.deleted || current.catalogId != null) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(deleted = true, activeCatalogKey = null, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "DELETE")
    }
    override suspend fun saveLuggage(
        id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean, sourceKey: String?, category: String, expectedVersion: Long?,
    ): TripLuggageSaveResult = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank() || quantity <= 0 || category !in TripLuggageCategories.values) return@withTransaction TripLuggageSaveResult.INVALID
        val resolvedSourceKey = if (id == null) sourceKey?.let(TripPackingCatalog::canonicalSourceKey) else sourceKey
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(tripId, device.householdId) == null) return@withTransaction TripLuggageSaveResult.INVALID
        var current = id?.let { dao.getLuggage(it) }
        if (id != null && (current == null || current.tripId != tripId || current.deleted || expectedVersion == null || current.version != expectedVersion)) return@withTransaction TripLuggageSaveResult.STALE
        if (id == null && expectedVersion != null) return@withTransaction TripLuggageSaveResult.INVALID
        if (id == null && resolvedSourceKey != null) {
            val compatibleKeys = TripPackingCatalog.compatibleSourceKeys(sourceKey.orEmpty())
            val matchingRows = dao.getAllLuggage(tripId).filter { it.sourceKey in compatibleKeys }
            if (matchingRows.any { !it.deleted }) return@withTransaction TripLuggageSaveResult.ALREADY_EXISTS
            current = matchingRows.maxWithOrNull(compareBy<TripLuggageEntity> { it.version }.thenBy { it.updatedAt })
            if (current != null && current.tripId != tripId) return@withTransaction TripLuggageSaveResult.INVALID
        }
        if (current != null && current.tripId != tripId) return@withTransaction TripLuggageSaveResult.INVALID
        if (id != null && current?.sourceKey != resolvedSourceKey) return@withTransaction TripLuggageSaveResult.INVALID
        val now = System.currentTimeMillis()
        val item = if (current == null) {
            TripLuggageEntity(resolvedSourceKey?.let { "luggage:$tripId:$it" } ?: UUID.randomUUID().toString(), tripId, cleanName, quantity, prepared, resolvedSourceKey, resolvedSourceKey, false, now, now, 1, device.deviceId, category)
        } else if (current.deleted) {
            current.copy(activeSourceKey = current.sourceKey, deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        } else {
            current.copy(name = cleanName, quantity = quantity, prepared = prepared, category = category, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        }
        dao.upsertLuggage(item)
        enqueueLuggage(item, if (current == null) "CREATE" else "UPDATE")
        reconcilePackingPreparation(tripId, device.deviceId)
        TripLuggageSaveResult.SAVED
    }
    override suspend fun setLuggagePrepared(id: String, prepared: Boolean) = database.withTransaction {
        val current = dao.getLuggage(id) ?: return@withTransaction
        if (current.deleted || current.prepared == prepared) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(prepared = prepared, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(updated)
        enqueueLuggage(updated, "UPDATE")
        reconcilePackingPreparation(current.tripId, device.deviceId)
    }
    override suspend fun deleteLuggage(id: String) = database.withTransaction {
        val current = dao.getLuggage(id) ?: return@withTransaction
        if (current.deleted) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(deleted = true, activeSourceKey = null, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(updated)
        enqueueLuggage(updated, "DELETE")
        reconcilePackingPreparation(current.tripId, device.deviceId)
    }
    override suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String, dateEpochDay: Long?, endMinutes: Int?, durationMinutes: Int?, notes: String, expectedVersion: Long?, endsNextDay: Boolean?, durationIsManual: Boolean?, photoAttachmentId: String?, photoAttachmentSpecified: Boolean, locationLatitude: Double?, locationLongitude: Double?, linkedServiceId: String?, captureChanges: ActivityCaptureChanges?): TripActivitySaveResult {
        val result = captureRepository.commitActivity(
            type = ActivityCaptureActivityType.TRIP,
            existingActivityId = id,
            changes = captureChanges,
            saveActivity = { activityId ->
                saveActivityInTransaction(id, activityId, tripId, dayIndex, startMinutes, title, type, location,
                    dateEpochDay, endMinutes, durationMinutes, notes, expectedVersion, endsNextDay,
                    durationIsManual, photoAttachmentId, photoAttachmentSpecified, locationLatitude,
                    locationLongitude, linkedServiceId)
            },
            activityWasSaved = { it == TripActivitySaveResult.SAVED },
        )
        return when (result) {
            is ActivityCaptureCommit.Committed -> result.activityResult
            is ActivityCaptureCommit.Rejected -> result.activityResult?.takeIf { it != TripActivitySaveResult.SAVED }
                ?: if (result.reason == ActivityCaptureCommit.Reason.CONFLICT && id != null) {
                    TripActivitySaveResult.STALE
                } else {
                    TripActivitySaveResult.INVALID
                }
        }
    }

    private suspend fun saveActivityInTransaction(
        id: String?, activityId: String, tripId: String, dayIndex: Int, startMinutes: Int?, title: String,
        type: String, location: String, dateEpochDay: Long?, endMinutes: Int?, durationMinutes: Int?, notes: String,
        expectedVersion: Long?, endsNextDay: Boolean?, durationIsManual: Boolean?, photoAttachmentId: String?,
        photoAttachmentSpecified: Boolean, locationLatitude: Double?, locationLongitude: Double?, linkedServiceId: String?,
    ): TripActivitySaveResult {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || dayIndex < 0 || (startMinutes != null && startMinutes !in 0..1439) || (endMinutes != null && endMinutes !in 0..1439) || (durationMinutes != null && durationMinutes !in 1..10080) || !TripDateRules.isValidEpochDay(dateEpochDay) || (locationLatitude == null) != (locationLongitude == null) || locationLatitude?.let { !it.isFinite() || it !in -90.0..90.0 } == true || locationLongitude?.let { !it.isFinite() || it !in -180.0..180.0 } == true) return TripActivitySaveResult.INVALID
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId) ?: return TripActivitySaveResult.INVALID
        val linkedService = linkedServiceId?.let { serviceId -> dao.getService(serviceId)?.takeIf { !it.deleted && it.tripId == tripId } ?: return TripActivitySaveResult.INVALID }
        if (!TripDateRules.isValidInterval(trip.startDate, trip.endDate) || dateEpochDay == null || !TripDateRules.isWithinTrip(trip.startDate, trip.endDate, dateEpochDay)) return TripActivitySaveResult.INVALID
        val tripDayCount = TripDateRules.dayCount(trip.startDate, trip.endDate)
        if (tripDayCount != null && dayIndex.toLong() >= tripDayCount) return TripActivitySaveResult.INVALID
        if (trip.startDate?.plus(dayIndex) != dateEpochDay) return TripActivitySaveResult.INVALID
        val current = id?.let { dao.getActivity(it) }
        if (id != null && current == null) return TripActivitySaveResult.STALE
        if (current != null && current.tripId != tripId) return TripActivitySaveResult.INVALID
        if (current?.deleted == true || (current != null && expectedVersion != null && current.version != expectedVersion)) return TripActivitySaveResult.STALE
        if (id == null && dao.getActivity(activityId) != null) return TripActivitySaveResult.STALE
        val resolvedPhotoId = if (photoAttachmentSpecified) photoAttachmentId else current?.photoAttachmentId
        if (resolvedPhotoId != null) {
            val attachment = dao.getAttachment(resolvedPhotoId) ?: return TripActivitySaveResult.INVALID
            if (attachment.householdId != device.householdId || attachment.deleted || !attachment.mimeType.startsWith("image/")) return TripActivitySaveResult.INVALID
        }
        val resolvedEndsNextDay = endsNextDay ?: current?.endsNextDay ?: false
        val automaticDuration = TripActivityRules.calculatedDuration(startMinutes, endMinutes, resolvedEndsNextDay)
        val resolvedDurationIsManual = durationIsManual ?: current?.durationIsManual ?: (durationMinutes != null && durationMinutes != automaticDuration)
        if (resolvedEndsNextDay && TripActivityRules.calculatedDuration(startMinutes, endMinutes, true) == null) return TripActivitySaveResult.INVALID
        if (resolvedDurationIsManual && durationMinutes == null) return TripActivitySaveResult.INVALID
        val resolvedDuration = if (resolvedDurationIsManual) durationMinutes else automaticDuration
        val now = System.currentTimeMillis()
        val item = if (current == null) {
            TripActivityEntity(activityId, tripId, dayIndex, startMinutes, cleanTitle, type.trim().ifBlank { "Actividad" }, location.trim(), notes.trim(), false, now, now, 1, device.deviceId, dateEpochDay, endMinutes, resolvedDuration, completed = false, endsNextDay = resolvedEndsNextDay, durationIsManual = resolvedDurationIsManual, photoAttachmentId = resolvedPhotoId, locationLatitude = locationLatitude, locationLongitude = locationLongitude)
        } else {
            current.copy(dayIndex = dayIndex, startMinutes = startMinutes, title = cleanTitle, type = type.trim().ifBlank { current.type }, location = location.trim(), notes = notes.trim(), dateEpochDay = dateEpochDay, endMinutes = endMinutes, durationMinutes = resolvedDuration, endsNextDay = resolvedEndsNextDay, durationIsManual = resolvedDurationIsManual, photoAttachmentId = resolvedPhotoId, locationLatitude = locationLatitude, locationLongitude = locationLongitude, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        }
        dao.upsertActivity(item)
        if (linkedService != null && item.id !in decode(linkedService.relatedActivityIdsJson)) {
            val updatedService = linkedService.copy(
                relatedActivityIdsJson = encode(decode(linkedService.relatedActivityIdsJson) + item.id),
                updatedAt = now,
                version = linkedService.version + 1,
                updatedByDevice = device.deviceId,
            )
            dao.upsertService(updatedService)
            enqueueService(updatedService, "UPDATE")
        }
        current?.photoAttachmentId?.takeIf { it != resolvedPhotoId }?.let { oldId ->
            if (dao.countActiveAttachmentReferences(oldId) == 0) dao.markAttachmentCleanupPending(oldId)
        }
        enqueueActivity(item, if (current == null) "CREATE" else "UPDATE")
        return TripActivitySaveResult.SAVED
    }
    override suspend fun deleteActivity(id: String, expectedVersion: Long?): Boolean {
        val cleanup = database.withTransaction {
            val current = dao.getActivity(id) ?: return@withTransaction null
            if (current.deleted || (expectedVersion != null && current.version != expectedVersion)) return@withTransaction null
            val device = deviceManager.ensureDevice()
            if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction null
            val updated = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
            dao.upsertActivity(updated)
            val now = updated.updatedAt
            dao.getAllServicesForTrip(current.tripId).filter { !it.deleted && id in decode(it.relatedActivityIdsJson) }.forEach { service ->
                val updatedService = service.copy(
                    relatedActivityIdsJson = encode(decode(service.relatedActivityIdsJson) - id),
                    updatedAt = now,
                    version = service.version + 1,
                    updatedByDevice = device.deviceId,
                )
                dao.upsertService(updatedService)
                enqueueService(updatedService, "UPDATE")
            }
            val captureFiles = captureRepository.tombstoneForActivity(com.majyd.casa.data.model.ActivityCaptureOwner.Trip(id), device.deviceId, now)
            val photoFiles = current.photoAttachmentId?.takeIf { dao.countActiveAttachmentReferences(it) == 0 }?.also { dao.markAttachmentCleanupPending(it) }
            enqueueActivity(updated, "DELETE")
            listOfNotNull(photoFiles) + captureFiles
        } ?: return false
        cleanup.forEach { retryAttachmentCleanup(it) }
        return true
    }
    override suspend fun setActivityCompleted(id: String, completed: Boolean): Boolean = database.withTransaction {
        val current = dao.getActivity(id) ?: return@withTransaction false
        if (current.deleted) return@withTransaction false
        if (current.completed == completed) return@withTransaction true
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction false
        val updated = current.copy(completed = completed, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(updated)
        enqueueActivity(updated, "UPDATE")
        true
    }

    override suspend fun setCatalogDecision(tripId: String, catalogId: String, state: String): Boolean =
        setCatalogDecisions(tripId, listOf(catalogId), state)

    override suspend fun setCatalogDecisions(tripId: String, catalogIds: List<String>, state: String): Boolean = database.withTransaction {
        if (state !in setOf(TripCatalogStates.UNREVIEWED, TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED)) return@withTransaction false
        val entries = catalogIds.distinct().map { id -> TripCatalog.entryById[id] ?: return@withTransaction false }
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(tripId, device.householdId) == null) return@withTransaction false
        val now = System.currentTimeMillis()
        for (entry in entries) {
            val catalogId = entry.id
            val current = dao.getCatalogDecision(tripId, catalogId)
            if (!(current == null && state == TripCatalogStates.UNREVIEWED) && (current == null || current.state != state || current.deleted)) {
                val decision = TripCatalogDecisionEntity(tripId, catalogId, state, false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId)
                dao.upsertCatalogDecision(decision)
                enqueueCatalogDecision(decision, device.householdId, if (current == null) "CREATE" else "UPDATE")
            }
            val linked = dao.getActivePreparationByCatalogId(tripId, catalogId)
                ?: dao.getPreparationByCatalogId(tripId, catalogId)
            if (state == TripCatalogStates.REQUIRED) {
                val completed = if (catalogId == TripCatalog.PACKING_PREPARATION_ID) packingCompleted(tripId) else linked?.completed ?: false
                val task = if (linked == null) {
                    TripPreparationEntity(
                        id = "prep:$tripId:$catalogId",
                        tripId = tripId,
                        name = entry.name,
                        category = entry.category,
                        description = "",
                        dueDate = null,
                        completed = completed,
                        catalogId = catalogId,
                        activeCatalogKey = catalogId,
                        deleted = false,
                        createdAt = now,
                        updatedAt = now,
                        version = 1,
                        updatedByDevice = device.deviceId,
                    )
                } else if (linked.deleted) {
                    linked.copy(
                        category = entry.category,
                        completed = completed,
                        activeCatalogKey = catalogId,
                        deleted = false,
                        updatedAt = now,
                        version = linked.version + 1,
                        updatedByDevice = device.deviceId,
                    )
                } else if (linked.category != entry.category || linked.completed != completed) {
                    linked.copy(
                        category = entry.category,
                        completed = completed,
                        updatedAt = now,
                        version = linked.version + 1,
                        updatedByDevice = device.deviceId,
                    )
                } else {
                    linked
                }
                if (linked == null || linked.deleted || task != linked) {
                    dao.upsertPreparation(task)
                    enqueuePreparation(task, if (linked == null) "CREATE" else "UPDATE")
                }
            } else if (linked != null && !linked.deleted) {
                val withdrawn = linked.copy(
                    deleted = true,
                    activeCatalogKey = null,
                    updatedAt = now,
                    version = linked.version + 1,
                    updatedByDevice = device.deviceId,
                )
                dao.upsertPreparation(withdrawn)
                enqueuePreparation(withdrawn, "DELETE")
            }
        }
        true
    }

    override suspend fun reconcileMigrationRepairs() = database.withTransaction {
        val device = deviceManager.ensureDevice()
        database.tripRepairPendingDao().all().forEach { pending ->
            val published = when (pending.entityType) {
                "trip_preparation" -> dao.getPreparation(pending.entityId)?.let { item ->
                    if (dao.getTripForHousehold(item.tripId, device.householdId) == null) false
                    else { enqueuePreparation(item, "REPAIR"); true }
                } ?: true
                "trip_luggage" -> dao.getLuggage(pending.entityId)?.let { item ->
                    if (dao.getTripForHousehold(item.tripId, device.householdId) == null) false
                    else { enqueueLuggage(item, "REPAIR"); true }
                } ?: true
                else -> true
            }
            if (published) database.tripRepairPendingDao().delete(pending.entityType, pending.entityId)
        }
    }

    private fun TripEntity.toModel() = TripItem(id, name, destination, startDate, endDate, decode(participantIdsJson), notes, coverAttachmentId, coverCropScale, coverCropOffsetX, coverCropOffsetY, version)
    private fun TripAdditionalExpenseEntity.toModel() = TripAdditionalExpenseItem(id, tripId, concept, amountMinor, currencyCode, dateEpochDay, notes, version)
    private fun TripPreparationEntity.toModel() = TripPreparationItem(
        id = id,
        tripId = tripId,
        name = name,
        category = catalogId?.let(TripCatalog.entryById::get)?.category ?: category,
        completed = completed,
        catalogId = catalogId,
        dueDate = dueDate,
        assignedPersonId = assignedPersonId,
        notes = description,
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )

    private suspend fun packingCompleted(tripId: String): Boolean {
        val activeLuggage = dao.getAllLuggage(tripId).filterNot { it.deleted }
        return activeLuggage.isNotEmpty() && activeLuggage.all { it.prepared }
    }

    private suspend fun reconcilePackingPreparation(tripId: String, deviceId: String) {
        val decision = dao.getCatalogDecision(tripId, TripCatalog.PACKING_PREPARATION_ID)
        if (decision?.state != TripCatalogStates.REQUIRED || decision.deleted) return
        val linked = dao.getActivePreparationByCatalogId(tripId, TripCatalog.PACKING_PREPARATION_ID) ?: return
        val completed = packingCompleted(tripId)
        if (linked.completed == completed) return
        val updated = linked.copy(
            completed = completed,
            updatedAt = System.currentTimeMillis(),
            version = linked.version + 1,
            updatedByDevice = deviceId,
        )
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "UPDATE")
    }

    private fun encode(ids: Set<String>) = Json.encodeToString(ListSerializer(String.serializer()), ids.toList())
    private fun decode(value: String) = runCatching { Json.decodeFromString(ListSerializer(String.serializer()), value).toSet() }.getOrDefault(emptySet())

    private suspend fun enqueueTrip(item: TripEntity, operationType: String) {
        val attachment = item.coverAttachmentId?.let { dao.getAttachment(it) }
        syncOperationRepository.enqueue(item.householdId, item.updatedByDevice, "trip", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("trip", item.id, item.householdId, name = item.name, destination = item.destination, startDate = item.startDate, endDate = item.endDate, participantIdsJson = item.participantIdsJson, notes = item.notes, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice, coverAttachmentId = item.coverAttachmentId, coverAttachmentSpecified = true, coverDisplayName = attachment?.displayName.orEmpty(), coverMimeType = attachment?.mimeType.orEmpty(), coverByteSize = attachment?.byteSize ?: 0L, coverSha256 = attachment?.sha256.orEmpty(), coverCropAttachmentId = item.coverAttachmentId, coverCropScale = item.coverCropScale, coverCropOffsetX = item.coverCropOffsetX, coverCropOffsetY = item.coverCropOffsetY)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueAdditionalExpense(item: TripAdditionalExpenseEntity, operationType: String) {
        val trip = dao.getTrip(item.tripId) ?: return
        syncOperationRepository.enqueue(
            trip.householdId, item.updatedByDevice, "trip_additional_expense", item.id,
            TripSyncPayloadCodec.encode(TripSyncPayload(
                kind = "additional_expense", id = item.id, householdId = trip.householdId, tripId = item.tripId,
                additionalExpenseConcept = item.concept, additionalExpenseAmountMinor = item.amountMinor,
                additionalExpenseCurrencyCode = item.currencyCode, additionalExpenseDateEpochDay = item.dateEpochDay,
                notes = item.notes, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt,
                version = item.version, updatedByDevice = item.updatedByDevice,
            )), item.version, item.updatedAt, item.deleted, operationType,
        )
    }

    private suspend fun enqueueInformation(item: TripInformationEntity, householdId: String, operationType: String) {
        syncOperationRepository.enqueue(
            householdId = householdId,
            deviceId = item.updatedByDevice,
            entityType = "trip_information",
            entityId = item.id,
            payload = TripSyncPayloadCodec.encode(TripSyncPayload(
                kind = "information",
                id = item.id,
                householdId = householdId,
                tripId = item.tripId,
                informationName = item.name,
                informationText = item.information,
                informationPosition = item.position,
                deleted = item.deleted,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt,
                version = item.version,
                updatedByDevice = item.updatedByDevice,
            )),
            version = item.version,
            updatedAt = item.updatedAt,
            deleted = item.deleted,
            operationType = operationType,
        )
    }

    private suspend fun enqueueServiceDocument(item: TripServiceDocumentEntity, householdId: String, operationType: String) {
        val service = dao.getService(item.serviceId) ?: return
        val trip = dao.getTrip(item.tripId)
        if (service.tripId != item.tripId || trip?.householdId != householdId) return
        val record = ServiceDocumentSyncRecord(
            id = item.id, tripId = item.tripId, serviceId = item.serviceId, displayName = item.displayName,
            mimeType = item.mimeType, byteSize = item.byteSize, sha256 = item.sha256, deleted = item.deleted,
            createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version,
            updatedByDevice = item.updatedByDevice.ifBlank { service.updatedByDevice },
        )
        enqueueService(service, operationType, record)
    }

    private suspend fun enqueuePreparation(item: TripPreparationEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_preparation", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("preparation", item.id, householdId, tripId = item.tripId, name = item.name, category = item.category, notes = item.description, dueDate = item.dueDate, completed = item.completed, catalogId = item.catalogId, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice, assignedPersonId = item.assignedPersonId, assignedPersonIdSpecified = true)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueCatalogDecision(item: TripCatalogDecisionEntity, householdId: String, operationType: String) {
        syncOperationRepository.enqueue(
            householdId,
            item.updatedByDevice,
            "trip_catalog_decision",
            "${item.tripId}:${item.catalogId}",
            TripSyncPayloadCodec.encode(TripSyncPayload("catalog_decision", "${item.tripId}:${item.catalogId}", householdId, tripId = item.tripId, catalogId = item.catalogId, decisionState = item.state, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)),
            item.version,
            item.updatedAt,
            item.deleted,
            operationType,
        )
    }

    private suspend fun enqueueLuggage(item: TripLuggageEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_luggage", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("luggage", item.id, householdId, tripId = item.tripId, name = item.name, quantity = item.quantity, prepared = item.prepared, sourceKey = item.sourceKey, luggageCategory = item.category, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueActivity(item: TripActivityEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_activity", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("activity", item.id, householdId, tripId = item.tripId, dayIndex = item.dayIndex, startMinutes = item.startMinutes, title = item.title, type = item.type, location = item.location, notes = item.notes, activityDateEpochDay = item.dateEpochDay, activityEndMinutes = item.endMinutes, activityDurationMinutes = item.durationMinutes, activityCompleted = item.completed, activityEndsNextDay = item.endsNextDay, activityDurationIsManual = item.durationIsManual, activityLocationLatitude = item.locationLatitude, activityLocationLongitude = item.locationLongitude, activityLocationCoordinatesSpecified = true, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueService(
        item: TripServiceEntity,
        operationType: String,
        document: ServiceDocumentSyncRecord? = null,
    ) {
        val trip = dao.getTrip(item.tripId) ?: return
        val payload = TripSyncPayload(
            kind = "service", id = item.id, householdId = trip.householdId, tripId = item.tripId, title = item.title,
            serviceType = item.serviceType, provider = item.provider, confirmationCode = item.confirmationCode,
            serviceStartDate = item.startDate, serviceEndDate = item.endDate, serviceStartMinutes = item.startMinutes,
            serviceEndMinutes = item.endMinutes, location = item.location, contactPhone = item.contactPhone, contactEmail = item.contactEmail,
            notes = item.notes, serviceParticipantIdsJson = item.participantsJson, currencyCode = item.currencyCode,
            totalAmountMinor = item.totalAmountMinor, paidAmountMinor = item.paidAmountMinor, paymentDueDate = item.paymentDueDate,
            cancellationInfo = item.cancellationInfo, linksJson = item.linksJson, relatedActivityIdsJson = item.relatedActivityIdsJson,
            relatedPreparationIdsJson = item.relatedPreparationIdsJson,
            serviceDetailsJson = item.detailsJson,
            serviceFinancialMetadataIncluded = true,
            serviceCancelled = item.cancelled,
            legacyPaidReconciledMinor = item.legacyPaidReconciledMinor,
            serviceDocument = document,
            deleted = item.deleted, createdAt = item.createdAt,
            updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice,
        )
        syncOperationRepository.enqueue(trip.householdId, item.updatedByDevice, "trip_service", item.id, TripSyncPayloadCodec.encode(payload), item.version, item.updatedAt, item.deleted, operationType)
    }

    private fun TripServiceEntity.toServiceItem() = TripServiceItem(
        id, tripId, TripServiceType.fromId(serviceType), title, provider, confirmationCode, startDate, endDate, startMinutes, endMinutes,
        location, contactPhone, contactEmail, notes, decode(participantsJson), currencyCode, totalAmountMinor, paidAmountMinor, paymentDueDate,
        cancellationInfo, runCatching { Json.decodeFromString(ListSerializer(TripServiceLink.serializer()), linksJson) }.getOrDefault(emptyList()),
        decode(relatedActivityIdsJson), decode(relatedPreparationIdsJson), version = version,
        details = runCatching { Json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), detailsJson) }.getOrDefault(emptyMap()),
        cancelled = cancelled,
        legacyPaidReconciledMinor = legacyPaidReconciledMinor,
    )

    private fun TripServiceDocumentEntity.toDocumentItem(available: Boolean, availability: TripAttachmentAvailability = if (available) TripAttachmentAvailability.LOCAL else TripAttachmentAvailability.PENDING) = TripServiceDocumentItem(
        id = id,
        serviceId = serviceId,
        displayName = displayName,
        mimeType = mimeType,
        byteSize = byteSize,
        sha256 = sha256,
        localPath = localPath,
        availableLocal = available,
        availability = availability,
    )

    private fun TripActivityEntity.toActivityItem() = TripActivityItem(
        id = id, tripId = tripId, dayIndex = dayIndex, startMinutes = startMinutes, title = title, type = type,
        location = location, dateEpochDay = dateEpochDay, endMinutes = endMinutes, durationMinutes = durationMinutes,
        notes = notes, version = version, completed = completed, endsNextDay = endsNextDay,
        durationIsManual = durationIsManual, photoAttachmentId = photoAttachmentId,
        locationLatitude = locationLatitude, locationLongitude = locationLongitude,
    )

    private companion object {
        const val CLEANUP_BATCH_SIZE = 4
        const val ORPHAN_SWEEP_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}
