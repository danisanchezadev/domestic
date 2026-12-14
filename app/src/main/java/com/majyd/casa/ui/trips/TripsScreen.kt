package com.majyd.casa.ui.trips

import androidx.activity.compose.BackHandler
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
import com.majyd.casa.data.model.TripPreparationRules
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(onBack: () -> Unit, viewModel: TripsViewModel = hiltViewModel()) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val household by viewModel.household.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TripItem?>(null) }
    var deleteCandidate by remember { mutableStateOf<TripItem?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var section by rememberSaveable { mutableStateOf("detail") }
    val current = trips.firstOrNull { it.id == selected }
    BackHandler {
        if (current != null && section == "catalog") section = "preparation"
        else if (current != null && section == "luggage") section = "preparation"
        else if (current != null && section != "detail") section = "detail"
        else if (current != null) selected = null
        else onBack()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (current == null) "Viajes" else current.name) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (current != null && section == "catalog") section = "preparation"
                        else if (current != null && section == "luggage") section = "preparation"
                        else if (current != null && section != "detail") section = "detail"
                        else if (current != null) selected = null
                        else onBack()
                    }) {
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
        if (current == null) {
            TripList(trips, Modifier.fillMaxSize().padding(padding), { selected = it.id; section = "detail" }, { editing = it }, { deleteCandidate = it })
        } else {
            when (section) {
                "preparation" -> PreparationScreen(current, viewModel, Modifier.fillMaxSize().padding(padding), { section = "catalog" }, { section = "luggage" })
                "luggage" -> LuggageScreen(current, viewModel, Modifier.fillMaxSize().padding(padding))
                "itinerary" -> ItineraryScreen(current, viewModel, Modifier.fillMaxSize().padding(padding))
                "catalog" -> CatalogScreen(current, viewModel, Modifier.fillMaxSize().padding(padding))
                else -> TripDetail(current, Modifier.fillMaxSize().padding(padding), { section = "preparation" }, { section = "itinerary" })
            }
        }
    }
    editing?.let { form ->
        TripEditor(form, household.people, { editing = null }, { name, destination, start, end, notes, participants -> viewModel.saveTrip(form.id.takeIf { it.isNotBlank() }, name, destination, start, end, participants, notes) { editing = null } })
    }
    deleteCandidate?.let { trip ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Eliminar viaje") },
            text = { Text("¿Quieres eliminar ${trip.name} y sus datos asociados?") },
            confirmButton = { Button(onClick = { viewModel.deleteTrip(trip.id); deleteCandidate = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") } },
        )
    }
}

@Composable private fun TripList(trips: List<TripItem>, modifier: Modifier, onOpen: (TripItem) -> Unit, onEdit: (TripItem) -> Unit, onDelete: (TripItem) -> Unit) {
    val groups = listOf(TripStatus.PLANNING to "Próximos viajes", TripStatus.UPCOMING to "Próximos viajes", TripStatus.IN_PROGRESS to "Viajes en curso", TripStatus.COMPLETED to "Viajes realizados")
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

@Composable private fun TripDetail(trip: TripItem, modifier: Modifier, onPreparation: () -> Unit, onItinerary: () -> Unit) {
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(trip.destination.ifBlank { "Destino pendiente" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(trip.dateLabel()); Text("Estado: ${tripStatusLabel(trip)}") }
        item { Button(onClick = onPreparation, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.TaskAlt, null); Text("Preparación", Modifier.padding(start = 8.dp)) } }
        item { Button(onClick = onItinerary, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Map, null); Text("Itinerario", Modifier.padding(start = 8.dp)) } }
        item { Text("La información general del viaje se muestra arriba. Reservas y servicios aún no están disponibles.", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable private fun PreparationScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier, onCatalog: () -> Unit, onLuggage: () -> Unit) {
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val preparation by preparationFlow.collectAsStateWithLifecycle()
    var custom by remember { mutableStateOf(false) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Preparación", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = onCatalog) { Text("Revisar catálogo") }; Button(onClick = { custom = true }) { Text("Añadir preparativo") } } }
        item { Text("Preparativos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (preparation.isEmpty()) item { Text("No hay preparativos todavía.") }
        items(preparation, key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.completed, { viewModel.togglePreparation(item) }); Text(item.name, Modifier.weight(1f)); Text(item.category, style = MaterialTheme.typography.labelMedium) } }
        item { Button(onClick = onLuggage, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Luggage, contentDescription = null); Text("Equipaje", Modifier.padding(start = 8.dp)) } }
        item { Spacer(Modifier.size(20.dp)) }
    }
    if (custom) CustomPreparationDialog { name, category -> if (name.isNotBlank()) viewModel.addPreparation(trip.id, name, category); custom = false }
}

@Composable private fun LuggageScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val luggageFlow = remember(trip.id) { viewModel.luggage(trip.id) }
    val luggage by luggageFlow.collectAsStateWithLifecycle()
    var custom by remember { mutableStateOf(false) }
    val addPreset: (List<String>, String) -> Unit = { names, prefix -> names.forEach { name -> viewModel.addLuggageIfMissing(trip.id, luggage, name, "$prefix:${name.lowercase()}") } }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Equipaje", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { addPreset(listOf("Ropa interior", "Camisetas", "Pijama", "Cepillo de dientes", "Documentacion", "Cargadores"), "general") }) { Text("General") }
            TextButton(onClick = { addPreset(listOf("Abrigo", "Guantes", "Gorro", "Calzado impermeable"), "frio") }) { Text("Frio") }
            TextButton(onClick = { addPreset(listOf("Ropa ligera", "Bañador", "Gafas de sol", "Protector solar"), "calor") }) { Text("Calor") }
        } }
        item { Button(onClick = { custom = true }, modifier = Modifier.fillMaxWidth()) { Text("Añadir articulo") } }
        if (luggage.isEmpty()) item { Text("No hay articulos todavia.") }
        items(luggage, key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.prepared, { viewModel.toggleLuggage(item) }); Text("${item.name} x${item.quantity}", Modifier.weight(1f)) } }
    }
    if (custom) SimpleAddDialog("Añadir articulo", "Nombre", { custom = false }) { name -> viewModel.addLuggage(trip.id, name, 1); custom = false }
}

@Composable private fun CatalogScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val preparation by preparationFlow.collectAsStateWithLifecycle()
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { Text("Catálogo de comprobaciones", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp)) }
        preparationCatalog.forEach { (category, entries) -> item { Text(category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }; items(entries) { name -> val catalogId = TripPreparationRules.catalogId(category, name); val added = preparation.any { it.catalogId == catalogId || it.name.equals(name, ignoreCase = true) }; TextButton(onClick = { viewModel.addPreparationIfMissing(trip.id, preparation, name, category, catalogId) }, enabled = !added, modifier = Modifier.fillMaxWidth()) { Text(if (added) "✓ $name" else name) } } }
    }
}

@Composable private fun ItineraryScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val activitiesFlow = remember(trip.id) { viewModel.activities(trip.id) }
    val activities by activitiesFlow.collectAsStateWithLifecycle()
    var addActivity by remember { mutableStateOf(false) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Itinerario", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (activities.isEmpty()) item { Text("No hay actividades todavía.") }
        items(activities, key = { it.id }) { activity -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("●", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp)); Column { Text(activity.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora", fontWeight = FontWeight.Bold); Text(activity.title); if (activity.location.isNotBlank()) Text(activity.location) } } }
        item { Button(onClick = { addActivity = true }, modifier = Modifier.fillMaxWidth()) { Text("Añadir actividad") } }
    }
    if (addActivity) ActivityDialog({ addActivity = false }) { title, time, location -> viewModel.addActivity(trip.id, 0, time, title, "Actividad", location) }
}

@Composable private fun CustomPreparationDialog(onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(preparationCatalog.first().first) }
    AlertDialog(
        onDismissRequest = { onSave("", "") },
        title = { Text("Añadir preparativo personalizado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true)
                Text("Categoría", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    preparationCatalog.take(3).forEach { (option, _) -> TextButton(onClick = { category = option }) { Text(option) } }
                }
                Text(category, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { Button(onClick = { onSave(name.trim(), category) }, enabled = name.isNotBlank()) { Text("Añadir") } },
        dismissButton = { TextButton(onClick = { onSave("", "") }) { Text("Cancelar") } },
    )
}

private val preparationCatalog = listOf("Documentación personal" to listOf("DNI de los participantes", "Pasaportes", "Copias de documentación", "Permiso de conducir"), "Salud y seguros" to listOf("Seguro médico de viaje", "Medicación habitual", "Botiquín", "Tarjeta sanitaria europea"), "Transporte principal" to listOf("Billetes de ida", "Billetes de vuelta", "Facturación online", "Tarjetas de embarque"), "Alojamiento" to listOf("Reserva del alojamiento", "Horario de entrada", "Horario de salida", "Dirección y contacto del alojamiento"), "Dinero" to listOf("Presupuesto del viaje", "Tarjetas bancarias", "Dinero en efectivo"), "Tecnología" to listOf("Cargadores", "Baterías externas", "Mapas descargados", "Teléfonos de emergencia"), "Equipaje" to listOf("Preparar equipaje", "Ropa adecuada al clima", "Productos de higiene"), "Preparación del hogar" to listOf("Cuidado de mascotas", "Vaciar basura", "Seguridad de puertas y ventanas"))

@Composable private fun SimpleAddDialog(title: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) { var value by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true) }, confirmButton = { Button(onClick = { onSave(value); onDismiss() }, enabled = value.isNotBlank()) { Text("Guardar") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }) }

@Composable private fun ActivityDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir actividad") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it; error = null }, label = { Text("Actividad") })
                OutlinedTextField(time, { time = it; error = null }, label = { Text("Hora HH:mm") })
                OutlinedTextField(location, { location = it }, label = { Text("Lugar") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(onClick = {
            val parsed = time.toValidMinutesOrNull()
            if (title.isBlank() || (time.isNotBlank() && parsed == null)) error = "Introduce una hora valida entre 00:00 y 23:59"
            else { onSave(title, time, location); onDismiss() }
        }, enabled = title.isNotBlank()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable private fun TripEditor(trip: TripItem, people: List<com.majyd.casa.data.model.Person>, onDismiss: () -> Unit, onSave: (String, String, String, String, String, Set<String>) -> Unit) {
    var name by remember { mutableStateOf(trip.name) }
    var destination by remember { mutableStateOf(trip.destination) }
    var start by remember { mutableStateOf(trip.startDate?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }
    var end by remember { mutableStateOf(trip.endDate?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }
    var notes by remember { mutableStateOf(trip.notes) }
    var selected by remember { mutableStateOf(trip.participantIds) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (trip.id.isBlank()) "Nuevo viaje" else "Editar viaje") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it; error = null }, label = { Text("Nombre") })
            OutlinedTextField(destination, { destination = it }, label = { Text("Destino") })
            OutlinedTextField(start, { start = it; error = null }, label = { Text("Inicio (AAAA-MM-DD)") })
            OutlinedTextField(end, { end = it; error = null }, label = { Text("Fin (AAAA-MM-DD)") })
            if (people.isNotEmpty()) { Text("Participantes", fontWeight = FontWeight.Bold); people.forEach { person -> androidx.compose.material3.Checkbox(checked = person.id in selected, onCheckedChange = { selected = if (it) selected + person.id else selected - person.id }); Text(person.name) } }
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas") })
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { Button(onClick = {
            val startDate = start.toLocalDateOrNull()
            val endDate = end.toLocalDateOrNull()
            error = when {
                name.isBlank() -> "El nombre es obligatorio"
                start.isNotBlank() && startDate == null -> "La fecha de inicio no es valida"
                end.isNotBlank() && endDate == null -> "La fecha de fin no es valida"
                startDate != null && endDate != null && endDate.isBefore(startDate) -> "La fecha de fin no puede ser anterior al inicio"
                else -> null
            }
            if (error == null) onSave(name, destination, start, end, notes, selected)
        }, enabled = name.isNotBlank()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun tripStatus(trip: TripItem): TripStatus { val today = LocalDate.now().toEpochDay(); return if (trip.startDate == null || trip.endDate == null) TripStatus.PLANNING else when { today < trip.startDate -> TripStatus.UPCOMING; today > trip.endDate -> TripStatus.COMPLETED; else -> TripStatus.IN_PROGRESS } }
private fun tripStatusLabel(trip: TripItem) = when (tripStatus(trip)) { TripStatus.PLANNING -> "En planificación"; TripStatus.UPCOMING -> "Próximo"; TripStatus.IN_PROGRESS -> "En curso"; TripStatus.COMPLETED -> "Realizado" }
private fun TripItem.dateLabel(): String = if (startDate == null || endDate == null) "Fechas pendientes" else "${LocalDate.ofEpochDay(startDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))} - ${LocalDate.ofEpochDay(endDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}"
private fun String.toValidMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { parts ->
    val hour = parts[0].toIntOrNull() ?: return@let null
    val minute = parts[1].toIntOrNull() ?: return@let null
    if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
}
private fun String.toLocalDateOrNull(): LocalDate? = if (isBlank()) null else runCatching { LocalDate.parse(this) }.getOrNull()
