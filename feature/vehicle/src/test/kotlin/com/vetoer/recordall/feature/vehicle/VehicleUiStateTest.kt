package com.vetoer.recordall.feature.vehicle

import com.vetoer.recordall.core.domain.vehicle.StatsPeriod
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 用方案附录 A 的样例核对页面上显示的数字和文案(原型里的数字都来自这组数据)。 */
class VehicleUiStateTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 10, 13)
    private val vehicle = Vehicle(
        id = EntityId("car-1"),
        name = "我的电车",
        batteryCapacityKwh = 75.0,
        createdAt = Instant.parse("2026-09-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-09-01T00:00:00Z")
    )
    private val records = listOf(
        record("0928", "2026-09-28T22:10", 37_486.0, 41, 90, 0, ChargeType.HOME),
        record("1002", "2026-10-02T15:20", 37_798.0, 17, 80, 7_459, ChargeType.PUBLIC_DC),
        record("1005", "2026-10-05T22:40", 38_066.0, 27, 90, 0, ChargeType.HOME),
        record("1009", "2026-10-09T22:15", 38_251.0, 61, 90, 0, ChargeType.HOME),
        record("1012", "2026-10-12T21:50", 38_412.0, 64, 90, 0, ChargeType.HOME)
    )

    @Test
    fun homeStateMatchesPrototypeForThisMonth() {
        val state = buildVehicleHomeUiState(vehicle, records, today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)

        assertEquals("表显 38,412 km · 上次充电 1 天前", state.subtitle)
        assertEquals(MetricUi(value = "926", unit = "km", label = "行驶里程", caption = "日均 71 km"), state.distance)
        assertEquals("14.7", state.consumption?.value)
        assertEquals("kWh", state.consumption?.unit)
        // 9 月只有起点、没有有效区间,所以没有「较上月」。
        assertNull(state.consumption?.caption)
        assertEquals("¥74.59", state.cost?.value)
        assertEquals("4 次 · 充入约 136 kWh", state.cost?.caption)
        assertEquals("¥0.08", state.costPerKm?.value)
        assertEquals("实测满电续航 ≈ 512 km · 每 1% 电量约 5.1 km", state.rangeHint)
        assertNull(state.consumptionHint)
        assertFalse(state.capacityMissing)
    }

    @Test
    fun compositionMatchesPrototype() {
        val composition = buildVehicleHomeUiState(vehicle, records, today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)
            .composition!!

        assertEquals("充电构成 · 本月", composition.title)
        assertEquals(listOf(ChargeType.HOME, ChargeType.PUBLIC_DC), composition.rows.map { it.chargeType })
        assertEquals("3 次 · 充入 118%（约 89 kWh）", composition.rows[0].detail)
        assertEquals("¥0", composition.rows[0].cost)
        assertEquals(0.652f, composition.rows[0].share, 0.001f)
        assertEquals("1 次 · 充入 63%（约 47 kWh）", composition.rows[1].detail)
        assertEquals("¥74.59", composition.rows[1].cost)
        assertEquals("65% 的电来自家充，没花钱；公共快充充满一次约 ¥118", composition.conclusion)
    }

    @Test
    fun recentChargesShowLatestFirstWithSegmentConsumption() {
        val recent = buildVehicleHomeUiState(vehicle, records, today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)
            .recentCharges

        assertEquals(listOf("1012", "1009", "1005", "1002", "0928"), recent.map { it.id })
        val latest = recent.first()
        assertEquals("12", latest.dayOfMonth)
        assertEquals("周一", latest.weekday)
        assertEquals("21:50", latest.time)
        assertEquals("38,412 km", latest.odometer)
        assertEquals("+161 km", latest.distance)
        assertEquals("64→90%", latest.soc)
        assertEquals("¥0", latest.cost)
        assertEquals("12.1", latest.consumptionValue)
        assertEquals("kWh/百公里", latest.consumptionUnit)
        assertEquals("17.5", recent[3].consumptionValue)
        assertEquals("¥74.59", recent[3].cost)
        assertEquals("起点", recent.last().statusLabel)
        assertNull(recent.last().distance)
    }

    @Test
    fun trendWithSingleMonthExplainsInsteadOfDrawingAverage() {
        val trend = buildVehicleHomeUiState(vehicle, records, today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)
            .trend!!

        assertEquals(12, trend.bars.size)
        assertEquals("11月", trend.bars.first().label)
        assertEquals("1月", trend.bars[2].label)
        assertEquals("10", trend.bars.last().label)
        assertTrue(trend.bars.last().highlighted)
        assertEquals("14.7", trend.bars.last().valueLabel)
        assertNull(trend.average)
        assertEquals("目前只有 10 月的数据（14.7 kWh/百公里），记满几个月后能看出趋势。", trend.summary)
    }

    @Test
    fun withoutBatteryCapacityConsumptionUsesPercent() {
        val state = buildVehicleHomeUiState(
            vehicle.copy(batteryCapacityKwh = null),
            records,
            today,
            zone,
            StatsPeriod.MONTH,
            TrendMetric.CONSUMPTION
        )

        assertTrue(state.capacityMissing)
        assertEquals("19.5", state.consumption?.value)
        assertEquals("%", state.consumption?.unit)
        assertEquals("4 次 · 充入 181%", state.cost?.caption)
        assertEquals("3 次 · 充入 118%", state.composition?.rows?.first()?.detail)
    }

    @Test
    fun singleRecordAsksForAnotherCharge() {
        val state = buildVehicleHomeUiState(vehicle, records.take(1), today, zone, StatsPeriod.ALL, TrendMetric.DISTANCE)

        assertEquals("—", state.consumption?.value)
        assertEquals("再记一次充电就能算出电耗", state.consumptionHint)
        assertEquals("¥0", state.cost?.value)
        assertEquals("1 次 · 充入约 37 kWh", state.cost?.caption)
    }

    @Test
    fun noRecordsShowsFirstChargePrompt() {
        val state = buildVehicleHomeUiState(vehicle, emptyList(), today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)

        assertEquals("", state.subtitle)
        assertTrue(state.recentCharges.isEmpty())
        assertNull(state.distance)
    }

    @Test
    fun comparesConsumptionAndCostWithLastMonth() {
        // 9 月:500 km 用 80%(16%/百公里),每 1% 电 ¥0.5 → 每公里 ¥0.08。
        val offset = 9_500.0 - 37_486.0
        val withSeptember = listOf(
            record("aug", "2026-08-30T20:00", 9_000.0, 30, 90, 0, ChargeType.HOME),
            record("sep", "2026-09-10T20:00", 9_500.0, 10, 90, 4_000, ChargeType.PUBLIC_AC)
        ) + records.drop(1).map { it.copy(odometerKm = it.odometerKm + offset) }

        val state = buildVehicleHomeUiState(vehicle, withSeptember, today, zone, StatsPeriod.MONTH, TrendMetric.CONSUMPTION)

        // 10 月 19.55%/百公里,较 9 月的 16% 高 22%;每公里 ¥0.0806,较 ¥0.08 几乎持平。
        assertEquals("↑ 22% 较上月", state.consumption?.caption)
        assertEquals(CaptionTone.WORSE, state.consumption?.captionTone)
        assertEquals("与上月持平", state.costPerKm?.caption)
        assertEquals(CaptionTone.NEUTRAL, state.costPerKm?.captionTone)
    }

    @Test
    fun chargeRecordsAreGroupedByMonthWithSegmentDistance() {
        val state = buildChargeRecordsUiState(vehicle, records, filter = null)

        assertEquals(listOf("2026年10月", "2026年9月"), state.groups.map { it.title })
        assertEquals("4 次 · 926 km · ¥74.59", state.groups[0].summary)
        assertEquals("1 次 · 0 km · ¥0", state.groups[1].summary)
        assertEquals(listOf("1012", "1009", "1005", "1002"), state.groups[0].records.map { it.id })
    }

    @Test
    fun filteringKeepsEachRowsOwnSegment() {
        val state = buildChargeRecordsUiState(vehicle, records, filter = ChargeType.HOME)

        assertEquals("3 次 · 614 km · ¥0", state.groups[0].summary)
        assertEquals("+268 km", state.groups[0].records.last().distance)
    }

    @Test
    fun summaryCardShowsLastChargeAndThisMonth() {
        val state = buildVehicleSummaryUiState(vehicle, records, today, zone)

        assertEquals("上次充电 10月12日\n本月 926 km · 14.7 kWh/百公里", state.summary)
        assertEquals(1L, state.daysSinceLastCharge)
    }

    @Test
    fun summaryCardWithoutRecordsInvitesFirstCharge() {
        val state = buildVehicleSummaryUiState(vehicle, emptyList(), today, zone)

        assertNull(state.daysSinceLastCharge)
        assertTrue(state.summary.startsWith("还没有充电记录"))
    }

    private fun record(
        id: String,
        localDateTime: String,
        odometerKm: Double,
        socBefore: Int,
        socAfter: Int,
        costCents: Long,
        chargeType: ChargeType
    ): ChargeRecord {
        val occurredAt = LocalDateTime.parse(localDateTime).atZone(zone).toInstant()
        return ChargeRecord(
            id = EntityId(id),
            vehicleId = vehicle.id,
            occurredAt = occurredAt,
            timeZoneId = zone.id,
            odometerKm = odometerKm,
            socBefore = socBefore,
            socAfter = socAfter,
            costCents = costCents,
            chargeType = chargeType,
            createdAt = occurredAt,
            updatedAt = occurredAt
        )
    }
}
