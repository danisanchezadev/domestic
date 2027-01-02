package com.majyd.casa.data.local.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "plan_activity_captures",
    foreignKeys = [
        ForeignKey(PlanActivityEntity::class, ["id"], ["activityId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(TripAttachmentEntity::class, ["id"], ["attachmentId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(TripAttachmentEntity::class, ["id"], ["thumbnailAttachmentId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("activityId"), Index("deleted"), Index(value = ["attachmentId"], unique = true), Index(value = ["thumbnailAttachmentId"], unique = true)],
)
data class PlanActivityCaptureEntity(
    @PrimaryKey val id: String,
    val activityId: String,
    val attachmentId: String,
    val thumbnailAttachmentId: String,
    val position: Int,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

@Entity(
    tableName = "trip_activity_captures",
    foreignKeys = [
        ForeignKey(TripActivityEntity::class, ["id"], ["activityId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(TripAttachmentEntity::class, ["id"], ["attachmentId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(TripAttachmentEntity::class, ["id"], ["thumbnailAttachmentId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("activityId"), Index("deleted"), Index(value = ["attachmentId"], unique = true), Index(value = ["thumbnailAttachmentId"], unique = true)],
)
data class TripActivityCaptureEntity(
    @PrimaryKey val id: String,
    val activityId: String,
    val attachmentId: String,
    val thumbnailAttachmentId: String,
    val position: Int,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

data class ActivityCaptureStoredRow(
    val id: String,
    val activityId: String,
    val attachmentId: String,
    val thumbnailAttachmentId: String,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    @Embedded(prefix = "original_") val original: TripAttachmentEntity,
    @Embedded(prefix = "thumbnail_") val thumbnail: TripAttachmentEntity,
)

data class ActivityCaptureCountRow(val ownerType: String, val activityId: String, val count: Int)
