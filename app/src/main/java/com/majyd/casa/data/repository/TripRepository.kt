package com.majyd.casa.data.repository

import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceSaveResult
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    fun observeTrips(): Flow<List<TripItem>>
    fun observePreparation(tripId: String): Flow<List<TripPreparationItem>>
    fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>>
    fun observeActivities(tripId: String): Flow<List<TripActivityItem>>
    fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionItem>>
    fun observeServices(tripId: String): Flow<List<TripServiceItem>>
    suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem?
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
    suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String, dateEpochDay: Long? = null, endMinutes: Int? = null, durationMinutes: Int? = null, notes: String = "")
    suspend fun deleteActivity(id: String)
    suspend fun saveService(existing: TripServiceItem?, draft: TripServiceItem): TripServiceSaveResult
    suspend fun deleteService(id: String): Boolean
    suspend fun setCatalogDecision(tripId: String, catalogId: String, state: String): Boolean
    suspend fun setCatalogDecisions(tripId: String, catalogIds: List<String>, state: String): Boolean {
        for (catalogId in catalogIds.distinct()) if (!setCatalogDecision(tripId, catalogId, state)) return false
        return true
    }
    suspend fun reconcileMigrationRepairs()
}
