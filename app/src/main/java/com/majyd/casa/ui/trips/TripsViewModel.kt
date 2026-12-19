package com.majyd.casa.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.TripRepository
import com.majyd.casa.data.repository.SettingsRepository
import com.majyd.casa.data.model.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val repository: TripRepository,
    householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val trips: StateFlow<List<TripItem>> = repository.observeTrips()
        .recoverObservation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val household: StateFlow<HouseholdState> = householdRepository.observeState()
        .recoverObservation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdState())
    private val preparationFlows = ConcurrentHashMap<String, StateFlow<List<TripPreparationItem>>>()
    private val luggageFlows = ConcurrentHashMap<String, StateFlow<List<TripLuggageItem>>>()
    private val activityFlows = ConcurrentHashMap<String, StateFlow<List<TripActivityItem>>>()
    private val catalogDecisionFlows = ConcurrentHashMap<String, StateFlow<List<TripCatalogDecisionItem>>>()
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError
    private val _savingTrip = MutableStateFlow(false)
    val savingTrip: StateFlow<Boolean> = _savingTrip
    private val saveTripMutex = Mutex()

    fun preparation(id: String): StateFlow<List<TripPreparationItem>> = preparationFlows.getOrPut(id) { repository.observePreparation(id).recoverObservation().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()) }
    fun luggage(id: String): StateFlow<List<TripLuggageItem>> = luggageFlows.getOrPut(id) { repository.observeLuggage(id).recoverObservation().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()) }
    fun activities(id: String): StateFlow<List<TripActivityItem>> = activityFlows.getOrPut(id) { repository.observeActivities(id).recoverObservation().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()) }
    fun catalogDecisions(id: String): StateFlow<List<TripCatalogDecisionItem>> = catalogDecisionFlows.getOrPut(id) { repository.observeCatalogDecisions(id).recoverObservation().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()) }

    fun clearOperationError() { _operationError.value = null }

    fun updateTripDashboard(block: (AppPreferences) -> AppPreferences) = viewModelScope.launch {
        try {
            settingsRepository.update(block)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudieron guardar los ajustes de viajes."
        }
    }

    fun saveTrip(id: String?, name: String, destination: String, start: String, end: String, participants: Set<String>, notes: String, onSaved: () -> Unit) = viewModelScope.launch {
        if (!saveTripMutex.tryLock()) return@launch
        _savingTrip.value = true
        try {
            val startDate = start.toLocalDateOrNull()?.toEpochDay()
            val endDate = end.toLocalDateOrNull()?.toEpochDay()
            if (repository.saveTrip(id, name, destination, startDate, endDate, participants, notes) != null) onSaved()
            else fail("No se pudo guardar el viaje. Revisa los datos introducidos.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // The operation already published a user-facing validation message.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el viaje."
        } finally {
            _savingTrip.value = false
            if (saveTripMutex.isLocked) saveTripMutex.unlock()
        }
    }
    fun deleteTrip(id: String) = operation { repository.deleteTrip(id) }
    fun addPreparation(tripId: String, name: String, category: String, catalogId: String? = null) = operation { if (!repository.savePreparation(null, tripId, name, category, catalogId = catalogId)) fail("No se pudo añadir el preparativo.") }
    fun addPreparationIfMissing(tripId: String, existing: List<TripPreparationItem>, name: String, category: String, catalogId: String? = null) { if (catalogId == null && TripPreparationRules.canAdd(existing, name) || catalogId != null && TripPreparationRules.canAddCatalog(existing, catalogId)) addPreparation(tripId, name, category, catalogId) }
    fun addLuggage(tripId: String, name: String, quantity: Int, sourceKey: String? = null) = operation { if (!repository.saveLuggage(null, tripId, name, quantity, sourceKey = sourceKey)) fail("No se pudo añadir el artículo de equipaje.") }
    fun editLuggage(item: TripLuggageItem, name: String, quantity: Int) = operation { if (!repository.saveLuggage(item.id, item.tripId, name, quantity, item.prepared, item.sourceKey)) fail("No se pudo guardar el artículo de equipaje.") }
    fun addLuggageIfMissing(tripId: String, existing: List<TripLuggageItem>, name: String, sourceKey: String? = null) { if (sourceKey != null || existing.none { it.name.equals(name, ignoreCase = true) }) addLuggage(tripId, name, 1, sourceKey) }
    fun addActivity(tripId: String, dayIndex: Int, time: String, title: String, type: String, location: String, dateEpochDay: Long? = null, endTime: String = "", notes: String = "") = operation { repository.saveActivity(null, tripId, dayIndex, time.toMinutesOrNull(), title, type, location, dateEpochDay, endTime.toMinutesOrNull(), duration(time.toMinutesOrNull(), endTime.toMinutesOrNull()), notes) }
    fun editActivity(item: TripActivityItem, time: String, endTime: String, title: String, type: String, location: String, notes: String) = operation {
        repository.saveActivity(item.id, item.tripId, item.dayIndex, time.toMinutesOrNull(), title, type, location, item.dateEpochDay, endTime.toMinutesOrNull(), duration(time.toMinutesOrNull(), endTime.toMinutesOrNull()), notes)
    }
    fun togglePreparation(item: TripPreparationItem) = operation { repository.setPreparationCompleted(item.id, !item.completed) }
    fun deletePreparation(item: TripPreparationItem) = operation { repository.deletePreparation(item.id) }
    fun toggleLuggage(item: TripLuggageItem) = operation { repository.setLuggagePrepared(item.id, !item.prepared) }
    fun deleteLuggage(item: TripLuggageItem) = operation { repository.deleteLuggage(item.id) }
    fun setCatalogDecision(tripId: String, catalogId: String, state: String) = operation { if (!repository.setCatalogDecision(tripId, catalogId, state)) fail("No se pudo actualizar el preparativo.") }
    fun deleteActivity(item: TripActivityItem) = operation { repository.deleteActivity(item.id) }

    private fun operation(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OperationRejectedException) {
            // The operation already published a user-facing validation message.
        } catch (error: Exception) {
            _operationError.value = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo completar la operación."
        }
    }

    private fun fail(message: String): Nothing {
        _operationError.value = message
        throw OperationRejectedException
    }

    private object OperationRejectedException : RuntimeException()

    private suspend fun observationFailed(error: Throwable) {
        if (error is CancellationException) throw error
        _operationError.value = "No se pudieron actualizar los datos de viajes."
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.recoverObservation() =
        ObservationRecovery.run { recover(::observationFailed) }

    private fun String.toLocalDateOrNull() = runCatching { if (isBlank()) null else LocalDate.parse(this) }.getOrNull()
    private fun String.toMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { (h, m) -> h.toIntOrNull()?.times(60)?.plus(m.toIntOrNull() ?: return@let null) }?.takeIf { it in 0..1439 }
    private fun duration(start: Int?, end: Int?): Int? = if (start == null || end == null) null else if (end >= start) end - start else (24 * 60 - start) + end
}
