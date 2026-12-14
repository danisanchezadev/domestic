package com.majyd.casa.data.repository

import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    fun observeTrips(): Flow<List<TripItem>>
    fun observePreparation(tripId: String): Flow<List<TripPreparationItem>>
    fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>>
    fun observeActivities(tripId: String): Flow<List<TripActivityItem>>
    suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem?
    suspend fun deleteTrip(id: String)
    suspend fun savePreparation(id: String?, tripId: String, name: String, category: String, completed: Boolean = false, catalogId: String? = null): Boolean
    suspend fun setPreparationCompleted(id: String, completed: Boolean)
    suspend fun saveLuggage(id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean = false, sourceKey: String? = null): Boolean
    suspend fun setLuggagePrepared(id: String, prepared: Boolean)
    suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String)
}
