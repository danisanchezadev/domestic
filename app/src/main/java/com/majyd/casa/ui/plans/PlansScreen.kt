package com.majyd.casa.ui.plans

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.trips.TripTimeInput
import com.majyd.casa.ui.trips.TripTimeRules
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun PlansScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    viewModel: PlansViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    var selectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var currentDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            currentDay = now.toLocalDate().toEpochDay()
            val nextDay = now.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault())
            delay(Duration.between(now, nextDay).toMillis().coerceAtLeast(1L))
        }
    }
    val selectedPlan = state.plans.firstOrNull { it.id == selectedPlanId }
    if (selectedPlanId != null && selectedPlan == null && !creating) selectedPlanId = null

    BackHandler(enabled = creating || editing || selectedPlanId != null) {
        when {
            editing -> editing = false
            creating -> creating = false
            else -> selectedPlanId = null
        }
    }

    when {
        creating || editing -> PlanFormScreen(
            plan = if (editing) selectedPlan else null,
            people = state.household.people,
            saving = saving,
            error = operationError,
            onClearError = viewModel::clearError,
            onCancel = { creating = false; editing = false },
            onSave = { name, date, participants, departure, agenda ->
                viewModel.save(if (editing) selectedPlan else null, name, date, participants, departure, agenda) {
                    creating = false
                    editing = false
                }
            },
            colorTheme = preferences.colorTheme,
        )
        selectedPlan != null -> PlanDetailScreen(
            plan = selectedPlan,
            activities = viewModel.activities(selectedPlan.id),
            preparation = viewModel.preparation(selectedPlan.id),
            saving = saving,
            error = operationError,
            onClearError = viewModel::clearError,
            onBack = { selectedPlanId = null },
            onEdit = { editing = true },
            onDelete = { viewModel.delete(selectedPlan.id) { selectedPlanId = null } },
            viewModel = viewModel,
            colorTheme = preferences.colorTheme,
        )
        else -> PlanListScreen(
            plans = state.plans,
            activitySummaries = state.activitySummaries,
            people = state.household.people,
            today = currentDay,
            loading = state.loading,
            loaded = state.loaded,
            loadError = state.loadError,
            colorTheme = preferences.colorTheme,
            onBack = onBack,
            onCreate = { creating = true },
            onOpen = { selectedPlanId = it.id },
        )
    }
}

@Composable
private fun PlanListScreen(
    plans: List<PlanItem>,
    activitySummaries: Map<String, com.majyd.casa.data.model.PlanActivitySummary>,
    people: List<com.majyd.casa.data.model.Person>,
    today: Long,
    loading: Boolean,
    loaded: Boolean,
    loadError: String?,
    colorTheme: ColorTheme,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (PlanItem) -> Unit,
) {
    val header = themedHeader(colorTheme)
    val todayPlans = plans.filter { it.dateEpochDay == today }.sortedWith(
        compareBy<PlanItem> { relevantStart(it, activitySummaries) ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    val upcoming = plans.filter { it.dateEpochDay > today }.sortedWith(
        compareBy<PlanItem> { it.dateEpochDay }
            .thenBy { relevantStart(it, activitySummaries) ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    val completed = plans.filter { it.dateEpochDay < today }.sortedWith(
        compareByDescending<PlanItem> { it.dateEpochDay }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))) {
                Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    DomesticIcon(DomesticIcons.Back, "Volver")
                }
                Text("Planes", Modifier.align(Alignment.TopStart).padding(start = 58.dp, top = 24.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                FilledIconButton(onClick = onCreate, modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    DomesticIcon(DomesticIcons.Add, "Nuevo plan")
                }
            }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        loadError?.let { message -> item { Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) } }
        if (loaded && loadError == null && plans.isEmpty()) item {
            Text("Todavía no hay planes. Pulsa + para crear uno.", Modifier.padding(horizontal = 16.dp, vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (todayPlans.isNotEmpty()) item { SectionTitle("Hoy") }
        items(todayPlans, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], onClick = { onOpen(plan) }) }
        if (upcoming.isNotEmpty()) item { SectionTitle("Próximos") }
        items(upcoming, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], onClick = { onOpen(plan) }) }
        if (completed.isNotEmpty()) item { SectionTitle("Realizados") }
        items(completed, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], onClick = { onOpen(plan) }) }
    }
}

@Composable
private fun PlanCard(
    plan: PlanItem,
    people: List<com.majyd.casa.data.model.Person>,
    summary: com.majyd.casa.data.model.PlanActivitySummary?,
    onClick: () -> Unit,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val start = relevantStart(plan, mapOfNotNull(plan.id, summary))
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(LocalDate.ofEpochDay(plan.dateEpochDay).format(formatter), color = MaterialTheme.colorScheme.onSurfaceVariant)
            val names = people.filter { it.id in plan.participantIds }.joinToString { it.name }
            if (names.isNotBlank()) Text(names, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val detail = buildList {
                if (summary != null && summary.count > 0) add("${summary.count} actividades")
                if (start != null) add("${if (plan.departureMinutes != null) "Salida" else "Inicio de actividades"} ${TripTimeRules.format(start)}")
            }.joinToString(" · ")
            if (detail.isNotEmpty()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlanFormScreen(
    plan: PlanItem?,
    people: List<com.majyd.casa.data.model.Person>,
    saving: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onCancel: () -> Unit,
    onSave: (String, Long, Set<String>, Int?, Boolean) -> Unit,
    colorTheme: ColorTheme,
) {
    var name by rememberSaveable(plan?.id) { mutableStateOf(plan?.name.orEmpty()) }
    var date by rememberSaveable(plan?.id) { mutableLongStateOf(plan?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var participants by rememberSaveable(plan?.id) { mutableStateOf(plan?.participantIds.orEmpty()) }
    var departureHour by rememberSaveable(plan?.id) { mutableStateOf(plan?.departureMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var departureMinute by rememberSaveable(plan?.id) { mutableStateOf(plan?.departureMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var agenda by rememberSaveable(plan?.id) { mutableStateOf(plan?.showInAgenda ?: true) }
    var datePicker by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val timeError = TripTimeRules.validationMessage(departureHour, departureMinute)
    Scaffold(topBar = { FormHeader(if (plan == null) "Nuevo plan" else "Editar plan", onCancel) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 18.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it; localError = null; onClearError() }, modifier = Modifier.fillMaxWidth(), label = { Text("Nombre del plan") }, singleLine = true, isError = localError != null)
            OutlinedButton(onClick = { datePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Fecha · ${LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}") }
            TripTimeInput("Hora de salida (opcional)", departureHour, departureMinute, { departureHour = it; onClearError() }, { departureMinute = it; onClearError() }, testPrefix = "plan-departure", errorMessage = timeError)
            Text("Participantes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            people.forEach { person -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(person.id in participants, { checked -> participants = if (checked) participants + person.id else participants - person.id })
                Text(person.name, Modifier.weight(1f))
            } }
            if (plan?.participantIds?.any { id -> people.none { it.id == id } } == true) {
                Text("Hay participantes guardados que ya no están disponibles. Se conservarán si no los modificas.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Mostrar en Agenda"); Text("La integración estará disponible en PLA04.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Switch(agenda, { agenda = it })
            }
            (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onCancel, enabled = !saving, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                androidx.compose.material3.Button(onClick = {
                    val normalized = name.trim()
                    val minutes = TripTimeRules.toMinutes(departureHour, departureMinute)
                    localError = when {
                        normalized.isEmpty() -> "Escribe el nombre del plan."
                        normalized.length > 120 -> "El nombre no puede superar 120 caracteres."
                        timeError != null -> timeError
                        else -> null
                    }
                    if (localError == null) onSave(normalized, date, participants, minutes, agenda)
                }, enabled = !saving, modifier = Modifier.weight(1f)) {
                    if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Guardar")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (datePicker) DomesticDatePickerDialog(date, onDateSelected = { date = it; datePicker = false }, onDismiss = { datePicker = false })
}

@Composable
private fun PlanDetailScreen(
    plan: PlanItem,
    activities: kotlinx.coroutines.flow.Flow<List<PlanActivityItem>?>,
    preparation: kotlinx.coroutines.flow.Flow<List<PlanPreparationItem>?>,
    saving: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    viewModel: PlansViewModel,
    colorTheme: ColorTheme,
) {
    val observedActivities by activities.collectAsStateWithLifecycle(initialValue = null)
    val observedPreparation by preparation.collectAsStateWithLifecycle(initialValue = null)
    val activityItems = observedActivities.orEmpty()
    val preparationItems = observedPreparation.orEmpty()
    var deleteConfirmation by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<PlanActivityItem?>(null) }
    var activityEditorOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<PlanPreparationItem?>(null) }
    var taskEditorOpen by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(150.dp)) {
                Image(painterResource(themedHeader(colorTheme)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) { DomesticIcon(DomesticIcons.Back, "Volver a Planes") }
                Row(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    IconButton(onClick = onEdit) { DomesticIcon(DomesticIcons.Edit, "Editar plan") }
                    IconButton(onClick = { deleteConfirmation = true }) { DomesticIcon(DomesticIcons.Delete, "Eliminar plan", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(plan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(LocalDate.ofEpochDay(plan.dateEpochDay).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy", Locale("es"))).replaceFirstChar { it.titlecase(Locale("es")) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (observedPreparation == null || observedActivities == null) item {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        if (observedPreparation != null && preparationItems.isEmpty()) item { TextButton(onClick = { editingTask = null; taskEditorOpen = true }, Modifier.padding(start = 8.dp)) { Text("Añadir preparación") } }
        else if (observedPreparation != null) {
            item { DetailSectionHeader("Preparación", "Añadir", { editingTask = null; taskEditorOpen = true }) }
            items(preparationItems, key = { "prep-${it.id}" }) { item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(item.completed, { viewModel.togglePreparation(item) })
                    Text(item.name, Modifier.weight(1f))
                    IconButton(onClick = { editingTask = item; taskEditorOpen = true }) { DomesticIcon(DomesticIcons.Edit, "Editar tarea") }
                }
            }
        }
        item { DetailSectionHeader("Itinerario", "Añadir actividad", { editingActivity = null; activityEditorOpen = true }) }
        if (plan.departureMinutes != null) item {
            Text("${TripTimeRules.format(plan.departureMinutes)} · Salida", Modifier.padding(start = 22.dp, top = 4.dp, bottom = 8.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        if (observedActivities != null && activityItems.isEmpty()) item { Text("Todavía no hay actividades", Modifier.padding(horizontal = 20.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(activityItems, key = { "activity-${it.id}" }) { item ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(item.completed, { viewModel.toggleActivity(item) })
                Column(Modifier.weight(1f)) {
                    Text(item.startMinutes?.let(TripTimeRules::format) ?: "Sin hora", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(item.name, fontWeight = FontWeight.SemiBold)
                    if (item.endMinutes != null) Text("Hasta ${TripTimeRules.format(item.endMinutes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { editingActivity = item; activityEditorOpen = true }) { DomesticIcon(DomesticIcons.Edit, "Editar actividad") }
            }
        }
        error?.let { message -> item { Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) } }
    }
    if (deleteConfirmation) AlertDialog(onDismissRequest = { deleteConfirmation = false }, title = { Text("Eliminar plan") }, text = { Text("Se eliminará este plan y dejará de mostrarse en Planes.") }, confirmButton = { TextButton(enabled = !saving, onClick = { onDelete(); deleteConfirmation = false }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { deleteConfirmation = false }) { Text("Cancelar") } })
    if (activityEditorOpen) ActivityEditorDialog(editingActivity, saving, error, onClearError, onCancel = { activityEditorOpen = false }, onDelete = { item -> viewModel.removeActivity(item.id) { activityEditorOpen = false } }, onSave = { name, start, end, notes -> viewModel.saveActivity(editingActivity, plan.id, name, start, end, notes) { activityEditorOpen = false } })
    if (taskEditorOpen) PreparationEditorDialog(editingTask, saving, error, onClearError, onCancel = { taskEditorOpen = false }, onDelete = { item -> viewModel.removePreparation(item.id) { taskEditorOpen = false } }, onSave = { name -> viewModel.savePreparation(editingTask, plan.id, name) { taskEditorOpen = false } })
}

@Composable
private fun ActivityEditorDialog(
    item: PlanActivityItem?, saving: Boolean, error: String?, clearError: () -> Unit,
    onCancel: () -> Unit, onDelete: (PlanActivityItem) -> Unit,
    onSave: (String, Int?, Int?, String) -> Unit,
) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var notes by rememberSaveable(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var startHour by rememberSaveable(item?.id) { mutableStateOf(item?.startMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var startMinute by rememberSaveable(item?.id) { mutableStateOf(item?.startMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var endHour by rememberSaveable(item?.id) { mutableStateOf(item?.endMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var endMinute by rememberSaveable(item?.id) { mutableStateOf(item?.endMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val startError = TripTimeRules.validationMessage(startHour, startMinute)
    val endError = TripTimeRules.validationMessage(endHour, endMinute)
    AlertDialog(onDismissRequest = onCancel, title = { Text(if (item == null) "Nueva actividad" else "Editar actividad") }, text = {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it; localError = null; clearError() }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TripTimeInput("Hora de inicio (opcional)", startHour, startMinute, { startHour = it; clearError() }, { startMinute = it; clearError() }, testPrefix = "plan-activity-start", errorMessage = startError)
            TripTimeInput("Hora de finalización (opcional)", endHour, endMinute, { endHour = it; clearError() }, { endMinute = it; clearError() }, testPrefix = "plan-activity-end", errorMessage = endError)
            OutlinedTextField(notes, { notes = it; clearError() }, label = { Text("Notas (opcional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = {
        TextButton(enabled = !saving, onClick = {
            val start = TripTimeRules.toMinutes(startHour, startMinute)
            val end = TripTimeRules.toMinutes(endHour, endMinute)
            localError = when {
                name.isBlank() -> "Escribe el nombre de la actividad."
                startError != null -> startError
                endError != null -> endError
                end != null && start == null -> "Indica una hora de inicio para usar la hora de finalización."
                start != null && end != null && end <= start -> "La hora de finalización debe ser posterior al inicio."
                else -> null
            }
            if (localError == null) onSave(name.trim(), start, end, notes.trim())
        }) { Text(if (saving) "Guardando…" else "Guardar") }
    }, dismissButton = {
        Row { if (item != null) TextButton(enabled = !saving, onClick = { confirmDelete = true }) { DomesticIcon(DomesticIcons.Delete, "Eliminar actividad", tint = MaterialTheme.colorScheme.error) }; TextButton(enabled = !saving, onClick = onCancel) { Text("Cancelar") } }
    })
    if (confirmDelete && item != null) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Eliminar actividad") }, text = { Text("¿Quieres eliminar esta actividad?") }, confirmButton = { TextButton(enabled = !saving, onClick = { onDelete(item); confirmDelete = false }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } })
}

@Composable
private fun PreparationEditorDialog(
    item: PlanPreparationItem?, saving: Boolean, error: String?, clearError: () -> Unit,
    onCancel: () -> Unit, onDelete: (PlanPreparationItem) -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onCancel, title = { Text(if (item == null) "Añadir preparación" else "Editar tarea") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it; localError = null; clearError() }, modifier = Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true)
            (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(enabled = !saving, onClick = { if (name.isBlank()) localError = "Escribe el nombre de la tarea." else onSave(name.trim()) }) { Text(if (saving) "Guardando…" else "Guardar") } }, dismissButton = {
        Row { if (item != null) TextButton(enabled = !saving, onClick = { confirmDelete = true }) { DomesticIcon(DomesticIcons.Delete, "Eliminar tarea", tint = MaterialTheme.colorScheme.error) }; TextButton(enabled = !saving, onClick = onCancel) { Text("Cancelar") } }
    })
    if (confirmDelete && item != null) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Eliminar tarea") }, text = { Text("¿Quieres eliminar esta tarea de preparación?") }, confirmButton = { TextButton(enabled = !saving, onClick = { onDelete(item); confirmDelete = false }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } })
}

@Composable
private fun DetailSectionHeader(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { DomesticIcon(DomesticIcons.Add, null); Text(action) }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FormHeader(title: String, onBack: () -> Unit) {
    androidx.compose.material3.TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") } })
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
}

private fun relevantStart(plan: PlanItem, summaries: Map<String, com.majyd.casa.data.model.PlanActivitySummary>): Int? =
    plan.departureMinutes ?: summaries[plan.id]?.firstStartMinutes

private fun mapOfNotNull(key: String, value: com.majyd.casa.data.model.PlanActivitySummary?): Map<String, com.majyd.casa.data.model.PlanActivitySummary> =
    if (value == null) emptyMap() else mapOf(key to value)

private fun themedHeader(theme: ColorTheme): Int = when (theme) {
    ColorTheme.PURPLE -> R.drawable.travel_header_purple
    ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    else -> R.drawable.travel_header_green
}
