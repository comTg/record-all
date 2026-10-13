package com.vetoer.recordall.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * 用车模块的独立 DAO。新增行用普通 [Insert](冲突即报错):
 * `vehicles` 有子表外键,REPLACE 会先删后插父行,不能拿来做更新。
 */
@Dao
interface VehicleDao {
    @Query(
        """
        SELECT *
        FROM vehicles
        WHERE deleted_at IS NULL
        ORDER BY created_at ASC
        """
    )
    fun observeVehicles(): Flow<List<VehicleEntity>>

    @Query(
        """
        SELECT *
        FROM charge_records
        WHERE vehicle_id = :vehicleId
            AND deleted_at IS NULL
        ORDER BY occurred_at ASC, odometer_km ASC
        """
    )
    fun observeChargeRecords(vehicleId: String): Flow<List<ChargeRecordEntity>>

    @Query(
        """
        SELECT *
        FROM charge_records
        WHERE deleted_at IS NULL
        ORDER BY occurred_at ASC, odometer_km ASC
        """
    )
    fun observeAllChargeRecords(): Flow<List<ChargeRecordEntity>>

    @Insert
    suspend fun insertVehicle(vehicle: VehicleEntity)

    @Query(
        """
        UPDATE vehicles
        SET
            name = :name,
            battery_capacity_kwh = :batteryCapacityKwh,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :vehicleId
            AND deleted_at IS NULL
        """
    )
    suspend fun updateVehicle(
        vehicleId: String,
        name: String,
        batteryCapacityKwh: Double?,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE vehicles
        SET
            archived_at = :archivedAt,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :vehicleId
            AND deleted_at IS NULL
        """
    )
    suspend fun setVehicleArchived(
        vehicleId: String,
        archivedAt: Instant?,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE vehicles
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :vehicleId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteVehicle(
        vehicleId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE charge_records
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE vehicle_id = :vehicleId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteChargeRecordsForVehicle(
        vehicleId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Transaction
    suspend fun softDeleteVehicleAndChargeRecords(
        vehicleId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        softDeleteVehicle(vehicleId = vehicleId, deletedAt = deletedAt, syncState = syncState)
        softDeleteChargeRecordsForVehicle(vehicleId = vehicleId, deletedAt = deletedAt, syncState = syncState)
    }

    @Insert
    suspend fun insertChargeRecord(record: ChargeRecordEntity)

    @Query(
        """
        UPDATE charge_records
        SET
            occurred_at = :occurredAt,
            time_zone_id = :timeZoneId,
            odometer_km = :odometerKm,
            soc_before = :socBefore,
            soc_after = :socAfter,
            cost_cents = :costCents,
            charge_type = :chargeType,
            missed_previous = :missedPrevious,
            location = :location,
            note = :note,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :recordId
            AND deleted_at IS NULL
        """
    )
    suspend fun updateChargeRecord(
        recordId: String,
        occurredAt: Instant,
        timeZoneId: String,
        odometerKm: Double,
        socBefore: Int,
        socAfter: Int,
        costCents: Long,
        chargeType: String,
        missedPrevious: Boolean,
        location: String?,
        note: String?,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE charge_records
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :recordId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteChargeRecord(
        recordId: String,
        deletedAt: Instant,
        syncState: String
    )
}
