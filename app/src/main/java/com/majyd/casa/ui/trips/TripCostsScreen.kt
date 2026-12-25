package com.majyd.casa.ui.trips

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripAdditionalExpenseItem
import com.majyd.casa.data.model.TripCostCalculations
import com.majyd.casa.data.model.TripCurrencyCostSummary
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceType
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

@Composable
internal fun TripCostsScreen(
    trip: TripItem,
    colorTheme: ColorTheme,
    viewModel: TripsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenService: (String) -> Unit,
) {
    var loadRevision by remember(trip.id) { mutableStateOf(0) }
    val servicesFlow = remember(trip.id, loadRevision) { viewModel.services(trip.id) }
    val expensesFlow = remember(trip.id, loadRevision) { viewModel.additionalExpenses(trip.id) }
    val serviceObservations = remember(servicesFlow) { servicesFlow.observeWithLoading() }
    val expenseObservations = remember(expensesFlow) { expensesFlow.observeWithLoading() }
    val serviceState by serviceObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val expenseState by expenseObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val services = (serviceState as? TripsObservation.Loaded)?.value
    val expenses = (expenseState as? TripsObservation.Loaded)?.value
    val summaries = remember(services, expenses, trip.budgetAmountMinor, trip.budgetCurrencyCode) {
        val calculated = TripCostCalculations.summarize(services.orEmpty(), expenses.orEmpty())
        if (trip.budgetAmountMinor != null && trip.budgetCurrencyCode !in calculated) calculated + (trip.budgetCurrencyCode to TripCurrencyCostSummary(trip.budgetCurrencyCode, 0, 0, 0, 0, 0, 0, 0, 0)) else calculated
    }
    val summaryRows = remember(summaries) { summaries.values.sortedBy { it.currencyCode } }
    val serviceRows = remember(services) { buildServiceCostRows(services.orEmpty()) }
    var editingBudget by remember(trip.id) { mutableStateOf(false) }
    var expenseEditor by remember(trip.id) { mutableStateOf<TripAdditionalExpenseItem?>(null) }
    var creatingExpense by remember(trip.id) { mutableStateOf(false) }
    var expenseToDelete by remember { mutableStateOf<TripAdditionalExpenseItem?>(null) }
    val header = when (colorTheme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item { TripCostsHeader(trip, header, viewModel, onBack) }
        item { TripBudgetCard(trip, viewModel) { editingBudget = true } }
        if (serviceState is TripsObservation.Failed || expenseState is TripsObservation.Failed) {
            item {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No se pudieron cargar los costes del viaje.", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { loadRevision++ }) { Text("Volver a intentar") }
                }
            }
        } else if (services == null || expenses == null) {
            item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            item { Text("Resumen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            if (summaries.isEmpty()) item { Text("Aún no hay costes registrados.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(summaryRows, key = { "summary-${it.currencyCode}" }) { summary -> TripCostSummaryCard(summary, summaries.keys, trip.budgetAmountMinor, trip.budgetCurrencyCode) }
            if (serviceRows.isNotEmpty()) item { Text("Servicios contratados", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            items(serviceRows, key = { it.key }) { row ->
                when (row) {
                    is TripServiceCostRow.Group -> Text(row.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    is TripServiceCostRow.Service -> TripContractedServiceCard(row.item, onOpenService)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Gastos adicionales", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Button(onClick = { creatingExpense = true }) { Text("Añadir") }
                }
            }
            if (expenses.isEmpty()) item { Text("No hay gastos adicionales.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(expenses, key = { "expense-${it.id}" }) { expense -> TripAdditionalExpenseRow(expense, onEdit = { expenseEditor = expense }, onDelete = { expenseToDelete = expense }) }
            item { Spacer(Modifier.height(8.dp)) }
        }
        }
    }
    if (editingBudget) BudgetEditorDialog(trip, viewModel) { editingBudget = false }
    if (creatingExpense || expenseEditor != null) ExpenseEditorDialog(trip, expenseEditor, viewModel) { creatingExpense = false; expenseEditor = null }
    expenseToDelete?.let { expense ->
        AlertDialog(
            onDismissRequest = { expenseToDelete = null }, title = { Text("Eliminar gasto") },
            text = { Text("¿Quieres eliminar ${expense.concept}? Esta acción no afecta a Economía.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteAdditionalExpense(expense.id); expenseToDelete = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { expenseToDelete = null }) { Text("Cancelar") } },
        )
    }
}

private sealed interface TripServiceCostRow {
    val key: String
    data class Group(val name: String) : TripServiceCostRow { override val key = "group-$name" }
    data class Service(val item: TripServiceItem) : TripServiceCostRow { override val key = "service-${item.id}" }
}

private fun buildServiceCostRows(services: List<TripServiceItem>): List<TripServiceCostRow> = buildList {
    services.filter { it.type != TripServiceType.GENERAL_INFO }
        .groupBy { it.type.group }
        .toSortedMap()
        .forEach { (group, groupedServices) ->
            add(TripServiceCostRow.Group(group))
            groupedServices.forEach { add(TripServiceCostRow.Service(it)) }
        }
}

@Composable
private fun TripCostsHeader(trip: TripItem, header: Int, viewModel: TripsViewModel, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(154.dp).clip(RoundedCornerShape(22.dp))) {
        if (trip.coverAttachmentId != null) LocalTripCoverImage(trip.coverAttachmentId, viewModel, trip.coverCropScale, trip.coverCropOffsetX, trip.coverCropOffsetY, Modifier.fillMaxSize(), header)
        else Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        androidx.compose.material3.Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
        ) {
            androidx.compose.material3.IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
        }
        androidx.compose.material3.Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text(trip.displayName(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Costes del viaje", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TripBudgetCard(trip: TripItem, viewModel: TripsViewModel, onEdit: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Presupuesto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onEdit) { Text(if (trip.budgetAmountMinor == null) "Establecer" else "Editar") }
            }
            Text(trip.budgetAmountMinor?.let { formatTripMoney(it, trip.budgetCurrencyCode) } ?: "No establecido", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (trip.budgetAmountMinor != null) TextButton(onClick = { viewModel.saveTripBudget(trip.id, trip.version, null, trip.budgetCurrencyCode) {} }) { Text("Quitar presupuesto") }
        }
    }
}

@Composable
private fun TripCostSummaryCard(
    summary: TripCurrencyCostSummary,
    currencies: Set<String>,
    budgetAmountMinor: Long?,
    budgetCurrencyCode: String,
) {
    val budgetComparable = budgetAmountMinor != null && budgetCurrencyCode == summary.currencyCode
    val otherCurrencyCosts = currencies.any { it != budgetCurrencyCode }
    val margin = if (budgetComparable) budgetAmountMinor!! - summary.finalForecastKnownMinor else null
    val complete = !summary.forecastIncomplete && !otherCurrencyCosts
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Importes en ${summary.currencyCode}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            CostLine("Coste contratado conocido", formatTripMoney(summary.contractedKnownMinor, summary.currencyCode))
            if (summary.unknownContractedServices > 0) Text("Hay ${summary.unknownContractedServices} servicio(s) sin coste conocido; el subtotal es parcial.", color = MaterialTheme.colorScheme.error)
            CostLine("Pagado en servicios", formatTripMoney(summary.servicesPaidKnownMinor, summary.currencyCode) + if (summary.unknownPaidServices > 0) " (parcial)" else "")
            CostLine("Total pagado conocido", formatTripMoney(summary.totalPaidKnownMinor, summary.currencyCode) + if (summary.totalPaidIncomplete) " (parcial)" else "")
            CostLine("Pendiente de pago", if (summary.unknownPendingServices > 0) "Desconocido / parcial: ${formatTripMoney(summary.pendingKnownMinor, summary.currencyCode)}" else formatTripMoney(summary.pendingKnownMinor, summary.currencyCode))
            CostLine("Gastos adicionales", formatTripMoney(summary.additionalExpensesMinor, summary.currencyCode))
            CostLine("Coste final previsto", formatTripMoney(summary.finalForecastKnownMinor, summary.currencyCode) + if (summary.forecastIncomplete) " (mínimo conocido)" else "")
            if (budgetComparable) {
                val marginValue = checkNotNull(margin)
                CostLine(if (marginValue >= 0L) "Margen" else "Exceso sobre presupuesto", formatTripMoney(kotlin.math.abs(marginValue), summary.currencyCode))
                if (budgetAmountMinor!! > 0L) LinearProgressIndicator(
                    progress = { (summary.finalForecastKnownMinor.toDouble() / budgetAmountMinor.toDouble()).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(if (!complete) "Comparación provisional: faltan costes o hay otras monedas sin conversión." else if (marginValue >= 0) "Dentro del presupuesto" else "Presupuesto superado", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (summary.totalPaidIncomplete) Text("El total pagado es parcial porque faltan cantidades declaradas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (budgetAmountMinor != null) {
                Text("Margen no comparable: este resumen está en otra moneda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TripContractedServiceCard(service: TripServiceItem, onOpenService: (String) -> Unit) {
    val pending = if (service.totalAmountMinor != null && service.paidAmountMinor != null) (service.totalAmountMinor - service.paidAmountMinor).coerceAtLeast(0) else null
    Card(onClick = { onOpenService(service.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(service.title, fontWeight = FontWeight.SemiBold)
            CostLine("Coste", service.totalAmountMinor?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            CostLine("Pagado", service.paidAmountMinor?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            CostLine("Pendiente", pending?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
        }
    }
}

@Composable
private fun TripAdditionalExpenseRow(expense: TripAdditionalExpenseItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(expense.concept, fontWeight = FontWeight.SemiBold)
                Text("${formatTripMoney(expense.amountMinor, expense.currencyCode)} · ${LocalDate.ofEpochDay(expense.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES")))}")
                if (expense.notes.isNotBlank()) Text(expense.notes, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onEdit) { Text("Editar") }
            TextButton(onClick = onDelete) { DomesticIcon(DomesticIcons.Delete, "Eliminar gasto", tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun BudgetEditorDialog(trip: TripItem, viewModel: TripsViewModel, onDismiss: () -> Unit) {
    var amount by remember(trip.id) { mutableStateOf(trip.budgetAmountMinor?.let { formatInputAmount(it, trip.budgetCurrencyCode) }.orEmpty()) }
    var currency by remember(trip.id) { mutableStateOf(trip.budgetCurrencyCode) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Presupuesto del viaje") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(amount, { amount = it; invalid = false }, label = { Text("Importe (vacío para quitar)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = invalid)
            OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) }, label = { Text("Moneda (ISO 4217)") }, singleLine = true)
            if (invalid) Text("Introduce un importe válido y una moneda ISO admitida.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(onClick = {
            val minor = if (amount.isBlank()) null else parseTripMoney(amount, currency)
            if (amount.isNotBlank() && minor == null || !validCurrency(currency)) invalid = true
            else viewModel.saveTripBudget(trip.id, trip.version, minor, currency) { onDismiss() }
        }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ExpenseEditorDialog(trip: TripItem, item: TripAdditionalExpenseItem?, viewModel: TripsViewModel, onDismiss: () -> Unit) {
    var concept by remember(item?.id) { mutableStateOf(item?.concept.orEmpty()) }
    var amount by remember(item?.id) { mutableStateOf(item?.let { formatInputAmount(it.amountMinor, it.currencyCode) }.orEmpty()) }
    var currency by remember(item?.id) { mutableStateOf(item?.currencyCode ?: "EUR") }
    var date by remember(item?.id) { mutableStateOf(item?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var notes by remember(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var datePicker by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Nuevo gasto adicional" else "Editar gasto") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(concept, { concept = it; invalid = false }, label = { Text("Concepto") }, singleLine = true)
            OutlinedTextField(amount, { amount = it; invalid = false }, label = { Text("Importe") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) }, label = { Text("Moneda (ISO 4217)") }, singleLine = true)
            OutlinedButton(onClick = { datePicker = true }) { Text("Fecha: ${LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}") }
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas (opcional)") }, minLines = 2)
            if (invalid) Text("Revisa el concepto, importe y moneda.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(onClick = {
            val minor = parseTripMoney(amount, currency)
            if (concept.isBlank() || minor == null || !validCurrency(currency)) invalid = true
            else viewModel.saveAdditionalExpense(item, trip.id, concept, minor, currency, date, notes) { onDismiss() }
        }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (datePicker) DomesticDatePickerDialog(initialDateEpochDay = date, onDateSelected = { date = it }, onDismiss = { datePicker = false })
}

@Composable
private fun CostLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

private fun validCurrency(code: String): Boolean = runCatching { Currency.getInstance(code) }.isSuccess

private fun parseTripMoney(input: String, currencyCode: String): Long? = runCatching {
    val scale = Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)
    BigDecimal(input.trim().replace(',', '.')).setScale(scale, java.math.RoundingMode.UNNECESSARY).movePointRight(scale).longValueExact()
}.getOrNull()?.takeIf { it >= 0L }

private fun formatInputAmount(minor: Long, currencyCode: String): String {
    val scale = Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)
    return BigDecimal.valueOf(minor, scale).stripTrailingZeros().toPlainString()
}

private fun formatTripMoney(minor: Long, currencyCode: String): String = runCatching {
    val currency = Currency.getInstance(currencyCode)
    val scale = currency.defaultFractionDigits.coerceAtLeast(0)
    val formatted = java.text.NumberFormat.getNumberInstance(Locale("es", "ES")).apply {
        minimumFractionDigits = scale
        maximumFractionDigits = scale
    }.format(BigDecimal.valueOf(minor, scale))
    "$formatted ${currency.currencyCode}"
}.getOrDefault("$minor $currencyCode")
