package com.majyd.casa.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.PlanActivitySummary
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

data class PlansState(
    val plans: List<PlanItem> = emptyList(),
    val household: HouseholdState = HouseholdState(),
    val activitySummaries: Map<String, PlanActivitySummary> = emptyMap(),
    val loading: Boolean = true,
    val loaded: Boolean = false,
    val loadError: String? = null,
)

@HiltViewModel
class PlansViewModel @Inject constructor(private val plans: PlanRepository, household: HouseholdRepository) : ViewModel() {
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError = _operationError.asStateFlow()
    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    private val _loadError = MutableStateFlow<String?>(null)
    private val plansFlow = plans.observePlans()
        .onStart { _loaded.value = false; _loadError.value = null }
        .onEach { _loaded.value = true }
        .catch { _loadError.value = "No se pudieron cargar los planes."; _loaded.value = true; emit(emptyList()) }
    val state: StateFlow<PlansState> = combine(plansFlow, household.observeState(), plans.observeActivitySummaries().catch { emit(emptyList()) }, _loaded, _loadError) { items, people, summaries, loaded, loadError ->
        PlansState(items, people, summaries.associateBy { it.planId }, loading = !loaded, loaded = loaded, loadError = loadError)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlansState())
    fun save(plan: PlanItem?, name: String, date: Long, people: Set<String>, departure: Int?, agenda: Boolean, done: () -> Unit) = viewModelScope.launch {
        _saving.value = true
        _operationError.value = null
        runCatching { plans.savePlan(plan, name, date, people, departure, agenda) }
            .onSuccess { if (it != null) done() else _operationError.value = "No se pudo guardar el plan. Comprueba los datos e inténtalo de nuevo." }
            .onFailure { _operationError.value = "No se pudo guardar el plan. Inténtalo de nuevo." }
        _saving.value = false
    }
    fun delete(id: String, done: () -> Unit) = viewModelScope.launch {
        _saving.value = true
        _operationError.value = null
        runCatching { plans.deletePlan(id) }.onSuccess { if (it) done() else _operationError.value = "No se pudo eliminar el plan." }.onFailure { _operationError.value = "No se pudo eliminar el plan." }
        _saving.value = false
    }
    fun activities(id: String): kotlinx.coroutines.flow.Flow<List<PlanActivityItem>?> = plans.observeActivities(id).let { flow -> kotlinx.coroutines.flow.flow { flow.collect { emit(it) } } }
    fun preparation(id: String): kotlinx.coroutines.flow.Flow<List<PlanPreparationItem>?> = plans.observePreparation(id).let { flow -> kotlinx.coroutines.flow.flow { flow.collect { emit(it) } } }
    fun saveActivity(existing: PlanActivityItem?, plan: String, title: String, start: Int?, end: Int?, notes: String, done: () -> Unit) = viewModelScope.launch {
        _saving.value = true
        _operationError.value = null
        runCatching { plans.saveActivity(existing, plan, title, existing?.type ?: "OTHER", start, end, existing?.location.orEmpty(), existing?.latitude, existing?.longitude, notes) }
            .onSuccess { if (it) done() else _operationError.value = "Revisa el nombre y el horario de la actividad." }
            .onFailure { _operationError.value = "No se pudo guardar la actividad. Inténtalo de nuevo." }
        _saving.value = false
    }
    fun toggleActivity(item: PlanActivityItem) = mutate("No se pudo actualizar la actividad.") { plans.toggleActivity(item) }
    fun removeActivity(id: String, done: () -> Unit) = mutate("No se pudo eliminar la actividad.", done) { plans.deleteActivity(id) }
    fun savePreparation(existing: PlanPreparationItem?, plan: String, name: String, done: () -> Unit) = viewModelScope.launch {
        _saving.value = true
        _operationError.value = null
        runCatching { plans.savePreparation(existing, plan, name) }
            .onSuccess { if (it) done() else _operationError.value = "Escribe un nombre válido para la tarea." }
            .onFailure { _operationError.value = "No se pudo guardar la tarea. Inténtalo de nuevo." }
        _saving.value = false
    }
    fun togglePreparation(item: PlanPreparationItem) = mutate("No se pudo actualizar la tarea.") { plans.togglePreparation(item) }
    fun removePreparation(id: String, done: () -> Unit) = mutate("No se pudo eliminar la tarea.", done) { plans.deletePreparation(id) }
    fun clearError() { _operationError.value = null }

    private fun mutate(message: String, done: (() -> Unit)? = null, operation: suspend () -> Boolean) = viewModelScope.launch {
        _saving.value = true
        _operationError.value = null
        runCatching { operation() }.onSuccess { if (it) done?.invoke() else _operationError.value = message }
            .onFailure { _operationError.value = message }
        _saving.value = false
    }
}
