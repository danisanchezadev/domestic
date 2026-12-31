package com.majyd.casa.ui.trips

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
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
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.effectiveDateEpochDayOrAccountingDate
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
) {
    var loadRevision by remember(trip.id) { mutableStateOf(0) }
    val movementsFlow = remember(trip.id, loadRevision) { viewModel.travelMovements(trip.id) }
    val movementObservations = remember(movementsFlow) { movementsFlow.observeWithLoading() }
    val movementState by movementObservations.collectAsStateWithLifecycle(TripsObservation.Loading)
    val movements = (movementState as? TripsObservation.Loaded)?.value
    val tripMovements = remember(movements) {
        movements.orEmpty().filter { it.origin == EconomyMovementOrigin.EXTRAORDINARY }
    }
    val expenses = remember(tripMovements) {
        tripMovements.asSequence()
            .filter { !it.deleted && it.type == EconomyMovementType.EXPENSE }
            .sortedWith(
                compareByDescending<EconomyMovement> { it.effectiveDateEpochDayOrAccountingDate() }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id },
            )
            .toList()
    }
    val totalCents = remember(tripMovements) { EconomyCalculations.extraordinaryNetExpenseCents(tripMovements) }
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val saving by viewModel.savingCost.collectAsStateWithLifecycle()
    var editing by remember(trip.id) { mutableStateOf<TripExpenseDraft?>(null) }
    var pendingDelete by remember(trip.id) { mutableStateOf<EconomyMovement?>(null) }
    val header = when (colorTheme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    val themedCanvas = MaterialTheme.colorScheme.primary.copy(
        alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.10f else 0.14f,
    )
    Box(modifier.fillMaxSize().background(themedCanvas), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { TripCostsHeader(trip, header, viewModel, onBack) }
            item {
                Text(
                    "Gastos del viaje",
                    modifier = Modifier.testTag("trip-costs-title"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            item {
                Button(
                    onClick = {
                        viewModel.clearOperationError()
                        editing = TripExpenseDraft.new()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("trip-costs-add"),
                    enabled = !saving,
                ) {
                    DomesticIcon(DomesticIcons.Add, null)
                    Text("Añadir gasto", Modifier.padding(start = 8.dp))
                }
            }
            item {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).testTag("trip-costs-total"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Total", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (movements == null) "—" else formatTripEuroCents(totalCents),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            when (val state = movementState) {
                TripsObservation.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is TripsObservation.Failed -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No se pudieron cargar los gastos del viaje.", color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { loadRevision++ }) { Text("Volver a intentar") }
                    }
                }
                is TripsObservation.Loaded -> if (expenses.isEmpty()) {
                    item {
                        Text("Todavía no hay gastos registrados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(expenses, key = { "travel-expense-${it.id}" }) { movement ->
                        TripExpenseRow(movement) {
                            viewModel.clearOperationError()
                            editing = TripExpenseDraft.from(movement)
                        }
                    }
                }
            }
        }
    }
    editing?.let { draft ->
        TripExpenseEditorDialog(
            draft = draft,
            saving = saving,
            error = operationError,
            onDismiss = { if (!saving) editing = null },
            onSave = { concept, amountCents, dateEpochDay ->
                viewModel.saveTripExpense(draft.movement, trip.id, amountCents, dateEpochDay, concept) { editing = null }
            },
            onDelete = { draft.movement?.let { pendingDelete = it } },
        )
    }
    pendingDelete?.let { movement ->
        AlertDialog(
            onDismissRequest = { if (!saving) pendingDelete = null },
            title = { Text("Eliminar gasto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Quieres eliminar «${movement.concept}»? Dejará de contar en Viajes y Economía.")
                    operationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    viewModel.deleteTravelMovement(movement) {
                        pendingDelete = null
                        editing = null
                    }
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { pendingDelete = null }) { Text("Cancelar") } },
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
    }
}

private data class TripExpenseDraft(val movement: EconomyMovement?, val concept: String, val amount: String, val dateEpochDay: Long) {
    companion object {
        fun new() = TripExpenseDraft(null, "", "", LocalDate.now().toEpochDay())
        fun from(movement: EconomyMovement) = TripExpenseDraft(
            movement = movement,
            concept = movement.concept,
            amount = BigDecimal.valueOf(movement.amountCents, 2).toPlainString(),
            dateEpochDay = movement.effectiveDateEpochDayOrAccountingDate(),
        )
    }
}

@Composable
private fun TripExpenseRow(movement: EconomyMovement, onEdit: () -> Unit) {
    val sign = if (movement.refundOfMovementId == null) "" else "−"
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                movement.concept.ifBlank { "Gasto" },
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "$sign${formatTripEuroCents(movement.amountCents)}",
                modifier = Modifier.widthIn(min = 88.dp),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                DomesticIcon(DomesticIcons.Edit, "Editar gasto ${movement.concept.ifBlank { "sin concepto" }}")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun TripExpenseEditorDialog(
    draft: TripExpenseDraft,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long) -> Unit,
    onDelete: () -> Unit,
) {
    var concept by remember(draft.movement?.id) { mutableStateOf(draft.concept) }
    var amount by remember(draft.movement?.id) { mutableStateOf(draft.amount) }
    var date by remember(draft.movement?.id) { mutableStateOf(draft.dateEpochDay) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var validationError by remember(draft.movement?.id) { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (draft.movement == null) "Añadir gasto" else "Editar gasto",
                    modifier = Modifier.weight(1f),
                )
                if (draft.movement != null) {
                    IconButton(onClick = onDelete, enabled = !saving, modifier = Modifier.size(48.dp)) {
                        DomesticIcon(DomesticIcons.Delete, "Eliminar gasto", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = concept,
                    onValueChange = { concept = it; validationError = false },
                    modifier = Modifier.fillMaxWidth().testTag("trip-expense-concept"),
                    label = { Text("Concepto") },
                    singleLine = true,
                    enabled = !saving,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; validationError = false },
                    modifier = Modifier.fillMaxWidth().testTag("trip-expense-amount"),
                    label = { Text("Importe") },
                    trailingIcon = { Text("€", modifier = Modifier.padding(end = 12.dp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !saving,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Fecha", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = { datePickerOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("trip-expense-date"),
                        enabled = !saving,
                    ) {
                        Text(LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES"))))
                    }
                }
                if (validationError) Text("Indica un concepto y un importe válido. La fecha no puede ser futura.", color = MaterialTheme.colorScheme.error)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val cents = parseTripMoney(amount, "EUR")
                if (concept.isBlank() || cents == null || cents <= 0L || date > today) {
                    validationError = true
                } else {
                    onSave(concept, cents, date)
                }
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancelar") }
        },
    )

    if (datePickerOpen) {
        DomesticDatePickerDialog(
            initialDateEpochDay = date,
            maxDateEpochDay = today,
            onDateSelected = { date = it; validationError = false },
            onDismiss = { datePickerOpen = false },
        )
    }
}

private fun formatTripEuroCents(cents: Long): String {
    val formatter = java.text.NumberFormat.getCurrencyInstance(Locale("es", "ES")).apply {
        currency = Currency.getInstance("EUR")
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return formatter.format(BigDecimal.valueOf(cents, 2))
}

@Composable
private fun TripCostSummaryCard(summary: TripCurrencyCostSummary) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Coste total registrado · ${summary.currencyCode}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(formatTripMoney(summary.costTotalKnownMinor, summary.currencyCode), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (summary.costTotalIncomplete) Text("El total conocido es parcial; hay información histórica o económica pendiente.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            if (summary.unresolvedRefunds > 0) Text(
                "Hay ${summary.unresolvedRefunds} devolución(es) con una inconsistencia respecto a su gasto original. Economía conserva los movimientos; revisa allí la asociación o corrige el importe.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            if (summary.pendingRefundOriginals > 0) Text(
                "Hay ${summary.pendingRefundOriginals} devolución(es) cuyo gasto original aún no se ha recibido; no se incluyen como devolución efectiva.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TripContractedServiceCard(service: TripServiceItem, movements: List<EconomyMovement>, onPay: () -> Unit, onReconcile: (TripServiceItem) -> Unit, onLinkPayment: () -> Unit) {
    val allServiceMovements = movements.filter { it.tripServiceId == service.id }
    val serviceMovements = allServiceMovements.filter { (it.tripOriginalCurrencyCode ?: "EUR") == service.currencyCode }
    val linkedPaid = TripCostCalculations.netServicePayments(service, movements)
    val legacyReconciled = TripCostCalculations.regularizedHistoricalPayment(service, movements)
    val legacyUnreconciled = ((service.paidAmountMinor ?: 0L) - legacyReconciled).coerceAtLeast(0L)
    val pending = when {
        service.cancelled -> 0L
        service.totalAmountMinor != null && (service.paidAmountMinor != null || linkedPaid >= service.totalAmountMinor) ->
            (service.totalAmountMinor - linkedPaid - legacyUnreconciled).coerceAtLeast(0L)
        else -> null
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(service.title, fontWeight = FontWeight.SemiBold)
            CostLine("Coste", service.totalAmountMinor?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            CostLine("Pagos registrados en Economía", formatTripMoney(linkedPaid.coerceAtLeast(0L), service.currencyCode))
            if (allServiceMovements.size != serviceMovements.size) Text("Hay pagos vinculados en otra moneda; se muestran por separado en el resumen.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (legacyUnreconciled > 0) CostLine("Pago histórico declarado (sin movimiento)", formatTripMoney(legacyUnreconciled, service.currencyCode))
            CostLine(if (service.cancelled) "Pendiente tras cancelación" else "Pendiente", pending?.let { formatTripMoney(it, service.currencyCode) } ?: "Desconocido")
            if (!service.cancelled && service.currencyCode == "EUR") TextButton(onClick = onPay) { Text("Registrar pago (EUR)") }
            else if (!service.cancelled) Text(
                "Servicio histórico en ${service.currencyCode}: no se puede asociar un pago nuevo en euros sin corregir primero el coste del servicio.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (legacyUnreconciled > 0 && service.currencyCode == "EUR") {
                TextButton(onClick = { onReconcile(service) }) { Text("Registrar pago histórico en Economía") }
                TextButton(onClick = onLinkPayment) { Text("Vincular pago existente de Economía") }
            }
            if (service.cancelled) Text("Servicio cancelado; los pagos y devoluciones siguen en los gastos del viaje.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    var eurAmount by remember(draft.movement?.id, draft.legacy?.id) {
        mutableStateOf(draft.eurAmount.ifBlank {
            when {
                draft.movement != null -> BigDecimal.valueOf(draft.movement.amountCents, 2).toPlainString()
                draft.legacy?.currencyCode == "EUR" -> formatInputAmount(draft.legacy.amountMinor, "EUR")
                else -> ""
            }
        })
    }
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
                if (draft.legacy != null && draft.legacy.currencyCode != "EUR") {
                    Text("Este registro histórico está expresado en ${draft.legacy.currencyCode}. No se convertirá automáticamente; introduce el importe corregido en euros.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(eurAmount, { eurAmount = it; invalid = false }, label = { Text("Importe (EUR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Box {
                    OutlinedButton(onClick = { categoryExpanded = true }) { Text(expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Seleccionar categoría") }
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        expenseCategories.forEach { category -> DropdownMenuItem(text = { Text(category.name) }, onClick = { categoryId = category.id; categoryExpanded = false }) }
                    }
                }
                OutlinedButton(onClick = { datePicker = true }) { Text("Fecha: ${LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}") }
                if (draft.reconcileLegacyPaidMinor != null) Text("Se creará un movimiento nuevo y reducirá el ahorro. Si ese pago ya figura en Economía, cancela y usa ‘Vincular pago existente’ para evitar duplicarlo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (draft.legacy != null) Text("Se regularizará este registro histórico con un único movimiento. Si ya existe en Economía, usa ‘Vincular movimiento existente’.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (invalid) Text("Indica concepto, importe en euros, categoría y fecha válidos.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val eurCents = parseTripMoney(eurAmount, "EUR")
                if (concept.isBlank() || eurCents == null || eurCents <= 0L || categoryId.isBlank()) {
                    invalid = true
                } else {
                    viewModel.saveTravelMovement(
                        draft.movement?.id ?: draft.reconcileLegacyPaidMinor?.let { amount -> draft.serviceId?.let { serviceId -> "legacy-service-paid-$serviceId-${draft.legacyPaidReconciledBefore + amount}" } },
                        trip.id, draft.serviceId, eurCents, categoryId, date,
                        concept, eurCents, "EUR", draft.legacyTripExpenseId, draft.reconcileLegacyPaidMinor,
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
    var date by remember(draft) { mutableStateOf(LocalDate.now()) }
    var menu by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    var confirmReclassification by remember(draft) { mutableStateOf(false) }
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
                                date = LocalDate.ofEpochDay(movement.effectiveDateEpochDay ?: movement.dateEpochDay)
                                confirmReclassification = movement.origin != EconomyMovementOrigin.ORDINARY
                                menu = false
                            },
                        ) }
                    }
                }
                if (selected?.origin != EconomyMovementOrigin.EXTRAORDINARY) {
                    Text("Al confirmar, dejará de contar en el balance mensual ordinario y pasará a gasto extraordinario, afectando al ahorro acumulado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(confirmReclassification, { confirmReclassification = it })
                        Text("Confirmo el cambio de clasificación")
                    }
                    Text("Fecha efectiva conservada: ${date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (draft.serviceId != null) Text("Se vinculará el importe ya registrado, sin crear otro gasto. Solo se puede asociar el pago declarado en euros.")
                if (invalid) Text("Selecciona un movimiento válido y confirma la reclasificación si es ordinario.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val movement = selected
                if (movement == null || (movement.origin == EconomyMovementOrigin.ORDINARY && !confirmReclassification)) invalid = true
                else viewModel.linkExistingTravelMovement(
                    movementId = movement.id,
                    tripId = tripId,
                    serviceId = draft.serviceId,
                    effectiveDateEpochDay = if (movement.origin == EconomyMovementOrigin.EXTRAORDINARY) null else date.toEpochDay(),
                    originalAmountMinor = movement.amountCents,
                    originalCurrencyCode = "EUR",
                    legacyTripExpenseId = draft.legacy?.id,
                    reconcileLegacyPaidMinor = movement.amountCents.takeIf { draft.serviceId != null },
                    confirmOrdinaryReclassification = confirmReclassification,
                    onSaved = onDismiss,
                )
            }, enabled = selected != null) { Text("Vincular") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ExpenseEditorDialog(trip: TripItem, item: TripAdditionalExpenseItem, viewModel: TripsViewModel, onDismiss: () -> Unit) {
    var concept by remember(item?.id) { mutableStateOf(item?.concept.orEmpty()) }
    var amount by remember(item?.id) { mutableStateOf(item?.let { formatInputAmount(it.amountMinor, it.currencyCode) }.orEmpty()) }
    var date by remember(item?.id) { mutableStateOf(item?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var notes by remember(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var datePicker by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar gasto adicional") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(concept, { concept = it; invalid = false }, label = { Text("Concepto") }, singleLine = true)
            OutlinedTextField(amount, { amount = it; invalid = false }, label = { Text("Importe histórico (${item.currencyCode})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            if (item.currencyCode != "EUR") Text("Se conserva la moneda histórica sin conversión. Para incorporarlo a Economía, usa la regularización e indica el importe equivalente en euros.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { datePicker = true }) { Text("Fecha: ${LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es", "ES")))}") }
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas (opcional)") }, minLines = 2)
            if (invalid) Text("Revisa el concepto, importe y moneda.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(onClick = {
            val minor = parseTripMoney(amount, item.currencyCode)
            if (concept.isBlank() || minor == null) invalid = true
            else viewModel.saveAdditionalExpense(item, trip.id, concept, minor, item.currencyCode, date, notes) { onDismiss() }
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
