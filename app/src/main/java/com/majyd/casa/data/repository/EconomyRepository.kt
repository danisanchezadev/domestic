package com.majyd.casa.data.repository

import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyMonthlyTarget
import com.majyd.casa.data.model.EconomyMonthlyBalance
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomySettings
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

interface EconomyRepository {
    fun observeCategories(): Flow<List<EconomyCategory>>
    fun observeMovements(): Flow<List<EconomyMovement>>
    fun observeMovements(month: YearMonth): Flow<List<EconomyMovement>>
    fun observeMovementsBetween(start: YearMonth, end: YearMonth): Flow<List<EconomyMovement>>
    fun observeAllMovements(): Flow<List<EconomyMovement>>
    fun observeExtraordinaryMovementGraph(): Flow<List<EconomyMovement>>
    fun observeTravelMovements(tripId: String): Flow<List<EconomyMovement>>
    fun observeUnlinkedTravelCandidates(): Flow<List<EconomyMovement>>
    fun observeMonthlyBalances(start: YearMonth, end: YearMonth): Flow<List<EconomyMonthlyBalance>>
    fun observeSettings(): Flow<EconomySettings>
    suspend fun getMovementsBetween(start: YearMonth, end: YearMonth): List<EconomyMovement>
    suspend fun getAllMovements(): List<EconomyMovement>
    suspend fun ensureDefaults()
    suspend fun saveMovement(
        id: String?,
        type: EconomyMovementType,
        amountCents: Long,
        categoryId: String,
        dateEpochDay: Long = java.time.LocalDate.now().toEpochDay(),
        origin: EconomyMovementOrigin = EconomyMovementOrigin.ORDINARY,
        refundOfMovementId: String? = null,
        concept: String = "",
        travelOriginalAmountMinor: Long? = null,
        travelOriginalCurrencyCode: String? = null,
    ): EconomyMovement?
    suspend fun saveTravelMovement(
        id: String?, tripId: String, serviceId: String?, amountCents: Long, categoryId: String?,
        dateEpochDay: Long, concept: String, originalAmountMinor: Long, originalCurrencyCode: String,
        legacyTripExpenseId: String? = null, reconcileLegacyPaidMinor: Long? = null,
    ): EconomyMovement?
    suspend fun linkExistingTravelMovement(
        movementId: String, tripId: String, serviceId: String?, effectiveDateEpochDay: Long?,
        originalAmountMinor: Long, originalCurrencyCode: String, legacyTripExpenseId: String? = null,
        reconcileLegacyPaidMinor: Long? = null,
        confirmOrdinaryReclassification: Boolean = false,
    ): EconomyMovement?
    suspend fun deleteMovement(id: String): EconomyMovement?
    suspend fun saveCategory(id: String?, type: EconomyMovementType, name: String): EconomyCategory?
    suspend fun archiveCategory(id: String)
    suspend fun getTarget(monthKey: String): EconomyMonthlyTarget
    suspend fun saveTarget(monthKey: String, targetCents: Long, minimumCents: Long): EconomyMonthlyTarget?
    suspend fun getSettings(): EconomySettings
    suspend fun saveSettings(settings: EconomySettings): EconomySettings
    suspend fun saveSavingsConfiguration(initialCents: Long, referenceMonth: YearMonth): EconomySettings
}
