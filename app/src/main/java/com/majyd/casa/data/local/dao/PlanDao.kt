package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.model.PlanActivitySummary
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE householdId = :householdId AND deleted = 0 ORDER BY dateEpochDay, id")
    fun observePlans(householdId: String): Flow<List<PlanEntity>>
    @Query("SELECT a.planId AS planId, COUNT(*) AS count, MIN(a.startMinutes) AS firstStartMinutes FROM plan_activities a INNER JOIN plans p ON p.id = a.planId WHERE p.householdId = :householdId AND p.deleted = 0 AND a.deleted = 0 GROUP BY a.planId")
    fun observeActivitySummaries(householdId: String): Flow<List<PlanActivitySummary>>
    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1") suspend fun getPlan(id: String): PlanEntity?
    @Query("SELECT a.* FROM plan_activities a INNER JOIN plans p ON p.id = a.planId WHERE a.planId = :planId AND a.deleted = 0 AND p.deleted = 0 ORDER BY CASE WHEN a.startMinutes IS NULL THEN 1 ELSE 0 END, a.startMinutes, a.createdAt, a.id")
    fun observeActivities(planId: String): Flow<List<PlanActivityEntity>>
    @Query("SELECT * FROM plan_activities WHERE id = :id LIMIT 1") suspend fun getActivity(id: String): PlanActivityEntity?
    @Query("SELECT t.* FROM plan_preparation t INNER JOIN plans p ON p.id = t.planId WHERE t.planId = :planId AND t.deleted = 0 AND p.deleted = 0 ORDER BY t.createdAt, t.id")
    fun observePreparation(planId: String): Flow<List<PlanPreparationEntity>>
    @Query("SELECT * FROM plan_preparation WHERE id = :id LIMIT 1") suspend fun getPreparation(id: String): PlanPreparationEntity?
    @Upsert suspend fun upsertPlan(item: PlanEntity)
    @Upsert suspend fun upsertActivity(item: PlanActivityEntity)
    @Upsert suspend fun upsertPreparation(item: PlanPreparationEntity)
}
