package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.model.ChargeType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class StatsPeriod {
    MONTH,
    YEAR,
    ALL;

    /** 包含 [today] 的统计周期。 */
    fun dateRange(today: LocalDate): ClosedRange<LocalDate> = when (this) {
        MONTH -> YearMonth.from(today).let { it.atDay(1)..it.atEndOfMonth() }
        YEAR -> LocalDate.of(today.year, 1, 1)..LocalDate.of(today.year, 12, 31)
        ALL -> LocalDate.MIN..LocalDate.MAX
    }

    /** 用于「较上月 / 较去年」的上一个周期;「全部」没有。 */
    fun previousDateRange(today: LocalDate): ClosedRange<LocalDate>? = when (this) {
        MONTH -> MONTH.dateRange(today.minusMonths(1))
        YEAR -> YEAR.dateRange(today.minusYears(1))
        ALL -> null
    }
}

/** 某种充电方式在周期内的账单汇总。 */
data class ChargeTypeSummary(
    val chargeType: ChargeType,
    val chargeCount: Int,
    val chargedPercent: Int,
    val costCents: Long
) {
    /** 充满一次(100%)大约多少钱,单位分。 */
    val fullChargeCostCents: Double?
        get() = if (chargedPercent > 0) costCents * 100.0 / chargedPercent else null
}

/**
 * 一个周期的用车指标,口径见用车方案 §3.4:
 * 里程、电耗、续航按区间口径(区间归属后一次充电);次数、费用、充入电量按充电日期。
 */
data class VehiclePeriodStats(
    val distanceKm: Double,
    val validDistanceKm: Double,
    val validSocUsedPercent: Int,
    val segmentCount: Int,
    val validSegmentCount: Int,
    val missedSegmentCount: Int,
    val anomalySegmentCount: Int,
    val chargeCount: Int,
    val costCents: Long,
    val chargedPercent: Int,
    /** 只含周期内出现过的充电方式,按充入电量降序。 */
    val chargeTypes: List<ChargeTypeSummary>
) {
    /** 百公里电耗 = Σ 有效区间用电% ÷ Σ 有效区间里程 × 100。 */
    val consumptionPercentPer100Km: Double?
        get() = if (hasValidSegments) validSocUsedPercent * 100.0 / validDistanceKm else null

    /** 实测满电续航 = Σ 有效区间里程 ÷ Σ 有效区间用电% × 100。 */
    val rangeKm: Double?
        get() = if (hasValidSegments) validDistanceKm * 100.0 / validSocUsedPercent else null

    /** 充满成本 = 充电费用 ÷ 充入电量% × 100,单位分。 */
    val fullChargeCostCents: Double?
        get() = if (chargedPercent > 0) costCents * 100.0 / chargedPercent else null

    /** 每公里成本 = 每公里用掉的电量% × 平均每 1% 电的价格,单位分。 */
    val costPerKmCents: Double?
        get() {
            if (!hasValidSegments || chargedPercent <= 0) return null
            return (validSocUsedPercent / validDistanceKm) * (costCents.toDouble() / chargedPercent)
        }

    private val hasValidSegments: Boolean
        get() = validDistanceKm > 0 && validSocUsedPercent > 0
}

data class MonthlyVehicleStats(
    val month: YearMonth,
    val stats: VehiclePeriodStats
)

/** 比率指标和上一个周期的比较;总量指标本期没过完,比较没有意义,所以不提供。 */
data class PeriodComparison(
    /** 电耗相对变化,0.1 表示比上期高 10%。 */
    val consumptionChangeRatio: Double?,
    /** 每公里成本差值,单位分。 */
    val costPerKmChangeCents: Double?
)

object VehicleStatsCalculator {
    /** 汇总充电日期落在 [dates] 内的区间和账单;[segments] 必须来自该车的全部记录。 */
    fun summarize(
        segments: List<ChargeSegment>,
        dates: ClosedRange<LocalDate>
    ): VehiclePeriodStats {
        val inPeriod = segments.filter { it.localDate in dates }
        val closedSegments = inPeriod.filter { it.measure != null }
        val validSegments = closedSegments.filter { it.isValid }
        return VehiclePeriodStats(
            distanceKm = closedSegments.sumOf { it.countedDistanceKm },
            validDistanceKm = validSegments.sumOf { it.distanceKm ?: 0.0 },
            validSocUsedPercent = validSegments.sumOf { it.socUsedPercent ?: 0 },
            segmentCount = closedSegments.size,
            validSegmentCount = validSegments.size,
            missedSegmentCount = closedSegments.count { it.status == SegmentStatus.MISSED },
            anomalySegmentCount = closedSegments.count { it.status == SegmentStatus.ANOMALY },
            chargeCount = inPeriod.size,
            costCents = inPeriod.sumOf { it.record.costCents },
            chargedPercent = inPeriod.sumOf { it.chargedPercent },
            chargeTypes = inPeriod
                .groupBy { it.record.chargeType }
                .map { (chargeType, charges) ->
                    ChargeTypeSummary(
                        chargeType = chargeType,
                        chargeCount = charges.size,
                        chargedPercent = charges.sumOf { it.chargedPercent },
                        costCents = charges.sumOf { it.record.costCents }
                    )
                }
                .sortedWith(compareByDescending<ChargeTypeSummary> { it.chargedPercent }.thenBy { it.chargeType })
        )
    }

    fun periodStats(
        segments: List<ChargeSegment>,
        period: StatsPeriod,
        today: LocalDate
    ): VehiclePeriodStats = summarize(segments, period.dateRange(today))

    fun previousPeriodStats(
        segments: List<ChargeSegment>,
        period: StatsPeriod,
        today: LocalDate
    ): VehiclePeriodStats? = period.previousDateRange(today)?.let { summarize(segments, it) }

    /** 截至 [endMonth] 的连续 [monthCount] 个月,按时间升序。 */
    fun monthlySeries(
        segments: List<ChargeSegment>,
        endMonth: YearMonth,
        monthCount: Int = 12
    ): List<MonthlyVehicleStats> {
        return (monthCount - 1 downTo 0).map { offset ->
            val month = endMonth.minusMonths(offset.toLong())
            MonthlyVehicleStats(
                month = month,
                stats = summarize(segments, month.atDay(1)..month.atEndOfMonth())
            )
        }
    }

    fun compare(
        current: VehiclePeriodStats,
        previous: VehiclePeriodStats?
    ): PeriodComparison {
        val currentConsumption = current.consumptionPercentPer100Km
        val previousConsumption = previous?.consumptionPercentPer100Km
        val currentCost = current.costPerKmCents
        val previousCost = previous?.costPerKmCents
        return PeriodComparison(
            consumptionChangeRatio = if (currentConsumption != null && previousConsumption != null && previousConsumption > 0) {
                currentConsumption / previousConsumption - 1
            } else {
                null
            },
            costPerKmChangeCents = if (currentCost != null && previousCost != null) currentCost - previousCost else null
        )
    }

    /**
     * 「日均里程」的天数:从周期开始(或第一次充电,取较晚者)到 [today],含首尾两天。
     * 还没有充电记录,或第一次充电在 [today] 之后时返回 null。
     */
    fun elapsedDays(
        period: StatsPeriod,
        today: LocalDate,
        firstChargeDate: LocalDate?
    ): Long? {
        if (firstChargeDate == null) return null
        val start = maxOf(period.dateRange(today).start, firstChargeDate)
        if (start > today) return null
        return ChronoUnit.DAYS.between(start, today) + 1
    }
}
