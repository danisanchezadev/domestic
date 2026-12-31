package com.majyd.casa.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.majyd.casa.data.model.TripActivityHighlight
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripInProgressPresentationSettings
import com.majyd.casa.data.model.TripItem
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
    settings: TripInProgressPresentationSettings,
    onOpenItinerary: () -> Unit,
    onOpenActivity: (TripActivityItem) -> Unit,
    onCompletedChange: (TripActivityItem, Boolean) -> Unit,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit,
) {
    val quickActions = availableTripQuickAccess(settings)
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
                routeInProgressQuickAction(action, onPreparation, onLuggage)
            }
        }
    }
}

private fun availableTripQuickAccess(settings: TripInProgressPresentationSettings): List<String> {
    if (!settings.showQuickAccessPanel) return emptyList()
    val available = mutableListOf<String>()
    if ("preparation" in settings.quickAccess) available.add("preparation")
    if ("luggage" in settings.quickAccess) available.add("luggage")
    return available
}

private fun routeInProgressQuickAction(
    action: String,
    onPreparation: () -> Unit,
    onLuggage: () -> Unit,
) {
    if (action == "preparation") {
        onPreparation()
        return
    }
    if (action == "luggage") {
        onLuggage()
        return
    }
}
