package com.majyd.casa.data.local.entities

import androidx.room.Entity

@Entity(tableName = "trip_repair_pending", primaryKeys = ["entityType", "entityId"])
data class TripRepairPendingEntity(
    val entityType: String,
    val entityId: String,
)
