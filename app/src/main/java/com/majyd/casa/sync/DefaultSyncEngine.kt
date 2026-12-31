package com.majyd.casa.sync

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultSyncEngine @Inject constructor(
    private val dishSyncApplier: DishSyncApplier,
    private val taskSyncApplier: TaskSyncApplier,
    private val householdSyncApplier: HouseholdSyncApplier,
    private val shoppingSyncApplier: ShoppingSyncApplier,
    private val contactSyncApplier: ContactSyncApplier,
    private val contactCategorySyncApplier: ContactCategorySyncApplier,
    private val calendarSyncApplier: CalendarSyncApplier,
    private val weeklyMenuSyncApplier: WeeklyMenuSyncApplier,
    private val menuTemplateSyncApplier: MenuTemplateSyncApplier,
    private val menuHistorySyncApplier: MenuHistorySyncApplier,
    private val economySyncApplier: EconomySyncApplier,
    private val tripSyncApplier: TripSyncApplier,
    private val planSyncApplier: PlanSyncApplier,
) : SyncEngine {
    override suspend fun apply(operation: SyncOperation): Boolean {
        return when (operation.entityType) {
            "dish", "dish_ingredient", "dish_variant", "recipe_category", "recipe_category_link" -> dishSyncApplier.apply(operation)
            "task" -> taskSyncApplier.apply(operation)
            "person", "group", "device_person" -> householdSyncApplier.apply(operation)
            "shopping_list", "shopping_product", "shopping_catalog" -> shoppingSyncApplier.apply(operation)
            "contact" -> contactSyncApplier.apply(operation)
            "contact_category" -> contactCategorySyncApplier.apply(operation)
            "calendar_event", "calendar_place" -> calendarSyncApplier.apply(operation)
            "weekly_menu_item" -> weeklyMenuSyncApplier.apply(operation)
            "menu_template", "menu_template_item" -> menuTemplateSyncApplier.apply(operation)
            "menu_history_item" -> menuHistorySyncApplier.apply(operation)
            "economy_category", "economy_movement", "economy_target", "economy_settings" -> economySyncApplier.apply(operation)
            "trip", "trip_preparation", "trip_luggage", "trip_activity", "trip_catalog_decision", "trip_service", "trip_additional_expense", "trip_information" -> tripSyncApplier.apply(operation)
            "plan", "plan_activity", "plan_preparation" -> planSyncApplier.apply(operation)
            else -> false
        }
    }
}
