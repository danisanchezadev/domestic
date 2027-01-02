package com.majyd.casa.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.CalendarEventItem
import com.majyd.casa.data.model.CalendarPlace
import com.majyd.casa.data.model.CalendarRecurrenceType
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import kotlin.math.min

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenPlan: (String) -> Unit = {},
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var managePlaces by remember { mutableStateOf(false) }
    var selectedOccurrence by remember { mutableStateOf<com.majyd.casa.data.model.CalendarOccurrence?>(null) }
    var pendingCancel by remember { mutableStateOf<com.majyd.casa.data.model.CalendarOccurrence?>(null) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    var draftOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.agenda_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            DomesticIcon(DomesticIcons.Back, contentDescription = "Volver", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    title = { Text("Agenda", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            DomesticIcon(DomesticIcons.Settings, contentDescription = "Ajustes de agenda")
                        }
                    },
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    CalendarMonthCard(
                        state = state,
                        onPrevious = viewModel::previousMonth,
                        onNext = viewModel::nextMonth,
                        onSelectDate = viewModel::selectDate,
                        onOpenDate = { selectedDay = it },
                        onLongPressDate = { if (!it.isBefore(LocalDate.now())) { viewModel.newEventFor(it); draftOpen = true } },
                    )
                }
                items(state.upcomingItems, key = { it.id }) { item ->
                    NextEventCard(item = item, onClick = {
                        when {
                            item.planId != null -> onOpenPlan(item.planId)
                            item.occurrence != null -> selectedOccurrence = item.occurrence
                        }
                    })
                }
                item {
                    Button(
                        onClick = { viewModel.newEvent(); draftOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DomesticIcon(DomesticIcons.Add, contentDescription = null)
                        Text("Nuevo evento", Modifier.padding(start = 8.dp), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
    selectedDay?.let { date ->
        CalendarDayDialog(
            date = date,
            items = buildCalendarAgendaDayItems(
                occurrences = state.occurrences.filter { it.occurrenceDate == date },
                plans = state.agendaPlans,
                activityStarts = state.agendaActivityStarts,
                date = date,
            ),
            people = state.household.people,
            onOpen = { selectedOccurrence = it; selectedDay = null },
            onOpenPlan = { planId -> onOpenPlan(planId); selectedDay = null },
            onEdit = { occurrence ->
                if (occurrence.source.recurrenceType == CalendarRecurrenceType.NONE) {
                    viewModel.editEvent(occurrence.source)
                } else {
                    viewModel.editOccurrence(occurrence)
                }
                selectedDay = null
                draftOpen = true
            },
            onDelete = { occurrence ->
                viewModel.deleteEventPermanently(occurrence.source)
                selectedDay = null
            },
            onDismiss = { selectedDay = null },
        )
    }
    if (draftOpen) {
        CalendarDraftDialog(
            state = state,
            viewModel = viewModel,
            onManagePlaces = { managePlaces = true },
            onSave = { viewModel.saveEvent { draftOpen = false } },
            onDismiss = { draftOpen = false; viewModel.clearDraft() },
        )
    }
    if (managePlaces) {
        PlaceManagerDialog(
            places = state.places,
            onSave = viewModel::savePlace,
            onDelete = viewModel::deletePlace,
            onSelect = { place -> viewModel.updateLocation(place.name); managePlaces = false },
            onDismiss = { managePlaces = false },
        )
    }
    selectedOccurrence?.let { occurrence ->
        CalendarEventDetailDialog(
            occurrence = occurrence,
            participantNames = state.household.people.filter { it.id in occurrence.source.participantIds }.map { it.name },
            onEdit = {
                if (occurrence.source.recurrenceType == CalendarRecurrenceType.NONE) {
                    viewModel.editEvent(occurrence.source)
                } else {
                    viewModel.editOccurrence(occurrence)
                }
                selectedOccurrence = null
                draftOpen = true
            },
            onDelete = { viewModel.deleteEventPermanently(occurrence.source); selectedOccurrence = null },
            onDismiss = { selectedOccurrence = null },
        )
    }
    pendingCancel?.let { occurrence ->
        AlertDialog(
            onDismissRequest = { pendingCancel = null },
            title = { Text("Cancelar aparicion") },
            text = { Text("Esta aparicion no volvera a mostrarse, pero la serie continuara.") },
            dismissButton = { TextButton(onClick = { pendingCancel = null }) { Text("No") } },
            confirmButton = { TextButton(onClick = { viewModel.cancelOccurrence(occurrence); pendingCancel = null }) { Text("Cancelar aparicion") } },
        )
    }
}

@Composable
private fun NextEventCard(
    item: CalendarUpcomingItem,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (item.planId != null) "Plan" else "Próximo evento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${item.date.dayOfMonth} de ${spanishMonth(item.date.month.value)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text(item.timeLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CalendarDayDialog(
    date: LocalDate,
    items: List<CalendarAgendaDayItem>,
    people: List<com.majyd.casa.data.model.Person>,
    onOpen: (com.majyd.casa.data.model.CalendarOccurrence) -> Unit,
    onOpenPlan: (String) -> Unit,
    onEdit: (com.majyd.casa.data.model.CalendarOccurrence) -> Unit,
    onDelete: (com.majyd.casa.data.model.CalendarOccurrence) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        title = { Text("${date.dayOfMonth} de ${spanishMonth(date.month.value)}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            if (items.isEmpty()) {
                Text("Sin eventos")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.id }) { item ->
                      val plan = item.plan
                      if (plan != null) {
                        PlanAgendaCard(
                            plan = plan,
                            referenceMinutes = item.referenceMinutes,
                            participantNames = people.filter { it.id in plan.participantIds }.map { it.name },
                            onClick = { onOpenPlan(plan.id) },
                        )
                      } else {
                        val occurrence = item.occurrence ?: return@items
                        Card(onClick = { onOpen(occurrence) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(occurrence.source.title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Text(if (occurrence.source.allDay) "Todo el día" else formatOccurrenceTime(occurrence), fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(onClick = { onEdit(occurrence) }) { Text("Editar", fontWeight = FontWeight.ExtraBold) }
                                    IconButton(onClick = { onDelete(occurrence) }) {
                                        DomesticIcon(DomesticIcons.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                      }
                    }
                }
            }
        },
        confirmButton = { FilledTonalButton(onClick = onDismiss) { Text("Cerrar", fontWeight = FontWeight.ExtraBold) } },
    )
}

@Composable
private fun PlanAgendaCard(plan: PlanItem, referenceMinutes: Int?, participantNames: List<String>, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Plan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    plan.departureMinutes != null -> "Salida %02d:%02d".format(plan.departureMinutes / 60, plan.departureMinutes % 60)
                    referenceMinutes != null -> "Primera actividad %02d:%02d".format(referenceMinutes / 60, referenceMinutes % 60)
                    else -> "Sin hora definida"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (participantNames.isNotEmpty()) {
                Text(participantNames.joinToString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CalendarDraftDialog(
    state: CalendarUiState,
    viewModel: CalendarViewModel,
    onManagePlaces: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                Image(painterResource(R.drawable.agenda_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (state.draft.eventId == null) "Nuevo evento" else "Editar evento", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    FilledTonalButton(onClick = onDismiss) { Text("Volver", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
                }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        state.error?.let { Text(it, Modifier.background(MaterialTheme.colorScheme.surface), color = MaterialTheme.colorScheme.error) }
                        CalendarDraftCard(
                            draft = state.draft,
                            onTitleChange = viewModel::updateTitle,
                            onNotesChange = viewModel::updateNotes,
                            onLocationChange = viewModel::updateLocation,
                            onManagePlaces = onManagePlaces,
                            onStartChange = viewModel::updateStartAt,
                            onEndChange = viewModel::updateEndAt,
                            onAllDayChange = viewModel::updateAllDay,
                            onReminderChange = viewModel::updateReminder,
                            onSave = onSave,
                            onClear = onDismiss,
                            people = state.household.people,
                            onParticipantsChange = viewModel::updateParticipants,
                            onRecurrenceChange = viewModel::updateRecurrence,
                            onRecurrenceIntervalChange = viewModel::updateRecurrenceInterval,
                            onToggleWeekday = viewModel::toggleRecurrenceWeekday,
                            onRecurrenceUntilChange = viewModel::updateRecurrenceUntil,
                            onRecurrenceCustomUnitChange = viewModel::updateRecurrenceCustomUnit,
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventDetailDialog(
    occurrence: com.majyd.casa.data.model.CalendarOccurrence,
    participantNames: List<String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        title = { Text(occurrence.source.title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (occurrence.source.allDay) "Todo el dia" else formatOccurrenceTime(occurrence), fontWeight = FontWeight.Bold)
                if (participantNames.isNotEmpty()) Text("Participantes: ${participantNames.joinToString(", ")}", fontWeight = FontWeight.Bold)
                if (occurrence.source.location.isNotBlank()) Text("Lugar: ${occurrence.source.location}", fontWeight = FontWeight.Bold)
                if (occurrence.source.notes.isNotBlank()) Text(occurrence.source.notes, fontWeight = FontWeight.Bold)
                if (occurrence.source.recurrenceType != CalendarRecurrenceType.NONE) Text("Repeticion: ${occurrence.source.recurrenceType.label}", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { FilledTonalButton(onClick = onDismiss) { Text("Cerrar", fontWeight = FontWeight.ExtraBold) } },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton(onClick = onEdit) { Text("Editar", fontWeight = FontWeight.ExtraBold) }
                FilledTonalButton(onClick = onDelete) { Text("Eliminar", fontWeight = FontWeight.ExtraBold) }
            }
        },
    )
}

@Composable
private fun CalendarMonthCard(
    state: CalendarUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    onLongPressDate: (LocalDate) -> Unit,
) {
    val first = state.displayedMonth.atDay(1)
    val today = LocalDate.now()
    val gridStart = first.minusDays((first.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onPrevious) { DomesticIcon(DomesticIcons.ChevronLeft, "Mes anterior") }
                Text("${spanishMonth(state.displayedMonth.month.value)} ${state.displayedMonth.year}", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onNext) { DomesticIcon(DomesticIcons.ChevronRight, "Mes siguiente") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("L", "M", "X", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
            }
            repeat(6) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { column ->
                        val date = gridStart.plusDays((row * 7L) + column)
                        val count = state.occurrences.count { it.occurrenceDate == date } + state.agendaPlans.count { it.dateEpochDay == date.toEpochDay() }
                        val selected = date == state.selectedDate
                        val inMonth = date.month == state.displayedMonth.month
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .then(if (date == today || selected) Modifier.border(
                                    if (selected) 2.dp else 1.dp, MaterialTheme.colorScheme.primary,
                                ) else Modifier)
                                .background(
                                    when {
                                        count > 0 -> MaterialTheme.colorScheme.errorContainer
                                        selected -> MaterialTheme.colorScheme.primary
                                        else -> androidx.compose.ui.graphics.Color.Transparent
                                    },
                                )
                                .combinedClickable(
                                    onClick = { onSelectDate(date); onOpenDate(date) },
                                    onLongClick = { onLongPressDate(date) },
                                )
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(date.dayOfMonth.toString(), color = if (count > 0) MaterialTheme.colorScheme.onErrorContainer else if (selected) MaterialTheme.colorScheme.onPrimary else if (inMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(if (count == 0) " " else "$count", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

private fun spanishMonth(month: Int): String = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
).getOrElse(month - 1) { "" }.replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarParticipantFilters(state: CalendarUiState, onToggle: (String) -> Unit, onClear: () -> Unit) {
    if (state.household.people.isEmpty()) return
    Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Filtrar por persona", fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onClear) { Text("Todos") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.household.people.forEach { person ->
                    FilterChip(selected = person.id in state.selectedParticipantIds, onClick = { onToggle(person.id) }, label = { Text(person.name) })
                }
            }
        }
    }
}

@Composable
private fun CalendarDraftCard(
    draft: CalendarDraft,
    onTitleChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onManagePlaces: () -> Unit,
    onStartChange: (String) -> Unit,
    onEndChange: (String) -> Unit,
    onAllDayChange: (Boolean) -> Unit,
    onReminderChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    people: List<com.majyd.casa.data.model.Person>,
    onParticipantsChange: (Set<String>) -> Unit,
    onRecurrenceChange: (CalendarRecurrenceType) -> Unit,
    onRecurrenceIntervalChange: (String) -> Unit,
    onToggleWeekday: (Int) -> Unit,
    onRecurrenceUntilChange: (String) -> Unit,
    onRecurrenceCustomUnitChange: (String) -> Unit,
) {
    Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)), shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Nuevo evento", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            OutlinedTextField(
                value = draft.title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Título") },
            )
            OutlinedTextField(
                value = draft.notes,
                onValueChange = onNotesChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notas") },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.location,
                    onValueChange = onLocationChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Lugar") },
                    singleLine = true,
                )
                IconButton(onClick = onManagePlaces) {
                    DomesticIcon(DomesticIcons.Location, contentDescription = "Elegir lugar")
                }
            }
            Text("Inicio", style = MaterialTheme.typography.labelLarge)
            CalendarDateWheelPicker(draft.startAt, onStartChange)
            CalendarTimeWheelPicker(draft.startAt, onStartChange)
            Text("Fin", style = MaterialTheme.typography.labelLarge)
            CalendarDateWheelPicker(draft.endAt, onEndChange)
            CalendarTimeWheelPicker(draft.endAt, onEndChange)
            OutlinedTextField(
                value = draft.reminderDaysBefore,
                onValueChange = onReminderChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Recordatorio días antes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Todo el dia")
                Switch(checked = draft.allDay, onCheckedChange = onAllDayChange)
            }
            Text("Participantes", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                people.forEach { person ->
                    FilterChip(selected = person.id in draft.participantIds, onClick = { onParticipantsChange(if (person.id in draft.participantIds) draft.participantIds - person.id else draft.participantIds + person.id) }, label = { Text(person.name) })
                }
            }
            Text("Repetición", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CalendarRecurrenceType.values().forEach { type ->
                    FilterChip(selected = draft.recurrenceType == type, onClick = { onRecurrenceChange(type) }, label = { Text(type.label) })
                }
            }
            if (draft.recurrenceType != CalendarRecurrenceType.NONE) {
                OutlinedTextField(draft.recurrenceInterval, onRecurrenceIntervalChange, Modifier.fillMaxWidth(), label = { Text("Intervalo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                if (draft.recurrenceType == CalendarRecurrenceType.CUSTOM) {
                    Text("Unidad del intervalo", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAYS" to "Días", "WEEKS" to "Semanas", "MONTHS" to "Meses", "YEARS" to "Años").forEach { (unit, label) ->
                            FilterChip(selected = draft.recurrenceCustomUnit == unit, onClick = { onRecurrenceCustomUnitChange(unit) }, label = { Text(label) })
                        }
                    }
                }
                if (draft.recurrenceType == CalendarRecurrenceType.WEEKLY) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to "L", 2 to "M", 3 to "X", 4 to "J", 5 to "V", 6 to "S", 7 to "D").forEach { (day, label) ->
                            FilterChip(selected = day in draft.recurrenceWeekdays, onClick = { onToggleWeekday(day) }, label = { Text(label) })
                        }
                    }
                }
                OutlinedTextField(draft.recurrenceUntil, onRecurrenceUntilChange, Modifier.fillMaxWidth(), label = { Text("Hasta (dd-MM-aaaa), opcional") }, singleLine = true)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSave) {
                    Text("Guardar")
                }
                Button(onClick = onClear) {
                    Text("Limpiar")
                }
            }
        }
    }
}

@Composable
private fun CalendarSection(
    title: String,
    events: List<CalendarEventItem>,
    onEdit: (CalendarEventItem) -> Unit,
    onDelete: (CalendarEventItem) -> Unit,
    restoreMode: Boolean,
    onRestore: ((CalendarEventItem) -> Unit)? = null,
    onDeletePermanently: ((CalendarEventItem) -> Unit)? = null,
    occurrences: List<com.majyd.casa.data.model.CalendarOccurrence> = emptyList(),
    onEditOccurrence: ((com.majyd.casa.data.model.CalendarOccurrence) -> Unit)? = null,
    onCancelOccurrence: ((com.majyd.casa.data.model.CalendarOccurrence) -> Unit)? = null,
    onOpenOccurrence: ((com.majyd.casa.data.model.CalendarOccurrence) -> Unit)? = null,
) {
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (events.isEmpty()) {
                Text("Sin eventos")
            } else {
                if (occurrences.isNotEmpty()) {
                    occurrences.forEach { occurrence ->
                        CalendarOccurrenceRow(occurrence, onEditOccurrence, onCancelOccurrence, onDelete) { onOpenOccurrence?.invoke(occurrence) }
                    }
                } else events.forEach { event ->
                    CalendarEventRow(event, onEdit, onDelete, restoreMode, onRestore, onDeletePermanently)
                }
            }
        }
    }
}

@Composable
private fun CalendarOccurrenceRow(
    occurrence: com.majyd.casa.data.model.CalendarOccurrence,
    onEdit: ((com.majyd.casa.data.model.CalendarOccurrence) -> Unit)?,
    onCancel: ((com.majyd.casa.data.model.CalendarOccurrence) -> Unit)?,
    onDelete: (CalendarEventItem) -> Unit,
    onOpen: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(occurrence.source.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(if (occurrence.source.allDay) "Todo el día" else formatOccurrenceTime(occurrence), style = MaterialTheme.typography.bodyMedium)
            if (occurrence.source.location.isNotBlank()) Text(occurrence.source.location, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (occurrence.source.recurrenceType != CalendarRecurrenceType.NONE) {
                    TextButton(onClick = { onEdit?.invoke(occurrence) }) { Text("Editar esta aparición") }
                    TextButton(onClick = { onCancel?.invoke(occurrence) }) { Text("Cancelar esta aparición") }
                } else {
                    TextButton(onClick = { onEdit?.invoke(occurrence) }) { Text("Editar") }
                    TextButton(onClick = onOpen) { Text("Eliminar") }
                }
            }
        }
    }
}

private fun formatOccurrenceTime(occurrence: com.majyd.casa.data.model.CalendarOccurrence): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    val zone = java.time.ZoneId.systemDefault()
    return "${formatter.format(java.time.Instant.ofEpochMilli(occurrence.startAt).atZone(zone))} - ${formatter.format(java.time.Instant.ofEpochMilli(occurrence.endAt).atZone(zone))}"
}

@Composable
private fun CalendarEventRow(
    event: CalendarEventItem,
    onEdit: (CalendarEventItem) -> Unit,
    onDelete: (CalendarEventItem) -> Unit,
    restoreMode: Boolean,
    onRestore: ((CalendarEventItem) -> Unit)?,
    onDeletePermanently: ((CalendarEventItem) -> Unit)?,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(formatEventTime(event), style = MaterialTheme.typography.bodyMedium)
            if (event.location.isNotBlank()) {
                Text(event.location, style = MaterialTheme.typography.bodySmall)
            }
            if (event.notes.isNotBlank()) {
                Text(event.notes, style = MaterialTheme.typography.bodySmall)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!restoreMode) {
                    AssistChip(onClick = { onEdit(event) }, label = { Text("Editar") })
                    IconButton(onClick = { onDelete(event) }) {
                        DomesticIcon(DomesticIcons.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                    }
                } else {
                    IconButton(onClick = { onRestore?.invoke(event) }) {
                        DomesticIcon(DomesticIcons.Restore, contentDescription = "Restaurar")
                    }
                    IconButton(onClick = { onDeletePermanently?.invoke(event) }) {
                        DomesticIcon(DomesticIcons.Delete, contentDescription = "Eliminar definitivamente", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private val calendarDateFormatter = DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT)

@Composable
private fun CalendarDateWheelPicker(value: String, onValueChange: (String) -> Unit) {
    val today = LocalDate.now()
    val selectedDate = runCatching { LocalDate.parse(value.take(10), calendarDateFormatter) }.getOrElse { LocalDate.now() }
    val yearRange = today.year..2100
    val selectedYear = selectedDate.year.coerceIn(yearRange.first, yearRange.last)
    val minimumMonth = if (selectedYear == today.year) today.monthValue else 1
    val selectedMonth = selectedDate.monthValue.coerceIn(minimumMonth, 12)
    val monthLength = LocalDate.of(selectedYear, selectedMonth, 1).lengthOfMonth()
    val minimumDay = if (selectedYear == today.year && selectedMonth == today.monthValue) today.dayOfMonth else 1
    val selectedDay = selectedDate.dayOfMonth.coerceIn(minimumDay, monthLength)
    fun safeDate(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day).let { date -> if (date.isBefore(today)) today else date }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        CalendarWheel("Dia", minimumDay..monthLength, selectedDay) { day ->
            onValueChange(updateCalendarDateTime(value, safeDate(selectedYear, selectedMonth, day)))
        }
        CalendarWheel("Mes", minimumMonth..12, selectedMonth) { month ->
            val day = min(selectedDay, LocalDate.of(selectedYear, month, 1).lengthOfMonth())
            onValueChange(updateCalendarDateTime(value, safeDate(selectedYear, month, day)))
        }
        CalendarWheel("Año", yearRange, selectedYear) { year ->
            val month = selectedMonth.coerceIn(if (year == today.year) today.monthValue else 1, 12)
            val day = min(selectedDay, LocalDate.of(year, month, 1).lengthOfMonth())
            onValueChange(updateCalendarDateTime(value, safeDate(year, month, day)))
        }
    }
}

@Composable
private fun CalendarTimeWheelPicker(value: String, onValueChange: (String) -> Unit) {
    val selectedTime = runCatching { LocalTime.parse(value.drop(11).take(5)) }.getOrElse { LocalTime.of(23, 59) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CalendarWheel("Hora", 0..23, selectedTime.hour, wrap = true, padded = true) { hour ->
            onValueChange(updateCalendarTime(value, hour, selectedTime.minute))
        }
        Text(":", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 8.dp))
        CalendarWheel("Minutos", 0..59, selectedTime.minute, wrap = true, padded = true) { minute ->
            onValueChange(updateCalendarTime(value, selectedTime.hour, minute))
        }
    }
}

@Composable
private fun CalendarWheel(label: String, range: IntRange, selected: Int, wrap: Boolean = false, padded: Boolean = false, onSelected: (Int) -> Unit) {
    val latestOnSelected = rememberUpdatedState(onSelected)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        AndroidView(
            modifier = Modifier.height(120.dp),
            factory = { context ->
                android.widget.NumberPicker(context).apply {
                    minValue = range.first
                    maxValue = range.last
                    displayedValues = if (padded) (range.first..range.last).map { "%02d".format(it) }.toTypedArray() else null
                    value = selected.coerceIn(range.first, range.last)
                    wrapSelectorWheel = wrap
                    setOnValueChangedListener { _, _, newValue -> latestOnSelected.value(newValue) }
                }
            },
            update = { picker ->
                picker.minValue = range.first
                picker.maxValue = range.last
                picker.displayedValues = if (padded) (range.first..range.last).map { "%02d".format(it) }.toTypedArray() else null
                picker.wrapSelectorWheel = wrap
                val safeSelected = selected.coerceIn(range.first, range.last)
                if (picker.value != safeSelected) picker.value = safeSelected
            },
        )
    }
}

private fun updateCalendarDateTime(value: String, date: LocalDate): String {
    val time = value.drop(11).take(5).ifBlank { "23:59" }
    return "${date.format(calendarDateFormatter)} $time"
}

private fun updateCalendarTime(value: String, hour: Int, minute: Int): String {
    val date = runCatching { LocalDate.parse(value.take(10), calendarDateFormatter) }.getOrElse { LocalDate.now() }
    return "${date.format(calendarDateFormatter)} %02d:%02d".format(hour, minute)
}

@Composable
private fun PlaceManagerDialog(places: List<CalendarPlace>, onSave: (String?, String) -> Unit, onDelete: (CalendarPlace) -> Unit, onSelect: (CalendarPlace) -> Unit, onDismiss: () -> Unit) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lugares guardados") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                places.forEach { place ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onSelect(place) }, modifier = Modifier.weight(1f)) { Text(place.name) }
                        TextButton(onClick = { editingId = place.id; name = place.name }) { Text("Editar") }
                        IconButton(onClick = { onDelete(place) }) {
                            DomesticIcon(DomesticIcons.Delete, contentDescription = "Eliminar lugar", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(if (editingId == null) "Nuevo lugar" else "Editar lugar") }, singleLine = true)
                Button(onClick = { onSave(editingId, name); editingId = null; name = "" }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (editingId == null) "Guardar lugar" else "Guardar cambio") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

private fun formatEventTime(event: CalendarEventItem): String {
    val formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm")
    val zone = java.time.ZoneId.systemDefault()
    val start = formatter.format(java.time.Instant.ofEpochMilli(event.startAt).atZone(zone))
    val end = formatter.format(java.time.Instant.ofEpochMilli(event.endAt).atZone(zone))
    return if (event.allDay) {
        "Todo el dia - $start"
    } else {
        "$start -> $end"
    }
}
