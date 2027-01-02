package com.majyd.casa.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.majyd.casa.data.local.dao.TaskDao
import com.majyd.casa.data.local.dao.CalendarDao
import com.majyd.casa.data.local.dao.ShoppingCategoryDao
import com.majyd.casa.data.local.dao.DeviceDao
import com.majyd.casa.data.local.dao.HomeProfileDao
import com.majyd.casa.data.local.dao.ShoppingCatalogDao
import com.majyd.casa.data.local.dao.ShoppingListDao
import com.majyd.casa.data.local.dao.ShoppingProductDao
import com.majyd.casa.data.local.dao.WeeklyMenuDao
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.HomeProfileEntity
import com.majyd.casa.data.local.entities.TaskEntity
import com.majyd.casa.data.local.entities.CalendarEventEntity
import com.majyd.casa.data.local.entities.ShoppingCategoryEntity
import com.majyd.casa.data.local.entities.ShoppingCatalogEntity
import com.majyd.casa.data.local.entities.ShoppingListEntity
import com.majyd.casa.data.local.entities.ShoppingProductEntity
import com.majyd.casa.data.local.entities.WeeklyMenuItemEntity
import com.majyd.casa.data.local.entities.PersonEntity
import com.majyd.casa.data.local.entities.HouseholdGroupEntity
import com.majyd.casa.data.local.entities.GroupMemberEntity
import com.majyd.casa.data.local.entities.TaskPersonAssignmentEntity
import com.majyd.casa.data.local.entities.TaskGroupAssignmentEntity
import com.majyd.casa.data.local.entities.SyncOperationEntity
import com.majyd.casa.data.local.entities.AuthorizedDeviceEntity
import com.majyd.casa.data.local.entities.TaskHistoryEntity
import com.majyd.casa.data.local.entities.ContactEntity
import com.majyd.casa.data.local.entities.ContactCategoryEntity
import com.majyd.casa.data.local.entities.CalendarPlaceEntity
import com.majyd.casa.data.local.entities.CalendarEventExceptionEntity
import com.majyd.casa.data.local.dao.CalendarEventExceptionDao
import com.majyd.casa.data.local.entities.DishEntity
import com.majyd.casa.data.local.entities.DishIngredientEntity
import com.majyd.casa.data.local.entities.DishVariantEntity
import com.majyd.casa.data.local.entities.MenuTemplateEntity
import com.majyd.casa.data.local.entities.MenuTemplateItemEntity
import com.majyd.casa.data.local.entities.MenuHistoryItemEntity
import com.majyd.casa.data.local.entities.RecipeCategoryEntity
import com.majyd.casa.data.local.entities.RecipeCategoryLinkEntity
import com.majyd.casa.data.local.dao.RecipeCategoryDao
import com.majyd.casa.data.local.dao.EconomyDao
import com.majyd.casa.data.local.entities.EconomyCategoryEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import com.majyd.casa.data.local.entities.EconomyMonthlyTargetEntity
import com.majyd.casa.data.local.entities.EconomySettingsEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.local.entities.TripRepairPendingEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.local.entities.TripServiceDocumentEntity
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import com.majyd.casa.data.local.entities.TripAdditionalExpenseEntity
import com.majyd.casa.data.local.entities.TripInformationEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.local.entities.PlanActivityCaptureEntity
import com.majyd.casa.data.local.entities.TripActivityCaptureEntity
import com.majyd.casa.data.local.dao.TripDao
import com.majyd.casa.data.local.dao.TripRepairPendingDao
import com.majyd.casa.data.local.dao.ActivityCaptureDao

@Database(
    entities = [
        DeviceIdentityEntity::class,
        HomeProfileEntity::class,
        ShoppingListEntity::class,
        ShoppingCategoryEntity::class,
        ShoppingProductEntity::class,
        ShoppingCatalogEntity::class,
        TaskEntity::class,
        CalendarEventEntity::class,
        WeeklyMenuItemEntity::class,
        PersonEntity::class,
        HouseholdGroupEntity::class,
        GroupMemberEntity::class,
        TaskPersonAssignmentEntity::class,
        TaskGroupAssignmentEntity::class,
        SyncOperationEntity::class,
        AuthorizedDeviceEntity::class,
        TaskHistoryEntity::class,
        ContactEntity::class,
        ContactCategoryEntity::class,
        CalendarPlaceEntity::class,
        CalendarEventExceptionEntity::class,
        DishEntity::class,
        DishIngredientEntity::class,
        DishVariantEntity::class,
        MenuTemplateEntity::class,
        MenuTemplateItemEntity::class,
        MenuHistoryItemEntity::class,
        RecipeCategoryEntity::class,
        RecipeCategoryLinkEntity::class,
        EconomyCategoryEntity::class,
        EconomyMovementEntity::class,
        EconomyMonthlyTargetEntity::class,
        EconomySettingsEntity::class,
        TripEntity::class,
        TripPreparationEntity::class,
        TripLuggageEntity::class,
        TripActivityEntity::class,
        TripCatalogDecisionEntity::class,
        TripRepairPendingEntity::class,
        TripServiceEntity::class,
        TripServiceDocumentEntity::class,
        TripAttachmentEntity::class,
        TripAdditionalExpenseEntity::class,
        TripInformationEntity::class,
        PlanEntity::class,
        PlanActivityEntity::class,
        PlanPreparationEntity::class,
        PlanActivityCaptureEntity::class,
        TripActivityCaptureEntity::class,
    ],
    version = 64,
    exportSchema = true,
)
abstract class CasaDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun homeProfileDao(): HomeProfileDao
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun shoppingCategoryDao(): ShoppingCategoryDao
    abstract fun shoppingProductDao(): ShoppingProductDao
    abstract fun shoppingCatalogDao(): ShoppingCatalogDao
    abstract fun taskDao(): TaskDao
    abstract fun calendarDao(): CalendarDao
    abstract fun weeklyMenuDao(): WeeklyMenuDao
    abstract fun householdDao(): com.majyd.casa.data.local.dao.HouseholdDao
    abstract fun syncOperationDao(): com.majyd.casa.data.local.dao.SyncOperationDao
    abstract fun authorizedDeviceDao(): com.majyd.casa.data.local.dao.AuthorizedDeviceDao
    abstract fun taskHistoryDao(): com.majyd.casa.data.local.dao.TaskHistoryDao
    abstract fun contactDao(): com.majyd.casa.data.local.dao.ContactDao
    abstract fun contactCategoryDao(): com.majyd.casa.data.local.dao.ContactCategoryDao
    abstract fun calendarPlaceDao(): com.majyd.casa.data.local.dao.CalendarPlaceDao
    abstract fun calendarEventExceptionDao(): CalendarEventExceptionDao
    abstract fun dishDao(): com.majyd.casa.data.local.dao.DishDao
    abstract fun menuTemplateDao(): com.majyd.casa.data.local.dao.MenuTemplateDao
    abstract fun menuHistoryDao(): com.majyd.casa.data.local.dao.MenuHistoryDao
    abstract fun recipeCategoryDao(): RecipeCategoryDao
    abstract fun economyDao(): EconomyDao
    abstract fun tripDao(): TripDao
    abstract fun tripRepairPendingDao(): TripRepairPendingDao
    abstract fun planDao(): com.majyd.casa.data.local.dao.PlanDao
    abstract fun activityCaptureDao(): ActivityCaptureDao
}
