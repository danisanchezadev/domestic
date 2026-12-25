package com.majyd.casa.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EconomyCategorySyncPayload(val id: String, val householdId: String, val type: String, val name: String, val normalizedName: String, val deleted: Boolean, val createdAt: Long, val updatedAt: Long, val version: Long, val updatedByDevice: String)
@Serializable
data class EconomyMovementSyncPayload(
    val id: String,
    val householdId: String,
    val type: String,
    val amountCents: Long,
    val categoryId: String,
    val dateEpochDay: Long,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val origin: String = "ORDINARY",
    val refundOfMovementId: String? = null,
    val classificationIncluded: Boolean = false,
    val effectiveDateEpochDay: Long? = null,
    val concept: String = "",
    val travelLinkIncluded: Boolean = false,
    val tripId: String? = null,
    val tripServiceId: String? = null,
    val tripNameSnapshot: String? = null,
    val tripServiceTitleSnapshot: String? = null,
    val tripOriginalAmountMinor: Long? = null,
    val tripOriginalCurrencyCode: String? = null,
    val legacyTripExpenseId: String? = null,
    val legacyServicePaidMinor: Long = 0L,
)
@Serializable
data class EconomyTargetSyncPayload(val householdId: String, val monthKey: String, val targetCents: Long, val minimumCents: Long, val createdAt: Long, val updatedAt: Long, val version: Long, val updatedByDevice: String)
@Serializable
data class EconomySettingsSyncPayload(
    val householdId: String,
    val fiscalStartMonth: Int,
    val currency: String,
    val targetCents: Long = 0L,
    val minimumCents: Long = 0L,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val initialSavingsCents: Long = 0L,
    val savingsStartMonthKey: String? = null,
    val savingsConfigIncluded: Boolean = false,
)

object EconomySyncPayloadCodec {
    private val json = Json { ignoreUnknownKeys = true }
    fun encode(value: EconomyCategorySyncPayload) = json.encodeToString(value)
    fun decodeCategory(value: String) = runCatching { json.decodeFromString<EconomyCategorySyncPayload>(value) }.getOrNull()
    fun encode(value: EconomyMovementSyncPayload) = json.encodeToString(value)
    fun decodeMovement(value: String) = runCatching { json.decodeFromString<EconomyMovementSyncPayload>(value) }.getOrNull()
    fun encode(value: EconomyTargetSyncPayload) = json.encodeToString(value)
    fun decodeTarget(value: String) = runCatching { json.decodeFromString<EconomyTargetSyncPayload>(value) }.getOrNull()
    fun encode(value: EconomySettingsSyncPayload) = json.encodeToString(value)
    fun decodeSettings(value: String) = runCatching { json.decodeFromString<EconomySettingsSyncPayload>(value) }.getOrNull()
}
