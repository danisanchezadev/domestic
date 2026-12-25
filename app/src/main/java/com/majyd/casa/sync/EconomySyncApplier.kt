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
