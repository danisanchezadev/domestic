package com.majyd.casa.ui.trips

import android.app.DatePickerDialog
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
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
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.model.TripDateRules
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogEntry
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.data.model.TripDashboardSettings
import com.majyd.casa.data.model.TripDashboardSection
import com.majyd.casa.data.model.TripActivityDashboardRules
import com.majyd.casa.data.model.TripActivityPhase
import com.majyd.casa.data.model.Person
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationStatusFilter
import com.majyd.casa.data.model.TripPreparationSort
import com.majyd.casa.data.model.TripPreparationGrouping
import com.majyd.casa.data.model.TripCatalogCategory
import com.majyd.casa.data.model.TripCatalogSubcategory
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.graphics.Bitmap
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.graphics.Paint
import android.graphics.RectF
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
    var editingTripId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingExpectedVersion by rememberSaveable { mutableStateOf<Long?>(null) }
    var editFormRevision by rememberSaveable { mutableStateOf(0) }
    var latestTripForEdit by remember { mutableStateOf<TripItem?>(null) }
    var tripEditConflict by remember { mutableStateOf(false) }
    var conflictDraft by remember { mutableStateOf<TripEditorDraftSnapshot?>(null) }
    var activeCoverDraftIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var creatingTrip by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TripItem?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var preparationItemToEdit by rememberSaveable { mutableStateOf<String?>(null) }
    var preparationEditorOpen by remember { mutableStateOf(false) }
    var section by rememberSaveable { mutableStateOf("detail") }
    var itineraryDayToOpen by rememberSaveable { mutableStateOf<Int?>(null) }
    var itineraryNavigationRequestId by rememberSaveable { mutableStateOf(0) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var showAllPlanning by rememberSaveable { mutableStateOf(false) }
    var showAllCompleted by rememberSaveable { mutableStateOf(false) }
    val tripSectionStateHolder = rememberSaveableStateHolder()
    val lifecycleOwner = LocalLifecycleOwner.current
    val systemTimeSource = remember { MutableStateFlow(ZonedDateTime.now()) }
    val activeTimeSource = timeSource ?: systemTimeSource
    val now by activeTimeSource.collectAsStateWithLifecycle()
    val todayEpochDay = now.toLocalDate().toEpochDay()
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
    val editingTrip = latestTripForEdit?.takeIf { it.id == editingTripId }
        ?: editingTripId?.let { id -> trips.firstOrNull { it.id == id } }
        ?: if (creatingTrip) TripItem("", "", "", null, null, emptySet(), "") else null
    LaunchedEffect(editingTripId, trips, tripsLoadState, activeCoverDraftIds) {
        if (editingTripId != null && tripsLoadState == TripsViewModel.TripsLoadState.LOADED && trips.none { it.id == editingTripId }) {
            activeCoverDraftIds.forEach(viewModel::discardTripCoverDraft)
            activeCoverDraftIds = emptyList()
            editingTripId = null
            editingExpectedVersion = null
            latestTripForEdit = null
            conflictDraft = null
        }
    }
    LaunchedEffect(selected, trips, tripsLoadState) {
        if (selected != null && tripsLoadState == TripsViewModel.TripsLoadState.LOADED && current == null) {
            selected = null
            section = "detail"
            itineraryDayToOpen = null
        }
    }
    if (editingTripId != null || creatingTrip) {
        if (editingTrip == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }
            return
        }
        TripEditorScreen(
            trip = editingTrip,
            formRevision = editFormRevision,
            restoredDraft = conflictDraft,
            people = household.people,
            preferences = preferences,
            viewModel = viewModel,
            saving = savingTrip,
            onDraftsChanged = { activeCoverDraftIds = it.toList() },
            onConflictDraftApplied = { conflictDraft = null },
            onBack = { activeCoverDraftIds = emptyList(); editingTripId = null; editingExpectedVersion = null; latestTripForEdit = null; conflictDraft = null; creatingTrip = false },
            onSave = { snapshot ->
                val name = editingTrip.name.ifBlank { snapshot.destination.trim() }
                viewModel.saveTrip(editingTrip.id.takeIf { it.isNotBlank() }, editingExpectedVersion, name, snapshot.destination.trim(), snapshot.startDate, snapshot.endDate, snapshot.participantIds, editingTrip.notes, snapshot.coverAttachmentId, snapshot.pendingCoverDraftId, snapshot.cropScale, snapshot.cropOffsetX, snapshot.cropOffsetY, onSaved = {
                    editingTripId = null
                    editingExpectedVersion = null
                    latestTripForEdit = null
                    conflictDraft = null
                    activeCoverDraftIds = emptyList()
                    creatingTrip = false
                }, onStale = { latest -> latestTripForEdit = latest; conflictDraft = snapshot; tripEditConflict = true })
            },
        )
        if (tripEditConflict) AlertDialog(
            onDismissRequest = { tripEditConflict = false },
            title = { Text("El viaje cambió en otro dispositivo") },
            text = { Text("Al recargar se usarán los datos más recientes en los campos que no modificaste; tus cambios y la carátula se conservarán.") },
            confirmButton = {
                Button(onClick = {
                    latestTripForEdit?.let { latest ->
                        conflictDraft = conflictDraft?.let { reconcileTripEditorDraft(latest, it) }
                        editingExpectedVersion = latest.version
                        editFormRevision++
                    }
                    tripEditConflict = false
                }) { Text("Recargar y conservar cambios") }
            },
            dismissButton = { TextButton(onClick = { tripEditConflict = false }) { Text("Seguir revisando") } },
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
            current?.takeIf { section != "detail" && section != "luggage" && section != "itinerary" && !(section == "preparation" && preparationEditorOpen) }?.let { activeTrip ->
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
                    onCreate = { creatingTrip = true; editingTripId = null; editingExpectedVersion = null; latestTripForEdit = null; conflictDraft = null; activeCoverDraftIds = emptyList(); editFormRevision++ },
                    onOpen = { selected = it.id; itineraryDayToOpen = null; section = "detail" },
                    onOpenItinerary = {
                        selected = it.id
                        itineraryDayToOpen = itineraryDayIndexFor(it, null, todayEpochDay)
                        itineraryNavigationRequestId++
                        section = "itinerary"
                    },
                    onEdit = { editingTripId = it.id; editingExpectedVersion = it.version; latestTripForEdit = null; conflictDraft = null; activeCoverDraftIds = emptyList(); creatingTrip = false; editFormRevision++ },
                    onDelete = { deleteCandidate = it },
                    showAllPlanning = showAllPlanning,
                    onToggleAllPlanning = { showAllPlanning = it },
                    showAllCompleted = showAllCompleted,
                    onToggleAllCompleted = { showAllCompleted = it },
                )
            }
        } else {
            tripSectionStateHolder.SaveableStateProvider("${current.id}:$section") { when (section) {
                "preparation" -> PreparationScreen(current, preferences.colorTheme, household.people, todayEpochDay, preparationItemToEdit, { preparationItemToEdit = null }, viewModel, Modifier.fillMaxSize().padding(padding), { section = "detail" }, { section = "catalog" }, { section = "luggage" }, { preparationEditorOpen = it })
                "luggage" -> TripLuggageScreen(current, preferences.colorTheme, viewModel, Modifier.fillMaxSize().padding(padding), onBack = { section = "preparation" })
                "itinerary" -> ItineraryScreenV2(
                    current,
                    preferences.colorTheme,
                    viewModel,
                    Modifier.fillMaxSize().padding(padding),
                    itineraryDayToOpen,
                    itineraryNavigationRequestId,
                    onBack = { section = "detail" },
                    onEditDates = { editingTripId = current.id; editingExpectedVersion = current.version; latestTripForEdit = null; conflictDraft = null; activeCoverDraftIds = emptyList(); creatingTrip = false; editFormRevision++ },
                )
                "catalog" -> CatalogScreen(current, preferences.colorTheme, viewModel, Modifier.fillMaxSize().padding(padding), { section = "preparation" })
                "information" -> TripInformationScreen(current, household.people, viewModel, Modifier.fillMaxSize().padding(padding))
                else -> TripDetailScreen(
                    trip = current,
                    colorTheme = preferences.colorTheme,
                    now = now,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    onBack = { selected = null },
                    onEdit = { editingTripId = current.id; editingExpectedVersion = current.version; latestTripForEdit = null; conflictDraft = null; activeCoverDraftIds = emptyList(); creatingTrip = false; editFormRevision++ },
                    onDelete = { deleteCandidate = current },
                    onPreparation = { section = "preparation" },
                    onPreparationItem = { item -> preparationItemToEdit = item.id; section = "preparation" },
                    onItinerary = { dayIndex ->
                        itineraryDayToOpen = itineraryDayIndexFor(current, dayIndex, todayEpochDay)
                        itineraryNavigationRequestId++
                        section = "itinerary"
                    },
                    onInformation = { section = "information" },
                )
            } }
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
                        TripSummaryCard(trip, TripStatus.IN_PROGRESS, now, settings.inProgressInfo, settings.showInProgressCover, viewModel, onOpen, onOpenItinerary, onEdit, onDelete)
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
                            now, settings.planningInfo, settings.showPlanningCover, viewModel, onOpen, onOpenItinerary, onEdit, onDelete,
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
                        TripSummaryCard(trip, TripStatus.COMPLETED, now, settings.completedInfo, settings.showCompletedCover, viewModel, onOpen, onOpenItinerary, onEdit, onDelete, compact = true)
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
    showCoverPreference: Boolean,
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
    val showCover = trip.coverAttachmentId != null && showCoverPreference
    Card(onClick = { onOpen(trip) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = container)) {
        Column(
            Modifier.fillMaxWidth().padding(if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            if (showCover && !compact) {
                LocalTripCoverImage(
                    requireNotNull(trip.coverAttachmentId), viewModel, trip.coverCropScale, trip.coverCropOffsetX, trip.coverCropOffsetY,
                    Modifier.fillMaxWidth().height(if (status == TripStatus.IN_PROGRESS) 104.dp else 150.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (compact && showCover) {
                    LocalTripCoverImage(requireNotNull(trip.coverAttachmentId), viewModel, trip.coverCropScale, trip.coverCropOffsetX, trip.coverCropOffsetY, Modifier.width(88.dp).height(70.dp))
                } else {
                    DomesticIcon(DomesticIcons.Location, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (compact) 20.dp else 28.dp))
                }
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
internal fun ObservationPlaceholder(state: TripsObservation<*>, failedMessage: String) {
    if (state == TripsObservation.Failed) {
        Text(failedMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    } else {
        androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    }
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
                TripInfoToggle("Mostrar carátula", value.showPlanningCover) { checked -> onUpdate { current -> current.copy(tripDashboard = current.tripDashboard.copy(showPlanningCover = checked)) } }
            }
        }
        item {
            TripSettingsCard("En curso · siempre se muestran todos") {
                listOf("Fechas del viaje" to "dates", "Participantes" to "participants", "Duración" to "duration", "Día actual del viaje" to "day", "Barra de progreso temporal" to "timeline", "Próxima actividad" to "nextActivity").forEach { (label, key) ->
                    TripInfoToggle(label, key in value.inProgressInfo) { checked -> onUpdate { current -> current.updateTripInfo("active", key, checked) } }
                }
                TripInfoToggle("Mostrar carátula", value.showInProgressCover) { checked -> onUpdate { current -> current.copy(tripDashboard = current.tripDashboard.copy(showInProgressCover = checked)) } }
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
                TripInfoToggle("Mostrar carátula", value.showCompletedCover) { checked -> onUpdate { current -> current.copy(tripDashboard = current.tripDashboard.copy(showCompletedCover = checked)) } }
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

@Composable private fun PreparationScreen(
    trip: TripItem,
    theme: ColorTheme,
    people: List<Person>,
    todayEpochDay: Long,
    editPreparationId: String?,
    onPreparationEditConsumed: () -> Unit,
    viewModel: TripsViewModel,
    modifier: Modifier,
    onBack: () -> Unit,
    onCatalog: () -> Unit,
    onLuggage: () -> Unit,
    onEditorVisibilityChanged: (Boolean) -> Unit,
) {
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val decisionFlow = remember(trip.id) { viewModel.catalogDecisions(trip.id) }
    val luggageFlow = remember(trip.id) { viewModel.luggage(trip.id) }
    val preparationStateFlow = remember(preparationFlow) { preparationFlow.observeWithLoading() }
    val decisionStateFlow = remember(decisionFlow) { decisionFlow.observeWithLoading() }
    val luggageStateFlow = remember(luggageFlow) { luggageFlow.observeWithLoading() }
    val preparationState by preparationStateFlow.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val decisionState by decisionStateFlow.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val luggageState by luggageStateFlow.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val preparation = (preparationState as? TripsObservation.Loaded)?.value
    val decisions = (decisionState as? TripsObservation.Loaded)?.value
    val luggage = (luggageState as? TripsObservation.Loaded)?.value
    var editing by remember { mutableStateOf<TripPreparationItem?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf(TripPreparationStatusFilter.PENDING) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var assigneeFilter by rememberSaveable { mutableStateOf("__all__") }
    var sort by rememberSaveable { mutableStateOf(TripPreparationSort.DUE_DATE) }
    var grouping by rememberSaveable { mutableStateOf(TripPreparationGrouping.NONE) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TripPreparationItem?>(null) }
    var staleEdit by remember { mutableStateOf(false) }
    var confirmDiscardStale by remember { mutableStateOf(false) }
    val preparationListState = rememberLazyListState()
    val editorVisible = creating || editing != null
    DisposableEffect(editorVisible) {
        onEditorVisibilityChanged(editorVisible)
        onDispose { if (editorVisible) onEditorVisibilityChanged(false) }
    }
    fun snapshotForEdit(item: TripPreparationItem): TripPreparationItem = item.copy(
        catalogDecisionVersion = item.catalogId?.let { id -> decisions?.firstOrNull { it.catalogId == id }?.version },
    )
    LaunchedEffect(preparation, decisions, editPreparationId) {
        val targetId = editPreparationId ?: return@LaunchedEffect
        if (decisions == null) return@LaunchedEffect
        preparation?.firstOrNull { it.id == targetId }?.let { editing = snapshotForEdit(it); onPreparationEditConsumed() }
    }
    val progress = if (preparation != null && decisions != null) TripDashboardRules.preparationProgress(
        preparation, decisions, TripCatalog.entries.mapTo(mutableSetOf()) { it.id }, TripCatalog.entries.size, todayEpochDay,
    ) else null
    val activeTasks = preparation.orEmpty().filter { item ->
        item.catalogId == null || decisions.orEmpty().any { it.catalogId == item.catalogId && it.state == TripCatalogStates.REQUIRED }
    }.distinctBy { it.catalogId?.let { id -> "catalog:$id" } ?: "custom:${it.id}" }
    val statusTasks = when (status) {
        TripPreparationStatusFilter.PENDING -> activeTasks.filterNot { it.completed }
        TripPreparationStatusFilter.COMPLETED -> activeTasks.filter { it.completed }
        TripPreparationStatusFilter.ALL -> activeTasks
    }
    val assigneeTasks = when (assigneeFilter) {
        "__unassigned__" -> statusTasks.filter { it.assignedPersonId == null }
        "__historical__" -> statusTasks.filter { it.assignedPersonId != null && it.assignedPersonId !in trip.participantIds }
        "__all__" -> statusTasks
        else -> statusTasks.filter { it.assignedPersonId == assigneeFilter }
    }
    val categoryTasks = TripPreparationRules.categoryFilter(assigneeTasks, categoryFilter)
    val visibleTasks = TripPreparationRules.sort(categoryTasks, sort, todayEpochDay)
    val personNames = people.associate { it.id to it.name }
    val tripDates = listOfNotNull(trip.startDate, trip.endDate).mapNotNull { runCatching { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES"))) }.getOrNull() }.distinct().joinToString(" · ")
    val image = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    if (!editorVisible) LazyColumn(state = preparationListState, modifier = modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "preparation-header") {
            Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))) {
                Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .80f)).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                        Column {
                            Text("Preparación", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (trip.destination.isNotBlank()) Text(trip.destination, style = MaterialTheme.typography.bodyMedium)
                            if (tripDates.isNotBlank()) Text(tripDates, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item(key = "preparation-progress") {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Estado de preparación", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (progress == null) ObservationPlaceholder(
                        if (preparationState == TripsObservation.Failed || decisionState == TripsObservation.Failed) TripsObservation.Failed else TripsObservation.Loading,
                        "No se pudo cargar el progreso",
                    ) else {
                        Text("Catálogo revisado: ${progress.reviewedCatalogEntries}/${progress.totalCatalogEntries}", style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { if (progress.totalCatalogEntries == 0) 0f else progress.reviewedCatalogEntries.toFloat() / progress.totalCatalogEntries },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Tareas completadas: ${progress.completedTasks}/${progress.totalTasks}", style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { if (progress.totalTasks == 0) 0f else progress.completedTasks.toFloat() / progress.totalTasks },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pendientes ${progress.pendingTasks}", style = MaterialTheme.typography.labelMedium)
                            Text("Vencidas ${progress.overdueTasks}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            Text("Completadas ${progress.completedTasks}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        item(key = "catalog-access") {
            val unreviewed = if (decisions == null) null else TripCatalog.entries.count { entry -> decisions.none { it.catalogId == entry.id && it.state in setOf(TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED) } }
            PreparationAccessCard(DomesticIcons.Tasks, "Catálogo de preparativos", unreviewed?.let { if (it == 0) "Todo revisado · $it sin revisar" else "$it sin revisar" } ?: "", onCatalog)
        }
        item(key = "luggage-access") {
            val preparedCount = luggage?.count { it.prepared }
            PreparationAccessCard(DomesticIcons.Trips, "Equipaje", if (luggage == null) "" else "$preparedCount/${luggage.size} preparados", onLuggage,
                luggage?.let { if (it.isEmpty()) 0f else preparedCount!!.toFloat() / it.size })
        }
        item(key = "new-preparation") {
            Card(onClick = { editing = null; creating = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .15f))) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    DomesticIcon(DomesticIcons.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Nuevo preparativo", Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item(key = "preparation-tasks-heading") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tareas de preparación", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { filtersOpen = !filtersOpen }) { DomesticIcon(DomesticIcons.Filter, "Filtros", Modifier.size(19.dp)); Text("Filtros", Modifier.padding(start = 5.dp)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TripPreparationStatusFilter.entries.forEach { option ->
                    TextButton(onClick = { status = option }, modifier = Modifier.weight(1f)) {
                        val count = when (option) {
                            TripPreparationStatusFilter.PENDING -> activeTasks.count { !it.completed }
                            TripPreparationStatusFilter.COMPLETED -> activeTasks.count { it.completed }
                            TripPreparationStatusFilter.ALL -> activeTasks.size
                        }
                        val label = when (option) { TripPreparationStatusFilter.PENDING -> "Pendientes"; TripPreparationStatusFilter.COMPLETED -> "Completadas"; TripPreparationStatusFilter.ALL -> "Todas" }
                        Text("$label ($count)",
                            color = if (status == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (filtersOpen) PreparationFilters(people.filter { it.id in trip.participantIds }, statusTasks.any { it.assignedPersonId != null && it.assignedPersonId !in trip.participantIds }, categoryFilter, assigneeFilter, sort, grouping,
                onCategory = { categoryFilter = it }, onAssignee = { assigneeFilter = it }, onSort = { sort = it }, onGrouping = { grouping = it },
                onReset = { categoryFilter = null; assigneeFilter = "__all__"; sort = TripPreparationSort.DUE_DATE; grouping = TripPreparationGrouping.NONE })
        }
        if (preparation == null) item { ObservationPlaceholder(preparationState, "No se pudieron cargar los preparativos") }
        else if (visibleTasks.isEmpty()) item { Text(if (preparation.isEmpty()) "No hay preparativos todavía." else "No hay tareas para estos filtros.", modifier = Modifier.padding(vertical = 14.dp)) }
        else when (grouping) {
            TripPreparationGrouping.NONE -> items(visibleTasks, key = { "prep-${it.id}" }) { item ->
                PreparationTaskCard(item, item.assignedPersonId?.let { personNames[it] ?: "Responsable anterior" }, todayEpochDay,
                    onToggle = { viewModel.togglePreparation(item) }, onEdit = { editing = snapshotForEdit(item) },
                    onDelete = { deleteCandidate = item }, onMarkNotRequired = { item.catalogId?.let { viewModel.setCatalogDecision(trip.id, it, TripCatalogStates.NOT_REQUIRED) } })
            }
            TripPreparationGrouping.CATEGORY -> visibleTasks.groupBy { it.category }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (category, rows) ->
                item(key = "prep-category-$category") { Text(category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(rows, key = { "prep-$category-${it.id}" }) { item -> PreparationTaskCard(item, item.assignedPersonId?.let { personNames[it] ?: "Responsable anterior" }, todayEpochDay,
                    onToggle = { viewModel.togglePreparation(item) }, onEdit = { editing = snapshotForEdit(item) }, onDelete = { deleteCandidate = item },
                    onMarkNotRequired = { item.catalogId?.let { viewModel.setCatalogDecision(trip.id, it, TripCatalogStates.NOT_REQUIRED) } }) }
            }
            TripPreparationGrouping.ASSIGNEE -> visibleTasks.groupBy { it.assignedPersonId }.entries.sortedBy { it.key?.let(personNames::get) ?: "" }.forEach { (personId, rows) ->
                item(key = "prep-assignee-${personId ?: "none"}") { Text(personId?.let(personNames::get) ?: "Sin responsable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(rows, key = { "prep-${personId ?: "none"}-${it.id}" }) { item -> PreparationTaskCard(item, item.assignedPersonId?.let { personNames[it] ?: "Responsable anterior" }, todayEpochDay,
                    onToggle = { viewModel.togglePreparation(item) }, onEdit = { editing = snapshotForEdit(item) }, onDelete = { deleteCandidate = item },
                    onMarkNotRequired = { item.catalogId?.let { viewModel.setCatalogDecision(trip.id, it, TripCatalogStates.NOT_REQUIRED) } }) }
            }
        }
        item(key = "preparation-bottom-space") { Spacer(Modifier.height(20.dp)) }
    }
    if (creating || editing != null) PreparationEditorScreen(
        trip = trip, theme = theme, people = people, existing = editing, saving = viewModel.savingPreparation.collectAsStateWithLifecycle().value,
        staleEdit = staleEdit,
        onCancel = { if (staleEdit) confirmDiscardStale = true else { creating = false; editing = null } },
        onSave = { item, name, dueDate, personId, notes, category ->
            viewModel.savePreparation(
                existing = item,
                tripId = trip.id,
                name = name,
                category = category,
                dueDate = dueDate,
                assignedPersonId = personId,
                notes = notes,
                onSaved = { creating = false; editing = null; staleEdit = false },
                onStale = { staleEdit = true },
            )
        },
    )
    if (confirmDiscardStale) AlertDialog(
        onDismissRequest = { confirmDiscardStale = false },
        title = { Text("Cambios no guardados") },
        text = { Text("La tarea cambió o se retiró en otro dispositivo. Si sales ahora, se descartará el texto que has introducido.") },
        confirmButton = { Button(onClick = { confirmDiscardStale = false; creating = false; editing = null; staleEdit = false }) { Text("Salir y descartar") } },
        dismissButton = { TextButton(onClick = { confirmDiscardStale = false }) { Text("Seguir editando") } },
    )
    deleteCandidate?.let { item ->
        AlertDialog(onDismissRequest = { deleteCandidate = null }, title = { Text("Eliminar preparativo") },
            text = { Text("Se eliminará «${item.name}» de este viaje.") },
            confirmButton = { Button(onClick = { viewModel.deletePreparation(item); deleteCandidate = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") } })
    }
}

@Composable private fun PreparationAccessCard(icon: DomesticIcons, title: String, detail: String, onClick: () -> Unit, progress: Float? = null) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Text(title, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
            }
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall)
            progress?.let { androidx.compose.material3.LinearProgressIndicator(progress = { it.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

@Composable private fun PreparationTaskCard(
    item: TripPreparationItem, assignee: String?, todayEpochDay: Long,
    onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onMarkNotRequired: () -> Unit,
) {
    var menu by remember(item.id) { mutableStateOf(false) }
    val overdue = TripPreparationRules.isOverdue(item, todayEpochDay)
    Card(onClick = onEdit, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = item.completed, onCheckedChange = { onToggle() }, enabled = item.catalogId != TripCatalog.PACKING_PREPARATION_ID)
            DomesticIcon(TripCategoryIconMapping.forCategory(item.category), null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = if (item.completed) FontWeight.Normal else FontWeight.SemiBold)
                Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val metadata = listOfNotNull(item.dueDate?.let { runCatching { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES"))) }.getOrNull() }, assignee).joinToString(" · ")
                if (metadata.isNotBlank()) Text(metadata, style = MaterialTheme.typography.labelSmall, color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                if (overdue) Text("Vencida", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                if (item.notes.isNotBlank()) Text("Con notas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.catalogId == TripCatalog.PACKING_PREPARATION_ID) Text("Estado desde Equipaje", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { DomesticIcon(DomesticIcons.More, "Más opciones") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { menu = false; onEdit() })
                    if (item.catalogId != null) DropdownMenuItem(text = { Text("Marcar no necesaria") }, onClick = { menu = false; onMarkNotRequired() })
                    else DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable private fun PreparationFilters(
    people: List<Person>, historicalAvailable: Boolean, category: String?, assignee: String, sort: TripPreparationSort, grouping: TripPreparationGrouping,
    onCategory: (String?) -> Unit, onAssignee: (String) -> Unit, onSort: (TripPreparationSort) -> Unit,
    onGrouping: (TripPreparationGrouping) -> Unit, onReset: () -> Unit,
) {
    var categoryMenu by remember { mutableStateOf(false) }; var assigneeMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }; var groupingMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PreparationFilterMenu("Categoría", category?.let { TripCatalog.categoryById[it]?.name } ?: "Todas", categoryMenu, { categoryMenu = it }) {
                DropdownMenuItem(text = { Text("Todas") }, onClick = { onCategory(null); categoryMenu = false })
                TripCatalog.categories.forEach { entry -> DropdownMenuItem(text = { Text(entry.name) }, onClick = { onCategory(entry.id); categoryMenu = false }) }
            }
        PreparationFilterMenu("Responsable", when (assignee) { "__all__" -> "Todos"; "__unassigned__" -> "Sin responsable"; "__historical__" -> "Asignaciones históricas"; else -> people.firstOrNull { it.id == assignee }?.name ?: "Persona eliminada" }, assigneeMenu, { assigneeMenu = it }) {
                DropdownMenuItem(text = { Text("Todos") }, onClick = { onAssignee("__all__"); assigneeMenu = false })
                DropdownMenuItem(text = { Text("Sin responsable") }, onClick = { onAssignee("__unassigned__"); assigneeMenu = false })
                if (historicalAvailable) DropdownMenuItem(text = { Text("Asignaciones históricas") }, onClick = { onAssignee("__historical__"); assigneeMenu = false })
                people.forEach { person -> DropdownMenuItem(text = { Text(person.name) }, onClick = { onAssignee(person.id); assigneeMenu = false }) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PreparationFilterMenu("Orden", when (sort) { TripPreparationSort.DUE_DATE -> "Vencimiento"; TripPreparationSort.NAME -> "Nombre"; TripPreparationSort.CREATED -> "Creación" }, sortMenu, { sortMenu = it }) {
                TripPreparationSort.entries.forEach { value -> DropdownMenuItem(text = { Text(when (value) { TripPreparationSort.DUE_DATE -> "Vencimiento"; TripPreparationSort.NAME -> "Nombre"; TripPreparationSort.CREATED -> "Creación" }) }, onClick = { onSort(value); sortMenu = false }) }
            }
            PreparationFilterMenu("Agrupar", when (grouping) { TripPreparationGrouping.NONE -> "Ninguno"; TripPreparationGrouping.CATEGORY -> "Categoría"; TripPreparationGrouping.ASSIGNEE -> "Responsable" }, groupingMenu, { groupingMenu = it }) {
                TripPreparationGrouping.entries.forEach { value -> DropdownMenuItem(text = { Text(when (value) { TripPreparationGrouping.NONE -> "Ninguno"; TripPreparationGrouping.CATEGORY -> "Categoría"; TripPreparationGrouping.ASSIGNEE -> "Responsable" }) }, onClick = { onGrouping(value); groupingMenu = false }) }
            }
            TextButton(onClick = onReset) { Text("Restablecer") }
        }
    }
}

@Composable private fun PreparationFilterMenu(label: String, value: String, expanded: Boolean, onExpanded: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box {
        TextButton(onClick = { onExpanded(true) }) { Text("$label: $value") }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpanded(false) }, content = content)
    }
}

@Composable private fun PreparationEditorScreen(
    trip: TripItem, theme: ColorTheme, people: List<Person>, existing: TripPreparationItem?, saving: Boolean, staleEdit: Boolean,
    onCancel: () -> Unit, onSave: (TripPreparationItem?, String, Long?, String?, String, String) -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var dueDate by remember(existing?.id) { mutableStateOf(existing?.dueDate) }
    var assignee by remember(existing?.id) { mutableStateOf(existing?.assignedPersonId) }
    val historicalAssigneeId = existing?.assignedPersonId?.takeIf { it !in trip.participantIds }
    var categoryId by remember(existing?.id) { mutableStateOf(existing?.let { TripCatalog.categoryId(it.category) } ?: TripCatalog.categories.first().id) }
    var categoryExpanded by remember { mutableStateOf(false) }; var assigneeExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val category = TripCatalog.categoryById[categoryId]?.name ?: TripCatalog.categories.first().name
    val context = LocalContext.current
    val headerImage = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    BackHandler(enabled = !saving) { onCancel() }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp).testTag("via10-preparation-editor"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(154.dp).clip(RoundedCornerShape(22.dp))) {
                Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .84f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel, enabled = !saving) { DomesticIcon(DomesticIcons.Back, "Volver a Preparación") }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(if (existing == null) "Nuevo preparativo" else "Editar preparativo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(trip.destination, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DomesticIcon(DomesticIcons.Tasks, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Datos del preparativo", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(name, { name = it; error = null }, Modifier.fillMaxWidth(), label = { Text("Nombre *") }, singleLine = true)
                    Box {
                        TextButton(onClick = { if (existing?.catalogId == null) categoryExpanded = true }, enabled = existing?.catalogId == null) { Text("Categoría: $category"); DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp)) }
                        DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                            TripCatalog.categories.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = { categoryId = option.id; categoryExpanded = false }) }
                        }
                    }
                    if (existing?.catalogId != null) Text("Comprobación vinculada al catálogo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DomesticIcon(DomesticIcons.People, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Responsabilidad y fecha", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Box {
                        TextButton(onClick = { assigneeExpanded = true }) { Text("Responsable: ${people.firstOrNull { it.id == assignee }?.name ?: if (assignee != null) "Responsable anterior" else "Sin responsable"}"); DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp)) }
                        DropdownMenu(expanded = assigneeExpanded, onDismissRequest = { assigneeExpanded = false }) {
                            DropdownMenuItem(text = { Text("Sin responsable") }, onClick = { assignee = null; assigneeExpanded = false })
                            historicalAssigneeId?.let { id -> DropdownMenuItem(text = { Text("${people.firstOrNull { it.id == id }?.name ?: "Persona eliminada"} (histórico)") }, onClick = { assignee = id; assigneeExpanded = false }) }
                            people.filter { it.id in trip.participantIds }.forEach { person -> DropdownMenuItem(text = { Text(person.name) }, onClick = { assignee = person.id; assigneeExpanded = false }) }
                        }
                    }
                    DateChoice("Fecha límite", dueDate, onSelect = { dueDate = it }, onClear = { dueDate = null }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(notes, { notes = it; error = null }, Modifier.fillMaxWidth(), label = { Text("Información opcional") }, minLines = 3)
                }
            }
        }
        item {
            if (staleEdit) Text("Esta tarea cambió o se retiró en otro dispositivo. Tus datos permanecen en esta pantalla; salir pedirá confirmar su descarte.", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel, enabled = !saving, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(onClick = { if (name.isBlank()) error = "El nombre es obligatorio" else onSave(existing, name.trim(), dueDate, assignee, notes.trim(), category) }, enabled = !saving && !staleEdit && name.isNotBlank(), modifier = Modifier.weight(1f)) {
                    Text(if (saving) "Guardando…" else "Guardar")
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable private fun CatalogScreen(trip: TripItem, theme: ColorTheme, viewModel: TripsViewModel, modifier: Modifier, onBack: () -> Unit) {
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
    val required = TripCatalog.entries.count { decisionMap[it.id]?.state == TripCatalogStates.REQUIRED }
    val reviewed = TripCatalog.entries.count { decisionMap[it.id]?.state in setOf(TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED) }
    fun summary(entries: List<TripCatalogEntry>): String {
        val reviewedCount = entries.count { decisionMap[it.id]?.state in setOf(TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED) }
        val requiredCount = entries.count { decisionMap[it.id]?.state == TripCatalogStates.REQUIRED }
        return "$reviewedCount/${entries.size} revisadas · $requiredCount necesarias"
    }
    val visibleIds = when (filter) {
        TripCatalogStates.UNREVIEWED -> TripCatalog.entries.filter { decisionMap[it.id]?.state !in setOf(TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED) }.mapTo(mutableSetOf()) { it.id }
        TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED -> TripCatalog.entries.filter { decisionMap[it.id]?.state == filter }.mapTo(mutableSetOf()) { it.id }
        else -> TripCatalog.entries.mapTo(mutableSetOf()) { it.id }
    }
    var expandedCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedSubcategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var bulkTarget by remember { mutableStateOf<CatalogBulkTarget?>(null) }
    val image = when (theme) { ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green; ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple; ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Box(Modifier.fillMaxWidth().height(145.dp).clip(RoundedCornerShape(22.dp))) {
            Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .82f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column(Modifier.weight(1f)) { Text("Catálogo de preparativos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(trip.destination, style = MaterialTheme.typography.bodySmall) }
            }
        } }
        if (preparation == null || decisions == null) {
            item {
                val failed = preparationState == TripsObservation.Failed || decisionState == TripsObservation.Failed
                ObservationPlaceholder(if (failed) TripsObservation.Failed else TripsObservation.Loading, "No se pudo cargar el catálogo")
            }
        } else {
        item {
            val notRequired = reviewed - required
            val unreviewed = TripCatalog.entries.size - reviewed
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Revisión del catálogo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.LinearProgressIndicator(progress = { reviewed.toFloat() / TripCatalog.entries.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                    Text("$reviewed de ${TripCatalog.entries.size} revisadas", fontWeight = FontWeight.SemiBold)
                    Text("Sin revisar: $unreviewed  ·  Necesarias: $required  ·  No necesarias: $notRequired", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("ALL" to "Todas", TripCatalogStates.UNREVIEWED to "Sin revisar", TripCatalogStates.REQUIRED to "Necesarias", TripCatalogStates.NOT_REQUIRED to "No necesarias").forEach { (value, label) -> TextButton(onClick = { filter = value }) { Text(label) } }
        } }
        if (visibleIds.isEmpty()) item { Text("No hay comprobaciones para este filtro.", modifier = Modifier.padding(vertical = 12.dp)) }
        TripCatalog.categories.forEach { category ->
            val entries = category.entries.filter { it.id in visibleIds }
            if (entries.isNotEmpty()) {
                val categoryOpen = category.id in expandedCategories
                item(key = "catalog-category-${category.id}") {
                    CatalogGroupHeader(category.name, category.entries.size, summary(category.entries), categoryOpen,
                        onToggle = { expandedCategories = if (categoryOpen) expandedCategories - category.id else expandedCategories + category.id },
                        onBulk = { state -> bulkTarget = CatalogBulkTarget(category.name, catalogBulkScope(category), state) },
                        icon = TripCategoryIconMapping.forCategoryId(category.id))
                }
                if (categoryOpen) {
                    category.subcategories.forEachIndexed { index, subcategory ->
                        val subEntries = subcategory.entries.filter { it.id in visibleIds }
                        if (subEntries.isNotEmpty()) {
                            val subId = "${category.id}:${subcategory.id ?: "general-$index"}"
                            if (subcategory.name != null) {
                                val subOpen = subId in expandedSubcategories
                                item(key = "catalog-subcategory-$subId") {
                                    CatalogGroupHeader(subcategory.name, subcategory.entries.size, summary(subcategory.entries), subOpen,
                                        onToggle = { expandedSubcategories = if (subOpen) expandedSubcategories - subId else expandedSubcategories + subId },
                                        onBulk = { state -> bulkTarget = CatalogBulkTarget(subcategory.name, catalogBulkScope(subcategory), state) }, compact = true)
                                }
                                if (subOpen) items(subEntries, key = { "catalog-entry-${it.id}" }) { entry ->
                                    CatalogEntryRow(trip, entry, decisionMap[entry.id]?.state ?: TripCatalogStates.UNREVIEWED, preparation, viewModel)
                                }
                            } else {
                                items(subEntries, key = { "catalog-entry-${it.id}" }) { entry ->
                                    CatalogEntryRow(trip, entry, decisionMap[entry.id]?.state ?: TripCatalogStates.UNREVIEWED, preparation, viewModel)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
    bulkTarget?.let { target ->
        val entries = target.entries
        val state = target.state
        val summary = catalogBulkSummary(entries, decisions.orEmpty(), preparation.orEmpty(), state)
        AlertDialog(onDismissRequest = { bulkTarget = null }, title = { Text("Aplicar a ${target.label}") },
            text = { Text(buildString {
                append("${summary.totalChecks} comprobaciones en el alcance completo. Cambiarán ${summary.decisionsToChange} decisiones.")
                append(" Se retirarán ${summary.activeTasksToWithdraw} tareas activas; ${summary.completedTasksAffected} completadas están afectadas.")
                append(if (summary.hasPersonalData) " Hay tareas con responsable, fecha límite o notas; esos datos históricos se conservarán." else " No hay datos personalizados en las tareas afectadas.")
                append(" Cancelar no modifica nada.")
            }) },
            confirmButton = { Button(onClick = { viewModel.setCatalogDecisions(trip.id, entries.map { it.id }, state); bulkTarget = null }) { Text(if (state == TripCatalogStates.NOT_REQUIRED) "Marcar no necesarias" else "Restablecer sin revisar") } },
            dismissButton = { TextButton(onClick = { bulkTarget = null }) { Text("Cancelar") } })
    }
}

private data class CatalogBulkTarget(val label: String, val entries: List<TripCatalogEntry>, val state: String)

internal data class CatalogBulkSummary(
    val totalChecks: Int,
    val decisionsToChange: Int,
    val activeTasksToWithdraw: Int,
    val completedTasksAffected: Int,
    val hasPersonalData: Boolean,
)

internal fun catalogBulkSummary(
    entries: List<TripCatalogEntry>,
    decisions: List<TripCatalogDecisionItem>,
    activeTasks: List<TripPreparationItem>,
    targetState: String,
): CatalogBulkSummary {
    val ids = entries.mapTo(mutableSetOf()) { it.id }
    val states = decisions.associate { it.catalogId to it.state }
    val affectedTasks = activeTasks.filter { it.catalogId in ids }
    val withdrawsTasks = targetState != TripCatalogStates.REQUIRED
    return CatalogBulkSummary(
        totalChecks = entries.size,
        decisionsToChange = entries.count { (states[it.id] ?: TripCatalogStates.UNREVIEWED) != targetState },
        activeTasksToWithdraw = if (withdrawsTasks) affectedTasks.size else 0,
        completedTasksAffected = if (withdrawsTasks) affectedTasks.count { it.completed } else 0,
        hasPersonalData = affectedTasks.any { it.assignedPersonId != null || it.dueDate != null || it.notes.isNotBlank() },
    )
}

internal fun catalogBulkScope(category: TripCatalogCategory): List<TripCatalogEntry> = category.entries
internal fun catalogBulkScope(subcategory: TripCatalogSubcategory): List<TripCatalogEntry> = subcategory.entries

@Composable private fun CatalogEntryRow(trip: TripItem, entry: TripCatalogEntry, state: String, preparation: List<com.majyd.casa.data.model.TripPreparationItem>, viewModel: TripsViewModel) {
    val linkedPreparation = preparation.firstOrNull { it.catalogId == entry.id }
    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (linkedPreparation != null) Text(if (linkedPreparation.completed) "Completada" else "Tarea", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(TripCatalogStates.UNREVIEWED to "Sin revisar", TripCatalogStates.REQUIRED to "Necesaria", TripCatalogStates.NOT_REQUIRED to "No necesaria").forEach { (option, label) ->
                    TextButton(onClick = { if (state != option) viewModel.setCatalogDecision(trip.id, entry.id, option) }, modifier = Modifier.weight(1f)) {
                        if (state == option) DomesticIcon(DomesticIcons.Confirm, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, fontWeight = if (state == option) FontWeight.Bold else FontWeight.Normal, color = if (state == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable private fun CatalogGroupHeader(title: String, count: Int, statusSummary: String, expanded: Boolean, onToggle: () -> Unit, onBulk: (String) -> Unit, compact: Boolean = false, icon: DomesticIcons = DomesticIcons.Tasks) {
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(if (compact) 14.dp else 18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = if (compact) .08f else .14f))) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggle, modifier = Modifier.weight(1f)) {
                DomesticIcon(if (expanded) DomesticIcons.Remove else DomesticIcons.Add, if (expanded) "Contraer" else "Desplegar", Modifier.size(16.dp))
                DomesticIcon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 7.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("$title ($count)", textAlign = TextAlign.Start, style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(statusSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { DomesticIcon(DomesticIcons.More, "Acciones para $title") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(TripCatalogStates.NOT_REQUIRED to "Marcar no necesarias", TripCatalogStates.UNREVIEWED to "Restablecer sin revisar").forEach { (state, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; onBulk(state) })
                    }
                }
            }
        }
    }
}

internal fun itineraryDayIndexFor(trip: TripItem, requestedDayIndex: Int?, todayEpochDay: Long): Int {
    val dayCount = TripDashboardRules.inclusiveDuration(trip.startDate, trip.endDate)
        ?.takeIf { it in 1..Int.MAX_VALUE.toLong() }
        ?.toInt()
        ?: return 0
    requestedDayIndex?.takeIf { it in 0 until dayCount }?.let { return it }
    if (TripDashboardRules.status(trip, todayEpochDay) == TripStatus.IN_PROGRESS) {
        val currentDayIndex = TripDashboardRules.currentDay(trip.startDate, todayEpochDay)
            ?.minus(1L)
            ?.takeIf { it in 0 until dayCount.toLong() }
            ?.toInt()
        if (currentDayIndex != null) return currentDayIndex
    }
    return 0
}

@Composable private fun ItineraryScreenV2(
    trip: TripItem,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    modifier: Modifier,
    initialDayIndex: Int? = null,
    navigationRequestId: Int = 0,
    onBack: () -> Unit,
    onEditDates: () -> Unit,
) {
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
    var selectedDay by rememberSaveable(trip.id, navigationRequestId) { mutableStateOf(initialDayIndex ?: 0) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TripActivityItem?>(null) }
    val dayListState = rememberLazyListState()
    val headerImage = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    LaunchedEffect(trip.id, startDay, endDay, navigationRequestId, dayCount) {
        selectedDay = if (dayCount > 0) selectedDay.coerceIn(0, dayCount - 1) else 0
    }
    val safeSelectedDay = selectedDay.coerceIn(0, (dayCount - 1).coerceAtLeast(0))
    val selectedDate = if (dayCount > 0 && startDay != null) startDay + safeSelectedDay else null
    LaunchedEffect(safeSelectedDay, navigationRequestId, dayCount) {
        if (dayCount > 0) dayListState.animateScrollToItem(safeSelectedDay.coerceAtMost(dayCount - 1))
    }
    fun activityDate(activity: TripActivityItem): Long? = activity.dateEpochDay ?: startDay?.plus(activity.dayIndex)
    val visible = activities.orEmpty()
        .filter { if (dayCount == 0) true else activityDate(it) == selectedDate }
        .sortedWith(compareBy<TripActivityItem> { it.startMinutes ?: Int.MAX_VALUE }.thenBy { it.id })
    val outside = if (startDay != null && endDay != null && endDay >= startDay) activities.orEmpty().filter { activityDate(it)?.let { date -> date !in startDay..endDay } == true } else emptyList()
    val daysWithActivities = activities.orEmpty().mapNotNull(::activityDate).toSet()
    val savingActivity by viewModel.savingActivity.collectAsStateWithLifecycle()
    val editorItem = editing
    if (adding || editorItem != null) {
        ActivityEditorScreen(
            trip = trip,
            theme = theme,
            existing = editorItem,
            initialDate = editorItem?.let(::activityDate) ?: selectedDate,
            modifier = modifier,
            saving = savingActivity,
            onBack = { adding = false; editing = null },
            onDelete = editorItem?.let { item -> { viewModel.deleteActivity(item); editing = null } },
            onSave = { title, time, endTime, type, location, notes, date, duration ->
                val resolvedDate = date ?: return@ActivityEditorScreen
                val dayIndex = ((resolvedDate - (startDay ?: resolvedDate)).toInt()).coerceAtLeast(0)
                viewModel.saveActivity(
                    existing = editorItem,
                    tripId = trip.id,
                    dayIndex = dayIndex,
                    dateEpochDay = resolvedDate,
                    time = time,
                    endTime = endTime,
                    title = title,
                    type = type,
                    location = location,
                    notes = notes,
                    durationMinutes = duration,
                    onSaved = { selectedDay = dayIndex; adding = false; editing = null },
                    onStale = {},
                )
            },
        )
        return
    }
    val context = LocalContext.current
    fun openTripLocation(location: String) {
        if (location.isBlank()) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(location)}")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación que pueda abrir esta ubicación.", Toast.LENGTH_SHORT).show()
        }
    }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "itinerary-header") {
            Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(22.dp))) {
                Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .86f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                    Column(Modifier.weight(1f)) {
                        Text("Itinerario", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(trip.destination.ifBlank { trip.name }, style = MaterialTheme.typography.bodyMedium)
                        Text(trip.dateLabel(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (intervalTooLarge) item { Text("El intervalo del viaje es demasiado grande para mostrarlo por días.") }
        else if (dayCount == 0) item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Este viaje no tiene un intervalo de fechas válido. Las actividades existentes se conservan y se muestran abajo.")
                    Button(onClick = onEditDates) { Text("Editar fechas del viaje") }
                }
            }
        } else item {
            LazyRow(state = dayListState, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dayCount) { index ->
                    val date = LocalDate.ofEpochDay(startDay!! + index)
                    val selected = index == safeSelectedDay
                    val locale = Locale("es", "ES")
                    Card(onClick = { selectedDay = index }, modifier = Modifier.width(78.dp).testTag("itinerary-day-$index"), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(date.format(DateTimeFormatter.ofPattern("EEE", locale)).replaceFirstChar { it.titlecase(locale) }, style = MaterialTheme.typography.labelSmall)
                            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(date.format(DateTimeFormatter.ofPattern("MMM", locale)), style = MaterialTheme.typography.labelSmall)
                            if (date.toEpochDay() in daysWithActivities) DomesticIcon(DomesticIcons.Calendar, "Tiene actividades", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            if (date.toEpochDay() == LocalDate.now().toEpochDay()) Text("Hoy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        if (dayCount > 0 && selectedDate != null) item { Text(LocalDate.ofEpochDay(selectedDate).format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "ES"))).replaceFirstChar { it.titlecase(Locale("es", "ES")) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (activities == null) item { ObservationPlaceholder(activityState, "No se pudieron cargar las actividades") }
        else if (visible.isEmpty()) item { Text("No hay actividades para este día.") }
        if (visible.isNotEmpty()) item {
            TripActivityTimeline(visible, null, emptySet(), onActivityClick = { editing = it }, onLocationClick = { activity -> openTripLocation(activity.location) })
        }
        if (outside.isNotEmpty()) {
            item { Text("Actividades fuera de las fechas actuales (${outside.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item { TripActivityTimeline(outside.sortedWith(compareBy<TripActivityItem> { it.startMinutes ?: Int.MAX_VALUE }.thenBy { it.id }), null, emptySet(), onActivityClick = { editing = it }, onLocationClick = { activity -> openTripLocation(activity.location) }) }
        }
        if (dayCount > 0) item {
            Card(onClick = { adding = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    DomesticIcon(DomesticIcons.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Añadir actividad", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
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

@Composable private fun ActivityEditorScreen(
    trip: TripItem,
    theme: ColorTheme,
    existing: TripActivityItem?,
    initialDate: Long?,
    modifier: Modifier = Modifier,
    saving: Boolean,
    onBack: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, String, String, String, String, String, Long?, Int?) -> Unit,
) {
    var title by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var time by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var endTime by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.endMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var durationText by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.durationMinutes?.toString().orEmpty()) }
    var date by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialDate) }
    var typeIndex by rememberSaveable(trip.id, existing?.id) { mutableStateOf(TripActivityTypes.values.indexOf(existing?.type).coerceAtLeast(0)) }
    var typeMenu by remember { mutableStateOf(false) }
    var location by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var notes by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable(trip.id, existing?.id) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().testTag("trip-activity-editor")) {
        val headerImage = when (theme) {
            ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
            ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
            ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
        }
        Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp))) {
            Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column(Modifier.weight(1f)) {
                    Text(if (existing == null) "Nueva actividad" else "Editar actividad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(trip.destination.ifBlank { trip.name }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth().testTag("trip-activity-title"), label = { Text("Nombre *") }, singleLine = true)
            DateChoice("Fecha", date, { date = it }, { date = null }, Modifier.fillMaxWidth())
            OutlinedTextField(time, { time = it }, Modifier.fillMaxWidth(), label = { Text("Hora de inicio (opcional, HH:mm)") }, singleLine = true)
            OutlinedTextField(endTime, { endTime = it }, Modifier.fillMaxWidth(), label = { Text("Hora de finalización (opcional)") }, singleLine = true)
            OutlinedTextField(durationText, { durationText = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text("Duración en minutos (opcional)") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            val startMinutes = time.toValidMinutesOrNull()
            val endMinutes = endTime.toValidMinutesOrNull()
            if (startMinutes != null && endMinutes != null && endMinutes < startMinutes) Text("La actividad termina al día siguiente.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Box {
                TextButton(onClick = { typeMenu = true }) { Text("Tipo: ${activityTypeLabel(TripActivityTypes.values[typeIndex])}"); DomesticIcon(DomesticIcons.Expand, null, Modifier.size(16.dp)) }
                DropdownMenu(typeMenu, { typeMenu = false }) {
                    TripActivityTypes.values.forEachIndexed { index, value -> DropdownMenuItem(text = { Text(activityTypeLabel(value)) }, onClick = { typeIndex = index; typeMenu = false }) }
                }
            }
            OutlinedTextField(location, { location = it }, Modifier.fillMaxWidth(), label = { Text("Ubicación (opcional)") }, singleLine = true)
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Descripción o notas (opcional)") }, minLines = 2)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            onDelete?.let { TextButton(onClick = { confirmDelete = true }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } }
            TextButton(onClick = onBack, modifier = Modifier.weight(1f), enabled = !saving) { Text("Volver") }
            Button(onClick = {
        val start = time.takeIf(String::isNotBlank)?.toValidMinutesOrNull()
        val end = endTime.takeIf { it.isNotBlank() }?.toValidMinutesOrNull()
        val duration = durationText.takeIf(String::isNotBlank)?.toIntOrNull()
        val calculatedDuration = if (start != null && end != null) if (end > start) end - start else 1440 - start + end else null
        error = when {
            title.isBlank() -> "El nombre es obligatorio."
            time.isNotBlank() && start == null -> "Introduce una hora válida en formato HH:mm."
            endTime.isNotBlank() && end == null -> "Introduce una hora de finalización válida."
            end != null && start == null -> "La hora de finalización requiere una hora de inicio."
            durationText.isNotBlank() && (duration == null || duration <= 0) -> "La duración debe ser un entero positivo."
            duration != null && calculatedDuration != null && duration != calculatedDuration -> "La duración no coincide con las horas indicadas."
            date == null -> "Selecciona una fecha dentro del viaje."
            else -> null
        }
        if (error == null && (trip.startDate == null || trip.endDate == null || date !in trip.startDate..trip.endDate)) error = "La fecha debe estar dentro de las fechas del viaje."
                if (error == null) onSave(title.trim(), time, endTime, TripActivityTypes.values[typeIndex], location.trim(), notes.trim(), date, duration)
            }, modifier = Modifier.testTag("trip-activity-save"), enabled = !saving) { Text(if (saving) "Guardando…" else if (existing == null) "Crear actividad" else "Guardar cambios") }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Eliminar actividad") },
        text = { Text("¿Quieres eliminar ${existing?.title.orEmpty()} del itinerario?") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete?.invoke() }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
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
    formRevision: Int,
    restoredDraft: TripEditorDraftSnapshot?,
    people: List<com.majyd.casa.data.model.Person>,
    preferences: AppPreferences,
    viewModel: TripsViewModel,
    saving: Boolean,
    onBack: () -> Unit,
    onDraftsChanged: (Set<String>) -> Unit,
    onConflictDraftApplied: () -> Unit,
    onSave: (TripEditorDraftSnapshot) -> Unit,
) {
    val initialBaseline = restoredDraft?.baseTrip ?: trip
    val baselineDestination by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.destination.ifBlank { initialBaseline.name }) }
    val baselineStart by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.startDate) }
    val baselineEnd by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.endDate) }
    val baselineParticipants by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.participantIds.toList()) }
    val baselineCoverId by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.coverAttachmentId) }
    val baselineCropScale by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.coverCropScale) }
    val baselineCropX by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.coverCropOffsetX) }
    val baselineCropY by rememberSaveable(trip.id, formRevision) { mutableStateOf(initialBaseline.coverCropOffsetY) }
    val baselineTrip = trip.copy(
        destination = baselineDestination,
        startDate = baselineStart,
        endDate = baselineEnd,
        participantIds = baselineParticipants.toSet(),
        coverAttachmentId = baselineCoverId,
        coverCropScale = baselineCropScale,
        coverCropOffsetX = baselineCropX,
        coverCropOffsetY = baselineCropY,
    )
    var destination by rememberSaveable(trip.id, formRevision) { mutableStateOf(restoredDraft?.destination ?: trip.destination.ifBlank { trip.name }) }
    var start by rememberSaveable(trip.id, formRevision) { mutableStateOf(if (restoredDraft != null) restoredDraft.startDate else trip.startDate) }
    var end by rememberSaveable(trip.id, formRevision) { mutableStateOf(if (restoredDraft != null) restoredDraft.endDate else trip.endDate) }
    var selectedIds by rememberSaveable(trip.id, formRevision) { mutableStateOf((restoredDraft?.participantIds ?: trip.participantIds).toList()) }
    var coverId by rememberSaveable(trip.id, formRevision) { mutableStateOf(if (restoredDraft != null) restoredDraft.coverAttachmentId else trip.coverAttachmentId) }
    var pendingCoverDraftId by rememberSaveable(trip.id, formRevision) { mutableStateOf(restoredDraft?.pendingCoverDraftId) }
    var cropSourceId by rememberSaveable(trip.id, formRevision) { mutableStateOf<String?>(null) }
    var cropSourceIsDraft by rememberSaveable(trip.id, formRevision) { mutableStateOf(false) }
    var cropDialogOpen by rememberSaveable(trip.id, formRevision) { mutableStateOf(false) }
    var cropScale by rememberSaveable(trip.id, formRevision) { mutableStateOf(restoredDraft?.cropScale ?: trip.coverCropScale) }
    var cropOffsetX by rememberSaveable(trip.id, formRevision) { mutableStateOf(restoredDraft?.cropOffsetX ?: trip.coverCropOffsetX) }
    var cropOffsetY by rememberSaveable(trip.id, formRevision) { mutableStateOf(restoredDraft?.cropOffsetY ?: trip.coverCropOffsetY) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var cropSourceUsesCurrentTransform by rememberSaveable(trip.id) { mutableStateOf(false) }
    var coverProcessing by remember { mutableStateOf(false) }
    var coverError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(formRevision) {
        if (restoredDraft != null) onConflictDraftApplied()
    }

    LaunchedEffect(pendingCoverDraftId, cropSourceId, cropSourceIsDraft) {
        val ownedDraftIds = buildSet {
            pendingCoverDraftId?.let(::add)
            if (cropSourceIsDraft) cropSourceId?.let(::add)
        }
        if (ownedDraftIds.isNotEmpty()) {
            val renewalPeriod = TripAttachmentStore.STALE_FILE_AGE_MS / 3
            while (true) {
                ownedDraftIds.forEach { id -> runCatching { viewModel.retainTripCoverDraft(id) } }
                delay(renewalPeriod)
            }
        }
    }

    fun processSelectedPhoto(uri: Uri?) {
        if (uri != null && !coverProcessing && !saving) scope.launch {
            coverProcessing = true
            coverError = null
            var decoded: Bitmap? = null
            var importedId: String? = null
            try {
                val selectedBitmap = decodeTripCover(context, uri)
                decoded = selectedBitmap
                val sourceId = viewModel.persistTripCoverDraft(encodeTripCoverSource(selectedBitmap))
                importedId = sourceId
                cropSourceId = sourceId
                cropSourceIsDraft = true
                cropSource = selectedBitmap
                cropSourceUsesCurrentTransform = false
                cropDialogOpen = true
                onDraftsChanged(listOfNotNull(pendingCoverDraftId, sourceId).toSet())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                importedId?.let { withContext(kotlinx.coroutines.NonCancellable) { viewModel.discardTripCoverDraftNow(it) } }
                onDraftsChanged(listOfNotNull(pendingCoverDraftId).toSet())
                decoded?.recycle()
                throw cancelled
            } catch (failure: Exception) {
                importedId?.let { runCatching { viewModel.discardTripCoverDraftNow(it) } }
                onDraftsChanged(listOfNotNull(pendingCoverDraftId).toSet())
                decoded?.recycle()
                coverError = failure.message ?: "No se pudo procesar la fotografía."
            } finally {
                coverProcessing = false
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), onResult = ::processSelectedPhoto)
    LaunchedEffect(cropDialogOpen, cropSourceId) {
        val sourceId = cropSourceId
        if (cropDialogOpen && sourceId != null && cropSource == null) {
            coverProcessing = true
            try {
                if (cropSourceIsDraft) viewModel.retainTripCoverDraft(sourceId)
                val uri = (if (cropSourceIsDraft) viewModel.localTripCoverDraftUri(sourceId) else viewModel.localAttachmentUri(sourceId))
                    ?: error("La fotografía guardada no está disponible.")
                cropSource = decodeTripCover(context, uri)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                coverError = failure.message ?: "No se pudo recuperar el borrador de fotografía."
                if (cropSourceIsDraft && sourceId != pendingCoverDraftId) viewModel.discardTripCoverDraft(sourceId)
                cropDialogOpen = false
                cropSourceId = null
                cropSourceIsDraft = false
            } finally { coverProcessing = false }
        }
    }
    val title = if (trip.id.isBlank()) "Nuevo viaje" else "Editar viaje"
    fun cancelCrop() {
        val candidateId = cropSourceId
        cropDialogOpen = false
        cropSourceId = null
        cropSource = null
        val wasDraft = cropSourceIsDraft
        cropSourceIsDraft = false
        cropSourceUsesCurrentTransform = false
        if (wasDraft && candidateId != null && candidateId != pendingCoverDraftId) viewModel.discardTripCoverDraft(candidateId)
        onDraftsChanged(listOfNotNull(pendingCoverDraftId).toSet())
    }
    fun requestBack() {
        if (saving) return
        if (cropDialogOpen) { cancelCrop(); return }
        pendingCoverDraftId?.let(viewModel::discardTripCoverDraft)
        onDraftsChanged(emptySet())
        onBack()
    }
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
                                onSave(TripEditorDraftSnapshot(
                                    baseTrip = baselineTrip,
                                    destination = destination,
                                    startDate = start,
                                    endDate = end,
                                    participantIds = selectedIds.toSet(),
                                    coverAttachmentId = coverId,
                                    pendingCoverDraftId = pendingCoverDraftId,
                                    cropScale = cropScale,
                                    cropOffsetX = cropOffsetX,
                                    cropOffsetY = cropOffsetY,
                                ))
                            }
                        },
                        enabled = destination.isNotBlank() && !saving && !coverProcessing,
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
                    OutlinedTextField(destination, { destination = it; error = null }, Modifier.fillMaxWidth(), placeholder = { Text("Ciudad o país") }, singleLine = true, isError = error?.contains("destino", true) == true, shape = RoundedCornerShape(14.dp))
                }
            }
            item {
                EditorCard(DomesticIcons.AttachImage, "Carátula del viaje", "Opcional") {
                    when {
                        pendingCoverDraftId != null || coverId != null -> LocalTripCoverImage(
                            requireNotNull(pendingCoverDraftId ?: coverId), viewModel, cropScale, cropOffsetX, cropOffsetY,
                            Modifier.fillMaxWidth().height(116.dp), isDraft = pendingCoverDraftId != null,
                        )
                        else -> Surface(
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !coverProcessing && !saving,
                            modifier = Modifier.fillMaxWidth().height(76.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = .08f),
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DomesticIcon(DomesticIcons.AttachImage, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Añadir fotografía", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                if (coverProcessing) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    if (coverId != null || pendingCoverDraftId != null) {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(onClick = {
                                cropSourceId = pendingCoverDraftId ?: coverId
                                cropSourceIsDraft = pendingCoverDraftId != null
                                cropSourceUsesCurrentTransform = true
                                cropSource = null
                                cropDialogOpen = true
                            }, enabled = !coverProcessing && !saving) { DomesticIcon(DomesticIcons.Edit, "Ajustar encuadre"); Text("Ajustar", Modifier.padding(start = 4.dp)) }
                            TextButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !coverProcessing && !saving) { DomesticIcon(DomesticIcons.AttachImage, "Cambiar fotografía"); Text("Cambiar", Modifier.padding(start = 4.dp)) }
                            TextButton(onClick = {
                                pendingCoverDraftId?.let(viewModel::discardTripCoverDraft)
                                coverId = null
                                pendingCoverDraftId = null
                                onDraftsChanged(emptySet())
                                cropScale = 1f
                                cropOffsetX = 0f
                                cropOffsetY = 0f
                                coverError = null
                            }, enabled = !coverProcessing && !saving) { DomesticIcon(DomesticIcons.Delete, "Quitar fotografía", tint = MaterialTheme.colorScheme.error); Text("Quitar", Modifier.padding(start = 4.dp)) }
                        }
                    }
                    Text("La carátula se guarda solo en este dispositivo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    coverError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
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
    cropSource?.let { source ->
        if (cropDialogOpen) TripCoverCropDialog(
            sessionKey = cropSourceId.orEmpty(),
            bitmap = source,
            initialScale = if (cropSourceUsesCurrentTransform) cropScale else 1f,
            initialOffsetX = if (cropSourceUsesCurrentTransform) cropOffsetX else 0f,
            initialOffsetY = if (cropSourceUsesCurrentTransform) cropOffsetY else 0f,
            onAccept = { draft ->
                val acceptedId = requireNotNull(cropSourceId)
                val previousPendingId = pendingCoverDraftId
                if (cropSourceIsDraft) pendingCoverDraftId = acceptedId
                cropScale = draft.scale
                cropOffsetX = draft.offsetX
                cropOffsetY = draft.offsetY
                coverError = null
                cropSource = null
                cropSourceId = null
                cropSourceIsDraft = false
                cropDialogOpen = false
                cropSourceUsesCurrentTransform = false
                onDraftsChanged(listOfNotNull(pendingCoverDraftId).toSet())
                if (previousPendingId != null && previousPendingId != acceptedId) viewModel.discardTripCoverDraft(previousPendingId)
            },
            onDismiss = ::cancelCrop,
        )
    }
}

@Composable
internal fun LocalTripCoverImage(
    id: String,
    viewModel: TripsViewModel,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    modifier: Modifier,
    fallbackRes: Int? = null,
    isDraft: Boolean = false,
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier) {
        val targetWidth = maxOf(
            if (constraints.hasBoundedWidth) constraints.maxWidth else 0,
            if (constraints.hasBoundedHeight) (constraints.maxHeight.toLong() * 3L).coerceAtMost(TripCoverBitmapCache.MAX_RENDER_SIDE.toLong()).toInt() else 0,
        ).coerceIn(1, TripCoverBitmapCache.MAX_RENDER_SIDE)
        val state by produceState<CoverRenderState>(CoverRenderState.Loading, id, scale, offsetX, offsetY, targetWidth) {
            value = withContext(Dispatchers.IO) {
                try {
                    val uri = (if (isDraft) viewModel.localTripCoverDraftUri(id) else viewModel.localAttachmentUri(id)) ?: return@withContext CoverRenderState.Missing
                    if (isDraft) viewModel.retainTripCoverDraft(id)
                    if (!isDraft && !viewModel.verifyLocalAttachment(id)) {
                        val fileExists = runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)
                        return@withContext if (fileExists) CoverRenderState.Damaged else CoverRenderState.Missing
                    }
                    CoverRenderState.Ready(TripCoverBitmapCache.load(context, uri, id, scale, offsetX, offsetY, targetWidth))
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: SecurityException) {
                    CoverRenderState.Failed
                } catch (_: Exception) {
                    CoverRenderState.Failed
                }
            }
        }
        when (val imageState = state) {
            is CoverRenderState.Ready -> TripCoverPanorama(imageState.bitmap, Modifier.fillMaxSize())
            CoverRenderState.Loading -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
            CoverRenderState.Missing -> CoverUnavailable("Carátula no disponible", fallbackRes)
            CoverRenderState.Damaged -> CoverUnavailable("Carátula dañada", fallbackRes)
            CoverRenderState.Failed -> CoverUnavailable("No se pudo cargar la carátula", fallbackRes)
        }
    }
}

@Composable
private fun CoverUnavailable(message: String, fallbackRes: Int?) {
    if (fallbackRes != null) Image(painterResource(fallbackRes), message, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

private sealed interface CoverRenderState {
    data object Loading : CoverRenderState
    data class Ready(val bitmap: Bitmap) : CoverRenderState
    data object Missing : CoverRenderState
    data object Damaged : CoverRenderState
    data object Failed : CoverRenderState
}

@Composable
private fun TripCoverPanorama(bitmap: Bitmap, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(14.dp))) {
        val base = maxOf(size.width / bitmap.width, size.height / bitmap.height)
        val drawWidth = bitmap.width * base
        val drawHeight = bitmap.height * base
        val left = (size.width - drawWidth) / 2f
        val top = (size.height - drawHeight) / 2f
        drawContext.canvas.nativeCanvas.drawBitmap(bitmap, null, RectF(left, top, left + drawWidth, top + drawHeight), Paint(Paint.FILTER_BITMAP_FLAG))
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

internal fun TripItem.displayName(): String = destination.trim().ifBlank { name.trim().ifBlank { "Viaje sin destino" } }

private fun TripItem.dateLabel(): String {
    return TripDashboardRules.dateLabel(this)
}
private fun String.toValidMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { parts ->
    val hour = parts[0].toIntOrNull() ?: return@let null
    val minute = parts[1].toIntOrNull() ?: return@let null
    if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
}
private fun String.toLocalDateOrNull(): LocalDate? = if (isBlank()) null else runCatching { LocalDate.parse(this) }.getOrNull()
