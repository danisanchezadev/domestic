package com.majyd.casa.data.repository

import android.net.Uri
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.PlanActivitySummary
import com.majyd.casa.data.model.PlanAgendaItem
import com.majyd.casa.data.model.ActivityCaptureChanges
import kotlinx.coroutines.flow.Flow

interface PlanRepository {
    fun observePlans(): Flow<List<PlanItem>>
    fun observeAgendaPlans(): Flow<List<PlanAgendaItem>>
    fun observeActivities(planId: String): Flow<List<PlanActivityItem>>
    fun observePreparation(planId: String): Flow<List<PlanPreparationItem>>
    fun observeActivitySummaries(): Flow<List<PlanActivitySummary>>
    suspend fun savePlan(existing: PlanItem?, name: String, epochDay: Long, participantIds: Set<String>, departureMinutes: Int?, showInAgenda: Boolean, coverAttachmentId: String?, cropScale: Float, cropOffsetX: Float, cropOffsetY: Float): PlanItem?
    suspend fun persistCoverDraft(bytes: ByteArray): String
    fun localCoverDraftUri(id: String): Uri?
    fun retainCoverDraft(id: String)
    suspend fun discardCoverDraft(id: String)
    suspend fun importCoverDraft(id: String): String
    fun localCoverUri(id: String): Uri?
    suspend fun verifyCover(id: String): Boolean
    suspend fun discardCover(id: String)
    suspend fun deletePlan(plan: PlanItem): Boolean
    suspend fun saveActivity(existing: PlanActivityItem?, planId: String, name: String, type: String, start: Int?, end: Int?, location: String, latitude: Double?, longitude: Double?, notes: String, captureChanges: ActivityCaptureChanges? = null): Boolean
    suspend fun deleteActivity(item: PlanActivityItem): Boolean
    suspend fun savePreparation(existing: PlanPreparationItem?, planId: String, name: String): Boolean
    suspend fun togglePreparation(item: PlanPreparationItem): Boolean
    suspend fun deletePreparation(item: PlanPreparationItem): Boolean
}
