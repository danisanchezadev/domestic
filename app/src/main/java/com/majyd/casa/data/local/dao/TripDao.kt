package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE deleted = 0 ORDER BY CASE WHEN startDate IS NULL THEN 1 ELSE 0 END, startDate ASC, name COLLATE NOCASE ASC")
    fun observeTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id LIMIT 1")
    suspend fun getTrip(id: String): TripEntity?

    @Upsert suspend fun upsertTrip(trip: TripEntity)

    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND deleted = 0 ORDER BY completed ASC, name COLLATE NOCASE ASC")
    fun observePreparation(tripId: String): Flow<List<TripPreparationEntity>>

    @Upsert suspend fun upsertPreparation(item: TripPreparationEntity)
    @Query("SELECT * FROM trip_preparation WHERE tripId = :tripId AND name = :name COLLATE NOCASE AND deleted = 0 LIMIT 1")
    suspend fun getActivePreparationByName(tripId: String, name: String): TripPreparationEntity?
    @Query("SELECT * FROM trip_preparation WHERE id = :id LIMIT 1")
    suspend fun getPreparation(id: String): TripPreparationEntity?
    @Query("UPDATE trip_preparation SET completed = :completed, updatedAt = :updatedAt, version = version + 1 WHERE id = :id")
    suspend fun setPreparationCompleted(id: String, completed: Boolean, updatedAt: Long)

    @Query("SELECT * FROM trip_luggage WHERE tripId = :tripId AND deleted = 0 ORDER BY prepared ASC, name COLLATE NOCASE ASC")
    fun observeLuggage(tripId: String): Flow<List<TripLuggageEntity>>

    @Upsert suspend fun upsertLuggage(item: TripLuggageEntity)
    @Query("SELECT * FROM trip_luggage WHERE id = :id LIMIT 1")
    suspend fun getLuggage(id: String): TripLuggageEntity?
    @Query("UPDATE trip_luggage SET prepared = :prepared, updatedAt = :updatedAt, version = version + 1 WHERE id = :id")
    suspend fun setLuggagePrepared(id: String, prepared: Boolean, updatedAt: Long)

    @Query("SELECT * FROM trip_activities WHERE tripId = :tripId AND deleted = 0 ORDER BY dayIndex ASC, startMinutes ASC, title COLLATE NOCASE ASC")
    fun observeActivities(tripId: String): Flow<List<TripActivityEntity>>

    @Upsert suspend fun upsertActivity(item: TripActivityEntity)
}
