package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TripDashboardRulesTest {
    private val today = 20_000L

    @Test fun classifiesInclusiveStartAndEndDays() {
        assertEquals(TripStatus.IN_PROGRESS, TripDashboardRules.status(trip("start", today, today + 2), today))
        assertEquals(TripStatus.IN_PROGRESS, TripDashboardRules.status(trip("end", today - 2, today), today))
        assertEquals(TripStatus.UPCOMING, TripDashboardRules.status(trip("future", today + 1, today + 4), today))
        assertEquals(TripStatus.COMPLETED, TripDashboardRules.status(trip("past", today - 4, today - 1), today))
    }

    @Test fun incompleteDatesStayInPlanningAndPastEndMeansCompleted() {
        assertEquals(TripStatus.PLANNING, TripDashboardRules.status(trip("none", null, null), today))
        assertEquals(TripStatus.PLANNING, TripDashboardRules.status(trip("one", today + 2, null), today))
        assertEquals(TripStatus.COMPLETED, TripDashboardRules.status(trip("pastEnd", null, today - 1), today))
    }

    @Test fun sortsUpcomingBeforeIncompleteAndCompletedNewestFirst() {
        val later = trip("later", today + 5, today + 6)
        val earlier = trip("earlier", today + 2, today + 3)
        val incomplete = trip("incomplete", null, null)
        assertEquals(listOf("earlier", "later", "incomplete"),
            TripDashboardRules.planningOrder(listOf(incomplete, later, earlier)).map { it.id })
        val old = trip("old", today - 8, today - 6)
        val recent = trip("recent", today - 4, today - 1)
        assertEquals(listOf("recent", "old"),
            TripDashboardRules.completedOrder(listOf(old, recent)).map { it.id })
    }

    @Test fun sectionOrderMovesAllActiveTripsBeforeNewTripAndOmitsEmptyActiveSection() {
        assertEquals(
            listOf(TripDashboardSection.HEADER, TripDashboardSection.IN_PROGRESS, TripDashboardSection.NEW_TRIP, TripDashboardSection.PLANNING, TripDashboardSection.COMPLETED),
            TripDashboardRules.visibleSections(hasActiveTrips = true),
        )
        assertEquals(
            listOf(TripDashboardSection.HEADER, TripDashboardSection.NEW_TRIP, TripDashboardSection.PLANNING, TripDashboardSection.COMPLETED),
            TripDashboardRules.visibleSections(hasActiveTrips = false),
        )
        assertEquals(
            listOf(TripDashboardSection.HEADER, TripDashboardSection.NEW_TRIP, TripDashboardSection.COMPLETED),
            TripDashboardRules.visibleSections(hasActiveTrips = false, hasPlanningTrips = false, hasCompletedTrips = true),
        )
        assertEquals(
            listOf(TripDashboardSection.HEADER, TripDashboardSection.NEW_TRIP),
            TripDashboardRules.visibleSections(hasActiveTrips = false, hasPlanningTrips = false, hasCompletedTrips = false),
        )
    }

    @Test fun calculatesInclusiveDurationDayAndCountdown() {
        assertEquals(1L, TripDashboardRules.inclusiveDuration(today, today))
        assertEquals(5L, TripDashboardRules.inclusiveDuration(today - 2, today + 2))
        assertEquals(1L, TripDashboardRules.currentDay(today, today))
        assertEquals(3L, TripDashboardRules.currentDay(today - 2, today))
        assertEquals(2L, TripDashboardRules.countdown(today + 2, today))
        assertEquals(null, TripDashboardRules.countdown(today, today))
    }

    @Test fun formatsSingleDayAndDateRangesInSpanish() {
        val may15 = LocalDate.of(2027, 5, 15).toEpochDay()
        val may18 = LocalDate.of(2027, 5, 18).toEpochDay()
        assertEquals("15 de mayo de 2027", TripDashboardRules.dateLabel(trip("one", may15, may15)))
        assertEquals("15 – 18 de mayo de 2027", TripDashboardRules.dateLabel(trip("month", may15, may18)))
        assertEquals(
            "28 de marzo – 3 de abril de 2027",
            TripDashboardRules.dateLabel(trip("months", LocalDate.of(2027, 3, 28).toEpochDay(), LocalDate.of(2027, 4, 3).toEpochDay())),
        )
        assertEquals(
            "31 de diciembre de 2027 – 2 de enero de 2028",
            TripDashboardRules.dateLabel(trip("years", LocalDate.of(2027, 12, 31).toEpochDay(), LocalDate.of(2028, 1, 2).toEpochDay())),
        )
        assertEquals("Ida: 15 de mayo de 2027", TripDashboardRules.dateLabel(trip("start", may15, null)))
        assertEquals("Vuelta: 15 de mayo de 2027", TripDashboardRules.dateLabel(trip("end", null, may15)))
        assertEquals("Fechas pendientes", TripDashboardRules.dateLabel(trip("none", null, null)))
    }

    @Test fun cardDatesUseCompactFormatWithoutChangingFullDateFormattingElsewhere() {
        val start = LocalDate.of(2026, 12, 26).toEpochDay()
        val end = LocalDate.of(2027, 1, 3).toEpochDay()
        assertEquals("26/12/2026 - 03/01/2027", TripDashboardRules.cardDateLabel(trip("range", start, end)))
        assertEquals("Ida: 26/12/2026", TripDashboardRules.cardDateLabel(trip("start", start, null)))
        assertEquals("Vuelta: 03/01/2027", TripDashboardRules.cardDateLabel(trip("end", null, end)))
        assertEquals("Fechas pendientes", TripDashboardRules.cardDateLabel(trip("none", null, null)))
    }

    @Test fun preparationProgressCountsActiveHistoricalTasksAndExcludesWithdrawnSelections() {
        val decisions = listOf(
            TripCatalogDecisionItem("trip", "known-required", TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem("trip", "known-required", TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem("trip", "known-not-required", TripCatalogStates.NOT_REQUIRED),
            TripCatalogDecisionItem("trip", "known-open", TripCatalogStates.UNREVIEWED),
            TripCatalogDecisionItem("trip", "removed-from-catalog", TripCatalogStates.REQUIRED),
        )
        val tasks = listOf(
            TripPreparationItem("catalog-1", "trip", "Needed", "A", true, "known-required"),
            TripPreparationItem("catalog-2", "trip", "Duplicate", "A", false, "known-required"),
            TripPreparationItem("not-required", "trip", "Skipped", "A", false, "known-not-required"),
            TripPreparationItem("stale", "trip", "Stale", "A", true, "removed-from-catalog"),
            TripPreparationItem("custom", "trip", "Custom", "A", false),
            TripPreparationItem("custom", "trip", "Custom duplicate", "A", true),
        )
        val summary = TripDashboardRules.preparationProgress(
            tasks,
            decisions,
            setOf("known-required", "known-not-required", "known-open"),
        )
        assertEquals(2, summary.completedTasks)
        assertEquals(3, summary.totalTasks)
    }

    @Test fun limitsNormalizeOnlyToSupportedChoices() {
        assertEquals(3, TripDashboardRules.visiblePlanningLimit(0))
        assertEquals(10, TripDashboardRules.visiblePlanningLimit(10))
        assertEquals(3, TripDashboardRules.visibleCompletedLimit(-4))
        assertEquals(0, TripDashboardRules.visibleCompletedLimit(0))
        assertEquals(-1, TripDashboardRules.visibleCompletedLimit(-1))
    }

    @Test fun zeroCompletedLimitHidesExistingHistoryButKeepsViewAllActionAvailable() {
        val history = listOf("recent", "older")
        val visible = TripDashboardRules.applyLimit(
            history, 0, false,
            TripDashboardSettings.COMPLETED_LIMITS,
            TripDashboardSettings.DEFAULT_COMPLETED_LIMIT,
        )
        assertEquals(emptyList<String>(), visible)
        assertEquals(false, history.isEmpty())
        assertEquals(true, TripDashboardRules.canShowAll(history.size, visible.size, showAll = false, limit = 0))
        assertEquals(false, TripDashboardRules.canShowAll(0, 0, showAll = false, limit = 0))
    }

    @Test fun showAllCanBeCollapsedAfterLimitChangesAndSettingsOptionsMergeAgainstLatestState() {
        val expandedVisible = TripDashboardRules.canShowLess(totalCount = 8, showAll = true, limit = 3)
        assertEquals(true, expandedVisible)
        val firstUpdate = TripDashboardSettings().withInfoOption("planning", "dates", false)
        val secondUpdate = firstUpdate.withInfoOption("planning", "participants", false)
        assertEquals(false, "dates" in secondUpdate.planningInfo)
        assertEquals(false, "participants" in secondUpdate.planningInfo)
        assertEquals(true, "countdown" in secondUpdate.planningInfo)
    }

    private fun trip(id: String, start: Long?, end: Long?) =
        TripItem(id, id, id, start, end, emptySet(), "")
}
