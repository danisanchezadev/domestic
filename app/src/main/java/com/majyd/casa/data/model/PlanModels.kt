package com.majyd.casa.data.model

data class PlanItem(
    val id: String,
    val householdId: String,
    val name: String,
    val dateEpochDay: Long,
    val participantIds: Set<String>,
    val departureMinutes: Int?,
    val coverAttachmentId: String?,
    val showInAgenda: Boolean,
    val version: Long,
    val coverCropScale: Float = 1f,
    val coverCropOffsetX: Float = 0f,
    val coverCropOffsetY: Float = 0f,
)

data class PlanActivityItem(
    val id: String,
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
    val version: Long,
    val createdAt: Long = 0,
)

data class PlanPreparationItem(
    val id: String,
    val planId: String,
    val name: String,
    val completed: Boolean,
    val version: Long,
)

enum class PlanSection { TODAY, UPCOMING, COMPLETED }
data class PlanActivitySummary(val planId: String, val count: Int, val firstStartMinutes: Int?)
data class PlanAgendaItem(val plan: PlanItem, val firstActivityStartMinutes: Int?)
