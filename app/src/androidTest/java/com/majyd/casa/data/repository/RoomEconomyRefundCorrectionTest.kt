package com.majyd.casa.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.EconomyCategoryEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import com.majyd.casa.data.local.entities.TripAdditionalExpenseEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.model.DeviceIdentity
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.RoomSyncOperationRepository
import com.majyd.casa.sync.SyncChangeNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class RoomEconomyRefundCorrectionTest {
    private lateinit var database: CasaDatabase
    private lateinit var repository: RoomEconomyRepository

    private val identity = DeviceIdentity("device-refund-test", HOUSEHOLD_ID, null, "Prueba", 1L, 1L)
    private val deviceManager = object : DeviceManager {
        private val state = MutableStateFlow<DeviceIdentity?>(identity)
        override fun observeDevice(): Flow<DeviceIdentity?> = state
        override suspend fun ensureDevice(): DeviceIdentity = identity
        override suspend fun renameDevice(displayName: String) = identity.copy(displayName = displayName)
        override suspend fun assignPerson(personId: String?) = identity.copy(assignedPersonId = personId)
        override suspend fun joinHousehold(householdId: String) = identity.copy(householdId = householdId)
    }

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        database.deviceDao().upsert(DeviceIdentityEntity(identity.deviceId, HOUSEHOLD_ID, null, "Prueba", 1L, 1L))
        database.economyDao().upsertCategory(
            EconomyCategoryEntity(CATEGORY_ID, HOUSEHOLD_ID, "EXPENSE", "Otros gastos", "otros gastos", false, 1L, 1L, 1L, identity.deviceId),
        )
        repository = RoomEconomyRepository(
            database,
            database.economyDao(),
            deviceManager,
            RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier()),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun repositoryAllowsProgressiveCorrectionButRejectsIncreasingExistingExcess() = runBlocking {
        val purchaseDate = LocalDate.of(2027, 10, 1)
        val accountingDay = YearMonth.from(purchaseDate).atDay(1).toEpochDay()
        val original = requireNotNull(
            repository.saveMovement(
                id = ORIGINAL_ID,
                type = EconomyMovementType.EXPENSE,
                amountCents = 100_000L,
                categoryId = CATEGORY_ID,
                dateEpochDay = purchaseDate.toEpochDay(),
                origin = EconomyMovementOrigin.EXTRAORDINARY,
                concept = "Viaje",
            ),
        )
        database.economyDao().upsertMovement(refundEntity(REFUND_A_ID, original.id, 60_000L, accountingDay, purchaseDate.plusDays(2).toEpochDay()))
        database.economyDao().upsertMovement(refundEntity(REFUND_B_ID, original.id, 70_000L, accountingDay, purchaseDate.plusDays(3).toEpochDay()))

        val partialCorrection = repository.saveMovement(
            REFUND_B_ID, EconomyMovementType.EXPENSE, 50_000L, CATEGORY_ID,
            purchaseDate.plusDays(3).toEpochDay(), EconomyMovementOrigin.EXTRAORDINARY, original.id, "Viaje",
        )
        assertNotNull("La reducción de 1.300 € a 1.100 € debe aceptarse", partialCorrection)
        assertEquals(50_000L, database.economyDao().getMovement(REFUND_B_ID)?.amountCents)

        val excessIncrease = repository.saveMovement(
            REFUND_B_ID, EconomyMovementType.EXPENSE, 60_000L, CATEGORY_ID,
            purchaseDate.plusDays(3).toEpochDay(), EconomyMovementOrigin.EXTRAORDINARY, original.id, "Viaje",
        )
        assertNull("No se debe permitir incrementar de nuevo el exceso", excessIncrease)
        assertEquals(50_000L, database.economyDao().getMovement(REFUND_B_ID)?.amountCents)

        val finalCorrection = repository.saveMovement(
            REFUND_B_ID, EconomyMovementType.EXPENSE, 40_000L, CATEGORY_ID,
            purchaseDate.plusDays(3).toEpochDay(), EconomyMovementOrigin.EXTRAORDINARY, original.id, "Viaje",
        )
        assertNotNull("La corrección final debe completar la resolución", finalCorrection)
        assertEquals(100_000L, database.economyDao().sumActiveRefunds(HOUSEHOLD_ID, original.id))
        assertNull(repository.saveMovement(
            ORIGINAL_ID, EconomyMovementType.EXPENSE, 99_000L, CATEGORY_ID,
            purchaseDate.toEpochDay(), EconomyMovementOrigin.EXTRAORDINARY, null, "Viaje",
        ))
        assertNull(repository.saveMovement(
            ORIGINAL_ID, EconomyMovementType.EXPENSE, 100_000L, CATEGORY_ID,
            purchaseDate.plusDays(4).toEpochDay(), EconomyMovementOrigin.EXTRAORDINARY, null, "Viaje",
        ))
    }

    @Test
    fun travelExpenseRequiresEuroAmountAndLegacyRegularizationIsIdempotent() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        database.tripDao().upsertTrip(
            TripEntity(TRIP_ID, HOUSEHOLD_ID, "Viaje de prueba", "Dublín", today, today + 3, "[]", null, "", false, 1, 1, 1, identity.deviceId),
        )
        database.tripDao().upsertAdditionalExpense(
            TripAdditionalExpenseEntity(LEGACY_EXPENSE_ID, TRIP_ID, "Comida", 4_000L, "GBP", today, "", false, 1, 1, 1, identity.deviceId),
        )

        val invalid = repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 4_720L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Comida", originalAmountMinor = 4_720L, originalCurrencyCode = "GBP",
            legacyTripExpenseId = LEGACY_EXPENSE_ID,
        )
        assertNull("Un gasto nuevo no admite moneda extranjera", invalid)

        val first = requireNotNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 4_720L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Comida", originalAmountMinor = 4_720L, originalCurrencyCode = "EUR",
            legacyTripExpenseId = LEGACY_EXPENSE_ID,
        ))
        val repeated = requireNotNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 4_720L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Comida", originalAmountMinor = 4_720L, originalCurrencyCode = "EUR",
            legacyTripExpenseId = LEGACY_EXPENSE_ID,
        ))
        assertEquals(first.id, repeated.id)
        assertEquals(4_720L, repeated.amountCents)
        assertEquals(4_720L, repeated.tripOriginalAmountMinor)
        assertEquals("EUR", repeated.tripOriginalCurrencyCode)
        assertEquals(1, database.economyDao().getAllMovements().count { it.legacyTripExpenseId == LEGACY_EXPENSE_ID })
        assertNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 5_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Importe incoherente", originalAmountMinor = 4_720L, originalCurrencyCode = "EUR",
        ))

        assertNull(repository.saveMovement(
            id = null, type = EconomyMovementType.EXPENSE, amountCents = 1_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today + 1, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = first.id,
            concept = "Devolución", travelOriginalAmountMinor = 1_000L, travelOriginalCurrencyCode = "GBP",
        ))
        val refund = requireNotNull(repository.saveMovement(
            id = null, type = EconomyMovementType.EXPENSE, amountCents = 1_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today + 1, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = first.id,
            concept = "Devolución", travelOriginalAmountMinor = 1_000L, travelOriginalCurrencyCode = "EUR",
        ))
        database.economyDao().upsertMovement(requireNotNull(database.economyDao().getMovement(first.id)).copy(deleted = true))
        val travelGraph = database.economyDao().observeTravelMovements(TRIP_ID).first()
        assertEquals(true, travelGraph.any { it.id == first.id && it.deleted })
        assertEquals(true, travelGraph.any { it.id == refund.id && !it.deleted })

        database.tripDao().upsertService(
            TripServiceEntity(
                id = SERVICE_ID, tripId = TRIP_ID, serviceType = "HOTEL", title = "Hotel", provider = "", confirmationCode = "",
                startDate = null, endDate = null, startMinutes = null, endMinutes = null, location = "", contactPhone = "", contactEmail = "",
                notes = "", participantsJson = "[]", currencyCode = "EUR", totalAmountMinor = 20_000L, paidAmountMinor = 2_000L,
                paymentDueDate = null, cancellationInfo = "", linksJson = "[]", relatedActivityIdsJson = "[]", relatedPreparationIdsJson = "[]",
                deleted = false, createdAt = 1, updatedAt = 1, version = 1, updatedByDevice = identity.deviceId,
            ),
        )
        database.tripDao().upsertService(
            TripServiceEntity(
                id = "legacy-gbp-service", tripId = TRIP_ID, serviceType = "HOTEL", title = "Hotel GBP", provider = "",
                confirmationCode = "", startDate = null, endDate = null, startMinutes = null, endMinutes = null,
                location = "", contactPhone = "", contactEmail = "", notes = "", participantsJson = "[]",
                currencyCode = "GBP", totalAmountMinor = 20_000L, paidAmountMinor = 0L, paymentDueDate = null,
                cancellationInfo = "", linksJson = "[]", relatedActivityIdsJson = "[]", relatedPreparationIdsJson = "[]",
                deleted = false, createdAt = 1, updatedAt = 1, version = 1, updatedByDevice = identity.deviceId,
            ),
        )
        assertNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = "legacy-gbp-service", amountCents = 2_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Pago mal asociado", originalAmountMinor = 2_000L, originalCurrencyCode = "EUR",
        ))
        val servicePaymentId = "legacy-service-paid-$SERVICE_ID-2000"
        val servicePayment = requireNotNull(repository.saveTravelMovement(
            id = servicePaymentId, tripId = TRIP_ID, serviceId = SERVICE_ID, amountCents = 2_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Anticipo hotel", originalAmountMinor = 2_000L, originalCurrencyCode = "EUR",
            reconcileLegacyPaidMinor = 2_000L,
        ))
        repository.saveTravelMovement(
            id = servicePaymentId, tripId = TRIP_ID, serviceId = SERVICE_ID, amountCents = 2_000L, categoryId = CATEGORY_ID,
            dateEpochDay = today, concept = "Anticipo hotel", originalAmountMinor = 2_000L, originalCurrencyCode = "EUR",
            reconcileLegacyPaidMinor = 2_000L,
        )
        assertEquals(0L, database.tripDao().getService(SERVICE_ID)?.legacyPaidReconciledMinor)
        assertEquals(2_000L, database.economyDao().sumActiveLegacyServicePayments(HOUSEHOLD_ID, TRIP_ID, SERVICE_ID))
        assertEquals(2_000L, database.economyDao().getMovement(servicePayment.id)?.legacyServicePaidMinor)
        assertNotNull(repository.deleteMovement(servicePayment.id))
        assertEquals(0L, database.economyDao().sumActiveLegacyServicePayments(HOUSEHOLD_ID, TRIP_ID, SERVICE_ID))
        assertEquals(0L, database.tripDao().getService(SERVICE_ID)?.legacyPaidReconciledMinor)
    }

    @Test
    fun newTravelExpensesUseOneStableAutomaticCategoryAndRejectFutureDates() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        database.tripDao().upsertTrip(
            TripEntity(TRIP_ID, HOUSEHOLD_ID, "Viaje de prueba", "Dublín", today, today + 3, "[]", null, "", false, 1, 1, 1, identity.deviceId),
        )
        val first = requireNotNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 8_500L, categoryId = null,
            dateEpochDay = today, concept = "Cena", originalAmountMinor = 8_500L, originalCurrencyCode = "EUR",
        ))
        val category = requireNotNull(database.economyDao().getCategory(first.categoryId))
        assertEquals("Gasto de viaje", category.name)
        assertEquals(HOUSEHOLD_ID, category.householdId)

        val second = requireNotNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 6_000L, categoryId = null,
            dateEpochDay = today, concept = "Taxi", originalAmountMinor = 6_000L, originalCurrencyCode = "EUR",
        ))
        assertEquals(first.categoryId, second.categoryId)
        assertEquals(1, database.economyDao().getAllCategories().count { it.name == "Gasto de viaje" && !it.deleted })

        assertNull(repository.saveTravelMovement(
            id = null, tripId = TRIP_ID, serviceId = null, amountCents = 1_000L, categoryId = null,
            dateEpochDay = today + 1, concept = "Gasto futuro", originalAmountMinor = 1_000L, originalCurrencyCode = "EUR",
        ))
    }

    @Test
    fun linkingOrdinaryMovementRequiresConfirmationAndPreservesIdentityAndDate() = runBlocking {
        val day = LocalDate.of(2027, 11, 12).toEpochDay()
        database.tripDao().upsertTrip(
            TripEntity(TRIP_ID, HOUSEHOLD_ID, "Viaje de prueba", "Dublín", day, day + 3, "[]", null, "", false, 1, 1, 1, identity.deviceId),
        )
        val ordinary = requireNotNull(repository.saveMovement(
            id = null,
            type = EconomyMovementType.EXPENSE,
            amountCents = 4_500L,
            categoryId = CATEGORY_ID,
            dateEpochDay = day,
            origin = EconomyMovementOrigin.ORDINARY,
            concept = "Comida",
        ))
        assertNull(repository.linkExistingTravelMovement(
            ordinary.id, TRIP_ID, null, day, 4_500L, "EUR",
        ))
        val linked = requireNotNull(repository.linkExistingTravelMovement(
            ordinary.id, TRIP_ID, null, day, 4_500L, "EUR", confirmOrdinaryReclassification = true,
        ))
        assertEquals(ordinary.id, linked.id)
        assertEquals(day, linked.effectiveDateEpochDay)
        assertEquals(EconomyMovementOrigin.EXTRAORDINARY, linked.origin)
    }

    private fun refundEntity(id: String, originalId: String, amount: Long, accountingDay: Long, effectiveDay: Long) =
        EconomyMovementEntity(
            id = id,
            householdId = HOUSEHOLD_ID,
            type = "EXPENSE",
            amountCents = amount,
            categoryId = CATEGORY_ID,
            dateEpochDay = accountingDay,
            deleted = false,
            createdAt = 1L,
            updatedAt = 1L,
            version = 1L,
            updatedByDevice = "remote-device",
            origin = "EXTRAORDINARY",
            refundOfMovementId = originalId,
            effectiveDateEpochDay = effectiveDay,
        )

    private companion object {
        const val HOUSEHOLD_ID = "household-refund-test"
        const val CATEGORY_ID = "category-refund-test"
        const val ORIGINAL_ID = "expense-refund-test"
        const val REFUND_A_ID = "refund-a-test"
        const val REFUND_B_ID = "refund-b-test"
        const val TRIP_ID = "trip-travel-test"
        const val LEGACY_EXPENSE_ID = "legacy-expense-test"
        const val SERVICE_ID = "service-travel-test"
    }
}
