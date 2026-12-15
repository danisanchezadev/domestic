package com.majyd.casa.data.local.entities

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "trip_catalog_decisions",
    primaryKeys = ["tripId", "catalogId"],
    indices = [Index("tripId"), Index("deleted")],
)
data class TripCatalogDecisionEntity(
    val tripId: String,
    val catalogId: String,
    val state: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)
