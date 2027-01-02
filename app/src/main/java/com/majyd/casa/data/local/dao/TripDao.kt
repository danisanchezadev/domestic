package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Upsert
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
import kotlinx.coroutines.flow.Flow

data class TripServiceWithDocumentCount(
    @Embedded val service: TripServiceEntity,
    val activeDocumentCount: Int,
)

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE householdId = :householdId AND deleted = 0 ORDER BY CASE WHEN startDate IS NULL THEN 1 ELSE 0 END, startDate ASC, name COLLATE NOCASE ASC")
    fun observeTrips(householdId: String): Flow<List<TripEntity>>
    @Query("SELECT * FROM trips WHERE householdId = :householdId AND deleted = 0 AND coverAttachmentId IS NOT NULL") suspend fun getTripsWithCovers(householdId: String): List<TripEntity>

    @Query("SELECT * FROM trips WHERE id = :id LIMIT 1")
    suspend fun getTrip(id: String): TripEntity?

    @Query("SELECT * FROM trips WHERE householdId = :householdId AND id = :id LIMIT 1")
    suspend fun getTripForHousehold(id: String, householdId: String): TripEntity?
    @Query("SELECT * FROM trips WHERE householdId = :householdId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActiveTripForHousehold(id: String, householdId: String): TripEntity?

    @Query("SELECT * FROM trip_information WHERE tripId = :tripId AND deleted = 0 ORDER BY position ASC, updatedAt ASC, id ASC")
    fun observeInformation(tripId: String): Flow<List<TripInformationEntity>>
    @Query("SELECT * FROM trip_information WHERE tripId = :tripId AND deleted = 0 ORDER BY position ASC, updatedAt ASC, id ASC")
    suspend fun getActiveInformation(tripId: String): List<TripInformationEntity>
    @Query("SELECT * FROM trip_information WHERE id = :id LIMIT 1")
    suspend fun getInformation(id: String): TripInformationEntity?
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM trip_information WHERE tripId = :tripId AND deleted = 0")
    suspend fun nextInformationPosition(tripId: String): Int
    @Upsert suspend fun upsertInformation(item: TripInformationEntity)

    @Upsert suspend fun upsertTrip(trip: TripEntity)

    @Query("SELECT * FROM trip_additional_expenses WHERE tripId = :tripId AND deleted = 0 ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAdditionalExpenses(tripId: String): Flow<List<TripAdditionalExpenseEntity>>
    @Query("SELECT * FROM trip_additional_expenses WHERE tripId = :tripId")
    suspend fun getAllAdditionalExpensesForTrip(tripId: String): List<TripAdditionalExpenseEntity>
    @Query("SELECT * FROM trip_additional_expenses WHERE id = :id LIMIT 1")
    suspend fun getAdditionalExpense(id: String): TripAdditionalExpenseEntity?
    @Upsert suspend fun upsertAdditionalExpense(item: TripAdditionalExpenseEntity)

    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND deleted = 0 ORDER BY completed ASC, name COLLATE NOCASE ASC")
    fun observePreparation(tripId: String): Flow<List<TripPreparationEntity>>

    @Upsert suspend fun upsertPreparation(item: TripPreparationEntity)
    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND name = :name COLLATE NOCASE AND deleted = 0 LIMIT 1")
    suspend fun getActivePreparationByName(tripId: String, name: String): TripPreparationEntity?
    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND catalogId = :catalogId AND deleted = 0 LIMIT 1")
    suspend fun getActivePreparationByCatalogId(tripId: String, catalogId: String): TripPreparationEntity?
    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND catalogId = :catalogId ORDER BY version DESC, updatedAt DESC LIMIT 1")
    suspend fun getPreparationByCatalogId(tripId: String, catalogId: String): TripPreparationEntity?
    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId")
    suspend fun getAllPreparation(tripId: String): List<TripPreparationEntity>
    @Query("SELECT * FROM trip_preparation WHERE id = :id LIMIT 1")
    suspend fun getPreparation(id: String): TripPreparationEntity?

    @Query("SELECT * FROM trip_luggage WHERE tripId = :tripId AND deleted = 0 ORDER BY prepared ASC, name COLLATE NOCASE ASC")
    fun observeLuggage(tripId: String): Flow<List<TripLuggageEntity>>

    @Upsert suspend fun upsertLuggage(item: TripLuggageEntity)
    @Query("SELECT * FROM trip_luggage WHERE id = :id LIMIT 1")
    suspend fun getLuggage(id: String): TripLuggageEntity?
    @Query("SELECT * FROM trip_luggage WHERE tripId = :tripId AND sourceKey = :sourceKey AND deleted = 0 LIMIT 1")
    suspend fun getActiveLuggageBySourceKey(tripId: String, sourceKey: String): TripLuggageEntity?
    @Query("SELECT * FROM trip_luggage WHERE tripId = :tripId AND sourceKey = :sourceKey ORDER BY version DESC, updatedAt DESC LIMIT 1")
    suspend fun getLuggageBySourceKey(tripId: String, sourceKey: String): TripLuggageEntity?
    @Query("SELECT * FROM trip_luggage WHERE tripId = :tripId")
    suspend fun getAllLuggage(tripId: String): List<TripLuggageEntity>

    @Query("SELECT * FROM trip_activities WHERE tripId = :tripId AND deleted = 0 ORDER BY dayIndex ASC, startMinutes ASC, title COLLATE NOCASE ASC")
    fun observeActivities(tripId: String): Flow<List<TripActivityEntity>>

    @Upsert suspend fun upsertActivity(item: TripActivityEntity)
    @Query("SELECT * FROM trip_activities WHERE id = :id LIMIT 1")
    suspend fun getActivity(id: String): TripActivityEntity?
    @Query("SELECT * FROM trip_activities WHERE tripId = :tripId")
    suspend fun getAllActivities(tripId: String): List<TripActivityEntity>

    @Query("SELECT * FROM trip_catalog_decisions WHERE tripId = :tripId AND deleted = 0")
    fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionEntity>>
    @Query("SELECT * FROM trip_catalog_decisions WHERE tripId = :tripId AND catalogId = :catalogId LIMIT 1")
    suspend fun getCatalogDecision(tripId: String, catalogId: String): TripCatalogDecisionEntity?
    @Upsert suspend fun upsertCatalogDecision(item: TripCatalogDecisionEntity)

    @Query("SELECT s.id, s.tripId, s.serviceType, s.title, s.provider, s.confirmationCode, s.startDate, s.endDate, s.startMinutes, s.endMinutes, s.location, s.contactPhone, s.contactEmail, s.notes, s.participantsJson, s.currencyCode, s.totalAmountMinor, s.paidAmountMinor, s.paymentDueDate, s.cancellationInfo, s.linksJson, s.relatedActivityIdsJson, s.relatedPreparationIdsJson, s.deleted, s.createdAt, s.updatedAt, s.version, s.updatedByDevice, s.detailsJson, s.cancelled, s.legacyPaidReconciledMinor, COUNT(d.id) AS activeDocumentCount FROM trip_services s LEFT JOIN trip_service_documents d ON d.serviceId = s.id AND d.deleted = 0 WHERE s.tripId = :tripId AND s.deleted = 0 GROUP BY s.id ORDER BY s.startDate, s.title COLLATE NOCASE")
    fun observeServices(tripId: String): Flow<List<TripServiceWithDocumentCount>>
    @Query("SELECT * FROM trip_services WHERE id = :id LIMIT 1")
    suspend fun getService(id: String): TripServiceEntity?
    @Query("SELECT * FROM trip_services WHERE tripId = :tripId")
    suspend fun getAllServicesForTrip(tripId: String): List<TripServiceEntity>
    @Upsert suspend fun upsertService(item: TripServiceEntity)
    @Query("SELECT id FROM trip_activities WHERE tripId = :tripId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActiveActivityId(tripId: String, id: String): String?
    @Query("SELECT id FROM trip_preparation WHERE tripId = :tripId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActivePreparationId(tripId: String, id: String): String?

    @Query("SELECT * FROM trip_service_documents WHERE serviceId = :serviceId AND deleted = 0 ORDER BY createdAt")
    fun observeServiceDocuments(serviceId: String): Flow<List<TripServiceDocumentEntity>>
    @Query("SELECT * FROM trip_service_documents WHERE id = :id LIMIT 1")
    suspend fun getServiceDocument(id: String): TripServiceDocumentEntity?
    @Query("SELECT * FROM trip_service_documents WHERE serviceId = :serviceId AND deleted = 0 ORDER BY createdAt")
    suspend fun getActiveServiceDocuments(serviceId: String): List<TripServiceDocumentEntity>
    @Query("SELECT * FROM trip_service_documents WHERE serviceId = :serviceId ORDER BY createdAt") suspend fun getAllServiceDocuments(serviceId: String): List<TripServiceDocumentEntity>
    @Query("SELECT * FROM trip_service_documents WHERE tripId = :tripId AND deleted = 0")
    suspend fun getActiveServiceDocumentsForTrip(tripId: String): List<TripServiceDocumentEntity>
    @Query("SELECT d.* FROM trip_service_documents d JOIN trip_services s ON s.id = d.serviceId JOIN trips t ON t.id = d.tripId WHERE t.householdId = :householdId AND t.deleted = 0 AND s.deleted = 0 AND d.deleted = 0") suspend fun getActiveServiceDocumentsForHousehold(householdId: String): List<TripServiceDocumentEntity>
    @Query("SELECT COUNT(*) FROM trip_service_documents WHERE serviceId = :serviceId AND deleted = 0")
    suspend fun countServiceDocuments(serviceId: String): Int
    @Upsert suspend fun upsertServiceDocument(item: TripServiceDocumentEntity)
    @Query("SELECT * FROM trip_attachments WHERE id = :id LIMIT 1") suspend fun getAttachment(id: String): TripAttachmentEntity?
    @Query("SELECT DISTINCT a.* FROM trip_attachments a WHERE a.householdId = :householdId AND a.deleted = 0 AND a.cleanupPending = 0 AND (EXISTS (SELECT 1 FROM trips t WHERE t.householdId = :householdId AND t.deleted = 0 AND t.coverAttachmentId = a.id) OR EXISTS (SELECT 1 FROM plans p WHERE p.householdId = :householdId AND p.deleted = 0 AND p.coverAttachmentId = a.id) OR EXISTS (SELECT 1 FROM trip_service_documents d JOIN trips t ON t.id = d.tripId JOIN trip_services s ON s.id = d.serviceId WHERE t.householdId = :householdId AND t.deleted = 0 AND s.deleted = 0 AND d.deleted = 0 AND d.attachmentId = a.id)) ORDER BY a.createdAt, a.id LIMIT :limit OFFSET :offset") suspend fun getActiveAttachmentWindow(householdId: String, limit: Int, offset: Int): List<TripAttachmentEntity>
    @Query("SELECT COUNT(DISTINCT a.id) FROM trip_attachments a WHERE a.householdId = :householdId AND a.deleted = 0 AND a.cleanupPending = 0 AND (EXISTS (SELECT 1 FROM trips t WHERE t.householdId = :householdId AND t.deleted = 0 AND t.coverAttachmentId = a.id) OR EXISTS (SELECT 1 FROM plans p WHERE p.householdId = :householdId AND p.deleted = 0 AND p.coverAttachmentId = a.id) OR EXISTS (SELECT 1 FROM trip_service_documents d JOIN trips t ON t.id = d.tripId JOIN trip_services s ON s.id = d.serviceId WHERE t.householdId = :householdId AND t.deleted = 0 AND s.deleted = 0 AND d.deleted = 0 AND d.attachmentId = a.id))") suspend fun countActiveAttachments(householdId: String): Int
    @Upsert suspend fun upsertAttachment(item: TripAttachmentEntity)
    @Query("SELECT * FROM trip_attachments WHERE cleanupPending = 1 ORDER BY createdAt LIMIT :limit") suspend fun getPendingAttachmentCleanup(limit: Int): List<TripAttachmentEntity>
    @Query("SELECT (SELECT COUNT(*) FROM trip_service_documents WHERE attachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM trips WHERE coverAttachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM plans WHERE coverAttachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM trip_activities WHERE photoAttachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM plan_activity_captures c JOIN plan_activities a ON a.id = c.activityId JOIN plans p ON p.id = a.planId WHERE c.attachmentId = :id AND c.deleted = 0 AND a.deleted = 0 AND p.deleted = 0) + (SELECT COUNT(*) FROM plan_activity_captures c JOIN plan_activities a ON a.id = c.activityId JOIN plans p ON p.id = a.planId WHERE c.thumbnailAttachmentId = :id AND c.deleted = 0 AND a.deleted = 0 AND p.deleted = 0) + (SELECT COUNT(*) FROM trip_activity_captures c JOIN trip_activities a ON a.id = c.activityId JOIN trips t ON t.id = a.tripId WHERE c.attachmentId = :id AND c.deleted = 0 AND a.deleted = 0 AND t.deleted = 0) + (SELECT COUNT(*) FROM trip_activity_captures c JOIN trip_activities a ON a.id = c.activityId JOIN trips t ON t.id = a.tripId WHERE c.thumbnailAttachmentId = :id AND c.deleted = 0 AND a.deleted = 0 AND t.deleted = 0)") suspend fun countActiveAttachmentReferences(id: String): Int
    @Query("SELECT (SELECT COUNT(*) FROM trip_service_documents WHERE attachmentId = :id) + (SELECT COUNT(*) FROM trips WHERE coverAttachmentId = :id) + (SELECT COUNT(*) FROM plans WHERE coverAttachmentId = :id) + (SELECT COUNT(*) FROM trip_activities WHERE photoAttachmentId = :id) + (SELECT COUNT(*) FROM plan_activity_captures WHERE attachmentId = :id) + (SELECT COUNT(*) FROM plan_activity_captures WHERE thumbnailAttachmentId = :id) + (SELECT COUNT(*) FROM trip_activity_captures WHERE attachmentId = :id) + (SELECT COUNT(*) FROM trip_activity_captures WHERE thumbnailAttachmentId = :id)") suspend fun countAnyAttachmentReferences(id: String): Int
    @Query("SELECT (SELECT COUNT(*) FROM trip_service_documents d JOIN trip_services s ON s.id = d.serviceId JOIN trips t ON t.id = d.tripId WHERE d.attachmentId = :id AND d.deleted = 0 AND s.deleted = 0 AND t.deleted = 0) + (SELECT COUNT(*) FROM trips WHERE coverAttachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM plans WHERE coverAttachmentId = :id AND deleted = 0) + (SELECT COUNT(*) FROM trip_activities a JOIN trips t ON t.id = a.tripId WHERE a.photoAttachmentId = :id AND a.deleted = 0 AND t.deleted = 0)") suspend fun countLiveAttachmentReferences(id: String): Int
    @Query("SELECT * FROM trip_attachments WHERE deleted = 0 AND cleanupPending = 0 AND createdAt < :olderThan AND NOT EXISTS (SELECT 1 FROM trip_service_documents WHERE attachmentId = trip_attachments.id) AND NOT EXISTS (SELECT 1 FROM trips WHERE coverAttachmentId = trip_attachments.id) AND NOT EXISTS (SELECT 1 FROM plans WHERE coverAttachmentId = trip_attachments.id) AND NOT EXISTS (SELECT 1 FROM trip_activities WHERE photoAttachmentId = trip_attachments.id) AND NOT EXISTS (SELECT 1 FROM plan_activity_captures c JOIN plan_activities a ON a.id = c.activityId JOIN plans p ON p.id = a.planId WHERE (c.attachmentId = trip_attachments.id OR c.thumbnailAttachmentId = trip_attachments.id) AND c.deleted = 0 AND a.deleted = 0 AND p.deleted = 0) AND NOT EXISTS (SELECT 1 FROM trip_activity_captures c JOIN trip_activities a ON a.id = c.activityId JOIN trips t ON t.id = a.tripId WHERE (c.attachmentId = trip_attachments.id OR c.thumbnailAttachmentId = trip_attachments.id) AND c.deleted = 0 AND a.deleted = 0 AND t.deleted = 0) ORDER BY createdAt LIMIT :limit") suspend fun getOldOrphanAttachments(olderThan: Long, limit: Int): List<TripAttachmentEntity>
    @Query("UPDATE trip_attachments SET deleted = 1, cleanupPending = 1 WHERE id = :id") suspend fun markAttachmentCleanupPending(id: String)
    @Query("UPDATE trip_attachments SET cleanupPending = 0 WHERE id = :id") suspend fun clearAttachmentCleanupPending(id: String)
    @Query("UPDATE trip_service_documents SET cleanupPending = 0 WHERE attachmentId = :id") suspend fun clearDocumentCleanupPending(id: String)
}
