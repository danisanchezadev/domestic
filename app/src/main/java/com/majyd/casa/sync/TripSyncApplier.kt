package com.majyd.casa.sync

import androidx.room.withTransaction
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
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripDateRules
import com.majyd.casa.data.model.TripActivityRules
import com.majyd.casa.data.model.TripCoverCropRules
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TripSyncApplier @Inject constructor(
    private val database: CasaDatabase,
    private val operationRepository: SyncOperationRepository,
) {
    private val conflictResolver = DeterministicConflictResolver()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun apply(operation: SyncOperation): Boolean {
        if (operationRepository.get(operation.operationId) != null) return true
        return database.withTransaction {
            val payload = TripSyncPayloadCodec.decode(operation.payload) ?: return@withTransaction false
            if (payload.householdId != operation.householdId || payload.id != operation.entityId) return@withTransaction false
            val expectedType = when (payload.kind) {
                "trip" -> "trip"
                "preparation" -> "trip_preparation"
                "luggage" -> "trip_luggage"
                "activity" -> "trip_activity"
                "catalog_decision" -> "trip_catalog_decision"
                "service" -> "trip_service"
                "additional_expense" -> "trip_additional_expense"
                "information" -> "trip_information"
                else -> return@withTransaction false
            }
            if (operation.entityType != expectedType) return@withTransaction false
            val dao = database.tripDao()
            val accepted = when (payload.kind) {
                "trip" -> {
                    if (!TripDateRules.isValidInterval(payload.startDate, payload.endDate)) return@withTransaction false
                    val local = dao.getTrip(payload.id)
                    if (local != null && local.householdId != payload.householdId) return@withTransaction false
                    if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
                        val incomingCoverId = if (payload.coverAttachmentSpecified) payload.coverAttachmentId else local?.coverAttachmentId
                        if (!payload.deleted && payload.coverAttachmentSpecified && incomingCoverId != null) {
                            if (!isValidAttachmentMetadata(incomingCoverId, payload.coverMimeType, payload.coverByteSize, payload.coverSha256) ||
                                payload.coverMimeType !in IMAGE_TYPES || payload.coverByteSize > com.majyd.casa.data.files.TripAttachmentStore.MAX_COVER_BYTES ||
                                !isSafeDisplayName(payload.coverDisplayName)
                            ) return@withTransaction false
                            if (payload.coverCropAttachmentId == incomingCoverId && (
                                    payload.coverCropScale !in TripCoverCropRules.MIN_SCALE..TripCoverCropRules.MAX_SCALE ||
                                        payload.coverCropOffsetX !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET ||
                                        payload.coverCropOffsetY !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET
                                    )) return@withTransaction false
                            val existingAttachment = dao.getAttachment(incomingCoverId)
                            if (existingAttachment != null && existingAttachment.householdId != payload.householdId) return@withTransaction false
                            if (existingAttachment != null && (existingAttachment.byteSize != payload.coverByteSize ||
                                    existingAttachment.mimeType != payload.coverMimeType ||
                                    !existingAttachment.sha256.equals(payload.coverSha256, ignoreCase = true))) return@withTransaction false
                            dao.upsertAttachment(TripAttachmentEntity(incomingCoverId, payload.householdId, payload.coverDisplayName, payload.coverMimeType, payload.coverByteSize, payload.coverSha256, incomingCoverId, payload.createdAt, false, false))
                        }
                        val cropMatchesPhoto = payload.coverCropAttachmentId == incomingCoverId
                        val cropScale = when {
                            !payload.coverAttachmentSpecified -> local?.coverCropScale ?: 1f
                            cropMatchesPhoto -> payload.coverCropScale
                            else -> 1f
                        }
                        val cropOffsetX = when {
                            !payload.coverAttachmentSpecified -> local?.coverCropOffsetX ?: 0f
                            cropMatchesPhoto -> payload.coverCropOffsetX
                            else -> 0f
                        }
                        val cropOffsetY = when {
                            !payload.coverAttachmentSpecified -> local?.coverCropOffsetY ?: 0f
                            cropMatchesPhoto -> payload.coverCropOffsetY
                            else -> 0f
                        }
                        val incomingLegacyBudgetAmount = payload.legacyTripBudgetAmountMinor
                        val incomingLegacyBudgetCurrency = payload.legacyTripBudgetCurrencyCode.trim().uppercase()
                        val preserveIncomingLegacyBudget = payload.legacyTripBudgetSpecified &&
                            (incomingLegacyBudgetAmount == null || incomingLegacyBudgetAmount >= 0L) && isValidCurrency(incomingLegacyBudgetCurrency)
                        dao.upsertTrip(TripEntity(payload.id, payload.householdId, payload.name, payload.destination, payload.startDate, payload.endDate, payload.participantIdsJson, local?.coverImageBase64, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, incomingCoverId, cropScale, cropOffsetX, cropOffsetY, if (preserveIncomingLegacyBudget) incomingLegacyBudgetAmount else local?.legacyBudgetAmountMinor, if (preserveIncomingLegacyBudget) incomingLegacyBudgetCurrency else local?.legacyBudgetCurrencyCode ?: "EUR"))
                        if (payload.deleted && local != null) {
                            dao.getAllAdditionalExpensesForTrip(payload.id).filterNot { it.deleted }.forEach { expense ->
                                dao.upsertAdditionalExpense(expense.copy(deleted = true, updatedAt = payload.updatedAt, version = expense.version + 1, updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId }))
                            }
                            dao.getActiveServiceDocumentsForTrip(payload.id).forEach { document ->
                                dao.upsertServiceDocument(document.copy(deleted = true, cleanupPending = true))
                                if (dao.countActiveAttachmentReferences(document.attachmentId) == 0) dao.markAttachmentCleanupPending(document.attachmentId)
                            }
                            local.coverAttachmentId?.let { attachmentId ->
                                if (dao.countActiveAttachmentReferences(attachmentId) == 0) dao.markAttachmentCleanupPending(attachmentId)
                            }
                        }
                    }
                    true
                }
                "preparation" -> applyPreparation(dao, operation, payload)
                "luggage" -> applyLuggage(dao, operation, payload)
                "activity" -> applyActivity(dao, operation, payload)
                "catalog_decision" -> applyCatalogDecision(dao, operation, payload)
                "service" -> applyService(dao, operation, payload)
                "additional_expense" -> applyAdditionalExpense(dao, operation, payload)
                "information" -> applyInformation(dao, operation, payload)
                else -> return@withTransaction false
            }
            if (accepted) record(operation)
            accepted
        }
    }

    private suspend fun applyAdditionalExpense(
        dao: com.majyd.casa.data.local.dao.TripDao,
        operation: SyncOperation,
        payload: TripSyncPayload,
    ): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        if (!payload.deleted && (payload.additionalExpenseConcept.isBlank() || payload.additionalExpenseAmountMinor < 0L ||
                payload.additionalExpenseDateEpochDay == null || !TripDateRules.isValidEpochDay(payload.additionalExpenseDateEpochDay) ||
                !isValidCurrency(payload.additionalExpenseCurrencyCode) || payload.notes.length > 2000)) return false
        val local = dao.getAdditionalExpense(payload.id)
        if (local != null && local.tripId != payload.tripId) return false
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertAdditionalExpense(TripAdditionalExpenseEntity(
                id = payload.id, tripId = payload.tripId, concept = payload.additionalExpenseConcept,
                amountMinor = payload.additionalExpenseAmountMinor, currencyCode = payload.additionalExpenseCurrencyCode,
                dateEpochDay = payload.additionalExpenseDateEpochDay ?: local?.dateEpochDay ?: 0L,
                notes = payload.notes, deleted = payload.deleted, createdAt = payload.createdAt,
                updatedAt = payload.updatedAt, version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
            ))
        }
        return true
    }

    private suspend fun applyInformation(
        dao: com.majyd.casa.data.local.dao.TripDao,
        operation: SyncOperation,
        payload: TripSyncPayload,
    ): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        if (!payload.deleted && (payload.informationName.isBlank() || payload.informationText.isBlank() || payload.informationPosition < 0)) return false
        val local = dao.getInformation(payload.id)
        if (local != null && local.tripId != payload.tripId) return false
        if (local == null || conflictResolver.incomingWins(
                local.version, local.updatedAt, local.updatedByDevice,
                payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId },
            )) {
            dao.upsertInformation(TripInformationEntity(
                id = payload.id,
                tripId = payload.tripId,
                name = payload.informationName,
                information = payload.informationText,
                position = payload.informationPosition,
                deleted = payload.deleted,
                createdAt = payload.createdAt,
                updatedAt = payload.updatedAt,
                version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
            ))
        }
        return true
    }

    private fun isValidCurrency(code: String): Boolean = code.length == 3 && runCatching { java.util.Currency.getInstance(code) }.isSuccess

    private suspend fun applyPreparation(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getPreparation(payload.id)
        val assignedPersonId = if (payload.assignedPersonIdSpecified) payload.assignedPersonId else local?.assignedPersonId
        val participantIds = runCatching { json.decodeFromString(ListSerializer(String.serializer()), trip.participantIdsJson).toSet() }.getOrDefault(emptySet())
        if (assignedPersonId != null && assignedPersonId != local?.assignedPersonId && assignedPersonId !in participantIds) return false
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertPreparation(TripPreparationEntity(
                id = payload.id,
                tripId = payload.tripId,
                name = payload.name,
                category = payload.category,
                description = payload.notes,
                dueDate = payload.dueDate,
                completed = payload.completed,
                catalogId = payload.catalogId,
                activeCatalogKey = payload.catalogId?.takeUnless { payload.deleted },
                deleted = payload.deleted,
                createdAt = payload.createdAt,
                updatedAt = payload.updatedAt,
                version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
                assignedPersonId = assignedPersonId,
            ))
        }
        val accepted = local == null || local.tripId == payload.tripId
        if (accepted && payload.catalogId != null) reconcileCatalogPreparation(dao, payload.tripId, payload.catalogId)
        return accepted
    }

    private suspend fun applyLuggage(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getLuggage(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertLuggage(TripLuggageEntity(payload.id, payload.tripId, payload.name, payload.quantity, payload.prepared, payload.sourceKey, payload.sourceKey?.takeUnless { payload.deleted }, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, payload.luggageCategory ?: local?.category ?: "Otros"))
        }
        val accepted = local == null || local.tripId == payload.tripId
        if (accepted) reconcilePackingCompletion(dao, payload.tripId)
        return accepted
    }

    private suspend fun applyActivity(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        if (payload.dayIndex < 0 || (payload.startMinutes != null && payload.startMinutes !in 0..1439) || (payload.activityEndMinutes != null && payload.activityEndMinutes !in 0..1439) || (payload.activityDurationMinutes != null && payload.activityDurationMinutes !in 1..10080)) return false
        val activityDate = payload.activityDateEpochDay ?: trip.startDate?.plus(payload.dayIndex)
        val local = dao.getActivity(payload.id)
        if (!payload.deleted) {
            if (activityDate != null && !TripDateRules.isValidEpochDay(activityDate)) return false
            if (payload.activityEndsNextDay == true && TripActivityRules.calculatedDuration(payload.startMinutes, payload.activityEndMinutes, true) == null) return false
            if (payload.activityDurationIsManual == true && payload.activityDurationMinutes == null) return false
            val latitude = payload.activityLocationLatitude
            val longitude = payload.activityLocationLongitude
            if (payload.activityLocationCoordinatesSpecified && ((latitude == null) != (longitude == null) || latitude?.let { !it.isFinite() || it !in -90.0..90.0 } == true || longitude?.let { !it.isFinite() || it !in -180.0..180.0 } == true)) return false
        }
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertActivity(
                TripActivityEntity(
                    payload.id,
                    payload.tripId,
                    payload.dayIndex,
                    payload.startMinutes,
                    payload.title,
                    payload.type,
                    payload.location,
                    payload.notes,
                    payload.deleted,
                    payload.createdAt,
                    payload.updatedAt,
                    payload.version,
                    payload.updatedByDevice.ifBlank { operation.deviceId },
                    activityDate,
                    payload.activityEndMinutes,
                    payload.activityDurationMinutes,
                    payload.activityCompleted ?: local?.completed ?: false,
                    payload.activityEndsNextDay ?: local?.endsNextDay ?: false,
                    payload.activityDurationIsManual ?: local?.durationIsManual ?: false,
                    if (payload.deleted) null else local?.photoAttachmentId,
                    if (payload.activityLocationCoordinatesSpecified) payload.activityLocationLatitude else local?.locationLatitude,
                    if (payload.activityLocationCoordinatesSpecified) payload.activityLocationLongitude else local?.locationLongitude,
                ),
            )
            if (payload.deleted) {
                local?.photoAttachmentId?.let { attachmentId ->
                    if (dao.countActiveAttachmentReferences(attachmentId) == 0) dao.markAttachmentCleanupPending(attachmentId)
                }
            }
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyCatalogDecision(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val catalogId = payload.catalogId ?: return false
        val state = payload.decisionState ?: return false
        if (state !in setOf(TripCatalogStates.UNREVIEWED, TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED)) return false
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getCatalogDecision(payload.tripId, catalogId)
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertCatalogDecision(TripCatalogDecisionEntity(payload.tripId, catalogId, state, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        reconcileCatalogPreparation(dao, payload.tripId, catalogId)
        return true
    }

    private suspend fun applyService(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val serviceType = payload.serviceType ?: return false
        if (serviceType !in com.majyd.casa.data.model.TripServiceType.entries.map { it.name }) return false
        if (!payload.deleted) {
            if (trip.deleted) return false
            val links = runCatching {
                json.decodeFromString(ListSerializer(com.majyd.casa.data.model.TripServiceLink.serializer()), payload.linksJson)
            }.getOrNull() ?: return false
            if (!com.majyd.casa.data.model.TripServiceRules.hasValidStructure(
                    payload.title, payload.currencyCode, payload.serviceStartDate, payload.serviceEndDate,
                    payload.serviceStartMinutes, payload.serviceEndMinutes, payload.totalAmountMinor,
                    payload.paidAmountMinor, payload.paymentDueDate, links,
                )) return false
            if (runCatching { json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), payload.serviceDetailsJson) }.isFailure) return false
            val participants = runCatching { json.decodeFromString(ListSerializer(String.serializer()), trip.participantIdsJson).toSet() }.getOrDefault(emptySet())
            val serviceParticipants = runCatching { json.decodeFromString(ListSerializer(String.serializer()), payload.serviceParticipantIdsJson).toSet() }.getOrNull() ?: return false
            if (serviceParticipants.any { it !in participants }) return false
        }
        if (payload.serviceFinancialMetadataIncluded && (payload.legacyPaidReconciledMinor < 0L ||
                payload.legacyPaidReconciledMinor > (payload.paidAmountMinor ?: 0L))) return false
        val local = dao.getService(payload.id)
        if (local != null && local.tripId != payload.tripId) return false
        val nestedDocument = payload.serviceDocument
        if (nestedDocument != null) {
            if (nestedDocument.serviceId != payload.id || nestedDocument.tripId != payload.tripId ||
                nestedDocument.tripId.isBlank() ||
                !isValidAttachmentMetadata(nestedDocument.id, nestedDocument.mimeType, nestedDocument.byteSize, nestedDocument.sha256) ||
                !isSafeDisplayName(nestedDocument.displayName) || (payload.deleted && !nestedDocument.deleted)
            ) return false
            val existingDocument = dao.getServiceDocument(nestedDocument.id)
            if (existingDocument != null && (existingDocument.tripId != nestedDocument.tripId ||
                    existingDocument.serviceId != nestedDocument.serviceId || existingDocument.attachmentId != nestedDocument.id)
            ) return false
            val existingAttachment = dao.getAttachment(nestedDocument.id)
            if (existingAttachment != null && (existingAttachment.householdId != payload.householdId ||
                    existingAttachment.byteSize != nestedDocument.byteSize ||
                    existingAttachment.mimeType != nestedDocument.mimeType ||
                    !existingAttachment.sha256.equals(nestedDocument.sha256, ignoreCase = true))
            ) return false
        }
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertService(TripServiceEntity(
                id = payload.id, tripId = payload.tripId, serviceType = serviceType, title = payload.title, provider = payload.provider,
                confirmationCode = payload.confirmationCode, startDate = payload.serviceStartDate, endDate = payload.serviceEndDate,
                startMinutes = payload.serviceStartMinutes, endMinutes = payload.serviceEndMinutes, location = payload.location,
                contactPhone = payload.contactPhone, contactEmail = payload.contactEmail, notes = payload.notes,
                participantsJson = payload.serviceParticipantIdsJson, currencyCode = payload.currencyCode.uppercase(),
                totalAmountMinor = payload.totalAmountMinor, paidAmountMinor = payload.paidAmountMinor, paymentDueDate = payload.paymentDueDate,
                cancellationInfo = payload.cancellationInfo, linksJson = payload.linksJson,
                relatedActivityIdsJson = payload.relatedActivityIdsJson, relatedPreparationIdsJson = payload.relatedPreparationIdsJson,
                detailsJson = payload.serviceDetailsJson,
                cancelled = if (payload.serviceFinancialMetadataIncluded) payload.serviceCancelled else local?.cancelled ?: false,
                legacyPaidReconciledMinor = if (payload.serviceFinancialMetadataIncluded) payload.legacyPaidReconciledMinor.coerceAtLeast(0L) else local?.legacyPaidReconciledMinor ?: 0L,
                deleted = payload.deleted, createdAt = payload.createdAt, updatedAt = payload.updatedAt, version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
            ))
            if (payload.deleted) {
                dao.getActiveServiceDocuments(payload.id).forEach { document ->
                    dao.upsertServiceDocument(document.copy(deleted = true, cleanupPending = true))
                    if (dao.countActiveAttachmentReferences(document.attachmentId) == 0) dao.markAttachmentCleanupPending(document.attachmentId)
                }
            }
        }
        nestedDocument?.let { document ->
            if (document.serviceId != payload.id || document.tripId != payload.tripId) return false
            val documentPayload = TripSyncPayload(
                kind = "service_document", id = document.id, householdId = payload.householdId,
                tripId = document.tripId, deleted = document.deleted, createdAt = document.createdAt,
                updatedAt = document.updatedAt, version = document.version,
                updatedByDevice = document.updatedByDevice.ifBlank { operation.deviceId },
                documentServiceId = document.serviceId, documentDisplayName = document.displayName,
                documentMimeType = document.mimeType, documentByteSize = document.byteSize,
                documentSha256 = document.sha256,
            )
            if (!applyServiceDocument(dao, operation, documentPayload)) return false
        }
        return true
    }

    private suspend fun applyServiceDocument(
        dao: com.majyd.casa.data.local.dao.TripDao,
        operation: SyncOperation,
        payload: TripSyncPayload,
    ): Boolean {
        val serviceId = payload.documentServiceId ?: return false
        if (payload.tripId.isBlank() || !isValidAttachmentMetadata(
                payload.id, payload.documentMimeType, payload.documentByteSize, payload.documentSha256,
            ) || !isSafeDisplayName(payload.documentDisplayName)
        ) return false
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val service = dao.getService(serviceId) ?: return false
        if (service.tripId != trip.id || (service.deleted && !payload.deleted) || (trip.deleted && !payload.deleted)) return false
        val local = dao.getServiceDocument(payload.id)
        if (local != null && (local.tripId != payload.tripId || local.serviceId != serviceId || local.attachmentId != payload.id)) return false
        if (local == null || conflictResolver.incomingWins(
                local.version, local.updatedAt, local.updatedByDevice,
                payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId },
            )
        ) {
            val attachment = dao.getAttachment(payload.id)
            if (attachment != null && (attachment.householdId != payload.householdId ||
                    attachment.byteSize != payload.documentByteSize ||
                    !attachment.sha256.equals(payload.documentSha256, ignoreCase = true) ||
                    attachment.mimeType != payload.documentMimeType)
            ) return false
            dao.upsertAttachment(
                TripAttachmentEntity(
                    id = payload.id,
                    householdId = payload.householdId,
                    displayName = payload.documentDisplayName,
                    mimeType = payload.documentMimeType,
                    byteSize = payload.documentByteSize,
                    sha256 = payload.documentSha256.lowercase(),
                    localReference = payload.id,
                    createdAt = payload.createdAt,
                    deleted = payload.deleted,
                    cleanupPending = payload.deleted,
                ),
            )
            dao.upsertServiceDocument(
                TripServiceDocumentEntity(
                    id = payload.id,
                    tripId = payload.tripId,
                    serviceId = serviceId,
                    displayName = payload.documentDisplayName,
                    mimeType = payload.documentMimeType,
                    byteSize = payload.documentByteSize,
                    sha256 = payload.documentSha256.lowercase(),
                    localPath = payload.id,
                    createdAt = payload.createdAt,
                    deleted = payload.deleted,
                    attachmentId = payload.id,
                    cleanupPending = payload.deleted,
                    version = payload.version,
                    updatedAt = payload.updatedAt,
                    updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
                ),
            )
        }
        return true
    }

    private fun isValidAttachmentMetadata(id: String, mimeType: String, size: Long, sha256: String): Boolean =
        UUID_PATTERN.matches(id) &&
            size in 1..com.majyd.casa.data.files.TripAttachmentStore.MAX_BYTES &&
            sha256.matches(SHA256_PATTERN) &&
            mimeType in SUPPORTED_ATTACHMENT_TYPES

    private fun isSafeDisplayName(value: String): Boolean = value.isNotBlank() && value.length <= MAX_ATTACHMENT_NAME_LENGTH &&
        value != "." && value != ".." && value.none { it == '/' || it == '\\' || it.isISOControl() }

    /** Catalog decisions define whether a linked task is active; the catalog operation remains the sync source of truth. */
    private suspend fun reconcileCatalogPreparation(
        dao: com.majyd.casa.data.local.dao.TripDao,
        tripId: String,
        catalogId: String,
    ) {
        val entry = TripCatalog.entryById[catalogId] ?: return
        val decision = dao.getCatalogDecision(tripId, catalogId)
        val required = decision != null && !decision.deleted && decision.state == TripCatalogStates.REQUIRED
        val active = dao.getActivePreparationByCatalogId(tripId, catalogId)
        val stored = active ?: dao.getPreparationByCatalogId(tripId, catalogId)
        if (!required) {
            if (active != null) dao.upsertPreparation(active.copy(deleted = true, activeCatalogKey = null))
            return
        }

        if (stored == null) {
            val source = requireNotNull(decision)
            dao.upsertPreparation(
                TripPreparationEntity(
                    id = "prep:$tripId:$catalogId",
                    tripId = tripId,
                    name = entry.name,
                    category = entry.category,
                    description = "",
                    dueDate = null,
                    completed = catalogId == TripCatalog.PACKING_PREPARATION_ID && isPackingComplete(dao, tripId),
                    catalogId = catalogId,
                    activeCatalogKey = catalogId,
                    deleted = false,
                    createdAt = source.createdAt,
                    updatedAt = source.updatedAt,
                    version = 0,
                    updatedByDevice = source.updatedByDevice,
                ),
            )
        } else if (stored.deleted || stored.activeCatalogKey != catalogId) {
            dao.upsertPreparation(stored.copy(deleted = false, activeCatalogKey = catalogId))
        }
        if (catalogId == TripCatalog.PACKING_PREPARATION_ID) reconcilePackingCompletion(dao, tripId)
    }

    /** Completion is a deterministic projection of the merged active luggage rows, not a second user conflict. */
    private suspend fun reconcilePackingCompletion(dao: com.majyd.casa.data.local.dao.TripDao, tripId: String) {
        val decision = dao.getCatalogDecision(tripId, TripCatalog.PACKING_PREPARATION_ID)
        if (decision == null || decision.deleted || decision.state != TripCatalogStates.REQUIRED) return
        val task = dao.getActivePreparationByCatalogId(tripId, TripCatalog.PACKING_PREPARATION_ID) ?: return
        val completed = isPackingComplete(dao, tripId)
        if (task.completed != completed) dao.upsertPreparation(task.copy(completed = completed))
    }

    private suspend fun isPackingComplete(dao: com.majyd.casa.data.local.dao.TripDao, tripId: String): Boolean {
        val active = dao.getAllLuggage(tripId).filterNot { it.deleted }
        return active.isNotEmpty() && active.all { it.prepared }
    }

    private suspend fun record(operation: SyncOperation) {
        operationRepository.record(operation.copy(applied = true))
    }

    private companion object {
        val UUID_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
        val SUPPORTED_ATTACHMENT_TYPES = setOf("application/pdf", "image/jpeg", "image/png", "image/webp", "image/gif")
        val IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp", "image/gif")
        const val MAX_ATTACHMENT_NAME_LENGTH = 180
    }
}
