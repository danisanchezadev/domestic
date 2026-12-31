package com.majyd.casa.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "trips", indices = [Index("householdId"), Index("deleted")])
data class TripEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val destination: String,
    val startDate: Long?,
    val endDate: Long?,
    val participantIdsJson: String,
    val coverImageBase64: String?,
    val notes: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val coverAttachmentId: String? = null,
    @ColumnInfo(defaultValue = "1.0") val coverCropScale: Float = 1f,
    @ColumnInfo(defaultValue = "0.0") val coverCropOffsetX: Float = 0f,
    @ColumnInfo(defaultValue = "0.0") val coverCropOffsetY: Float = 0f,
    // Published in Room v59; keep inert legacy columns so existing values survive updates without an unsafe table rebuild.
    @ColumnInfo(name = "budgetAmountMinor") val legacyBudgetAmountMinor: Long? = null,
    @ColumnInfo(name = "budgetCurrencyCode", defaultValue = "'EUR'") val legacyBudgetCurrencyCode: String = "EUR",
)

@Entity(tableName = "trip_preparation", indices = [Index("tripId"), Index("deleted"), Index(value = ["tripId", "activeCatalogKey"], unique = true)])
data class TripPreparationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val category: String,
    val description: String,
    val dueDate: Long?,
    val completed: Boolean,
    val catalogId: String?,
    val activeCatalogKey: String?,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val assignedPersonId: String? = null,
)

@Entity(tableName = "trip_luggage", indices = [Index("tripId"), Index("deleted"), Index(value = ["tripId", "activeSourceKey"], unique = true)])
data class TripLuggageEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val quantity: Int,
    val prepared: Boolean,
    val sourceKey: String?,
    val activeSourceKey: String?,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    @ColumnInfo(defaultValue = "'Otros'") val category: String = "Otros",
)

@Entity(tableName = "trip_activities", indices = [Index("tripId"), Index("dayIndex"), Index("deleted")])
data class TripActivityEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val dayIndex: Int,
    val startMinutes: Int?,
    val title: String,
    val type: String,
    val location: String,
    val notes: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    val dateEpochDay: Long? = null,
    val endMinutes: Int? = null,
    val durationMinutes: Int? = null,
    @ColumnInfo(defaultValue = "0") val completed: Boolean = false,
    @ColumnInfo(defaultValue = "0") val endsNextDay: Boolean = false,
    @ColumnInfo(defaultValue = "0") val durationIsManual: Boolean = false,
    val photoAttachmentId: String? = null,
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
)

@Entity(tableName = "trip_information", indices = [Index("tripId"), Index("deleted"), Index(value = ["tripId", "position"])])
data class TripInformationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val information: String,
    val position: Int,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)

@Entity(tableName = "trip_services", indices = [Index("tripId"), Index("deleted")])
data class TripServiceEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val serviceType: String,
    val title: String,
    val provider: String,
    val confirmationCode: String,
    val startDate: Long?,
    val endDate: Long?,
    val startMinutes: Int?,
    val endMinutes: Int?,
    val location: String,
    val contactPhone: String,
    val contactEmail: String,
    val notes: String,
    val participantsJson: String,
    val currencyCode: String,
    val totalAmountMinor: Long?,
    val paidAmountMinor: Long?,
    val paymentDueDate: Long?,
    val cancellationInfo: String,
    val linksJson: String,
    val relatedActivityIdsJson: String,
    val relatedPreparationIdsJson: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
    @ColumnInfo(defaultValue = "'{}'") val detailsJson: String = "{}",
    @ColumnInfo(defaultValue = "0") val cancelled: Boolean = false,
    @ColumnInfo(defaultValue = "0") val legacyPaidReconciledMinor: Long = 0L,
)

@Entity(tableName = "trip_service_documents", indices = [Index("tripId"), Index("serviceId")])
data class TripServiceDocumentEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val serviceId: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val localPath: String,
    val createdAt: Long,
    val deleted: Boolean,
    @ColumnInfo(defaultValue = "''") val attachmentId: String = id,
    @ColumnInfo(defaultValue = "0") val cleanupPending: Boolean = false,
    @ColumnInfo(defaultValue = "1") val version: Long = 1,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = createdAt,
    @ColumnInfo(defaultValue = "''") val updatedByDevice: String = "",
)

@Entity(tableName = "trip_attachments", indices = [Index("householdId"), Index("deleted"), Index("cleanupPending")])
data class TripAttachmentEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val localReference: String,
    val createdAt: Long,
    val deleted: Boolean,
    val cleanupPending: Boolean,
)

@Entity(tableName = "trip_additional_expenses", indices = [Index("tripId"), Index("deleted"), Index("dateEpochDay")])
data class TripAdditionalExpenseEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val concept: String,
    val amountMinor: Long,
    val currencyCode: String,
    val dateEpochDay: Long,
    val notes: String,
    val deleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long,
    val updatedByDevice: String,
)
