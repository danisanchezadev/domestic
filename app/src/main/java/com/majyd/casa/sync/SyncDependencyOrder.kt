package com.majyd.casa.sync

/** Keeps trip owners ahead of dependent trip-service records without reordering peers of one type. */
internal object SyncDependencyOrder {
    fun sort(operations: List<SyncOperation>): List<SyncOperation> = operations.sortedBy { operation ->
        when (operation.entityType) {
            "person" -> 0
            "group" -> 1
            "device_person" -> 2
            "trip" -> 3
            "trip_service" -> 4
            else -> 5
        }
    }
}
