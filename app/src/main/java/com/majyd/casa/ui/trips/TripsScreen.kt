package com.majyd.casa.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(onBack: () -> Unit, viewModel: TripsViewModel = hiltViewModel()) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val household by viewModel.household.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TripItem?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val current = trips.firstOrNull { it.id == selected }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (current == null) "Viajes" else current.name) },
                navigationIcon = {
                    IconButton(onClick = { if (current != null) selected = null else onBack() }) {
                        Icon(Icons.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    if (current == null) {
                        IconButton(onClick = { editing = TripItem("", "", "", null, null, emptySet(), "") }) {
                            Icon(Icons.Filled.Add, "Nuevo viaje")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (current == null) TripList(trips, Modifier.fillMaxSize().padding(padding), { selected = it.id }, { editing = it }, { viewModel.deleteTrip(it.id) })
        else TripDetail(current, viewModel, Modifier.fillMaxSize().padding(padding))
    }
    editing?.let { form ->
        TripEditor(form, household.people, { editing = null }, { name, destination, start, end, notes, participants -> viewModel.saveTrip(form.id.takeIf { it.isNotBlank() }, name, destination, start, end, participants, notes) { editing = null } })
    }
}

@Composable private fun TripList(trips: List<TripItem>, modifier: Modifier, onOpen: (TripItem) -> Unit, onEdit: (TripItem) -> Unit, onDelete: (TripItem) -> Unit) {
    val groups = listOf(TripStatus.UPCOMING to "Próximos viajes", TripStatus.IN_PROGRESS to "Viajes en curso", TripStatus.COMPLETED to "Viajes realizados")
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (trips.isEmpty()) item { Text("Todavía no hay viajes. Crea el primero para organizarlo.", Modifier.padding(top = 24.dp)) }
        groups.forEach { (status, title) ->
            val entries = trips.filter { tripStatus(it) == status }
            if (entries.isNotEmpty()) { item { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }; items(entries, key = { it.id }) { trip -> TripCard(trip, onOpen, onEdit, onDelete) } }
        }
        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable private fun TripCard(trip: TripItem, onOpen: (TripItem) -> Unit, onEdit: (TripItem) -> Unit, onDelete: (TripItem) -> Unit) {
    Card(onClick = { onOpen(trip) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Map, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(trip.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); if (trip.destination.isNotBlank()) Text(trip.destination); Text(trip.dateLabel()) }
            IconButton(onClick = { onEdit(trip) }) { Icon(Icons.Filled.Edit, "Editar") }
            IconButton(onClick = { onDelete(trip) }) { Icon(Icons.Filled.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable private fun TripDetail(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val preparation by viewModel.preparation(trip.id).collectAsStateWithLifecycle()
    val luggage by viewModel.luggage(trip.id).collectAsStateWithLifecycle()
    val activities by viewModel.activities(trip.id).collectAsStateWithLifecycle()
    var addPreparation by remember { mutableStateOf(false) }; var addLuggage by remember { mutableStateOf(false) }; var addActivity by remember { mutableStateOf(false) }; var catalog by remember { mutableStateOf(false) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(trip.destination.ifBlank { "Destino pendiente" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(trip.dateLabel()); Text("Estado: ${tripStatusLabel(trip)}") }
        item { SectionTitle("Preparación", Icons.Filled.TaskAlt) { catalog = true } }
        if (preparation.isEmpty()) item { Text("No hay preparativos todavía.") }
        items(preparation, key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.completed, { viewModel.togglePreparation(item) }); Text(item.name, Modifier.weight(1f)); Text(item.category, style = MaterialTheme.typography.labelMedium) } }
        item { SectionTitle("Equipaje", Icons.Filled.Luggage) { addLuggage = true } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { TextButton(onClick = { listOf("Ropa interior", "Camisetas", "Pijama", "Cepillo de dientes", "Documentación", "Cargadores").forEach { viewModel.addLuggageIfMissing(trip.id, luggage, it) } }) { Text("General") }; TextButton(onClick = { listOf("Abrigo", "Guantes", "Gorro", "Calzado impermeable").forEach { viewModel.addLuggageIfMissing(trip.id, luggage, it) } }) { Text("Frío") }; TextButton(onClick = { listOf("Ropa ligera", "Bañador", "Gafas de sol", "Protector solar").forEach { viewModel.addLuggageIfMissing(trip.id, luggage, it) } }) { Text("Calor") } } }
        if (luggage.isEmpty()) item { Text("No hay artículos de equipaje todavía.") }
        items(luggage, key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.prepared, { viewModel.toggleLuggage(item) }); Text("${item.name} x${item.quantity}", Modifier.weight(1f)) } }
        item { SectionTitle("Itinerario", Icons.Filled.Map) { addActivity = true } }
        if (activities.isEmpty()) item { Text("No hay actividades todavía.") }
        items(activities, key = { it.id }) { activity -> Text("${activity.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora"}  ${activity.title}${activity.location.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}") }
        item { Spacer(Modifier.size(24.dp)) }
    }
    if (addPreparation) SimpleAddDialog("Añadir preparativo", "Nombre", { addPreparation = false }) { viewModel.addPreparation(trip.id, it, "General") }
    if (addLuggage) SimpleAddDialog("Añadir equipaje", "Artículo", { addLuggage = false }) { viewModel.addLuggage(trip.id, it, 1) }
    if (addActivity) ActivityDialog({ addActivity = false }) { title, time, location -> viewModel.addActivity(trip.id, 0, time, title, "Actividad", location) }
    if (catalog) PreparationCatalog(preparation, { catalog = false }) { name, category -> viewModel.addPreparationIfMissing(trip.id, preparation, name, category) }
}

private val preparationCatalog = listOf("Documentación personal" to listOf("DNI de los participantes", "Pasaportes", "Copias de documentación", "Permiso de conducir"), "Salud y seguros" to listOf("Seguro médico de viaje", "Medicación habitual", "Botiquín", "Tarjeta sanitaria europea"), "Transporte principal" to listOf("Billetes de ida", "Billetes de vuelta", "Facturación online", "Tarjetas de embarque"), "Alojamiento" to listOf("Reserva del alojamiento", "Horario de entrada", "Horario de salida", "Dirección y contacto del alojamiento"), "Dinero" to listOf("Presupuesto del viaje", "Tarjetas bancarias", "Dinero en efectivo"), "Tecnología" to listOf("Cargadores", "Baterías externas", "Mapas descargados", "Teléfonos de emergencia"), "Equipaje" to listOf("Preparar equipaje", "Ropa adecuada al clima", "Productos de higiene"), "Preparación del hogar" to listOf("Cuidado de mascotas", "Vaciar basura", "Seguridad de puertas y ventanas"))

@Composable private fun PreparationCatalog(existing: List<com.majyd.casa.data.model.TripPreparationItem>, onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Catálogo de comprobaciones") }, text = { LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) { preparationCatalog.forEach { (category, entries) -> item { Text(category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }; items(entries) { name -> val added = existing.any { it.name.equals(name, ignoreCase = true) }; TextButton(onClick = { onAdd(name, category) }, enabled = !added, modifier = Modifier.fillMaxWidth()) { Text(if (added) "✓ $name" else name) } } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } })
}

@Composable private fun SectionTitle(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onAdd: () -> Unit) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Text(title, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, "Añadir") } } }

@Composable private fun SimpleAddDialog(title: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) { var value by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true) }, confirmButton = { Button(onClick = { onSave(value); onDismiss() }, enabled = value.isNotBlank()) { Text("Guardar") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }) }

@Composable private fun ActivityDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) { var title by remember { mutableStateOf("") }; var time by remember { mutableStateOf("") }; var location by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Añadir actividad") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(title, { title = it }, label = { Text("Actividad") }); OutlinedTextField(time, { time = it }, label = { Text("Hora HH:mm") }); OutlinedTextField(location, { location = it }, label = { Text("Lugar") }) } }, confirmButton = { Button(onClick = { onSave(title, time, location); onDismiss() }, enabled = title.isNotBlank()) { Text("Guardar") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }) }

@Composable private fun TripEditor(trip: TripItem, people: List<com.majyd.casa.data.model.Person>, onDismiss: () -> Unit, onSave: (String, String, String, String, String, Set<String>) -> Unit) { var name by remember { mutableStateOf(trip.name) }; var destination by remember { mutableStateOf(trip.destination) }; var start by remember { mutableStateOf(trip.startDate?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }; var end by remember { mutableStateOf(trip.endDate?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }; var notes by remember { mutableStateOf(trip.notes) }; var selected by remember { mutableStateOf(trip.participantIds) }; AlertDialog(onDismissRequest = onDismiss, title = { Text(if (trip.id.isBlank()) "Nuevo viaje" else "Editar viaje") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(name, { name = it }, label = { Text("Nombre") }); OutlinedTextField(destination, { destination = it }, label = { Text("Destino") }); OutlinedTextField(start, { start = it }, label = { Text("Inicio (AAAA-MM-DD)") }); OutlinedTextField(end, { end = it }, label = { Text("Fin (AAAA-MM-DD)") }); if (people.isNotEmpty()) { Text("Participantes", fontWeight = FontWeight.Bold); people.forEach { person -> androidx.compose.material3.Checkbox(checked = person.id in selected, onCheckedChange = { selected = if (it) selected + person.id else selected - person.id }); Text(person.name) } }; OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }) } }, confirmButton = { Button(onClick = { onSave(name, destination, start, end, notes, selected) }, enabled = name.isNotBlank()) { Text("Guardar") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }) }

private fun tripStatus(trip: TripItem): TripStatus { val today = LocalDate.now().toEpochDay(); return if (trip.startDate == null || trip.endDate == null) TripStatus.PLANNING else when { today < trip.startDate -> TripStatus.UPCOMING; today > trip.endDate -> TripStatus.COMPLETED; else -> TripStatus.IN_PROGRESS } }
private fun tripStatusLabel(trip: TripItem) = when (tripStatus(trip)) { TripStatus.PLANNING -> "En planificación"; TripStatus.UPCOMING -> "Próximo"; TripStatus.IN_PROGRESS -> "En curso"; TripStatus.COMPLETED -> "Realizado" }
private fun TripItem.dateLabel(): String = if (startDate == null || endDate == null) "Fechas pendientes" else "${LocalDate.ofEpochDay(startDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))} - ${LocalDate.ofEpochDay(endDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}"
