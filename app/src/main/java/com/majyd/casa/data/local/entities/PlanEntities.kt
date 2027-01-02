package com.majyd.casa.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.Embedded

@Entity(tableName = "plans", indices = [Index("householdId"), Index("dateEpochDay"), Index("deleted")])
data class PlanEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val dateEpochDay: Long,
    val participantIdsJson: String,
    val departureMinutes: Int?,
    val coverAttachmentId: String?,
    val showInAgenda: Boolean,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    @ColumnInfo(defaultValue = "1.0") val coverCropScale: Float = 1f,
    @ColumnInfo(defaultValue = "0.0") val coverCropOffsetX: Float = 0f,
    @ColumnInfo(defaultValue = "0.0") val coverCropOffsetY: Float = 0f,
)

@Entity(tableName = "plan_activities", indices = [Index("planId"), Index("deleted")])
data class PlanActivityEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val name: String,
    val type: String,
    val startMinutes: Int?,
    val endMinutes: Int?,
    val location: String,
    val latitude: Double?,
    val longitude: Double?,
    val notes: String,
    val completed: Boolean,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

@Entity(tableName = "plan_preparation", indices = [Index("planId"), Index("deleted")])
data class PlanPreparationEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val name: String,
    val completed: Boolean,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

data class PlanAgendaRow(
    @Embedded val plan: PlanEntity,
    val firstActivityStartMinutes: Int?,
)
