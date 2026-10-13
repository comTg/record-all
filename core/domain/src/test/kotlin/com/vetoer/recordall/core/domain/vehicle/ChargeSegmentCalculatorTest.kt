package com.vetoer.recordall.core.domain.vehicle

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChargeSegmentCalculatorTest {
    @Test
    fun noRecordsProduceNoSegments() {
        assertTrue(ChargeSegmentCalculator.calculate(emptyList()).isEmpty())
    }

    @Test
    fun firstRecordIsOnlyTheStartingPoint() {
        val segment = ChargeSegmentCalculator.calculate(appendixA.take(1)).single()

        assertEquals(SegmentStatus.START, segment.status)
        assertNull(segment.distanceKm)
        assertNull(segment.socUsedPercent)
        assertNull(segment.consumptionPercentPer100Km)
        assertEquals(0.0, segment.countedDistanceKm)
        assertFalse(segment.isValid)
        assertEquals(49, segment.chargedPercent)
    }

    @Test
    fun appendixSampleProducesExpectedSegments() {
        val segments = ChargeSegmentCalculator.calculate(appendixA)

        assertEquals(
            listOf(
                SegmentStatus.START,
                SegmentStatus.NORMAL,
                SegmentStatus.NORMAL,
                SegmentStatus.NORMAL,
                SegmentStatus.NORMAL
            ),
            segments.map { it.status }
        )
        assertEquals(listOf(null, 312.0, 268.0, 185.0, 161.0), segments.map { it.distanceKm })
        assertEquals(listOf(null, 73, 53, 29, 26), segments.map { it.socUsedPercent })
        // 附录 A 的区间电耗(kWh/百公里,75 kWh):17.5、14.8、11.8、12.1
        assertEquals(
            listOf(17.5, 14.8, 11.8, 12.1),
            segments.drop(1).map { segment ->
                val kwh = BatteryUnits.percentToKwh(segment.consumptionPercentPer100Km!!, SAMPLE_CAPACITY_KWH)!!
                Math.round(kwh * 10) / 10.0
            }
        )
        assertEquals(312.0 * 100 / 73, segments[1].rangeKm!!, 1e-9)
    }

    @Test
    fun recordsAreOrderedByChargeTime() {
        val segments = ChargeSegmentCalculator.calculate(appendixA.reversed())

        assertEquals(appendixA.map { it.id }, segments.map { it.record.id })
        assertEquals(appendixA[1].id, segments[2].previous?.id)
    }

    @Test
    fun missedChargeCountsDistanceButNotConsumption() {
        val records = listOf(
            appendixA[0],
            chargeRecord("1002", "2026-10-02T15:20", 37_798.0, 17, 80, missedPrevious = true)
        )

        val segment = ChargeSegmentCalculator.calculate(records).last()

        assertEquals(SegmentStatus.MISSED, segment.status)
        assertEquals(312.0, segment.countedDistanceKm)
        assertFalse(segment.isValid)
        assertNull(segment.consumptionPercentPer100Km)
    }

    @Test
    fun odometerNotIncreasedIsNotComputed() {
        val records = listOf(
            appendixA[0],
            chargeRecord("again", "2026-09-29T08:00", 37_486.0, 88, 95)
        )

        val segment = ChargeSegmentCalculator.calculate(records).last()

        assertEquals(SegmentStatus.NO_DISTANCE, segment.status)
        assertEquals(0.0, segment.countedDistanceKm)
        assertFalse(segment.isValid)
    }

    @Test
    fun socRisingSinceLastChargeIsAnomaly() {
        val records = listOf(
            appendixA[0],
            chargeRecord("1002", "2026-10-02T15:20", 37_798.0, 92, 95)
        )

        val segment = ChargeSegmentCalculator.calculate(records).last()

        assertEquals(SegmentStatus.ANOMALY, segment.status)
        assertEquals(SegmentAnomaly.SOC_NOT_DECREASED, segment.anomaly)
        assertEquals(312.0, segment.countedDistanceKm)
        assertFalse(segment.isValid)
        assertNull(segment.consumptionPercentPer100Km)
    }

    @Test
    fun segmentUnderFivePercentIsShortButStillValid() {
        val records = listOf(
            appendixA[0],
            chargeRecord("short", "2026-09-29T18:00", 37_516.0, 86, 90)
        )

        val segment = ChargeSegmentCalculator.calculate(records).last()

        assertEquals(SegmentStatus.SHORT, segment.status)
        assertTrue(segment.isValid)
        assertEquals(4 * 100.0 / 30, segment.consumptionPercentPer100Km!!, 1e-9)
    }

    @Test
    fun segmentOfExactlyFivePercentIsNormal() {
        val records = listOf(
            appendixA[0],
            chargeRecord("five", "2026-09-29T18:00", 37_526.0, 85, 90)
        )

        assertEquals(SegmentStatus.NORMAL, ChargeSegmentCalculator.calculate(records).last().status)
    }

    @Test
    fun implausibleRangeIsAnomaly() {
        // 312 km 只用了 10% → 折算满电续航 3,120 km,多半是电量% 输错了。
        val tooFar = listOf(appendixA[0], chargeRecord("far", "2026-10-02T15:20", 37_798.0, 80, 90))
        // 20 km 用了 30% → 折算满电续航约 67 km。
        val tooShort = listOf(appendixA[0], chargeRecord("near", "2026-09-29T18:00", 37_506.0, 60, 90))

        val far = ChargeSegmentCalculator.calculate(tooFar).last()
        val near = ChargeSegmentCalculator.calculate(tooShort).last()

        assertEquals(SegmentAnomaly.RANGE_OUT_OF_BOUNDS, far.anomaly)
        assertEquals(312.0, far.countedDistanceKm)
        assertFalse(far.isValid)
        assertEquals(SegmentAnomaly.RANGE_OUT_OF_BOUNDS, near.anomaly)
    }

    @Test
    fun rangeBoundariesAreInclusive() {
        // 100 km 用 100% → 续航 100 km;150 km 用 10% → 续航 1,500 km。
        val lowerBound = listOf(
            chargeRecord("a", "2026-10-01T08:00", 1_000.0, 0, 100),
            chargeRecord("b", "2026-10-02T08:00", 1_100.0, 0, 100)
        )
        val upperBound = listOf(
            chargeRecord("a", "2026-10-01T08:00", 1_000.0, 50, 90),
            chargeRecord("b", "2026-10-02T08:00", 1_150.0, 80, 90)
        )

        assertEquals(SegmentStatus.NORMAL, ChargeSegmentCalculator.calculate(lowerBound).last().status)
        assertEquals(SegmentStatus.NORMAL, ChargeSegmentCalculator.calculate(upperBound).last().status)
    }

    @Test
    fun deletingMiddleRecordMergesNeighbouringSegments() {
        // 删掉 10/5 这条后,10/2 → 10/9 合并成一段:453 km 只用了 19%,会被判为异常。
        val withoutMiddle = appendixA.filterNot { it.id.value == "1005" }

        val merged = ChargeSegmentCalculator.calculate(withoutMiddle).first { it.record.id.value == "1009" }

        assertEquals("1002", merged.previous?.id?.value)
        assertEquals(453.0, merged.distanceKm)
        assertEquals(19, merged.socUsedPercent)
        assertEquals(SegmentAnomaly.RANGE_OUT_OF_BOUNDS, merged.anomaly)
    }

    @Test
    fun editingMiddleRecordRecomputesBothAdjacentSegments() {
        val edited = appendixA.map { record ->
            if (record.id.value == "1005") record.copy(odometerKm = 38_000.0) else record
        }

        val segments = ChargeSegmentCalculator.calculate(edited)

        assertEquals(202.0, segments[2].distanceKm)
        assertEquals(251.0, segments[3].distanceKm)
        assertEquals(926.0, segments.sumOf { it.countedDistanceKm })
    }

    @Test
    fun softDeletedRecordsAreIgnored() {
        val records = appendixA.map { record ->
            if (record.id.value == "1012") record.copy(deletedAt = Instant.parse("2026-10-13T00:00:00Z")) else record
        }

        val segments = ChargeSegmentCalculator.calculate(records)

        assertEquals(4, segments.size)
        assertEquals("1009", segments.last().record.id.value)
    }

    @Test
    fun recordsAtSameTimeAreOrderedByOdometer() {
        val records = listOf(
            chargeRecord("later", "2026-10-01T08:00", 1_200.0, 40, 90),
            chargeRecord("earlier", "2026-10-01T08:00", 1_000.0, 50, 90)
        )

        val segments = ChargeSegmentCalculator.calculate(records)

        assertEquals(listOf("earlier", "later"), segments.map { it.record.id.value })
        assertEquals(200.0, segments.last().distanceKm)
    }
}
