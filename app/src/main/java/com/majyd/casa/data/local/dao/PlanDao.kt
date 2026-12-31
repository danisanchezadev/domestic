package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE householdId = :householdId AND deleted = 0 ORDER BY dateEpochDay, id")
    fun observePlans(householdId: String): Flow<List<PlanEntity>>
    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1") suspend fun getPlan(id: String): PlanEntity?
    @Query("SELECT * FROM plan_activities WHERE planId = :planId AND deleted = 0 ORDER BY CASE WHEN startMinutes IS NULL THEN 1 ELSE 0 END, startMinutes, createdAt, id")
    fun observeActivities(planId: String): Flow<List<PlanActivityEntity>>
    @Query("SELECT * FROM plan_activities WHERE id = :id LIMIT 1") suspend fun getActivity(id: String): PlanActivityEntity?
    @Query("SELECT * FROM plan_activities WHERE planId = :planId AND deleted = 0") suspend fun activeActivities(planId: String): List<PlanActivityEntity>
    @Query("SELECT * FROM plan_preparation WHERE planId = :planId AND deleted = 0 ORDER BY createdAt, id")
    fun observePreparation(planId: String): Flow<List<PlanPreparationEntity>>
    @Query("SELECT * FROM plan_preparation WHERE id = :id LIMIT 1") suspend fun getPreparation(id: String): PlanPreparationEntity?
    @Query("SELECT * FROM plan_preparation WHERE planId = :planId AND deleted = 0") suspend fun activePreparation(planId: String): List<PlanPreparationEntity>
    @Upsert suspend fun upsertPlan(item: PlanEntity)
    @Upsert suspend fun upsertActivity(item: PlanActivityEntity)
    @Upsert suspend fun upsertPreparation(item: PlanPreparationEntity)
}
