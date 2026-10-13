package com.vetoer.recordall.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "charge_records",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicle_id"],
            onDelete = ForeignKey.NO_ACTION
        )
    ],
    indices = [
        Index(value = ["vehicle_id", "occurred_at"])
    ]
)
data class ChargeRecordEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Instant,
    @ColumnInfo(name = "time_zone_id") val timeZoneId: String,
    @ColumnInfo(name = "odometer_km") val odometerKm: Double,
    @ColumnInfo(name = "soc_before") val socBefore: Int,
    @ColumnInfo(name = "soc_after") val socAfter: Int,
    @ColumnInfo(name = "cost_cents") val costCents: Long,
    @ColumnInfo(name = "charge_type") val chargeType: String,
    @ColumnInfo(name = "missed_previous") val missedPrevious: Boolean,
    val location: String?,
    val note: String?,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant?,
    val version: Long,
    @ColumnInfo(name = "sync_state") val syncState: String
)
