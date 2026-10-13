package com.vetoer.recordall.core.model

import java.time.Instant

enum class ChargeType {
    HOME,
    PUBLIC_AC,
    PUBLIC_DC,
    OTHER
}

data class Vehicle(
    val id: EntityId,
    val name: String,
    val batteryCapacityKwh: Double? = null,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

/**
 * 一次充电。里程、电耗、费用都由相邻两次充电派生,不单独落库。
 * 金额以「分」存储;电量是 0~100 的整数百分比,和车机显示一致。
 */
data class ChargeRecord(
    val id: EntityId,
    val vehicleId: EntityId,
    val occurredAt: Instant,
    val timeZoneId: String,
    val odometerKm: Double,
    val socBefore: Int,
    val socAfter: Int,
    val costCents: Long,
    val chargeType: ChargeType,
    val missedPrevious: Boolean = false,
    val location: String? = null,
    val note: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

/** 新增或编辑充电记录时提交的字段;id、时间戳和同步元数据由 Repository 生成。 */
data class ChargeRecordDraft(
    val occurredAt: Instant,
    val timeZoneId: String,
    val odometerKm: Double,
    val socBefore: Int,
    val socAfter: Int,
    val costCents: Long,
    val chargeType: ChargeType,
    val missedPrevious: Boolean = false,
    val location: String? = null,
    val note: String? = null
)
