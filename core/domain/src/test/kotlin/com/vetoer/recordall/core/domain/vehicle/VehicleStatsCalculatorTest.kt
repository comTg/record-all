package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.model.ChargeType
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VehicleStatsCalculatorTest {
    private val segments = ChargeSegmentCalculator.calculate(appendixA)

    @Test
    fun octoberMatchesAppendixExpectations() {
        val october = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)

        assertEquals(926.0, october.distanceKm)
        assertEquals(926.0, october.validDistanceKm)
        assertEquals(181, october.validSocUsedPercent)
        assertEquals(19.55, october.consumptionPercentPer100Km!!, 0.005)
        assertEquals(512.0, october.rangeKm!!, 0.5)
        assertEquals(4, october.chargeCount)
        assertEquals(7_459, october.costCents)
        assertEquals(181, october.chargedPercent)
        assertEquals(4_121.0, october.fullChargeCostCents!!, 0.5)
        // 每公里成本 = (181 ÷ 926) × (74.59 ÷ 181) ≈ ¥0.081
        assertEquals(8.055, october.costPerKmCents!!, 0.001)
        assertEquals(4, october.segmentCount)
        assertEquals(4, october.validSegmentCount)
    }

    @Test
    fun kilowattHourConversionUsesBatteryCapacity() {
        val october = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)

        assertEquals(135.75, BatteryUnits.percentToKwh(october.validSocUsedPercent.toDouble(), SAMPLE_CAPACITY_KWH)!!, 1e-9)
        assertEquals(14.66, BatteryUnits.percentToKwh(october.consumptionPercentPer100Km!!, SAMPLE_CAPACITY_KWH)!!, 0.005)
        assertNull(BatteryUnits.percentToKwh(181.0, null))
        assertNull(BatteryUnits.percentToKwh(181.0, 0.0))
    }

    @Test
    fun firstChargeCountsTowardsBillingButNotDistance() {
        val september = VehicleStatsCalculator.summarize(segments, YearMonth.of(2026, 9).dateRange())

        assertEquals(1, september.chargeCount)
        assertEquals(49, september.chargedPercent)
        assertEquals(0, september.costCents)
        assertEquals(0.0, september.distanceKm)
        assertEquals(0, september.segmentCount)
        assertNull(september.consumptionPercentPer100Km)
        assertNull(september.costPerKmCents)
    }

    @Test
    fun segmentBelongsToMonthOfClosingCharge() {
        val records = listOf(
            chargeRecord("sep", "2026-09-30T20:00", 10_000.0, 30, 90),
            chargeRecord("oct", "2026-10-02T20:00", 10_250.0, 40, 90)
        )
        val crossMonth = ChargeSegmentCalculator.calculate(records)

        val september = VehicleStatsCalculator.summarize(crossMonth, YearMonth.of(2026, 9).dateRange())
        val october = VehicleStatsCalculator.summarize(crossMonth, YearMonth.of(2026, 10).dateRange())

        assertEquals(0.0, september.distanceKm)
        assertEquals(250.0, october.distanceKm)
        assertEquals(50, october.validSocUsedPercent)
    }

    @Test
    fun monthAttributionUsesEachRecordsOwnTimeZone() {
        // 同一时刻 2026-09-30T17:30Z:上海已是 10 月 1 日,UTC 仍是 9 月 30 日。
        val shanghai = ChargeSegmentCalculator.calculate(
            listOf(
                chargeRecord("start", "2026-09-29T20:00", 10_000.0, 30, 90),
                chargeRecord("end", "2026-10-01T01:30", 10_250.0, 40, 90, zoneId = "Asia/Shanghai")
            )
        )
        val utc = ChargeSegmentCalculator.calculate(
            listOf(
                chargeRecord("start", "2026-09-29T20:00", 10_000.0, 30, 90),
                chargeRecord("end", "2026-09-30T17:30", 10_250.0, 40, 90, zoneId = "UTC")
            )
        )

        assertEquals(
            250.0,
            VehicleStatsCalculator.summarize(shanghai, YearMonth.of(2026, 10).dateRange()).distanceKm
        )
        assertEquals(
            250.0,
            VehicleStatsCalculator.summarize(utc, YearMonth.of(2026, 9).dateRange()).distanceKm
        )
    }

    @Test
    fun chargeTypeCompositionAndFullChargeCost() {
        val october = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)

        val home = october.chargeTypes.first { it.chargeType == ChargeType.HOME }
        val fast = october.chargeTypes.first { it.chargeType == ChargeType.PUBLIC_DC }
        assertEquals(listOf(ChargeType.HOME, ChargeType.PUBLIC_DC), october.chargeTypes.map { it.chargeType })
        assertEquals(3, home.chargeCount)
        assertEquals(118, home.chargedPercent)
        assertEquals(0, home.costCents)
        assertEquals(0.0, home.fullChargeCostCents)
        assertEquals(0.652, home.chargedPercent.toDouble() / october.chargedPercent, 0.0005)
        assertEquals(1, fast.chargeCount)
        assertEquals(63, fast.chargedPercent)
        assertEquals(7_459, fast.costCents)
        assertEquals(11_840.0, fast.fullChargeCostCents!!, 0.5)
    }

    @Test
    fun zeroCostHomeChargesLowerTheAverageCost() {
        val october = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)
        val fastOnly = october.chargeTypes.first { it.chargeType == ChargeType.PUBLIC_DC }

        // 家充记 0 元照常计入:充满成本 ¥41.21,低于只看快充的 ¥118.40。
        assertEquals(4_121.0, october.fullChargeCostCents!!, 0.5)
        assertEquals(11_840.0, fastOnly.fullChargeCostCents!!, 0.5)
    }

    @Test
    fun excludedSegmentsKeepDistanceButNotConsumption() {
        val records = listOf(
            appendixA[0],
            appendixA[1].copy(missedPrevious = true),
            appendixA[2].copy(socBefore = 85)
        )

        val stats = VehicleStatsCalculator.summarize(
            ChargeSegmentCalculator.calculate(records),
            StatsPeriod.ALL.dateRange(SAMPLE_TODAY)
        )

        assertEquals(580.0, stats.distanceKm)
        assertEquals(0.0, stats.validDistanceKm)
        assertEquals(1, stats.missedSegmentCount)
        assertEquals(1, stats.anomalySegmentCount)
        assertNull(stats.consumptionPercentPer100Km)
        assertNull(stats.rangeKm)
        assertNull(stats.costPerKmCents)
    }

    @Test
    fun comparesRatiosWithPreviousMonth() {
        // 10 月沿用附录 A 的四次充电,只把里程整体平移到 9 月那条之后,所以 10 月指标与附录一致。
        val offset = 9_500.0 - appendixA[0].odometerKm
        val records = listOf(
            chargeRecord("aug", "2026-08-30T20:00", 9_000.0, 30, 90),
            chargeRecord("sep", "2026-09-10T20:00", 9_500.0, 10, 90, costCents = 4_000)
        ) + appendixA.drop(1).map { it.copy(odometerKm = it.odometerKm + offset) }
        val shifted = ChargeSegmentCalculator.calculate(records)
        val october = VehicleStatsCalculator.periodStats(shifted, StatsPeriod.MONTH, SAMPLE_TODAY)
        val september = VehicleStatsCalculator.previousPeriodStats(shifted, StatsPeriod.MONTH, SAMPLE_TODAY)!!

        // 9 月:500 km 用 80% → 16%/百公里;每 1% 电 ¥0.5 → 每公里 8 分。
        assertEquals(16.0, september.consumptionPercentPer100Km!!, 1e-9)
        assertEquals(8.0, september.costPerKmCents!!, 1e-9)

        val comparison = VehicleStatsCalculator.compare(october, september)
        assertEquals(october.consumptionPercentPer100Km!! / 16.0 - 1, comparison.consumptionChangeRatio!!, 1e-9)
        assertEquals(october.costPerKmCents!! - 8.0, comparison.costPerKmChangeCents!!, 1e-9)
    }

    @Test
    fun comparisonIsEmptyWithoutPreviousData() {
        val october = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)
        val september = VehicleStatsCalculator.previousPeriodStats(segments, StatsPeriod.MONTH, SAMPLE_TODAY)

        val comparison = VehicleStatsCalculator.compare(october, september)

        assertNull(comparison.consumptionChangeRatio)
        assertNull(comparison.costPerKmChangeCents)
        assertNull(VehicleStatsCalculator.previousPeriodStats(segments, StatsPeriod.ALL, SAMPLE_TODAY))
    }

    @Test
    fun yearAndAllPeriodsIncludeEveryCharge() {
        val year = VehicleStatsCalculator.periodStats(segments, StatsPeriod.YEAR, SAMPLE_TODAY)
        val all = VehicleStatsCalculator.periodStats(segments, StatsPeriod.ALL, SAMPLE_TODAY)

        assertEquals(5, year.chargeCount)
        assertEquals(230, year.chargedPercent)
        assertEquals(926.0, year.distanceKm)
        assertEquals(year, all)
    }

    @Test
    fun monthlySeriesCoversTwelveMonthsEndingAtGivenMonth() {
        val series = VehicleStatsCalculator.monthlySeries(segments, YearMonth.of(2026, 10))

        assertEquals(12, series.size)
        assertEquals(YearMonth.of(2025, 11), series.first().month)
        assertEquals(YearMonth.of(2026, 10), series.last().month)
        assertEquals(926.0, series.last().stats.distanceKm)
        assertEquals(1, series[series.size - 2].stats.chargeCount)
        assertEquals(0, series.first().stats.chargeCount)
    }

    @Test
    fun elapsedDaysStartAtFirstChargeWithinPeriod() {
        val firstCharge = LocalDate.of(2026, 9, 28)

        assertEquals(13, VehicleStatsCalculator.elapsedDays(StatsPeriod.MONTH, SAMPLE_TODAY, firstCharge))
        assertEquals(16, VehicleStatsCalculator.elapsedDays(StatsPeriod.ALL, SAMPLE_TODAY, firstCharge))
        assertEquals(16, VehicleStatsCalculator.elapsedDays(StatsPeriod.YEAR, SAMPLE_TODAY, firstCharge))
        assertEquals(
            4,
            VehicleStatsCalculator.elapsedDays(StatsPeriod.MONTH, SAMPLE_TODAY, LocalDate.of(2026, 10, 10))
        )
        assertNull(VehicleStatsCalculator.elapsedDays(StatsPeriod.MONTH, SAMPLE_TODAY, null))
        assertNull(VehicleStatsCalculator.elapsedDays(StatsPeriod.MONTH, SAMPLE_TODAY, LocalDate.of(2026, 10, 20)))
    }

    private fun YearMonth.dateRange(): ClosedRange<LocalDate> = atDay(1)..atEndOfMonth()
}
