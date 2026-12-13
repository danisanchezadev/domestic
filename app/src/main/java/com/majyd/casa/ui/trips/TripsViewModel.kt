package com.majyd.casa.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.TripRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val repository: TripRepository,
    householdRepository: HouseholdRepository,
) : ViewModel() {
    val trips: StateFlow<List<TripItem>> = repository.observeTrips().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val household: StateFlow<HouseholdState> = householdRepository.observeState().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdState())

    fun preparation(id: String): StateFlow<List<TripPreparationItem>> = repository.observePreparation(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun luggage(id: String): StateFlow<List<TripLuggageItem>> = repository.observeLuggage(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun activities(id: String): StateFlow<List<TripActivityItem>> = repository.observeActivities(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveTrip(id: String?, name: String, destination: String, start: String, end: String, participants: Set<String>, notes: String, onSaved: () -> Unit) = viewModelScope.launch {
        val startDate = start.toLocalDateOrNull()?.toEpochDay()
        val endDate = end.toLocalDateOrNull()?.toEpochDay()
        if (repository.saveTrip(id, name, destination, startDate, endDate, participants, notes) != null) onSaved()
    }
    fun deleteTrip(id: String) = viewModelScope.launch { repository.deleteTrip(id) }
    fun addPreparation(tripId: String, name: String, category: String) = viewModelScope.launch { repository.savePreparation(null, tripId, name, category) }
    fun addPreparationIfMissing(tripId: String, existing: List<TripPreparationItem>, name: String, category: String) { if (TripPreparationRules.canAdd(existing, name)) addPreparation(tripId, name, category) }
    fun addLuggage(tripId: String, name: String, quantity: Int) = viewModelScope.launch { repository.saveLuggage(null, tripId, name, quantity) }
    fun addLuggageIfMissing(tripId: String, existing: List<TripLuggageItem>, name: String) { if (existing.none { it.name.equals(name, ignoreCase = true) }) addLuggage(tripId, name, 1) }
    fun addActivity(tripId: String, dayIndex: Int, time: String, title: String, type: String, location: String) = viewModelScope.launch { repository.saveActivity(null, tripId, dayIndex, time.toMinutesOrNull(), title, type, location) }
    fun togglePreparation(item: TripPreparationItem) = viewModelScope.launch { repository.setPreparationCompleted(item.id, !item.completed) }
    fun toggleLuggage(item: TripLuggageItem) = viewModelScope.launch { repository.setLuggagePrepared(item.id, !item.prepared) }

    private fun String.toLocalDateOrNull() = runCatching { if (isBlank()) null else LocalDate.parse(this) }.getOrNull()
    private fun String.toMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { (h, m) -> h.toIntOrNull()?.times(60)?.plus(m.toIntOrNull() ?: return@let null) }?.takeIf { it in 0..1439 }
}
