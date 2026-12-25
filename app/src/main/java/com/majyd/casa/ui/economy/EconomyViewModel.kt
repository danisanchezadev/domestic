package com.majyd.casa.ui.economy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMonthlyBalance
import com.majyd.casa.data.model.EconomyMonthlyTarget
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyRefundDiagnostic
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
import kotlinx.coroutines.sync.Mutex

data class EconomyUiState(
    val categories: List<EconomyCategory> = emptyList(),
    val movements: List<EconomyMovement> = emptyList(),
    val movementsMonth: YearMonth? = null,
    val historyMovements: List<EconomyMovement> = emptyList(),
    val historyRange: Pair<YearMonth, YearMonth>? = null,
    val historyMonthMovements: List<EconomyMovement> = emptyList(),
    val allHistoryMovements: List<EconomyMovement> = emptyList(),
    val extraordinaryMovements: List<EconomyMovement> = emptyList(),
    val refundDiagnostics: List<EconomyRefundDiagnostic> = emptyList(),
    val target: EconomyMonthlyTarget = EconomyMonthlyTarget(YearMonth.now().toString(), 0, 0),
    val settings: EconomySettings = EconomySettings(),
    val savings: EconomySavingsState? = null,
    val error: String? = null,
)

data class EconomySavingsState(
    val referenceMonth: YearMonth,
    val initialCents: Long,
    val currentDate: LocalDate,
    val monthlyBalances: Map<YearMonth, EconomyMonthlyBalance>,
    val extraordinaryMovements: List<EconomyMovement>,
    val extraordinaryContributions: Map<String, Long>,
    val accumulatedCents: Long,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EconomyViewModel @Inject constructor(private val repository: EconomyRepository) : ViewModel() {
    private val movementWriteMutex = Mutex()
    private val error = MutableStateFlow<String?>(null)
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val historyRange = MutableStateFlow<Pair<YearMonth, YearMonth>?>(null)
    private val historyMonth = MutableStateFlow(YearMonth.now())
    private val allHistoryRequested = MutableStateFlow(false)
    private val categories = repository.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val movements = selectedMonth.flatMapLatest { month -> repository.observeMovements(month).map { month to it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val settings = repository.observeSettings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EconomySettings())
    private val accumulationDate = MutableStateFlow(LocalDate.now())
    private val extraordinaryMovements = repository.observeExtraordinaryMovementGraph()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val savings = combine(settings, accumulationDate) { config, currentDate -> config to currentDate }
        .distinctUntilChanged()
        .flatMapLatest { (config, currentDate) ->
            val reference = config.savingsStartMonth
            if (reference == null) {
                flowOf(null)
            } else {
                val currentMonth = YearMonth.from(currentDate)
                val monthlyBalances = if (reference < currentMonth) {
                    repository.observeMonthlyBalances(reference, currentMonth.minusMonths(1))
                } else flowOf(emptyList())
                combine(monthlyBalances, extraordinaryMovements) { balances, extraordinary ->
                    val contributions = EconomyCalculations.extraordinaryContributions(extraordinary, reference, currentDate)
                    EconomySavingsState(
                        reference, config.initialSavingsCents, currentDate, balances.associateBy { it.month }, extraordinary,
                        contributions,
                        EconomyCalculations.accumulatedSavings(
                            config.initialSavingsCents, reference, currentMonth, balances, contributions,
                        ),
                    )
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
    private val historyState = combine(baseUiState, allHistoryMovements, extraordinaryMovements) { state, all, extraordinary ->
        state.copy(allHistoryMovements = all, extraordinaryMovements = extraordinary)
    }
    private val stateWithSavings = combine(historyState, savings, extraordinaryMovements) { state, savingsState, extraordinary ->
        state.copy(
            savings = savingsState,
            extraordinaryMovements = extraordinary,
            refundDiagnostics = EconomyCalculations.refundDiagnostics(extraordinary, savingsState?.extraordinaryContributions),
        )
    }
    val uiState: StateFlow<EconomyUiState> = combine(stateWithSavings, error) { state, message -> state.copy(error = message) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EconomyUiState())

    init {
        viewModelScope.launch {
            repository.ensureDefaults()
            repository.getSettings()
        }
    }

    fun clearError() { error.value = null }
    fun updateCurrentMonth(month: YearMonth) {
        accumulationDate.value = month.atDay(minOf(accumulationDate.value.dayOfMonth, month.lengthOfMonth()))
    }
    fun updateCurrentDate(date: LocalDate) { accumulationDate.value = date }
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

    fun saveMovement(
        id: String?,
        type: EconomyMovementType,
        amountText: String,
        categoryId: String,
        date: LocalDate = LocalDate.now(),
        origin: EconomyMovementOrigin = EconomyMovementOrigin.ORDINARY,
        refundOfMovementId: String? = null,
        concept: String = "",
        travelOriginalAmountText: String? = null,
        travelOriginalCurrencyCode: String? = null,
        onSaved: () -> Unit = {},
    ) = viewModelScope.launch {
        if (!movementWriteMutex.tryLock()) return@launch
        try {
            val cents = parseCents(amountText)
            if (cents == null || cents <= 0) { error.value = "Introduce un importe válido mayor que cero."; return@launch }
            val travelOriginalAmount = travelOriginalAmountText?.let { parseCurrencyMinor(it, travelOriginalCurrencyCode ?: "EUR") }
            if (travelOriginalAmountText != null && (travelOriginalAmount == null || travelOriginalAmount <= 0L)) {
                error.value = "Introduce el importe original devuelto en la moneda del viaje."
                return@launch
            }
            if (repository.saveMovement(id, type, cents, categoryId, date.toEpochDay(), origin, refundOfMovementId, concept, travelOriginalAmount, travelOriginalCurrencyCode) == null) {
                error.value = when {
                    refundOfMovementId != null -> "La devolución debe corresponder a un gasto extraordinario activo, tener una fecha posterior y no superar el importe pendiente de devolver."
                    origin == EconomyMovementOrigin.ORDINARY && id != null -> "No se puede cambiar el origen o la fecha: revisa las devoluciones registradas para este gasto."
                    else -> "Selecciona una categoría válida y comprueba el origen y el importe del movimiento."
                }
                return@launch
            }
            error.value = null
            onSaved()
        } finally {
            movementWriteMutex.unlock()
        }
    }

    fun deleteMovement(movement: EconomyMovement) = viewModelScope.launch {
        if (repository.deleteMovement(movement.id) == null) {
            val hasActiveRefunds = movement.refundOfMovementId == null && uiState.value.extraordinaryMovements.any { !it.deleted && it.refundOfMovementId == movement.id }
            error.value = if (hasActiveRefunds) {
                "No se puede eliminar este gasto mientras tenga devoluciones registradas. Elimina o corrige explícitamente las devoluciones primero."
            } else "No se pudo eliminar el movimiento."
        } else error.value = null
    }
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
        private fun parseCurrencyMinor(value: String, currencyCode: String): Long? = runCatching {
            val scale = java.util.Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)
            java.math.BigDecimal(value.trim().replace(',', '.')).setScale(scale, java.math.RoundingMode.UNNECESSARY).movePointRight(scale).longValueExact()
        }.getOrNull()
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
