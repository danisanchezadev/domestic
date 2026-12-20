package com.majyd.casa.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TripSyncPayload(
    val kind: String,
    val id: String,
    val householdId: String,
    val tripId: String = "",
    val name: String = "",
    val destination: String = "",
    val startDate: Long? = null,
    val endDate: Long? = null,
    val participantIdsJson: String = "[]",
    val notes: String = "",
    val category: String = "",
    val dueDate: Long? = null,
    val completed: Boolean = false,
    val catalogId: String? = null,
    val decisionState: String? = null,
    val quantity: Int = 1,
    val prepared: Boolean = false,
    val sourceKey: String? = null,
    val dayIndex: Int = 0,
    val startMinutes: Int? = null,
    val title: String = "",
    val type: String = "",
    val location: String = "",
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val activityDateEpochDay: Long? = null,
    val activityEndMinutes: Int? = null,
    val activityDurationMinutes: Int? = null,
    val assignedPersonId: String? = null,
    val assignedPersonIdSpecified: Boolean = false,
    val luggageCategory: String? = null,
    val serviceType: String? = null,
    val provider: String = "",
    val confirmationCode: String = "",
    val serviceStartDate: Long? = null,
    val serviceEndDate: Long? = null,
    val serviceStartMinutes: Int? = null,
    val serviceEndMinutes: Int? = null,
    val contactPhone: String = "",
    val contactEmail: String = "",
    val serviceParticipantIdsJson: String = "[]",
    val currencyCode: String = "EUR",
    val totalAmountMinor: Long? = null,
    val paidAmountMinor: Long? = null,
    val paymentDueDate: Long? = null,
    val cancellationInfo: String = "",
    val linksJson: String = "[]",
    val relatedActivityIdsJson: String = "[]",
    val relatedPreparationIdsJson: String = "[]",
)

object TripSyncPayloadCodec {
    private val json = Json { ignoreUnknownKeys = true }
    fun encode(payload: TripSyncPayload) = json.encodeToString(payload)
    fun decode(value: String) = runCatching { json.decodeFromString<TripSyncPayload>(value) }.getOrNull()
}
