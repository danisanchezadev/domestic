package com.majyd.casa.ui.trips

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.Person
import com.majyd.casa.data.model.TripActivityDashboardRules
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripActivityPhase
import com.majyd.casa.data.model.TripActivityTypes
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationRules
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripCostCalculations
import com.majyd.casa.data.model.TripServiceType
import com.majyd.casa.data.model.TripInProgressPresentationSettings
import com.majyd.casa.data.model.TripServiceDocumentItem
import java.math.BigDecimal
import java.math.RoundingMode
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.UUID
import java.util.Locale

@Composable
internal fun TripDetailScreen(
    trip: TripItem,
    colorTheme: ColorTheme,
    now: ZonedDateTime,
    viewModel: TripsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit = onPreparation,
    onPreparationItem: (TripPreparationItem) -> Unit,
    onItinerary: (Int?) -> Unit,
    onInformation: () -> Unit,
    onCosts: () -> Unit = {},
    presentation: TripInProgressPresentationSettings = TripInProgressPresentationSettings(),
    onPresentationSettings: () -> Unit = {},
    onOpenActivity: (TripActivityItem) -> Unit = {},
    onInformationService: (String) -> Unit = {},
) {
    val household by viewModel.household.collectAsStateWithLifecycle()
    val participantNames = remember(household.people) { household.people.associate { it.id to it.name } }
    val today = now.toLocalDate().toEpochDay()
    val status = TripDashboardRules.status(trip, today)
    val preparationFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val decisionsFlow = remember(trip.id) { viewModel.catalogDecisions(trip.id) }
    val activitiesFlow = remember(trip.id) { viewModel.activities(trip.id) }
    val servicesFlow = remember(trip.id) { viewModel.services(trip.id) }
    val preparationObservation = remember(preparationFlow) { preparationFlow.observeWithLoading() }
    val decisionsObservation = remember(decisionsFlow) { decisionsFlow.observeWithLoading() }
    val activitiesObservation = remember(activitiesFlow) { activitiesFlow.observeWithLoading() }
    val servicesObservation = remember(servicesFlow) { servicesFlow.observeWithLoading() }
    val preparationState by preparationObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val decisionsState by decisionsObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val activitiesState by activitiesObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val servicesState by servicesObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val preparation = (preparationState as? TripsObservation.Loaded)?.value
    val decisions = (decisionsState as? TripsObservation.Loaded)?.value
    val activities = (activitiesState as? TripsObservation.Loaded)?.value
    val services = (servicesState as? TripsObservation.Loaded)?.value
    val validCatalogIds = remember { TripCatalog.entries.mapTo(mutableSetOf()) { it.id } }
    val progress = if (preparation != null && decisions != null) {
        TripDashboardRules.preparationProgress(preparation, decisions, validCatalogIds)
    } else null
    val duration = TripDashboardRules.inclusiveDuration(trip.startDate, trip.endDate)
    val currentDay = TripDashboardRules.currentDay(trip.startDate, today)
    val activitiesByDate = remember(activities, trip.startDate) {
        activities.orEmpty().groupBy { activity -> activity.dateEpochDay ?: trip.startDate?.plus(activity.dayIndex) }
    }
    val tripDays = duration?.takeIf { it <= Int.MAX_VALUE.toLong() }?.toInt() ?: 0
    val daysWithActivities = remember(activities, trip.startDate, trip.endDate) {
        activities.orEmpty().mapNotNull { it.dateEpochDay ?: trip.startDate?.plus(it.dayIndex) }
            .filter { date -> trip.startDate == null || trip.endDate == null || date in trip.startDate..trip.endDate }
            .toSet()
    }
    val activitySelection = remember(trip, activities, today, now.hour, now.minute, status) {
        if (status == TripStatus.IN_PROGRESS && activities != null) {
            TripActivityDashboardRules.select(trip, activities, today, now.hour * 60 + now.minute)
        } else null
    }
    val currentActivity = activitySelection?.current
    val nextActivity = activitySelection?.next
    val todayActivities = activitiesByDate[today].orEmpty().sortedWith(
        compareBy<TripActivityItem> { it.startMinutes ?: Int.MAX_VALUE }.thenBy { it.id },
    )
    var highlightedToday: String? = null
    var highlightedLabel: String? = null
    if (presentation.highlightCurrentOrNext) {
        val current = currentActivity
        val next = nextActivity
        if (current != null && current.dateEpochDay == today) {
            highlightedToday = current.activity.id
            highlightedLabel = "Actividad actual"
        } else if (next != null && next.dateEpochDay == today) {
            highlightedToday = next.activity.id
            highlightedLabel = "Próxima actividad"
        }
    }
    val pastTodayIds = remember(todayActivities, trip.startDate, now) {
        todayActivities.filter { activity -> isActivityElapsed(activity, trip.startDate, now) }.mapTo(mutableSetOf()) { it.id }
    }

    LazyColumn(
        modifier = modifier.testTag("trip-detail-screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "trip-detail-header") {
            TripDetailHeader(
                trip = trip,
                viewModel = viewModel,
                colorTheme = colorTheme,
                status = status,
                duration = duration,
                currentDay = currentDay,
                now = now,
                onBack = onBack,
                onEdit = onEdit,
                onDelete = onDelete,
                onPresentationSettings = onPresentationSettings.takeIf { status == TripStatus.IN_PROGRESS },
                onPreparation = onPreparation,
                onLuggage = onLuggage,
                onItinerary = { onItinerary(null) },
                onInformation = onInformation,
                onCosts = onCosts,
            )
        }
        item(key = "trip-costs-summary") {
            SummaryCard(
                DomesticIcons.Economy,
                "Gastos del viaje",
                onCosts,
                Modifier.testTag("trip-costs-summary"),
            ) {
                Text("Pagos, devoluciones y servicios contratados", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) {
            TripDashboardRules.countdown(trip.startDate, today)?.let { days ->
                item(key = "trip-countdown") { CountdownCard(days) }
            }
            item(key = "trip-preparation-summary") {
                PreparationSummaryCard(progress, preparationState, decisionsState, preparation.orEmpty().let { if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) TripPreparationRules.nextDue(it, today) else null }, today, participantNames, onPreparation, onPreparationItem)
            }
            item(key = "trip-itinerary-summary") {
                ItinerarySummaryCard(trip, activities, activitiesState, tripDays, daysWithActivities, onItinerary)
            }
            item(key = "trip-information-summary") { InformationSummaryCard(trip, services, servicesState, onInformation) }
        } else if (status == TripStatus.IN_PROGRESS) {
            item(key = "trip-active-content") {
                InProgressTripContent(
                    trip = trip,
                    now = now,
                    currentDay = currentDay,
                    duration = duration,
                    currentActivity = currentActivity,
                    nextActivity = nextActivity,
                    activities = activities,
                    activitiesObservation = activitiesState,
                    today = today,
                    highlightedId = highlightedToday,
                    highlightedLabel = highlightedLabel,
                    pastActivityIds = pastTodayIds,
                    services = services,
                    settings = presentation,
                    onOpenItinerary = { onItinerary(null) },
                    onOpenActivity = onOpenActivity,
                    onCompletedChange = viewModel::setActivityCompleted,
                    onPreparation = onPreparation,
                    onLuggage = onLuggage,
                    onInformation = onInformation,
                    onCosts = onCosts,
                    onInformationService = onInformationService,
                )
            }
        } else {
            item(key = "trip-itinerary-summary") {
                ItinerarySummaryCard(trip, activities, activitiesState, tripDays, daysWithActivities, onItinerary)
            }
            item(key = "trip-information-summary") { InformationSummaryCard(trip, services, servicesState, onInformation) }
            item(key = "trip-preparation-summary") {
                PreparationSummaryCard(progress, preparationState, decisionsState, preparation.orEmpty().let { if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) TripPreparationRules.nextDue(it, today) else null }, today, participantNames, onPreparation, onPreparationItem)
            }
        }
        item(key = "trip-detail-bottom-space") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun TripDetailHeader(
    trip: TripItem,
    viewModel: TripsViewModel,
    colorTheme: ColorTheme,
    status: TripStatus,
    duration: Long?,
    currentDay: Long?,
    now: ZonedDateTime,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPresentationSettings: (() -> Unit)?,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit,
    onItinerary: () -> Unit,
    onInformation: () -> Unit,
    onCosts: () -> Unit,
) {
    val image = when (colorTheme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    var menuOpen by remember(trip.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(188.dp).clip(RoundedCornerShape(24.dp))) {
            if (trip.coverAttachmentId != null) {
                LocalTripCoverImage(trip.coverAttachmentId, viewModel, trip.coverCropScale, trip.coverCropOffsetX, trip.coverCropOffsetY, Modifier.fillMaxSize(), image)
            } else {
                Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a viajes") }
                }
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (onPresentationSettings != null) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                        IconButton(onClick = onPresentationSettings) { DomesticIcon(DomesticIcons.Settings, "Configuración de viajes en curso") }
                    }
                  }
                  Box {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                        IconButton(onClick = { menuOpen = true }) { DomesticIcon(DomesticIcons.More, "Opciones del viaje") }
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar viaje") },
                            onClick = { menuOpen = false; onEdit() },
                            leadingIcon = { DomesticIcon(DomesticIcons.Edit, null) },
                            colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface),
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar viaje") },
                            onClick = { menuOpen = false; onDelete() },
                            leadingIcon = { DomesticIcon(DomesticIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface),
                        )
                        DropdownMenuItem(text = { Text("Preparación") }, onClick = { menuOpen = false; onPreparation() }, leadingIcon = { DomesticIcon(DomesticIcons.Tasks, null) })
                        DropdownMenuItem(text = { Text("Equipaje") }, onClick = { menuOpen = false; onLuggage() }, leadingIcon = { DomesticIcon(DomesticIcons.Trips, null) })
                        DropdownMenuItem(text = { Text("Itinerario") }, onClick = { menuOpen = false; onItinerary() }, leadingIcon = { DomesticIcon(DomesticIcons.Calendar, null) })
                        DropdownMenuItem(text = { Text("Información") }, onClick = { menuOpen = false; onInformation() }, leadingIcon = { DomesticIcon(DomesticIcons.Information, null) })
                    }
                  }
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        trip.displayName(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (status == TripStatus.COMPLETED) {
                        Text("Viaje realizado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (trip.startDate != null || trip.endDate != null) {
                Text(TripDashboardRules.dateLabel(trip), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (trip.participantIds.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DomesticIcon(DomesticIcons.People, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("${trip.participantIds.size} ${if (trip.participantIds.size == 1) "participante" else "participantes"}")
                    }
                }
                if (duration != null) {
                    Text("$duration ${if (duration == 1L) "día" else "días"}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CountdownCard(days: Long) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("trip-countdown-card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            DomesticIcon(DomesticIcons.Timer, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Comienza tu viaje en", style = MaterialTheme.typography.titleSmall)
                Text("$days ${if (days == 1L) "día" else "días"}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PreparationSummaryCard(
    progress: com.majyd.casa.data.model.TripPreparationProgress?,
    preparationState: TripsObservation<List<TripPreparationItem>>,
    decisionsState: TripsObservation<List<TripCatalogDecisionItem>>,
    nextPreparation: TripPreparationItem?,
    todayEpochDay: Long,
    personNames: Map<String, String>,
    onClick: () -> Unit,
    onPreparationItem: (TripPreparationItem) -> Unit,
) {
    SummaryCard(DomesticIcons.Tasks, "Preparación", onClick, Modifier.testTag("trip-preparation-summary")) {
        if (progress == null) {
            ObservationPlaceholder(
                if (preparationState == TripsObservation.Failed || decisionsState == TripsObservation.Failed) TripsObservation.Failed else TripsObservation.Loading,
                "No se pudo cargar el progreso de preparación",
            )
        } else {
            if (progress.totalTasks == 0) {
                Text("Sin preparativos seleccionados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Preparativos completados: ${progress.completedTasks}/${progress.totalTasks}", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { (progress.completedTasks.toFloat() / progress.totalTasks).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                )
            }
            if (nextPreparation != null) {
                val due = nextPreparation.dueDate?.let { runCatching { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale("es", "ES"))) }.getOrNull() }
                val overdue = nextPreparation.dueDate?.let { it < todayEpochDay } == true
                Card(onClick = { onPreparationItem(nextPreparation) }, modifier = Modifier.fillMaxWidth().testTag("trip-next-preparation"), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = if (overdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = .62f))) {
                    Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                        DomesticIcon(TripCategoryIconMapping.forCategory(nextPreparation.category), null, Modifier.size(24.dp), tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (overdue) "Preparativo vencido" else "Próximo preparativo", style = MaterialTheme.typography.labelLarge, color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(nextPreparation.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            if (due != null) Text("Fecha límite: $due", style = MaterialTheme.typography.bodySmall)
                            nextPreparation.assignedPersonId?.let { id -> Text(personNames[id] ?: "Responsable anterior", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        DomesticIcon(DomesticIcons.ChevronRight, null, tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ItinerarySummaryCard(
    trip: TripItem,
    activities: List<TripActivityItem>?,
    observation: TripsObservation<List<TripActivityItem>>,
    dayCount: Int,
    daysWithActivities: Set<Long>,
    onOpen: (Int?) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("trip-itinerary-summary"),
        onClick = { onOpen(null) },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryHeading(DomesticIcons.Map, "Itinerario")
            if (activities == null) {
                ObservationPlaceholder(observation, "No se pudo cargar el itinerario")
            } else {
                val activityDates = activities.mapNotNull { it.dateEpochDay ?: trip.startDate?.plus(it.dayIndex) }
                    .filter { date -> trip.startDate == null || trip.endDate == null || date in trip.startDate..trip.endDate }
                    .toSet()
                val activeDayCount = activityDates.size
                val activityCount = if (trip.startDate != null && trip.endDate != null && dayCount > 0) {
                    activities.count { (it.dateEpochDay ?: trip.startDate + it.dayIndex) in trip.startDate..trip.endDate }
                } else activities.size
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("$activityCount ${if (activityCount == 1) "actividad" else "actividades"}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (dayCount > 0) Text("$dayCount días · $activeDayCount con actividades", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (dayCount > 0 && trip.startDate != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                        items(dayCount, key = { index -> trip.startDate + index }) { index ->
                            val epochDay = trip.startDate + index
                            val day = LocalDate.ofEpochDay(epochDay)
                            val hasActivities = epochDay in daysWithActivities
                            Surface(
                                onClick = { onOpen((epochDay - (trip.startDate ?: epochDay)).toInt()) },
                                modifier = Modifier
                                    .testTag("trip-day-$epochDay")
                                    .semantics { contentDescription = "${day.format(DateTimeFormatter.ofPattern("EEEE", Locale("es", "ES")))} ${day.dayOfMonth}, ${if (hasActivities) "con actividades" else "sin actividades"}" },
                                shape = RoundedCornerShape(13.dp),
                                color = if (hasActivities) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            ) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(day.format(DateTimeFormatter.ofPattern("EEE", Locale("es", "ES"))).replaceFirstChar { it.titlecase(Locale("es", "ES")) }, style = MaterialTheme.typography.labelSmall)
                                    Text(day.dayOfMonth.toString(), fontWeight = FontWeight.Bold)
                                    if (hasActivities) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(6.dp)) {}
                                    else Spacer(Modifier.size(6.dp))
                                }
                            }
                        }
                    }
                } else {
                    val dateHint = when {
                        trip.startDate == null && trip.endDate == null -> "El itinerario se puede consultar aunque todavía no haya fechas asignadas."
                        trip.startDate == null || trip.endDate == null -> "Completa las fechas del viaje para ver sus días aquí."
                        trip.endDate < trip.startDate -> "Revisa el intervalo de fechas para mostrar los días del viaje."
                        else -> "El intervalo es demasiado amplio para enumerar los días."
                    }
                    Text(dateHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun InformationSummaryCard(trip: TripItem, services: List<TripServiceItem>?, observation: TripsObservation<List<TripServiceItem>>, onClick: () -> Unit) {
    SummaryCard(DomesticIcons.Information, "Información", onClick, Modifier.testTag("trip-information-summary")) {
        if (services == null) {
            ObservationPlaceholder(observation, "No se pudo cargar la información")
        } else {
            val counts = services.groupingBy { it.type.group }.eachCount().toSortedMap()
            if (counts.isEmpty()) Text(if (trip.notes.isNotBlank()) trip.notes else "Datos del viaje y participantes", maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else counts.forEach { (group, count) -> Text("$count ${if (count == 1) group.lowercase().removeSuffix("s") else group.lowercase()}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
internal fun CurrentActivityCard(
    highlight: com.majyd.casa.data.model.TripActivityHighlight,
    today: Long,
    showLocation: Boolean,
    onActivityClick: (com.majyd.casa.data.model.TripActivityHighlight) -> Unit,
) {
    SummaryCard(
        DomesticIcons.Timer,
        "Actividad actual",
        onClick = { onActivityClick(highlight) },
        modifier = Modifier.testTag("trip-current-activity-card"),
    ) {
        ActivityHighlightContent(highlight, today, showLocation, onClick = { onActivityClick(highlight) })
    }
}

@Composable
internal fun NextActivityCard(
    highlight: com.majyd.casa.data.model.TripActivityHighlight,
    today: Long,
    showLocation: Boolean,
    onActivityClick: (com.majyd.casa.data.model.TripActivityHighlight) -> Unit,
) {
    SummaryCard(DomesticIcons.Calendar, "Próxima actividad", { onActivityClick(highlight) }, Modifier.testTag("trip-next-activity-card")) {
        ActivityHighlightContent(highlight, today, showLocation) { onActivityClick(highlight) }
    }
}

@Composable
private fun ActivityHighlightContent(
    highlight: com.majyd.casa.data.model.TripActivityHighlight,
    today: Long,
    showLocation: Boolean,
    onClick: () -> Unit,
) {
    val activity = highlight.activity
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        DomesticIcon(activityTypeIcon(activity.type), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(activity.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(activityDateTimeLabel(activity, highlight.dateEpochDay, today), style = MaterialTheme.typography.bodySmall)
            val supporting = listOfNotNull(
                activityTypeLabel(activity.type),
                activity.durationMinutes?.takeIf { it > 0 }?.let { "$it min" },
                activity.location.takeIf { showLocation && it.isNotBlank() },
            ).joinToString(" · ")
            if (supporting.isNotBlank()) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
    }
    val context = LocalContext.current
    if (activity.location.isNotBlank()) TextButton(onClick = {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(activity.location)}")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación de mapas instalada", Toast.LENGTH_SHORT).show()
        }
    }) {
        DomesticIcon(DomesticIcons.Location, null, Modifier.size(18.dp))
        Text("Ver ubicación", Modifier.padding(start = 6.dp))
    }
}

@Composable
internal fun InProgressDateBlock(
    now: ZonedDateTime,
    currentDay: Long?,
    duration: Long?,
    settings: TripInProgressPresentationSettings,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(todaySpanish(now), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (settings.showCurrentDay && currentDay != null && duration != null) {
            Text("Día $currentDay de $duration", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        if (settings.showTemporalProgress && currentDay != null && duration != null && duration > 0) {
            val fraction = (currentDay.toFloat() / duration).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = "Progreso temporal del viaje: día $currentDay de $duration"
                },
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            )
        }
        if (settings.showDaysRemaining && currentDay != null && duration != null) {
            val remaining = (duration - currentDay + 1).coerceAtLeast(0)
            if (remaining == 1L) Text("Último día del viaje", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (remaining > 1L) Text("Quedan $remaining días de viaje", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun TodayActivitiesCard(
    tripStart: Long?,
    activities: List<TripActivityItem>?,
    observation: TripsObservation<List<TripActivityItem>>,
    today: Long,
    now: ZonedDateTime,
    highlightedId: String?,
    highlightedLabel: String?,
    pastActivityIds: Set<String>,
    showHighlight: Boolean,
    showCompletionCheckboxes: Boolean,
    showCompletionCount: Boolean,
    showLocations: Boolean,
    onOpenItinerary: () -> Unit,
    onActivityClick: (TripActivityItem) -> Unit,
    onCompletedChange: (TripActivityItem, Boolean) -> Unit,
) {
    val context = LocalContext.current
    Card(
        onClick = onOpenItinerary,
        modifier = Modifier.fillMaxWidth().testTag("trip-today-card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(DomesticIcons.Calendar, null, Modifier.size(25.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Hoy", Modifier.weight(1f).padding(start = 9.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(todaySpanish(now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (activities == null) {
                ObservationPlaceholder(observation, "No se pudo cargar el itinerario de hoy")
            } else {
                val todayItems = activities.filter { activity -> (activity.dateEpochDay ?: tripStart?.plus(activity.dayIndex)) == today }
                    .sortedWith(compareBy<TripActivityItem> { it.startMinutes ?: Int.MAX_VALUE }.thenBy { it.id })
                if (todayItems.isEmpty()) {
                    Text("No hay actividades planificadas para hoy.", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onOpenItinerary) { Text("Abrir itinerario") }
                } else {
                    if (showCompletionCount) {
                        Text(
                            "${todayItems.count { it.completed }} de ${todayItems.size} realizadas",
                            modifier = Modifier.testTag("trip-today-completion-count"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val timed = todayItems.filter { it.startMinutes != null }
                    val untimed = todayItems.filter { it.startMinutes == null }
                    val onOpenActivityLocation: (TripActivityItem) -> Unit = { activity ->
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(activity.location)}")))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No hay una aplicación de mapas instalada", Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (timed.isNotEmpty()) TripActivityTimeline(
                        timed, highlightedId.takeIf { showHighlight }, pastActivityIds, onActivityClick,
                        onLocationClick = onOpenActivityLocation,
                        showCompletionControl = showCompletionCheckboxes,
                        onCompletedChange = onCompletedChange,
                        showLocationInSupportingInfo = showLocations,
                        reserveHighlightSpace = showHighlight,
                        highlightedActivityLabel = highlightedLabel,
                        showCompletionMenuAction = true,
                    )
                    if (untimed.isNotEmpty()) {
                        Text("Sin horario definido", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TripActivityTimeline(
                            untimed, highlightedId.takeIf { showHighlight }, pastActivityIds, onActivityClick,
                            onLocationClick = onOpenActivityLocation,
                            showCompletionControl = showCompletionCheckboxes,
                            onCompletedChange = onCompletedChange,
                            showLocationInSupportingInfo = showLocations,
                            reserveHighlightSpace = showHighlight,
                            highlightedActivityLabel = highlightedLabel,
                            showCompletionMenuAction = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FullItineraryAccess(onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("trip-full-itinerary-access")) {
        DomesticIcon(DomesticIcons.Calendar, null, Modifier.size(19.dp))
        Text("Ver itinerario completo", Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun QuickAccessPanel(actions: List<String>, onAction: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("trip-quick-access-panel"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Accesos rápidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        actions.chunked(2).forEach { rowActions ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowActions.forEach { action ->
                    val (label, icon) = when (action) {
                        "reservations" -> "Reservas" to DomesticIcons.Plans
                        "accommodation" -> "Alojamiento" to DomesticIcons.Home
                        "preparation" -> "Preparación" to DomesticIcons.Tasks
                        else -> "Equipaje" to DomesticIcons.Trips
                    }
                    Card(
                        onClick = { onAction(action) },
                        modifier = Modifier.weight(1f).heightIn(min = 70.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DomesticIcon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(label, Modifier.padding(start = 7.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (rowActions.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun SummaryCard(
    icon: DomesticIcons,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardClickable: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val cardModifier = modifier.fillMaxWidth()
    if (cardClickable) {
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = {
                SummaryHeading(icon, title, showChevron = cardClickable)
                content()
            })
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = {
                SummaryHeading(icon, title, showChevron = cardClickable)
                content()
            })
        }
    }
}

@Composable
private fun SummaryHeading(icon: DomesticIcons, title: String, showChevron: Boolean = true) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DomesticIcon(icon, null, Modifier.size(25.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, Modifier.weight(1f).padding(start = 9.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (showChevron) {
            DomesticIcon(DomesticIcons.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun TripInformationScreen(
    trip: TripItem,
    people: List<Person>,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onAddActivity: (ActivityEditorSeed) -> Unit = {},
    onOpenActivity: (TripActivityItem) -> Unit = {},
    initialServiceId: String? = null,
    onInitialServiceConsumed: () -> Unit = {},
) {
    val servicesFlow = remember(trip.id) { viewModel.services(trip.id) }
    val servicesObservation = remember(servicesFlow) { servicesFlow.observeWithLoading() }
    val servicesState by servicesObservation.collectAsStateWithLifecycle(initialValue = TripsObservation.Loading)
    val services = (servicesState as? TripsObservation.Loaded)?.value.orEmpty()
    val travelMovementFlow = remember(trip.id) { viewModel.travelMovements(trip.id) }
    val travelMovements by travelMovementFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val knownPeople = remember(trip.participantIds, people) { people.filter { it.id in trip.participantIds } }
    var editing by remember { mutableStateOf<TripServiceItem?>(null) }
    var viewing by remember { mutableStateOf<TripServiceItem?>(null) }
    var deleting by remember { mutableStateOf<TripServiceItem?>(null) }
    var paymentService by remember { mutableStateOf<TripServiceItem?>(null) }
    LaunchedEffect(initialServiceId, services) {
        val requestedId = initialServiceId ?: return@LaunchedEffect
        services.firstOrNull { it.id == requestedId }?.let { service ->
            viewing = service
            onInitialServiceConsumed()
        }
    }
    if (editing != null) {
        val persistedService = editing?.takeIf { it.id.isNotBlank() }
        TripServiceEditor(trip, people, theme, persistedService, viewModel, modifier, onBack = { editing = null }, onSaved = { editing = null })
        return
    }
    if (viewing != null) {
        val categoriesFlow = remember { viewModel.economyCategories() }
        val categories by categoriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        TripServiceDetails(
            viewing!!, people, theme, viewModel,
            travelMovements = travelMovements,
            onBack = { viewing = null },
            onEdit = { editing = viewing; viewing = null },
            onDelete = { deleting = viewing; viewing = null },
            onAddActivity = onAddActivity,
            onOpenActivity = onOpenActivity,
            onRegisterPayment = { paymentService = viewing },
        )
        paymentService?.let { service ->
            TravelMovementEditor(
                trip = trip,
                draft = TravelMovementDraft(tripId = trip.id, serviceId = service.id, originalCurrency = service.currencyCode, concept = service.title),
                categories = categories,
                viewModel = viewModel,
                onDismiss = { paymentService = null },
            )
        }
        return
    }
    val headerImage = when (theme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    LazyColumn(
        modifier = modifier.testTag("trip-information-screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "trip-information-header") {
            Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(22.dp))) {
                Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a la ficha del viaje") }
                    Column {
                        Text("Información", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(trip.destination.ifBlank { trip.name })
                        if (trip.startDate != null || trip.endDate != null) Text(TripDashboardRules.dateLabel(trip), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            DetailInfoBlock(DomesticIcons.Location, "Destino") {
                Text(trip.displayName(), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (trip.startDate != null || trip.endDate != null) {
            item {
                DetailInfoBlock(DomesticIcons.Calendar, "Fechas") {
                    Text(TripDashboardRules.dateLabel(trip))
                    TripDashboardRules.inclusiveDuration(trip.startDate, trip.endDate)?.let { days ->
                        Text("$days ${if (days == 1L) "día" else "días"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (trip.participantIds.isNotEmpty()) {
            item {
                DetailInfoBlock(DomesticIcons.People, "Participantes") {
                    if (knownPeople.isEmpty()) Text("${trip.participantIds.size} ${if (trip.participantIds.size == 1) "participante" else "participantes"}")
                    else knownPeople.forEach { Text(it.name) }
                }
            }
        }
        if (trip.notes.isNotBlank()) {
            item {
                DetailInfoBlock(DomesticIcons.Information, "Notas") { Text(trip.notes) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Reservas e información", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = { editing = TripServiceItem("", trip.id, TripServiceType.GENERAL_INFO, "") }) { Text("Añadir información") }
            }
        }
        services.groupBy { it.type.group }.toSortedMap().forEach { (group, grouped) ->
            item(key = "service-group-$group") { Text(group, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(grouped, key = { it.id }) { service ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column {
                        Row(Modifier.fillMaxWidth().clickable { viewing = service }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            DomesticIcon(service.type.informationIcon(), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(service.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(listOf(service.provider, service.startDate?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d MMM", Locale("es", "ES"))) }, service.location).filter { !it.isNullOrBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val hasRoute = service.details["origin"].orEmpty().isNotBlank() && service.details["destination"].orEmpty().isNotBlank()
                                if (hasRoute && (service.startMinutes != null || service.endMinutes != null)) {
                                    Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column { service.startMinutes?.serviceTimeLabel()?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }; Text(service.details["originCode"]?.ifBlank { service.details["origin"].orEmpty() } ?: service.details["origin"].orEmpty(), style = MaterialTheme.typography.bodySmall) }
                                        DomesticIcon(DomesticIcons.Trips, null, tint = MaterialTheme.colorScheme.primary)
                                        Column(horizontalAlignment = Alignment.End) { service.endMinutes?.serviceTimeLabel()?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }; Text(service.details["destinationCode"]?.ifBlank { service.details["destination"].orEmpty() } ?: service.details["destination"].orEmpty(), style = MaterialTheme.typography.bodySmall) }
                                    }
                                } else if (service.startMinutes != null || service.endMinutes != null) Text(listOfNotNull(service.startMinutes?.serviceTimeLabel(), service.endMinutes?.serviceTimeLabel()).joinToString(" – "))
                                service.confirmationCode.takeIf(String::isNotBlank)?.let { Text("Localizador · $it", style = MaterialTheme.typography.bodySmall) }
                                service.totalAmountMinor?.let { Text("${formatMinorUnits(it, service.currencyCode)} ${service.currencyCode}", style = MaterialTheme.typography.bodySmall) }
                                if (service.documentCount > 0) Text("${service.documentCount} ${if (service.documentCount == 1) "documento" else "documentos"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editing = service }) { DomesticIcon(DomesticIcons.Edit, "Editar"); Text("Editar", Modifier.padding(start = 5.dp)) }
                            TextButton(onClick = { deleting = service }) { DomesticIcon(DomesticIcons.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error); Text("Eliminar", Modifier.padding(start = 5.dp), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        if (services.isNotEmpty()) item(key = "trip-service-economy") {
            val totals = services.filter { it.type != TripServiceType.GENERAL_INFO && !it.cancelled && (it.totalAmountMinor != null || it.paidAmountMinor != null) }.groupBy { it.currencyCode }
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Costes registrados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (totals.isEmpty()) Text("Sin importes registrados", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    totals.toSortedMap().forEach { (currency, items) ->
                        val total = items.sumOf { it.totalAmountMinor ?: 0L }
                        val serviceIds = items.map { it.id }.toSet()
                        val paid = travelMovements.filter { it.tripServiceId in serviceIds && (it.tripOriginalCurrencyCode ?: "EUR") == currency }.sumOf { movement ->
                            val amount = movement.tripOriginalAmountMinor ?: 0L
                            if (movement.refundOfMovementId == null) amount else -amount
                        }
                        val pending = (total - paid).coerceAtLeast(0L)
                        val unknownTotals = items.count { it.totalAmountMinor == null }
                        Text("Coste conocido: ${formatMinorUnits(total, currency)} $currency${if (unknownTotals > 0) " (parcial)" else ""}")
                        Text("Pagado efectivamente: ${formatMinorUnits(paid, currency)} $currency · Pendiente: ${formatMinorUnits(pending, currency)} $currency", style = MaterialTheme.typography.bodySmall)
                        if (unknownTotals > 0) Text("Hay servicios con coste desconocido; consulta Gastos del viaje para ver el detalle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        items.groupBy { it.type.group }.toSortedMap().forEach { (category, categoryItems) ->
                            val categoryTotal = categoryItems.sumOf { it.totalAmountMinor ?: 0L }
                            val categoryUnknown = categoryItems.any { it.totalAmountMinor == null }
                            Text("$category: ${formatMinorUnits(categoryTotal, currency)} $currency${if (categoryUnknown) " (parcial)" else ""}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val missing = services.count { it.type != TripServiceType.GENERAL_INFO && it.totalAmountMinor == null }
                    if (missing > 0) Text("$missing ${if (missing == 1) "servicio sin importe" else "servicios sin importe"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        when (servicesState) {
            TripsObservation.Loading -> item { Text("Cargando información del viaje…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            TripsObservation.Failed -> item { Text("No se pudo cargar la información del viaje. Vuelve a intentarlo.", color = MaterialTheme.colorScheme.error) }
            is TripsObservation.Loaded -> if (services.isEmpty()) item { Text("Aún no hay servicios ni información guardados.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (trip.startDate == null && trip.endDate == null && trip.participantIds.isEmpty() && trip.notes.isBlank()) {
            item { Text("No hay más información guardada para este viaje.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    deleting?.let { candidate ->
        val declaredPaid = candidate.paidAmountMinor?.takeIf { it > 0L }
        val message = buildString {
            append("Se eliminará ${candidate.title}. Las actividades y preparativos asociados no se eliminarán.")
            if (declaredPaid != null) {
                append(" El importe pagado declarado (${formatMinorUnits(declaredPaid, candidate.currencyCode)} ${candidate.currencyCode}) dejará de aparecer en los gastos del viaje. Esto no registra una devolución ni crea un movimiento en Economía.")
            }
        }
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Eliminar servicio") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { viewModel.deleteService(candidate.id); deleting = null }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun TripServiceEditor(trip: TripItem, people: List<Person>, theme: ColorTheme, existing: TripServiceItem?, viewModel: TripsViewModel, modifier: Modifier, onBack: () -> Unit, onSaved: () -> Unit) {
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: TripServiceType.GENERAL_INFO) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var provider by remember(existing?.id) { mutableStateOf(existing?.provider.orEmpty()) }
    var code by remember(existing?.id) { mutableStateOf(existing?.confirmationCode.orEmpty()) }
    var location by remember(existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var phone by remember(existing?.id) { mutableStateOf(existing?.contactPhone.orEmpty()) }
    var email by remember(existing?.id) { mutableStateOf(existing?.contactEmail.orEmpty()) }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDate) }
    var endDate by remember(existing?.id) { mutableStateOf(existing?.endDate) }
    var startHour by remember(existing?.id) { mutableStateOf(existing?.startMinutes?.let { (it / 60).toString().padStart(2, '0') }.orEmpty()) }
    var startMinute by remember(existing?.id) { mutableStateOf(existing?.startMinutes?.let { (it % 60).toString().padStart(2, '0') }.orEmpty()) }
    var endHour by remember(existing?.id) { mutableStateOf(existing?.endMinutes?.let { (it / 60).toString().padStart(2, '0') }.orEmpty()) }
    var endMinute by remember(existing?.id) { mutableStateOf(existing?.endMinutes?.let { (it % 60).toString().padStart(2, '0') }.orEmpty()) }
    var total by remember(existing?.id) { mutableStateOf(existing?.totalAmountMinor?.let { formatMinorUnits(it, existing.currencyCode) }.orEmpty()) }
    var correctingLegacyCurrency by remember(existing?.id) { mutableStateOf(false) }
    var cancelled by remember(existing?.id) { mutableStateOf(existing?.cancelled ?: false) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var cancellationInfo by remember(existing?.id) { mutableStateOf(existing?.cancellationInfo.orEmpty()) }
    var paymentDueDate by remember(existing?.id) { mutableStateOf(existing?.paymentDueDate) }
    var participantIds by remember(existing?.id) { mutableStateOf(existing?.participantIds.orEmpty()) }
    var links by remember(existing?.id) { mutableStateOf(existing?.links.orEmpty()) }
    var linkTitle by remember(existing?.id) { mutableStateOf("") }
    var linkUrl by remember(existing?.id) { mutableStateOf("") }
    var editingLinkId by remember(existing?.id) { mutableStateOf<String?>(null) }
    var relatedActivityIds by remember(existing?.id) { mutableStateOf(existing?.relatedActivityIds.orEmpty()) }
    var relatedPreparationIds by remember(existing?.id) { mutableStateOf(existing?.relatedPreparationIds.orEmpty()) }
    var details by remember(existing?.id) { mutableStateOf(existing?.details.orEmpty()) }
    var choosingLocation by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    val activitiesFlow = remember(trip.id) { viewModel.activities(trip.id) }
    val preparationsFlow = remember(trip.id) { viewModel.preparation(trip.id) }
    val activities by activitiesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val preparations by preparationsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    if (choosingLocation) {
        ActivityLocationPickerScreen(
            initialLatitude = details["locationLatitude"]?.toDoubleOrNull(),
            initialLongitude = details["locationLongitude"]?.toDoubleOrNull(),
            initialLabel = location,
            onBack = { choosingLocation = false },
            onConfirm = { place, lat, lon -> location = place; details = details + mapOf("locationLatitude" to lat.toString(), "locationLongitude" to lon.toString()); choosingLocation = false },
        )
        return
    }
    val startMinuteValue = TripTimeRules.toMinutes(startHour, startMinute)
    val endMinuteValue = TripTimeRules.toMinutes(endHour, endMinute)
    val headerImage = when (theme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(135.dp).clip(RoundedCornerShape(20.dp))) {
            Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column {
                    Text(if (existing == null) "Nueva información" else "Editar información", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(trip.destination.ifBlank { trip.name }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        TripServiceTypeSelector(type, onSelected = { type = it })
        ServiceField("Título *", title) { title = it }
        if (type != TripServiceType.GENERAL_INFO) {
            Text("Reserva y proveedor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ServiceField(if (type == TripServiceType.HOTEL || type == TripServiceType.APARTMENT) "Alojamiento" else if (type.group == "Transporte") "Compañía u operador" else "Proveedor", provider) { provider = it }
            ServiceField("Localizador o referencia", code) { code = it }
        }
        if (type != TripServiceType.GENERAL_INFO || location.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ServiceField(if (type in setOf(TripServiceType.HOTEL, TripServiceType.APARTMENT, TripServiceType.OTHER_STAY)) "Dirección del alojamiento" else "Ubicación", location, modifier = Modifier.weight(1f)) { location = it; details = details - "locationLatitude" - "locationLongitude" }
                IconButton(onClick = { choosingLocation = true }) { DomesticIcon(DomesticIcons.Map, "Elegir ubicación en mapa", tint = MaterialTheme.colorScheme.primary) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ServiceField("Ubicación", location, modifier = Modifier.weight(1f)) { location = it; details = details - "locationLatitude" - "locationLongitude" }
                IconButton(onClick = { choosingLocation = true }) { DomesticIcon(DomesticIcons.Map, "Elegir ubicación en mapa", tint = MaterialTheme.colorScheme.primary) }
            }
        }
        serviceSpecificFields(type).takeIf { it.isNotEmpty() }?.let { fields ->
            Text(serviceSpecificHeading(type), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            fields.forEach { field ->
                ServiceField(field.label, details[field.key].orEmpty(), keyboardType = field.keyboardType, singleLine = field.singleLine) {
                    details = if (it.isBlank()) details - field.key else details + (field.key to it)
                }
            }
        }
        if (type != TripServiceType.GENERAL_INFO) {
            Text("Fechas y horarios locales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ServiceDateChoice("Inicio", startDate, { startDate = it }, Modifier.weight(1f))
                ServiceDateChoice("Fin", endDate, { endDate = it }, Modifier.weight(1f))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 500.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TripTimeInput("Hora de inicio", startHour, startMinute, { startHour = it }, { startMinute = it }, Modifier.weight(1f), "service-start", TripTimeRules.validationMessage(startHour, startMinute))
                        TripTimeInput("Hora de finalización", endHour, endMinute, { endHour = it }, { endMinute = it }, Modifier.weight(1f), "service-end", TripTimeRules.validationMessage(endHour, endMinute))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TripTimeInput("Hora de inicio", startHour, startMinute, { startHour = it }, { startMinute = it }, testPrefix = "service-start", errorMessage = TripTimeRules.validationMessage(startHour, startMinute))
                        TripTimeInput("Hora de finalización", endHour, endMinute, { endHour = it }, { endMinute = it }, testPrefix = "service-end", errorMessage = TripTimeRules.validationMessage(endHour, endMinute))
                    }
                }
            }
            if (startDate != null && endDate != null && endDate!! >= startDate!!) {
                val count = if (type in setOf(TripServiceType.HOTEL, TripServiceType.APARTMENT, TripServiceType.OTHER_STAY)) endDate!! - startDate!! else endDate!! - startDate!! + 1
                Text(if (type in setOf(TripServiceType.HOTEL, TripServiceType.APARTMENT, TripServiceType.OTHER_STAY)) "$count ${if (count == 1L) "noche" else "noches"}" else "$count ${if (count == 1L) "día" else "días"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trip.participantIds.isNotEmpty()) {
                Text("Participantes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                people.filter { it.id in trip.participantIds }.forEach { person ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(person.id in participantIds, { checked -> participantIds = if (checked) participantIds + person.id else participantIds - person.id })
                        Text(person.name)
                    }
                }
            }
            Text("Contacto y condiciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ServiceField("Teléfono", phone, keyboardType = KeyboardType.Phone) { phone = it }
            ServiceField("Correo", email) { email = it }
            ServiceField("Cancelación, acceso u otras condiciones", cancellationInfo, singleLine = false) { cancellationInfo = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(cancelled, { cancelled = it })
                Text("Servicio cancelado (conserva los pagos reales)")
            }
            Text("Costes y pagos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (existing != null && existing.currencyCode != "EUR" && !correctingLegacyCurrency) {
                Text("Coste histórico conservado: ${existing.totalAmountMinor?.let { "${formatMinorUnits(it, existing.currencyCode)} ${existing.currencyCode}" } ?: "desconocido"}. No se convertirá automáticamente.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if ((existing.paidAmountMinor ?: 0L) > 0L) {
                    Text("No se puede cambiar este servicio a EUR sin reinterpretar su pago histórico; se conserva sin conversión.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedButton(onClick = { correctingLegacyCurrency = true; total = "" }) { Text("Corregir coste en EUR") }
                }
            } else {
                ServiceField("Coste total (EUR)", total, KeyboardType.Decimal) { total = it }
            }
            if ((existing?.paidAmountMinor ?: 0L) > 0L) {
                Text("Pago histórico declarado: ${formatMinorUnits(existing!!.paidAmountMinor!!, existing.currencyCode)} ${existing.currencyCode}. Los pagos nuevos se registran en Economía.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ServiceDateChoice("Fecha límite de pago", paymentDueDate, { paymentDueDate = it }, Modifier.fillMaxWidth())
        }
        if (type == TripServiceType.GENERAL_INFO) {
            Text("Contactos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ServiceField("Teléfono", phone, keyboardType = KeyboardType.Phone) { phone = it }
            ServiceField("Correo", email) { email = it }
        }
        Text("Enlaces", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        links.forEach { link ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(link.title, fontWeight = FontWeight.SemiBold); Text(link.url, style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = { editingLinkId = link.id; linkTitle = link.title; linkUrl = link.url }) { DomesticIcon(DomesticIcons.Edit, "Editar enlace") }
                TextButton(onClick = { links = links.filterNot { it.id == link.id }; if (editingLinkId == link.id) { editingLinkId = null; linkTitle = ""; linkUrl = "" } }) { DomesticIcon(DomesticIcons.Delete, "Quitar enlace", tint = MaterialTheme.colorScheme.error) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ServiceField("Título del enlace", linkTitle, modifier = Modifier.weight(1f)) { linkTitle = it }
            TextButton(onClick = {
                val normalized = linkUrl.trim()
                if (linkTitle.isNotBlank() && (normalized.startsWith("https://", true) || normalized.startsWith("http://", true)) && runCatching { java.net.URI(normalized).host?.isNotBlank() == true }.getOrDefault(false)) {
                    val editedId = editingLinkId
                    val link = com.majyd.casa.data.model.TripServiceLink(editedId ?: UUID.randomUUID().toString(), linkTitle.trim(), normalized)
                    links = if (editedId == null) links + link else links.map { if (it.id == editedId) link else it }
                    editingLinkId = null
                    linkTitle = ""
                    linkUrl = ""
                } else formError = "Introduce un título y una URL HTTP o HTTPS válida."
            }) { Text(if (editingLinkId == null) "Añadir" else "Guardar enlace") }
        }
        ServiceField("URL HTTP o HTTPS", linkUrl) { linkUrl = it }
        if (activities.isNotEmpty()) {
            Text("Actividades vinculadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            activities.forEach { activity ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(activity.id in relatedActivityIds, { checked -> relatedActivityIds = if (checked) relatedActivityIds + activity.id else relatedActivityIds - activity.id })
                    Text(activity.title, Modifier.weight(1f))
                }
            }
        }
        if (preparations.isNotEmpty()) {
            Text("Preparativos vinculados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            preparations.forEach { preparation ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(preparation.id in relatedPreparationIds, { checked -> relatedPreparationIds = if (checked) relatedPreparationIds + preparation.id else relatedPreparationIds - preparation.id })
                    Column(Modifier.weight(1f)) { Text(preparation.name); Text("${preparation.category} · ${if (preparation.completed) "Completado" else "Pendiente"}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        ServiceField("Notas", notes, singleLine = false) { notes = it }
        formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancelar") }
            Button(onClick = {
                val currencyCode = if (existing != null && existing.currencyCode != "EUR" && !correctingLegacyCurrency) existing.currencyCode else "EUR"
                val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull()
                val fractionDigits = currency?.defaultFractionDigits?.takeIf { it >= 0 }
                fun minor(value: String): Long? = value.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.let { raw ->
                    fractionDigits?.let { scale -> runCatching { BigDecimal(raw).setScale(scale, RoundingMode.UNNECESSARY).movePointRight(scale).longValueExact() }.getOrNull() }
                }
                val totalMinor = if (existing != null && existing.currencyCode != "EUR" && !correctingLegacyCurrency) existing.totalAmountMinor else minor(total)
                val paidMinor = existing?.paidAmountMinor ?: 0L
                val startHasPartial = startHour.isBlank() != startMinute.isBlank()
                val endHasPartial = endHour.isBlank() != endMinute.isBlank()
                val invalidNumericDetail = serviceSpecificFields(type).firstOrNull { field ->
                    field.keyboardType == KeyboardType.Number && details[field.key].orEmpty().isNotBlank() &&
                        (details[field.key]?.toIntOrNull()?.let { it >= if (field.key == "durationMinutes") 1 else 0 } != true)
                }
                formError = when {
                    type == TripServiceType.GENERAL_INFO -> null
                    currency == null -> "Introduce un código de moneda ISO 4217 válido."
                    existing != null && existing.currencyCode != "EUR" && correctingLegacyCurrency && total.isBlank() -> "Introduce el coste que quieres registrar en euros."
                    total.isNotBlank() && totalMinor == null -> "El importe no respeta los decimales admitidos por la moneda."
                    (startDate != null && endDate != null && endDate!! < startDate!!) -> "La fecha final no puede ser anterior a la inicial."
                    startHasPartial || endHasPartial -> "Completa las horas y los minutos, o deja ambos campos vacíos."
                    (!startHour.isBlank() && startMinuteValue == null) || (!endHour.isBlank() && endMinuteValue == null) -> "La hora debe estar entre 00:00 y 23:59."
                    invalidNumericDetail != null -> "${invalidNumericDetail.label}: introduce un número entero válido."
                    else -> null
                }
                if (formError == null) viewModel.saveService(existing, TripServiceItem(
                    existing?.id.orEmpty(), trip.id, type, title, provider, code, startDate, endDate, startMinuteValue, endMinuteValue,
                    location, phone, email, notes, participantIds, currencyCode, totalMinor, paidMinor, paymentDueDate,
                    cancellationInfo, links, relatedActivityIds, relatedPreparationIds,
                    details = details,
                    cancelled = cancelled,
                    legacyPaidReconciledMinor = existing?.legacyPaidReconciledMinor ?: 0L,
                ), onSaved, onStale = {})
            }, modifier = Modifier.weight(1f), enabled = title.isNotBlank()) { Text(if (existing == null) "Guardar" else "Guardar cambios") }
        }
    }
}

@Composable
private fun ServiceField(label: String, value: String, keyboardType: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label) }, modifier = modifier.fillMaxWidth(), singleLine = singleLine, keyboardOptions = KeyboardOptions(keyboardType = keyboardType))
}

private data class TripServiceFieldSpec(val key: String, val label: String, val keyboardType: KeyboardType = KeyboardType.Text, val singleLine: Boolean = true)

private fun serviceSpecificHeading(type: TripServiceType) = when (type.group) {
    "Transporte" -> "Datos del trayecto"
    "Alojamiento" -> "Datos del alojamiento"
    "Restauración" -> "Datos de la reserva"
    "Actividades y entradas" -> "Datos de la actividad"
    else -> "Datos de la información"
}

private fun serviceSpecificFields(type: TripServiceType): List<TripServiceFieldSpec> = when (type) {
    TripServiceType.FLIGHT -> listOf(
        TripServiceFieldSpec("flightNumber", "Número de vuelo"), TripServiceFieldSpec("origin", "Aeropuerto de origen"),
        TripServiceFieldSpec("destination", "Aeropuerto de destino"), TripServiceFieldSpec("originCode", "Código IATA de origen"),
        TripServiceFieldSpec("destinationCode", "Código IATA de destino"), TripServiceFieldSpec("departureTerminal", "Terminal de salida"),
        TripServiceFieldSpec("arrivalTerminal", "Terminal de llegada"), TripServiceFieldSpec("durationMinutes", "Duración en minutos", KeyboardType.Number),
        TripServiceFieldSpec("baggage", "Equipaje"), TripServiceFieldSpec("checkIn", "Información de check-in", singleLine = false),
    )
    TripServiceType.TRAIN -> listOf(TripServiceFieldSpec("serviceNumber", "Número de tren"), TripServiceFieldSpec("origin", "Estación de origen"), TripServiceFieldSpec("destination", "Estación de destino"), TripServiceFieldSpec("car", "Vagón"), TripServiceFieldSpec("seats", "Asientos"), TripServiceFieldSpec("baggage", "Equipaje"))
    TripServiceType.BUS -> listOf(TripServiceFieldSpec("serviceNumber", "Número de servicio"), TripServiceFieldSpec("origin", "Parada de origen"), TripServiceFieldSpec("destination", "Parada de destino"), TripServiceFieldSpec("seats", "Asientos"))
    TripServiceType.BOAT -> listOf(TripServiceFieldSpec("vessel", "Nombre del barco"), TripServiceFieldSpec("origin", "Puerto de origen"), TripServiceFieldSpec("destination", "Puerto de destino"), TripServiceFieldSpec("cabin", "Camarote o asiento"), TripServiceFieldSpec("vehicle", "Vehículo transportado"))
    TripServiceType.TRANSFER -> listOf(TripServiceFieldSpec("pickup", "Lugar de recogida"), TripServiceFieldSpec("dropoff", "Destino"), TripServiceFieldSpec("meetingPoint", "Punto de encuentro"), TripServiceFieldSpec("instructions", "Instrucciones", singleLine = false))
    TripServiceType.RENTAL_CAR -> listOf(TripServiceFieldSpec("pickup", "Lugar de recogida"), TripServiceFieldSpec("dropoff", "Lugar de devolución"), TripServiceFieldSpec("vehicleType", "Tipo de vehículo"), TripServiceFieldSpec("insurance", "Seguro"), TripServiceFieldSpec("deposit", "Fianza"), TripServiceFieldSpec("instructions", "Condiciones e instrucciones", singleLine = false))
    TripServiceType.PARKING -> listOf(TripServiceFieldSpec("instructions", "Instrucciones de acceso", singleLine = false))
    TripServiceType.HOTEL, TripServiceType.APARTMENT, TripServiceType.OTHER_STAY -> listOf(TripServiceFieldSpec("roomType", "Habitación o alojamiento"), TripServiceFieldSpec("checkInInstructions", "Instrucciones de check-in", singleLine = false), TripServiceFieldSpec("parking", "Aparcamiento"), TripServiceFieldSpec("includedServices", "Servicios incluidos", singleLine = false))
    TripServiceType.RESTAURANT -> listOf(TripServiceFieldSpec("guestCount", "Comensales", KeyboardType.Number))
    TripServiceType.TICKET, TripServiceType.EXCURSION, TripServiceType.GUIDED_TOUR, TripServiceType.SHOW, TripServiceType.BOOKED_ACTIVITY -> listOf(TripServiceFieldSpec("meetingPoint", "Punto de encuentro"), TripServiceFieldSpec("instructions", "Instrucciones de acceso", singleLine = false), TripServiceFieldSpec("participantCount", "Número de participantes", KeyboardType.Number))
    TripServiceType.INSURANCE -> listOf(TripServiceFieldSpec("policyNumber", "Número de póliza"), TripServiceFieldSpec("coveredPeople", "Personas cubiertas"), TripServiceFieldSpec("coverage", "Cobertura relevante", singleLine = false), TripServiceFieldSpec("assistancePhone", "Teléfono de asistencia"))
    TripServiceType.PASS -> listOf(TripServiceFieldSpec("validServices", "Servicios incluidos", singleLine = false), TripServiceFieldSpec("instructions", "Instrucciones de uso", singleLine = false))
    TripServiceType.GENERAL_INFO -> emptyList()
    TripServiceType.OTHER -> listOf(TripServiceFieldSpec("instructions", "Información relevante", singleLine = false))
}

@Composable
private fun TripServiceTypeSelector(selected: TripServiceType, onSelected: (TripServiceType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember(expanded) { mutableStateOf("") }
    val filtered = remember(query) {
        val normalized = ActivityEditorRules.normalizeSearch(query)
        TripServiceType.entries.filter { ActivityEditorRules.normalizeSearch(it.label).contains(normalized) || ActivityEditorRules.normalizeSearch(it.group).contains(normalized) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tipo de información *", style = MaterialTheme.typography.labelLarge)
        Surface(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(selected.informationIcon(), null, tint = MaterialTheme.colorScheme.primary)
                Text(selected.label, Modifier.weight(1f).padding(start = 10.dp))
                DomesticIcon(if (expanded) DomesticIcons.Collapse else DomesticIcons.Expand, if (expanded) "Cerrar tipos" else "Mostrar tipos")
            }
        }
        if (expanded) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("trip-service-type-search"), label = { Text("Buscar tipo") }, singleLine = true)
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                filtered.groupBy { it.group }.toSortedMap().forEach { (group, types) ->
                    Text(group, Modifier.padding(start = 8.dp, top = 7.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    types.forEach { option ->
                        Surface(onClick = { onSelected(option); expanded = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = if (option == selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                DomesticIcon(option.informationIcon(), null, tint = MaterialTheme.colorScheme.primary)
                                Text(option.label, Modifier.weight(1f).padding(start = 10.dp))
                                if (option == selected) DomesticIcon(DomesticIcons.Confirm, "Seleccionado")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun TripServiceType.informationIcon(): DomesticIcons = when (group) {
    "Transporte" -> DomesticIcons.Trips
    "Alojamiento" -> DomesticIcons.Household
    "Restauración" -> DomesticIcons.WeeklyMenu
    "Actividades y entradas" -> DomesticIcons.Plans
    else -> DomesticIcons.Information
}

private fun Int.serviceTimeLabel(): String = "%02d:%02d".format(this / 60, this % 60)

private fun String.toServiceMinutesOrNull(): Int? = split(":").takeIf { it.size == 2 }?.let { parts ->
    val hour = parts[0].toIntOrNull() ?: return@let null
    val minute = parts[1].toIntOrNull() ?: return@let null
    (hour * 60 + minute).takeIf { hour in 0..23 && minute in 0..59 }
}

private fun formatMinorUnits(amount: Long, currencyCode: String): String {
    val scale = runCatching { Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0) }.getOrDefault(2)
    return BigDecimal.valueOf(amount, scale).toPlainString()
}

@Composable
private fun ServiceDateChoice(label: String, epochDay: Long?, onSelected: (Long?) -> Unit, modifier: Modifier = Modifier) {
    var pickerOpen by remember { mutableStateOf(false) }
    val date = epochDay?.let(LocalDate::ofEpochDay)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
        onClick = { pickerOpen = true },
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(date?.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", java.util.Locale("es", "ES"))) ?: "Elegir fecha")
            }
            if (date != null) IconButton(onClick = { onSelected(null) }) { DomesticIcon(DomesticIcons.Remove, "Quitar fecha", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
            else DomesticIcon(DomesticIcons.Calendar, null, Modifier.padding(horizontal = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
    if (pickerOpen) {
        DomesticDatePickerDialog(
            initialDateEpochDay = epochDay,
            onDateSelected = { onSelected(it) },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun TripServiceDetails(
    service: TripServiceItem,
    people: List<Person>,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    travelMovements: List<com.majyd.casa.data.model.EconomyMovement>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddActivity: (ActivityEditorSeed) -> Unit,
    onOpenActivity: (TripActivityItem) -> Unit,
    onRegisterPayment: () -> Unit,
) {
    val context = LocalContext.current
    val documentFlow = remember(service.id) { viewModel.serviceDocuments(service.id) }
    val documents by documentFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val activitiesFlow = remember(service.tripId) { viewModel.activities(service.tripId) }
    val activities by activitiesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val preparationFlow = remember(service.tripId) { viewModel.preparation(service.tripId) }
    val preparations by preparationFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Documento"
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            viewModel.addServiceDocument(service.id, uri, name, mime) {}
        }
    }
    val headerImage = when (theme) { ColorTheme.GREEN -> R.drawable.travel_header_green; ColorTheme.PURPLE -> R.drawable.travel_header_purple; ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar }
    Column(Modifier.fillMaxSize()) {
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))) {
            Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column { Text(service.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(service.type.label) }
            }
        }
        ServiceDetail("Tipo", service.type.label)
        if (service.type == TripServiceType.FLIGHT && service.details["origin"].orEmpty().isNotBlank() && service.details["destination"].orEmpty().isNotBlank()) {
            FlightServiceRoute(service)
        }
        service.provider.takeIf(String::isNotBlank)?.let { ServiceDetail("Proveedor", it) }
        service.confirmationCode.takeIf(String::isNotBlank)?.let { reference ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Localizador", style = MaterialTheme.typography.labelLarge); Text(reference, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Localizador", reference))
                        Toast.makeText(context, "Localizador copiado", Toast.LENGTH_SHORT).show()
                    }) { DomesticIcon(DomesticIcons.Copy, "Copiar localizador") }
                }
            }
        }
        if (service.startDate != null || service.endDate != null) {
            val dateLabel = listOfNotNull(
                service.startDate?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", java.util.Locale("es", "ES"))) },
                service.endDate?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", java.util.Locale("es", "ES"))) },
            ).joinToString(" – ")
            ServiceDetail("Fechas", dateLabel)
        }
        if (service.startMinutes != null || service.endMinutes != null) {
            ServiceDetail("Horario local", listOfNotNull(service.startMinutes?.serviceTimeLabel(), service.endMinutes?.serviceTimeLabel()).joinToString(" – "))
        }
        service.location.takeIf(String::isNotBlank)?.let { ServiceDetail("Ubicación", it) }
        if (service.location.isNotBlank()) TextButton(onClick = {
            val lat = service.details["locationLatitude"]?.toDoubleOrNull()
            val lon = service.details["locationLongitude"]?.toDoubleOrNull()
            val uri = if (lat != null && lon != null) Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(service.location)})") else Uri.parse("geo:0,0?q=${Uri.encode(service.location)}")
            try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            catch (_: ActivityNotFoundException) { Toast.makeText(context, "No hay una aplicación que pueda abrir esta ubicación.", Toast.LENGTH_SHORT).show() }
        }) {
            DomesticIcon(DomesticIcons.Location, null, Modifier.size(18.dp))
            Text("Abrir ubicación")
        }
        service.contactPhone.takeIf(String::isNotBlank)?.let { phone ->
            ServiceDetail("Teléfono", phone)
            TextButton(onClick = { try { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))) } catch (_: ActivityNotFoundException) { Toast.makeText(context, "No hay una aplicación de teléfono disponible.", Toast.LENGTH_SHORT).show() } }) {
                DomesticIcon(DomesticIcons.Phone, null); Text("Abrir marcador", Modifier.padding(start = 6.dp))
            }
        }
        service.contactEmail.takeIf(String::isNotBlank)?.let { email ->
            ServiceDetail("Correo", email)
            TextButton(onClick = { try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(email)}"))) } catch (_: ActivityNotFoundException) { Toast.makeText(context, "No hay una aplicación de correo disponible.", Toast.LENGTH_SHORT).show() } }) { Text("Abrir correo") }
        }
        service.details.filterKeys { it !in setOf("locationLatitude", "locationLongitude") }.forEach { (key, value) ->
            val label = serviceSpecificFields(service.type).firstOrNull { it.key == key }?.label ?: key
            ServiceDetail(label, value)
        }
        service.participantIds.mapNotNull { id -> people.firstOrNull { it.id == id }?.name }.takeIf { it.isNotEmpty() }?.let { ServiceDetail("Participantes", it.joinToString(", ")) }
        service.totalAmountMinor?.let { ServiceDetail("Coste contratado", "${formatMinorUnits(it, service.currencyCode)} ${service.currencyCode}") }
        val allServicePayments = travelMovements.filter { it.tripServiceId == service.id }
        val servicePayments = allServicePayments.filter { (it.tripOriginalCurrencyCode ?: "EUR") == service.currencyCode }
        val actualPaid = TripCostCalculations.netServicePayments(service, travelMovements)
        ServiceDetail("Pagos efectivos en Economía", "${formatMinorUnits(actualPaid, service.currencyCode)} ${service.currencyCode}")
        if (allServicePayments.size != servicePayments.size) ServiceDetail("Pagos históricos en otra moneda", "Se conservan separados; no se convierten ni se suman como euros")
        val reconciledLegacy = TripCostCalculations.regularizedHistoricalPayment(service, travelMovements)
        val legacyUnreconciled = ((service.paidAmountMinor ?: 0L) - reconciledLegacy).coerceAtLeast(0L)
        if (legacyUnreconciled > 0) ServiceDetail("Pago histórico declarado", "${formatMinorUnits(legacyUnreconciled, service.currencyCode)} ${service.currencyCode} · sin movimiento económico")
        if (service.totalAmountMinor != null) {
            val knownPaid = actualPaid + legacyUnreconciled
            val remaining = if (service.cancelled) 0L else (service.totalAmountMinor - knownPaid).coerceAtLeast(0L)
            val pendingLabel = if (service.paidAmountMinor == null && actualPaid < service.totalAmountMinor && !service.cancelled) "Desconocido (pago histórico sin verificar)" else "${formatMinorUnits(remaining, service.currencyCode)} ${service.currencyCode}"
            ServiceDetail("Pendiente", pendingLabel)
        }
        if (service.type != TripServiceType.GENERAL_INFO && !service.cancelled) {
            if (service.currencyCode == "EUR") {
                Button(onClick = onRegisterPayment, modifier = Modifier.fillMaxWidth()) { Text("Registrar pago en euros") }
            } else {
                Text("Este servicio conserva un importe histórico en ${service.currencyCode}. No se registran pagos nuevos en otra moneda; corrige explícitamente el coste a EUR si no hay pagos históricos que deban preservarse.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (service.cancelled) ServiceDetail("Estado", "Cancelado; los pagos ya registrados se conservan")
        service.paymentDueDate?.let { ServiceDetail("Fecha límite de pago", LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", java.util.Locale("es", "ES")))) }
        service.cancellationInfo.takeIf(String::isNotBlank)?.let { ServiceDetail("Cancelación y condiciones", it) }
        service.links.forEach { link ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(link.title, fontWeight = FontWeight.SemiBold); Text(link.url, style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = {
                    val valid = runCatching { java.net.URI(link.url).scheme?.lowercase() in setOf("http", "https") && !java.net.URI(link.url).host.isNullOrBlank() }.getOrDefault(false)
                    if (valid) try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url))) } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No hay una aplicación para abrir este enlace.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Abrir") }
            }
        }
        val linkedActivities = service.relatedActivityIds.mapNotNull { id -> activities.firstOrNull { it.id == id } }
        linkedActivities.forEach { activity ->
            TextButton(onClick = { onOpenActivity(activity) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Actividad vinculada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(activity.title, color = MaterialTheme.colorScheme.onSurface)
                    Text(activityDateTimeLabel(activity, activity.dateEpochDay ?: service.startDate ?: 0L, LocalDate.now().toEpochDay()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val stay = service.type in setOf(TripServiceType.HOTEL, TripServiceType.APARTMENT, TripServiceType.OTHER_STAY)
        fun activitySeed(date: Long?, title: String, type: String, start: Int?, end: Int?) = ActivityEditorSeed(
            serviceId = service.id,
            dateEpochDay = date,
            title = title,
            activityType = type,
            startMinutes = start,
            endMinutes = end,
            location = service.location,
            notes = service.notes,
            endsNextDay = start != null && end != null && end < start,
        )
        if (stay) {
            Text("Añadir al itinerario", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val checkIn = linkedActivities.firstOrNull { it.type == "CHECK_IN" }
                val checkOut = linkedActivities.firstOrNull { it.type == "CHECK_OUT" }
                OutlinedButton(onClick = {
                    if (checkIn != null) onOpenActivity(checkIn)
                    else onAddActivity(activitySeed(service.startDate, "Check-in · ${service.title}", "CHECK_IN", service.startMinutes, null))
                }, modifier = Modifier.weight(1f)) { Text(if (checkIn == null) "Añadir check-in" else "Ver check-in") }
                OutlinedButton(onClick = {
                    if (checkOut != null) onOpenActivity(checkOut)
                    else onAddActivity(activitySeed(service.endDate, "Check-out · ${service.title}", "CHECK_OUT", service.endMinutes, null))
                }, modifier = Modifier.weight(1f)) { Text(if (checkOut == null) "Añadir check-out" else "Ver check-out") }
            }
        } else {
            TextButton(
                onClick = {
                    val activityType = when (service.type) {
                        TripServiceType.FLIGHT -> "FLIGHT"
                        TripServiceType.TRAIN -> "TRAIN"
                        TripServiceType.BUS -> "BUS"
                        TripServiceType.BOAT -> "BOAT"
                        TripServiceType.TRANSFER -> "TAXI_TRANSFER"
                        TripServiceType.RENTAL_CAR -> "CAR"
                        TripServiceType.RESTAURANT -> "RESTAURANT"
                        TripServiceType.EXCURSION -> "EXCURSION"
                        TripServiceType.GUIDED_TOUR -> "GUIDED_TOUR"
                        TripServiceType.SHOW -> "SHOW"
                        TripServiceType.TICKET, TripServiceType.BOOKED_ACTIVITY -> "CULTURAL_VISIT"
                        else -> "OTHER"
                    }
                    onAddActivity(activitySeed(service.startDate, service.title, activityType, service.startMinutes, service.endMinutes))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                DomesticIcon(DomesticIcons.Add, null)
                Text(if (linkedActivities.isEmpty()) "Añadir al itinerario" else "Añadir otra actividad", Modifier.padding(start = 7.dp))
            }
        }
        service.relatedPreparationIds.mapNotNull { id -> preparations.firstOrNull { it.id == id } }.forEach { item ->
            ServiceDetail("Preparativo vinculado", "${item.name} · ${item.category} · ${if (item.completed) "Completado" else "Pendiente"}")
        }
        documents.takeIf { it.isNotEmpty() }?.let { currentDocuments ->
            DetailInfoBlock(DomesticIcons.AttachImage, "Documentos") {
                currentDocuments.forEach { document ->
                    ServiceDocumentRow(document, onOpen = {
                        if (!document.availableLocal) return@ServiceDocumentRow
                        viewModel.openServiceDocument(document) { contentUri ->
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(contentUri, document.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No hay una aplicación compatible con este archivo.", Toast.LENGTH_SHORT).show()
                            } catch (_: SecurityException) {
                                Toast.makeText(context, "Android ha denegado el acceso al archivo.", Toast.LENGTH_SHORT).show()
                            } catch (_: IllegalArgumentException) {
                                Toast.makeText(context, "La referencia local del archivo no es válida.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }, onDelete = { viewModel.deleteServiceDocument(document.id) })
                }
            }
        }
        Button(onClick = { documentPicker.launch(arrayOf("application/pdf", "image/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Adjuntar PDF o imagen") }
        service.notes.takeIf(String::isNotBlank)?.let { ServiceDetail("Notas", it) }
        HorizontalDivider()
      }
      Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { DomesticIcon(DomesticIcons.Delete, null, tint = MaterialTheme.colorScheme.error); Text("Eliminar", Modifier.padding(start = 5.dp), color = MaterialTheme.colorScheme.error) }
        Button(onClick = onEdit, modifier = Modifier.weight(1f)) { DomesticIcon(DomesticIcons.Edit, null); Text("Editar", Modifier.padding(start = 5.dp)) }
      }
    }
}

@Composable
private fun ServiceDetail(label: String, value: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary); Text(value) }
    }
}

@Composable
private fun FlightServiceRoute(service: TripServiceItem) {
    val departure = service.startMinutes?.serviceTimeLabel()
    val arrival = service.endMinutes?.serviceTimeLabel()
    val originCode = service.details["originCode"]?.takeIf(String::isNotBlank)
    val destinationCode = service.details["destinationCode"]?.takeIf(String::isNotBlank)
    if (departure != null || arrival != null) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(departure ?: "—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(originCode ?: service.details["origin"].orEmpty(), style = MaterialTheme.typography.labelMedium)
                    service.details["departureTerminal"]?.takeIf(String::isNotBlank)?.let { Text("Terminal $it", style = MaterialTheme.typography.bodySmall) }
                }
                Column(Modifier.weight(.8f), horizontalAlignment = Alignment.CenterHorizontally) {
                    DomesticIcon(DomesticIcons.Trips, null, tint = MaterialTheme.colorScheme.primary)
                    service.details["durationMinutes"]?.toIntOrNull()?.takeIf { it > 0 }?.let { Text(ActivityEditorRules.formatDuration(it), style = MaterialTheme.typography.bodySmall) }
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(arrival ?: "—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(destinationCode ?: service.details["destination"].orEmpty(), style = MaterialTheme.typography.labelMedium)
                    service.details["arrivalTerminal"]?.takeIf(String::isNotBlank)?.let { Text("Terminal $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun ServiceDocumentRow(document: TripServiceDocumentItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(document.displayName, fontWeight = FontWeight.SemiBold)
                Text(
                    when (document.availability) {
                        com.majyd.casa.data.model.TripAttachmentAvailability.LOCAL -> "Disponible en este dispositivo · ${document.byteSize / 1024} KB"
                        com.majyd.casa.data.model.TripAttachmentAvailability.PENDING -> "Pendiente de recibir en este dispositivo"
                        com.majyd.casa.data.model.TripAttachmentAvailability.DAMAGED -> "El archivo local está dañado; vuelve a sincronizar"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (document.availability == com.majyd.casa.data.model.TripAttachmentAvailability.LOCAL) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
            }
            TextButton(onClick = onOpen, enabled = document.availableLocal) { Text("Abrir") }
            TextButton(onClick = onDelete) { Text("Quitar", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun DetailInfoBlock(icon: DomesticIcons, title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryHeading(icon, title, showChevron = false)
            content()
        }
    }
}

internal fun activityDateTimeLabel(activity: TripActivityItem, activityDate: Long, today: Long): String {
    val time = activity.startMinutes?.let { start ->
        val startText = "%02d:%02d".format(start / 60, start % 60)
        activity.endMinutes?.let { end ->
            "$startText – %02d:%02d%s".format(end / 60, end % 60, if (activity.endsNextDay) " (+1 día)" else "")
        } ?: startText
    } ?: "Sin hora"
    val date = if (activityDate == today) null else LocalDate.ofEpochDay(activityDate).format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "ES"))).replaceFirstChar { it.titlecase(Locale("es", "ES")) }
    return listOfNotNull(time, date).joinToString(" · ")
}

internal fun activityDayIndex(trip: TripItem, activity: TripActivityItem): Int? {
    val date = activity.dateEpochDay ?: return activity.dayIndex
    val start = trip.startDate ?: return null
    val duration = TripDashboardRules.inclusiveDuration(start, trip.endDate)
        ?.takeIf { it in 1..Int.MAX_VALUE.toLong() }
        ?: return null
    val offset = date - start
    return offset.takeIf { it in 0 until duration }?.toInt()
}

private fun isActivityElapsed(activity: TripActivityItem, tripStart: Long?, now: ZonedDateTime): Boolean {
    val startDate = activity.dateEpochDay ?: tripStart?.plus(activity.dayIndex) ?: return false
    val startMinute = activity.startMinutes ?: return startDate < now.toLocalDate().toEpochDay()
    val endDateMinutes = if (activity.durationMinutes != null && activity.durationMinutes > 0) {
        (startDate * 1440L + startMinute + activity.durationMinutes).toLong()
    } else {
        val end = activity.endMinutes ?: return startDate < now.toLocalDate().toEpochDay()
        val endAbsolute = startDate * 1440L + end
        if (activity.endsNextDay || endAbsolute <= startDate * 1440L + startMinute) endAbsolute + 1440L else endAbsolute
    }
    val nowAbsolute = now.toLocalDate().toEpochDay() * 1440L + now.hour * 60L + now.minute
    return endDateMinutes <= nowAbsolute
}

internal fun todaySpanish(date: ZonedDateTime): String = date.toLocalDate().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("es", "ES"))).replaceFirstChar { it.titlecase(Locale("es", "ES")) }
