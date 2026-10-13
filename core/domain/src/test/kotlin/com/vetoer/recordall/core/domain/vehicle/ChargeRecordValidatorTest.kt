package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.CostMissing
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.CostNegative
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.DistanceUnusuallyLarge
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.OdometerMissing
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.OdometerOutOfOrder
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.SocAboveLastCharge
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.SocAfterNotAboveBefore
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.SocMissing
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue.SocOutOfRange
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChargeRecordValidatorTest {
    @Test
    fun validNewChargeHasNoIssuesAndPreviewsSegment() {
        // 原型里的录入:上次 10/12 38,412 km 充到 90%,这次 38,468 km、充前 80%。
        val result = validate(input(odometerKm = 38_468.0, socBefore = 80))

        assertTrue(result.issues.isEmpty())
        assertTrue(result.canSave)
        assertEquals("1012", result.previous?.id?.value)
        assertNull(result.next)
        val preview = result.preview!!
        assertEquals(56.0, preview.distanceKm)
        assertEquals(10, preview.socUsedPercent)
        assertEquals(SegmentStatus.NORMAL, preview.status)
        assertEquals(13.4, BatteryUnits.percentToKwh(preview.consumptionPercentPer100Km!!, SAMPLE_CAPACITY_KWH)!!, 0.05)
    }

    @Test
    fun odometerBelowPreviousChargeIsError() {
        val result = validate(input(odometerKm = 38_411.0))

        assertEquals(listOf(OdometerOutOfOrder(minKm = 38_412.0, maxKm = null)), result.issues)
        assertFalse(result.canSave)
    }

    @Test
    fun odometerEqualToPreviousChargeIsAllowed() {
        val result = validate(input(odometerKm = 38_412.0, socBefore = 90, socAfter = 95))

        assertTrue(result.canSave)
        assertEquals(SegmentStatus.NO_DISTANCE, result.preview?.status)
    }

    @Test
    fun backfilledChargeMustStayBetweenNeighbours() {
        val between = at("2026-10-10T20:00")

        assertTrue(validate(input(occurredAt = between, odometerKm = 38_251.0, socBefore = 85)).canSave)
        assertTrue(validate(input(occurredAt = between, odometerKm = 38_412.0, socBefore = 70)).canSave)
        assertEquals(
            listOf(OdometerOutOfOrder(minKm = 38_251.0, maxKm = 38_412.0)),
            validate(input(occurredAt = between, odometerKm = 38_413.0, socBefore = 70)).issues
        )
        val result = validate(input(occurredAt = between, odometerKm = 38_300.0, socBefore = 80))
        assertEquals("1009", result.previous?.id?.value)
        assertEquals("1012", result.next?.id?.value)
    }

    @Test
    fun chargeBeforeFirstRecordOnlyNeedsToStayBelowIt() {
        val result = validate(input(occurredAt = at("2026-09-20T08:00"), odometerKm = 37_500.0))

        assertNull(result.previous)
        assertEquals("0928", result.next?.id?.value)
        assertEquals(listOf(OdometerOutOfOrder(minKm = 0.0, maxKm = 37_486.0)), result.issues)
    }

    @Test
    fun editingIgnoresTheRecordBeingEdited() {
        val original = appendixA.last()

        val result = ChargeRecordValidator.validate(
            input = input(occurredAt = original.occurredAt, odometerKm = original.odometerKm, socBefore = 64),
            existingRecords = appendixA,
            editingRecordId = original.id
        )

        assertTrue(result.issues.isEmpty())
        assertEquals("1009", result.previous?.id?.value)
        assertEquals(161.0, result.preview?.distanceKm)
    }

    @Test
    fun distanceOverTwoThousandKilometresIsOnlyAWarning() {
        val atThreshold = validate(input(odometerKm = 38_412.0 + 2_000, socBefore = 10, socAfter = 90))
        val overThreshold = validate(input(odometerKm = 38_412.0 + 2_345, socBefore = 10, socAfter = 90))

        assertTrue(atThreshold.issues.none { it is DistanceUnusuallyLarge })
        assertEquals(listOf(DistanceUnusuallyLarge(2_345.0)), overThreshold.issues.filterIsInstance<DistanceUnusuallyLarge>())
        assertTrue(overThreshold.canSave)
    }

    @Test
    fun stateOfChargeMustBeBetweenZeroAndHundred() {
        val tooHigh = validate(input(socAfter = 101))
        val negative = validate(input(socBefore = -1))

        assertEquals(listOf(SocOutOfRange(ChargeField.SOC_AFTER)), tooHigh.issues)
        assertEquals(listOf(SocOutOfRange(ChargeField.SOC_BEFORE)), negative.issues)
        assertTrue(validate(input(socBefore = 0, socAfter = 100)).canSave)
    }

    @Test
    fun socAfterMustBeAboveSocBefore() {
        assertEquals(listOf(SocAfterNotAboveBefore), validate(input(socBefore = 80, socAfter = 80)).issues)
        assertEquals(listOf(SocAfterNotAboveBefore), validate(input(socBefore = 80, socAfter = 60)).issues)
    }

    @Test
    fun socAboveLastChargeWarnsUnlessMarkedMissed() {
        val warned = validate(input(socBefore = 92, socAfter = 95))
        val missed = validate(input(socBefore = 92, socAfter = 95, missedPrevious = true))
        val equal = validate(input(socBefore = 90, socAfter = 95))

        assertEquals(listOf(SocAboveLastCharge(previousSocAfter = 90)), warned.issues)
        assertTrue(warned.canSave)
        assertEquals(SegmentAnomaly.SOC_NOT_DECREASED, warned.preview?.anomaly)
        assertTrue(missed.issues.isEmpty())
        assertEquals(SegmentStatus.MISSED, missed.preview?.status)
        assertTrue(equal.issues.none { it is SocAboveLastCharge })
    }

    @Test
    fun costIsRequiredAndMustNotBeNegative() {
        assertEquals(listOf(CostMissing), validate(input(costCents = null)).issues)
        assertEquals(listOf(CostNegative), validate(input(costCents = -1)).issues)
        assertTrue(validate(input(costCents = 0)).canSave)
    }

    @Test
    fun blankFormReportsMissingFieldsWithoutPreview() {
        val result = validate(input(odometerKm = null, socBefore = null, socAfter = null, costCents = null))

        assertEquals(
            listOf(
                OdometerMissing,
                SocMissing(ChargeField.SOC_BEFORE),
                SocMissing(ChargeField.SOC_AFTER),
                CostMissing
            ),
            result.issues
        )
        assertFalse(result.canSave)
        assertNull(result.preview)
        assertEquals(listOf(OdometerMissing), result.issuesFor(ChargeField.ODOMETER))
    }

    @Test
    fun firstEverChargeHasNoPreview() {
        val result = ChargeRecordValidator.validate(
            input = input(odometerKm = 12.0),
            existingRecords = emptyList()
        )

        assertTrue(result.canSave)
        assertNull(result.previous)
        assertNull(result.preview)
    }

    private fun validate(input: ChargeRecordInput): ChargeValidationResult {
        return ChargeRecordValidator.validate(input = input, existingRecords = appendixA)
    }

    private fun input(
        occurredAt: Instant = at("2026-10-13T22:05"),
        odometerKm: Double? = 38_468.0,
        socBefore: Int? = 80,
        socAfter: Int? = 90,
        costCents: Long? = 0,
        missedPrevious: Boolean = false
    ): ChargeRecordInput {
        return ChargeRecordInput(
            occurredAt = occurredAt,
            odometerKm = odometerKm,
            socBefore = socBefore,
            socAfter = socAfter,
            costCents = costCents,
            missedPrevious = missedPrevious
        )
    }

    private fun at(localDateTime: String) =
        LocalDateTime.parse(localDateTime).atZone(ZoneId.of(SAMPLE_ZONE)).toInstant()
}
