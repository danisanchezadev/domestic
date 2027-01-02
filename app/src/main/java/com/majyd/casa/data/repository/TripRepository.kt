package com.majyd.casa.data.repository

import android.net.Uri
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceSaveResult
import com.majyd.casa.data.model.TripServiceDocumentItem
import com.majyd.casa.data.model.TripActivitySaveResult
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.TripAdditionalExpenseItem
import com.majyd.casa.data.model.TripAdditionalExpenseSaveResult
import com.majyd.casa.data.model.TripInformationItem
import com.majyd.casa.data.model.TripInformationSaveResult
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    sealed interface ServiceDocumentOpenResult {
        data class Ready(val uri: Uri) : ServiceDocumentOpenResult
        data class Failed(val reason: Reason) : ServiceDocumentOpenResult
        enum class Reason { NOT_FOUND, NOT_AUTHORIZED, MISSING, DAMAGED, INVALID_REFERENCE, READ_ERROR }
    }
    fun observeTrips(): Flow<List<TripItem>>
    fun observePreparation(tripId: String): Flow<List<TripPreparationItem>>
    fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>>
    fun observeActivities(tripId: String): Flow<List<TripActivityItem>>
    fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionItem>>
    fun observeServices(tripId: String): Flow<List<TripServiceItem>>
    fun observeInformation(tripId: String): Flow<List<TripInformationItem>> = kotlinx.coroutines.flow.flowOf(emptyList())
    suspend fun saveInformation(existing: TripInformationItem?, tripId: String, name: String, information: String): TripInformationSaveResult = TripInformationSaveResult.INVALID
    suspend fun deleteInformation(item: TripInformationItem): TripInformationSaveResult = TripInformationSaveResult.INVALID
    suspend fun reorderInformation(tripId: String, orderedItems: List<TripInformationItem>): Boolean = false
    fun observeAdditionalExpenses(tripId: String): Flow<List<TripAdditionalExpenseItem>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeServiceDocuments(serviceId: String): Flow<List<TripServiceDocumentItem>>
    suspend fun addServiceDocument(serviceId: String, uri: Uri, displayName: String, mimeType: String): TripServiceDocumentItem?
    suspend fun openServiceDocument(documentId: String): ServiceDocumentOpenResult = ServiceDocumentOpenResult.Failed(ServiceDocumentOpenResult.Reason.NOT_FOUND)
    suspend fun importTripCover(bytes: ByteArray): String = error("El repositorio no admite carátulas de viaje.")
    suspend fun discardTripCover(id: String) = Unit
    suspend fun persistTripCoverDraft(bytes: ByteArray): String = error("El repositorio no admite borradores de carátula.")
    fun localTripCoverDraftUri(id: String): Uri? = null
    fun retainTripCoverDraft(id: String) = Unit
    suspend fun discardTripCoverDraft(id: String) = Unit
    suspend fun importTripCoverDraft(id: String): String = error("El repositorio no admite borradores de carátula.")
    fun localAttachmentUri(id: String): Uri? = null
    suspend fun verifyLocalAttachment(id: String, byteSize: Long, sha256: String): Boolean = false
    suspend fun verifyLocalAttachment(id: String): Boolean = false
    suspend fun deleteServiceDocument(id: String): Boolean
    suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem?
    suspend fun getTripForEdit(id: String): TripItem? = null
    suspend fun saveTripWithCover(id: String?, expectedVersion: Long?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String, coverAttachmentId: String?, cropScale: Float, cropOffsetX: Float, cropOffsetY: Float): TripItem? = saveTrip(id, name, destination, startDate, endDate, participantIds, notes)
    suspend fun deleteTrip(id: String)
    suspend fun savePreparation(
        id: String?,
        expectedVersion: Long? = null,
        expectedCatalogDecisionVersion: Long? = null,
        tripId: String,
        name: String,
        category: String,
        completed: Boolean = false,
        catalogId: String? = null,
        dueDate: Long? = null,
        assignedPersonId: String? = null,
        notes: String = "",
    ): TripPreparationSaveResult
    suspend fun setPreparationCompleted(id: String, completed: Boolean)
    suspend fun deletePreparation(id: String)
    suspend fun saveLuggage(
        id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean = false, sourceKey: String? = null,
        category: String = "Otros", expectedVersion: Long? = null,
    ): TripLuggageSaveResult
    suspend fun setLuggagePrepared(id: String, prepared: Boolean)
    suspend fun deleteLuggage(id: String)
    suspend fun importActivityPhoto(bytes: ByteArray): String = error("El repositorio no admite fotografías de actividades.")
    suspend fun importActivityPhotoDraft(id: String): String = error("El repositorio no admite borradores de fotografías de actividades.")
    suspend fun discardActivityPhoto(id: String) = Unit
    suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String, dateEpochDay: Long? = null, endMinutes: Int? = null, durationMinutes: Int? = null, notes: String = "", expectedVersion: Long? = null, endsNextDay: Boolean? = null, durationIsManual: Boolean? = null, photoAttachmentId: String? = null, photoAttachmentSpecified: Boolean = false, locationLatitude: Double? = null, locationLongitude: Double? = null, linkedServiceId: String? = null, captureChanges: ActivityCaptureChanges? = null): TripActivitySaveResult
    suspend fun deleteActivity(id: String, expectedVersion: Long? = null): Boolean
    suspend fun setActivityCompleted(id: String, completed: Boolean): Boolean
    suspend fun saveService(existing: TripServiceItem?, draft: TripServiceItem): TripServiceSaveResult
    suspend fun deleteService(id: String): Boolean
    suspend fun saveAdditionalExpense(
        id: String, tripId: String, concept: String, amountMinor: Long, currencyCode: String,
        dateEpochDay: Long, notes: String = "", expectedVersion: Long,
    ): TripAdditionalExpenseSaveResult = TripAdditionalExpenseSaveResult.INVALID
    suspend fun deleteAdditionalExpense(id: String): Boolean = false
    suspend fun setCatalogDecision(tripId: String, catalogId: String, state: String): Boolean
    suspend fun setCatalogDecisions(tripId: String, catalogIds: List<String>, state: String): Boolean {
        for (catalogId in catalogIds.distinct()) if (!setCatalogDecision(tripId, catalogId, state)) return false
        return true
    }
    suspend fun reconcileMigrationRepairs()
}
