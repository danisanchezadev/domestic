package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.TripRepairPendingEntity

@Dao
interface TripRepairPendingDao {
    @Query("SELECT * FROM trip_repair_pending ORDER BY entityType, entityId")
    suspend fun all(): List<TripRepairPendingEntity>

    @Upsert
    suspend fun upsert(item: TripRepairPendingEntity)

    @Query("DELETE FROM trip_repair_pending WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun delete(entityType: String, entityId: String)
}
