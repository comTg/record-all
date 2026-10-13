package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.data.mapper.toModel
import com.vetoer.recordall.core.database.VehicleDao
import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.SyncState
import com.vetoer.recordall.core.model.Vehicle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID

class OfflineFirstVehicleRepository(
    private val vehicleDao: VehicleDao,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : VehicleRepository {
    override fun observeVehicles(): Flow<List<Vehicle>> {
        return vehicleDao.observeVehicles().map { vehicles -> vehicles.map { it.toModel() } }
    }

    override fun observeCurrentVehicle(): Flow<Vehicle?> {
        return observeVehicles()
            .map { vehicles -> vehicles.firstOrNull { it.archivedAt == null } }
            .distinctUntilChanged()
    }

    override fun observeChargeRecords(vehicleId: EntityId): Flow<List<ChargeRecord>> {
        return vehicleDao.observeChargeRecords(vehicleId.value).map { records ->
            records.map { it.toModel() }
        }
    }

    override fun observeAllChargeRecords(): Flow<List<ChargeRecord>> {
        return vehicleDao.observeAllChargeRecords().map { records ->
            records.map { it.toModel() }
        }
    }

    override suspend fun createVehicle(
        name: String,
        batteryCapacityKwh: Double?
    ): EntityId {
        val now = clock.instant()
        val id = EntityId(idGenerator())
        vehicleDao.insertVehicle(
            VehicleEntity(
                id = id.value,
                name = name,
                batteryCapacityKwh = batteryCapacityKwh,
                archivedAt = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                version = 1,
                syncState = SyncState.LOCAL_ONLY.name
            )
        )
        return id
    }

    override suspend fun updateVehicle(
        vehicleId: EntityId,
        name: String,
        batteryCapacityKwh: Double?
    ) {
        vehicleDao.updateVehicle(
            vehicleId = vehicleId.value,
            name = name,
            batteryCapacityKwh = batteryCapacityKwh,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun setVehicleArchived(vehicleId: EntityId, archived: Boolean) {
        val now = clock.instant()
        vehicleDao.setVehicleArchived(
            vehicleId = vehicleId.value,
            archivedAt = if (archived) now else null,
            updatedAt = now,
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun deleteVehicle(vehicleId: EntityId) {
        vehicleDao.softDeleteVehicleAndChargeRecords(
            vehicleId = vehicleId.value,
            deletedAt = clock.instant(),
            syncState = SyncState.PENDING_DELETE.name
        )
    }

    override suspend fun addChargeRecord(
        vehicleId: EntityId,
        draft: ChargeRecordDraft
    ): EntityId {
        val now = clock.instant()
        val id = EntityId(idGenerator())
        vehicleDao.insertChargeRecord(
            ChargeRecordEntity(
                id = id.value,
                vehicleId = vehicleId.value,
                occurredAt = draft.occurredAt,
                timeZoneId = draft.timeZoneId,
                odometerKm = draft.odometerKm,
                socBefore = draft.socBefore,
                socAfter = draft.socAfter,
                costCents = draft.costCents,
                chargeType = draft.chargeType.name,
                missedPrevious = draft.missedPrevious,
                location = draft.location,
                note = draft.note,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                version = 1,
                syncState = SyncState.LOCAL_ONLY.name
            )
        )
        return id
    }

    override suspend fun updateChargeRecord(
        recordId: EntityId,
        draft: ChargeRecordDraft
    ) {
        vehicleDao.updateChargeRecord(
            recordId = recordId.value,
            occurredAt = draft.occurredAt,
            timeZoneId = draft.timeZoneId,
            odometerKm = draft.odometerKm,
            socBefore = draft.socBefore,
            socAfter = draft.socAfter,
            costCents = draft.costCents,
            chargeType = draft.chargeType.name,
            missedPrevious = draft.missedPrevious,
            location = draft.location,
            note = draft.note,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun deleteChargeRecord(recordId: EntityId) {
        vehicleDao.softDeleteChargeRecord(
            recordId = recordId.value,
            deletedAt = clock.instant(),
            syncState = SyncState.PENDING_DELETE.name
        )
    }
}
