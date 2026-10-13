package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.database.VehicleDao
import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class FakeVehicleDao : VehicleDao {
    private val vehiclesFlow = MutableStateFlow<List<VehicleEntity>>(emptyList())
    private val recordsFlow = MutableStateFlow<List<ChargeRecordEntity>>(emptyList())

    val vehicles: List<VehicleEntity>
        get() = vehiclesFlow.value

    val records: List<ChargeRecordEntity>
        get() = recordsFlow.value

    override fun observeVehicles(): Flow<List<VehicleEntity>> {
        return vehiclesFlow.map { vehicles ->
            vehicles.filter { it.deletedAt == null }.sortedBy { it.createdAt }
        }
    }

    override fun observeChargeRecords(vehicleId: String): Flow<List<ChargeRecordEntity>> {
        return recordsFlow.map { records ->
            records.filter { it.vehicleId == vehicleId && it.deletedAt == null }
                .sortedWith(compareBy<ChargeRecordEntity> { it.occurredAt }.thenBy { it.odometerKm })
        }
    }

    override fun observeAllChargeRecords(): Flow<List<ChargeRecordEntity>> {
        return recordsFlow.map { records ->
            records.filter { it.deletedAt == null }
                .sortedWith(compareBy<ChargeRecordEntity> { it.occurredAt }.thenBy { it.odometerKm })
        }
    }

    override suspend fun insertVehicle(vehicle: VehicleEntity) {
        check(vehicles.none { it.id == vehicle.id }) { "duplicate vehicle ${vehicle.id}" }
        vehiclesFlow.value = vehicles + vehicle
    }

    override suspend fun updateVehicle(
        vehicleId: String,
        name: String,
        batteryCapacityKwh: Double?,
        updatedAt: Instant,
        syncState: String
    ) {
        updateActiveVehicle(vehicleId) { vehicle ->
            vehicle.copy(
                name = name,
                batteryCapacityKwh = batteryCapacityKwh,
                updatedAt = updatedAt,
                version = vehicle.version + 1,
                syncState = syncState
            )
        }
    }

    override suspend fun setVehicleArchived(
        vehicleId: String,
        archivedAt: Instant?,
        updatedAt: Instant,
        syncState: String
    ) {
        updateActiveVehicle(vehicleId) { vehicle ->
            vehicle.copy(
                archivedAt = archivedAt,
                updatedAt = updatedAt,
                version = vehicle.version + 1,
                syncState = syncState
            )
        }
    }

    override suspend fun softDeleteVehicle(
        vehicleId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        updateActiveVehicle(vehicleId) { vehicle ->
            vehicle.copy(
                deletedAt = deletedAt,
                updatedAt = deletedAt,
                version = vehicle.version + 1,
                syncState = syncState
            )
        }
    }

    override suspend fun softDeleteChargeRecordsForVehicle(
        vehicleId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        recordsFlow.value = records.map { record ->
            if (record.vehicleId == vehicleId && record.deletedAt == null) {
                record.softDeleted(deletedAt, syncState)
            } else {
                record
            }
        }
    }

    override suspend fun insertChargeRecord(record: ChargeRecordEntity) {
        check(records.none { it.id == record.id }) { "duplicate charge record ${record.id}" }
        recordsFlow.value = records + record
    }

    override suspend fun updateChargeRecord(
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
    ) {
        recordsFlow.value = records.map { record ->
            if (record.id == recordId && record.deletedAt == null) {
                record.copy(
                    occurredAt = occurredAt,
                    timeZoneId = timeZoneId,
                    odometerKm = odometerKm,
                    socBefore = socBefore,
                    socAfter = socAfter,
                    costCents = costCents,
                    chargeType = chargeType,
                    missedPrevious = missedPrevious,
                    location = location,
                    note = note,
                    updatedAt = updatedAt,
                    version = record.version + 1,
                    syncState = syncState
                )
            } else {
                record
            }
        }
    }

    override suspend fun softDeleteChargeRecord(
        recordId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        recordsFlow.value = records.map { record ->
            if (record.id == recordId && record.deletedAt == null) {
                record.softDeleted(deletedAt, syncState)
            } else {
                record
            }
        }
    }

    private fun updateActiveVehicle(
        vehicleId: String,
        transform: (VehicleEntity) -> VehicleEntity
    ) {
        vehiclesFlow.value = vehicles.map { vehicle ->
            if (vehicle.id == vehicleId && vehicle.deletedAt == null) transform(vehicle) else vehicle
        }
    }

    private fun ChargeRecordEntity.softDeleted(
        deletedAt: Instant,
        syncState: String
    ): ChargeRecordEntity {
        return copy(
            deletedAt = deletedAt,
            updatedAt = deletedAt,
            version = version + 1,
            syncState = syncState
        )
    }
}
