package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.EconomyCategoryEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import com.majyd.casa.data.local.entities.EconomyMonthlyTargetEntity
import com.majyd.casa.data.local.entities.EconomySettingsEntity
import com.majyd.casa.data.local.entities.EconomyMonthlyBalanceRow
import kotlinx.coroutines.flow.Flow

@Dao
interface EconomyDao {
    @Query("SELECT * FROM economy_categories WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1) ORDER BY type ASC, name COLLATE NOCASE ASC")
    fun observeCategories(): Flow<List<EconomyCategoryEntity>>

    @Query("SELECT * FROM economy_categories WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1) ORDER BY type ASC, name COLLATE NOCASE ASC")
    suspend fun getAllCategories(): List<EconomyCategoryEntity>

    @Query("SELECT * FROM economy_categories WHERE id = :id AND householdId = (SELECT householdId FROM device_identity LIMIT 1) LIMIT 1")
    suspend fun getCategory(id: String): EconomyCategoryEntity?

    @Query("SELECT * FROM economy_categories WHERE normalizedName = :normalizedName AND type = :type AND householdId = (SELECT householdId FROM device_identity LIMIT 1) LIMIT 1")
    suspend fun getCategoryByName(normalizedName: String, type: String): EconomyCategoryEntity?

    @Upsert suspend fun upsertCategory(value: EconomyCategoryEntity)

    @Query("SELECT * FROM economy_movements WHERE deleted = 0 AND householdId = (SELECT householdId FROM device_identity LIMIT 1) ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeMovements(): Flow<List<EconomyMovementEntity>>

    @Query("SELECT * FROM economy_movements WHERE deleted = 0 AND householdId = (SELECT householdId FROM device_identity LIMIT 1) AND dateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeMovementsBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EconomyMovementEntity>>

    @Query("SELECT * FROM economy_movements WHERE deleted = 0 AND householdId = (SELECT householdId FROM device_identity LIMIT 1) AND dateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getMovementsBetween(startEpochDay: Long, endEpochDay: Long): List<EconomyMovementEntity>

    @Query("SELECT * FROM economy_movements WHERE deleted = 0 AND householdId = (SELECT householdId FROM device_identity LIMIT 1) ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getAllMovements(): List<EconomyMovementEntity>

    @Query("SELECT * FROM economy_movements WHERE deleted = 0 AND householdId = (SELECT householdId FROM device_identity LIMIT 1) ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAllMovements(): Flow<List<EconomyMovementEntity>>

    @Query("""SELECT strftime('%Y-%m', date(dateEpochDay * 86400, 'unixepoch')) AS monthKey,
        SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END) AS incomeCents,
        SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END) AS expenseCents,
        SUM(CASE WHEN type = 'INVESTMENT' THEN amountCents ELSE 0 END) AS investmentCents
        FROM economy_movements
        WHERE deleted = 0 AND origin = 'ORDINARY' AND refundOfMovementId IS NULL
        AND householdId = (SELECT householdId FROM device_identity LIMIT 1)
        AND dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
        GROUP BY monthKey ORDER BY monthKey ASC""")
    fun observeMonthlyBalances(startEpochDay: Long, endEpochDay: Long): Flow<List<EconomyMonthlyBalanceRow>>

    @Query("""SELECT * FROM economy_movements
        WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
        AND ((deleted = 0 AND origin = 'EXTRAORDINARY') OR id IN (
            SELECT refundOfMovementId FROM economy_movements
            WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
            AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId IS NOT NULL
        ))
        ORDER BY dateEpochDay ASC, createdAt ASC""")
    fun observeExtraordinaryMovementGraph(): Flow<List<EconomyMovementEntity>>

    @Query("""SELECT * FROM economy_movements
        WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
        AND ((deleted = 0 AND origin = 'EXTRAORDINARY' AND tripId = :tripId) OR refundOfMovementId IN (
            SELECT id FROM economy_movements WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
            AND tripId = :tripId AND refundOfMovementId IS NULL
        ) OR (deleted = 1 AND id IN (
            SELECT id FROM economy_movements WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
            AND tripId = :tripId AND refundOfMovementId IS NULL AND id IN (
                SELECT refundOfMovementId FROM economy_movements WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
                AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId IS NOT NULL
            )
        )))
        ORDER BY COALESCE(effectiveDateEpochDay, dateEpochDay) DESC, createdAt DESC, id DESC""")
    fun observeTravelMovements(tripId: String): Flow<List<EconomyMovementEntity>>

    @Query("SELECT * FROM economy_movements WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1) AND deleted = 0 AND type = 'EXPENSE' AND refundOfMovementId IS NULL AND tripId IS NULL ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeUnlinkedTravelCandidates(): Flow<List<EconomyMovementEntity>>

    @Query("SELECT COUNT(*) FROM economy_movements WHERE householdId = :householdId AND tripServiceId = :serviceId AND tripId = :tripId AND deleted = 0")
    suspend fun countActiveMovementsForTripService(householdId: String, tripId: String, serviceId: String): Int

    @Query("SELECT COALESCE(SUM(legacyServicePaidMinor), 0) FROM economy_movements WHERE householdId = :householdId AND tripId = :tripId AND tripServiceId = :serviceId AND deleted = 0 AND refundOfMovementId IS NULL")
    suspend fun sumActiveLegacyServicePayments(householdId: String, tripId: String, serviceId: String): Long

    @Query("""SELECT * FROM economy_movements
        WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
        AND ((deleted = 0 AND origin = 'EXTRAORDINARY') OR id IN (
            SELECT refundOfMovementId FROM economy_movements
            WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1)
            AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId IS NOT NULL
        ))
        ORDER BY dateEpochDay ASC, createdAt ASC""")
    suspend fun getExtraordinaryMovementGraph(): List<EconomyMovementEntity>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM economy_movements WHERE householdId = :householdId AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId = :originalId")
    suspend fun sumActiveRefunds(householdId: String, originalId: String): Long

    @Query("SELECT COUNT(*) FROM economy_movements WHERE householdId = :householdId AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId = :originalId")
    suspend fun countActiveRefunds(householdId: String, originalId: String): Int

    @Query("SELECT MIN(COALESCE(effectiveDateEpochDay, dateEpochDay)) FROM economy_movements WHERE householdId = :householdId AND deleted = 0 AND origin = 'EXTRAORDINARY' AND refundOfMovementId = :originalId")
    suspend fun earliestActiveRefundDay(householdId: String, originalId: String): Long?

    @Query("SELECT * FROM economy_movements WHERE id = :id AND householdId = (SELECT householdId FROM device_identity LIMIT 1) LIMIT 1")
    suspend fun getMovement(id: String): EconomyMovementEntity?

    @Query("SELECT * FROM economy_movements WHERE householdId = :householdId AND legacyTripExpenseId = :legacyExpenseId LIMIT 1")
    suspend fun getMovementForLegacyTripExpense(householdId: String, legacyExpenseId: String): EconomyMovementEntity?

    @Upsert suspend fun upsertMovement(value: EconomyMovementEntity)

    @Query("SELECT * FROM economy_monthly_targets WHERE householdId = :householdId ORDER BY monthKey DESC")
    suspend fun getTargets(householdId: String): List<EconomyMonthlyTargetEntity>

    @Query("SELECT * FROM economy_monthly_targets WHERE householdId = :householdId AND monthKey = :monthKey LIMIT 1")
    suspend fun getTarget(householdId: String, monthKey: String): EconomyMonthlyTargetEntity?

    @Upsert suspend fun upsertTarget(value: EconomyMonthlyTargetEntity)

    @Query("SELECT * FROM economy_settings WHERE householdId = :householdId LIMIT 1")
    suspend fun getSettings(householdId: String): EconomySettingsEntity?

    @Query("SELECT * FROM economy_settings WHERE householdId = (SELECT householdId FROM device_identity LIMIT 1) LIMIT 1")
    fun observeSettings(): Flow<EconomySettingsEntity?>

    @Upsert suspend fun upsertSettings(value: EconomySettingsEntity)
}
