package com.majyd.casa.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "trips", indices = [Index("householdId"), Index("deleted")])
data class TripEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val destination: String,
    val startDate: Long?,
    val endDate: Long?,
    val participantIdsJson: String,
    val coverImageBase64: String?,
    val notes: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

@Entity(tableName = "trip_preparation", indices = [Index("tripId"), Index("deleted"), Index(value = ["tripId", "activeCatalogKey"], unique = true)])
data class TripPreparationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val category: String,
    val description: String,
    val dueDate: Long?,
    val completed: Boolean,
    val catalogId: String?,
    val activeCatalogKey: String?,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val assignedPersonId: String? = null,
)

@Entity(tableName = "trip_luggage", indices = [Index("tripId"), Index("deleted"), Index(value = ["tripId", "activeSourceKey"], unique = true)])
data class TripLuggageEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val quantity: Int,
    val prepared: Boolean,
    val sourceKey: String?,
    val activeSourceKey: String?,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

@Entity(tableName = "trip_activities", indices = [Index("tripId"), Index("dayIndex"), Index("deleted")])
data class TripActivityEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val dayIndex: Int,
    val startMinutes: Int?,
    val title: String,
    val type: String,
    val location: String,
    val notes: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val dateEpochDay: Long? = null,
    val endMinutes: Int? = null,
    val durationMinutes: Int? = null,
)
