package com.majyd.casa.ui.trips

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.HouseholdGroup
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.Person
import com.majyd.casa.data.model.PersonDeletionResult
import com.majyd.casa.data.model.EconomyCategory
import com.majyd.casa.data.model.EconomyMonthlyBalance
import com.majyd.casa.data.model.EconomyMonthlyTarget
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomySettings
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.repository.EconomyRepository
import com.majyd.casa.data.repository.SettingsRepository
import com.majyd.casa.data.repository.TripRepository
import com.majyd.casa.test.TestComposeActivity
import com.majyd.casa.ui.theme.CasaTheme
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.concurrent.atomic.AtomicInteger

class TripsDashboardUiTest {
    @get:Rule val rule = createAndroidComposeRule<TestComposeActivity>()

    @Test
    fun emptyDashboardOmitsActiveSectionAndRendersAllThemes() {
        val fixture = launch(emptyList())
        rule.onNodeWithContentDescription("Nuevo viaje").assertIsDisplayed()
        rule.onNodeWithText("En curso").assertDoesNotExist()
        rule.onNodeWithText("En preparación").assertDoesNotExist()
        rule.onNodeWithText("Realizados").assertDoesNotExist()
        rule.onNodeWithText("Todavía no hay viajes.").assertIsDisplayed()

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                capture("via08r1-empty-${theme.name.lowercase()}-${if (dark) "dark" else "light"}")
            }
        }

        fixture.settings.updateForTest { it.copy(colorTheme = ColorTheme.GREEN, darkMode = false) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
        rule.onNodeWithText("Ajustes de viajes").assertExists()
        rule.onNodeWithText("En curso · siempre se muestran todos").assertExists()
        capture("via08r1-settings-green")
        rule.onAllNodesWithText("3").onFirst().performClick()
        rule.onNodeWithText("Todos").assertIsDisplayed()
        capture("via08r1-settings-limit-dropdown")
    }

    @Test
    fun travelCostsShowOnlyEffectiveMovementLedgerAndEuroTotal() {
        val today = LocalDate.now().toEpochDay()
        launch(listOf(trip("cost-trip", "Dublín", today + 3, today + 7)))

        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-detail-screen").assertExists()
        rule.onNodeWithTag("trip-costs-summary").performScrollTo().performClick()

        rule.onNodeWithTag("trip-costs-title").assertIsDisplayed()
        rule.onNodeWithText("Añadir gasto").assertIsDisplayed()
        rule.onNodeWithTag("trip-costs-total").assertIsDisplayed()
        rule.onNode(hasText("0,00", substring = true)).assertExists()
        rule.onNodeWithText("Resumen económico").assertDoesNotExist()
        rule.onNodeWithText("Servicios contratados").assertDoesNotExist()
        rule.onNodeWithText("Gastos adicionales").assertDoesNotExist()
        rule.onNodeWithText("Todavía no hay gastos registrados.").assertIsDisplayed()

        rule.onNodeWithText("Añadir gasto").performClick()
        rule.onNodeWithTag("trip-expense-concept").assertIsDisplayed()
        rule.onNodeWithTag("trip-expense-amount").assertIsDisplayed()
        rule.onNodeWithTag("trip-expense-date").assertIsDisplayed()
        rule.onNodeWithText("€").assertIsDisplayed()
        rule.onNodeWithText("Guardar").assertIsDisplayed()
        rule.onNodeWithText("Categoría").assertDoesNotExist()
        rule.onNodeWithText("EUR").assertDoesNotExist()
        rule.onNodeWithText("Registrar devolución").assertDoesNotExist()
    }

    @Test
    fun allActiveTripsStayVisibleAndCompletedZeroRetainsRealCountAndViewAll() {
        val today = LocalDate.now().toEpochDay()
        val trips = listOf(
            trip("active-one", "Active One", today, today + 2),
            trip("active-two", "Active Two", today - 1, today),
            trip("active-three", "Active Three", today - 2, today + 1),
            trip("planned", "Planned", null, null),
            trip("past-one", "Past One", today - 5, today - 3),
            trip("past-two", "Past Two", today - 8, today - 6),
        )
        val prefs = AppPreferences(tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(
            planningLimit = 1,
            planningInfo = emptySet(),
            inProgressInfo = emptySet(),
            completedLimit = 0,
            completedInfo = emptySet(),
        ))
        val fixture = launch(trips, prefs)

        rule.onNodeWithText("En curso").assertExists()
        rule.onNodeWithText("Active One").assertExists()
        rule.onNodeWithText("Active Two").assertExists()
        rule.onNodeWithText("Active Three").assertExists()
        rule.onNodeWithText("No hay viajes realizados.").assertDoesNotExist()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Ver todos los viajes realizados (2)"))
        rule.onNodeWithText("Ver todos los viajes realizados (2)").assertIsDisplayed()
        capture("via08r1-active-limits-disabled")
        rule.onNodeWithText("Ver todos los viajes realizados (2)").performClick()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Past One"))
        rule.onNodeWithText("Past One").assertIsDisplayed()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Past Two"))
        rule.onNodeWithText("Past Two").assertIsDisplayed()
        rule.onNodeWithText("Mostrar menos").assertExists()

        assert(fixture.repository.preparationObservations.isEmpty())
        assert(fixture.repository.decisionObservations.isEmpty())
        assert(fixture.repository.activityObservations.isEmpty())
    }

    @Test
    fun summaryIndicatorsObserveOnlyTheirRequiredRepositories() {
        val today = LocalDate.now().toEpochDay()
        val future = trip("observe-future", "Observation trip", today + 3, today + 5)
        val fixture = launch(listOf(future), AppPreferences(
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(
                planningInfo = emptySet(),
                inProgressInfo = emptySet(),
                completedInfo = emptySet(),
            ),
        ))

        assertTrue(fixture.repository.preparationObservations.isEmpty())
        assertTrue(fixture.repository.decisionObservations.isEmpty())
        assertTrue(fixture.repository.activityObservations.isEmpty())

        fixture.settings.updateForTest { it.copy(tripDashboard = it.tripDashboard.copy(planningInfo = setOf("review"))) }
        rule.waitForIdle()
        assertTrue(fixture.repository.preparationObservations.isEmpty())
        assertEquals(setOf(future.id), fixture.repository.decisionObservations)
        assertEquals(1, fixture.repository.decisionSubscriptions(future.id))

        fixture.settings.updateForTest { it.copy(tripDashboard = it.tripDashboard.copy(planningInfo = setOf("completed"))) }
        rule.waitForIdle()
        assertEquals(setOf(future.id), fixture.repository.preparationObservations)
        assertEquals(setOf(future.id), fixture.repository.decisionObservations)
        assertEquals(1, fixture.repository.preparationSubscriptions(future.id))
        assertEquals(1, fixture.repository.decisionSubscriptions(future.id))

        fixture.settings.updateForTest { it.copy(tripDashboard = it.tripDashboard.copy(planningInfo = setOf("review", "completed"))) }
        rule.waitForIdle()
        assertEquals(setOf(future.id), fixture.repository.preparationObservations)
        assertEquals(setOf(future.id), fixture.repository.decisionObservations)
        assertTrue(fixture.repository.activityObservations.isEmpty())
        assertEquals(1, fixture.repository.preparationSubscriptions(future.id))
        assertEquals(2, fixture.repository.decisionSubscriptions(future.id))
    }

    @Test
    fun travelMenusAreCapturedForAllThemeAndBrightnessCombinations() {
        val today = LocalDate.now().toEpochDay()
        val trips = listOf(
            trip("menu-active", "Active menu fixture", today, today + 2),
            trip("menu-future", "Future menu fixture", today + 5, today + 7),
            trip("menu-completed", "Completed menu fixture", today - 7, today - 5),
        )
        val initialPreferences = AppPreferences()
        var activeFixture by mutableStateOf(createFixture(trips, initialPreferences))
        rule.setContent {
            val fixture = activeFixture
            val currentPreferences by fixture.settings.preferences.collectAsState(initial = fixture.initialPreferences)
            key(fixture.id) {
                CasaTheme(currentPreferences.darkMode, currentPreferences.colorTheme) {
                    Surface(Modifier.testTag("via08-screen")) {
                        TripsScreen(preferences = currentPreferences, onBack = {}, viewModel = fixture.viewModel, timeSource = fixture.time)
                    }
                }
            }
        }
        rule.waitForIdle()

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                val preferences = AppPreferences(colorTheme = theme, darkMode = dark)
                activeFixture = createFixture(trips, preferences)
                rule.waitForIdle()
                rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
                rule.mainClock.advanceTimeBy(500)
                rule.onNodeWithText("Editar viaje").assertIsDisplayed()
                capture("via08r2-trip-menu-${theme.name.lowercase()}-${if (dark) "dark" else "light"}")

                activeFixture = createFixture(emptyList(), preferences)
                rule.waitForIdle()
                rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
                rule.onNodeWithText("Ajustes de viajes").assertIsDisplayed()
                rule.onNodeWithTag("via08-planning-limit").performClick()
                rule.onNodeWithText("Todos").assertIsDisplayed()
                rule.mainClock.advanceTimeBy(500)
                capture("via08r2-planning-menu-${theme.name.lowercase()}-${if (dark) "dark" else "light"}")

                activeFixture = createFixture(emptyList(), preferences)
                rule.waitForIdle()
                rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
                rule.onNodeWithText("Ajustes de viajes").assertIsDisplayed()
                rule.onNodeWithTag("via08-settings-list").performScrollToNode(hasText("Realizados"))
                rule.onNodeWithTag("via08-completed-limit").performClick()
                rule.onNodeWithText("Todos").assertIsDisplayed()
                rule.mainClock.advanceTimeBy(500)
                capture("via08r2-completed-menu-${theme.name.lowercase()}-${if (dark) "dark" else "light"}")
            }
        }
    }

    @Test
    fun datedTripsRenderAcrossThemesAndReclassifyFromRepositoryUpdates() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("active-fixture", "Viaje activo", today - 1, today + 2)
        val planned = trip("planned-fixture", "Viaje futuro", today + 4, today + 6)
        val completed = trip("completed-fixture", "Viaje realizado", today - 8, today - 5)
        val fixture = launch(listOf(active, planned, completed))
        val required = com.majyd.casa.data.model.TripCatalog.entries[0]
        val notRequired = com.majyd.casa.data.model.TripCatalog.entries[1]
        fixture.repository.setDecisions(planned.id, listOf(
            TripCatalogDecisionItem(planned.id, required.id, com.majyd.casa.data.model.TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem(planned.id, notRequired.id, com.majyd.casa.data.model.TripCatalogStates.NOT_REQUIRED),
        ))
        fixture.repository.setPreparation(planned.id, listOf(
            TripPreparationItem("required-task", planned.id, required.name, required.category, true, required.id),
            TripPreparationItem("custom-task", planned.id, "Preparativo personalizado", "Personalizado", false),
        ))
        rule.waitForIdle()

        rule.onNodeWithText("En curso").assertExists()
        rule.onNodeWithText("Viaje activo").assertExists()
        rule.onNodeWithText("Viaje futuro").assertExists()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Viaje realizado"))
        rule.onNodeWithText("Viaje realizado").assertExists()
        rule.onNodeWithText("Preparativos completados: 1/2").assertExists()

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                val mode = if (dark) "dark" else "light"
                rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Viaje activo"))
                capture("via08r1-fixtures-${theme.name.lowercase()}-$mode-active")
                rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Viaje futuro"))
                capture("via08r1-fixtures-${theme.name.lowercase()}-$mode-planning")
                rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Viaje realizado"))
                capture("via08r1-fixtures-${theme.name.lowercase()}-$mode-completed")
            }
        }

        fixture.repository.trips.value = listOf(
            trip("active-fixture", "Viaje activo", today, today),
            planned,
        )
        rule.waitForIdle()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("En curso"))
        rule.onNodeWithText("En curso").assertExists()
        rule.onNodeWithText("Viaje activo").assertExists()

        fixture.repository.trips.value = listOf(
            trip("active-fixture", "Viaje finalizado", today - 2, today - 1),
            planned,
        )
        rule.waitForIdle()
        rule.onNodeWithText("En curso").assertDoesNotExist()
        rule.onNodeWithText("Viaje finalizado").assertExists()
        rule.onNodeWithText("No hay viajes realizados.").assertDoesNotExist()
    }

    @Test
    fun nextActivityCardUsesRealScheduleAndNavigatesToItsItinerary() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("active", "Active trip", today - 1, today + 2)
        val fixture = launch(listOf(active), AppPreferences(
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(
                planningInfo = emptySet(),
                inProgressInfo = setOf("nextActivity"),
                completedInfo = emptySet(),
            ),
            tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(showNextActivityCard = true),
        ))
        val futureActivity = TripActivityItem(
            id = "real-activity",
            tripId = active.id,
            dayIndex = 2,
            startMinutes = 60,
            title = "Visita del itinerario",
            type = "CULTURAL_VISIT",
            location = "Museo",
            dateEpochDay = today + 1,
            endMinutes = 120,
            durationMinutes = 60,
        )
        fixture.repository.activities(active.id).value = listOf(futureActivity)

        rule.onNodeWithText("Próxima actividad").assertExists()
        capture("via08r1-next-activity-green")
        rule.onNodeWithText("Visita del itinerario").performClick()
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
    }

    @Test
    fun tappingNextActivityCardOpensItsActivityDetails() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 0), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("active-card-navigation", "Active trip", today - 1, today + 2)
        val fixture = launch(listOf(active), AppPreferences(
            tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(showNextActivityCard = true),
        ), initialTime = now)
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("tomorrow-activity", active.id, 2, 11 * 60, "Visita de mañana", "CULTURAL_VISIT", "Museo", today + 1),
        )
        rule.waitForIdle()
        rule.onNodeWithText("Active trip").performClick()
        rule.onNodeWithTag("trip-next-activity-card").performScrollTo().performClick()
        rule.onNodeWithTag("trip-activity-details").assertIsDisplayed()
        rule.onNodeWithText("Visita de mañana").assertIsDisplayed()
    }

    @Test
    fun tappingTodaySummaryOpensFullItinerary() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("today-summary", "Active trip", today - 1, today + 1)
        val fixture = launch(listOf(active))
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("yesterday", active.id, 0, 9 * 60, "Actividad de ayer", "OTHER", "", today - 1),
            TripActivityItem("today", active.id, 1, 11 * 60, "Actividad de hoy", "OTHER", "", today),
        )
        rule.onNodeWithText("Active trip").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo().performTouchInput {
            click(Offset(width / 2f, 8f))
        }
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
        rule.onNodeWithText("Actividad de hoy").assertIsDisplayed()
        rule.onNodeWithText("Actividad de ayer").assertDoesNotExist()
    }

    @Test
    fun activityEditorIsAFullScreenAndSavesOnceIntoTheSelectedDay() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("activity-editor", "Active trip", today - 1, today + 1)
        val fixture = launch(listOf(active))
        val existing = TripActivityItem("today-item", active.id, 1, 10 * 60, "Actividad existente", "OTHER", "", today)
        fixture.repository.activities(active.id).value = listOf(existing)

        rule.onNodeWithText("Active trip").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo().performTouchInput {
            click(Offset(width / 2f, 8f))
        }
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
        rule.onNodeWithTag("itinerary-add-activity").performScrollTo().performClick()
        rule.onNodeWithTag("trip-activity-editor").assertIsDisplayed()
        rule.onNodeWithTag("trip-activity-title").performTextInput("Actividad añadida")
        rule.onNodeWithTag("trip-activity-save").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Actividad añadida").assertIsDisplayed()
        assertEquals(2, fixture.repository.activities(active.id).value.size)
        assertTrue(fixture.repository.activities(active.id).value.any { it.title == "Actividad añadida" && it.dateEpochDay == today && it.dayIndex == 1 })
    }

    @Test
    fun activityTimeFieldsCanBeReplacedAndPersistTheExactEnteredMinutes() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("activity-time-edit", "Active trip", today, today + 1)
        val fixture = launch(listOf(active))
        rule.onNodeWithText("Active trip").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo().performClick()
        rule.onNodeWithTag("itinerary-add-activity").performScrollTo().performClick()
        rule.onNodeWithTag("trip-activity-title").performTextInput("Prueba de hora")
        rule.onNodeWithTag("activity-inicio-hour").performTextInput("09")
        rule.onNodeWithTag("activity-inicio-minute").performTextInput("35")
        rule.onNodeWithTag("activity-fin-hour").performTextInput("17")
        rule.onNodeWithTag("activity-fin-minute").performTextInput("45")
        rule.onNodeWithTag("activity-inicio-hour").performTextClearance()
        rule.onNodeWithTag("activity-inicio-hour").performTextInput("08")
        rule.onNodeWithTag("activity-inicio-minute").performTextClearance()
        rule.onNodeWithTag("activity-inicio-minute").performTextInput("05")
        rule.onNodeWithTag("trip-activity-save").performClick()
        rule.waitForIdle()

        val saved = fixture.repository.activities(active.id).value.single { it.title == "Prueba de hora" }
        assertEquals(8 * 60 + 5, saved.startMinutes)
        assertEquals(17 * 60 + 45, saved.endMinutes)
    }

    @Test
    fun activityEditorAndDatePickerFollowAllThemeVariants() {
        val today = LocalDate.now().toEpochDay()
        val active = trip("activity-theme", "Theme activity trip", today, today + 3)
        val fixture = launch(listOf(active))
        rule.onNodeWithText("Theme activity trip").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo().performClick()
        rule.onNodeWithTag("itinerary-add-activity").performScrollTo().performClick()
        rule.onNodeWithTag("trip-activity-editor").assertIsDisplayed()

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                rule.onNodeWithTag("trip-activity-title").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("trip-activity-type-selector").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("activity-inicio-hour").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("activity-inicio-minute").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("activity-fin-hour").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("activity-fin-minute").performScrollTo().assertIsDisplayed()
                rule.onNodeWithText("Ubicación").performScrollTo().assertIsDisplayed()
                rule.onNodeWithContentDescription("Elegir ubicación en mapa").assertIsDisplayed()
                rule.onNodeWithText("Descripción o notas").performScrollTo().assertIsDisplayed()
                rule.onNodeWithTag("trip-activity-save").assertIsDisplayed()

                rule.onNodeWithTag("trip-activity-type-selector").performScrollTo().performClick()
                rule.onAllNodesWithText("Vuelo").onLast().assertIsDisplayed()
                rule.onAllNodesWithText("Vuelo").onLast().performClick()

                rule.onNodeWithTag("trip-activity-date").performScrollTo().performClick()
                rule.onNodeWithTag("domestic-date-picker-dialog").assertIsDisplayed()
                rule.onNodeWithTag("domestic-date-picker-calendar").assertIsDisplayed()
                rule.onNodeWithText("Cancelar").performClick()
            }
        }
    }

    @Test
    fun explicitItineraryDayRemainsSelectedWhenSharedClockAdvances() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.NOON, ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("manual-day-selection", "Active trip", today - 1, today + 2)
        val fixture = launch(listOf(active), initialTime = now)
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("first-day", active.id, 0, 9 * 60, "Actividad del primer día", "OTHER", "", today - 1),
            TripActivityItem("current-day", active.id, 1, 13 * 60, "Actividad del día actual", "OTHER", "", today),
        )

        rule.onNodeWithText("Active trip").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo().performTouchInput {
            click(Offset(width / 2f, 8f))
        }
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
        rule.onNodeWithText("Actividad del día actual").assertIsDisplayed()
        rule.onNodeWithTag("itinerary-day-0").performClick()
        rule.onNodeWithText("Actividad del primer día").assertIsDisplayed()

        rule.runOnIdle { fixture.time.value = now.plusDays(1) }
        rule.waitForIdle()
        rule.onNodeWithText("Actividad del primer día").assertIsDisplayed()
        rule.onNodeWithText("Actividad del día actual").assertDoesNotExist()
    }

    @Test
    fun activeTripItineraryShortcutFromListOpensToday() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 0), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("list-itinerary-today", "Active trip", today - 1, today + 2)
        val fixture = launch(listOf(active), AppPreferences(
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(
                planningInfo = emptySet(),
                inProgressInfo = setOf("nextActivity"),
                completedInfo = emptySet(),
            ),
        ), initialTime = now)
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("yesterday", active.id, 0, 9 * 60, "Ayer desde resumen", "OTHER", "", today - 1),
            TripActivityItem("today", active.id, 1, 11 * 60, "Hoy desde resumen", "OTHER", "", today),
        )

        rule.onNodeWithText("Hoy desde resumen").performClick()
        rule.onNodeWithText("Hoy desde resumen").assertIsDisplayed()
        rule.onNodeWithText("Ayer desde resumen").assertDoesNotExist()
    }

    @Test
    fun changingOnlyTripEndDateRefreshesActivityDaySummaryWithoutDeletingActivities() {
        val today = LocalDate.now().toEpochDay()
        val planned = trip("return-date-refresh", "Planned trip", today + 2, today + 4)
        val fixture = launch(listOf(planned))
        val activity = TripActivityItem(
            "last-day-activity", planned.id, 2, 12 * 60, "Actividad del último día", "OTHER", "", today + 4,
        )
        fixture.repository.activities(planned.id).value = listOf(activity)
        rule.onNodeWithText("Planned trip").performClick()

        rule.onNodeWithText("3 días · 1 con actividades").assertExists()
        assertDayDescriptionContains(today + 4, "con actividades")
        rule.runOnIdle { fixture.repository.trips.value = listOf(planned.copy(endDate = today + 3)) }
        rule.waitForIdle()
        rule.onNodeWithText("2 días · 0 con actividades").assertExists()
        assertDayDescriptionContains(today + 3, "sin actividades")
        rule.onNodeWithTag("trip-day-${today + 4}").assertDoesNotExist()
        assertEquals(listOf(activity), fixture.repository.activities(planned.id).value)

        rule.runOnIdle { fixture.repository.trips.value = listOf(planned.copy(endDate = today + 4)) }
        rule.waitForIdle()
        rule.onNodeWithText("3 días · 1 con actividades").assertExists()
        assertDayDescriptionContains(today + 4, "con actividades")
        assertEquals(listOf(activity), fixture.repository.activities(planned.id).value)
    }

    @Test
    fun itineraryDayResolutionHandlesInvalidAndIncompleteDateRanges() {
        val today = LocalDate.now().toEpochDay()
        assertEquals(0, itineraryDayIndexFor(trip("undated", "Undated", null, null), null, today))
        assertEquals(0, itineraryDayIndexFor(trip("partial", "Partial", today, null), 4, today))
        assertEquals(0, itineraryDayIndexFor(trip("invalid", "Invalid", today + 2, today), 1, today))
        assertEquals(1, itineraryDayIndexFor(trip("active", "Active", today - 1, today + 1), null, today))
        val future = trip("future", "Future", today + 2, today + 4)
        assertEquals(0, itineraryDayIndexFor(future, null, today))
        assertEquals(1, itineraryDayIndexFor(future, 1, today))
        assertEquals(0, itineraryDayIndexFor(future, 20, today))
        assertEquals(0, itineraryDayIndexFor(trip("completed", "Completed", today - 4, today - 2), null, today))
        val boundedTrip = trip("bounded", "Bounded", today - 1, today + 1)
        assertEquals(2, activityDayIndex(boundedTrip, TripActivityItem("valid", boundedTrip.id, 0, null, "Valid", "OTHER", "", today + 1)))
        assertEquals(null, activityDayIndex(boundedTrip, TripActivityItem("invalid", boundedTrip.id, 0, null, "Invalid", "OTHER", "", today - 2)))
    }

    @Test
    fun sharedTestClockRefreshesActivityAndTripStateAtBoundaries() {
        val now = LocalDate.now().atTime(8, 0).atZone(ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("clock-trip", "Clock trip", today, today + 1)
        val fixture = launch(listOf(active), AppPreferences(
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(
                planningInfo = emptySet(),
                inProgressInfo = setOf("day", "nextActivity"),
                completedInfo = emptySet(),
            ),
            tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(
                showCurrentActivityCard = true,
                showNextActivityCard = true,
            ),
        ), initialTime = now)
        val activityStart = now.hour * 60 + now.minute + 1
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("clock-activity", active.id, 0, activityStart, "Clock event", "OTHER", "", today, activityStart + 1, 1),
        )

        fixture.time.value = now.plusMinutes(0)
        rule.onNodeWithText("Próxima actividad").assertIsDisplayed()
        fixture.time.value = now.plusMinutes(1)
        rule.waitForIdle()
        rule.onNodeWithText("Actividad actual").assertIsDisplayed()
        fixture.time.value = now.plusMinutes(2)
        rule.waitForIdle()
        rule.onNodeWithTag("trip-current-activity-card").assertDoesNotExist()
        rule.onNodeWithTag("trip-next-activity-card").assertDoesNotExist()

        fixture.time.value = now.plusDays(1)
        rule.waitForIdle()
        rule.onNodeWithText("Día 2 de 2").assertIsDisplayed()
        fixture.time.value = now.plusDays(2)
        rule.waitForIdle()
        rule.onNodeWithText("En curso").assertDoesNotExist()
        rule.onNodeWithText("Clock trip").assertExists()
        rule.onNodeWithText("No hay viajes realizados.").assertDoesNotExist()
    }

    @Test
    fun tripCardMenuAndDeleteConfirmationRemainAccessible() {
        val today = LocalDate.now().toEpochDay()
        launch(listOf(trip("menu-trip", "Viaje menú", today, today + 1)))
        rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
        rule.onNodeWithText("Editar viaje").assertIsDisplayed()
        rule.onNodeWithText("Eliminar viaje").assertIsDisplayed()
        capture("via08r1-trip-context-menu")
        rule.onNodeWithText("Eliminar viaje").performClick()
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithText("Viaje menú").assertExists()
    }

    @Test
    fun changingPlanningLimitAfterShowAllReappliesTheSelectedLimit() {
        val today = LocalDate.now().toEpochDay()
        val trips = (1..4).map { index ->
            trip("planning-$index", "Planning $index", today + index, today + index + 1)
        }
        launch(trips, AppPreferences(
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(planningLimit = 1),
        ))
        rule.onNodeWithText("Ver todos los viajes en preparación (4)").performClick()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Planning 4"))
        rule.onNodeWithText("Planning 4").assertExists()

        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Viajes"))
        rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
        rule.onAllNodesWithText("1").onFirst().performClick()
        rule.onAllNodesWithText("2").onLast().performClick()
        rule.onNodeWithContentDescription("Volver").performClick()

        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Ver todos los viajes en preparación (4)"))
        rule.onNodeWithText("Ver todos los viajes en preparación (4)").assertExists()
        rule.onNodeWithTag("via08-trip-list").performScrollToNode(hasText("Planning 2"))
        rule.onNodeWithText("Planning 2").assertExists()
        rule.onNodeWithText("Planning 3").assertDoesNotExist()
    }

    @Test
    fun createEditCancelDeleteAndConfirmUseOnlyIsolatedTripData() {
        val fixture = launch(emptyList())

        rule.onNodeWithContentDescription("Nuevo viaje").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Roma")
        rule.onNodeWithText("Crear viaje").performClick()
        rule.waitUntil(5_000) { fixture.repository.trips.value.any { it.destination == "Roma" } }
        val created = fixture.repository.trips.value.single()
        rule.onNodeWithText("Roma").assertExists()

        rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
        rule.onNodeWithText("Editar viaje").performClick()
        rule.onNode(hasSetTextAction()).performTextClearance()
        rule.onNode(hasSetTextAction()).performTextInput("Roma revisada")
        rule.onNodeWithText("Guardar cambios").performClick()
        rule.waitUntil(5_000) { fixture.repository.trips.value.singleOrNull()?.destination == "Roma revisada" }

        rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
        rule.onNodeWithText("Eliminar viaje").performClick()
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithText("Roma revisada").assertExists()

        rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
        rule.onNodeWithText("Eliminar viaje").performClick()
        rule.onNodeWithText("Eliminar").performClick()
        rule.waitUntil(5_000) { fixture.repository.trips.value.isEmpty() }
        assertTrue(fixture.repository.trips.value.none { it.id == created.id })
    }

    @Test
    fun staleTripEditKeepsLocalChangesAndReloadsUntouchedRemoteFields() {
        val today = LocalDate.now().toEpochDay()
        val initial = trip("conflict-trip", "Destino original", today + 1, today + 3).copy(version = 1L)
        val fixture = launch(listOf(initial))

        rule.onAllNodesWithContentDescription("Opciones del viaje").onFirst().performClick()
        rule.onNodeWithText("Editar viaje").performClick()
        rule.onNode(hasSetTextAction()).performTextClearance()
        rule.onNode(hasSetTextAction()).performTextInput("Destino editado localmente")

        val remote = initial.copy(destination = "Destino remoto", startDate = today + 4, endDate = today + 9, version = 2L)
        rule.runOnIdle { fixture.repository.trips.value = listOf(remote) }
        rule.onNodeWithText("Guardar cambios").performClick()
        rule.onNodeWithText("El viaje cambió en otro dispositivo").assertIsDisplayed()
        rule.onNodeWithText("Recargar y conservar cambios").performClick()

        rule.onNodeWithText("Destino editado localmente").assertIsDisplayed()
        rule.onNodeWithText("Duración: 6 días").assertIsDisplayed()
        rule.onNodeWithText("Guardar cambios").performClick()
        rule.waitUntil(5_000) {
            fixture.repository.trips.value.singleOrNull()?.let {
                it.destination == "Destino editado localmente" && it.startDate == today + 4 && it.endDate == today + 9 && it.version == 3L
            } == true
        }
    }

    @Test
    fun newTripEditorRemainsReadableAcrossAllThemeBrightnessCombinations() {
        val fixture = launch(emptyList())
        rule.onNodeWithContentDescription("Nuevo viaje").performClick()
        rule.onNodeWithText("Destino").assertExists()
        rule.onNodeWithText("Carátula del viaje").assertExists()
        rule.onNodeWithText("Fechas del viaje").assertExists()
        rule.onNodeWithText("Crear viaje").assertIsDisplayed()

        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                rule.onNodeWithText("Destino").assertIsDisplayed()
                rule.onNodeWithText("Carátula del viaje").assertIsDisplayed()
                rule.onNodeWithText("Crear viaje").assertIsDisplayed()
                capture("via07r6-editor-${theme.name.lowercase()}-${if (dark) "dark" else "light"}")
            }
        }
    }

    @Test
    fun editorFormAndNavigationSurviveComposeStateRestoration() {
        val fixture = createFixture(emptyList())
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent {
            val currentPreferences by fixture.settings.preferences.collectAsState(initial = fixture.initialPreferences)
            CasaTheme(currentPreferences.darkMode, currentPreferences.colorTheme) {
                Surface(Modifier.testTag("via08-screen")) {
                    TripsScreen(preferences = currentPreferences, onBack = {}, viewModel = fixture.viewModel, timeSource = fixture.time)
                }
            }
        }

        rule.onNodeWithContentDescription("Nuevo viaje").performClick()
        val destination = rule.onNode(hasSetTextAction())
        destination.performTextInput("Praga de prueba")
        rule.onNodeWithText("Crear viaje").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        rule.onNodeWithText("Nuevo viaje").assertIsDisplayed()
        rule.onNodeWithText("Praga de prueba").assertIsDisplayed()
        rule.onNodeWithText("Carátula del viaje").assertIsDisplayed()
        rule.onNodeWithText("Crear viaje").assertIsDisplayed()
    }

    @Test
    fun rapidSettingsCheckboxChangesAreRetained() {
        val fixture = launch(emptyList())
        rule.onNodeWithContentDescription("Ajustes de viajes").performClick()
        val checkboxes = rule.onAllNodes(isToggleable())
        checkboxes.get(2).performClick()
        rule.onAllNodes(isToggleable()).get(3).performClick()
        rule.waitUntil(5_000) {
            "duration" in fixture.settings.preferencesValue().tripDashboard.planningInfo &&
                "countdown" !in fixture.settings.preferencesValue().tripDashboard.planningInfo
        }
        assertTrue("review" in fixture.settings.preferencesValue().tripDashboard.planningInfo)
    }

    @Test
    fun longDestinationRemainsReadableOnNarrowLargeFontWindow() {
        val destination = "Costa norte de Islandia, peninsula de Snaefellsnes y alrededores"
        val today = LocalDate.now().toEpochDay()
        launch(listOf(trip("long-destination", destination, today + 5, today + 8)))

        rule.onNodeWithText(destination).assertIsDisplayed()
        capture("via08r2-narrow-large-font-long-destination")
    }

    @Test
    fun planningTripDetailShowsRealProgressAndNavigatesToExistingSections() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 0), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val planned = trip("detail-planning", "Dublín", today + 4, today + 6)
            .copy(participantIds = setOf("person-1"), notes = "Confirmar el horario de llegada.")
        val fixture = launch(listOf(planned), initialTime = now)
        val required = TripCatalog.entries[0]
        val notRequired = TripCatalog.entries[1]
        fixture.repository.setDecisions(planned.id, listOf(
            TripCatalogDecisionItem(planned.id, required.id, com.majyd.casa.data.model.TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem(planned.id, notRequired.id, com.majyd.casa.data.model.TripCatalogStates.NOT_REQUIRED),
        ))
        fixture.repository.setPreparation(planned.id, listOf(
            TripPreparationItem("prep-open", planned.id, required.name, required.category, completed = false, catalogId = required.id),
            TripPreparationItem("prep-done", planned.id, "Revisar ruta", "Personalizado", completed = true),
        ))
        rule.waitForIdle()

        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-detail-screen").assertExists()
        rule.onNodeWithText("Comienza tu viaje en").assertIsDisplayed()
        rule.onNodeWithText("Preparativos completados: 1/2").assertIsDisplayed()
        rule.onNodeWithText("Próximo preparativo", substring = true).assertDoesNotExist()
        capture("via09-detail-planning-green-light")

        rule.onNodeWithTag("trip-information-summary").performClick()
        rule.onNodeWithTag("trip-information-screen").assertExists()
        rule.onNodeWithText("Confirmar el horario de llegada.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Volver a la ficha del viaje").performClick()
        rule.onNodeWithTag("trip-detail-screen").assertExists()

        rule.onNodeWithTag("trip-itinerary-summary").performScrollTo().performClick()
        rule.onNodeWithText("No hay actividades planificadas para este día.").assertIsDisplayed()
    }

    @Test
    fun preparationEditorHasScrollableThemedHeaderCardsAndNoDuplicateNavigationBar() {
        val today = LocalDate.now().toEpochDay()
        val planned = trip("via10-form", "Dublín", today + 5, today + 8)
        launch(listOf(planned))
        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-preparation-summary").performScrollTo().performClick()
        rule.onNodeWithText("Nuevo preparativo").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("via10-preparation-editor").assertExists()
        rule.onNodeWithText("Nuevo preparativo").assertIsDisplayed()
        rule.onNodeWithText("Dublín").assertIsDisplayed()
        rule.onNodeWithText("Datos del preparativo").assertIsDisplayed()
        rule.onNodeWithText("Responsabilidad y fecha").assertIsDisplayed()
        rule.onNodeWithText("Notas").assertIsDisplayed()
        rule.onNodeWithContentDescription("Volver").assertDoesNotExist()
        capture("via10-r1-preparation-form-green-light")

        rule.onNodeWithTag("via10-preparation-editor").performScrollToNode(hasText("Guardar"))
        rule.onNodeWithText("Guardar").assertIsDisplayed()
        rule.onNodeWithText("Cancelar").assertIsDisplayed()
    }

    @Test
    fun catalogStartsCollapsedAndSelectingRowPersistsARequiredDecision() {
        val trip = trip("via10-bulk", "Dublín", LocalDate.now().toEpochDay() + 5, LocalDate.now().toEpochDay() + 8)
        val category = TripCatalog.categories.first()
        val firstEntry = category.entries[0]
        val fixture = launch(listOf(trip))
        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-preparation-summary").performScrollTo().performClick()
        rule.onNodeWithText("Consultar y seleccionar preparativos").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(firstEntry.name).assertDoesNotExist()
        rule.onNodeWithText(category.name).performClick()
        rule.onNodeWithText(category.subcategories.first().name!!).performClick()
        rule.onNodeWithText(firstEntry.name).performClick()
        rule.waitForIdle()
        assertEquals(com.majyd.casa.data.model.TripCatalogStates.REQUIRED, fixture.repository.catalogDecisions(trip.id).value.single().state)
        assertEquals(firstEntry.id, fixture.repository.catalogDecisions(trip.id).value.single().catalogId)
        assertTrue(fixture.repository.preparation(trip.id).value.isEmpty())
    }

    @Test
    fun activeTripDetailUsesSharedClockAndShowsChronologicalTodayTimeline() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 15), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("detail-active", "Reikiavik", today - 1, today + 2)
        val fixture = launch(listOf(active), AppPreferences(
            tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(showCurrentActivityCard = true),
        ), initialTime = now)
        val longTitle = "Recorrido guiado por el centro histórico y sus edificios principales"
        val longNotes = "La entrada está en la plaza norte; comprobar el acceso y llevar la reserva descargada."
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("activity-past", active.id, 1, 8 * 60, "Desayuno", "RESTAURANT", "", today, 9 * 60, 60),
            TripActivityItem("activity-current", active.id, 1, 10 * 60, longTitle, "CULTURAL_VISIT", "Austurvöllur, Reikiavik", today, 11 * 60, 60, longNotes),
            TripActivityItem("activity-untimed", active.id, 1, null, "Paseo libre", "WALK", "", today),
            TripActivityItem("activity-tomorrow", active.id, 2, 9 * 60, "Museo", "CULTURAL_VISIT", "", today + 1, 10 * 60, 60),
        )
        rule.waitForIdle()
        rule.onNodeWithText("Reikiavik").performClick()
        rule.onNodeWithText("Día 2 de 4").assertIsDisplayed()
        rule.onNodeWithText("Actividad actual").assertIsDisplayed()
        rule.onAllNodesWithText(longTitle).assertCountEquals(2)
        rule.onNodeWithTag("trip-today-card").performScrollTo()
        rule.onNodeWithText("08:00", substring = true).assertExists()
        rule.onAllNodesWithText("10:00", substring = true).assertCountEquals(2)
        rule.onNodeWithTag("trip-detail-screen").performScrollToNode(hasText("Sin horario definido"))
        rule.onNodeWithText("Sin horario definido").assertIsDisplayed()
        rule.onNodeWithText("Sin hora").assertDoesNotExist()
        rule.onNodeWithText(longNotes, substring = true).assertExists()
        capture("via09-detail-active-timeline-long-description")

        rule.onNodeWithTag("trip-today-card").performTouchInput {
            click(Offset(width / 2f, 8f))
        }
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
        rule.onNodeWithTag("itinerary-day-1").assertIsDisplayed()
    }

    @Test
    fun inProgressPreferencesTakeEffectAndKeepNavigationAvailableWhenHidden() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.NOON, ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("via14-settings", "Viaje activo", today, today + 1)
        val initialPreferences = AppPreferences(
            hideEconomyOnHome = true,
            tripDashboard = com.majyd.casa.data.model.TripDashboardSettings(planningLimit = 1),
        )
        val fixture = launch(listOf(active), initialPreferences, initialTime = now)
        rule.onNodeWithText("Viaje activo").performClick()
        rule.onNodeWithTag("trip-current-activity-card").assertDoesNotExist()
        rule.onNodeWithTag("trip-next-activity-card").assertDoesNotExist()

        rule.onNodeWithContentDescription("Configuración de viajes en curso").performClick()
        rule.onNodeWithText("Configuración").assertIsDisplayed()
        for (theme in ColorTheme.entries) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                rule.onNodeWithText("Viajes en curso").assertIsDisplayed()
                rule.onNodeWithTag("trip-settings-Mostrar día actual del viaje").assertIsDisplayed()
                rule.onNodeWithTag("trip-settings-Mostrar casillas de actividad realizada").performScrollTo().assertIsDisplayed()
                rule.onNodeWithText("Restablecer configuración").performScrollTo().assertIsDisplayed()
            }
        }
        fixture.settings.updateForTest { it.copy(colorTheme = ColorTheme.GREEN, darkMode = false) }
        rule.waitForIdle()
        rule.onNodeWithTag("trip-settings-Mostrar barra de progreso de días").performClick()
        rule.onNodeWithTag("trip-settings-Mostrar días restantes").performClick()
        rule.onNodeWithTag("trip-settings-Mostrar día actual del viaje").performClick()
        rule.onNodeWithText("Navegación").assertDoesNotExist()
        rule.onNodeWithTag("trip-settings-Preparación").assertDoesNotExist()
        rule.onNodeWithTag("trip-settings-Equipaje").assertDoesNotExist()
        rule.onNodeWithContentDescription("Volver").performClick()

        rule.onNodeWithContentDescription("Progreso temporal del viaje: día 1 de 2").assertExists()
        rule.onNodeWithText("Quedan 2 días de viaje").assertExists()
        rule.onNodeWithText("Día 1 de 2").assertDoesNotExist()
        rule.onNodeWithTag("trip-full-itinerary-access").assertDoesNotExist()
        rule.onNodeWithTag("trip-quick-access-panel").assertDoesNotExist()

        rule.onNodeWithContentDescription("Configuración de viajes en curso").performClick()
        rule.onNodeWithText("Mostrar acceso al itinerario completo").assertDoesNotExist()
        rule.onNodeWithText("Mostrar panel de accesos rápidos").assertDoesNotExist()
        rule.onNodeWithContentDescription("Volver").performClick()
        rule.onNodeWithTag("trip-quick-access-panel").assertDoesNotExist()

        rule.onNodeWithContentDescription("Opciones del viaje").performClick()
        rule.onNodeWithText("Preparación").assertIsDisplayed()
        rule.onNodeWithText("Equipaje").assertIsDisplayed()
        rule.onNodeWithText("Itinerario").assertIsDisplayed()
        rule.onNodeWithText("Información").assertIsDisplayed()
        rule.onNodeWithText("Información").performClick()
        rule.onNodeWithContentDescription("Volver a la ficha del viaje").performClick()

        rule.onNodeWithContentDescription("Configuración de viajes en curso").performClick()
        rule.onNodeWithText("Restablecer configuración").performScrollTo().performClick()
        rule.waitUntil(5_000) {
            fixture.settings.preferencesValue().tripInProgressPresentation == com.majyd.casa.data.model.TripInProgressPresentationSettings()
        }
        assertEquals(initialPreferences.tripDashboard, fixture.settings.preferencesValue().tripDashboard)
        assertTrue(fixture.settings.preferencesValue().hideEconomyOnHome)
        rule.onNodeWithContentDescription("Volver").performClick()
        rule.onNodeWithContentDescription("Progreso temporal del viaje: día 1 de 2").assertDoesNotExist()
        rule.onNodeWithText("Día 1 de 2").assertExists()
        rule.onNodeWithTag("trip-full-itinerary-access").assertDoesNotExist()
    }

    @Test
    fun hiddenCompletionCheckboxCanStillMarkActivityAndUpdateCounterAndHighlight() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 0), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("via14-completion", "Viaje activo", today, today)
        val fixture = launch(listOf(active), AppPreferences(
            tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(
                showCompletionCheckboxes = false,
                showActivityCompletionCount = true,
            ),
        ), initialTime = now)
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("activity-now", active.id, 0, 9 * 60, "Actividad activa", "OTHER", "", today, 11 * 60, 120),
            TripActivityItem("activity-next", active.id, 0, 12 * 60, "Actividad siguiente", "OTHER", "", today, 13 * 60, 60),
        )
        rule.onNodeWithText("Viaje activo").performClick()
        rule.onNodeWithText("0 de 2 realizadas").assertIsDisplayed()
        rule.onNodeWithTag("trip-activity-completion-activity-now").assertDoesNotExist()
        rule.onNodeWithContentDescription("Actividad actual").assertExists()
        rule.onNodeWithContentDescription("Acciones de Actividad activa").performClick()
        rule.onNodeWithText("Marcar como realizada").performClick()
        rule.waitForIdle()

        assertTrue(fixture.repository.activities(active.id).value.first { it.id == "activity-now" }.completed)
        rule.onNodeWithText("1 de 2 realizadas").assertIsDisplayed()
        rule.onNodeWithContentDescription("Próxima actividad").assertExists()
    }

    @Test
    fun completedTripDetailOmitsCountdownAndTemporalProgressButKeepsManagementSections() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.NOON, ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val completed = trip("detail-completed", "Lisboa", today - 8, today - 5)
        launch(listOf(completed), initialTime = now)
        rule.onNodeWithText("Lisboa").performClick()
        rule.onNodeWithText("Viaje realizado").assertIsDisplayed()
        rule.onNodeWithTag("trip-countdown-card").assertDoesNotExist()
        rule.onNodeWithTag("trip-today-card").assertDoesNotExist()
        rule.onNodeWithTag("trip-itinerary-summary").assertExists()
        rule.onNodeWithTag("trip-information-summary").assertExists()
        rule.onNodeWithTag("trip-preparation-summary").assertExists()
        capture("via09-detail-completed-green-light")
    }

    @Test
    fun tripWithoutDatesActivitiesParticipantsOrNotesShowsOnlyAvailableInformation() {
        launch(listOf(trip("detail-undated", "Viaje abierto", null, null)))
        rule.onNodeWithText("Viaje abierto").performClick()
        rule.onNodeWithTag("trip-countdown-card").assertDoesNotExist()
        rule.onNodeWithTag("trip-itinerary-summary").assertIsDisplayed()
        rule.onNodeWithText("El itinerario se puede consultar aunque todavía no haya fechas asignadas.").assertExists()
        rule.onNodeWithTag("trip-information-summary").performClick()
        rule.onNodeWithText("Aún no hay información para este viaje.").assertExists()
        rule.onNodeWithText("Participantes").assertDoesNotExist()
    }

    @Test
    fun freeTextInformationCanBeCreatedEditedAndRemovedFromItsTripScreen() {
        launch(listOf(trip("info-trip", "Dublín", null, null)))
        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-information-summary").performScrollTo().performClick()
        rule.onNodeWithTag("trip-information-add").performClick()
        rule.onNodeWithTag("trip-information-name").performTextInput("Localizador")
        rule.onNodeWithTag("trip-information-value").performTextInput("ABC123\nPuerta 12")
        rule.onNodeWithTag("trip-information-save").performClick()
        rule.onNodeWithText("Localizador").assertIsDisplayed()
        rule.onNodeWithText("ABC123\nPuerta 12").assertIsDisplayed()

        rule.onNodeWithContentDescription("Editar Localizador").performClick()
        rule.onNodeWithTag("trip-information-name").performTextReplacement("Código de reserva")
        rule.onNodeWithTag("trip-information-save").performClick()
        rule.onNodeWithText("Código de reserva").assertIsDisplayed()
        rule.onNodeWithContentDescription("Eliminar información").performClick()
        rule.onNodeWithText("Eliminar información").assertIsDisplayed()
        rule.onNodeWithText("Eliminar").performClick()
        rule.onNodeWithText("Aún no hay información para este viaje.").assertIsDisplayed()
    }

    @Test
    fun informationDragReordersEntriesAndKeepsOrderAfterLeavingAndReturning() {
        val activeTrip = trip("information-drag", "Dublín", null, null)
        val fixture = launch(listOf(activeTrip))
        val names = listOf("Hotel", "Compañía aérea", "Localizador", "Precio del hotel", "Check-in")
        kotlinx.coroutines.runBlocking {
            names.forEach { name ->
                assertEquals(
                    com.majyd.casa.data.model.TripInformationSaveResult.SAVED,
                    fixture.repository.saveInformation(null, activeTrip.id, name, "Dato de prueba"),
                )
            }
        }

        rule.onNodeWithText("Dublín").performClick()
        rule.onNodeWithTag("trip-information-summary").performScrollTo().performClick()
        rule.waitUntil(5_000) { fixture.repository.informationSnapshot(activeTrip.id).size == names.size }

        val checkInHandle = rule.onNodeWithContentDescription("Mantén pulsado y arrastra Check-in para reordenar").performScrollTo()
        checkInHandle.performTouchInput {
            down(center)
            advanceEventTime(700)
            repeat(10) {
                moveBy(Offset(0f, -height * 0.6f))
                advanceEventTime(32)
            }
            up()
        }
        rule.waitUntil(5_000) {
            fixture.repository.informationSnapshot(activeTrip.id).map { it.name }.firstOrNull() == "Check-in"
        }

        val airlineHandle = rule.onNodeWithContentDescription("Mantén pulsado y arrastra Compañía aérea para reordenar").performScrollTo()
        airlineHandle.performTouchInput {
            down(center)
            advanceEventTime(700)
            repeat(3) {
                moveBy(Offset(0f, height * 0.55f))
                advanceEventTime(32)
            }
            up()
        }
        rule.waitUntil(5_000) {
            val ordered = fixture.repository.informationSnapshot(activeTrip.id).map { it.name }
            ordered.indexOf("Compañía aérea") > ordered.indexOf("Localizador")
        }

        rule.onNodeWithContentDescription("Volver a la ficha del viaje").performClick()
        rule.onNodeWithTag("trip-information-summary").performScrollTo().performClick()
        rule.waitUntil(5_000) {
            fixture.repository.informationSnapshot(activeTrip.id).map { it.name }.firstOrNull() == "Check-in"
        }
        assertEquals("Check-in", fixture.repository.informationSnapshot(activeTrip.id).first().name)
    }

    @Test
    fun singleTodayActivityRendersTimelineWithoutExtraEntries() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 15), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val active = trip("detail-single-activity", "Lisboa", today, today)
        val fixture = createFixture(
            listOf(active),
            AppPreferences(tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(showNextActivityCard = true)),
            initialTime = now,
        )
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("single-activity", active.id, 0, 12 * 60, "Comida familiar", "RESTAURANT", "Casa", today, 13 * 60, 60),
        )
        rule.setContent {
            CasaTheme(false, ColorTheme.GREEN) {
                Surface {
                    TripsScreen(fixture.initialPreferences, onBack = {}, viewModel = fixture.viewModel, timeSource = fixture.time)
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Lisboa").performClick()
        rule.onNodeWithTag("trip-today-card").performScrollTo()
        rule.onAllNodesWithText("Comida familiar").assertCountEquals(2)
        capture("via09-timeline-single-green-light")
    }

    @Test
    fun openTripDetailReclassifiesAtStartAndEndWithoutNavigationReset() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.NOON, ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val trip = trip("detail-transition", "Oporto", today + 1, today + 2)
        val fixture = launch(listOf(trip), initialTime = now)
        rule.onNodeWithText("Oporto").performClick()
        rule.onNodeWithText("Comienza tu viaje en").assertIsDisplayed()

        rule.runOnIdle { fixture.time.value = now.plusDays(1) }
        rule.waitForIdle()
        rule.onNodeWithText("Día 1 de 2").assertIsDisplayed()
        rule.onNodeWithTag("trip-today-card").assertIsDisplayed()

        rule.runOnIdle { fixture.time.value = now.plusDays(3) }
        rule.waitForIdle()
        rule.onNodeWithText("Viaje realizado").assertIsDisplayed()
        rule.onNodeWithTag("trip-countdown-card").assertDoesNotExist()
    }

    @Test
    fun detailScreensCaptureAllStatusesAcrossThemeAndBrightnessMatrix() {
        val now = ZonedDateTime.of(LocalDate.now(), LocalTime.of(10, 15), ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val planned = trip("matrix-planned", "Dublín", today + 4, today + 6)
        val active = trip("matrix-active", "Reikiavik", today - 1, today + 2)
        val completed = trip("matrix-completed", "Lisboa", today - 8, today - 5)
        val fixture = createFixture(
            listOf(planned, active, completed),
            AppPreferences(tripInProgressPresentation = com.majyd.casa.data.model.TripInProgressPresentationSettings(showCurrentActivityCard = true)),
            initialTime = now,
        )
        fixture.repository.activities(active.id).value = listOf(
            TripActivityItem("matrix-a1", active.id, 1, 8 * 60, "Desayuno", "RESTAURANT", "", today, 9 * 60, 60),
            TripActivityItem("matrix-a2", active.id, 1, 10 * 60, "Ruta cultural con descripción suficientemente larga para probar saltos de línea", "CULTURAL_VISIT", "Austurvöllur, Reikiavik", today, 11 * 60, 60, "Acceso por la entrada norte y reserva guardada en el teléfono."),
            TripActivityItem("matrix-a3", active.id, 1, null, "Paseo libre", "WALK", "", today),
        )
        rule.setContent {
            val preferences by fixture.settings.preferences.collectAsState(initial = fixture.initialPreferences)
            CasaTheme(preferences.darkMode, preferences.colorTheme) {
                Surface(Modifier.testTag("via09-matrix-root")) {
                    TripsScreen(preferences, onBack = {}, viewModel = fixture.viewModel, timeSource = fixture.time)
                }
            }
        }
        rule.waitForIdle()

        val themes = listOf(
            ColorTheme.GREEN to "green",
            ColorTheme.PURPLE to "purple",
            ColorTheme.ULTRAMAR to "ultramar",
        )
        for ((theme, themeLabel) in themes) {
            for (dark in listOf(false, true)) {
                fixture.settings.updateForTest { it.copy(colorTheme = theme, darkMode = dark) }
                rule.waitForIdle()
                val brightness = if (dark) "dark" else "light"
                for ((tripItem, statusLabel) in listOf(
                    planned to "planning",
                    active to "active",
                    completed to "completed",
                )) {
                    rule.onNodeWithTag("via08-trip-list")
                        .performScrollToNode(hasText(tripItem.destination))
                    rule.onNodeWithText(tripItem.destination).performClick()
                    rule.onNodeWithTag("trip-detail-screen").assertExists()
                    capture("via09-detail-$statusLabel-$themeLabel-$brightness")
                    if (tripItem.id == active.id) {
                        rule.onNodeWithTag("trip-today-card").performScrollTo()
                        rule.onAllNodesWithText("Ruta cultural con descripción suficientemente larga para probar saltos de línea").assertCountEquals(2)
                        capture("via09-timeline-long-$themeLabel-$brightness")
                        rule.onNodeWithTag("trip-detail-screen").performScrollToIndex(0)
                    }
                    rule.onNodeWithContentDescription("Volver a viajes").performClick()
                    rule.waitForIdle()
                }
            }
        }
    }

    private fun launch(
        trips: List<TripItem>,
        preferences: AppPreferences = AppPreferences(),
        initialTime: ZonedDateTime = ZonedDateTime.now(),
    ): Fixture {
        val fixture = createFixture(trips, preferences, initialTime)
        rule.setContent {
            val currentPreferences by fixture.settings.preferences.collectAsState(initial = preferences)
            CasaTheme(currentPreferences.darkMode, currentPreferences.colorTheme) {
                Surface(Modifier.testTag("via08-screen")) {
                    TripsScreen(preferences = currentPreferences, onBack = {}, viewModel = fixture.viewModel, timeSource = fixture.time)
                }
            }
        }
        rule.waitForIdle()
        return fixture
    }

    private fun createFixture(
        trips: List<TripItem>,
        preferences: AppPreferences = AppPreferences(),
        initialTime: ZonedDateTime = ZonedDateTime.now(),
    ): Fixture {
        val repository = FakeTripRepository(trips)
        val settings = FakeSettingsRepository(preferences)
        val time = MutableStateFlow(initialTime)
        val viewModel = TripsViewModel(repository, FakeHouseholdRepository(), settings, EmptyEconomyRepository())
        return Fixture(UUID.randomUUID().toString(), repository, settings, time, viewModel, preferences)
    }

    private fun capture(name: String) {
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val directory = rule.activity.cacheDir
        File(directory, "$name.png").outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }

    private fun assertDayDescriptionContains(epochDay: Long, expected: String) {
        val descriptions = rule.onNodeWithTag("trip-day-$epochDay")
            .fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        assertTrue(descriptions.any { expected in it })
    }

    private fun trip(id: String, destination: String, start: Long?, end: Long?) =
        TripItem(id, destination, destination, start, end, emptySet(), "")

    private data class Fixture(
        val id: String,
        val repository: FakeTripRepository,
        val settings: FakeSettingsRepository,
        val time: MutableStateFlow<ZonedDateTime>,
        val viewModel: TripsViewModel,
        val initialPreferences: AppPreferences,
    )

    private class FakeTripRepository(initialTrips: List<TripItem>) : TripRepository {
        val trips = MutableStateFlow(initialTrips)
        val preparationObservations = mutableSetOf<String>()
        val decisionObservations = mutableSetOf<String>()
        val activityObservations = mutableSetOf<String>()
        private val preparationSubscriptionCounts = ConcurrentHashMap<String, AtomicInteger>()
        private val decisionSubscriptionCounts = ConcurrentHashMap<String, AtomicInteger>()
        private val preparationByTrip = ConcurrentHashMap<String, MutableStateFlow<List<TripPreparationItem>>>()
        private val decisionsByTrip = ConcurrentHashMap<String, MutableStateFlow<List<TripCatalogDecisionItem>>>()
        private val activitiesByTrip = ConcurrentHashMap<String, MutableStateFlow<List<TripActivityItem>>>()
        private val luggageByTrip = ConcurrentHashMap<String, MutableStateFlow<List<TripLuggageItem>>>()
        private val informationByTrip = ConcurrentHashMap<String, MutableStateFlow<List<com.majyd.casa.data.model.TripInformationItem>>>()

        override fun observeTrips(): Flow<List<TripItem>> = trips
        override fun observePreparation(tripId: String): Flow<List<TripPreparationItem>> {
            preparationObservations += tripId
            return preparation(tripId).onStart { preparationSubscriptionCounts.computeIfAbsent(tripId) { AtomicInteger() }.incrementAndGet() }
        }
        override fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>> = luggageByTrip.getOrPut(tripId) { MutableStateFlow(emptyList()) }
        override fun observeActivities(tripId: String): Flow<List<TripActivityItem>> {
            activityObservations += tripId
            return activities(tripId)
        }
        override fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionItem>> {
            decisionObservations += tripId
            return decisionsByTrip.getOrPut(tripId) { MutableStateFlow(emptyList()) }
                .onStart { decisionSubscriptionCounts.computeIfAbsent(tripId) { AtomicInteger() }.incrementAndGet() }
        }
        override fun observeServices(tripId: String): Flow<List<com.majyd.casa.data.model.TripServiceItem>> = MutableStateFlow(emptyList())
        override fun observeInformation(tripId: String): Flow<List<com.majyd.casa.data.model.TripInformationItem>> = informationByTrip.getOrPut(tripId) { MutableStateFlow(emptyList()) }
        override suspend fun saveInformation(existing: com.majyd.casa.data.model.TripInformationItem?, tripId: String, name: String, information: String): com.majyd.casa.data.model.TripInformationSaveResult {
            if (name.isBlank() || information.isBlank()) return com.majyd.casa.data.model.TripInformationSaveResult.INVALID
            val state = informationByTrip.getOrPut(tripId) { MutableStateFlow(emptyList()) }
            val current = existing?.let { expected -> state.value.firstOrNull { it.id == expected.id } }
            if (existing != null && (current == null || current.version != existing.version)) return com.majyd.casa.data.model.TripInformationSaveResult.STALE
            val updated = com.majyd.casa.data.model.TripInformationItem(
                current?.id ?: UUID.randomUUID().toString(), tripId, name, information,
                current?.position ?: (state.value.maxOfOrNull { it.position }?.plus(1) ?: 0), (current?.version ?: 0L) + 1L,
            )
            state.value = state.value.filterNot { it.id == updated.id } + updated
            return com.majyd.casa.data.model.TripInformationSaveResult.SAVED
        }
        override suspend fun deleteInformation(item: com.majyd.casa.data.model.TripInformationItem): com.majyd.casa.data.model.TripInformationSaveResult {
            val state = informationByTrip[item.tripId] ?: return com.majyd.casa.data.model.TripInformationSaveResult.STALE
            val current = state.value.firstOrNull { it.id == item.id && it.version == item.version } ?: return com.majyd.casa.data.model.TripInformationSaveResult.STALE
            state.value = state.value - current
            return com.majyd.casa.data.model.TripInformationSaveResult.SAVED
        }
        override suspend fun reorderInformation(tripId: String, orderedItems: List<com.majyd.casa.data.model.TripInformationItem>): Boolean {
            val state = informationByTrip[tripId] ?: return false
            if (state.value.map { it.id }.toSet() != orderedItems.map { it.id }.toSet()) return false
            state.value = orderedItems.mapIndexed { index, item -> item.copy(position = index, version = item.version + 1L) }
            return true
        }
        override fun observeServiceDocuments(serviceId: String): Flow<List<com.majyd.casa.data.model.TripServiceDocumentItem>> = MutableStateFlow(emptyList())
        override suspend fun addServiceDocument(serviceId: String, uri: android.net.Uri, displayName: String, mimeType: String): com.majyd.casa.data.model.TripServiceDocumentItem? = null
        override suspend fun deleteServiceDocument(id: String): Boolean = false

        fun preparationSubscriptions(id: String) = preparationSubscriptionCounts[id]?.get() ?: 0
        fun decisionSubscriptions(id: String) = decisionSubscriptionCounts[id]?.get() ?: 0
        fun informationSnapshot(id: String) = informationByTrip[id]?.value.orEmpty().sortedBy { it.position }

        fun preparation(id: String) = preparationByTrip.getOrPut(id) { MutableStateFlow(emptyList()) }
        fun activities(id: String) = activitiesByTrip.getOrPut(id) { MutableStateFlow(emptyList()) }
        fun catalogDecisions(id: String) = decisionsByTrip.getOrPut(id) { MutableStateFlow(emptyList()) }
        fun setPreparation(id: String, items: List<TripPreparationItem>) { preparation(id).value = items }
        fun setDecisions(id: String, items: List<TripCatalogDecisionItem>) { decisionsByTrip.getOrPut(id) { MutableStateFlow(emptyList()) }.value = items }

        override suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem {
            val item = TripItem(id ?: UUID.randomUUID().toString(), name, destination, startDate, endDate, participantIds, notes)
            trips.value = trips.value.filterNot { it.id == item.id } + item
            return item
        }
        override suspend fun getTripForEdit(id: String): TripItem? = trips.value.firstOrNull { it.id == id }
        override suspend fun saveTripWithCover(id: String?, expectedVersion: Long?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String, coverAttachmentId: String?, cropScale: Float, cropOffsetX: Float, cropOffsetY: Float): TripItem? {
            val current = id?.let { tripId -> trips.value.firstOrNull { it.id == tripId } }
            if (id != null && (current == null || current.version != expectedVersion)) return null
            val saved = TripItem(
                id = id ?: UUID.randomUUID().toString(),
                name = name,
                destination = destination,
                startDate = startDate,
                endDate = endDate,
                participantIds = participantIds,
                notes = notes,
                coverAttachmentId = coverAttachmentId,
                coverCropScale = cropScale,
                coverCropOffsetX = cropOffsetX,
                coverCropOffsetY = cropOffsetY,
                version = (current?.version ?: 0L) + 1L,
            )
            trips.value = trips.value.filterNot { it.id == saved.id } + saved
            return saved
        }
        override suspend fun deleteTrip(id: String) { trips.value = trips.value.filterNot { it.id == id } }
        override suspend fun savePreparation(id: String?, expectedVersion: Long?, expectedCatalogDecisionVersion: Long?, tripId: String, name: String, category: String, completed: Boolean, catalogId: String?, dueDate: Long?, assignedPersonId: String?, notes: String): TripPreparationSaveResult {
            val list = preparation(tripId)
            val current = id?.let { existingId -> list.value.firstOrNull { it.id == existingId } }
            if (id != null && (current == null || (expectedVersion != null && current.version != expectedVersion))) return TripPreparationSaveResult.STALE
            if (catalogId != null && catalogDecisions(tripId).value.firstOrNull { it.catalogId == catalogId }?.version != expectedCatalogDecisionVersion) return TripPreparationSaveResult.STALE
            val item = TripPreparationItem(id ?: UUID.randomUUID().toString(), tripId, name, category, completed, catalogId, dueDate, assignedPersonId, notes, current?.createdAt ?: 0L, (current?.updatedAt ?: 0L) + 1L, (current?.version ?: 0L) + 1L)
            list.value = list.value.filterNot { it.id == item.id || (catalogId != null && it.catalogId == catalogId) } + item
            return TripPreparationSaveResult.SAVED
        }
        override suspend fun setPreparationCompleted(id: String, completed: Boolean) {
            preparationByTrip.values.forEach { state -> state.value = state.value.map { if (it.id == id) it.copy(completed = completed) else it } }
        }
        override suspend fun deletePreparation(id: String) {
            preparationByTrip.values.forEach { state -> state.value = state.value.filterNot { it.id == id } }
        }
        override suspend fun saveLuggage(id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean, sourceKey: String?, category: String, expectedVersion: Long?): com.majyd.casa.data.model.TripLuggageSaveResult = com.majyd.casa.data.model.TripLuggageSaveResult.SAVED
        override suspend fun setLuggagePrepared(id: String, prepared: Boolean) = Unit
        override suspend fun deleteLuggage(id: String) = Unit
        override suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String, dateEpochDay: Long?, endMinutes: Int?, durationMinutes: Int?, notes: String, expectedVersion: Long?, endsNextDay: Boolean?, durationIsManual: Boolean?, photoAttachmentId: String?, photoAttachmentSpecified: Boolean, locationLatitude: Double?, locationLongitude: Double?, linkedServiceId: String?, captureChanges: com.majyd.casa.data.model.ActivityCaptureChanges?): com.majyd.casa.data.model.TripActivitySaveResult {
            val state = activities(tripId)
            val current = id?.let { existing -> state.value.firstOrNull { it.id == existing } }
            if (id != null && (current == null || current.version != expectedVersion)) return com.majyd.casa.data.model.TripActivitySaveResult.STALE
            val item = TripActivityItem(id ?: UUID.randomUUID().toString(), tripId, dayIndex, startMinutes, title, type, location, dateEpochDay, endMinutes, durationMinutes, notes, (current?.version ?: 0) + 1, current?.completed ?: false, endsNextDay ?: current?.endsNextDay ?: false, durationIsManual ?: current?.durationIsManual ?: false, if (photoAttachmentSpecified) photoAttachmentId else current?.photoAttachmentId, locationLatitude ?: current?.locationLatitude, locationLongitude ?: current?.locationLongitude)
            state.value = state.value.filterNot { it.id == item.id } + item
            return com.majyd.casa.data.model.TripActivitySaveResult.SAVED
        }
        override suspend fun deleteActivity(id: String, expectedVersion: Long?): Boolean {
            val current = activitiesByTrip.values.asSequence().flatMap { it.value.asSequence() }.firstOrNull { it.id == id } ?: return false
            if (expectedVersion != null && current.version != expectedVersion) return false
            activitiesByTrip.values.forEach { state -> state.value = state.value.filterNot { it.id == id } }
            return true
        }
        override suspend fun setActivityCompleted(id: String, completed: Boolean): Boolean {
            activitiesByTrip.values.forEach { state -> state.value = state.value.map { if (it.id == id) it.copy(completed = completed, version = it.version + 1) else it } }
            return true
        }
        override suspend fun saveService(existing: com.majyd.casa.data.model.TripServiceItem?, draft: com.majyd.casa.data.model.TripServiceItem): com.majyd.casa.data.model.TripServiceSaveResult = com.majyd.casa.data.model.TripServiceSaveResult.SAVED
        override suspend fun deleteService(id: String): Boolean = true
        override suspend fun setCatalogDecision(tripId: String, catalogId: String, state: String): Boolean {
            val decisions = decisionsByTrip.getOrPut(tripId) { MutableStateFlow(emptyList()) }
            decisions.value = decisions.value.filterNot { it.catalogId == catalogId } + TripCatalogDecisionItem(tripId, catalogId, state)
            return true
        }
        override suspend fun reconcileMigrationRepairs() = Unit
    }

    private class FakeSettingsRepository(initial: AppPreferences) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<AppPreferences> = state
        fun preferencesValue() = state.value
        override suspend fun update(block: (AppPreferences) -> AppPreferences) { state.value = block(state.value) }
        fun updateForTest(block: (AppPreferences) -> AppPreferences) { state.value = block(state.value) }
        override suspend fun setDarkMode(enabled: Boolean) { update { it.copy(darkMode = enabled) } }
        override suspend fun getPairingCode() = "123456"
        override suspend fun setPairingCode(code: String) = Unit
        override suspend fun isPairingCodeUsable() = true
        override suspend fun recordPairingFailure() = Unit
        override suspend fun resetPairingAttempts() = Unit
        override suspend fun getSyncAuthToken() = "01234567890123456789012345678901"
        override suspend fun setSyncAuthToken(token: String) = Unit
    }

    private class EmptyEconomyRepository : EconomyRepository {
        override fun observeCategories() = flowOf(emptyList<EconomyCategory>())
        override fun observeMovements() = flowOf(emptyList<EconomyMovement>())
        override fun observeMovements(month: java.time.YearMonth) = flowOf(emptyList<EconomyMovement>())
        override fun observeMovementsBetween(start: java.time.YearMonth, end: java.time.YearMonth) = flowOf(emptyList<EconomyMovement>())
        override fun observeAllMovements() = flowOf(emptyList<EconomyMovement>())
        override fun observeExtraordinaryMovementGraph() = flowOf(emptyList<EconomyMovement>())
        override fun observeTravelMovements(tripId: String) = flowOf(emptyList<EconomyMovement>())
        override fun observeUnlinkedTravelCandidates() = flowOf(emptyList<EconomyMovement>())
        override fun observeMonthlyBalances(start: java.time.YearMonth, end: java.time.YearMonth) = flowOf(emptyList<EconomyMonthlyBalance>())
        override fun observeSettings() = flowOf(EconomySettings())
        override suspend fun getMovementsBetween(start: java.time.YearMonth, end: java.time.YearMonth) = emptyList<EconomyMovement>()
        override suspend fun getAllMovements() = emptyList<EconomyMovement>()
        override suspend fun ensureDefaults() = Unit
        override suspend fun saveMovement(id: String?, type: EconomyMovementType, amountCents: Long, categoryId: String, dateEpochDay: Long, origin: EconomyMovementOrigin, refundOfMovementId: String?, concept: String, travelOriginalAmountMinor: Long?, travelOriginalCurrencyCode: String?) = null
        override suspend fun saveTravelMovement(id: String?, tripId: String, serviceId: String?, amountCents: Long, categoryId: String?, dateEpochDay: Long, concept: String, originalAmountMinor: Long, originalCurrencyCode: String, legacyTripExpenseId: String?, reconcileLegacyPaidMinor: Long?) = null
        override suspend fun linkExistingTravelMovement(movementId: String, tripId: String, serviceId: String?, effectiveDateEpochDay: Long?, originalAmountMinor: Long, originalCurrencyCode: String, legacyTripExpenseId: String?, reconcileLegacyPaidMinor: Long?, confirmOrdinaryReclassification: Boolean) = null
        override suspend fun deleteMovement(id: String) = null
        override suspend fun saveCategory(id: String?, type: EconomyMovementType, name: String) = null
        override suspend fun archiveCategory(id: String) = Unit
        override suspend fun getTarget(monthKey: String) = EconomyMonthlyTarget(monthKey, 0L, 0L)
        override suspend fun saveTarget(monthKey: String, targetCents: Long, minimumCents: Long) = EconomyMonthlyTarget(monthKey, targetCents, minimumCents)
        override suspend fun getSettings() = EconomySettings()
        override suspend fun saveSettings(settings: EconomySettings) = settings
        override suspend fun saveSavingsConfiguration(initialCents: Long, referenceMonth: java.time.YearMonth) = EconomySettings(initialSavingsCents = initialCents, savingsStartMonth = referenceMonth)
    }

    private class FakeHouseholdRepository : HouseholdRepository {
        override fun observeState(): Flow<HouseholdState> = MutableStateFlow(HouseholdState())
        override suspend fun ensureDefaults() = HouseholdState()
        override suspend fun addPerson(name: String): Person? = null
        override suspend fun renamePerson(personId: String, name: String): Person? = null
        override suspend fun deletePerson(personId: String) = PersonDeletionResult(false, 0)
        override suspend fun resolvePersonTasks(personId: String, replacementPersonId: String?) = PersonDeletionResult(false, 0)
        override suspend fun addGroup(name: String, memberIds: Set<String>): HouseholdGroup? = null
        override suspend fun renameGroup(groupId: String, name: String): HouseholdGroup? = null
        override suspend fun setGroupMembers(groupId: String, memberIds: Set<String>): HouseholdGroup? = null
        override suspend fun deleteGroup(groupId: String): HouseholdGroup? = null
    }
}
