package com.majyd.casa.ui.trips

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.majyd.casa.data.model.TripServiceType
import java.math.BigDecimal
import java.math.RoundingMode
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    onPreparationItem: (TripPreparationItem) -> Unit,
    onItinerary: (Int?) -> Unit,
    onInformation: () -> Unit,
) {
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
        TripDashboardRules.preparationProgress(preparation, decisions, validCatalogIds, TripCatalog.entries.size)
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
    val nextOrCurrent = if (status == TripStatus.IN_PROGRESS && activities != null) {
        TripActivityDashboardRules.evaluate(trip, activities, today, now.hour * 60 + now.minute).highlight
    } else null
    val todayActivities = activitiesByDate[today].orEmpty().sortedWith(
        compareBy<TripActivityItem> { it.startMinutes ?: Int.MAX_VALUE }.thenBy { it.id },
    )
    val highlightedToday = nextOrCurrent?.activity?.id?.takeIf { nextOrCurrent.dateEpochDay == today }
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
                colorTheme = colorTheme,
                status = status,
                duration = duration,
                currentDay = currentDay,
                now = now,
                onBack = onBack,
                onEdit = onEdit,
                onDelete = onDelete,
            )
        }

        if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) {
            TripDashboardRules.countdown(trip.startDate, today)?.let { days ->
                item(key = "trip-countdown") { CountdownCard(days) }
            }
            item(key = "trip-preparation-summary") {
                PreparationSummaryCard(progress, preparationState, decisionsState, preparation.orEmpty().let { if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) TripPreparationRules.nextDue(it, today) else null }, today, onPreparation, onPreparationItem)
            }
            item(key = "trip-itinerary-summary") {
                ItinerarySummaryCard(trip, activities, activitiesState, tripDays, daysWithActivities, onItinerary)
            }
            item(key = "trip-information-summary") { InformationSummaryCard(trip, services, servicesState, onInformation) }
        } else if (status == TripStatus.IN_PROGRESS) {
            item(key = "trip-active-activity") {
                CurrentActivityCard(trip, activities, activitiesState, nextOrCurrent, today, now) {
                    onItinerary(activityDayIndex(trip, it))
                }
            }
            item(key = "trip-today-itinerary") {
                TodayActivitiesCard(
                    tripStart = trip.startDate,
                    activities = activities,
                    observation = activitiesState,
                    today = today,
                    now = now,
                    highlightedId = highlightedToday,
                    pastActivityIds = pastTodayIds,
                    onOpenItinerary = { onItinerary(null) },
                    onActivityClick = { onItinerary(activityDayIndex(trip, it)) },
                )
            }
            item(key = "trip-itinerary-summary") {
                ItinerarySummaryCard(trip, activities, activitiesState, tripDays, daysWithActivities, onItinerary)
            }
            item(key = "trip-information-summary") { InformationSummaryCard(trip, services, servicesState, onInformation) }
            item(key = "trip-preparation-summary") {
                PreparationSummaryCard(progress, preparationState, decisionsState, preparation.orEmpty().let { if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) TripPreparationRules.nextDue(it, today) else null }, today, onPreparation, onPreparationItem)
            }
        } else {
            item(key = "trip-itinerary-summary") {
                ItinerarySummaryCard(trip, activities, activitiesState, tripDays, daysWithActivities, onItinerary)
            }
            item(key = "trip-information-summary") { InformationSummaryCard(trip, services, servicesState, onInformation) }
            item(key = "trip-preparation-summary") {
                PreparationSummaryCard(progress, preparationState, decisionsState, preparation.orEmpty().let { if (status == TripStatus.PLANNING || status == TripStatus.UPCOMING) TripPreparationRules.nextDue(it, today) else null }, today, onPreparation, onPreparationItem)
            }
        }
        item(key = "trip-detail-bottom-space") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun TripDetailHeader(
    trip: TripItem,
    colorTheme: ColorTheme,
    status: TripStatus,
    duration: Long?,
    currentDay: Long?,
    now: ZonedDateTime,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val image = when (colorTheme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    var menuOpen by remember(trip.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(188.dp).clip(RoundedCornerShape(24.dp))) {
            Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a viajes") }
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
            if (status == TripStatus.IN_PROGRESS && duration != null && currentDay != null) {
                val progress = (currentDay.toFloat() / duration).coerceIn(0f, 1f)
                Text("Día $currentDay de $duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                )
                Text(todaySpanish(now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text("Revisión de preparativos: ${progress.reviewedCatalogEntries}/${progress.totalCatalogEntries}", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { (progress.reviewedCatalogEntries.toFloat() / progress.totalCatalogEntries.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            )
            Spacer(Modifier.height(4.dp))
            if (progress.totalTasks == 0) {
                Text("Sin tareas de preparación", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Tareas completadas: ${progress.completedTasks}/${progress.totalTasks}", style = MaterialTheme.typography.bodySmall)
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
                            if (nextPreparation.assignedPersonId != null) Text("Responsable asignado", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun CurrentActivityCard(
    trip: TripItem,
    activities: List<TripActivityItem>?,
    observation: TripsObservation<List<TripActivityItem>>,
    highlight: com.majyd.casa.data.model.TripActivityHighlight?,
    today: Long,
    now: ZonedDateTime,
    onActivityClick: (TripActivityItem) -> Unit,
) {
    SummaryCard(
        DomesticIcons.Timer,
        "Actividad",
        onClick = { highlight?.activity?.let(onActivityClick) },
        modifier = Modifier.testTag("trip-current-activity-card"),
        cardClickable = highlight != null,
    ) {
        if (activities == null) {
            ObservationPlaceholder(observation, "No se pudo cargar la actividad")
        } else if (highlight == null) {
            Text(
                if (TripActivityDashboardRules.evaluate(trip, activities, today, now.hour * 60 + now.minute).hasValidActivities) "No quedan actividades próximas" else "Sin actividades programadas",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            val activity = highlight.activity
            val label = if (highlight.phase == TripActivityPhase.CURRENT) "Actividad actual" else "Próxima actividad"
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                DomesticIcon(activityTypeIcon(activity.type), null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(activity.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(activityDateTimeLabel(activity, highlight.dateEpochDay, today), style = MaterialTheme.typography.bodySmall)
                    val supporting = listOfNotNull(
                        activityTypeLabel(activity.type),
                        activity.durationMinutes?.takeIf { it > 0 }?.let { "$it min" },
                        activity.location.takeIf(String::isNotBlank),
                    ).joinToString(" · ")
                    if (supporting.isNotBlank()) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DomesticIcon(DomesticIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
            }
            val context = LocalContext.current
            if (activity.location.isNotBlank()) {
                TextButton(onClick = {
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
        }
    }
}

@Composable
private fun TodayActivitiesCard(
    tripStart: Long?,
    activities: List<TripActivityItem>?,
    observation: TripsObservation<List<TripActivityItem>>,
    today: Long,
    now: ZonedDateTime,
    highlightedId: String?,
    pastActivityIds: Set<String>,
    onOpenItinerary: () -> Unit,
    onActivityClick: (TripActivityItem) -> Unit,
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
            SummaryHeading(DomesticIcons.Calendar, "Hoy")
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
                    TripActivityTimeline(todayItems, highlightedId, pastActivityIds, onActivityClick, onLocationClick = { activity ->
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(activity.location)}")))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No hay una aplicación de mapas instalada", Toast.LENGTH_SHORT).show()
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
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
internal fun TripInformationScreen(trip: TripItem, people: List<Person>, viewModel: TripsViewModel, modifier: Modifier = Modifier) {
    val servicesFlow = remember(trip.id) { viewModel.services(trip.id) }
    val services by servicesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val knownPeople = remember(trip.participantIds, people) { people.filter { it.id in trip.participantIds } }
    var editing by remember { mutableStateOf<TripServiceItem?>(null) }
    var viewing by remember { mutableStateOf<TripServiceItem?>(null) }
    var deleting by remember { mutableStateOf<TripServiceItem?>(null) }
    if (editing != null) {
        TripServiceEditor(trip, people, editing, viewModel, modifier, onBack = { editing = null }, onSaved = { editing = null })
        return
    }
    if (viewing != null) {
        TripServiceDetails(viewing!!, onBack = { viewing = null }, onEdit = { editing = viewing; viewing = null })
        return
    }
    LazyColumn(
        modifier = modifier.testTag("trip-information-screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                Text("Servicios e información", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = { editing = TripServiceItem("", trip.id, TripServiceType.GENERAL_INFO, "") }) { Text("Añadir") }
            }
        }
        services.groupBy { it.type.group }.toSortedMap().forEach { (group, grouped) ->
            item(key = "service-group-$group") { Text(group, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(grouped, key = { it.id }) { service ->
                Card(onClick = { viewing = service }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(service.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(listOf(service.type.label, service.provider).filter { it.isNotBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            service.confirmationCode.takeIf { it.isNotBlank() }?.let { Text("Localizador: $it") }
                        }
                        TextButton(onClick = { editing = service }) { Text("Editar") }
                        TextButton(onClick = { deleting = service }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        if (services.isEmpty()) item { Text("Aún no hay servicios ni información guardados.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (trip.startDate == null && trip.endDate == null && trip.participantIds.isEmpty() && trip.notes.isBlank()) {
            item { Text("No hay más información guardada para este viaje.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    deleting?.let { candidate ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Eliminar servicio") }, text = { Text("Se eliminará ${candidate.title}. Las actividades y preparativos asociados no se eliminarán.") }, confirmButton = { TextButton(onClick = { viewModel.deleteService(candidate.id); deleting = null }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun TripServiceEditor(trip: TripItem, people: List<Person>, existing: TripServiceItem?, viewModel: TripsViewModel, modifier: Modifier, onBack: () -> Unit, onSaved: () -> Unit) {
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: TripServiceType.GENERAL_INFO) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var provider by remember(existing?.id) { mutableStateOf(existing?.provider.orEmpty()) }
    var code by remember(existing?.id) { mutableStateOf(existing?.confirmationCode.orEmpty()) }
    var location by remember(existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var phone by remember(existing?.id) { mutableStateOf(existing?.contactPhone.orEmpty()) }
    var email by remember(existing?.id) { mutableStateOf(existing?.contactEmail.orEmpty()) }
    var total by remember(existing?.id) { mutableStateOf(existing?.totalAmountMinor?.let { BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty()) }
    var paid by remember(existing?.id) { mutableStateOf(existing?.paidAmountMinor?.let { BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onBack) { Text("Volver") }; Text(if (existing == null) "Nuevo servicio" else "Editar servicio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        Text("Tipo de registro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        TripServiceType.entries.groupBy { it.group }.forEach { (group, types) ->
            Text(group, style = MaterialTheme.typography.labelLarge)
            types.chunked(2).forEach { rowTypes ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowTypes.forEach { option -> OutlinedButton(onClick = { type = option }, modifier = Modifier.weight(1f)) { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                    if (rowTypes.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        ServiceField("Título *", title) { title = it }
        if (type != TripServiceType.GENERAL_INFO) ServiceField("Proveedor", provider) { provider = it }
        if (type != TripServiceType.GENERAL_INFO) ServiceField("Localizador o referencia", code) { code = it }
        ServiceField("Dirección o ubicación", location) { location = it }
        ServiceField("Teléfono", phone) { phone = it; }
        ServiceField("Correo", email) { email = it }
        ServiceField("Coste total", total, KeyboardType.Decimal) { total = it }
        ServiceField("Importe pagado", paid, KeyboardType.Decimal) { paid = it }
        ServiceField("Notas", notes, singleLine = false) { notes = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancelar") }
            Button(onClick = {
                fun minor(value: String): Long? = value.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.let { runCatching { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact() }.getOrNull() }
                viewModel.saveService(existing, TripServiceItem(existing?.id.orEmpty(), trip.id, type, title, provider, code, location = location, contactPhone = phone, contactEmail = email, notes = notes, participantIds = existing?.participantIds.orEmpty().intersect(trip.participantIds), currencyCode = existing?.currencyCode ?: "EUR", totalAmountMinor = minor(total), paidAmountMinor = minor(paid)), onSaved, onStale = {})
            }, modifier = Modifier.weight(1f), enabled = title.isNotBlank()) { Text(if (existing == null) "Guardar" else "Guardar cambios") }
        }
    }
}

@Composable
private fun ServiceField(label: String, value: String, keyboardType: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = singleLine, keyboardOptions = KeyboardOptions(keyboardType = keyboardType))
}

@Composable
private fun TripServiceDetails(service: TripServiceItem, onBack: () -> Unit, onEdit: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onBack) { Text("Volver") }; Text(service.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        ServiceDetail("Tipo", service.type.label)
        service.provider.takeIf(String::isNotBlank)?.let { ServiceDetail("Proveedor", it) }
        service.confirmationCode.takeIf(String::isNotBlank)?.let { ServiceDetail("Localizador", it) }
        service.location.takeIf(String::isNotBlank)?.let { ServiceDetail("Ubicación", it) }
        service.contactPhone.takeIf(String::isNotBlank)?.let { ServiceDetail("Teléfono", it) }
        service.contactEmail.takeIf(String::isNotBlank)?.let { ServiceDetail("Correo", it) }
        service.totalAmountMinor?.let { ServiceDetail("Coste total", "${BigDecimal.valueOf(it, 2).toPlainString()} ${service.currencyCode}") }
        service.paidAmountMinor?.let { ServiceDetail("Pagado", "${BigDecimal.valueOf(it, 2).toPlainString()} ${service.currencyCode}") }
        service.notes.takeIf(String::isNotBlank)?.let { ServiceDetail("Notas", it) }
        HorizontalDivider()
        Button(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("Editar servicio") }
    }
}

@Composable
private fun ServiceDetail(label: String, value: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary); Text(value) }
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

private fun activityDateTimeLabel(activity: TripActivityItem, activityDate: Long, today: Long): String {
    val time = activity.startMinutes?.let { start ->
        val startText = "%02d:%02d".format(start / 60, start % 60)
        activity.endMinutes?.let { end -> "$startText – %02d:%02d".format(end / 60, end % 60) } ?: startText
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
        if (endAbsolute <= startDate * 1440L + startMinute) endAbsolute + 1440L else endAbsolute
    }
    val nowAbsolute = now.toLocalDate().toEpochDay() * 1440L + now.hour * 60L + now.minute
    return endDateMinutes <= nowAbsolute
}

private fun todaySpanish(date: ZonedDateTime): String = date.toLocalDate().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "ES"))).replaceFirstChar { it.titlecase(Locale("es", "ES")) }
