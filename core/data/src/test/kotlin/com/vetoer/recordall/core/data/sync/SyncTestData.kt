package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import java.time.Instant

internal object SyncTestData {
    val T0: Instant = Instant.parse("2026-11-01T08:00:00Z")

    fun at(minutes: Long): Instant = T0.plusSeconds(minutes * 60)

    fun item(
        id: String,
        name: String = id,
        updatedAt: Instant = T0,
        version: Long = 1,
        deletedAt: Instant? = null,
        syncState: String = "LOCAL_ONLY"
    ) = TrackableItemEntity(
        id = id,
        name = name,
        description = null,
        iconKey = null,
        colorKey = "coral",
        sortOrder = 0,
        archivedAt = null,
        reminderEnabled = false,
        reminderThresholdDays = null,
        createdAt = T0,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState
    )

    fun event(
        id: String,
        itemId: String,
        note: String? = null,
        updatedAt: Instant = T0,
        version: Long = 1,
        deletedAt: Instant? = null
    ) = EventRecordEntity(
        id = id,
        itemId = itemId,
        occurredAt = T0,
        timeZoneId = "Asia/Shanghai",
        note = note,
        createdAt = T0,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = "LOCAL_ONLY"
    )

    fun note(
        id: String,
        linkedItemId: String? = null,
        linkedEventId: String? = null,
        updatedAt: Instant = T0
    ) = NoteEntity(
        id = id,
        title = "标题",
        body = "正文",
        linkedItemId = linkedItemId,
        linkedEventId = linkedEventId,
        pinned = false,
        archivedAt = null,
        createdAt = T0,
        updatedAt = updatedAt,
        deletedAt = null,
        version = 1,
        syncState = "LOCAL_ONLY"
    )

    fun vehicle(id: String, batteryCapacityKwh: Double? = 75.0) = VehicleEntity(
        id = id,
        name = "我的电车",
        batteryCapacityKwh = batteryCapacityKwh,
        archivedAt = null,
        createdAt = T0,
        updatedAt = T0,
        deletedAt = null,
        version = 1,
        syncState = "LOCAL_ONLY"
    )

    fun charge(id: String, vehicleId: String, odometerKm: Double = 12345.6) = ChargeRecordEntity(
        id = id,
        vehicleId = vehicleId,
        occurredAt = T0,
        timeZoneId = "Asia/Shanghai",
        odometerKm = odometerKm,
        socBefore = 20,
        socAfter = 90,
        costCents = 4567,
        chargeType = "HOME",
        missedPrevious = false,
        location = null,
        note = "夜间谷电",
        createdAt = T0,
        updatedAt = T0,
        deletedAt = null,
        version = 1,
        syncState = "LOCAL_ONLY"
    )
}
