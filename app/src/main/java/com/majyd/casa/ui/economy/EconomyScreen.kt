package com.majyd.casa.ui.economy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyRefundDiagnostic
import com.majyd.casa.data.model.EconomyRefundIssue
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.util.Currency
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EconomyScreen(onBack: () -> Unit, viewModel: EconomyViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var entryType by remember { mutableStateOf<EconomyMovementType?>(null) }
    var entryOrigin by remember { mutableStateOf(EconomyMovementOrigin.ORDINARY) }
    var editing by remember { mutableStateOf<EconomyMovement?>(null) }
    var refundTarget by remember { mutableStateOf<EconomyMovement?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showSavingsBreakdown by remember { mutableStateOf(false) }
    var showSavingsSettings by remember { mutableStateOf(false) }
    var savingsSettingsFromSettings by remember { mutableStateOf(false) }
    var savingsSettingsFromBreakdown by remember { mutableStateOf(false) }
    var showCategorySettings by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<EconomyMovement?>(null) }
    var showPeriodPicker by remember { mutableStateOf(false) }
    var showLiquidityHelp by remember { mutableStateOf(false) }
    var showMovements by remember { mutableStateOf(false) }
    var movementsInitialMonth by remember { mutableStateOf(YearMonth.now()) }
    var movementsFromHistory by remember { mutableStateOf(false) }
    var reviewRefundParentId by remember { mutableStateOf<String?>(null) }
    val currentFiscalYear = if (YearMonth.now().monthValue >= state.settings.fiscalStartMonth) YearMonth.now().year else YearMonth.now().year - 1
    var historyFiscalYear by rememberSaveable(state.settings.fiscalStartMonth) { mutableStateOf(currentFiscalYear) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            val nextDay = today.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()
            delay(java.time.Duration.between(java.time.Instant.now(), nextDay).toMillis().coerceAtLeast(1_000L))
        }
    }
    LaunchedEffect(selectedMonth) { viewModel.loadTarget(selectedMonth) }
    LaunchedEffect(today) { viewModel.updateCurrentDate(today) }
    if (showHistory) {
        EconomyHistoryScreen(
            state,
            viewModel,
            onBack = { showHistory = false },
            onOpenMovements = { month -> movementsInitialMonth = month; movementsFromHistory = true; showHistory = false; showMovements = true },
            selectedFiscalYear = historyFiscalYear,
            onFiscalYearChange = { historyFiscalYear = it },
        )
        return
    }
    if (showMovements) {
        EconomyMovementsScreen(
            state = state,
            viewModel = viewModel,
            initialMonth = movementsInitialMonth,
            initialRefundParentId = reviewRefundParentId,
            onBack = { showMovements = false; reviewRefundParentId = null; if (movementsFromHistory) showHistory = true; movementsFromHistory = false },
        )
        return
    }
    if (showSavingsBreakdown) {
        EconomySavingsBreakdownScreen(
            state = state,
            onBack = { showSavingsBreakdown = false },
            onSettings = { showSavingsSettings = true; savingsSettingsFromSettings = false; savingsSettingsFromBreakdown = true },
            onOpenMonth = { month -> movementsInitialMonth = month; movementsFromHistory = false; showSavingsBreakdown = false; showMovements = true },
            onReviewRefunds = { parentId -> reviewRefundParentId = parentId; movementsInitialMonth = selectedMonth; showMovements = true; showSavingsBreakdown = false },
        )
        return
    }
    if (showSavingsSettings) {
        EconomySavingsSettingsScreen(state, viewModel, onBack = {
            showSavingsSettings = false
            showSettings = savingsSettingsFromSettings
            showSavingsBreakdown = savingsSettingsFromBreakdown
            savingsSettingsFromSettings = false
            savingsSettingsFromBreakdown = false
        })
        return
    }
    if (showSettings) {
        if (showCategorySettings) {
            EconomyCategorySettingsScreen(state, viewModel, onBack = { showCategorySettings = false })
        } else {
            EconomySettingsScreen(
                state,
                viewModel,
                onBack = { showSettings = false },
                onCategories = { showCategorySettings = true },
                onSavings = { showSavingsSettings = true; savingsSettingsFromSettings = true },
            )
        }
        return
    }
    val month = selectedMonth
    val movementsLoaded = state.movementsMonth == month
    val monthMovements = if (movementsLoaded) state.movements else emptyList()
    val latestMovements = latestEconomyMovements(monthMovements)
    val totals = EconomyCalculations.totals(monthMovements)
    val income = totals.incomeCents
    val expense = totals.expenseCents
    val investment = totals.investmentCents
    val balance = totals.liquidityCents
    val extraordinaryMonthlyExpenses = state.extraordinaryMovements.asSequence()
        .filter { !it.deleted && it.origin == EconomyMovementOrigin.EXTRAORDINARY && it.refundOfMovementId == null && YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == month }
        .sumOf { it.amountCents }
    val isFutureMonth = isFutureEconomyMonth(month, YearMonth.from(today))
    val daysRemaining = month.lengthOfMonth() - today.dayOfMonth + 1
    val status = when { balance >= state.target.targetCents -> finance.income; balance >= state.target.minimumCents -> finance.minimum; balance >= 0L -> finance.warning; else -> finance.expense }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Economía", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp) }, navigationIcon = { IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") } }, actions = { IconButton(onClick = { showSettings = true }) { DomesticIcon(DomesticIcons.Settings, "Ajustes") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) },
    ) { padding ->
        EconomyBackground {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }) { DomesticIcon(DomesticIcons.ChevronLeft, "Mes anterior") }; Text(EconomyViewModel.formatMonth(month), Modifier.weight(1f, fill = false).clickable { showPeriodPicker = true }.padding(horizontal = 12.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center); IconButton(onClick = { selectedMonth = selectedMonth.plusMonths(1) }) { DomesticIcon(DomesticIcons.ChevronRight, "Mes siguiente") } } }
            item { if (isFutureMonth) EconomyFutureSummary(month) else EconomyMonthlySummary(month, balance, income, expense, investment, extraordinaryMonthlyExpenses, status, movementsLoaded) }
            item {
                EconomyAccumulatedSavingsCard(
                    state = state,
                    onBreakdown = { showSavingsBreakdown = true },
                    onConfigure = { showSavingsSettings = true; savingsSettingsFromSettings = false; savingsSettingsFromBreakdown = false },
                )
            }
            if (movementsLoaded && !isFutureMonth) {
                item { Text("Margen hasta el objetivo: ${EconomyViewModel.formatCents(balance - state.target.targetCents)}", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, color = status) }
                item { EconomyLiquidityBar(income, balance, state.target.targetCents, state.target.minimumCents, status, onHelp = { showLiquidityHelp = true }) }
            }
            if (month == YearMonth.from(today)) item { Text("Quedan $daysRemaining días para finalizar el mes", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold) }
            item { EconomyEntryButtons(
                onSelect = { entryType = it; entryOrigin = EconomyMovementOrigin.ORDINARY },
                onExtraordinary = { entryType = EconomyMovementType.EXPENSE; entryOrigin = EconomyMovementOrigin.EXTRAORDINARY },
            ) }
            item { Text("Últimos movimientos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold) }
            if (!movementsLoaded) item { Text("Cargando movimientos…", fontWeight = FontWeight.Bold) }
            else if (latestMovements.isEmpty()) item { Text("Sin movimientos este mes", fontWeight = FontWeight.Bold) }
            else items(latestMovements, key = { it.id }) { movement -> MovementRow(
                movement,
                state.categories,
                onEdit = { editing = movement },
                onDelete = { pendingDelete = movement },
                onRefund = { refundTarget = movement },
                refundDiagnostic = state.refundDiagnostics.firstOrNull { it.originalId == movement.id },
                onReviewRefunds = { parentId -> reviewRefundParentId = parentId; movementsInitialMonth = month; showMovements = true },
            ) }
            item { OutlinedButton(onClick = { movementsInitialMonth = month; movementsFromHistory = false; showMovements = true }, Modifier.fillMaxWidth()) { Text("Ver más", fontWeight = FontWeight.Bold) } }
            item { Button(onClick = { showHistory = true }, Modifier.fillMaxWidth()) { Text("Histórico y estadísticas", fontWeight = FontWeight.Bold) } }
            }
        }
    }
    state.error?.let { message -> AlertDialog(onDismissRequest = viewModel::clearError, title = { Text("Economía") }, text = { Text(message) }, confirmButton = { TextButton(onClick = viewModel::clearError) { Text("Cerrar") } }) }
    (entryType ?: editing?.type)?.let { type ->
        val refundParent = editing?.refundOfMovementId?.let { parentId -> state.extraordinaryMovements.firstOrNull { it.id == parentId } }
        if (editing?.refundOfMovementId != null) {
            if (refundParent != null) EconomyRefundDialog(
                original = refundParent,
                editing = editing,
                viewModel = viewModel,
                onDismiss = { entryType = null; editing = null },
            ) else AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text("Devolución pendiente", fontWeight = FontWeight.ExtraBold) },
                text = { Text("Se conserva esta devolución, pero todavía no está disponible su gasto original sincronizado. No se aplica al ahorro hasta recibirlo.") },
                confirmButton = { TextButton(onClick = { editing = null }) { Text("Cerrar") } },
            )
        } else EconomyMovementDialog(type, editing, month, state.categories, viewModel, origin = editing?.origin ?: entryOrigin, onDismiss = { entryType = null; editing = null })
    }
    refundTarget?.let { original -> EconomyRefundDialog(
        original = original,
        editing = null,
        viewModel = viewModel,
        onDismiss = { refundTarget = null },
    ) }
    pendingDelete?.let { movement ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminar movimiento", fontWeight = FontWeight.ExtraBold) },
            text = { Text("¿Quieres eliminar este movimiento? No volverá a aparecer después de sincronizar.") },
            confirmButton = { Button(onClick = { viewModel.deleteMovement(movement); pendingDelete = null }) { Text("Eliminar", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } },
        )
    }
    if (showPeriodPicker) EconomyPeriodPickerDialog(month, onDismiss = { showPeriodPicker = false }, onSelected = { selectedMonth = it; showPeriodPicker = false })
    if (showLiquidityHelp) EconomyLiquidityHelpDialog(onDismiss = { showLiquidityHelp = false })
}
internal fun isFutureEconomyMonth(selected: YearMonth, current: YearMonth): Boolean = selected > current

@Composable
private fun EconomyLiquidityBar(income: Long, balance: Long, target: Long, minimum: Long, status: Color, onHelp: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tones = finance
            Canvas(Modifier.weight(1f).height(42.dp)) {
                val safeIncome = income.coerceAtLeast(1L).toFloat()
                val positiveScale = (balance.coerceAtLeast(0L).toFloat() / safeIncome).coerceIn(0f, 1f)
                val negativeScale = EconomyCalculations.negativeLiquidityScale(balance)
                if (balance >= 0L) {
                    drawRoundRect(tones.track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                    drawRoundRect(status, size = androidx.compose.ui.geometry.Size(size.width * positiveScale, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                    val targetX = (target.coerceIn(0L, income).toFloat() / safeIncome) * size.width
                    val minimumX = (minimum.coerceIn(0L, income).toFloat() / safeIncome) * size.width
                    drawLine(tones.track, androidx.compose.ui.geometry.Offset(targetX, 0f), androidx.compose.ui.geometry.Offset(targetX, size.height), strokeWidth = 9f)
                    drawLine(tones.goal, androidx.compose.ui.geometry.Offset(targetX, 0f), androidx.compose.ui.geometry.Offset(targetX, size.height), strokeWidth = 4f)
                    drawLine(tones.track, androidx.compose.ui.geometry.Offset(minimumX, 0f), androidx.compose.ui.geometry.Offset(minimumX, size.height), strokeWidth = 9f)
                    drawLine(tones.minimum, androidx.compose.ui.geometry.Offset(minimumX, 0f), androidx.compose.ui.geometry.Offset(minimumX, size.height), strokeWidth = 4f)
                } else {
                    drawRoundRect(Color.Black, cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                    drawRoundRect(tones.expense, size = androidx.compose.ui.geometry.Size(size.width * negativeScale, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                }
            }
            IconButton(onClick = onHelp) { DomesticIcon(DomesticIcons.Help, "Ayuda sobre liquidez") }
        }
    }
}

@Composable
private fun EconomyMonthlySummary(
    month: YearMonth,
    balance: Long,
    income: Long,
    expense: Long,
    investment: Long,
    extraordinaryExpenses: Long,
    status: Color,
    loaded: Boolean,
) {
    Card(colors = CardDefaults.cardColors(containerColor = status.copy(alpha = 0.10f)), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(EconomyViewModel.formatMonth(month), Modifier.padding(horizontal = 18.dp), fontWeight = FontWeight.Bold)
            if (loaded) {
                Box(Modifier.fillMaxWidth()) {
                    AdaptiveMoneyText(EconomyViewModel.formatCents(balance), status)
                }
                EconomySummaryAmounts(income, expense, investment, extraordinaryExpenses, Modifier.padding(horizontal = 18.dp))
            } else {
                Text("Cargando movimientos…", Modifier.padding(horizontal = 18.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EconomyFutureSummary(month: YearMonth) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(EconomyViewModel.formatMonth(month), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            Text("Este mes todavía no ha comenzado", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun AdaptiveMoneyText(value: String, color: Color) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val availablePx = with(density) { (maxWidth - 16.dp).toPx().coerceAtLeast(1f) }
        val candidateSizes = listOf(56, 52, 48, 44, 40, 36, 32, 28, 24).map { it.sp }
        val fontSize = candidateSizes.firstOrNull { size ->
            textMeasurer.measure(value, style = TextStyle(fontSize = size, fontWeight = FontWeight.ExtraBold)).size.width <= availablePx
        } ?: 24.sp
        Text(
            value,
            Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            softWrap = true,
        )
    }
}

@Composable
private fun EconomySummaryAmounts(income: Long, expense: Long, investment: Long, extraordinaryExpenses: Long, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val compact = maxWidth < 380.dp || fontScale > 1.25f
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SummaryAmount("Ingresos", income, finance.income)
                SummaryAmount("Gastos", expense, finance.expense)
                SummaryAmount("Inversión", investment, finance.investment)
                SummaryAmount("Gastos extraordinarios", extraordinaryExpenses, finance.expense)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryAmount("Ingresos", income, finance.income, Modifier.weight(1f))
                    SummaryAmount("Gastos", expense, finance.expense, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryAmount("Inversión", investment, finance.investment, Modifier.weight(1f))
                    SummaryAmount("Gastos extraordinarios", extraordinaryExpenses, finance.expense, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SummaryAmount(label: String, amount: Long, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = color, fontWeight = FontWeight.Bold, maxLines = 2)
        Text(EconomyViewModel.formatCents(amount), color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun EconomyEntryButtons(onSelect: (EconomyMovementType) -> Unit, onExtraordinary: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val oneColumn = fontScale > 1.25f
        val twoRows = !oneColumn && maxWidth < 600.dp
        if (oneColumn) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EconomyEntryButton("Ingreso", EconomyMovementType.INCOME, onSelect)
                EconomyEntryButton("Gasto", EconomyMovementType.EXPENSE, onSelect)
                EconomyEntryButton("Inversión", EconomyMovementType.INVESTMENT, onSelect)
                Button(onClick = onExtraordinary, Modifier.fillMaxWidth()) { Text("Gasto extraordinario", fontWeight = FontWeight.Bold) }
            }
        } else if (twoRows) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EconomyEntryButton("Ingreso", EconomyMovementType.INCOME, onSelect, Modifier.weight(1f))
                    EconomyEntryButton("Gasto", EconomyMovementType.EXPENSE, onSelect, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EconomyEntryButton("Inversión", EconomyMovementType.INVESTMENT, onSelect, Modifier.weight(1f))
                    Button(onClick = onExtraordinary, Modifier.weight(1f)) { Text("Extraordinario", fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EconomyEntryButton("Ingreso", EconomyMovementType.INCOME, onSelect, Modifier.weight(1f))
                EconomyEntryButton("Gasto", EconomyMovementType.EXPENSE, onSelect, Modifier.weight(1f))
                EconomyEntryButton("Inversión", EconomyMovementType.INVESTMENT, onSelect, Modifier.weight(1f))
                Button(onClick = onExtraordinary, Modifier.weight(1f)) { Text("Extraordinario", fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun EconomyEntryButton(label: String, type: EconomyMovementType, onSelect: (EconomyMovementType) -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = { onSelect(type) }, modifier = modifier) {
        Text(label, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

internal fun economyTypeLabel(type: EconomyMovementType): String = when (type) {
    EconomyMovementType.INCOME -> "Ingresos"
    EconomyMovementType.EXPENSE -> "Gastos"
    EconomyMovementType.INVESTMENT -> "Inversiones"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EconomyPeriodPickerDialog(current: YearMonth, onDismiss: () -> Unit, onSelected: (YearMonth) -> Unit) {
    var yearText by remember(current) { mutableStateOf(current.year.toString()) }
    var month by remember(current) { mutableStateOf(current.monthValue) }
    var expanded by remember { mutableStateOf(false) }
    val year = yearText.toIntOrNull()?.takeIf { it in 1..9999 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar período", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text("Año") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = year == null, singleLine = true)
                ExposedDropdownMenuBox(expanded, { expanded = !expanded }) {
                    OutlinedTextField(java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("es", "ES")).replaceFirstChar { it.uppercase() }, {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("Mes") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                    ExposedDropdownMenu(expanded, { expanded = false }) {
                        (1..12).forEach { value -> DropdownMenuItem(text = { Text(java.time.Month.of(value).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("es", "ES")).replaceFirstChar { it.uppercase() }) }, onClick = { month = value; expanded = false }) }
                    }
                }
            }
        },
        confirmButton = { Button(enabled = year != null, onClick = { onSelected(YearMonth.of(year!!, month)) }) { Text("Aceptar", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EconomyFiltersDialog(
    categories: List<EconomyCategory>,
    movementCategoryIds: Set<String>,
    type: EconomyMovementType?,
    category: String?,
    origin: EconomyMovementOrigin?,
    onDismiss: () -> Unit,
    onApply: (EconomyMovementType?, String?, EconomyMovementOrigin?) -> Unit,
) {
    var selectedType by remember(type) { mutableStateOf(type) }
    var selectedCategory by remember(category) { mutableStateOf(category) }
    var selectedOrigin by remember(origin) { mutableStateOf(origin) }
    var categoryExpanded by remember { mutableStateOf(false) }
    val availableCategories = categories.filter { it.id in movementCategoryIds && (selectedType == null || it.type == selectedType) }
    val selectedCategoryName = categories.firstOrNull { it.id == selectedCategory }?.let { if (it.deleted) "${it.name} (archivada)" else it.name } ?: "Todas"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filtros", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tipo", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selectedType == null && selectedOrigin == null, { selectedType = null; selectedOrigin = null; selectedCategory = null }, label = { Text("Todos") })
                    EconomyMovementType.entries.forEach { value -> FilterChip(selectedType == value, { selectedType = if (selectedType == value) null else value; selectedCategory = null }, label = { Text(economyTypeLabel(value)) }) }
                }
                Text("Origen", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selectedOrigin == null, { selectedOrigin = null }, label = { Text("Todos") })
                    FilterChip(selectedOrigin == EconomyMovementOrigin.ORDINARY, { selectedOrigin = EconomyMovementOrigin.ORDINARY }, label = { Text("Ordinario") })
                    FilterChip(selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY, { selectedOrigin = EconomyMovementOrigin.EXTRAORDINARY }, label = { Text("Extraordinario") })
                }
                Text("Categoría", fontWeight = FontWeight.Bold)
                ExposedDropdownMenuBox(categoryExpanded, { categoryExpanded = !categoryExpanded }) {
                    OutlinedTextField(selectedCategoryName, {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("Categoría") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) })
                    ExposedDropdownMenu(categoryExpanded, { categoryExpanded = false }) {
                        DropdownMenuItem(text = { Text("Todas") }, onClick = { selectedCategory = null; categoryExpanded = false })
                        availableCategories.forEach { value -> DropdownMenuItem(text = { Text(if (value.deleted) "${value.name} (archivada)" else value.name) }, onClick = { selectedCategory = value.id; categoryExpanded = false }) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onApply(selectedType, selectedCategory, selectedOrigin) }) { Text("Aplicar", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { onApply(null, null, null) }) { Text("Limpiar") } },
    )
}

@Composable
private fun EconomyLiquidityHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cómo funciona la liquidez", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("La liquidez mensual es el dinero disponible que queda en el mes seleccionado.")
                Text("Se calcula así: ingresos menos gastos menos inversiones.")
                Text("El objetivo de ahorro es la cantidad que quieres conservar. El mínimo aceptable es el umbral inferior que consideras razonable.")
                Text("El margen respecto al objetivo es la liquidez del mes menos el objetivo configurado.")
                Text("Verde indica que se ha alcanzado el objetivo; amarillo, que se ha alcanzado el mínimo; naranja, que hay liquidez positiva pero por debajo del mínimo; rojo, que la liquidez es negativa.")
                Text("El fondo de la barra representa toda la escala disponible. En negativo se muestra un fondo negro y un segmento rojo que crece con el déficit.")
                Text("La escala roja negativa es visual y no lineal para evitar que déficits muy grandes saturen la barra. Por eso su longitud no representa un porcentaje de los ingresos.")
                Text("El objetivo y el mínimo se configuran desde el engranaje de ajustes. Cada mes se calcula por separado: no se arrastran saldos de meses anteriores.")
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Entendido", fontWeight = FontWeight.Bold) } },
    )
}

@Composable
internal fun MovementRow(
    movement: EconomyMovement,
    categories: List<EconomyCategory>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRefund: (() -> Unit)? = null,
    refundDiagnostic: EconomyRefundDiagnostic? = null,
    onReviewRefunds: (String) -> Unit = {},
) {
    val category = categories.firstOrNull { it.id == movement.categoryId }?.name ?: "Categoría archivada"
    val isRefund = movement.refundOfMovementId != null
    val amountColor = when {
        isRefund || movement.type == EconomyMovementType.INCOME -> finance.income
        movement.type == EconomyMovementType.INVESTMENT -> finance.investment
        else -> finance.expense
    }
    var menuExpanded by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.25f
            val details: @Composable () -> Unit = {
                Text(category, fontWeight = FontWeight.Bold)
                if (movement.concept.isNotBlank()) Text(movement.concept)
                movement.tripId?.let {
                    Text(buildString {
                        append("Viaje · ")
                        append(movement.tripNameSnapshot ?: "Viaje")
                        movement.tripServiceTitleSnapshot?.let { service -> append(" · "); append(service) }
                    }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    when {
                        isRefund -> "Devolución extraordinaria"
                        movement.origin == EconomyMovementOrigin.EXTRAORDINARY -> "Gasto extraordinario"
                        else -> economyTypeLabel(movement.type)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(EconomyViewModel.formatDate(movement.effectiveDateEpochDay ?: movement.dateEpochDay), style = MaterialTheme.typography.bodySmall)
            }
            val amount: @Composable () -> Unit = {
                Text((if (movement.type == EconomyMovementType.INCOME || isRefund) "+" else "-") + EconomyViewModel.formatCents(movement.amountCents), color = amountColor, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End)
            }
            val actions: @Composable () -> Unit = {
                Box {
                    IconButton(onClick = { menuExpanded = true }) { DomesticIcon(DomesticIcons.More, "Acciones") }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Editar") }, onClick = { menuExpanded = false; onEdit() })
                        if (!isRefund && movement.origin == EconomyMovementOrigin.EXTRAORDINARY) {
                            DropdownMenuItem(text = { Text("Registrar devolución") }, onClick = { menuExpanded = false; onRefund?.invoke() })
                        }
                        DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menuExpanded = false; onDelete() })
                    }
                }
            }
            if (compact) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { details() }
                        actions()
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { amount() }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { details() }
                    Column(horizontalAlignment = Alignment.End) { amount() }
                    actions()
                }
            }
        }
        if (refundDiagnostic?.issue == EconomyRefundIssue.OVER_REFUNDED) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Las devoluciones registradas superan en ${EconomyViewModel.formatCents(refundDiagnostic.excessCents)} el importe del gasto original. Revisa los movimientos asociados.", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Original: ${EconomyViewModel.formatCents(refundDiagnostic.originalAmountCents ?: 0L)} · Registradas: ${EconomyViewModel.formatCents(refundDiagnostic.registeredRefundCents)}", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                    Text(
                        refundDiagnostic.appliedRefundCents?.let { "Aplicado al ahorro: ${EconomyViewModel.formatCents(it)}" }
                            ?: "Ahorro acumulado no configurado; no hay importe aplicado al ahorro.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { onReviewRefunds(refundDiagnostic.originalId) }) { Text("Revisar devoluciones") }
                }
            }
        } else if (isRefund && refundDiagnostic?.issue == EconomyRefundIssue.PENDING_ORIGINAL) {
            Text("Devolución pendiente: todavía no se ha recibido su gasto original. No se aplica al ahorro.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        } else if (isRefund && refundDiagnostic?.issue in setOf(EconomyRefundIssue.ORIGINAL_NOT_VALID, EconomyRefundIssue.REFUND_BEFORE_ORIGINAL)) {
            Text("Revisa esta devolución: el gasto original ya no es válido o la fecha es anterior al gasto.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        }
    }
}

internal fun defaultExtraordinaryEffectiveDate(
    existingEffectiveDateEpochDay: Long?,
    isNewMovement: Boolean,
    selectedMonth: YearMonth,
    currentMonth: YearMonth,
    today: LocalDate,
): LocalDate? = existingEffectiveDateEpochDay?.let(LocalDate::ofEpochDay)
    ?: today.takeIf { isNewMovement && selectedMonth == currentMonth }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EconomyMovementDialog(
    type: EconomyMovementType,
    editing: EconomyMovement?,
    defaultMonth: YearMonth,
    categories: List<EconomyCategory>,
    viewModel: EconomyViewModel,
    origin: EconomyMovementOrigin = editing?.origin ?: EconomyMovementOrigin.ORDINARY,
    onDismiss: () -> Unit,
) {
    var amount by remember(editing) { mutableStateOf(editing?.let { "%.2f".format(java.util.Locale.US, it.amountCents / 100.0) } ?: "") }
    var concept by remember(editing) { mutableStateOf(editing?.concept.orEmpty()) }
    val travelCurrency = editing?.tripOriginalCurrencyCode ?: "EUR"
    var travelOriginalAmount by remember(editing) {
        mutableStateOf(editing?.tripOriginalAmountMinor?.let { formatTripSourceAmount(it, travelCurrency) }.orEmpty())
    }
    var categoryId by remember(editing) { mutableStateOf(editing?.categoryId ?: categories.firstOrNull { it.type == type }?.id.orEmpty()) }
    var selectedMonth by remember(editing, defaultMonth) { mutableStateOf(editing?.let { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) } ?: defaultMonth) }
    var selectedDate by remember(editing, defaultMonth) { mutableStateOf(defaultExtraordinaryEffectiveDate(editing?.effectiveDateEpochDay, editing == null, defaultMonth, YearMonth.now(), LocalDate.now())) }
    var selectedOrigin by remember(editing, origin) { mutableStateOf(editing?.origin ?: origin) }
    var yearText by remember(editing, defaultMonth) { mutableStateOf(selectedMonth.year.toString()) }
    var expanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val options = categories.filter { it.type == type && !it.deleted }
    val enteredYear = EconomyViewModel.parseAccountingYear(yearText)
    val yearError = when {
        yearText.isBlank() -> "Introduce el año contable."
        enteredYear == null -> "Introduce un año entre 1 y 9999."
        else -> null
    }
    val selectedYear = enteredYear ?: selectedMonth.year
    val monthOptions = (1..12).map { YearMonth.of(selectedYear, it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(
            when {
                type == EconomyMovementType.INCOME -> if (editing == null) "Nuevo ingreso" else "Editar ingreso"
                type == EconomyMovementType.INVESTMENT -> if (editing == null) "Nueva inversión" else "Editar inversión"
                selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY -> if (editing == null) "Nuevo gasto extraordinario" else "Editar gasto extraordinario"
                else -> if (editing == null) "Nuevo gasto" else "Editar gasto"
            },
            fontWeight = FontWeight.ExtraBold,
        ) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(amount, { value -> amount = value; if (editing?.tripId != null && travelCurrency == "EUR") travelOriginalAmount = value }, Modifier.fillMaxWidth(), label = { Text("Importe (€)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                if (type == EconomyMovementType.EXPENSE) {
                    OutlinedTextField(
                        value = concept,
                        onValueChange = { concept = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Concepto (opcional)") },
                        singleLine = true,
                    )
                }
                if (editing?.tripId != null) {
                    Text("Gasto vinculado a ${editing.tripNameSnapshot ?: "un viaje"}. Se conserva como extraordinario.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        travelOriginalAmount,
                        { travelOriginalAmount = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("Importe original (${travelCurrency})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                } else if (type == EconomyMovementType.EXPENSE && editing?.refundOfMovementId == null) {
                    Text("Origen del gasto", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selectedOrigin == EconomyMovementOrigin.ORDINARY, { selectedOrigin = EconomyMovementOrigin.ORDINARY }, label = { Text("Ordinario") })
                    FilterChip(selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY, {
                        selectedOrigin = EconomyMovementOrigin.EXTRAORDINARY
                        selectedDate = defaultExtraordinaryEffectiveDate(editing?.effectiveDateEpochDay, editing == null, defaultMonth, YearMonth.now(), LocalDate.now())
                    }, label = { Text("Extraordinario") })
                    }
                    if (selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY) {
                        Text("Se descontará del ahorro acumulado, no del balance mensual ordinario.")
                    }
                }
                ExposedDropdownMenuBox(expanded, { expanded = !expanded }) {
                    OutlinedTextField(
                        options.firstOrNull { it.id == categoryId }?.name.orEmpty(),
                        {},
                        Modifier.menuAnchor().fillMaxWidth(),
                        readOnly = true,
                        label = { Text("Categoría") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    )
                    ExposedDropdownMenu(expanded, { expanded = false }) {
                        options.forEach { category ->
                            DropdownMenuItem(text = { Text(category.name) }, onClick = { categoryId = category.id; expanded = false })
                        }
                    }
                }
                if (type == EconomyMovementType.EXPENSE && selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY) {
                    OutlinedButton(onClick = { showDatePicker = true }, Modifier.fillMaxWidth()) {
                        Text(selectedDate?.let { "Fecha efectiva: ${EconomyViewModel.formatDate(it.toEpochDay())}" } ?: "Elegir fecha efectiva")
                    }
                } else {
                    OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text("Año contable") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = yearError != null, supportingText = { yearError?.let { Text(it) } }, singleLine = true)
                    ExposedDropdownMenuBox(monthExpanded, { monthExpanded = !monthExpanded }) {
                        OutlinedTextField(
                            EconomyViewModel.formatMonth(selectedMonth),
                            {},
                            Modifier.menuAnchor().fillMaxWidth(),
                            readOnly = true,
                            label = { Text("Mes contable") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(monthExpanded) },
                        )
                        ExposedDropdownMenu(monthExpanded, { monthExpanded = false }) {
                            monthOptions.forEach { monthOption ->
                                DropdownMenuItem(
                                    text = { Text(EconomyViewModel.formatMonth(monthOption)) },
                                    onClick = { selectedMonth = monthOption; monthExpanded = false },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = yearError == null && (selectedOrigin != EconomyMovementOrigin.EXTRAORDINARY || selectedDate != null), onClick = {
                val date = if (type == EconomyMovementType.EXPENSE && selectedOrigin == EconomyMovementOrigin.EXTRAORDINARY) {
                    checkNotNull(selectedDate)
                } else selectedMonth.withYear(selectedYear).atDay(1)
                viewModel.saveMovement(
                    editing?.id, type, amount, categoryId, date, selectedOrigin, concept = concept,
                    travelOriginalAmountText = travelOriginalAmount.takeIf { editing?.tripId != null },
                    travelOriginalCurrencyCode = travelCurrency.takeIf { editing?.tripId != null },
                    onSaved = onDismiss,
                )
            }) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (showDatePicker) DomesticDatePickerDialog(
        initialDateEpochDay = selectedDate?.toEpochDay() ?: defaultMonth.atDay(1).toEpochDay(),
        onDateSelected = { selectedDate = LocalDate.ofEpochDay(it) },
        onDismiss = { showDatePicker = false },
    )
}

@Composable
internal fun EconomyRefundDialog(
    original: EconomyMovement,
    editing: EconomyMovement?,
    viewModel: EconomyViewModel,
    onDismiss: () -> Unit,
) {
    var amount by remember(editing) {
        mutableStateOf(editing?.let { EconomyViewModel.formatCentsInput(it.amountCents) } ?: "")
    }
    var effectiveDate by remember(editing) {
        mutableStateOf(editing?.let { LocalDate.ofEpochDay(it.effectiveDateEpochDay ?: it.dateEpochDay) } ?: LocalDate.now())
    }
    val isTravelRefund = original.tripId != null
    val sourceCurrency = original.tripOriginalCurrencyCode ?: "EUR"
    var sourceAmount by remember(editing) {
        mutableStateOf(editing?.tripOriginalAmountMinor?.let { formatTripSourceAmount(it, sourceCurrency) } ?: if (sourceCurrency == "EUR") amount else "")
    }
    var showDatePicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Registrar devolución" else "Editar devolución", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Devolución de ${EconomyViewModel.formatCents(original.amountCents)}. Aumentará el ahorro acumulado, sin contar como ingreso ordinario.")
                OutlinedTextField(
                    amount,
                    { amount = it; if (isTravelRefund && sourceCurrency == "EUR") sourceAmount = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Importe devuelto (€)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                if (isTravelRefund && sourceCurrency != "EUR") {
                    Text("Este gasto es un registro histórico en $sourceCurrency. El importe que se devuelve en Economía se introduce en euros; el dato histórico se conserva por separado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        sourceAmount,
                        { sourceAmount = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("Importe devuelto en $sourceCurrency") },
                        supportingText = { Text("El equivalente EUR anterior es obligatorio en el campo del importe devuelto.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                }
                OutlinedButton(onClick = { showDatePicker = true }, Modifier.fillMaxWidth()) {
                    Text("Fecha efectiva: ${EconomyViewModel.formatDate(effectiveDate.toEpochDay())}")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                viewModel.saveMovement(
                    id = editing?.id,
                    type = EconomyMovementType.EXPENSE,
                    amountText = amount,
                    categoryId = original.categoryId,
                    date = effectiveDate,
                    origin = EconomyMovementOrigin.EXTRAORDINARY,
                    refundOfMovementId = original.id,
                    concept = original.concept,
                    travelOriginalAmountText = sourceAmount.takeIf { isTravelRefund },
                    travelOriginalCurrencyCode = sourceCurrency.takeIf { isTravelRefund },
                    onSaved = onDismiss,
                )
            }) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (showDatePicker) DomesticDatePickerDialog(
        initialDateEpochDay = effectiveDate.toEpochDay(),
        minDateEpochDay = original.effectiveDateEpochDay ?: original.dateEpochDay,
        onDateSelected = { effectiveDate = LocalDate.ofEpochDay(it) },
        onDismiss = { showDatePicker = false },
    )
}

private fun formatTripSourceAmount(minor: Long, currencyCode: String): String = runCatching {
    val scale = Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)
    BigDecimal.valueOf(minor, scale).stripTrailingZeros().toPlainString()
}.getOrDefault(minor.toString())
