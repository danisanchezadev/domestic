package com.majyd.casa.ui.economy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMonthlyBalance
import com.majyd.casa.data.model.EconomyMonthlyTarget
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomySettings
import com.majyd.casa.data.repository.EconomyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EconomyUiState(
    val categories: List<EconomyCategory> = emptyList(),
    val movements: List<EconomyMovement> = emptyList(),
    val movementsMonth: YearMonth? = null,
    val historyMovements: List<EconomyMovement> = emptyList(),
    val historyRange: Pair<YearMonth, YearMonth>? = null,
    val historyMonthMovements: List<EconomyMovement> = emptyList(),
    val allHistoryMovements: List<EconomyMovement> = emptyList(),
    val target: EconomyMonthlyTarget = EconomyMonthlyTarget(YearMonth.now().toString(), 0, 0),
    val settings: EconomySettings = EconomySettings(),
    val savings: EconomySavingsState? = null,
    val error: String? = null,
)

data class EconomySavingsState(
    val referenceMonth: YearMonth,
    val initialCents: Long,
    val currentMonth: YearMonth,
    val monthlyBalances: Map<YearMonth, EconomyMonthlyBalance>,
) {
    val accumulatedCents: Long
        get() = EconomyCalculations.accumulatedSavings(initialCents, referenceMonth, currentMonth, monthlyBalances.values)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EconomyViewModel @Inject constructor(private val repository: EconomyRepository) : ViewModel() {
    private val error = MutableStateFlow<String?>(null)
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val historyRange = MutableStateFlow<Pair<YearMonth, YearMonth>?>(null)
    private val historyMonth = MutableStateFlow(YearMonth.now())
    private val allHistoryRequested = MutableStateFlow(false)
    private val categories = repository.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val movements = selectedMonth.flatMapLatest { month -> repository.observeMovements(month).map { month to it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val settings = repository.observeSettings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EconomySettings())
    private val accumulationMonth = MutableStateFlow(YearMonth.now())
    private val savings = combine(settings, accumulationMonth) { config, currentMonth -> config to currentMonth }
        .distinctUntilChanged()
        .flatMapLatest { (config, currentMonth) ->
            val reference = config.savingsStartMonth
            if (reference == null || reference >= currentMonth) {
                flowOf(reference?.let { EconomySavingsState(it, config.initialSavingsCents, currentMonth, emptyMap()) })
            } else {
                repository.observeMonthlyBalances(reference, currentMonth.minusMonths(1)).map { balances ->
                    EconomySavingsState(reference, config.initialSavingsCents, currentMonth, balances.associateBy { it.month })
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val target = combine(settings, selectedMonth) { config, month -> EconomyMonthlyTarget(month.toString(), config.targetCents, config.minimumCents) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EconomyMonthlyTarget(YearMonth.now().toString(), 0, 0))
    private val historyMovements = historyRange.flatMapLatest { range ->
        range?.let { selectedRange -> repository.observeMovementsBetween(selectedRange.first, selectedRange.second).map { selectedRange to it } }
            ?: flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val historyMonthMovements = historyMonth.flatMapLatest { repository.observeMovements(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val allHistoryMovements = allHistoryRequested.flatMapLatest { requested ->
        if (requested) repository.observeAllMovements() else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val baseDataState = combine(categories, movements, historyMovements, historyMonthMovements) { cats, movementResult, historyResult, historyMonthValues ->
        EconomyUiState(
            categories = cats,
            movements = movementResult?.second.orEmpty(),
            movementsMonth = movementResult?.first,
            historyMovements = historyResult?.second.orEmpty(),
            historyRange = historyResult?.first,
            historyMonthMovements = historyMonthValues,
        )
    }
    private val baseTargetState = combine(baseDataState, target) { state, goal -> state.copy(target = goal) }
    private val baseUiState = combine(baseTargetState, settings) { state, config -> state.copy(settings = config) }
    private val historyState = combine(baseUiState, allHistoryMovements) { state, all -> state.copy(allHistoryMovements = all) }
    private val stateWithSavings = combine(historyState, savings) { state, savingsState -> state.copy(savings = savingsState) }
    val uiState: StateFlow<EconomyUiState> = combine(stateWithSavings, error) { state, message -> state.copy(error = message) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EconomyUiState())

    init {
        viewModelScope.launch {
            repository.ensureDefaults()
            repository.getSettings()
        }
    }

    fun clearError() { error.value = null }
    fun updateCurrentMonth(month: YearMonth) { accumulationMonth.value = month }
    fun loadTarget(month: YearMonth) { selectedMonth.value = month }
    fun loadHistory() { loadHistory(YearMonth.now().minusMonths(11), YearMonth.now()) }
    fun loadHistory(start: YearMonth, end: YearMonth) { historyRange.value = start to end }
    fun loadHistoryMonth(month: YearMonth) { historyMonth.value = month }
    fun loadAllHistory() { allHistoryRequested.value = true }
    fun saveSettings(startMonth: Int) = viewModelScope.launch { repository.saveSettings(settings.value.copy(fiscalStartMonth = startMonth.coerceIn(1, 12))) }

    fun saveConfiguration(startMonth: Int, targetText: String, minimumText: String) = viewModelScope.launch {
        val targetCents = parseCents(targetText)
        val minimumCents = parseCents(minimumText)
        if (targetCents == null || minimumCents == null || targetCents < 0 || minimumCents < 0 || minimumCents > targetCents) {
            error.value = "El mínimo debe ser igual o menor que el objetivo."
            return@launch
        }
        repository.saveSettings(settings.value.copy(fiscalStartMonth = startMonth.coerceIn(1, 12), targetCents = targetCents, minimumCents = minimumCents))
        error.value = null
    }

    fun saveSavingsConfiguration(initialText: String, month: Int, yearText: String, onSaved: () -> Unit = {}) = viewModelScope.launch {
        val initialCents = parseCents(initialText)
        val year = parseAccountingYear(yearText)
        val reference = if (year != null && month in 1..12) runCatching { YearMonth.of(year, month) }.getOrNull() else null
        if (initialCents == null || reference == null) {
            error.value = "Introduce un saldo válido y un mes y año de referencia válidos."
            return@launch
        }
        repository.saveSavingsConfiguration(initialCents, reference)
        error.value = null
        onSaved()
    }

    fun saveMovement(id: String?, type: EconomyMovementType, amountText: String, categoryId: String, date: LocalDate = LocalDate.now(), onSaved: () -> Unit = {}) = viewModelScope.launch {
        val cents = parseCents(amountText)
        if (cents == null || cents <= 0) { error.value = "Introduce un importe válido mayor que cero."; return@launch }
        if (repository.saveMovement(id, type, cents, categoryId, date.toEpochDay()) == null) { error.value = "Selecciona una categoría válida."; return@launch }
        error.value = null
        onSaved()
    }

    fun deleteMovement(movement: EconomyMovement) = viewModelScope.launch { repository.deleteMovement(movement.id) }
    fun saveCategory(id: String?, type: EconomyMovementType, name: String) = viewModelScope.launch { if (repository.saveCategory(id, type, name) == null) error.value = "La categoría está vacía o ya existe." }
    fun archiveCategory(category: EconomyCategory) = viewModelScope.launch { repository.archiveCategory(category.id) }

    fun saveTarget(targetText: String, minimumText: String, month: YearMonth = YearMonth.now(), onSaved: () -> Unit = {}) = viewModelScope.launch {
        val targetCents = parseCents(targetText)
        val minimumCents = parseCents(minimumText)
        if (targetCents == null || minimumCents == null || targetCents < 0 || minimumCents < 0 || minimumCents > targetCents) {
            error.value = "El mínimo debe ser igual o menor que el objetivo."
            return@launch
        }
        repository.saveTarget(month.toString(), targetCents, minimumCents) ?: return@launch
        error.value = null
        onSaved()
    }

    companion object {
        fun parseCents(value: String): Long? {
            val normalized = value.trim().replace("€", "").replace(" ", "")
            if (normalized.isBlank()) return null
            val spanish = normalized.matches(Regex("[+-]?\\d{1,3}(?:\\.\\d{3})*(?:,\\d{1,2})?"))
            val plain = normalized.matches(Regex("[+-]?\\d+(?:[.,]\\d{1,2})?"))
            if (!spanish && !plain) return null
            val decimal = when {
                normalized.contains(',') -> normalized.replace(".", "").replace(',', '.')
                normalized.matches(Regex("[+-]?\\d{1,3}(?:\\.\\d{3})+")) -> normalized.replace(".", "")
                else -> normalized
            }
            return decimal.toBigDecimalOrNull()?.movePointRight(2)?.longValueExactOrNull()
        }

        fun parseAccountingYear(value: String): Int? = value.trim().toIntOrNull()?.takeIf { it in 1..9999 }

        fun formatCents(cents: Long): String = "%.2f €".format(Locale("es", "ES"), cents / 100.0)
        fun formatCentsInput(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()
        fun formatDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        fun formatMonth(month: YearMonth): String = month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale("es", "ES"))
            .replaceFirstChar { it.uppercase(Locale("es", "ES")) } + " " + month.year
    }
}

private fun String.toBigDecimalOrNull(): BigDecimal? = runCatching { BigDecimal(this) }.getOrNull()
private fun BigDecimal.longValueExactOrNull(): Long? = runCatching { longValueExact() }.getOrNull()
