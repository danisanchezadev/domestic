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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyCategory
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
    val movementsFlow = remember(trip.id, loadRevision) { viewModel.travelMovements(trip.id) }
    val categoriesFlow = remember(loadRevision) { viewModel.economyCategories() }
    val unlinkedFlow = remember(loadRevision) { viewModel.unlinkedEconomyMovements() }
    val serviceObservations = remember(servicesFlow) { servicesFlow.observeWithLoading() }
    val expenseObservations = remember(expensesFlow) { expensesFlow.observeWithLoading() }
    val movementObservations = remember(movementsFlow) { movementsFlow.observeWithLoading() }
    val categoryObservations = remember(categoriesFlow) { categoriesFlow.observeWithLoading() }
    val unlinkedObservations = remember(unlinkedFlow) { unlinkedFlow.observeWithLoading() }
    val serviceState by serviceObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val expenseState by expenseObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val movementState by movementObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val categoryState by categoryObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val unlinkedState by unlinkedObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val services = (serviceState as? TripsObservation.Loaded)?.value
    val expenses = (expenseState as? TripsObservation.Loaded)?.value
    val movements = (movementState as? TripsObservation.Loaded)?.value
    val categories = (categoryState as? TripsObservation.Loaded)?.value
    val unlinkedMovements = (unlinkedState as? TripsObservation.Loaded)?.value
    val summaries = remember(services, expenses, movements) { TripCostCalculations.summarize(services.orEmpty(), expenses.orEmpty(), movements.orEmpty()) }
    val summaryRows = remember(summaries) { summaries.values.sortedBy { it.currencyCode } }
    val serviceRows = remember(services) { buildServiceCostRows(services.orEmpty()) }
    var expenseEditor by remember(trip.id) { mutableStateOf<TripAdditionalExpenseItem?>(null) }
    var movementEditor by remember(trip.id) { mutableStateOf<TravelMovementDraft?>(null) }
    var pendingDelete by remember(trip.id) { mutableStateOf<EconomyMovement?>(null) }
    var pendingLink by remember(trip.id) { mutableStateOf<TravelMovementDraft?>(null) }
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
        if (serviceState is TripsObservation.Failed || expenseState is TripsObservation.Failed || movementState is TripsObservation.Failed || categoryState is TripsObservation.Failed || unlinkedState is TripsObservation.Failed) {
            item {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No se pudieron cargar los costes del viaje.", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { loadRevision++ }) { Text("Volver a intentar") }
                }
            }
        } else if (services == null || expenses == null || movements == null || categories == null || unlinkedMovements == null) {
            item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            item { Text("Resumen económico", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            item {
                OutlinedButton(onClick = { movementEditor = TravelMovementDraft(tripId = trip.id) }) {
                    Text("Añadir gasto del viaje")
                }
            }
            if (summaries.isEmpty()) item { Text("Aún no hay costes registrados.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(summaryRows, key = { "summary-${it.currencyCode}" }) { summary -> TripCostSummaryCard(summary) }
            if (serviceRows.isNotEmpty()) item { Text("Servicios contratados", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            items(serviceRows, key = { it.key }) { row ->
                when (row) {
                    is TripServiceCostRow.Group -> Text(row.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    is TripServiceCostRow.Service -> TripContractedServiceCard(row.item, movements, onOpenService,
                        onPay = { movementEditor = TravelMovementDraft(tripId = trip.id, serviceId = row.item.id, originalCurrency = row.item.currencyCode, concept = row.item.title) },
                        onReconcile = { service ->
                            val amount = ((service.paidAmountMinor ?: 0L) - service.legacyPaidReconciledMinor).coerceAtLeast(0L)
                            movementEditor = TravelMovementDraft(tripId = trip.id, serviceId = service.id, originalAmount = formatInputAmount(amount, service.currencyCode), originalCurrency = service.currencyCode, concept = service.title, reconcileLegacyPaidMinor = amount, legacyPaidReconciledBefore = service.legacyPaidReconciledMinor)
                        },
                        onLinkPayment = { pendingLink = TravelMovementDraft(tripId = trip.id, serviceId = row.item.id, originalCurrency = row.item.currencyCode, concept = row.item.title) },
                    )
                }
            }
            val linkedLegacyIds = movements.mapNotNull { it.legacyTripExpenseId }.toSet()
            if (expenses.isNotEmpty()) {
                val historical = expenses.filterNot { it.id in linkedLegacyIds }
                if (historical.isNotEmpty()) {
                    item { Text("Gastos históricos por revisar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    items(historical, key = { "expense-${it.id}" }) { expense ->
                        TripAdditionalExpenseRow(expense, onEdit = { expenseEditor = expense }, onDelete = { expenseToDelete = expense }, onRegularize = {
                            movementEditor = TravelMovementDraft(tripId = trip.id, legacy = expense, originalAmount = formatInputAmount(expense.amountMinor, expense.currencyCode), originalCurrency = expense.currencyCode, concept = expense.concept, dateEpochDay = expense.dateEpochDay)
                        }, onLinkExisting = { pendingLink = TravelMovementDraft(tripId = trip.id, legacy = expense, originalAmount = formatInputAmount(expense.amountMinor, expense.currencyCode), originalCurrency = expense.currencyCode, concept = expense.concept, dateEpochDay = expense.dateEpochDay) })
                    }
                }
            }
            if (movements.isNotEmpty()) {
                item { Text("Movimientos del viaje", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                items(movements, key = { "movement-${it.id}" }) { movement ->
                    TravelMovementRow(movement, categories, onEdit = { movementEditor = TravelMovementDraft.from(movement) }, onDelete = { pendingDelete = movement })
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        }
    }
    expenseEditor?.let { ExpenseEditorDialog(trip, it, viewModel) { expenseEditor = null } }
    movementEditor?.let { draft ->
        TravelMovementEditor(trip, draft, categories.orEmpty(), viewModel) { movementEditor = null }
    }
    pendingLink?.let { draft ->
        LinkExistingTravelMovementDialog(trip.id, draft, unlinkedMovements.orEmpty(), viewModel) { pendingLink = null }
    }
    pendingDelete?.let { movement ->
        AlertDialog(onDismissRequest = { pendingDelete = null }, title = { Text("Eliminar movimiento") },
            text = { Text("Se eliminará este movimiento extraordinario mediante el mecanismo económico existente. Si tiene devoluciones activas, primero tendrás que corregirlas.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteTravelMovement(movement); pendingDelete = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } })
    }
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
private fun TripCostSummaryCard(summary: TripCurrencyCostSummary) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Coste total registrado · ${summary.currencyCode}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(formatTripMoney(summary.costTotalKnownMinor, summary.currencyCode), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (summary.costTotalIncomplete) Text("Importe parcial: faltan costes de servicios.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Resumen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            CostLine("Coste contratado conocido", formatTripMoney(summary.contractedKnownMinor, summary.currencyCode))
            CostLine("Total pagado", formatTripMoney(summary.totalPaidKnownMinor, summary.currencyCode) + if (summary.totalPaidIncomplete) " (parcial)" else "")
            CostLine("Pendiente de pago", if (summary.unknownPendingServices > 0) "Al menos ${formatTripMoney(summary.pendingKnownMinor, summary.currencyCode)}; faltan datos" else formatTripMoney(summary.pendingKnownMinor, summary.currencyCode))
            CostLine("Gastos adicionales", formatTripMoney(summary.additionalExpensesMinor, summary.currencyCode))
            if (summary.unlinkedHistoricalExpenses > 0) Text(
                "${summary.unlinkedHistoricalExpenses} gasto(s) histórico(s) aún sin movimiento de Economía; no se incluyen en los totales efectivos.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (summary.unreconciledHistoricalServicePayments > 0) Text(
                "${summary.unreconciledHistoricalServicePayments} pago(s) declarado(s) en servicios aún no vinculado(s) a movimientos de Economía.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TripContractedServiceCard(service: TripServiceItem, movements: List<EconomyMovement>, onOpenService: (String) -> Unit, onPay: () -> Unit, onReconcile: (TripServiceItem) -> Unit, onLinkPayment: () -> Unit) {
    val allServiceMovements = movements.filter { it.tripServiceId == service.id }
    val serviceMovements = allServiceMovements.filter { (it.tripOriginalCurrencyCode ?: "EUR") == service.currencyCode }
    val linkedPaid = serviceMovements.filter { it.refundOfMovementId == null }.sumOf { it.tripOriginalAmountMinor ?: 0L } -
        serviceMovements.filter { it.refundOfMovementId != null }.sumOf { it.tripOriginalAmountMinor ?: 0L }
    val legacyUnreconciled = ((service.paidAmountMinor ?: 0L) - service.legacyPaidReconciledMinor).coerceAtLeast(0L)
    val pending = when {
        service.cancelled -> 0L
        service.totalAmountMinor != null && service.paidAmountMinor != null ->
            (service.totalAmountMinor - maxOf(linkedPaid, service.paidAmountMinor)).coerceAtLeast(0L)
        else -> null
    }
    Card(onClick = { onOpenService(service.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(service.title, fontWeight = FontWeight.SemiBold)
            CostLine("Coste", service.totalAmountMinor?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            CostLine("Pagos registrados en Economía", formatTripMoney(linkedPaid.coerceAtLeast(0L), service.currencyCode))
            if (allServiceMovements.size != serviceMovements.size) Text("Hay pagos vinculados en otra moneda; se muestran por separado en el resumen.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (legacyUnreconciled > 0) CostLine("Pago histórico declarado (sin movimiento)", formatTripMoney(legacyUnreconciled, service.currencyCode))
            CostLine(if (service.cancelled) "Pendiente tras cancelación" else "Pendiente", pending?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            if (!service.cancelled) TextButton(onClick = onPay) { Text("Registrar pago") }
            if (legacyUnreconciled > 0) {
                TextButton(onClick = { onReconcile(service) }) { Text("Registrar pago histórico en Economía") }
                TextButton(onClick = onLinkPayment) { Text("Vincular pago existente de Economía") }
            }
            else Text("Servicio cancelado", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TripAdditionalExpenseRow(expense: TripAdditionalExpenseItem, onEdit: () -> Unit, onDelete: () -> Unit, onRegularize: () -> Unit, onLinkExisting: () -> Unit) {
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
        TextButton(onClick = onRegularize, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) { Text("Registrar en Economía") }
        TextButton(onClick = onLinkExisting, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) { Text("Vincular movimiento existente") }
    }
}

internal data class TravelMovementDraft(
    val tripId: String,
    val serviceId: String? = null,
    val movement: EconomyMovement? = null,
    val legacy: TripAdditionalExpenseItem? = null,
    val legacyTripExpenseId: String? = legacy?.id,
    val originalAmount: String = "",
    val originalCurrency: String = "EUR",
    val eurAmount: String = "",
    val concept: String = "",
    val categoryId: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val reconcileLegacyPaidMinor: Long? = null,
    val legacyPaidReconciledBefore: Long = 0L,
) {
    companion object {
        fun from(m: EconomyMovement) = TravelMovementDraft(
            tripId = m.tripId.orEmpty(), serviceId = m.tripServiceId, movement = m,
            legacyTripExpenseId = m.legacyTripExpenseId,
            originalAmount = m.tripOriginalAmountMinor?.let { formatInputAmount(it, m.tripOriginalCurrencyCode ?: "EUR") }.orEmpty(),
            originalCurrency = m.tripOriginalCurrencyCode ?: "EUR",
            eurAmount = BigDecimal.valueOf(m.amountCents, 2).toPlainString(), concept = m.concept,
            categoryId = m.categoryId, dateEpochDay = (m.effectiveDateEpochDay ?: m.dateEpochDay),
        )
    }
}

@Composable
private fun TravelMovementRow(movement: EconomyMovement, categories: List<EconomyCategory>, onEdit: () -> Unit, onDelete: () -> Unit) {
    val category = categories.firstOrNull { it.id == movement.categoryId }?.name ?: "Categoría archivada"
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(movement.concept, fontWeight = FontWeight.SemiBold)
                Text(category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (movement.refundOfMovementId != null) Text("Devolución registrada", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                Text("${formatTripMoney(movement.tripOriginalAmountMinor ?: movement.amountCents, movement.tripOriginalCurrencyCode ?: "EUR")} · ${LocalDate.ofEpochDay(movement.effectiveDateEpochDay ?: movement.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES")))}")
                Text("Economía: ${formatTripMoney(movement.amountCents, "EUR")}${movement.tripServiceTitleSnapshot?.let { " · $it" }.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (movement.refundOfMovementId == null) TextButton(onClick = onEdit) { Text("Editar") }
            else Text("Editar en Economía", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onDelete) { DomesticIcon(DomesticIcons.Delete, "Eliminar movimiento", tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
internal fun TravelMovementEditor(
    trip: TripItem, draft: TravelMovementDraft, categories: List<EconomyCategory>, viewModel: TripsViewModel,
    onDismiss: () -> Unit,
) {
    var concept by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.concept) }
    var originalAmount by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.originalAmount) }
    var currency by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.originalCurrency) }
    var eurAmount by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.eurAmount.ifBlank { if (draft.originalCurrency == "EUR") draft.originalAmount else "" }) }
    var categoryId by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.categoryId.ifBlank { categories.firstOrNull { it.type == EconomyMovementType.EXPENSE }?.id.orEmpty() }) }
    var date by remember(draft.movement?.id, draft.legacy?.id) { mutableStateOf(draft.dateEpochDay) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var datePicker by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    val expenseCategories = categories.filter { it.type == EconomyMovementType.EXPENSE }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when { draft.serviceId != null -> "Registrar pago"; draft.movement != null -> "Editar gasto del viaje"; draft.legacy != null -> "Registrar gasto histórico"; else -> "Añadir gasto del viaje" }) },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(concept, { concept = it; invalid = false }, label = { Text("Concepto") }, singleLine = true)
                OutlinedTextField(originalAmount, { originalAmount = it; invalid = false; if (currency == "EUR") eurAmount = it }, label = { Text("Importe en $currency") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(currency, { value ->
                    val normalized = value.uppercase(Locale.ROOT).take(3)
                    if (normalized != currency) eurAmount = if (normalized == "EUR") originalAmount else ""
                    currency = normalized
                    invalid = false
                }, label = { Text("Moneda (ISO 4217)") }, singleLine = true)
                OutlinedTextField(eurAmount, { eurAmount = it; invalid = false }, label = { Text("Equivalente efectivo en EUR *") }, supportingText = { Text("Obligatorio antes de guardar. Economía registra este importe exacto.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Box {
                    OutlinedButton(onClick = { categoryExpanded = true }) { Text(expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Seleccionar categoría") }
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        expenseCategories.forEach { category -> DropdownMenuItem(text = { Text(category.name) }, onClick = { categoryId = category.id; categoryExpanded = false }) }
                    }
                }
                OutlinedButton(onClick = { datePicker = true }) { Text("Fecha: ${LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}") }
                if (draft.reconcileLegacyPaidMinor != null) Text("Se creará un movimiento nuevo y reducirá el ahorro. Si ese pago ya figura en Economía, cancela y usa ‘Vincular pago existente’ para evitar duplicarlo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (draft.legacy != null) Text("Se regularizará este registro histórico con un único movimiento. Si ya existe en Economía, usa ‘Vincular movimiento existente’.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (invalid) Text("Indica concepto, importe original, categoría y un equivalente EUR válido mayor que cero.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val sourceMinor = parseTripMoney(originalAmount, currency)
                val eurCents = parseTripMoney(eurAmount, "EUR")
                if (concept.isBlank() || sourceMinor == null || sourceMinor <= 0L || eurCents == null || eurCents <= 0L || categoryId.isBlank() || !validCurrency(currency)) {
                    invalid = true
                } else {
                    viewModel.saveTravelMovement(
                        draft.movement?.id ?: draft.reconcileLegacyPaidMinor?.let { amount -> draft.serviceId?.let { serviceId -> "legacy-service-paid-$serviceId-${draft.legacyPaidReconciledBefore + amount}" } },
                        trip.id, draft.serviceId, eurCents, categoryId, date,
                        concept, sourceMinor, currency, draft.legacyTripExpenseId, draft.reconcileLegacyPaidMinor,
                    ) { onDismiss() }
                }
            }) { Text("Guardar en Economía") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (datePicker) DomesticDatePickerDialog(initialDateEpochDay = date, onDateSelected = { date = it }, onDismiss = { datePicker = false })
}

@Composable
private fun LinkExistingTravelMovementDialog(
    tripId: String,
    draft: TravelMovementDraft,
    candidates: List<EconomyMovement>,
    viewModel: TripsViewModel,
    onDismiss: () -> Unit,
) {
    var selected by remember(draft) { mutableStateOf<EconomyMovement?>(null) }
    var originalAmount by remember(draft) { mutableStateOf(draft.originalAmount) }
    var currency by remember(draft) { mutableStateOf(draft.originalCurrency) }
    var date by remember(draft) { mutableStateOf(LocalDate.now()) }
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.serviceId != null) "Vincular pago histórico" else "Vincular gasto existente") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (candidates.isEmpty()) Text("No hay movimientos extraordinarios sin viaje que se puedan vincular.")
                Box {
                    OutlinedButton(onClick = { menu = true }) {
                        Text(selected?.let { "${it.concept.ifBlank { "Gasto" }} · ${formatTripMoney(it.amountCents, "EUR")}" } ?: "Seleccionar movimiento")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        candidates.forEach { movement -> DropdownMenuItem(
                            text = { Text("${movement.concept.ifBlank { "Gasto" }} · ${formatTripMoney(movement.amountCents, "EUR")}") },
                            onClick = {
                                selected = movement
                                movement.tripOriginalCurrencyCode?.let { currency = it }
                                movement.tripOriginalAmountMinor?.let { originalAmount = formatInputAmount(it, currency) }
                                date = LocalDate.ofEpochDay(movement.effectiveDateEpochDay ?: movement.dateEpochDay)
                                menu = false
                            },
                        ) }
                    }
                }
                OutlinedTextField(originalAmount, { originalAmount = it; invalid = false }, label = { Text("Importe original en $currency") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(currency, { value ->
                    val normalized = value.uppercase(Locale.ROOT).take(3)
                    if (normalized != currency) originalAmount = if (normalized == "EUR") selected?.let { formatInputAmount(it.amountCents, "EUR") }.orEmpty() else ""
                    currency = normalized
                    invalid = false
                }, label = { Text("Moneda original ISO 4217") }, singleLine = true)
                if (selected?.origin != EconomyMovementOrigin.EXTRAORDINARY) {
                    Text("El movimiento pasará a gasto extraordinario y dejará de afectar al balance mensual ordinario.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { picker = true }) { Text("Fecha efectiva: ${date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}") }
                }
                if (draft.serviceId != null) Text("Se vincula un movimiento EUR existente; no se crea otro gasto. El importe original indicado regulariza el pago declarado.")
                if (invalid) Text("Selecciona un movimiento e indica un importe y moneda válidos.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val source = parseTripMoney(originalAmount, currency)
                val movement = selected
                if (movement == null || source == null || source <= 0L || !validCurrency(currency)) invalid = true
                else viewModel.linkExistingTravelMovement(
                    movementId = movement.id,
                    tripId = tripId,
                    serviceId = draft.serviceId,
                    effectiveDateEpochDay = if (movement.origin == EconomyMovementOrigin.EXTRAORDINARY) null else date.toEpochDay(),
                    originalAmountMinor = source,
                    originalCurrencyCode = currency,
                    legacyTripExpenseId = draft.legacy?.id,
                    reconcileLegacyPaidMinor = source.takeIf { draft.serviceId != null },
                    onSaved = onDismiss,
                )
            }, enabled = selected != null) { Text("Vincular") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (picker) DomesticDatePickerDialog(initialDateEpochDay = date.toEpochDay(), onDateSelected = { date = LocalDate.ofEpochDay(it) }, onDismiss = { picker = false })
}

@Composable
private fun ExpenseEditorDialog(trip: TripItem, item: TripAdditionalExpenseItem, viewModel: TripsViewModel, onDismiss: () -> Unit) {
    var concept by remember(item?.id) { mutableStateOf(item?.concept.orEmpty()) }
    var amount by remember(item?.id) { mutableStateOf(item?.let { formatInputAmount(it.amountMinor, it.currencyCode) }.orEmpty()) }
    var currency by remember(item?.id) { mutableStateOf(item?.currencyCode ?: "EUR") }
    var date by remember(item?.id) { mutableStateOf(item?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var notes by remember(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var datePicker by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar gasto adicional") },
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
