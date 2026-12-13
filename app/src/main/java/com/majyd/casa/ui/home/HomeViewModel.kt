package com.majyd.casa.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.DishCollection
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.MealSlot
import com.majyd.casa.data.model.WeeklyMenuItem
import com.majyd.casa.data.repository.CalendarRepository
import com.majyd.casa.data.repository.DishRepository
import com.majyd.casa.data.repository.EconomyRepository
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.SettingsRepository
import com.majyd.casa.data.repository.ShoppingRepository
import com.majyd.casa.data.repository.TaskRepository
import com.majyd.casa.data.repository.WeeklyMenuRepository
import com.majyd.casa.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class HomeMenuSlot(val title: String, val imageBase64: String? = null)

data class HomeEconomyState(
    val month: YearMonth = YearMonth.now(),
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val balanceCents: Long = 0L,
    val targetCents: Long = 0L,
)

internal data class HomeMenuForDay(val lunch: HomeMenuSlot?, val dinner: HomeMenuSlot?)

internal fun buildHomeMenu(
    date: LocalDate,
    items: List<WeeklyMenuItem>,
    dishImages: Map<String, String?>,
): HomeMenuForDay {
    val active = items.filter { !it.deleted && it.dayOfWeek == date.dayOfWeek.value }
    fun slot(mealSlot: MealSlot): HomeMenuSlot? = active.firstOrNull { it.mealSlot == mealSlot }?.let { item ->
        HomeMenuSlot(item.title, item.dishId?.let(dishImages::get))
    }
    return HomeMenuForDay(slot(MealSlot.LUNCH), slot(MealSlot.DINNER))
}

internal fun buildHomeEconomy(month: YearMonth, movements: Iterable<com.majyd.casa.data.model.EconomyMovement>, targetCents: Long): HomeEconomyState {
    val totals = EconomyCalculations.totals(movements)
    return HomeEconomyState(month, totals.incomeCents, totals.expenseCents, totals.liquidityCents, targetCents)
}

data class HomeSummaryState(
    val today: LocalDate = LocalDate.now(),
    val pendingShopping: Int = 0,
    val pendingTasks: Int = 0,
    val upcomingEvents: Int = 0,
    val lunch: HomeMenuSlot? = null,
    val dinner: HomeMenuSlot? = null,
    val economy: HomeEconomyState = HomeEconomyState(),
    val lastSyncAt: Long? = null,
    val syncMessage: String? = null,
    val syncError: String? = null,
    val people: List<String> = emptyList(),
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel @Inject constructor(
    shoppingRepository: ShoppingRepository,
    taskRepository: TaskRepository,
    calendarRepository: CalendarRepository,
    weeklyMenuRepository: WeeklyMenuRepository,
    dishRepository: DishRepository,
    economyRepository: EconomyRepository,
    settingsRepository: SettingsRepository,
    householdRepository: HouseholdRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {
    private val today = currentDateFlow()

    private val pendingShopping = shoppingRepository.observeLists().map { lists -> lists.filterNot { it.deleted } }
        .flatMapLatest { lists ->
            if (lists.isEmpty()) kotlinx.coroutines.flow.flowOf(0)
            else combine(lists.map { shoppingRepository.observeProducts(it.id) }) { products ->
                products.sumOf { list -> list.count { product -> !product.deleted && !product.purchased } }
            }
        }
    private val pendingTasks = taskRepository.observeTasks().map { tasks -> tasks.count { !it.deleted && !it.completed } }
    private val upcomingEvents = calendarRepository.observeEvents().map { events ->
        val today = LocalDate.now()
        val lastDate = today.plusDays(30)
        events.count { event ->
            if (event.deleted) false
            else {
                val eventDate = Instant.ofEpochMilli(event.startAt).atZone(ZoneId.systemDefault()).toLocalDate()
                eventDate in today..lastDate
            }
        }
    }
    private val menu = combine(today, weeklyMenuRepository.observeItems(), dishRepository.observeDishes(DishCollection.MENU)) { date, items, dishes ->
        buildHomeMenu(date, items, dishes.associate { it.id to it.imageBase64 })
    }
    private val economy = today.flatMapLatest { date ->
        val month = YearMonth.from(date)
        combine(economyRepository.observeMovements(month), economyRepository.observeSettings()) { movements, settings ->
            buildHomeEconomy(month, movements, settings.targetCents)
        }
    }
    private val preferences = settingsRepository.preferences
    private val people = householdRepository.observeState().map { state -> state.people.map { it.name } }

    val state: StateFlow<HomeSummaryState> = combine(
        listOf(today, pendingShopping, pendingTasks, upcomingEvents, menu, economy, preferences, people),
    ) { values ->
        val date = values[0] as LocalDate
        val shopping = values[1] as Int
        val tasks = values[2] as Int
        val events = values[3] as Int
        val menuForDay = values[4] as HomeMenuForDay
        val economyState = values[5] as HomeEconomyState
        val prefs = values[6] as com.majyd.casa.data.model.AppPreferences
        @Suppress("UNCHECKED_CAST")
        val householdPeople = values[7] as? List<String> ?: emptyList()
        HomeSummaryState(
            today = date,
            pendingShopping = shopping,
            pendingTasks = tasks,
            upcomingEvents = events,
            lunch = menuForDay.lunch,
            dinner = menuForDay.dinner,
            economy = economyState,
            lastSyncAt = prefs.lastManualSyncAt ?: prefs.lastSyncAt,
            syncMessage = prefs.lastManualMessage,
            syncError = prefs.lastManualError,
            people = householdPeople,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeSummaryState())

    fun synchronizeNow() = syncCoordinator.syncNow(viewModelScope)

}

private fun currentDateFlow(): Flow<LocalDate> = flow {
    while (true) {
        emit(LocalDate.now())
        delay(60_000L)
    }
}
