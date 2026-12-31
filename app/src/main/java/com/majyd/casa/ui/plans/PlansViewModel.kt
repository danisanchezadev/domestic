package com.majyd.casa.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlansState(val plans: List<PlanItem> = emptyList(), val household: HouseholdState = HouseholdState(), val activities: List<PlanActivityItem> = emptyList(), val preparation: List<PlanPreparationItem> = emptyList())

@HiltViewModel
class PlansViewModel @Inject constructor(private val plans: PlanRepository, household: HouseholdRepository) : ViewModel() {
    val state: StateFlow<PlansState> = combine(plans.observePlans(), household.observeState()) { items, people -> PlansState(items, people) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlansState())
    fun save(plan: PlanItem?, name: String, date: Long, people: Set<String>, departure: Int?, agenda: Boolean, done: () -> Unit) = viewModelScope.launch { if (plans.savePlan(plan,name,date,people,departure,agenda) != null) done() }
    fun delete(id: String, done: () -> Unit) = viewModelScope.launch { if (plans.deletePlan(id)) done() }
    fun activities(id: String) = plans.observeActivities(id)
    fun preparation(id: String) = plans.observePreparation(id)
    fun addActivity(plan: String, title: String, start: Int?, end: Int?) = viewModelScope.launch { plans.saveActivity(null,plan,title,"OTHER",start,end,"",null,null,"") }
    fun toggleActivity(item: PlanActivityItem) = viewModelScope.launch { plans.toggleActivity(item) }
    fun removeActivity(id: String) = viewModelScope.launch { plans.deleteActivity(id) }
    fun addPreparation(plan: String, name: String) = viewModelScope.launch { plans.savePreparation(null,plan,name) }
    fun togglePreparation(item: PlanPreparationItem) = viewModelScope.launch { plans.togglePreparation(item) }
    fun removePreparation(id: String) = viewModelScope.launch { plans.deletePreparation(id) }
}
