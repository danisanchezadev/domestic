package com.majyd.casa.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.majyd.casa.data.model.TripActivityHighlight
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripInProgressPresentationSettings
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceType
import java.time.ZonedDateTime

@Composable
internal fun InProgressTripContent(
    trip: TripItem,
    now: ZonedDateTime,
    currentDay: Long?,
    duration: Long?,
    currentActivity: TripActivityHighlight?,
    nextActivity: TripActivityHighlight?,
    activities: List<TripActivityItem>?,
    activitiesObservation: TripsObservation<List<TripActivityItem>>,
    today: Long,
    highlightedId: String?,
    highlightedLabel: String?,
    pastActivityIds: Set<String>,
    services: List<TripServiceItem>?,
    settings: TripInProgressPresentationSettings,
    onOpenItinerary: () -> Unit,
    onOpenActivity: (TripActivityItem) -> Unit,
    onCompletedChange: (TripActivityItem, Boolean) -> Unit,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit,
    onInformation: () -> Unit,
    onCosts: () -> Unit,
    onInformationService: (String) -> Unit,
) {
    var accommodationChoices by remember(trip.id) { mutableStateOf<List<TripServiceItem>?>(null) }
    val quickActions = availableTripQuickAccess(settings, services, today)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InProgressDateBlock(now, currentDay, duration, settings)
        if (settings.showCurrentActivityCard && currentActivity != null) {
            CurrentActivityCard(currentActivity, today, settings.showTimelineLocations) { onOpenActivity(it.activity) }
        }
        if (settings.showNextActivityCard && nextActivity != null && nextActivity.activity.id != currentActivity?.activity?.id) {
            NextActivityCard(nextActivity, today, settings.showTimelineLocations) { onOpenActivity(it.activity) }
        }
        TodayActivitiesCard(
            tripStart = trip.startDate,
            activities = activities,
            observation = activitiesObservation,
            today = today,
            now = now,
            highlightedId = highlightedId,
            highlightedLabel = highlightedLabel,
            pastActivityIds = pastActivityIds,
            showHighlight = settings.highlightCurrentOrNext,
            showCompletionCheckboxes = settings.showCompletionCheckboxes,
            showCompletionCount = settings.showActivityCompletionCount,
            showLocations = settings.showTimelineLocations,
            onOpenItinerary = onOpenItinerary,
            onActivityClick = onOpenActivity,
            onCompletedChange = onCompletedChange,
        )
        if (settings.showFullItineraryAccess) FullItineraryAccess(onOpenItinerary)
        if (quickActions.isNotEmpty()) {
            QuickAccessPanel(quickActions) { action ->
                routeInProgressQuickAction(
                    action,
                    services,
                    today,
                    onInformation,
                    onCosts,
                    onPreparation,
                    onLuggage,
                    onInformationService,
                ) { accommodationChoices = it }
            }
        }
    }
    AccommodationChoiceDialog(
        choices = accommodationChoices,
        onChoose = { serviceId ->
            accommodationChoices = null
            onInformationService(serviceId)
        },
        onClose = { accommodationChoices = null },
    )
}

@Composable
private fun AccommodationChoiceDialog(
    choices: List<TripServiceItem>?,
    onChoose: (String) -> Unit,
    onClose: () -> Unit,
) {
    if (choices == null) return
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Alojamiento de hoy") },
        text = {
            Column {
                for (stay in choices) {
                    TextButton(onClick = { onChoose(stay.id) }) { Text(stay.title) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    )
}

private fun availableTripQuickAccess(
    settings: TripInProgressPresentationSettings,
    services: List<TripServiceItem>?,
    today: Long,
): List<String> {
    if (!settings.showQuickAccessPanel) return emptyList()
    val available = mutableListOf<String>()
    val values = services.orEmpty()
    if ("reservations" in settings.quickAccess && values.isNotEmpty()) available.add("reservations")
    if ("accommodation" in settings.quickAccess && values.any { service -> isRelevantStay(service, today) }) available.add("accommodation")
    if ("costs" in settings.quickAccess) available.add("costs")
    if ("preparation" in settings.quickAccess) available.add("preparation")
    if ("luggage" in settings.quickAccess) available.add("luggage")
    return available
}

private fun isRelevantStay(service: TripServiceItem, today: Long): Boolean {
    if (service.type != TripServiceType.HOTEL && service.type != TripServiceType.APARTMENT && service.type != TripServiceType.OTHER_STAY) return false
    if (service.startDate == null && service.endDate == null) return false
    if (service.startDate != null && today < service.startDate) return false
    if (service.endDate != null && today > service.endDate) return false
    return true
}

private fun routeInProgressQuickAction(
    action: String,
    services: List<TripServiceItem>?,
    today: Long,
    onInformation: () -> Unit,
    onCosts: () -> Unit,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit,
    onInformationService: (String) -> Unit,
    onChooseAccommodation: (List<TripServiceItem>) -> Unit,
) {
    if (action == "reservations") {
        onInformation()
        return
    }
    if (action == "costs") { onCosts(); return }
    if (action == "preparation") {
        onPreparation()
        return
    }
    if (action == "luggage") {
        onLuggage()
        return
    }
    if (action != "accommodation") return
    val stays = services.orEmpty().filter { stay -> isRelevantStay(stay, today) }
    if (stays.size == 1) onInformationService(stays[0].id)
    if (stays.size > 1) onChooseAccommodation(stays)
}
