package com.majyd.casa.sync

/** Keeps parent records ahead of dependent records without reordering peers of one type. */
internal object SyncDependencyOrder {
    fun sort(operations: List<SyncOperation>): List<SyncOperation> = operations.sortedBy { operation ->
        when (operation.entityType) {
            "person" -> 0
            "group" -> 1
            "device_person" -> 2
            "trip" -> 3
            "plan", "trip_service", "trip_additional_expense", "trip_information" -> 4
            "plan_activity", "plan_preparation" -> 5
            else -> 5
        }
    }
}
