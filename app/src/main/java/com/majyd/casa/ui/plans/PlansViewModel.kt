package com.majyd.casa.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanActivitySummary
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.PlanRepository
import com.majyd.casa.ui.trips.TripCoverImageSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

data class PlansState(
    val plans: List<PlanItem> = emptyList(),
    val household: HouseholdState = HouseholdState(),
    val activitySummaries: Map<String, PlanActivitySummary> = emptyMap(),
    val loading: Boolean = true,
    val loaded: Boolean = false,
    val loadError: String? = null,
    val summariesLoading: Boolean = true,
    val summariesError: String? = null,
    val householdLoading: Boolean = true,
    val householdError: String? = null,
)

data class ObservedData<T>(
    val value: T? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class PlansViewModel @Inject constructor(
    private val plans: PlanRepository,
    household: HouseholdRepository,
) : ViewModel(), TripCoverImageSource {
    private val operationMutex = Mutex()
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val overviewRetry = MutableStateFlow(0)
    private val detailRetry = MutableStateFlow(0)
    private val planCache = MutableStateFlow(ObservedData<List<PlanItem>>())
    private val summaryCache = MutableStateFlow(ObservedData<List<PlanActivitySummary>>())
    private val householdCache = MutableStateFlow(ObservedData<HouseholdState>())

    private val observedPlans = observeRecoverable(
        retry = overviewRetry,
        cache = planCache,
        failureMessage = "No se pudieron cargar los planes.",
        source = plans::observePlans,
    )
    private val observedSummaries = observeRecoverable(
        retry = overviewRetry,
        cache = summaryCache,
        failureMessage = "No se pudieron cargar los resúmenes de actividades.",
        source = plans::observeActivitySummaries,
    )
    private val observedHousehold = observeRecoverable(
        retry = overviewRetry,
        cache = householdCache,
        failureMessage = "No se pudieron cargar los participantes del hogar.",
        source = household::observeState,
    )

    val state: StateFlow<PlansState> = combine(observedPlans, observedSummaries, observedHousehold) { planData, summaries, people ->
        PlansState(
            plans = planData.value.orEmpty(),
            household = people.value ?: HouseholdState(),
            activitySummaries = summaries.value.orEmpty().associateBy { it.planId },
            loading = planData.loading && planData.value == null,
            loaded = planData.value != null,
            loadError = planData.error,
            summariesLoading = summaries.loading && summaries.value == null,
            summariesError = summaries.error,
            householdLoading = people.loading && people.value == null,
            householdError = people.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlansState())

    fun retryOverview() {
        overviewRetry.update { it + 1 }
    }

    fun retryDetails() {
        detailRetry.update { it + 1 }
    }

    fun activities(id: String): StateFlow<ObservedData<List<PlanActivityItem>>> =
        detailActivityFlows.getOrPut(id) {
            observeRecoverable(
                retry = detailRetry,
                cache = detailActivityCache.getOrPut(id) { MutableStateFlow(ObservedData()) },
                failureMessage = "No se pudieron cargar las actividades.",
                source = { plans.observeActivities(id) },
            )
        }

    fun preparation(id: String): StateFlow<ObservedData<List<PlanPreparationItem>>> =
        detailPreparationFlows.getOrPut(id) {
            observeRecoverable(
                retry = detailRetry,
                cache = detailPreparationCache.getOrPut(id) { MutableStateFlow(ObservedData()) },
                failureMessage = "No se pudo cargar la preparación.",
                source = { plans.observePreparation(id) },
            )
        }

    fun releaseDetails(id: String) {
        detailActivityFlows.remove(id)
        detailActivityCache.remove(id)
        detailPreparationFlows.remove(id)
        detailPreparationCache.remove(id)
    }

    suspend fun savePlan(
        plan: PlanItem?,
        name: String,
        date: Long,
        people: Set<String>,
        departure: Int?,
        agenda: Boolean,
        coverAttachmentId: String?,
        pendingCoverDraftId: String?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
    ): Boolean = runOperation("No se pudo guardar el plan. Comprueba los datos e inténtalo de nuevo.") {
        val importedId = pendingCoverDraftId?.let { plans.importCoverDraft(it) }
        val finalCoverId = importedId ?: coverAttachmentId
        var committed = false
        try {
            val saved = plans.savePlan(plan, name, date, people, departure, agenda, finalCoverId, cropScale, cropOffsetX, cropOffsetY)
            if (saved == null) {
                false
            } else {
                committed = true
                pendingCoverDraftId?.let { runCatching { plans.discardCoverDraft(it) } }
                plan?.coverAttachmentId?.takeIf { it != finalCoverId }?.let { runCatching { plans.discardCover(it) } }
                true
            }
        } finally {
            if (!committed && importedId != null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    runCatching { plans.discardCover(importedId) }
                }
            }
        }
    }

    suspend fun persistTripCoverDraft(bytes: ByteArray): String = plans.persistCoverDraft(bytes)
    override fun localTripCoverDraftUri(id: String): android.net.Uri? = plans.localCoverDraftUri(id)
    override fun retainTripCoverDraft(id: String) = plans.retainCoverDraft(id)
    suspend fun discardTripCoverDraftNow(id: String) = plans.discardCoverDraft(id)
    fun discardTripCoverDraft(id: String) { viewModelScope.launch { runCatching { plans.discardCoverDraft(id) } } }
    override fun localAttachmentUri(id: String): android.net.Uri? = plans.localCoverUri(id)
    override suspend fun verifyLocalAttachment(id: String): Boolean = plans.verifyCover(id)

    suspend fun deletePlan(plan: PlanItem): Boolean = runOperation("No se pudo eliminar el plan. Puede haber cambiado en otro dispositivo.") {
        plans.deletePlan(plan)
    }

    suspend fun saveActivity(
        existing: PlanActivityItem?,
        plan: String,
        title: String,
        type: String,
        start: Int?,
        end: Int?,
        location: String,
        latitude: Double?,
        longitude: Double?,
    ): Boolean = runOperation("No se pudo guardar la actividad. Comprueba sus datos e inténtalo de nuevo.") {
        plans.saveActivity(existing, plan, title, type, start, end, location, latitude, longitude, existing?.notes.orEmpty())
    }

    suspend fun removeActivity(item: PlanActivityItem): Boolean = runOperation("No se pudo eliminar la actividad. Puede haber cambiado en otro dispositivo.") {
        plans.deleteActivity(item)
    }

    suspend fun savePreparation(existing: PlanPreparationItem?, plan: String, name: String): Boolean =
        runOperation("No se pudo guardar la tarea. Comprueba el nombre e inténtalo de nuevo.") {
            plans.savePreparation(existing, plan, name)
        }

    suspend fun togglePreparation(item: PlanPreparationItem): Boolean = runOperation("No se pudo actualizar la tarea.") {
        plans.togglePreparation(item)
    }

    suspend fun removePreparation(item: PlanPreparationItem): Boolean = runOperation("No se pudo eliminar la tarea. Puede haber cambiado en otro dispositivo.") {
        plans.deletePreparation(item)
    }

    fun clearError() {
        _operationError.value = null
    }

    private suspend fun runOperation(message: String, operation: suspend () -> Boolean): Boolean {
        if (!operationMutex.tryLock()) {
            _operationError.value = "Ya hay otra operación en curso. Espera a que termine e inténtalo de nuevo."
            return false
        }
        _saving.value = true
        _operationError.value = null
        return try {
            val succeeded = operation()
            if (!succeeded) _operationError.value = message
            succeeded
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _operationError.value = message
            false
        } finally {
            _saving.value = false
            operationMutex.unlock()
        }
    }

    private fun <T> observeRecoverable(
        retry: StateFlow<Int>,
        cache: MutableStateFlow<ObservedData<T>>,
        failureMessage: String,
        source: () -> Flow<T>,
    ): StateFlow<ObservedData<T>> = retry.flatMapLatest {
        flow {
            emit(cache.value.copy(loading = true, error = null))
            var receivedValue = false
            source().collect { value ->
                receivedValue = true
                emit(ObservedData(value = value, loading = false))
            }
            if (!receivedValue) throw IllegalStateException("Observation completed without a value")
        }.catch { failure ->
            if (failure is CancellationException) throw failure
            emit(cache.value.copy(loading = false, error = failureMessage))
        }
    }.onEach { cache.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), cache.value)

    private val detailActivityCache = mutableMapOf<String, MutableStateFlow<ObservedData<List<PlanActivityItem>>>>()
    private val detailPreparationCache = mutableMapOf<String, MutableStateFlow<ObservedData<List<PlanPreparationItem>>>>()
    private val detailActivityFlows = mutableMapOf<String, StateFlow<ObservedData<List<PlanActivityItem>>>>()
    private val detailPreparationFlows = mutableMapOf<String, StateFlow<ObservedData<List<PlanPreparationItem>>>>()
}
