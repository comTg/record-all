package com.vetoer.recordall.core.data.mapper

import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle

internal fun VehicleEntity.toModel(): Vehicle {
    return Vehicle(
        id = EntityId(id),
        name = name,
        batteryCapacityKwh = batteryCapacityKwh,
        archivedAt = archivedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState.toSyncState()
    )
}

internal fun ChargeRecordEntity.toModel(): ChargeRecord {
    return ChargeRecord(
        id = EntityId(id),
        vehicleId = EntityId(vehicleId),
        occurredAt = occurredAt,
        timeZoneId = timeZoneId,
        odometerKm = odometerKm,
        socBefore = socBefore,
        socAfter = socAfter,
        costCents = costCents,
        chargeType = chargeType.toChargeType(),
        missedPrevious = missedPrevious,
        location = location,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState.toSyncState()
    )
}

internal fun String.toChargeType(): ChargeType {
    return runCatching { ChargeType.valueOf(this) }.getOrDefault(ChargeType.OTHER)
}
