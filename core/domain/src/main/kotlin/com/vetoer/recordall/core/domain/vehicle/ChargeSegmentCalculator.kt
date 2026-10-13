package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.model.ChargeRecord
import java.time.LocalDate
import java.time.ZoneId

/** 区间状态,口径见用车方案 §3.3。 */
enum class SegmentStatus {
    /** 第一条记录:只作为里程起点,不形成区间。 */
    START,

    /** 计入电耗汇总,列表显示区间电耗。 */
    NORMAL,

    /** 区间用电不足 5%:仍计入汇总,但列表不单独显示电耗。 */
    SHORT,

    /** 本条标了「上次充电漏记」:里程照算,不计电耗。 */
    MISSED,

    /** 区间里程 ≤ 0:不计里程,也不计电耗。 */
    NO_DISTANCE,

    /** 电量不降反升或折算续航越界:里程照算,不计入电耗汇总。 */
    ANOMALY
}

enum class SegmentAnomaly {
    SOC_NOT_DECREASED,
    RANGE_OUT_OF_BOUNDS
}

/** 两次充电之间的里程、用电和状态;录入预览直接使用它。 */
data class SegmentMeasure(
    val distanceKm: Double,
    val socUsedPercent: Int,
    val status: SegmentStatus,
    val anomaly: SegmentAnomaly? = null
) {
    /** 计入「行驶里程」的里程:区间里程 > 0 就算,漏记和异常区间也算。 */
    val countedDistanceKm: Double
        get() = distanceKm.coerceAtLeast(0.0)

    /** 有效区间计入电耗、续航和每公里成本的汇总。 */
    val isValid: Boolean
        get() = status == SegmentStatus.NORMAL || status == SegmentStatus.SHORT

    /** 区间电耗 %/百公里;只有有效区间有值。 */
    val consumptionPercentPer100Km: Double?
        get() = if (isValid) socUsedPercent * 100.0 / distanceKm else null

    /** 折算满电续航 km;里程和用电都为正时才有值。 */
    val rangeKm: Double?
        get() = if (distanceKm > 0 && socUsedPercent > 0) distanceKm * 100.0 / socUsedPercent else null
}

/**
 * 以 [record] 结束的区间:从上一次充电 [previous] 到这次充电之间开过的路。
 * 区间归属到后一次充电,即 [record] 所在的日期;第一条记录没有 [measure]。
 */
data class ChargeSegment(
    val record: ChargeRecord,
    val previous: ChargeRecord?,
    val measure: SegmentMeasure?
) {
    val status: SegmentStatus
        get() = measure?.status ?: SegmentStatus.START

    val anomaly: SegmentAnomaly?
        get() = measure?.anomaly

    val distanceKm: Double?
        get() = measure?.distanceKm

    val socUsedPercent: Int?
        get() = measure?.socUsedPercent

    val countedDistanceKm: Double
        get() = measure?.countedDistanceKm ?: 0.0

    val isValid: Boolean
        get() = measure?.isValid == true

    val consumptionPercentPer100Km: Double?
        get() = measure?.consumptionPercentPer100Km

    val rangeKm: Double?
        get() = measure?.rangeKm

    /** 本次充入电量%,账单口径。 */
    val chargedPercent: Int
        get() = record.socAfter - record.socBefore

    /** 按记录自身时区判定的充电日期,用于月份归属。 */
    val localDate: LocalDate
        get() = record.occurredAt.atZone(record.zoneId()).toLocalDate()
}

object ChargeSegmentCalculator {
    /** 区间用电低于该值时列表不单独显示电耗;电量% 是整数,短区间误差太大。 */
    const val SHORT_SEGMENT_SOC_PERCENT = 5

    /** 折算满电续航的合理范围(乘用车),超出视为录入异常。 */
    const val MIN_PLAUSIBLE_RANGE_KM = 100.0
    const val MAX_PLAUSIBLE_RANGE_KM = 1_500.0

    /** 充电先后顺序;同一时刻的记录按里程排,保证结果稳定。 */
    val chargeOrder: Comparator<ChargeRecord> = compareBy<ChargeRecord> { it.occurredAt }
        .thenBy { it.odometerKm }
        .thenBy { it.createdAt }
        .thenBy { it.id.value }

    /** 按充电时间升序返回每条未删除记录对应的区间;第一条是 [SegmentStatus.START]。 */
    fun calculate(records: List<ChargeRecord>): List<ChargeSegment> {
        val ordered = records.filter { it.deletedAt == null }.sortedWith(chargeOrder)
        return ordered.mapIndexed { index, record ->
            val previous = ordered.getOrNull(index - 1)
            ChargeSegment(
                record = record,
                previous = previous,
                measure = previous?.let {
                    measure(
                        previous = it,
                        odometerKm = record.odometerKm,
                        socBefore = record.socBefore,
                        missedPrevious = record.missedPrevious
                    )
                }
            )
        }
    }

    /** 从 [previous] 充完电开到这次充电前的区间。 */
    fun measure(
        previous: ChargeRecord,
        odometerKm: Double,
        socBefore: Int,
        missedPrevious: Boolean
    ): SegmentMeasure {
        val distanceKm = odometerKm - previous.odometerKm
        val socUsedPercent = previous.socAfter - socBefore
        val rangeKm = if (socUsedPercent > 0) distanceKm * 100.0 / socUsedPercent else null
        return when {
            missedPrevious -> SegmentMeasure(distanceKm, socUsedPercent, SegmentStatus.MISSED)
            distanceKm <= 0 -> SegmentMeasure(distanceKm, socUsedPercent, SegmentStatus.NO_DISTANCE)
            rangeKm == null -> SegmentMeasure(
                distanceKm,
                socUsedPercent,
                SegmentStatus.ANOMALY,
                SegmentAnomaly.SOC_NOT_DECREASED
            )
            rangeKm !in MIN_PLAUSIBLE_RANGE_KM..MAX_PLAUSIBLE_RANGE_KM -> SegmentMeasure(
                distanceKm,
                socUsedPercent,
                SegmentStatus.ANOMALY,
                SegmentAnomaly.RANGE_OUT_OF_BOUNDS
            )
            socUsedPercent < SHORT_SEGMENT_SOC_PERCENT -> SegmentMeasure(distanceKm, socUsedPercent, SegmentStatus.SHORT)
            else -> SegmentMeasure(distanceKm, socUsedPercent, SegmentStatus.NORMAL)
        }
    }
}

internal fun ChargeRecord.zoneId(): ZoneId =
    runCatching { ZoneId.of(timeZoneId) }.getOrDefault(ZoneId.systemDefault())
