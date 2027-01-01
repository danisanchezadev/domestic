package com.majyd.casa.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PlanSyncPayload(
    val kind: String,
    val id: String,
    val householdId: String,
    val planId: String = "",
    val name: String = "",
    val dateEpochDay: Long = 0,
    val participantIdsJson: String = "[]",
    val departureMinutes: Int? = null,
    val showInAgenda: Boolean = true,
    val coverAttachmentSpecified: Boolean = false,
    val coverAttachmentId: String? = null,
    val coverDisplayName: String = "",
    val coverMimeType: String = "",
    val coverByteSize: Long = 0L,
    val coverSha256: String = "",
    val coverCropScale: Float = 1f,
    val coverCropOffsetX: Float = 0f,
    val coverCropOffsetY: Float = 0f,
    val activityType: String = "OTHER",
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
    val location: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notes: String = "",
    val completed: Boolean = false,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

object PlanSyncPayloadCodec {
    private val json = Json { ignoreUnknownKeys = true }
    fun encode(payload: PlanSyncPayload) = json.encodeToString(payload)
    fun decode(raw: String) = runCatching { json.decodeFromString<PlanSyncPayload>(raw) }.getOrNull()
}
