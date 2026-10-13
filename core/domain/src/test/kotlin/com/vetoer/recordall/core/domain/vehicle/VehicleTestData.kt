package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

internal const val SAMPLE_ZONE = "Asia/Shanghai"
internal const val SAMPLE_CAPACITY_KWH = 75.0
internal val SAMPLE_TODAY: LocalDate = LocalDate.of(2026, 10, 13)

internal fun chargeRecord(
    id: String,
    localDateTime: String,
    odometerKm: Double,
    socBefore: Int,
    socAfter: Int,
    costCents: Long = 0,
    chargeType: ChargeType = ChargeType.HOME,
    missedPrevious: Boolean = false,
    zoneId: String = SAMPLE_ZONE
): ChargeRecord {
    val occurredAt = LocalDateTime.parse(localDateTime).atZone(ZoneId.of(zoneId)).toInstant()
    return ChargeRecord(
        id = EntityId(id),
        vehicleId = EntityId("car-1"),
        occurredAt = occurredAt,
        timeZoneId = zoneId,
        odometerKm = odometerKm,
        socBefore = socBefore,
        socAfter = socAfter,
        costCents = costCents,
        chargeType = chargeType,
        missedPrevious = missedPrevious,
        createdAt = occurredAt,
        updatedAt = occurredAt
    )
}

/** 方案附录 A 的样例(电池容量 75 kWh),原型里的数字都来自这组数据。 */
internal val appendixA: List<ChargeRecord> = listOf(
    chargeRecord("0928", "2026-09-28T22:10", 37_486.0, 41, 90),
    chargeRecord("1002", "2026-10-02T15:20", 37_798.0, 17, 80, 7_459, ChargeType.PUBLIC_DC),
    chargeRecord("1005", "2026-10-05T22:40", 38_066.0, 27, 90),
    chargeRecord("1009", "2026-10-09T22:15", 38_251.0, 61, 90),
    chargeRecord("1012", "2026-10-12T21:50", 38_412.0, 64, 90)
)
