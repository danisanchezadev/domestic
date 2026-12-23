package com.majyd.casa.ui.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripLuggageCategories
import com.majyd.casa.data.model.TripPackingCatalog
import com.majyd.casa.data.model.TripPackingTemplate
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.text.Collator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LuggagePage { LIST, TEMPLATES, EDITOR }
private enum class LuggageFilter { PENDING, PREPARED, ALL }

@Composable
private fun LuggageActionCard(title: String, icon: DomesticIcons, onClick: () -> Unit, modifier: Modifier) {
    Card(onClick = onClick, modifier = modifier.height(76.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            DomesticIcon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            DomesticIcon(DomesticIcons.ChevronRight, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun TripLuggageScreen(
    trip: TripItem,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val luggageFlow = remember(trip.id) { viewModel.luggage(trip.id) }
    val luggageObservation = remember(luggageFlow) { luggageFlow.observeWithLoading() }
    val observation by luggageObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val luggage = (observation as? TripsObservation.Loaded)?.value
    val image = when (theme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    var page by rememberSaveable { mutableStateOf(LuggagePage.LIST) }
    var filter by remember(trip.id) { mutableStateOf(LuggageFilter.PENDING) }
    var query by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("Todas") }
    var expandedTemplateCategories by rememberSaveable { mutableStateOf(TripLuggageCategories.values.toSet()) }
    var categoryMenu by remember { mutableStateOf(false) }
    var selectedTemplate by rememberSaveable { mutableStateOf(TripPackingTemplate.GENERAL.name) }
    var selectedSourceKeys by rememberSaveable { mutableStateOf(setOf<String>()) }
    var editing by remember { mutableStateOf<TripLuggageItem?>(null) }
    var isNew by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TripLuggageItem?>(null) }
    var stale by remember { mutableStateOf(false) }

    fun openNew() { editing = null; isNew = true; stale = false; page = LuggagePage.EDITOR }
    fun openEdit(item: TripLuggageItem) { editing = item; isNew = false; stale = false; page = LuggagePage.EDITOR }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "luggage-header") {
            Box(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(22.dp))) {
                androidx.compose.foundation.Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (page == LuggagePage.LIST) onBack() else page = LuggagePage.LIST }) {
                        DomesticIcon(DomesticIcons.Back, "Volver")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(when (page) { LuggagePage.LIST -> "Equipaje"; LuggagePage.TEMPLATES -> "Catálogo de equipaje"; LuggagePage.EDITOR -> if (isNew) "Nuevo artículo" else "Editar artículo" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(trip.destination.ifBlank { trip.name }, style = MaterialTheme.typography.bodyMedium)
                        trip.startDate?.let { start ->
                            val formatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale("es", "ES")) }
                            val dates = if (trip.endDate == null) LocalDate.ofEpochDay(start).format(formatter) else "${LocalDate.ofEpochDay(start).format(formatter)} · ${LocalDate.ofEpochDay(trip.endDate).format(formatter)}"
                            Text(dates, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (page == LuggagePage.LIST) {
            if (luggage == null) {
                item { Text(if (observation is TripsObservation.Failed) "No se pudo cargar el equipaje. Vuelve a intentarlo." else "Cargando equipaje…", modifier = Modifier.padding(12.dp)) }
            } else {
                val preparedCount = luggage.count { it.prepared }
                if (luggage.isNotEmpty()) item {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Preparados $preparedCount de ${luggage.size}", fontWeight = FontWeight.Bold)
                            androidx.compose.material3.LinearProgressIndicator(progress = { preparedCount.toFloat() / luggage.size }, modifier = Modifier.fillMaxWidth())
                            Text("${luggage.size - preparedCount} pendientes", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LuggageActionCard("Plantillas", DomesticIcons.Trips, { page = LuggagePage.TEMPLATES; selectedSourceKeys = emptySet() }, Modifier.weight(1f))
                        LuggageActionCard("Nuevo artículo", DomesticIcons.Add, ::openNew, Modifier.weight(1f))
                    }
                }
                if (luggage.isEmpty()) {
                    item { Text("Tu lista de equipaje está vacía. Añade artículos desde Plantillas o créalos manualmente.", modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
                } else {
                    item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar en el equipaje") }, leadingIcon = { DomesticIcon(DomesticIcons.Search, null) })
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            LuggageFilter.entries.forEach { option ->
                                TextButton(onClick = { filter = option }) { Text(when (option) { LuggageFilter.PENDING -> "Pendientes"; LuggageFilter.PREPARED -> "Preparados"; LuggageFilter.ALL -> "Todos" }, fontWeight = if (filter == option) FontWeight.Bold else FontWeight.Normal) }
                            }
                            Box {
                                TextButton(onClick = { categoryMenu = true }) {
                                    Text(if (categoryFilter == "Todas") categoryFilter else TripLuggageCategories.canonical(categoryFilter))
                                    DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp))
                                }
                                DropdownMenu(categoryMenu, { categoryMenu = false }) {
                                    (listOf("Todas") + TripLuggageCategories.values).forEach { category ->
                                        DropdownMenuItem(text = { Text(category) }, onClick = { categoryFilter = category; categoryMenu = false })
                                    }
                                }
                            }
                        }
                    }
                    val visible = luggage.filter { item ->
                        (filter == LuggageFilter.ALL || (filter == LuggageFilter.PREPARED) == item.prepared) &&
                            (categoryFilter == "Todas" || TripLuggageCategories.canonical(item.category) == TripLuggageCategories.canonical(categoryFilter)) &&
                            (query.isBlank() || item.name.contains(query.trim(), ignoreCase = true))
                    }
                    val visibleByCategory = visible.groupBy { TripLuggageCategories.canonical(it.category) }
                    if (visible.isEmpty()) item {
                        Text(
                            if (luggage.all { it.prepared }) "Equipaje completo: todos los artículos están preparados."
                            else "No hay artículos para estos filtros.",
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    TripLuggageCategories.values.forEach { category ->
                        val group = visibleByCategory[category].orEmpty().sortedBySpanishName { it.name }
                        if (group.isNotEmpty()) {
                            val categoryItems = luggage.filter { TripLuggageCategories.canonical(it.category) == category }
                            val categoryPrepared = categoryItems.count { it.prepared }
                            item(key = "luggage-category-$category") {
                                Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(category, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("$categoryPrepared/${categoryItems.size} preparados", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            items(group, key = { it.id }) { item ->
                                LuggageItemCard(item, onToggle = { viewModel.toggleLuggage(item) }, onEdit = { openEdit(item) }, onDelete = { deleteCandidate = item })
                            }
                        }
                    }
                }
            }
        } else if (page == LuggagePage.TEMPLATES) {
            item {
                Text("Elige una o varias listas. Los elementos ya incluidos no se duplican; el estado y la cantidad existentes se conservan.", style = MaterialTheme.typography.bodyMedium)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TripPackingTemplate.entries.forEach { template ->
                        TextButton(onClick = { selectedTemplate = template.name }) {
                            Text(template.label, fontWeight = if (selectedTemplate == template.name) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            TripLuggageCategories.values.forEach { category ->
                val presets = TripPackingCatalog.entries
                    .filter { it.category == category && selectedTemplate in it.templates.map(TripPackingTemplate::name) }
                    .sortedBySpanishName { it.name }
                if (presets.isNotEmpty()) {
                    val categoryExpanded = category in expandedTemplateCategories
                    item(key = "template-category-$category") {
                        Card(onClick = { expandedTemplateCategories = if (categoryExpanded) expandedTemplateCategories - category else expandedTemplateCategories + category }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                DomesticIcon(if (categoryExpanded) DomesticIcons.Collapse else DomesticIcons.Expand, null, tint = MaterialTheme.colorScheme.primary)
                                Text(category, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${presets.size}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (categoryExpanded) items(presets, key = { it.sourceKey }) { preset ->
                        val included = luggage.orEmpty().any { item ->
                            TripPackingCatalog.matchesExistingItem(preset, item.name, item.sourceKey)
                        }
                        val checked = preset.sourceKey in selectedSourceKeys
                        Card(Modifier.fillMaxWidth().clickable(enabled = !included) { selectedSourceKeys = if (checked) selectedSourceKeys - preset.sourceKey else selectedSourceKeys + preset.sourceKey }, colors = CardDefaults.cardColors(containerColor = if (included) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = included || checked, onCheckedChange = { value -> if (!included) selectedSourceKeys = if (value) selectedSourceKeys + preset.sourceKey else selectedSourceKeys - preset.sourceKey })
                                Text(preset.name, Modifier.weight(1f))
                                if (included) Text("Incluido", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                Button(onClick = {
                    val selected = TripPackingCatalog.entries.filter { it.sourceKey in selectedSourceKeys }
                    selected.forEach { viewModel.addLuggageIfMissing(trip.id, luggage.orEmpty(), it.name, it.sourceKey, it.category) }
                    selectedSourceKeys = emptySet()
                    page = LuggagePage.LIST
                }, enabled = selectedSourceKeys.isNotEmpty() && luggage != null, modifier = Modifier.fillMaxWidth()) {
                    val count = selectedSourceKeys.size
                    Text(if (count == 1) "Añadir 1 artículo" else "Añadir $count artículos")
                }
            }
        } else {
            item { LuggageEditor(item = editing, onSave = { name, category, quantity ->
                viewModel.saveLuggage(editing, trip.id, name, quantity, category, onSaved = { page = LuggagePage.LIST }, onStale = { stale = true })
            }, stale = stale, onCancel = { page = LuggagePage.LIST }) }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }

    deleteCandidate?.let { item ->
        AlertDialog(onDismissRequest = { deleteCandidate = null }, title = { Text("Eliminar artículo") }, text = { Text("¿Quieres eliminar ${item.name} del equipaje?") },
            confirmButton = { TextButton(onClick = { viewModel.deleteLuggage(item); deleteCandidate = null }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun LuggageItemCard(item: TripLuggageItem, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = if (item.prepared) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(item.prepared, { onToggle() })
            DomesticIcon(luggageCategoryIcon(item.category), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 8.dp)) {
                Text(item.name, fontWeight = FontWeight.SemiBold, textDecoration = if (item.prepared) TextDecoration.LineThrough else TextDecoration.None)
            }
            Text("×${item.quantity}", modifier = Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box {
                IconButton(onClick = { menu = true }) { DomesticIcon(DomesticIcons.More, "Más opciones") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

private fun luggageCategoryIcon(category: String): DomesticIcons = when (category) {
    "Ropa", "Calzado", "Equipamiento especial" -> DomesticIcons.Trips
    "Higiene", "Higiene personal" -> DomesticIcons.Household
    "Salud", "Salud y medicación" -> DomesticIcons.Contacts
    "Documentación" -> DomesticIcons.Calendar
    "Tecnología" -> DomesticIcons.Settings
    "Accesorios" -> DomesticIcons.Shopping
    else -> DomesticIcons.Information
}

private fun <T> List<T>.sortedBySpanishName(name: (T) -> String): List<T> {
    val collator = Collator.getInstance(Locale("es", "ES")).apply { strength = Collator.PRIMARY }
    return sortedWith { first, second ->
        collator.compare(name(first), name(second)).takeIf { it != 0 }
            ?: name(first).compareTo(name(second), ignoreCase = true)
    }
}

@Composable
private fun LuggageEditor(item: TripLuggageItem?, onSave: (String, String, Int) -> Unit, stale: Boolean, onCancel: () -> Unit) {
    var name by remember(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var quantityText by remember(item?.id) { mutableStateOf((item?.quantity ?: 1).toString()) }
    var category by remember(item?.id) { mutableStateOf(TripLuggageCategories.canonical(item?.category ?: "Otros")) }
    var categoryMenu by remember { mutableStateOf(false) }
    val quantity = quantityText.toIntOrNull()
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (item == null) "Nuevo artículo" else "Editar artículo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nombre *") }, singleLine = true)
            Box {
                TextButton(onClick = { categoryMenu = true }) { Text("Categoría: $category"); DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp)) }
                DropdownMenu(categoryMenu, { categoryMenu = false }) {
                    TripLuggageCategories.values.forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { category = value; categoryMenu = false }) }
                }
            }
            OutlinedTextField(quantityText, { quantityText = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text("Cantidad") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (quantity == null || quantity <= 0) Text("La cantidad debe ser un entero mayor que cero.", color = MaterialTheme.colorScheme.error)
            if (stale) Text("El artículo cambió en otro dispositivo. Se mantienen tus datos, pero debes cancelar y volver a abrirlo para incorporar el estado más reciente.", color = MaterialTheme.colorScheme.error)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(onClick = { onSave(name.trim(), category, quantity ?: 0) }, enabled = name.isNotBlank() && quantity != null && quantity > 0 && !stale, modifier = Modifier.weight(1f)) { Text("Guardar") }
            }
        }
    }
}
