package com.majyd.casa.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_lists` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `deleted` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_categories` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `normalizedName` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `color` TEXT,
                `sortOrder` INTEGER NOT NULL,
                `hidden` INTEGER NOT NULL,
                `deleted` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS `index_shopping_categories_normalizedName`
            ON `shopping_categories` (`normalizedName`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_products` (
                `id` TEXT NOT NULL,
                `listId` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `normalizedName` TEXT NOT NULL,
                `categoryId` TEXT,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `purchased` INTEGER NOT NULL,
                `purchasedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `createdByDevice` TEXT NOT NULL,
                `updatedByDevice` TEXT NOT NULL,
                `deleted` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_shopping_products_listId`
            ON `shopping_products` (`listId`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_shopping_products_normalizedName`
            ON `shopping_products` (`normalizedName`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_catalog` (
                `id` TEXT NOT NULL,
                `normalizedName` TEXT NOT NULL,
                `displayName` TEXT NOT NULL,
                `categoryId` TEXT,
                `preferredUnit` TEXT NOT NULL,
                `preferredQuantity` REAL,
                `usageCount` INTEGER NOT NULL,
                `lastUsedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deleted` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS `index_shopping_catalog_normalizedName`
            ON `shopping_catalog` (`normalizedName`)
            """.trimIndent()
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tasks` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `normalizedTitle` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `assignee` TEXT,
                `completed` INTEGER NOT NULL,
                `deleted` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_tasks_completed`
            ON `tasks` (`completed`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_tasks_deleted`
            ON `tasks` (`deleted`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_tasks_normalizedTitle`
            ON `tasks` (`normalizedTitle`)
            """.trimIndent()
        )
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `calendar_events` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `normalizedTitle` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `location` TEXT NOT NULL,
                `startAt` INTEGER NOT NULL,
                `endAt` INTEGER NOT NULL,
                `allDay` INTEGER NOT NULL,
                `reminderMinutesBefore` INTEGER,
                `deleted` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_calendar_events_deleted`
            ON `calendar_events` (`deleted`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_calendar_events_startAt`
            ON `calendar_events` (`startAt`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_calendar_events_normalizedTitle`
            ON `calendar_events` (`normalizedTitle`)
            """.trimIndent()
        )
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `weekly_menu_items` (
                `id` TEXT NOT NULL,
                `dayOfWeek` INTEGER NOT NULL,
                `mealSlot` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `normalizedTitle` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `deleted` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `version` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_weekly_menu_items_deleted`
            ON `weekly_menu_items` (`deleted`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_weekly_menu_items_dayOfWeek`
            ON `weekly_menu_items` (`dayOfWeek`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_weekly_menu_items_mealSlot`
            ON `weekly_menu_items` (`mealSlot`)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_weekly_menu_items_normalizedTitle`
            ON `weekly_menu_items` (`normalizedTitle`)
            """.trimIndent()
        )
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE device_identity ADD COLUMN householdId TEXT NOT NULL DEFAULT 'household-default'")
        db.execSQL("ALTER TABLE device_identity ADD COLUMN assignedPersonId TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS people (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_people_householdId ON people (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_people_normalizedName ON people (normalizedName)")
        db.execSQL("CREATE TABLE IF NOT EXISTS household_groups (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_household_groups_householdId ON household_groups (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_household_groups_normalizedName ON household_groups (normalizedName)")
        db.execSQL("CREATE TABLE IF NOT EXISTS group_members (groupId TEXT NOT NULL, personId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(groupId, personId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_group_members_personId ON group_members (personId)")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN dueDate INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN dueTimeMinutes INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN reminderMinutesBefore INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN completedAt INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN completedByPersonId TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN createdByDeviceId TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN updatedByDeviceId TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS task_person_assignments (taskId TEXT NOT NULL, personId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(taskId, personId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_task_person_assignments_personId ON task_person_assignments (personId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS task_group_assignments (taskId TEXT NOT NULL, groupId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(taskId, groupId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_task_group_assignments_groupId ON task_group_assignments (groupId)")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN assignmentType TEXT NOT NULL DEFAULT 'NONE'")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_operations (operationId TEXT NOT NULL, householdId TEXT NOT NULL, entityType TEXT NOT NULL, entityId TEXT NOT NULL, payload TEXT NOT NULL, version INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, deleted INTEGER NOT NULL, applied INTEGER NOT NULL, PRIMARY KEY(operationId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_operations_householdId ON sync_operations (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_operations_entityId ON sync_operations (entityId)")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sync_operations ADD COLUMN operationType TEXT NOT NULL DEFAULT 'UPDATE'")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS authorized_devices (deviceId TEXT NOT NULL, householdId TEXT NOT NULL, displayName TEXT NOT NULL, lastSeenAt INTEGER NOT NULL, revoked INTEGER NOT NULL, PRIMARY KEY(deviceId))")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sync_operations ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS task_history (normalizedTitle TEXT NOT NULL, title TEXT NOT NULL, notes TEXT NOT NULL, assignmentType TEXT NOT NULL, personIdsJson TEXT NOT NULL, groupId TEXT, dueTimeMinutes INTEGER, reminderMinutesBefore INTEGER, recurrence TEXT NOT NULL, usageCount INTEGER NOT NULL, lastUsedAt INTEGER NOT NULL, PRIMARY KEY(normalizedTitle))")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceSeriesId TEXT")
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN completedByGroupId TEXT")
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shopping_products ADD COLUMN imageBase64 TEXT")
    }
}

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS contacts (id TEXT NOT NULL, householdId TEXT NOT NULL, category TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, phone TEXT NOT NULL, alternatePhone TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE contacts_new (id TEXT NOT NULL, householdId TEXT NOT NULL, category TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, phone TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("INSERT INTO contacts_new (id, householdId, category, name, normalizedName, phone, deleted, createdAt, updatedAt, version, updatedByDevice) SELECT id, householdId, category, name, normalizedName, phone, deleted, createdAt, updatedAt, version, updatedByDevice FROM contacts")
        db.execSQL("DROP TABLE contacts")
        db.execSQL("ALTER TABLE contacts_new RENAME TO contacts")
    }
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS contact_categories (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
    }
}

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS calendar_places (id TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, PRIMARY KEY(id))")
    }
}

val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN householdId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE calendar_places ADD COLUMN householdId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE calendar_places ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE weekly_menu_items ADD COLUMN householdId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE weekly_menu_items ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE calendar_events RENAME COLUMN reminderMinutesBefore TO reminderDaysBefore")
        db.execSQL("UPDATE calendar_events SET reminderDaysBefore = CASE WHEN reminderDaysBefore IS NULL THEN NULL WHEN reminderDaysBefore <= 0 THEN 0 ELSE CAST((reminderDaysBefore + 1439) / 1440 AS INTEGER) END")
    }
}

val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shopping_lists ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE shopping_catalog ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE people ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE household_groups ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS dishes (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, mealType TEXT NOT NULL, imageBase64 TEXT, recipe TEXT NOT NULL, preparationMinutes INTEGER, servings INTEGER, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dishes_householdId ON dishes (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dishes_normalizedName ON dishes (normalizedName)")
        db.execSQL("CREATE TABLE IF NOT EXISTS dish_ingredients (id TEXT NOT NULL, dishId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, quantity REAL, unit TEXT NOT NULL, sortOrder INTEGER NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dish_ingredients_dishId ON dish_ingredients (dishId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dish_ingredients_normalizedName ON dish_ingredients (normalizedName)")
    }
}

val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE weekly_menu_items ADD COLUMN dishId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_dishId ON weekly_menu_items (dishId)")
    }
}

val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dish_ingredients ADD COLUMN variantId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dish_ingredients_variantId ON dish_ingredients (variantId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS dish_variants (id TEXT NOT NULL, dishId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, recipe TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dish_variants_dishId ON dish_variants (dishId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_dish_variants_normalizedName ON dish_variants (normalizedName)")
    }
}

val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE weekly_menu_items ADD COLUMN variantId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_variantId ON weekly_menu_items (variantId)")
    }
}

val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS menu_templates (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_templates_householdId ON menu_templates (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_templates_normalizedName ON menu_templates (normalizedName)")
        db.execSQL("CREATE TABLE IF NOT EXISTS menu_template_items (templateId TEXT NOT NULL, dayOfWeek INTEGER NOT NULL, mealSlot TEXT NOT NULL, dishId TEXT, variantId TEXT, title TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(templateId, dayOfWeek, mealSlot))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_template_items_templateId ON menu_template_items (templateId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_template_items_dishId ON menu_template_items (dishId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_template_items_variantId ON menu_template_items (variantId)")
    }
}

val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS menu_history_items (id TEXT NOT NULL, householdId TEXT NOT NULL, weekStartEpochDay INTEGER NOT NULL, dayOfWeek INTEGER NOT NULL, mealSlot TEXT NOT NULL, dishId TEXT, variantId TEXT, title TEXT NOT NULL, notes TEXT NOT NULL, completed INTEGER NOT NULL, completedAt INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_history_items_householdId ON menu_history_items (householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_history_items_weekStartEpochDay ON menu_history_items (weekStartEpochDay)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_history_items_dishId ON menu_history_items (dishId)")
    }
}

val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dishes ADD COLUMN category TEXT NOT NULL DEFAULT 'Sin categoria'")
        db.execSQL("ALTER TABLE dishes ADD COLUMN recipeSteps TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_31_32 = object : Migration(31, 32) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN participantIdsJson TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN recurrenceType TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN recurrenceInterval INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN recurrenceWeekdays TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN recurrenceUntil INTEGER")
    }
}

val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS calendar_event_exceptions (seriesId TEXT NOT NULL, occurrenceDate INTEGER NOT NULL, householdId TEXT NOT NULL, title TEXT NOT NULL, notes TEXT NOT NULL, location TEXT NOT NULL, startAt INTEGER NOT NULL, endAt INTEGER NOT NULL, allDay INTEGER NOT NULL, participantIdsJson TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(seriesId, occurrenceDate))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_event_exceptions_seriesId ON calendar_event_exceptions (seriesId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_event_exceptions_householdId ON calendar_event_exceptions (householdId)")
    }
}

val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE calendar_events ADD COLUMN recurrenceCustomUnit TEXT NOT NULL DEFAULT 'DAYS'")
    }
}

val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dishes ADD COLUMN collection TEXT NOT NULL DEFAULT 'MENU'")
        normalizeDishesTable(db)
    }
}

val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Also repair databases that were already left at version 35 by the
        // previous migration before the app was updated.
        normalizeDishesTable(db)
        db.execSQL("CREATE TABLE IF NOT EXISTS recipe_categories (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_recipe_categories_normalizedName ON recipe_categories (normalizedName)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_recipe_categories_householdId ON recipe_categories (householdId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS recipe_category_links (dishId TEXT NOT NULL, categoryId TEXT NOT NULL, deleted INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(dishId, categoryId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_recipe_category_links_categoryId ON recipe_category_links (categoryId)")
    }
}

val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        normalizeDishesTable(db)
    }
}

val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dishes ADD COLUMN preparationRequired INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS economy_categories (id TEXT NOT NULL, householdId TEXT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_economy_categories_householdId_normalizedName_type ON economy_categories(householdId, normalizedName, type)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_categories_householdId ON economy_categories(householdId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS economy_movements (id TEXT NOT NULL, householdId TEXT NOT NULL, type TEXT NOT NULL, amountCents INTEGER NOT NULL, categoryId TEXT NOT NULL, dateEpochDay INTEGER NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_householdId ON economy_movements(householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_dateEpochDay ON economy_movements(dateEpochDay)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_categoryId ON economy_movements(categoryId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS economy_monthly_targets (householdId TEXT NOT NULL, monthKey TEXT NOT NULL, targetCents INTEGER NOT NULL, minimumCents INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(householdId, monthKey))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_monthly_targets_householdId ON economy_monthly_targets(householdId)")
    }
}

val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE authorized_devices ADD COLUMN assignedPersonId TEXT")
        db.execSQL("ALTER TABLE authorized_devices ADD COLUMN associationUpdatedAt INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS economy_settings (householdId TEXT NOT NULL, fiscalStartMonth INTEGER NOT NULL DEFAULT 1, currency TEXT NOT NULL DEFAULT 'EUR', updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(householdId))")
    }
}

val MIGRATION_41_42 = object : Migration(41, 42) {
    override fun migrate(db: SupportSQLiteDatabase) {
        normalizeWeeklyMenuTable(db)
        db.execSQL("ALTER TABLE economy_settings ADD COLUMN targetCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE economy_settings ADD COLUMN minimumCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("INSERT INTO economy_settings (householdId, fiscalStartMonth, currency, targetCents, minimumCents, updatedAt, version, updatedByDevice) SELECT t.householdId, 1, 'EUR', t.targetCents, t.minimumCents, t.updatedAt, t.version, t.updatedByDevice FROM economy_monthly_targets t WHERE NOT EXISTS (SELECT 1 FROM economy_monthly_targets newer WHERE newer.householdId = t.householdId AND (newer.updatedAt > t.updatedAt OR (newer.updatedAt = t.updatedAt AND newer.monthKey > t.monthKey))) AND NOT EXISTS (SELECT 1 FROM economy_settings s WHERE s.householdId = t.householdId)")
        db.execSQL("UPDATE economy_settings SET targetCents = COALESCE((SELECT targetCents FROM economy_monthly_targets t WHERE t.householdId = economy_settings.householdId ORDER BY t.updatedAt DESC, t.monthKey DESC LIMIT 1), 0), minimumCents = COALESCE((SELECT minimumCents FROM economy_monthly_targets t WHERE t.householdId = economy_settings.householdId ORDER BY t.updatedAt DESC, t.monthKey DESC LIMIT 1), 0)")
    }
}

val MIGRATION_42_43 = object : Migration(42, 43) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trips (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, destination TEXT NOT NULL, startDate INTEGER, endDate INTEGER, participantIdsJson TEXT NOT NULL, coverImageBase64 TEXT, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trips_householdId ON trips(householdId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trips_deleted ON trips(deleted)")
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_preparation (id TEXT NOT NULL, tripId TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, dueDate INTEGER, completed INTEGER NOT NULL, catalogId TEXT, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_preparation_tripId ON trip_preparation(tripId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_preparation_deleted ON trip_preparation(deleted)")
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_luggage (id TEXT NOT NULL, tripId TEXT NOT NULL, name TEXT NOT NULL, quantity INTEGER NOT NULL, prepared INTEGER NOT NULL, sourceKey TEXT, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_luggage_tripId ON trip_luggage(tripId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_luggage_deleted ON trip_luggage(deleted)")
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_activities (id TEXT NOT NULL, tripId TEXT NOT NULL, dayIndex INTEGER NOT NULL, startMinutes INTEGER, title TEXT NOT NULL, type TEXT NOT NULL, location TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_activities_tripId ON trip_activities(tripId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_activities_dayIndex ON trip_activities(dayIndex)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_activities_deleted ON trip_activities(deleted)")
    }
}

val MIGRATION_43_44 = object : Migration(43, 44) {
    override fun migrate(db: SupportSQLiteDatabase) {
    }
}

val MIGRATION_44_45 = object : Migration(44, 45) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN dateEpochDay INTEGER")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN endMinutes INTEGER")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN durationMinutes INTEGER")
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_catalog_decisions (tripId TEXT NOT NULL, catalogId TEXT NOT NULL, state TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(tripId, catalogId))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_catalog_decisions_tripId ON trip_catalog_decisions(tripId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_catalog_decisions_deleted ON trip_catalog_decisions(deleted)")
    }
}

val MIGRATION_45_46 = object : Migration(45, 46) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_preparation ADD COLUMN activeCatalogKey TEXT")
        db.execSQL("ALTER TABLE trip_luggage ADD COLUMN activeSourceKey TEXT")
        db.execSQL("UPDATE trip_preparation SET activeCatalogKey = catalogId WHERE deleted = 0 AND catalogId IS NOT NULL")
        db.execSQL("UPDATE trip_luggage SET activeSourceKey = sourceKey WHERE deleted = 0 AND sourceKey IS NOT NULL")
        resolveTripPreparationDuplicates(db)
        resolveTripLuggageDuplicates(db)
        db.execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_catalogId_active")
        db.execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_sourceKey_active")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_preparation_tripId_activeCatalogKey ON trip_preparation(tripId, activeCatalogKey)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_luggage_tripId_activeSourceKey ON trip_luggage(tripId, activeSourceKey)")
    }
}

val MIGRATION_46_47 = object : Migration(46, 47) {
    override fun migrate(db: SupportSQLiteDatabase) {
        resolveTripPreparationDuplicates(db)
        resolveTripLuggageDuplicates(db)
        db.execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_activeCatalogKey")
        db.execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_activeSourceKey")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_preparation_tripId_activeCatalogKey ON trip_preparation(tripId, activeCatalogKey)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_luggage_tripId_activeSourceKey ON trip_luggage(tripId, activeSourceKey)")
    }
}

private fun resolveTripPreparationDuplicates(db: SupportSQLiteDatabase) {
    db.execSQL("""
        UPDATE trip_preparation AS loser
        SET deleted = 1, activeCatalogKey = NULL, version = version + 1
        WHERE loser.deleted = 0 AND loser.activeCatalogKey IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM trip_preparation AS winner
            WHERE winner.deleted = 0
              AND winner.activeCatalogKey = loser.activeCatalogKey
              AND winner.tripId = loser.tripId
              AND (
                winner.version > loser.version OR
                (winner.version = loser.version AND winner.updatedAt > loser.updatedAt) OR
                (winner.version = loser.version AND winner.updatedAt = loser.updatedAt AND winner.updatedByDevice > loser.updatedByDevice) OR
                (winner.version = loser.version AND winner.updatedAt = loser.updatedAt AND winner.updatedByDevice = loser.updatedByDevice AND winner.id > loser.id)
              )
          )
    """.trimIndent())
}

private fun resolveTripLuggageDuplicates(db: SupportSQLiteDatabase) {
    db.execSQL("""
        UPDATE trip_luggage AS loser
        SET deleted = 1, activeSourceKey = NULL, version = version + 1
        WHERE loser.deleted = 0 AND loser.activeSourceKey IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM trip_luggage AS winner
            WHERE winner.deleted = 0
              AND winner.activeSourceKey = loser.activeSourceKey
              AND winner.tripId = loser.tripId
              AND (
                winner.version > loser.version OR
                (winner.version = loser.version AND winner.updatedAt > loser.updatedAt) OR
                (winner.version = loser.version AND winner.updatedAt = loser.updatedAt AND winner.updatedByDevice > loser.updatedByDevice) OR
                (winner.version = loser.version AND winner.updatedAt = loser.updatedAt AND winner.updatedByDevice = loser.updatedByDevice AND winner.id > loser.id)
              )
          )
    """.trimIndent())
}

val MIGRATION_47_48 = object : Migration(47, 48) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_repair_pending (entityType TEXT NOT NULL, entityId TEXT NOT NULL, PRIMARY KEY(entityType, entityId))")
        db.execSQL("INSERT OR IGNORE INTO trip_repair_pending(entityType, entityId) SELECT 'trip_preparation', id FROM trip_preparation")
        db.execSQL("INSERT OR IGNORE INTO trip_repair_pending(entityType, entityId) SELECT 'trip_luggage', id FROM trip_luggage")
        // Remove the old active-key indexes before normalizing keys. Legacy databases
        // can contain duplicates that would otherwise fail during the UPDATE.
        db.execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_activeCatalogKey")
        db.execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_activeSourceKey")
        db.execSQL("UPDATE trip_preparation SET activeCatalogKey = NULL WHERE deleted = 1")
        db.execSQL("UPDATE trip_luggage SET activeSourceKey = NULL WHERE deleted = 1")
        db.execSQL("UPDATE trip_preparation SET deleted = 1, activeCatalogKey = NULL, version = version + 1 WHERE deleted = 0 AND EXISTS (SELECT 1 FROM trips WHERE trips.id = trip_preparation.tripId AND trips.deleted = 1)")
        db.execSQL("UPDATE trip_luggage SET deleted = 1, activeSourceKey = NULL, version = version + 1 WHERE deleted = 0 AND EXISTS (SELECT 1 FROM trips WHERE trips.id = trip_luggage.tripId AND trips.deleted = 1)")
        db.execSQL("UPDATE trip_preparation SET activeCatalogKey = catalogId WHERE deleted = 0")
        db.execSQL("UPDATE trip_luggage SET activeSourceKey = sourceKey WHERE deleted = 0")
        resolveTripPreparationDuplicates(db)
        resolveTripLuggageDuplicates(db)
        db.execSQL("DROP INDEX IF EXISTS index_trip_preparation_tripId_activeCatalogKey")
        db.execSQL("DROP INDEX IF EXISTS index_trip_luggage_tripId_activeSourceKey")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_preparation_tripId_activeCatalogKey ON trip_preparation(tripId, activeCatalogKey)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_luggage_tripId_activeSourceKey ON trip_luggage(tripId, activeSourceKey)")
    }
}

private fun normalizeWeeklyMenuTable(db: SupportSQLiteDatabase) {
    // Older migrations added defaults that are not part of the current Room entity.
    // Rebuilding the table keeps the data while making the schema match Room exactly.
    db.execSQL("CREATE TABLE weekly_menu_items_new (id TEXT NOT NULL, householdId TEXT NOT NULL DEFAULT '', dayOfWeek INTEGER NOT NULL, mealSlot TEXT NOT NULL, dishId TEXT, variantId TEXT, title TEXT NOT NULL, normalizedTitle TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, PRIMARY KEY(id))")
    db.execSQL("INSERT INTO weekly_menu_items_new (id, householdId, dayOfWeek, mealSlot, dishId, variantId, title, normalizedTitle, notes, deleted, createdAt, updatedAt, version, updatedByDevice) SELECT id, householdId, dayOfWeek, mealSlot, dishId, variantId, title, normalizedTitle, notes, deleted, createdAt, updatedAt, version, updatedByDevice FROM weekly_menu_items")
    db.execSQL("DROP TABLE weekly_menu_items")
    db.execSQL("ALTER TABLE weekly_menu_items_new RENAME TO weekly_menu_items")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_deleted ON weekly_menu_items (deleted)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_dayOfWeek ON weekly_menu_items (dayOfWeek)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_mealSlot ON weekly_menu_items (mealSlot)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_normalizedTitle ON weekly_menu_items (normalizedTitle)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_dishId ON weekly_menu_items (dishId)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_menu_items_variantId ON weekly_menu_items (variantId)")
}

private fun normalizeDishesTable(db: SupportSQLiteDatabase) {
    // Rebuild the table so SQLite does not retain migration-only defaults
    // that Room does not declare in DishEntity.
    db.execSQL("CREATE TABLE dishes_new (id TEXT NOT NULL, householdId TEXT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, category TEXT NOT NULL, mealType TEXT NOT NULL, imageBase64 TEXT, recipe TEXT NOT NULL, recipeSteps TEXT NOT NULL, preparationMinutes INTEGER, servings INTEGER, notes TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, version INTEGER NOT NULL, updatedByDevice TEXT NOT NULL, collection TEXT NOT NULL, PRIMARY KEY(id))")
    db.execSQL("INSERT INTO dishes_new (id, householdId, name, normalizedName, category, mealType, imageBase64, recipe, recipeSteps, preparationMinutes, servings, notes, deleted, createdAt, updatedAt, version, updatedByDevice, collection) SELECT id, householdId, name, normalizedName, category, mealType, imageBase64, recipe, recipeSteps, preparationMinutes, servings, notes, deleted, createdAt, updatedAt, version, updatedByDevice, collection FROM dishes")
    db.execSQL("DROP TABLE dishes")
    db.execSQL("ALTER TABLE dishes_new RENAME TO dishes")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_dishes_householdId ON dishes (householdId)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_dishes_normalizedName ON dishes (normalizedName)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_dishes_collection ON dishes (collection)")
}

val MIGRATION_48_49 = object : Migration(48, 49) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_preparation ADD COLUMN assignedPersonId TEXT")
    }
}

val MIGRATION_49_50 = object : Migration(49, 50) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_luggage ADD COLUMN category TEXT NOT NULL DEFAULT 'Otros'")
    }
}

val MIGRATION_50_51 = object : Migration(50, 51) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_services` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `serviceType` TEXT NOT NULL, `title` TEXT NOT NULL, `provider` TEXT NOT NULL, `confirmationCode` TEXT NOT NULL, `startDate` INTEGER, `endDate` INTEGER, `startMinutes` INTEGER, `endMinutes` INTEGER, `location` TEXT NOT NULL, `contactPhone` TEXT NOT NULL, `contactEmail` TEXT NOT NULL, `notes` TEXT NOT NULL, `participantsJson` TEXT NOT NULL, `currencyCode` TEXT NOT NULL, `totalAmountMinor` INTEGER, `paidAmountMinor` INTEGER, `paymentDueDate` INTEGER, `cancellationInfo` TEXT NOT NULL, `linksJson` TEXT NOT NULL, `relatedActivityIdsJson` TEXT NOT NULL, `relatedPreparationIdsJson` TEXT NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_services_tripId` ON `trip_services` (`tripId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_services_deleted` ON `trip_services` (`deleted`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_service_documents` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `serviceId` TEXT NOT NULL, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `byteSize` INTEGER NOT NULL, `sha256` TEXT NOT NULL, `localPath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_service_documents_tripId` ON `trip_service_documents` (`tripId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_service_documents_serviceId` ON `trip_service_documents` (`serviceId`)")
    }
}

val MIGRATION_51_52 = object : Migration(51, 52) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN coverAttachmentId TEXT")
        db.execSQL("ALTER TABLE trips ADD COLUMN coverCropScale REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE trips ADD COLUMN coverCropOffsetX REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE trips ADD COLUMN coverCropOffsetY REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE trip_service_documents ADD COLUMN attachmentId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE trip_service_documents ADD COLUMN cleanupPending INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_attachments` (`id` TEXT NOT NULL, `householdId` TEXT NOT NULL, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `byteSize` INTEGER NOT NULL, `sha256` TEXT NOT NULL, `localReference` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `cleanupPending` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_attachments_householdId` ON `trip_attachments` (`householdId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_attachments_deleted` ON `trip_attachments` (`deleted`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_attachments_cleanupPending` ON `trip_attachments` (`cleanupPending`)")
        db.execSQL("UPDATE trip_service_documents SET attachmentId = id")
        // The previous importer generated UUID file names under filesDir/trip-attachments.
        db.execSQL("UPDATE trip_service_documents SET localPath = id")
        db.execSQL("UPDATE trip_service_documents SET cleanupPending = deleted")
        db.execSQL("INSERT INTO trip_attachments (id, householdId, displayName, mimeType, byteSize, sha256, localReference, createdAt, deleted, cleanupPending) SELECT d.id, t.householdId, d.displayName, d.mimeType, d.byteSize, d.sha256, d.id, d.createdAt, d.deleted, d.deleted FROM trip_service_documents d JOIN trips t ON t.id = d.tripId")
    }
}

val MIGRATION_52_53 = object : Migration(52, 53) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_service_documents ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE trip_service_documents ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE trip_service_documents ADD COLUMN updatedByDevice TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE trip_service_documents SET updatedAt = createdAt WHERE updatedAt = 0")
    }
}

val MIGRATION_53_54 = object : Migration(53, 54) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN completed INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN endsNextDay INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN durationIsManual INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE trip_activities SET endsNextDay = 1 WHERE startMinutes IS NOT NULL AND endMinutes IS NOT NULL AND endMinutes <= startMinutes AND durationMinutes = (1440 - startMinutes + endMinutes)")
        db.execSQL("UPDATE trip_activities SET durationIsManual = 1 WHERE durationMinutes IS NOT NULL AND (startMinutes IS NULL OR endMinutes IS NULL)")
    }
}

val MIGRATION_54_55 = object : Migration(54, 55) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN photoAttachmentId TEXT")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN locationLatitude REAL")
        db.execSQL("ALTER TABLE trip_activities ADD COLUMN locationLongitude REAL")
    }
}

val MIGRATION_55_56 = object : Migration(55, 56) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trip_services ADD COLUMN detailsJson TEXT NOT NULL DEFAULT '{}' ")
    }
}

val MIGRATION_56_57 = object : Migration(56, 57) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE economy_settings ADD COLUMN initialSavingsCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE economy_settings ADD COLUMN savingsStartMonthKey TEXT")
    }
}

val MIGRATION_57_58 = object : Migration(57, 58) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN origin TEXT NOT NULL DEFAULT 'ORDINARY'")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN refundOfMovementId TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN effectiveDateEpochDay INTEGER")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN concept TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_householdId_origin_dateEpochDay ON economy_movements(householdId, origin, dateEpochDay)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_refundOfMovementId ON economy_movements(refundOfMovementId)")
    }
}

val MIGRATION_58_59 = object : Migration(58, 59) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN budgetAmountMinor INTEGER")
        db.execSQL("ALTER TABLE trips ADD COLUMN budgetCurrencyCode TEXT NOT NULL DEFAULT 'EUR'")
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_additional_expenses` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `concept` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `currencyCode` TEXT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `notes` TEXT NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_additional_expenses_tripId` ON `trip_additional_expenses` (`tripId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_additional_expenses_deleted` ON `trip_additional_expenses` (`deleted`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_additional_expenses_dateEpochDay` ON `trip_additional_expenses` (`dateEpochDay`)")
    }
}

val MIGRATION_59_60 = object : Migration(59, 60) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripId TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripServiceId TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripNameSnapshot TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripServiceTitleSnapshot TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripOriginalAmountMinor INTEGER")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN tripOriginalCurrencyCode TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN legacyTripExpenseId TEXT")
        db.execSQL("ALTER TABLE economy_movements ADD COLUMN legacyServicePaidMinor INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_economy_movements_householdId_legacyTripExpenseId ON economy_movements(householdId, legacyTripExpenseId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_householdId_tripId_deleted_effectiveDateEpochDay ON economy_movements(householdId, tripId, deleted, effectiveDateEpochDay)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_movements_householdId_tripServiceId_deleted ON economy_movements(householdId, tripServiceId, deleted)")
        db.execSQL("ALTER TABLE trip_services ADD COLUMN cancelled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE trip_services ADD COLUMN legacyPaidReconciledMinor INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_60_61 = object : Migration(60, 61) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_information` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `name` TEXT NOT NULL, `information` TEXT NOT NULL, `position` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_information_tripId` ON `trip_information` (`tripId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_information_deleted` ON `trip_information` (`deleted`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_information_tripId_position` ON `trip_information` (`tripId`, `position`)")
    }
}

val MIGRATION_61_62 = object : Migration(61, 62) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `plans` (`id` TEXT NOT NULL, `householdId` TEXT NOT NULL, `name` TEXT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `participantIdsJson` TEXT NOT NULL, `departureMinutes` INTEGER, `coverAttachmentId` TEXT, `showInAgenda` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_householdId` ON `plans` (`householdId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_dateEpochDay` ON `plans` (`dateEpochDay`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_deleted` ON `plans` (`deleted`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `plan_activities` (`id` TEXT NOT NULL, `planId` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `startMinutes` INTEGER, `endMinutes` INTEGER, `location` TEXT NOT NULL, `latitude` REAL, `longitude` REAL, `notes` TEXT NOT NULL, `completed` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_activities_planId` ON `plan_activities` (`planId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_activities_deleted` ON `plan_activities` (`deleted`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `plan_preparation` (`id` TEXT NOT NULL, `planId` TEXT NOT NULL, `name` TEXT NOT NULL, `completed` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_preparation_planId` ON `plan_preparation` (`planId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_preparation_deleted` ON `plan_preparation` (`deleted`)")
    }
}

val MIGRATION_62_63 = object : Migration(62, 63) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `plans` ADD COLUMN `coverCropScale` REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE `plans` ADD COLUMN `coverCropOffsetX` REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE `plans` ADD COLUMN `coverCropOffsetY` REAL NOT NULL DEFAULT 0.0")
    }
}

val MIGRATION_63_64 = object : Migration(63, 64) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `plan_activity_captures` (`id` TEXT NOT NULL, `activityId` TEXT NOT NULL, `attachmentId` TEXT NOT NULL, `thumbnailAttachmentId` TEXT NOT NULL, `position` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`activityId`) REFERENCES `plan_activities`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, FOREIGN KEY(`attachmentId`) REFERENCES `trip_attachments`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, FOREIGN KEY(`thumbnailAttachmentId`) REFERENCES `trip_attachments`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_activity_captures_activityId` ON `plan_activity_captures` (`activityId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_activity_captures_deleted` ON `plan_activity_captures` (`deleted`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_plan_activity_captures_attachmentId` ON `plan_activity_captures` (`attachmentId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_plan_activity_captures_thumbnailAttachmentId` ON `plan_activity_captures` (`thumbnailAttachmentId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_activity_captures` (`id` TEXT NOT NULL, `activityId` TEXT NOT NULL, `attachmentId` TEXT NOT NULL, `thumbnailAttachmentId` TEXT NOT NULL, `position` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `version` INTEGER NOT NULL, `updatedByDevice` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`activityId`) REFERENCES `trip_activities`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, FOREIGN KEY(`attachmentId`) REFERENCES `trip_attachments`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, FOREIGN KEY(`thumbnailAttachmentId`) REFERENCES `trip_attachments`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_activity_captures_activityId` ON `trip_activity_captures` (`activityId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_activity_captures_deleted` ON `trip_activity_captures` (`deleted`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trip_activity_captures_attachmentId` ON `trip_activity_captures` (`attachmentId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trip_activity_captures_thumbnailAttachmentId` ON `trip_activity_captures` (`thumbnailAttachmentId`)")
    }
}

val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44, MIGRATION_44_45, MIGRATION_45_46, MIGRATION_46_47, MIGRATION_47_48, MIGRATION_48_49, MIGRATION_49_50, MIGRATION_50_51, MIGRATION_51_52, MIGRATION_52_53, MIGRATION_53_54, MIGRATION_54_55, MIGRATION_55_56, MIGRATION_56_57, MIGRATION_57_58, MIGRATION_58_59, MIGRATION_59_60, MIGRATION_60_61, MIGRATION_61_62, MIGRATION_62_63, MIGRATION_63_64)
