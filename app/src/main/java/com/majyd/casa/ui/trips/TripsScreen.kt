package com.majyd.casa.ui.trips

import android.app.DatePickerDialog
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import android.widget.Toast
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripActivityTypes
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.model.TripDateRules
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogEntry
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.data.model.TripDashboardSettings
import com.majyd.casa.data.model.TripDashboardSection
import com.majyd.casa.data.model.TripActivityDashboardRules
import com.majyd.casa.data.model.TripActivityPhase
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal sealed interface TripsObservation<out T> {
    data object Loading : TripsObservation<Nothing>
    data object Failed : TripsObservation<Nothing>
    data class Loaded<T>(val value: T) : TripsObservation<T>
}

internal fun <T> Flow<T>.observeWithLoading(): Flow<TripsObservation<T>> = flow {
    var receivedValue = false
    emit(TripsObservation.Loading)
    try {
        this@observeWithLoading.collect { value ->
            receivedValue = true
            emit(TripsObservation.Loaded(value))
        }
        if (!receivedValue) emit(TripsObservation.Failed)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emit(TripsObservation.Failed)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    viewModel: TripsViewModel = hiltViewModel(),
    timeSource: StateFlow<ZonedDateTime>? = null,
) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val tripsLoadState by viewModel.tripsLoadState.collectAsStateWithLifecycle()
    val household by viewModel.household.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val savingTrip by viewModel.savingTrip.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(operationError) {
        operationError?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearOperationError()
        }
    }
    var editing by remember { mutableStateOf<TripItem?>(null) }
    var deleteCandidate by remember { mutableStateOf<TripItem?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var section by rememberSaveable { mutableStateOf("detail") }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var showAllPlanning by rememberSaveable { mutableStateOf(false) }
    var showAllCompleted by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val systemTimeSource = remember { MutableStateFlow(ZonedDateTime.now()) }
    val activeTimeSource = timeSource ?: systemTimeSource
    val now by activeTimeSource.collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleOwner, timeSource) {
        if (timeSource == null) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val currentTime = ZonedDateTime.now()
                    systemTimeSource.value = currentTime
                    val nextMinute = currentTime.withSecond(0).withNano(0).plusMinutes(1)
                    delay(Duration.between(currentTime, nextMinute).toMillis().coerceAtLeast(1L))
                }
            }
        }
    }
    val current = trips.firstOrNull { it.id == selected }
    if (editing != null) {
        TripEditorScreen(
            trip = editing!!,
            people = household.people,
            preferences = preferences,
            saving = savingTrip,
            onBack = { editing = null },
            onSave = { name, destination, start, end, notes, participants ->
                viewModel.saveTrip(editing!!.id.takeIf { it.isNotBlank() }, name, destination, start, end, participants, notes) { editing = null }
            },
        )
        return
    }
    BackHandler {
        if (settingsOpen) settingsOpen = false
        else if (current != null && section == "catalog") section = "preparation"
        else if (current != null && section == "luggage") section = "preparation"
        else if (current != null && section != "detail") section = "detail"
        else if (current != null) selected = null
        else onBack()
    }
    Scaffold(
        topBar = {
            current?.let { activeTrip ->
            TopAppBar(
                title = { Text(activeTrip.displayName()) },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            section == "catalog" || section == "luggage" -> section = "preparation"
                            section != "detail" -> section = "detail"
                            else -> selected = null
                        }
                    }) {
                        DomesticIcon(DomesticIcons.Back, "Volver")
                    }
                },
            )
            }
        },
    ) { padding ->
        if (current == null) {
            if (settingsOpen) {
                TripSettingsScreen(
                    preferences = preferences,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    onBack = { settingsOpen = false },
                    onUpdate = { update ->
                        showAllPlanning = false
                        showAllCompleted = false
                        viewModel.updateTripDashboard(update)
                    },
                )
            } else if (tripsLoadState == TripsViewModel.TripsLoadState.LOADING) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else if (tripsLoadState == TripsViewModel.TripsLoadState.FAILED) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text("No se pudieron cargar los viajes", color = MaterialTheme.colorScheme.error)
                }
            } else {
                TripList(
                    trips = trips,
                    now = now,
                    preferences = preferences,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    onBack = onBack,
                    onSettings = { settingsOpen = true },
                    onCreate = { editing = TripItem("", "", "", null, null, emptySet(), "") },
                    onOpen = { selected = it.id; section = "detail" },
                    onOpenItinerary = { selected = it.id; section = "itinerary" },
                    onEdit = { editing = it },
                    onDelete = { deleteCandidate = it },
                    showAllPlanning = showAllPlanning,
                    onToggleAllPlanning = { showAllPlanning = it },
                    showAllCompleted = showAllCompleted,
                    onToggleAllCompleted = { showAllCompleted = it },
                )
            }
        } else {
            when (section) {
                "preparation" -> PreparationScreen(current, viewModel, Modifier.fillMaxSize().padding(padding), { section = "catalog" }, { section = "luggage" })
                "luggage" -> LuggageScreen(current, viewModel, Modifier.fillMaxSize().padding(padding))
                "itinerary" -> ItineraryScreenV2(current, viewModel, Modifier.fillMaxSize().padding(padding))
                "catalog" -> CatalogScreen(current, viewModel, Modifier.fillMaxSize().padding(padding))
                else -> TripDetail(current, Modifier.fillMaxSize().padding(padding), { section = "preparation" }, { section = "itinerary" })
            }
        }
    }
    deleteCandidate?.let { trip ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Eliminar viaje") },
            text = { Text("¿Quieres eliminar ${trip.displayName()} y sus datos asociados?") },
            confirmButton = { Button(onClick = { viewModel.deleteTrip(trip.id); deleteCandidate = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TripList(
    trips: List<TripItem>,
    now: ZonedDateTime,
    preferences: AppPreferences,
    viewModel: TripsViewModel,
    modifier: Modifier,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (TripItem) -> Unit,
    onOpenItinerary: (TripItem) -> Unit,
    onEdit: (TripItem) -> Unit,
    onDelete: (TripItem) -> Unit,
    showAllPlanning: Boolean,
    onToggleAllPlanning: (Boolean) -> Unit,
    showAllCompleted: Boolean,
    onToggleAllCompleted: (Boolean) -> Unit,
) {
    val today = now.toLocalDate().toEpochDay()
    val planning = TripDashboardRules.planningOrder(trips.filter {
        val status = TripDashboardRules.status(it, today)
        status == TripStatus.PLANNING || status == TripStatus.UPCOMING
    })
    val inProgress = trips.filter { TripDashboardRules.status(it, today) == TripStatus.IN_PROGRESS }
    val completed = TripDashboardRules.completedOrder(trips.filter { TripDashboardRules.status(it, today) == TripStatus.COMPLETED })
    val settings = preferences.tripDashboard.normalized()
    val planningVisible = TripDashboardRules.applyLimit(
        planning, settings.planningLimit, showAllPlanning,
        TripDashboardSettings.PLANNING_LIMITS, TripDashboardSettings.DEFAULT_PLANNING_LIMIT,
    )
    val completedVisible = TripDashboardRules.applyLimit(
        completed, settings.completedLimit, showAllCompleted,
        TripDashboardSettings.COMPLETED_LIMITS, TripDashboardSettings.DEFAULT_COMPLETED_LIMIT,
    )
    LazyColumn(modifier.padding(horizontal = 16.dp).testTag("via08-trip-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TripDashboardRules.visibleSections(inProgress.isNotEmpty()).forEach { section ->
            when (section) {
                TripDashboardSection.HEADER -> item(key = "travel-header") {
                    TripHeader(preferences.colorTheme, "Viajes", onBack, onSettings)
                }
                TripDashboardSection.IN_PROGRESS -> {
                    item(key = "active-title") { TripSectionTitle(DomesticIcons.Map, "En curso", inProgress.size) }
                    items(inProgress, key = { "active-${it.id}" }) { trip ->
                        TripSummaryCard(trip, TripStatus.IN_PROGRESS, now, settings.inProgressInfo, viewModel, onOpen, onOpenItinerary, onEdit, onDelete)
                    }
                }
                TripDashboardSection.NEW_TRIP -> item(key = "create-trip") { NewTripCard(onCreate) }
                TripDashboardSection.PLANNING -> {
                    item(key = "planning-title") { TripSectionTitle(DomesticIcons.Trips, "En preparación", planning.size) }
                    if (planning.isEmpty()) item(key = "planning-empty") { Text("No hay viajes en preparación.", Modifier.padding(horizontal = 8.dp)) }
                    items(planningVisible, key = { "planning-${it.id}" }) { trip ->
                        TripSummaryCard(
                            trip,
                            TripStatus.UPCOMING.takeIf { trip.startDate != null && trip.endDate != null && trip.startDate!! > today } ?: TripStatus.PLANNING,
                            now, settings.planningInfo, viewModel, onOpen, onOpenItinerary, onEdit, onDelete,
                        )
                    }
                    if (TripDashboardRules.canShowAll(planning.size, planningVisible.size, showAllPlanning, settings.planningLimit)) {
                        item(key = "planning-more") { TextButton(onClick = { onToggleAllPlanning(true) }) { Text("Ver todos los viajes en preparación (${planning.size})") } }
                    } else if (TripDashboardRules.canShowLess(planning.size, showAllPlanning, settings.planningLimit)) {
                        item(key = "planning-less") { TextButton(onClick = { onToggleAllPlanning(false) }) { Text("Mostrar menos") } }
                    }
                }
                TripDashboardSection.COMPLETED -> {
                    item(key = "completed-title") { TripSectionTitle(DomesticIcons.Restore, "Realizados", completed.size) }
                    if (completed.isEmpty()) item(key = "completed-empty") { Text("No hay viajes realizados.", Modifier.padding(horizontal = 8.dp)) }
                    items(completedVisible, key = { "completed-${it.id}" }) { trip ->
                        TripSummaryCard(trip, TripStatus.COMPLETED, now, settings.completedInfo, viewModel, onOpen, onOpenItinerary, onEdit, onDelete, compact = true)
                    }
                    if (TripDashboardRules.canShowAll(completed.size, completedVisible.size, showAllCompleted, settings.completedLimit)) {
                        item(key = "completed-more") { TextButton(onClick = { onToggleAllCompleted(true) }) { Text("Ver todos los viajes realizados (${completed.size})") } }
                    } else if (TripDashboardRules.canShowLess(completed.size, showAllCompleted, settings.completedLimit)) {
                        item(key = "completed-less") { TextButton(onClick = { onToggleAllCompleted(false) }) { Text("Mostrar menos") } }
                    }
                }
            }
        }
        item(key = "bottom-space") { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun TripHeader(theme: ColorTheme, title: String, onBack: () -> Unit, onSettings: (() -> Unit)? = null) {
    val image = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(24.dp))) {
        Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver", tint = MaterialTheme.colorScheme.onSurface) }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            if (onSettings != null) IconButton(onClick = onSettings) { DomesticIcon(DomesticIcons.Settings, "Ajustes de viajes", tint = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
private fun NewTripCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Nuevo viaje" }, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .20f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .8f), modifier = Modifier.size(46.dp)) {
                Box(contentAlignment = Alignment.Center) { DomesticIcon(DomesticIcons.Add, null, tint = MaterialTheme.colorScheme.primary) }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Nuevo viaje", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Planificar un destino", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TripSectionTitle(icon: DomesticIcons, title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        DomesticIcon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        Text(title, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TripSummaryCard(
    trip: TripItem,
    status: TripStatus,
    now: ZonedDateTime,
    visibleInfo: Set<String>,
    viewModel: TripsViewModel,
    onOpen: (TripItem) -> Unit,
    onOpenItinerary: (TripItem) -> Unit,
    onEdit: (TripItem) -> Unit,
    onDelete: (TripItem) -> Unit,
    compact: Boolean = false,
) {
    val today = now.toLocalDate().toEpochDay()
    val planningStatus = status == TripStatus.PLANNING || status == TripStatus.UPCOMING
    val needsPreparationTasks = planningStatus && "completed" in visibleInfo
    val needsDecisions = planningStatus && ("review" in visibleInfo || "completed" in visibleInfo)
    val needsActivities = status == TripStatus.IN_PROGRESS && "nextActivity" in visibleInfo
    val preparationFlow = remember(trip.id, needsPreparationTasks) {
        if (needsPreparationTasks) viewModel.preparation(trip.id) else flowOf(emptyList())
    }
    val decisionFlow = remember(trip.id, needsDecisions) {
        if (needsDecisions) viewModel.catalogDecisions(trip.id) else flowOf(emptyList())
    }
    val activityFlow = remember(trip.id, needsActivities) {
        if (needsActivities) viewModel.activities(trip.id) else flowOf(emptyList())
    }
    val prepObservation = remember(preparationFlow) { preparationFlow.observeWithLoading() }
    val decisionObservation = remember(decisionFlow) { decisionFlow.observeWithLoading() }
    val activityObservation = remember(activityFlow) { activityFlow.observeWithLoading() }
    val prepState by prepObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val decisionState by decisionObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val activityState by activityObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val prep = (prepState as? TripsObservation.Loaded)?.value
    val decisions = (decisionState as? TripsObservation.Loaded)?.value
    val activities = (activityState as? TripsObservation.Loaded)?.value
    var menuOpen by remember(trip.id) { mutableStateOf(false) }
    val duration = TripDashboardRules.inclusiveDuration(trip.startDate, trip.endDate)
    val currentDay = TripDashboardRules.currentDay(trip.startDate, today)
    val validCatalogIds = remember { TripCatalog.entries.mapTo(mutableSetOf()) { it.id } }
    val preparationProgress = remember(prep, decisions) {
        if (prep == null || decisions == null) null
        else TripDashboardRules.preparationProgress(prep, decisions, validCatalogIds, TripCatalog.entries.size)
    }
    val container = if (status == TripStatus.IN_PROGRESS) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.18f else 0.12f)
    } else MaterialTheme.colorScheme.surface
    Card(onClick = { onOpen(trip) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = container)) {
        Column(
            Modifier.fillMaxWidth().padding(if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(DomesticIcons.Location, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (compact) 20.dp else 28.dp))
                Text(trip.displayName(), Modifier.weight(1f).padding(start = 8.dp), style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Box {
                    IconButton(onClick = { menuOpen = true }) { DomesticIcon(DomesticIcons.More, "Opciones del viaje") }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar viaje") },
                            onClick = { menuOpen = false; onEdit(trip) },
                            leadingIcon = { DomesticIcon(DomesticIcons.Edit, null) },
                            colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface, leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar viaje") },
                            onClick = { menuOpen = false; onDelete(trip) },
                            leadingIcon = { DomesticIcon(DomesticIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface, leadingIconColor = MaterialTheme.colorScheme.error),
                        )
                    }
                }
            }
            if ("dates" in visibleInfo) Text(trip.dateLabel(), style = MaterialTheme.typography.bodyMedium)
            if ("participants" in visibleInfo) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DomesticIcon(DomesticIcons.People, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${trip.participantIds.size} ${if (trip.participantIds.size == 1) "participante" else "participantes"}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if ("duration" in visibleInfo && duration != null) Text("Duración: $duration ${if (duration == 1L) "día" else "días"}")
            when (status) {
                TripStatus.PLANNING, TripStatus.UPCOMING -> {
                    if ("countdown" in visibleInfo) TripDashboardRules.countdown(trip.startDate, today)?.let { days ->
                        Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .10f), shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DomesticIcon(DomesticIcons.Timer, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("Faltan $days ${if (days == 1L) "día" else "días"}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (preparationProgress == null && ("review" in visibleInfo || "completed" in visibleInfo)) {
                        ObservationPlaceholder(
                            if (prepState == TripsObservation.Failed || decisionState == TripsObservation.Failed) TripsObservation.Failed else TripsObservation.Loading,
                            "No se pudieron cargar los datos de preparación",
                        )
                    }
                    if (preparationProgress != null && "review" in visibleInfo) {
                        Text("Revisión del catálogo: ${preparationProgress.reviewedCatalogEntries}/${preparationProgress.totalCatalogEntries}", style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (preparationProgress.reviewedCatalogEntries.toFloat() / preparationProgress.totalCatalogEntries.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (preparationProgress != null && "completed" in visibleInfo) {
                        if (preparationProgress.totalTasks == 0) Text("Sin tareas de preparación", style = MaterialTheme.typography.bodySmall)
                        else {
                            Text("Tareas completadas: ${preparationProgress.completedTasks}/${preparationProgress.totalTasks}", style = MaterialTheme.typography.bodySmall)
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { preparationProgress.completedTasks.toFloat() / preparationProgress.totalTasks }, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                TripStatus.IN_PROGRESS -> {
                    if ("day" in visibleInfo && duration != null && currentDay != null) Text("Día $currentDay de $duration", fontWeight = FontWeight.SemiBold)
                    if ("timeline" in visibleInfo && duration != null && currentDay != null) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (currentDay.toFloat() / duration).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if ("nextActivity" in visibleInfo) {
                        if (activities == null) ObservationPlaceholder(activityState, "No se pudieron cargar las actividades")
                        else NextTripActivity(trip, activities, now, onOpenItinerary)
                    }
                }
                TripStatus.COMPLETED -> Unit
            }
        }
    }
}

@Composable
private fun NextTripActivity(
    trip: TripItem,
    activities: List<TripActivityItem>,
    now: ZonedDateTime,
    onOpenItinerary: (TripItem) -> Unit,
) {
    val today = now.toLocalDate().toEpochDay()
    val minuteNow = now.hour * 60 + now.minute
    val state = TripActivityDashboardRules.evaluate(trip, activities, today, minuteNow)
    val highlight = state.highlight
    if (highlight == null) {
        Text(
            if (state.hasValidActivities) "No quedan actividades próximas" else "Sin actividades programadas",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        val item = highlight.activity
        val prefix = if (highlight.phase == TripActivityPhase.CURRENT) "Actividad actual" else "Próxima actividad"
        val time = item.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora definida"
        val date = if (highlight.dateEpochDay != today) {
            LocalDate.ofEpochDay(highlight.dateEpochDay)
                .format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "ES")))
                .replaceFirstChar { it.titlecase(Locale("es", "ES")) }
        } else null
        Card(
            onClick = { onOpenItinerary(trip) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .10f)),
        ) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(activityTypeIcon(item.type), null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(prefix, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(time, date).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ObservationPlaceholder(state: TripsObservation<*>, failedMessage: String) {
    if (state == TripsObservation.Failed) {
        Text(failedMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    } else {
        androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

private fun activityTypeIcon(type: String): DomesticIcons = when (type.uppercase(Locale.ROOT)) {
    "RESTAURANT" -> DomesticIcons.WeeklyMenu
    "ACCOMMODATION", "CHECK_IN", "CHECK_OUT" -> DomesticIcons.Household
    "CULTURAL_VISIT", "TOURIST_VISIT", "EXCURSION", "SHOW", "SHOPPING" -> DomesticIcons.Plans
    "FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "WALK", "TRANSPORT" -> DomesticIcons.Trips
    else -> DomesticIcons.Calendar
}

@Composable
private fun TripSettingsScreen(
    preferences: AppPreferences,
    modifier: Modifier,
    onBack: () -> Unit,
    onUpdate: ((AppPreferences) -> AppPreferences) -> Unit,
) {
    val value = preferences.tripDashboard.normalized()
    LazyColumn(modifier.padding(horizontal = 16.dp).testTag("via08-settings-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TripHeader(preferences.colorTheme, "Ajustes de viajes", onBack) }
        item {
            TripSettingsCard("En preparación") {
                LimitSelector("Mostrar", value.planningLimit, listOf(1, 2, 3, 4, 5, 10, -1), "viajes en preparación") { selected ->
                    onUpdate { current -> current.copy(tripDashboard = current.tripDashboard.copy(planningLimit = selected)) }
                }
                TripInfoToggle("Fechas del viaje", "dates" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "dates", checked) } }
                TripInfoToggle("Participantes", "participants" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "participants", checked) } }
                TripInfoToggle("Duración", "duration" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "duration", checked) } }
                TripInfoToggle("Cuenta atrás", "countdown" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "countdown", checked) } }
                TripInfoToggle("Revisión de preparativos", "review" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "review", checked) } }
                TripInfoToggle("Tareas completadas", "completed" in value.planningInfo) { checked -> onUpdate { current -> current.updateTripInfo("planning", "completed", checked) } }
            }
        }
        item {
            TripSettingsCard("En curso · siempre se muestran todos") {
                listOf("Fechas del viaje" to "dates", "Participantes" to "participants", "Duración" to "duration", "Día actual del viaje" to "day", "Barra de progreso temporal" to "timeline", "Próxima actividad" to "nextActivity").forEach { (label, key) ->
                    TripInfoToggle(label, key in value.inProgressInfo) { checked -> onUpdate { current -> current.updateTripInfo("active", key, checked) } }
                }
            }
        }
        item {
            TripSettingsCard("Realizados") {
                LimitSelector("Mostrar", value.completedLimit, listOf(0, 1, 2, 3, 4, 5, 10, -1), "viajes realizados") { selected ->
                    onUpdate { current -> current.copy(tripDashboard = current.tripDashboard.copy(completedLimit = selected)) }
                }
                listOf("Fechas del viaje" to "dates", "Participantes" to "participants", "Duración" to "duration").forEach { (label, key) ->
                    TripInfoToggle(label, key in value.completedInfo) { checked -> onUpdate { current -> current.updateTripInfo("completed", key, checked) } }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LimitSelector(label: String, selected: Int, choices: List<Int>, noun: String, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label", Modifier.padding(end = 4.dp))
        Box {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.testTag(if (noun == "viajes en preparación") "via08-planning-limit" else "via08-completed-limit"),
            ) { Text(if (selected < 0) "Todos" else selected.toString()); DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp)) }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(if (choice < 0) "Todos" else choice.toString()) },
                        onClick = { expanded = false; onSelect(choice) },
                        colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface),
                    )
                }
            }
        }
        Text(noun)
    }
}

@Composable
private fun TripSettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun TripInfoToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, Modifier.padding(start = 6.dp))
    }
}

private fun AppPreferences.updateTripInfo(section: String, key: String, enabled: Boolean): AppPreferences {
    return copy(tripDashboard = tripDashboard.withInfoOption(section, key, enabled))
}

@Composable private fun TripDetail(trip: TripItem, modifier: Modifier, onPreparation: () -> Unit, onItinerary: () -> Unit) {
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(trip.destination.ifBlank { "Destino pendiente" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(trip.dateLabel()); Text("Estado: ${tripStatusLabel(trip)}") }
        item { Button(onClick = onPreparation, modifier = Modifier.fillMaxWidth()) { DomesticIcon(DomesticIcons.Tasks, null); Text("Preparación", Modifier.padding(start = 8.dp)) } }
        item { Button(onClick = onItinerary, modifier = Modifier.fillMaxWidth()) { DomesticIcon(DomesticIcons.Map, null); Text("Itinerario", Modifier.padding(start = 8.dp)) } }
        item { Text("La información general del viaje se muestra arriba. Reservas y servicios aún no están disponibles.", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable private fun PreparationScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier, onCatalog: () -> Unit, onLuggage: () -> Unit) {
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val preparationObservation = remember(preparationFlow) { preparationFlow.observeWithLoading() }
    val preparationState by preparationObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val preparation = (preparationState as? TripsObservation.Loaded)?.value
    var custom by remember { mutableStateOf(false) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Preparación", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = onCatalog) { Text("Revisar catálogo") }; Button(onClick = { custom = true }) { Text("Añadir preparativo") } } }
        item { Text("Preparativos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (preparation == null) item { ObservationPlaceholder(preparationState, "No se pudieron cargar los preparativos") }
        else if (preparation.isEmpty()) item { Text("No hay preparativos todavía.") }
        items(preparation.orEmpty(), key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.completed, { viewModel.togglePreparation(item) }); Text(item.name, Modifier.weight(1f)); Text(item.category, style = MaterialTheme.typography.labelMedium) } }
        item { Button(onClick = onLuggage, modifier = Modifier.fillMaxWidth()) { DomesticIcon(DomesticIcons.Trips, contentDescription = null); Text("Equipaje", Modifier.padding(start = 8.dp)) } }
        item { Spacer(Modifier.size(20.dp)) }
    }
    if (custom) CustomPreparationDialog { name, category -> if (name.isNotBlank()) viewModel.addPreparation(trip.id, name, category); custom = false }
}

@Composable private fun LuggageScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val luggageFlow = remember(trip.id) { viewModel.luggage(trip.id) }
    val luggageObservation = remember(luggageFlow) { luggageFlow.observeWithLoading() }
    val luggageState by luggageObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val luggage = (luggageState as? TripsObservation.Loaded)?.value
    var custom by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<com.majyd.casa.data.model.TripLuggageItem?>(null) }
    val addPreset: (List<String>, String) -> Unit = { names, prefix -> names.forEach { name -> viewModel.addLuggageIfMissing(trip.id, luggage.orEmpty(), name, "$prefix:${name.lowercase()}") } }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Equipaje", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { addPreset(listOf("Ropa interior", "Camisetas", "Pijama", "Cepillo de dientes", "Documentacion", "Cargadores"), "general") }) { Text("General") }
            TextButton(onClick = { addPreset(listOf("Abrigo", "Guantes", "Gorro", "Calzado impermeable"), "frio") }) { Text("Frio") }
            TextButton(onClick = { addPreset(listOf("Ropa ligera", "Bañador", "Gafas de sol", "Protector solar"), "calor") }) { Text("Calor") }
        } }
        item { Button(onClick = { custom = true }, modifier = Modifier.fillMaxWidth()) { Text("Añadir articulo") } }
        if (luggage == null) item { ObservationPlaceholder(luggageState, "No se pudo cargar el equipaje") }
        else if (luggage.isEmpty()) item { Text("No hay articulos todavia.") }
        if (luggage != null) item { Text("Preparados: ${luggage.count { it.prepared }}/${luggage.size}", fontWeight = FontWeight.Bold) }
        items(luggage.orEmpty(), key = { it.id }) { item -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(item.prepared, { viewModel.toggleLuggage(item) })
            Text("${item.name} x${item.quantity}", Modifier.weight(1f))
            IconButton(onClick = { editing = item }) { DomesticIcon(DomesticIcons.Edit, "Editar") }
            IconButton(onClick = { viewModel.deleteLuggage(item) }) { DomesticIcon(DomesticIcons.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error) }
        } }
    }
    if (custom) SimpleAddDialog("Añadir articulo", "Nombre", { custom = false }) { name -> viewModel.addLuggage(trip.id, name, 1); custom = false }
    editing?.let { item -> SimpleAddDialog("Editar articulo", "Nombre", { editing = null }) { name ->
        if (name.isNotBlank()) viewModel.editLuggage(item, name, item.quantity)
        editing = null
    } }
}

@Composable private fun CatalogScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val decisionFlow = remember(trip.id) { viewModel.catalogDecisions(trip.id) }
    val preparationObservation = remember(preparationFlow) { preparationFlow.observeWithLoading() }
    val decisionObservation = remember(decisionFlow) { decisionFlow.observeWithLoading() }
    val preparationState by preparationObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val decisionState by decisionObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val preparation = (preparationState as? TripsObservation.Loaded)?.value
    val decisions = (decisionState as? TripsObservation.Loaded)?.value
    var filter by rememberSaveable { mutableStateOf("ALL") }
    val decisionMap = decisions.orEmpty().associateBy { it.catalogId }
    val required = decisions.orEmpty().count { it.state == TripCatalogStates.REQUIRED }
    val reviewed = decisions.orEmpty().count { it.state != TripCatalogStates.UNREVIEWED }
    val visible = when (filter) {
        TripCatalogStates.UNREVIEWED -> TripCatalog.entries.filter { decisionMap[it.id]?.state == null || decisionMap[it.id]?.state == TripCatalogStates.UNREVIEWED }
        TripCatalogStates.REQUIRED -> TripCatalog.entries.filter { decisionMap[it.id]?.state == TripCatalogStates.REQUIRED }
        TripCatalogStates.NOT_REQUIRED -> TripCatalog.entries.filter { decisionMap[it.id]?.state == TripCatalogStates.NOT_REQUIRED }
        else -> TripCatalog.entries
    }
    val grouped = visible.groupBy { it.category }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { Text("Catalogo de comprobaciones", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp)) }
        if (preparation == null || decisions == null) {
            item {
                val failed = preparationState == TripsObservation.Failed || decisionState == TripsObservation.Failed
                ObservationPlaceholder(if (failed) TripsObservation.Failed else TripsObservation.Loading, "No se pudo cargar el catálogo")
            }
        } else {
        item { Text("Revisadas: $reviewed/${TripCatalog.entries.size}  |  Necesarias: $required", fontWeight = FontWeight.Bold) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("ALL" to "Todas", TripCatalogStates.UNREVIEWED to "Sin revisar", TripCatalogStates.REQUIRED to "Necesarias", TripCatalogStates.NOT_REQUIRED to "No necesarias").forEach { (value, label) -> TextButton(onClick = { filter = value }) { Text(label) } }
        } }
        grouped.forEach { (category, entries) ->
            item { TextButton(onClick = { expanded = if (category in expanded) expanded - category else expanded + category }, modifier = Modifier.fillMaxWidth()) {
                val open = category in expanded
                DomesticIcon(if (open) DomesticIcons.Remove else DomesticIcons.Add, if (open) "Contraer" else "Desplegar", Modifier.size(16.dp))
                Text(category, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            } }
            if (category in expanded) items(entries, key = { it.id }) { entry -> CatalogEntryRow(trip, entry, decisionMap[entry.id]?.state ?: TripCatalogStates.UNREVIEWED, preparation, viewModel) }
        }
        }
    }
}

@Composable private fun CatalogEntryRow(trip: TripItem, entry: TripCatalogEntry, state: String, preparation: List<com.majyd.casa.data.model.TripPreparationItem>, viewModel: TripsViewModel) {
    val linkedPreparation = preparation.firstOrNull { it.catalogId == entry.id }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(entry.name, Modifier.weight(1f))
        TextButton(onClick = {
            viewModel.setCatalogDecision(trip.id, entry.id, TripCatalogStates.REQUIRED)
            if (linkedPreparation == null) viewModel.addPreparation(trip.id, entry.name, entry.category, entry.id)
        }, enabled = state != TripCatalogStates.REQUIRED) { Text("Necesaria") }
        TextButton(onClick = { viewModel.setCatalogDecision(trip.id, entry.id, TripCatalogStates.NOT_REQUIRED) }, enabled = state != TripCatalogStates.NOT_REQUIRED || linkedPreparation == null) { Text("No") }
        TextButton(onClick = { viewModel.setCatalogDecision(trip.id, entry.id, TripCatalogStates.UNREVIEWED) }, enabled = state != TripCatalogStates.UNREVIEWED) { DomesticIcon(DomesticIcons.Restore, "Marcar sin revisar", Modifier.size(18.dp)) }
    }
}

@Composable private fun ItineraryScreenV2(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val activitiesFlow = remember(trip.id) { viewModel.activities(trip.id) }
    val activitiesObservation = remember(activitiesFlow) { activitiesFlow.observeWithLoading() }
    val activityState by activitiesObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val activities = (activityState as? TripsObservation.Loaded)?.value
    val startDay = trip.startDate
    val endDay = trip.endDate
    val dayCountLong = if (startDay != null && endDay != null && endDay >= startDay) {
        (endDay - startDay).takeIf { it >= 0L }?.plus(1L)
    } else null
    val dayCount = dayCountLong?.takeIf { it <= Int.MAX_VALUE.toLong() }?.toInt() ?: 0
    val intervalTooLarge = dayCountLong != null && dayCountLong > Int.MAX_VALUE.toLong()
    var selectedDay by rememberSaveable(trip.id) { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TripActivityItem?>(null) }
    val context = LocalContext.current
    val safeSelectedDay = selectedDay.coerceIn(0, (dayCount - 1).coerceAtLeast(0))
    val selectedDate = if (dayCount > 0 && startDay != null) startDay + safeSelectedDay else null
    val visible = activities.orEmpty().filter { it.dateEpochDay == selectedDate || (it.dateEpochDay == null && it.dayIndex == safeSelectedDay) }.sortedBy { it.startMinutes ?: Int.MAX_VALUE }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Itinerario", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (intervalTooLarge) item { Text("El intervalo del viaje es demasiado grande para mostrarlo por días.") }
        else if (dayCount == 0) item { Text("Añade fechas al viaje para organizar el itinerario por días.") }
        else item { LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) { items(dayCount) { index -> TextButton(onClick = { selectedDay = index }) { Text(LocalDate.ofEpochDay(startDay!! + index).format(DateTimeFormatter.ofPattern("EEE dd"))) } } } }
        if (activities == null) item { ObservationPlaceholder(activityState, "No se pudieron cargar las actividades") }
        else if (visible.isEmpty()) item { Text("No hay actividades para este día.") }
        items(visible, key = { it.id }) { activity -> Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(activity.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) { Text(activity.title, fontWeight = FontWeight.Bold); Text(activity.type); activity.durationMinutes?.let { Text("Duracion: $it min") }; if (activity.location.isNotBlank()) Text(activity.location) }
            if (activity.location.isNotBlank()) IconButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(activity.location)}")))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "No hay una aplicacion de mapas instalada", Toast.LENGTH_SHORT).show()
                }
            }) { DomesticIcon(DomesticIcons.Location, "Abrir ubicacion") }
            IconButton(onClick = { editing = activity }) { DomesticIcon(DomesticIcons.Edit, "Editar") }
            IconButton(onClick = { viewModel.deleteActivity(activity) }) { DomesticIcon(DomesticIcons.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error) }
        } } }
        item { Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Añadir actividad") } }
    }
    if (adding) ActivityEditorDialog(null, { adding = false }) { title, time, endTime, type, location, notes ->
        viewModel.addActivity(trip.id, safeSelectedDay, time, title, type, location, selectedDate, endTime, notes)
        adding = false
    }
    editing?.let { item -> ActivityEditorDialog(item, { editing = null }) { title, time, endTime, type, location, notes ->
        viewModel.editActivity(item, time, endTime, title, type, location, notes)
        editing = null
    } }
}

@Composable private fun ItineraryScreen(trip: TripItem, viewModel: TripsViewModel, modifier: Modifier) {
    val activitiesFlow = remember(trip.id) { viewModel.activities(trip.id) }
    val activities by activitiesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var addActivity by remember { mutableStateOf(false) }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Itinerario", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (activities.isEmpty()) item { Text("No hay actividades todavía.") }
        items(activities, key = { it.id }) { activity -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("●", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp)); Column { Text(activity.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora", fontWeight = FontWeight.Bold); Text(activity.title); if (activity.location.isNotBlank()) Text(activity.location) } } }
        item { Button(onClick = { addActivity = true }, modifier = Modifier.fillMaxWidth()) { Text("Añadir actividad") } }
    }
    if (addActivity) ActivityDialog({ addActivity = false }) { title, time, location -> viewModel.addActivity(trip.id, 0, time, title, "Actividad", location) }
}

@Composable private fun ActivityEditorDialog(existing: TripActivityItem?, onDismiss: () -> Unit, onSave: (String, String, String, String, String, String) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var time by remember(existing?.id) { mutableStateOf(existing?.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var endTime by remember(existing?.id) { mutableStateOf(existing?.endMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var typeIndex by remember(existing?.id) { mutableStateOf(TripActivityTypes.values.indexOf(existing?.type).coerceAtLeast(0)) }
    var location by remember(existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Nueva actividad" else "Editar actividad") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Actividad") }, singleLine = true)
            OutlinedTextField(time, { time = it }, label = { Text("Inicio HH:mm") }, singleLine = true)
            OutlinedTextField(endTime, { endTime = it }, label = { Text("Fin HH:mm (opcional)") }, singleLine = true)
            TextButton(onClick = { typeIndex = (typeIndex + 1) % TripActivityTypes.values.size }) { Text("Tipo: ${TripActivityTypes.values[typeIndex]}") }
            OutlinedTextField(location, { location = it }, label = { Text("Lugar") }, singleLine = true)
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas") })
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { Button(onClick = {
        val start = time.toValidMinutesOrNull()
        val end = endTime.takeIf { it.isNotBlank() }?.toValidMinutesOrNull()
        error = when {
            title.isBlank() -> "El titulo es obligatorio"
            start == null -> "Introduce una hora de inicio valida"
            endTime.isNotBlank() && end == null -> "Introduce una hora de fin valida"
            end != null && end < start -> "La hora de fin no puede ser anterior al inicio"
            else -> null
        }
        if (error == null) { onSave(title.trim(), time, endTime, TripActivityTypes.values[typeIndex], location.trim(), notes.trim()); onDismiss() }
    }) { Text("Guardar") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripEditorScreen(
    trip: TripItem,
    people: List<com.majyd.casa.data.model.Person>,
    preferences: AppPreferences,
    saving: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, Set<String>) -> Unit,
) {
    var destination by rememberSaveable(trip.id) { mutableStateOf(trip.destination.ifBlank { trip.name }) }
    var start by rememberSaveable(trip.id) { mutableStateOf(trip.startDate) }
    var end by rememberSaveable(trip.id) { mutableStateOf(trip.endDate) }
    var selectedIds by rememberSaveable(trip.id) { mutableStateOf(trip.participantIds.toList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val title = if (trip.id.isBlank()) "Nuevo viaje" else "Editar viaje"
    fun requestBack() { if (!saving) onBack() }
    BackHandler(enabled = !saving) { requestBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            /* Header is rendered as the first scrollable item below. */
            /*
            Box(Modifier.fillMaxWidth().height(152.dp)) {
                val header = when (preferences.colorTheme) {
                    ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
                    ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
                    ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
                }
                Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::requestBack, enabled = !saving) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Text("Tu próxima aventura empieza aquí", style = MaterialTheme.typography.bodySmall)
                }
                }
            }
            */
        },
        bottomBar = {
            Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            val validation = when {
                                destination.isBlank() -> "El destino es obligatorio"
                                start != null && !TripDateRules.isValidEpochDay(start) -> "La fecha de ida no es válida"
                                end != null && !TripDateRules.isValidEpochDay(end) -> "La fecha de vuelta no es válida"
                                start != null && end != null && end!! < start!! -> "La vuelta no puede ser anterior a la ida"
                                else -> null
                            }
                            error = validation
                            if (validation == null && !saving) {
                                val internalName = trip.name.ifBlank { destination.trim() }.let { if (trip.id.isBlank()) destination.trim() else it }
                                onSave(internalName, destination.trim(), start?.toString().orEmpty(), end?.toString().orEmpty(), trip.notes, selectedIds.toSet())
                            }
                        },
                        enabled = destination.isNotBlank() && !saving,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (saving) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        else DomesticIcon(DomesticIcons.Confirm, null)
                        Text(if (trip.id.isBlank()) "Crear viaje" else "Guardar cambios", Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = ::requestBack, enabled = !saving) { Text("Volver") }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
        ) {
            item {
                val header = when (preferences.colorTheme) {
                    ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
                    ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
                    ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
                }
                Box(Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(24.dp))) {
                    Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), RoundedCornerShape(16.dp))
                        .padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = ::requestBack, enabled = !saving, colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                            DomesticIcon(DomesticIcons.Back, "Volver")
                        }
                        Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            item {
                EditorCard(null, "Destino") {
                    OutlinedTextField(destination, { destination = it; error = null }, Modifier.fillMaxWidth(), placeholder = { Text("Dublín, Irlanda") }, singleLine = true, isError = error?.contains("destino", true) == true, shape = RoundedCornerShape(14.dp))
                }
            }
            item {
                EditorCard(DomesticIcons.Calendar, "Fechas del viaje") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateChoice("Ida", start, { start = it; error = if (end != null && end!! < it) "La vuelta no puede ser anterior a la ida" else null }, { start = null; error = null }, Modifier.weight(1f))
                        DateChoice("Vuelta", end, { end = it; error = if (start != null && it < start!!) "La vuelta no puede ser anterior a la ida" else null }, { end = null; error = null }, Modifier.weight(1f))
                    }
                    if (start != null && end != null && end!! >= start!!) {
                        val durationDays = end!! - start!! + 1
                        Text("Duración: $durationDays ${if (durationDays == 1L) "día" else "días"}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    error?.takeIf { it.contains("fecha") || it.contains("vuelta") }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text("Puedes decidir las fechas más adelante.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                EditorCard(DomesticIcons.People, "Participantes") {
                    if (people.isEmpty()) Text("No hay personas configuradas en el hogar.")
                    else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        people.forEach { person ->
                            val chosen = person.id in selectedIds
                            Surface(onClick = { selectedIds = if (chosen) selectedIds - person.id else selectedIds + person.id }, shape = RoundedCornerShape(14.dp), color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.width(104.dp)) {
                                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(46.dp).clip(CircleShape).background(if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) { Text(person.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
                                    Text(person.name, maxLines = 1, textAlign = TextAlign.Center)
                                    if (chosen) DomesticIcon(DomesticIcons.Confirm, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    else Spacer(Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorCard(icon: DomesticIcons?, title: String, trailing: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) DomesticIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Text(title, Modifier.padding(start = if (icon == null) 0.dp else 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (trailing != null) Text(trailing, Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
            }
            content()
        }
    }
}

@Composable
private fun DateChoice(label: String, epochDay: Long?, onSelect: (Long) -> Unit, onClear: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val locale = Locale("es", "ES")
    val weekdayFormatter = DateTimeFormatter.ofPattern("EEEE", locale)
    val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .08f), modifier = modifier, onClick = {
        val current = epochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
        DatePickerDialog(context, { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day).toEpochDay()) }, current.year, current.monthValue - 1, current.dayOfMonth).apply {
            setButton(android.content.DialogInterface.BUTTON_POSITIVE, "Aceptar", { _, _ -> onSelect(dateFromPicker(this).toEpochDay()) })
            setButton(android.content.DialogInterface.BUTTON_NEGATIVE, "Cancelar", null as android.content.DialogInterface.OnClickListener?)
            if (epochDay != null) setButton(android.content.DialogInterface.BUTTON_NEUTRAL, "Quitar fecha") { _, _ -> onClear() }
        }.show()
    }) {
        val date = epochDay?.let(LocalDate::ofEpochDay)
        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            if (date == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    DomesticIcon(DomesticIcons.Add, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Elegir fecha", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(date.format(weekdayFormatter).replaceFirstChar { it.titlecase(locale) }, style = MaterialTheme.typography.bodySmall)
                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Text(date.format(monthYearFormatter), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun dateFromPicker(dialog: DatePickerDialog): LocalDate = LocalDate.of(
    dialog.datePicker.year,
    dialog.datePicker.month + 1,
    dialog.datePicker.dayOfMonth,
)

private fun TripItem.displayName(): String = destination.trim().ifBlank { name.trim().ifBlank { "Viaje sin destino" } }

private fun tripStatus(trip: TripItem): TripStatus = TripDashboardRules.status(trip, LocalDate.now().toEpochDay())
private fun tripStatusLabel(trip: TripItem) = when (tripStatus(trip)) { TripStatus.PLANNING -> "En planificación"; TripStatus.UPCOMING -> "Próximo"; TripStatus.IN_PROGRESS -> "En curso"; TripStatus.COMPLETED -> "Realizado" }
private fun TripItem.dateLabel(): String {
    return TripDashboardRules.dateLabel(this)
}
private fun String.toValidMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { parts ->
    val hour = parts[0].toIntOrNull() ?: return@let null
    val minute = parts[1].toIntOrNull() ?: return@let null
    if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
}
private fun String.toLocalDateOrNull(): LocalDate? = if (isBlank()) null else runCatching { LocalDate.parse(this) }.getOrNull()
