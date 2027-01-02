package com.majyd.casa.data.local.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CasaMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CasaDatabase::class.java,
    )

    @Test
    fun migrateFromRoom62AddsPlanCoverCropWithoutChangingPlanData() {
        val name = "migration_62_plan_cover_crop"
        helper.createDatabase(name, 62).apply {
            execSQL("INSERT INTO plans (id, householdId, name, dateEpochDay, participantIdsJson, departureMinutes, coverAttachmentId, showInAgenda, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('plan-62', 'house-62', 'Día fuera', 22000, '[]', 600, 'cover-62', 1, 0, 1, 2, 3, 'device-62')")
            close()
        }
        helper.runMigrationsAndValidate(name, 63, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name, coverAttachmentId, coverCropScale, coverCropOffsetX, coverCropOffsetY FROM plans WHERE id = 'plan-62'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Día fuera", cursor.getString(0))
                assertEquals("cover-62", cursor.getString(1))
                assertEquals(1f, cursor.getFloat(2))
                assertEquals(0f, cursor.getFloat(3))
                assertEquals(0f, cursor.getFloat(4))
            }
        }
    }

    @Test
    fun migrateFromRoom63AddsCaptureAssociationsWithoutChangingExistingData() {
        val name = "migration_63_activity_captures"
        helper.createDatabase(name, 63).apply {
            execSQL("INSERT INTO plans (id, householdId, name, dateEpochDay, participantIdsJson, departureMinutes, coverAttachmentId, showInAgenda, deleted, createdAt, updatedAt, version, updatedByDevice, coverCropScale, coverCropOffsetX, coverCropOffsetY) VALUES ('plan-63', 'house-63', 'Plan anterior', 22000, '[]', NULL, NULL, 1, 0, 1, 2, 3, 'device-63', 1.0, 0.0, 0.0)")
            execSQL("INSERT INTO plan_activities (id, planId, name, type, startMinutes, endMinutes, location, latitude, longitude, notes, completed, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('activity-63', 'plan-63', 'Teatro', 'theater', 720, NULL, '', NULL, NULL, '', 0, 0, 1, 2, 3, 'device-63')")
            close()
        }
        helper.runMigrationsAndValidate(name, 64, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name FROM plans WHERE id = 'plan-63'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Plan anterior", cursor.getString(0))
            }
            database.query("SELECT COUNT(*) FROM plan_activity_captures").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            database.query("PRAGMA foreign_key_list('plan_activity_captures')").use { cursor ->
                assertEquals(3, cursor.count)
            }
        }
    }

    @Test
    fun migrateFromRoom60AddsFreeTextInformationWithoutGeneratingLegacyEntries() {
        val name = "migration_60_free_trip_information"
        helper.createDatabase(name, 60).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, startDate, endDate, participantIdsJson, coverImageBase64, notes, deleted, createdAt, updatedAt, version, updatedByDevice, coverAttachmentId, coverCropScale, coverCropOffsetX, coverCropOffsetY, budgetAmountMinor, budgetCurrencyCode) VALUES ('trip-60', 'house-60', 'Viaje', 'Dublín', 22000, 22004, '[]', NULL, '', 0, 1, 2, 3, 'device-60', NULL, 1.0, 0.0, 0.0, NULL, 'EUR')")
            close()
        }
        helper.runMigrationsAndValidate(name, 61, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name, destination FROM trips WHERE id = 'trip-60'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Viaje", cursor.getString(0))
                assertEquals("Dublín", cursor.getString(1))
            }
            database.query("SELECT COUNT(*) FROM trip_information").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrateFromRoom59PreservesServiceAndMovementAndAddsTravelLinkDefaults() {
        val name = "migration_59_travel_economy_link"
        helper.createDatabase(name, 59).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, startDate, endDate, participantIdsJson, coverImageBase64, notes, deleted, createdAt, updatedAt, version, updatedByDevice, coverAttachmentId, coverCropScale, coverCropOffsetX, coverCropOffsetY, budgetAmountMinor, budgetCurrencyCode) VALUES ('trip-59', 'house-59', 'Viaje', 'Dublín', 22000, 22004, '[]', NULL, '', 0, 1, 2, 3, 'device-59', NULL, 1.0, 0.0, 0.0, NULL, 'EUR')")
            execSQL("INSERT INTO trip_services (id, tripId, serviceType, title, provider, confirmationCode, startDate, endDate, startMinutes, endMinutes, location, contactPhone, contactEmail, notes, participantsJson, currencyCode, totalAmountMinor, paidAmountMinor, paymentDueDate, cancellationInfo, linksJson, relatedActivityIdsJson, relatedPreparationIdsJson, deleted, createdAt, updatedAt, version, updatedByDevice, detailsJson) VALUES ('service-59', 'trip-59', 'HOTEL', 'Hotel', '', '', NULL, NULL, NULL, NULL, '', '', '', '', '[]', 'EUR', 90000, 20000, NULL, '', '[]', '[]', '[]', 0, 1, 2, 3, 'device-59', '{}')")
            execSQL("INSERT INTO economy_movements (id, householdId, type, amountCents, categoryId, dateEpochDay, deleted, createdAt, updatedAt, version, updatedByDevice, origin, refundOfMovementId, effectiveDateEpochDay, concept) VALUES ('movement-59', 'house-59', 'EXPENSE', 12000, 'cat-59', 22000, 0, 1, 2, 3, 'device-59', 'EXTRAORDINARY', NULL, 22000, 'Anticipo')")
            close()
        }
        helper.runMigrationsAndValidate(name, 60, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT totalAmountMinor, paidAmountMinor, cancelled, legacyPaidReconciledMinor FROM trip_services WHERE id = 'service-59'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(90000L, cursor.getLong(0))
                assertEquals(20000L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(0L, cursor.getLong(3))
            }
            database.query("SELECT amountCents, tripId, tripOriginalAmountMinor, legacyServicePaidMinor FROM economy_movements WHERE id = 'movement-59'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(12000L, cursor.getLong(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertEquals(0L, cursor.getLong(3))
            }
        }
    }

    @Test
    fun migrateFromRoom58KeepsPublishedTripColumnsAndCreatesEmptyAdditionalExpenses() {
        val name = "migration_58_trip_costs"
        helper.createDatabase(name, 58).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, startDate, endDate, participantIdsJson, coverImageBase64, notes, deleted, createdAt, updatedAt, version, updatedByDevice, coverAttachmentId, coverCropScale, coverCropOffsetX, coverCropOffsetY) VALUES ('trip-58', 'house-58', 'Viaje previo', 'Destino', 22000, 22004, '[]', NULL, '', 0, 1, 2, 3, 'device-58', NULL, 1.0, 0.0, 0.0)")
            close()
        }
        helper.runMigrationsAndValidate(name, 59, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT budgetAmountMinor, budgetCurrencyCode FROM trips WHERE id = 'trip-58'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertEquals("EUR", cursor.getString(1))
            }
            database.query("SELECT COUNT(*) FROM trip_additional_expenses WHERE tripId = 'trip-58'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrateFromRoom8_preservesShoppingAndTasks() {
        helper.createDatabase(DB_NAME, 8).apply {
            execSQL("INSERT INTO tasks (id, title, normalizedTitle, notes, assignee, completed, deleted, createdAt, updatedAt, version, dueDate, dueTimeMinutes, reminderMinutesBefore, completedAt, completedByPersonId, createdByDeviceId, updatedByDeviceId, assignmentType) VALUES ('task-old', 'Tarea antigua', 'tarea antigua', '', 'PERSON_ONE', 0, 0, 1, 1, 1, 20000, NULL, NULL, NULL, NULL, NULL, NULL, 'NONE')")
            execSQL("INSERT INTO shopping_lists (id, name, sortOrder, deleted, version, createdAt, updatedAt) VALUES ('list-old', 'Compra antigua', 0, 0, 1, 1, 1)")
            execSQL("INSERT INTO shopping_products (id, listId, name, normalizedName, categoryId, quantity, unit, notes, purchased, purchasedAt, createdAt, updatedAt, createdByDevice, updatedByDevice, deleted, version) VALUES ('product-old', 'list-old', 'Leche', 'leche', NULL, 1.0, 'l', '', 0, NULL, 1, 1, 'device-old', 'device-old', 0, 1)")
            close()
        }

        helper.runMigrationsAndValidate(DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT COUNT(*) FROM tasks WHERE id = 'task-old'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT COUNT(*) FROM shopping_products WHERE id = 'product-old'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT updatedByDevice FROM shopping_lists WHERE id = 'list-old'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("", cursor.getString(0))
            }
            database.query("SELECT collection FROM dishes LIMIT 1").use { cursor ->
                assertEquals(1, cursor.columnCount)
            }
            database.query("SELECT name FROM recipe_categories LIMIT 1").use { cursor ->
                assertEquals(1, cursor.columnCount)
            }
        }
    }

    @Test
    fun migrateFromRoom55_preservesServiceAndAddsStructuredDetails() {
        val name = "migration_55_service_details"
        helper.createDatabase(name, 55).apply {
            execSQL("INSERT INTO trip_services (id, tripId, serviceType, title, provider, confirmationCode, startDate, endDate, startMinutes, endMinutes, location, contactPhone, contactEmail, notes, participantsJson, currencyCode, totalAmountMinor, paidAmountMinor, paymentDueDate, cancellationInfo, linksJson, relatedActivityIdsJson, relatedPreparationIdsJson, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('service-55', 'trip-55', 'HOTEL', 'Reserva existente', 'Hotel', 'ABC123', 21000, 21002, 900, NULL, 'Centro', '', '', 'Nota', '[]', 'EUR', 10000, 0, NULL, '', '[]', '[]', '[]', 0, 1, 2, 3, 'device-55')")
            close()
        }
        helper.runMigrationsAndValidate(name, 56, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT title, confirmationCode, detailsJson FROM trip_services WHERE id = 'service-55'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Reserva existente", cursor.getString(0))
                assertEquals("ABC123", cursor.getString(1))
                assertEquals("{}", cursor.getString(2))
            }
        }
    }

    @Test
    fun migrateFromRoom56_preservesEconomyAndLeavesSavingsUnconfigured() {
        val name = "migration_56_accumulated_savings"
        helper.createDatabase(name, 56).apply {
            execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, targetCents, minimumCents, updatedAt, version, updatedByDevice) VALUES ('household-a', 7, 'EUR', 250000, 100000, 12, 4, 'device-a')")
            execSQL("INSERT INTO economy_categories (id, householdId, type, name, normalizedName, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('cat-a', 'household-a', 'INCOME', 'Nómina', 'nomina', 0, 1, 2, 1, 'device-a')")
            execSQL("INSERT INTO economy_movements (id, householdId, type, amountCents, categoryId, dateEpochDay, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('movement-a', 'household-a', 'INCOME', 350000, 'cat-a', 21000, 0, 1, 2, 1, 'device-a')")
            close()
        }

        helper.runMigrationsAndValidate(name, 57, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT fiscalStartMonth, currency, targetCents, minimumCents, initialSavingsCents, savingsStartMonthKey FROM economy_settings WHERE householdId = 'household-a'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7, cursor.getInt(0))
                assertEquals("EUR", cursor.getString(1))
                assertEquals(250000L, cursor.getLong(2))
                assertEquals(100000L, cursor.getLong(3))
                assertEquals(0L, cursor.getLong(4))
                assertTrue(cursor.isNull(5))
            }
            database.query("SELECT amountCents FROM economy_movements WHERE id = 'movement-a'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(350000L, cursor.getLong(0))
            }
        }
    }

    @Test
    fun migrateFromRoom57_preservesMovementsAndAddsOrdinaryOriginDefaults() {
        val name = "migration_57_extraordinary_movements"
        helper.createDatabase(name, 57).apply {
            execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, targetCents, minimumCents, updatedAt, version, updatedByDevice, initialSavingsCents, savingsStartMonthKey) VALUES ('household-a', 7, 'EUR', 100000, 50000, 12, 4, 'device-a', 1000000, '2027-07')")
            execSQL("INSERT INTO economy_movements (id, householdId, type, amountCents, categoryId, dateEpochDay, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('movement-57', 'household-a', 'EXPENSE', 140000, 'cat-a', 21000, 0, 1, 2, 1, 'device-a')")
            close()
        }

        helper.runMigrationsAndValidate(name, 58, true, MIGRATION_57_58).use { database ->
            database.query("SELECT origin, refundOfMovementId, effectiveDateEpochDay, concept FROM economy_movements WHERE id = 'movement-57'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("ORDINARY", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertEquals("", cursor.getString(3))
            }
            database.query("SELECT initialSavingsCents, savingsStartMonthKey FROM economy_settings WHERE householdId = 'household-a'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1_000_000L, cursor.getLong(0))
                assertEquals("2027-07", cursor.getString(1))
            }
            database.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name IN ('index_economy_movements_householdId_origin_dateEpochDay', 'index_economy_movements_refundOfMovementId')").use { cursor ->
                var indexes = 0
                while (cursor.moveToNext()) indexes++
                assertEquals(2, indexes)
            }
        }
    }

    @Test
    fun migrateFromRoom2_emptyDatabase_reachesCurrentSchema() {
        helper.createDatabase(ROOM2_DB_NAME, 2).close()

        helper.runMigrationsAndValidate(ROOM2_DB_NAME, 58, true, *ALL_MIGRATIONS).use {
            // Schema validation is the assertion for the complete migration chain.
        }
    }

    @Test
    fun migrateFromRoom23_preservesNewEntityDataAndPendingOperations() {
        helper.createDatabase(ROOM23_DB_NAME, 23).apply {
            execSQL("INSERT INTO shopping_lists (id, name, sortOrder, deleted, version, createdAt, updatedAt) VALUES ('list-23', 'Compra', 0, 0, 2, 10, 20)")
            execSQL("INSERT INTO shopping_catalog (id, normalizedName, displayName, categoryId, preferredUnit, preferredQuantity, usageCount, lastUsedAt, createdAt, updatedAt, deleted) VALUES ('catalog-23', 'leche', 'Leche', NULL, 'l', 1.0, 2, 20, 10, 20, 0)")
            execSQL("INSERT INTO people (id, householdId, name, normalizedName, deleted, createdAt, updatedAt, version) VALUES ('person-23', 'household-default', 'Dani', 'dani', 0, 10, 20, 1)")
            execSQL("INSERT INTO household_groups (id, householdId, name, normalizedName, deleted, createdAt, updatedAt, version) VALUES ('group-23', 'household-default', 'Casa', 'casa', 0, 10, 20, 1)")
            execSQL("INSERT INTO sync_operations (operationId, householdId, entityType, entityId, operationType, payload, version, createdAt, updatedAt, deviceId, deleted, applied) VALUES ('operation-23', 'household-default', 'task', 'task-23', 'UPDATE', '{}', 1, 10, 20, 'device-23', 0, 0)")
            close()
        }

        helper.runMigrationsAndValidate(ROOM23_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT updatedByDevice FROM shopping_lists WHERE id = 'list-23'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("", cursor.getString(0))
            }
            database.query("SELECT updatedByDevice FROM shopping_catalog WHERE id = 'catalog-23'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("", cursor.getString(0))
            }
            database.query("SELECT updatedByDevice FROM people WHERE id = 'person-23'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("", cursor.getString(0))
            }
            database.query("SELECT updatedByDevice FROM household_groups WHERE id = 'group-23'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("", cursor.getString(0))
            }
            database.query("SELECT applied FROM sync_operations WHERE operationId = 'operation-23'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrateFromRoom39_preservesAuthorizedDeviceAndAddsAssociationColumns() {
        helper.createDatabase(ROOM39_DB_NAME, 39).apply {
            execSQL("INSERT INTO authorized_devices (deviceId, householdId, displayName, lastSeenAt, revoked) VALUES ('device-39', 'house-1', 'Movil', 10, 0)")
            close()
        }

        helper.runMigrationsAndValidate(ROOM39_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT deviceId, householdId, displayName, assignedPersonId, associationUpdatedAt FROM authorized_devices WHERE deviceId = 'device-39'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("device-39", cursor.getString(0))
                assertEquals("house-1", cursor.getString(1))
                assertEquals("Movil", cursor.getString(2))
                assertTrue(cursor.isNull(3))
                assertEquals(0L, cursor.getLong(4))
            }
        }
    }

    @Test
    fun migrateFromRoom41_copiesLatestTargetIntoExistingSettings() {
        helper.createDatabase(ROOM41_SETTINGS_DB_NAME, 41).apply {
            execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, updatedAt, version, updatedByDevice) VALUES ('house-41', 4, 'EUR', 10, 1, 'device-41')")
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-41', '2026-01', 10000, 5000, 1, 20, 1, 'device-41')")
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-41', '2026-02', 20000, 8000, 1, 30, 2, 'device-41')")
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-41', '2026-03', 30000, 9000, 1, 30, 3, 'device-41')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM41_SETTINGS_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT fiscalStartMonth, targetCents, minimumCents FROM economy_settings WHERE householdId = 'house-41'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(4, cursor.getInt(0))
                assertEquals(30000L, cursor.getLong(1))
                assertEquals(9000L, cursor.getLong(2))
            }
        }
    }

    @Test
    fun migrateFromRoom41_createsSettingsWhenOnlyTargetsExist() {
        helper.createDatabase(ROOM41_TARGET_ONLY_DB_NAME, 41).apply {
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-target', '2026-03', 15000, 6000, 1, 40, 1, 'device-target')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM41_TARGET_ONLY_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT targetCents, minimumCents FROM economy_settings WHERE householdId = 'house-target'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(15000L, cursor.getLong(0))
                assertEquals(6000L, cursor.getLong(1))
            }
        }
    }

    @Test
    fun migrateFromRoom41_keepsZeroDefaultsWithoutPreviousTargets() {
        helper.createDatabase(ROOM41_EMPTY_ECONOMY_DB_NAME, 41).apply {
            execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, updatedAt, version, updatedByDevice) VALUES ('house-empty', 1, 'EUR', 10, 1, 'device-empty')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM41_EMPTY_ECONOMY_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT targetCents, minimumCents FROM economy_settings WHERE householdId = 'house-empty'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0L, cursor.getLong(0))
                assertEquals(0L, cursor.getLong(1))
            }
        }
    }

    @Test
    fun migrateFromRoom41_preservesMovementsAndUsesNewestTarget() {
        helper.createDatabase(ROOM41_MOVEMENTS_DB_NAME, 41).apply {
            execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, updatedAt, version, updatedByDevice) VALUES ('house-movements', 1, 'EUR', 10, 1, 'device-movements')")
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-movements', '2026-01', 9000, 3000, 1, 20, 1, 'device-movements')")
            execSQL("INSERT INTO economy_monthly_targets (householdId, monthKey, targetCents, minimumCents, createdAt, updatedAt, version, updatedByDevice) VALUES ('house-movements', '2026-02', 11000, 4000, 1, 30, 2, 'device-movements')")
            execSQL("INSERT INTO economy_movements (id, householdId, type, amountCents, categoryId, dateEpochDay, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('movement-41', 'house-movements', 'INCOME', 25000, 'category-41', 20000, 0, 1, 2, 1, 'device-movements')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM41_MOVEMENTS_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT COUNT(*) FROM economy_movements WHERE id = 'movement-41'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT targetCents, minimumCents FROM economy_settings WHERE householdId = 'house-movements'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(11000L, cursor.getLong(0))
                assertEquals(4000L, cursor.getLong(1))
            }
        }
    }

    @Test
    fun migrateFromRoom43_addsStableTripIdentityIndexes() {
        helper.createDatabase(ROOM43_TRIPS_DB_NAME, 43).close()

        helper.runMigrationsAndValidate(ROOM43_TRIPS_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_trip_preparation_tripId_activeCatalogKey'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            database.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_trip_luggage_tripId_activeSourceKey'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            database.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'trip_catalog_decisions'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        }
    }

    @Test
    fun migrateFromRoom45_resolvesDeterministicTripDuplicates() {
        helper.createDatabase(ROOM45_DUPLICATES_DB_NAME, 45).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-dup', 'house', 'Viaje', 'Destino', '[]', '', 0, 1, 1, 1, 'device')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-old', 'trip-dup', 'Antiguo', 'Documentacion', '', NULL, 0, 'catalog-1', 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-new', 'trip-dup', 'Nuevo', 'Documentacion', '', NULL, 0, 'catalog-1', 0, 1, 20, 2, 'b')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-old', 'trip-dup', 'Antigua', 1, 0, 'source-1', 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-new', 'trip-dup', 'Nueva', 1, 0, 'source-1', 0, 1, 20, 2, 'b')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM45_DUPLICATES_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT id, deleted, activeCatalogKey FROM trip_preparation WHERE tripId = 'trip-dup' ORDER BY id").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals("prep-new", cursor.getString(0)); assertEquals(0, cursor.getInt(1)); assertEquals("catalog-1", cursor.getString(2))
                assertTrue(cursor.moveToNext()); assertEquals(1, cursor.getInt(1)); assertTrue(cursor.isNull(2))
            }
            database.query("SELECT id, deleted, activeSourceKey FROM trip_luggage WHERE tripId = 'trip-dup' ORDER BY id").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals("lug-new", cursor.getString(0)); assertEquals(0, cursor.getInt(1)); assertEquals("source-1", cursor.getString(2))
                assertTrue(cursor.moveToNext()); assertEquals(1, cursor.getInt(1)); assertTrue(cursor.isNull(2))
            }
        }
    }

    @Test
    fun migrateFromRoom46_repairsDuplicatesBeforeCreatingIndexes() {
        helper.createDatabase(ROOM46_DUPLICATES_DB_NAME, 46).apply {
            execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_activeCatalogKey")
            execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_activeSourceKey")
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-46', 'house', 'Viaje', 'Destino', '[]', '', 0, 1, 1, 1, 'device')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-46-a', 'trip-46', 'A', 'Documentacion', '', NULL, 0, 'catalog-46', 'catalog-46', 0, 1, 1, 1, 'a')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-46-b', 'trip-46', 'B', 'Documentacion', '', NULL, 0, 'catalog-46', 'catalog-46', 0, 1, 2, 1, 'b')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM46_DUPLICATES_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT COUNT(*) FROM trip_preparation WHERE tripId = 'trip-46' AND deleted = 0 AND activeCatalogKey = 'catalog-46'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)) }
        }
    }

    @Test
    fun migrateFromRoom47_repairsDeletedKeysAndChildrenOfDeletedTrip() {
        helper.createDatabase(ROOM47_INCONSISTENT_DB_NAME, 47).apply {
            execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_activeCatalogKey")
            execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_activeSourceKey")
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-47', 'house', 'Viaje', 'Destino', '[]', '', 1, 1, 2, 2, 'device')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-deleted', 'trip-47', 'Borrado', 'Documentacion', '', NULL, 0, 'catalog-deleted', 'catalog-deleted', 1, 1, 2, 3, 'device')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-child', 'trip-47', 'Hijo', 'Documentacion', '', NULL, 0, 'catalog-child', 'catalog-child', 0, 1, 2, 3, 'device')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-deleted', 'trip-47', 'Borrado', 1, 0, 'source-deleted', 'source-deleted', 1, 1, 2, 3, 'device')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-child', 'trip-47', 'Hijo', 1, 0, 'source-child', 'source-child', 0, 1, 2, 3, 'device')")
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-47-active', 'house', 'Activo', 'Destino', '[]', '', 0, 1, 2, 2, 'device')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-wrong-a', 'trip-47-active', 'A', 'Documentacion', '', NULL, 0, 'catalog-same', 'wrong-a', 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-wrong-b', 'trip-47-active', 'B', 'Documentacion', '', NULL, 0, 'catalog-same', 'wrong-b', 0, 1, 20, 1, 'b')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-null-a', 'trip-47-active', 'N1', 'Documentacion', '', NULL, 0, NULL, NULL, 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-null-b', 'trip-47-active', 'N2', 'Documentacion', '', NULL, 0, NULL, NULL, 0, 1, 20, 1, 'b')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-wrong-a', 'trip-47-active', 'A', 1, 0, 'source-same', 'wrong-a', 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-wrong-b', 'trip-47-active', 'B', 1, 0, 'source-same', 'wrong-b', 0, 1, 20, 1, 'b')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-null-a', 'trip-47-active', 'N1', 1, 0, NULL, NULL, 0, 1, 10, 1, 'a')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-null-b', 'trip-47-active', 'N2', 1, 0, NULL, NULL, 0, 1, 20, 1, 'b')")
            close()
        }
        helper.runMigrationsAndValidate(ROOM47_INCONSISTENT_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT deleted, activeCatalogKey FROM trip_preparation WHERE id = 'prep-deleted'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeCatalogKey FROM trip_preparation WHERE id = 'prep-child'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeSourceKey FROM trip_luggage WHERE id = 'lug-deleted'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeSourceKey FROM trip_luggage WHERE id = 'lug-child'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeCatalogKey FROM trip_preparation WHERE id = 'prep-wrong-a'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeCatalogKey FROM trip_preparation WHERE id = 'prep-wrong-b'").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)); assertEquals("catalog-same", cursor.getString(1)) }
            database.query("SELECT deleted, activeSourceKey FROM trip_luggage WHERE id = 'lug-wrong-a'").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)); assertTrue(cursor.isNull(1)) }
            database.query("SELECT deleted, activeSourceKey FROM trip_luggage WHERE id = 'lug-wrong-b'").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)); assertEquals("source-same", cursor.getString(1)) }
            database.query("SELECT COUNT(*) FROM trip_repair_pending").use { cursor -> cursor.moveToFirst(); assertEquals(12, cursor.getInt(0)) }
        }
    }

    @Test
    fun migrateFromRoom48_preservesPreparationAndAddsOptionalAssignee() {
        helper.createDatabase(ROOM48_PREPARATION_DB_NAME, 48).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-48', 'house-48', 'Viaje', 'Destino', '[]', '', 0, 1, 2, 2, 'device-48')")
            execSQL("INSERT INTO trip_preparation (id, tripId, name, category, description, dueDate, completed, catalogId, activeCatalogKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('prep-48', 'trip-48', 'Seguro', 'Salud y seguros', 'Notas conservadas', 25000, 0, NULL, NULL, 0, 3, 4, 5, 'device-48')")
            close()
        }

        helper.runMigrationsAndValidate(ROOM48_PREPARATION_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name, description, dueDate, version, assignedPersonId FROM trip_preparation WHERE id = 'prep-48'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Seguro", cursor.getString(0))
                assertEquals("Notas conservadas", cursor.getString(1))
                assertEquals(25000L, cursor.getLong(2))
                assertEquals(5, cursor.getInt(3))
                assertTrue(cursor.isNull(4))
            }
        }
    }

    @Test
    fun migrateFromRoom49AddsLuggageCategoryWithoutChangingExistingItem() {
        helper.createDatabase(ROOM49_LUGGAGE_DB_NAME, 49).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-49', 'house-49', 'Viaje', 'Destino', '[]', '', 0, 1, 2, 2, 'device-49')")
            execSQL("INSERT INTO trip_luggage (id, tripId, name, quantity, prepared, sourceKey, activeSourceKey, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('lug-49', 'trip-49', 'Camisetas', 4, 1, 'general:shirts', 'general:shirts', 0, 3, 4, 5, 'device-49')")
            close()
        }

        helper.runMigrationsAndValidate(ROOM49_LUGGAGE_DB_NAME, 50, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name, quantity, prepared, sourceKey, category, version FROM trip_luggage WHERE id = 'lug-49'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Camisetas", cursor.getString(0))
                assertEquals(4, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals("general:shirts", cursor.getString(3))
                assertEquals("Otros", cursor.getString(4))
                assertEquals(5, cursor.getInt(5))
            }
        }
    }

    @Test
    fun migrateFromRoom50AddsServicesAndDocumentsWithoutChangingTrips() {
        helper.createDatabase("casa-migration-room50-service-test", 50).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-50', 'house-50', 'Viaje previo', 'Destino', '[]', 'Nota conservada', 0, 1, 2, 3, 'device-50')")
            close()
        }
        helper.runMigrationsAndValidate("casa-migration-room50-service-test", 52, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT name, notes FROM trips WHERE id = 'trip-50'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Viaje previo", cursor.getString(0))
                assertEquals("Nota conservada", cursor.getString(1))
            }
            database.query("SELECT COUNT(*) FROM trip_services").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)) }
            database.query("SELECT COUNT(*) FROM trip_service_documents").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)) }
            database.query("SELECT coverAttachmentId FROM trips WHERE id = 'trip-50'").use { cursor -> cursor.moveToFirst(); assertTrue(cursor.isNull(0)) }
        }
    }

    @Test
    fun migrateFromRoom51PreservesDocumentMetadataAndUsesStablePrivateReference() {
        val name = "casa-migration-room51-attachments-test"
        val fileId = "20c3e503-97e0-4dfb-9eb3-a0b178c842f8"
        helper.createDatabase(name, 51).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-51', 'house-51', 'Viaje', 'Destino', '[]', '', 0, 1, 2, 1, 'device-51')")
            execSQL("INSERT INTO trip_service_documents (id, tripId, serviceId, displayName, mimeType, byteSize, sha256, localPath, createdAt, deleted) VALUES ('$fileId', 'trip-51', 'service-51', 'Billete.pdf', 'application/pdf', 123, '${"a".repeat(64)}', '/data/user/0/com.majyd.casa/files/trip-attachments/$fileId', 7, 0)")
            close()
        }
        helper.runMigrationsAndValidate(name, 53, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT displayName, mimeType, byteSize, sha256, localPath, attachmentId FROM trip_service_documents WHERE id = '$fileId'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Billete.pdf", cursor.getString(0))
                assertEquals("application/pdf", cursor.getString(1))
                assertEquals(123L, cursor.getLong(2))
                assertEquals("a".repeat(64), cursor.getString(3))
                assertEquals(fileId, cursor.getString(4))
                assertEquals(fileId, cursor.getString(5))
            }
            database.query("SELECT householdId, localReference FROM trip_attachments WHERE id = '$fileId'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("house-51", cursor.getString(0))
                assertEquals(fileId, cursor.getString(1))
            }
            database.query("SELECT version, updatedAt, updatedByDevice FROM trip_service_documents WHERE id = '$fileId'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals(7L, cursor.getLong(1))
                assertEquals("", cursor.getString(2))
            }
        }
    }

    @Test
    fun migrateFromRoom52AddsDocumentVersionMetadataWithoutDataLoss() {
        val name = "casa-migration-room52-arc03-test"
        val fileId = "a31c03bb-84c0-47cb-b0d7-7de8d1ff80ba"
        helper.createDatabase(name, 52).apply {
            execSQL("INSERT INTO trips (id, householdId, name, destination, participantIdsJson, notes, deleted, createdAt, updatedAt, version, updatedByDevice) VALUES ('trip-52', 'house-52', 'Viaje', 'Destino', '[]', '', 0, 1, 2, 1, 'device-52')")
            execSQL("INSERT INTO trip_service_documents (id, tripId, serviceId, displayName, mimeType, byteSize, sha256, localPath, createdAt, deleted, attachmentId, cleanupPending) VALUES ('$fileId', 'trip-52', 'service-52', 'Entrada.pdf', 'application/pdf', 321, '${"b".repeat(64)}', '$fileId', 17, 0, '$fileId', 0)")
            close()
        }

        helper.runMigrationsAndValidate(name, 53, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT displayName, version, updatedAt, updatedByDevice FROM trip_service_documents WHERE id = '$fileId'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Entrada.pdf", cursor.getString(0))
                assertEquals(1L, cursor.getLong(1))
                assertEquals(17L, cursor.getLong(2))
                assertEquals("", cursor.getString(3))
            }
        }
    }

    @Test
    fun migrateFromRoom53AddsActivityCompletionAndPreservesLegacyOvernightDurations() {
        val name = "casa-migration-room53-itinerary-test"
        helper.createDatabase(name, 53).apply {
            execSQL("INSERT INTO trip_activities (id, tripId, dayIndex, startMinutes, title, type, location, notes, deleted, createdAt, updatedAt, version, updatedByDevice, dateEpochDay, endMinutes, durationMinutes) VALUES ('night-activity', 'trip-53', 0, 1410, 'Vuelo nocturno', 'FLIGHT', '', 'Nota', 0, 1, 2, 3, 'device-53', 20000, 60, 90)")
            execSQL("INSERT INTO trip_activities (id, tripId, dayIndex, startMinutes, title, type, location, notes, deleted, createdAt, updatedAt, version, updatedByDevice, dateEpochDay, endMinutes, durationMinutes) VALUES ('manual-activity', 'trip-53', 1, NULL, 'Actividad flexible', 'OTHER', '', '', 0, 1, 2, 1, 'device-53', 20001, NULL, 45)")
            close()
        }

        helper.runMigrationsAndValidate(name, 54, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT title, notes, completed, endsNextDay, durationIsManual FROM trip_activities WHERE id = 'night-activity'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Vuelo nocturno", cursor.getString(0))
                assertEquals("Nota", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(1, cursor.getInt(3))
                assertEquals(0, cursor.getInt(4))
            }
            database.query("SELECT durationIsManual, completed FROM trip_activities WHERE id = 'manual-activity'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
                assertEquals(0, cursor.getInt(1))
            }
        }
    }

    @Test
    fun migrateFromRoom54AddsActivityPhotoAndCoordinatesWithoutChangingExistingData() {
        val name = "casa-migration-room54-activity-media-test"
        helper.createDatabase(name, 53).apply {
            execSQL("INSERT INTO trip_activities (id, tripId, dayIndex, startMinutes, title, type, location, notes, deleted, createdAt, updatedAt, version, updatedByDevice, dateEpochDay, endMinutes, durationMinutes) VALUES ('activity-54', 'trip-54', 0, 540, 'Museo', 'CULTURAL_VISIT', 'Centro', 'Entrada comprada', 0, 10, 11, 2, 'device-54', 21000, 660, 120)")
            close()
        }

        helper.runMigrationsAndValidate(name, 54, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT title, location, notes FROM trip_activities WHERE id = 'activity-54'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Museo", cursor.getString(0))
                assertEquals("Centro", cursor.getString(1))
                assertEquals("Entrada comprada", cursor.getString(2))
            }
        }
        helper.runMigrationsAndValidate(name, 55, true, *ALL_MIGRATIONS).use { database ->
            database.query("SELECT title, location, photoAttachmentId, locationLatitude, locationLongitude FROM trip_activities WHERE id = 'activity-54'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Museo", cursor.getString(0))
                assertEquals("Centro", cursor.getString(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
                assertTrue(cursor.isNull(4))
            }
        }
    }

    companion object {
        private const val DB_NAME = "casa-migration-test"
        private const val ROOM2_DB_NAME = "casa-migration-room2-test"
        private const val ROOM23_DB_NAME = "casa-migration-room23-test"
        private const val ROOM39_DB_NAME = "casa-migration-room39-test"
        private const val ROOM41_SETTINGS_DB_NAME = "casa-migration-room41-settings-test"
        private const val ROOM41_TARGET_ONLY_DB_NAME = "casa-migration-room41-target-only-test"
        private const val ROOM41_EMPTY_ECONOMY_DB_NAME = "casa-migration-room41-empty-economy-test"
        private const val ROOM41_MOVEMENTS_DB_NAME = "casa-migration-room41-movements-test"
        private const val ROOM43_TRIPS_DB_NAME = "casa-migration-room43-trips-test"
        private const val ROOM45_DUPLICATES_DB_NAME = "casa-migration-room45-duplicates-test"
        private const val ROOM46_DUPLICATES_DB_NAME = "casa-migration-room46-duplicates-test"
        private const val ROOM47_INCONSISTENT_DB_NAME = "casa-migration-room47-inconsistent-test"
        private const val ROOM48_PREPARATION_DB_NAME = "casa-migration-room48-preparation-test"
        private const val ROOM49_LUGGAGE_DB_NAME = "casa-migration-room49-luggage-test"
    }
}
