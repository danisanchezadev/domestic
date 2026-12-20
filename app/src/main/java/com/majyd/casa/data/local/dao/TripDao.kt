package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.local.entities.TripServiceDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE householdId = :householdId AND deleted = 0 ORDER BY CASE WHEN startDate IS NULL THEN 1 ELSE 0 END, startDate ASC, name COLLATE NOCASE ASC")
    fun observeTrips(householdId: String): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id LIMIT 1")
    suspend fun getTrip(id: String): TripEntity?

    @Query("SELECT * FROM trips WHERE householdId = :householdId AND id = :id LIMIT 1")
    suspend fun getTripForHousehold(id: String, householdId: String): TripEntity?
    @Query("SELECT * FROM trips WHERE householdId = :householdId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActiveTripForHousehold(id: String, householdId: String): TripEntity?

    @Upsert suspend fun upsertTrip(trip: TripEntity)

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

    @Query("SELECT * FROM trip_services WHERE tripId = :tripId AND deleted = 0 ORDER BY startDate, title COLLATE NOCASE")
    fun observeServices(tripId: String): Flow<List<TripServiceEntity>>
    @Query("SELECT * FROM trip_services WHERE id = :id LIMIT 1")
    suspend fun getService(id: String): TripServiceEntity?
    @Upsert suspend fun upsertService(item: TripServiceEntity)
    @Query("SELECT id FROM trip_activities WHERE tripId = :tripId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActiveActivityId(tripId: String, id: String): String?
    @Query("SELECT id FROM trip_preparation WHERE tripId = :tripId AND id = :id AND deleted = 0 LIMIT 1")
    suspend fun getActivePreparationId(tripId: String, id: String): String?

    @Query("SELECT * FROM trip_service_documents WHERE serviceId = :serviceId AND deleted = 0 ORDER BY createdAt")
    fun observeServiceDocuments(serviceId: String): Flow<List<TripServiceDocumentEntity>>
    @Query("SELECT * FROM trip_service_documents WHERE id = :id LIMIT 1")
    suspend fun getServiceDocument(id: String): TripServiceDocumentEntity?
    @Query("SELECT COUNT(*) FROM trip_service_documents WHERE serviceId = :serviceId AND deleted = 0")
    suspend fun countServiceDocuments(serviceId: String): Int
    @Upsert suspend fun upsertServiceDocument(item: TripServiceDocumentEntity)
}
