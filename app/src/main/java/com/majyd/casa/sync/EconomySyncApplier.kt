package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.EconomyCategoryEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import com.majyd.casa.data.local.entities.EconomyMonthlyTargetEntity
import com.majyd.casa.data.local.entities.EconomySettingsEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EconomySyncApplier @Inject constructor(
    private val database: CasaDatabase,
    private val operationRepository: SyncOperationRepository,
) {
    private val conflictResolver = DeterministicConflictResolver()

    suspend fun apply(operation: SyncOperation): Boolean {
        if (operationRepository.get(operation.operationId) != null) return true
        val accepted = database.withTransaction {
            when (operation.entityType) {
                "economy_category" -> applyCategory(operation)
                "economy_movement" -> applyMovement(operation)
                "economy_target" -> applyTarget(operation)
                "economy_settings" -> applySettings(operation)
                else -> false
            }
        }
        if (accepted) operationRepository.record(operation.copy(applied = true))
        return accepted
    }

    private suspend fun applyCategory(operation: SyncOperation): Boolean {
        val p = EconomySyncPayloadCodec.decodeCategory(operation.payload) ?: return false
        if (p.id != operation.entityId || p.householdId != operation.householdId) return false
        val dao = database.economyDao()
        val local = dao.getCategory(p.id)
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, p.version, p.updatedAt, p.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertCategory(EconomyCategoryEntity(p.id, p.householdId, p.type, p.name, p.normalizedName, p.deleted, p.createdAt, p.updatedAt, p.version, p.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return true
    }

    private suspend fun applyMovement(operation: SyncOperation): Boolean {
        val p = EconomySyncPayloadCodec.decodeMovement(operation.payload) ?: return false
        if (p.id != operation.entityId || p.householdId != operation.householdId) return false
        if (p.amountCents <= 0L || p.type !in setOf("INCOME", "EXPENSE", "INVESTMENT")) return false
        if (p.classificationIncluded && (p.origin !in setOf("ORDINARY", "EXTRAORDINARY") ||
                (p.origin == "EXTRAORDINARY" && p.type != "EXPENSE") ||
                (p.origin == "EXTRAORDINARY" && p.effectiveDateEpochDay == null) ||
                (p.origin == "ORDINARY" && p.effectiveDateEpochDay != null) ||
                (p.refundOfMovementId != null && (p.origin != "EXTRAORDINARY" || p.type != "EXPENSE" || p.refundOfMovementId == p.id)))) return false
        if (p.classificationIncluded && p.origin == "EXTRAORDINARY") {
            val dateMatchesPeriod = runCatching {
                val effective = java.time.LocalDate.ofEpochDay(p.effectiveDateEpochDay!!)
                java.time.YearMonth.from(effective).atDay(1).toEpochDay() == p.dateEpochDay
            }.getOrDefault(false)
            if (!dateMatchesPeriod) return false
        }
        val dao = database.economyDao()
        val local = dao.getMovement(p.id)
        val resultingTripId = if (p.travelLinkIncluded) p.tripId else local?.tripId
        val resultingServiceId = if (p.travelLinkIncluded) p.tripServiceId else local?.tripServiceId
        val resultingLegacyExpenseId = if (p.travelLinkIncluded) p.legacyTripExpenseId else local?.legacyTripExpenseId
        val resultingOriginalAmount = if (p.travelLinkIncluded) p.tripOriginalAmountMinor else local?.tripOriginalAmountMinor
        val resultingOriginalCurrency = if (p.travelLinkIncluded) p.tripOriginalCurrencyCode else local?.tripOriginalCurrencyCode
        val resultingLegacyServicePaid = if (p.travelLinkIncluded) p.legacyServicePaidMinor else local?.legacyServicePaidMinor ?: 0L
        if (resultingLegacyServicePaid < 0L || (resultingLegacyServicePaid > 0L && resultingServiceId == null)) return false
        if (resultingServiceId != null && resultingTripId == null) return false
        if (resultingTripId != null) {
            if (p.type != "EXPENSE" || (p.classificationIncluded && p.origin != "EXTRAORDINARY")) return false
            if (resultingOriginalAmount == null || resultingOriginalAmount <= 0L ||
                resultingOriginalCurrency?.let { code -> code.length == 3 && runCatching { java.util.Currency.getInstance(code) }.isSuccess } != true) return false
            val knownTrip = database.tripDao().getTripForHousehold(resultingTripId, p.householdId)
            if (knownTrip != null && resultingServiceId != null) {
                val knownService = database.tripDao().getService(resultingServiceId)
                if (knownService != null && knownService.tripId != resultingTripId) return false
            }
            if (knownTrip == null && p.tripNameSnapshot.isNullOrBlank() && local?.tripNameSnapshot.isNullOrBlank()) return false
        }
        if (resultingLegacyExpenseId != null) {
            val duplicate = dao.getMovementForLegacyTripExpense(p.householdId, resultingLegacyExpenseId)
            if (duplicate != null && duplicate.id != p.id) return false
        }
        if (!p.classificationIncluded && local?.origin == "EXTRAORDINARY" && p.type != "EXPENSE") return false
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, p.version, p.updatedAt, p.updatedByDevice.ifBlank { operation.deviceId })) {
            val resultingOrigin = if (p.classificationIncluded) p.origin else local?.origin ?: "ORDINARY"
            val resultingEffectiveDate = if (p.classificationIncluded) p.effectiveDateEpochDay else local?.effectiveDateEpochDay
            val accountingDate = if (resultingOrigin == "EXTRAORDINARY" && resultingEffectiveDate != null) {
                java.time.YearMonth.from(java.time.LocalDate.ofEpochDay(resultingEffectiveDate)).atDay(1).toEpochDay()
            } else p.dateEpochDay
            dao.upsertMovement(EconomyMovementEntity(
                p.id, p.householdId, p.type, p.amountCents, p.categoryId, accountingDate, p.deleted, p.createdAt, p.updatedAt, p.version,
                p.updatedByDevice.ifBlank { operation.deviceId },
                origin = resultingOrigin,
                refundOfMovementId = if (p.classificationIncluded) p.refundOfMovementId else local?.refundOfMovementId,
                effectiveDateEpochDay = resultingEffectiveDate,
                concept = if (p.classificationIncluded) p.concept else local?.concept.orEmpty(),
                tripId = resultingTripId,
                tripServiceId = resultingServiceId,
                tripNameSnapshot = if (p.travelLinkIncluded) p.tripNameSnapshot else local?.tripNameSnapshot,
                tripServiceTitleSnapshot = if (p.travelLinkIncluded) p.tripServiceTitleSnapshot else local?.tripServiceTitleSnapshot,
                tripOriginalAmountMinor = resultingOriginalAmount,
                tripOriginalCurrencyCode = resultingOriginalCurrency,
                legacyTripExpenseId = resultingLegacyExpenseId,
                legacyServicePaidMinor = resultingLegacyServicePaid,
            ))
        }
        return true
    }

    private suspend fun applyTarget(operation: SyncOperation): Boolean {
        val p = EconomySyncPayloadCodec.decodeTarget(operation.payload) ?: return false
        if ("${p.householdId}:${p.monthKey}" != operation.entityId || p.householdId != operation.householdId) return false
        val dao = database.economyDao()
        val local = dao.getTarget(p.householdId, p.monthKey)
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, p.version, p.updatedAt, p.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertTarget(EconomyMonthlyTargetEntity(p.householdId, p.monthKey, p.targetCents, p.minimumCents, p.createdAt, p.updatedAt, p.version, p.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return true
    }

    private suspend fun applySettings(operation: SyncOperation): Boolean {
        val p = EconomySyncPayloadCodec.decodeSettings(operation.payload) ?: return false
        if (p.householdId != operation.householdId || operation.entityId != p.householdId) return false
        val dao = database.economyDao()
        val local = dao.getSettings(p.householdId)
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, p.version, p.updatedAt, p.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertSettings(EconomySettingsEntity(
                householdId = p.householdId,
                fiscalStartMonth = p.fiscalStartMonth.coerceIn(1, 12),
                currency = p.currency,
                targetCents = p.targetCents.coerceAtLeast(0L),
                minimumCents = p.minimumCents.coerceAtLeast(0L),
                updatedAt = p.updatedAt,
                version = p.version,
                updatedByDevice = p.updatedByDevice.ifBlank { operation.deviceId },
                initialSavingsCents = if (p.savingsConfigIncluded) p.initialSavingsCents else local?.initialSavingsCents ?: 0L,
                savingsStartMonthKey = if (p.savingsConfigIncluded) p.savingsStartMonthKey else local?.savingsStartMonthKey,
            ))
        }
        return true
    }
}
