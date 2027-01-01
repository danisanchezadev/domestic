package com.majyd.casa.data.repository

import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.PlanActivitySummary
import kotlinx.coroutines.flow.Flow

interface PlanRepository {
    fun observePlans(): Flow<List<PlanItem>>
    fun observeActivities(planId: String): Flow<List<PlanActivityItem>>
    fun observePreparation(planId: String): Flow<List<PlanPreparationItem>>
    fun observeActivitySummaries(): Flow<List<PlanActivitySummary>>
    suspend fun savePlan(existing: PlanItem?, name: String, epochDay: Long, participantIds: Set<String>, departureMinutes: Int?, showInAgenda: Boolean): PlanItem?
    suspend fun deletePlan(plan: PlanItem): Boolean
    suspend fun saveActivity(existing: PlanActivityItem?, planId: String, name: String, type: String, start: Int?, end: Int?, location: String, latitude: Double?, longitude: Double?, notes: String): Boolean
    suspend fun toggleActivity(item: PlanActivityItem): Boolean
    suspend fun deleteActivity(item: PlanActivityItem): Boolean
    suspend fun savePreparation(existing: PlanPreparationItem?, planId: String, name: String): Boolean
    suspend fun togglePreparation(item: PlanPreparationItem): Boolean
    suspend fun deletePreparation(item: PlanPreparationItem): Boolean
}
