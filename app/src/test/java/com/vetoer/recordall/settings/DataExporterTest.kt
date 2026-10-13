package com.vetoer.recordall.settings

import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.Note
import com.vetoer.recordall.core.model.TrackableItem
import com.vetoer.recordall.core.model.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class DataExporterTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val createdAt = Instant.parse("2026-09-01T00:00:00Z")
    private val vehicle = Vehicle(
        id = EntityId("car-1"),
        name = "我的电车",
        batteryCapacityKwh = 75.0,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test
    fun jsonBackupIncludesVehicleDataAsVersion2() {
        val records = listOf(
            charge("c1", "2026-09-28T22:10", 37_486.0, 41, 90, 0, ChargeType.HOME),
            charge("c2", "2026-10-02T15:20", 37_798.0, 17, 80, 7_459, ChargeType.PUBLIC_DC)
                .copy(location = "服务区", missedPrevious = true)
        )

        val json = JSONObject(
            DataExporter.buildJson(
                items = listOf(item()),
                events = listOf(event()),
                notes = listOf(note()),
                vehicles = listOf(vehicle, vehicle.copy(id = EntityId("car-2"), name = "旧车", batteryCapacityKwh = null, archivedAt = createdAt)),
                chargeRecords = records,
                exportedAtIso = "2026-10-13T00:00:00Z"
            )
        )

        assertEquals(2, json.getInt("version"))
        assertEquals(1, json.getJSONArray("items").length())
        assertEquals(1, json.getJSONArray("events").length())
        assertEquals(1, json.getJSONArray("notes").length())

        val vehicles = json.getJSONArray("vehicles")
        assertEquals(2, vehicles.length())
        assertEquals("我的电车", vehicles.getJSONObject(0).getString("name"))
        assertEquals(75.0, vehicles.getJSONObject(0).getDouble("batteryCapacityKwh"), 0.0)
        assertFalse(vehicles.getJSONObject(0).getBoolean("archived"))
        assertEquals("2026-09-01T00:00:00Z", vehicles.getJSONObject(0).getString("createdAt"))
        assertTrue(vehicles.getJSONObject(1).isNull("batteryCapacityKwh"))
        assertTrue(vehicles.getJSONObject(1).getBoolean("archived"))

        val charges = json.getJSONArray("chargeRecords")
        assertEquals(2, charges.length())
        val fast = charges.getJSONObject(1)
        assertEquals("car-1", fast.getString("vehicleId"))
        assertEquals("Asia/Shanghai", fast.getString("timeZoneId"))
        assertEquals(37_798.0, fast.getDouble("odometerKm"), 0.0)
        assertEquals(17, fast.getInt("socBefore"))
        assertEquals(80, fast.getInt("socAfter"))
        assertEquals(7_459L, fast.getLong("costCents"))
        assertEquals("PUBLIC_DC", fast.getString("chargeType"))
        assertTrue(fast.getBoolean("missedPrevious"))
        assertEquals("服务区", fast.getString("location"))
        assertTrue(fast.isNull("note"))
        assertEquals(records[1].occurredAt.toString(), fast.getString("occurredAt"))
    }

    @Test
    fun chargeCsvComputesSegmentColumns() {
        val csv = DataExporter.buildChargeRecordsCsv(
            vehicles = listOf(vehicle),
            chargeRecords = listOf(
                charge("c1", "2026-09-28T22:10", 37_486.0, 41, 90, 0, ChargeType.HOME),
                charge("c2", "2026-10-02T15:20", 37_798.0, 17, 80, 7_459, ChargeType.PUBLIC_DC),
                charge("c3", "2026-10-03T08:00", 37_810.0, 78, 82, 0, ChargeType.HOME)
            )
        )

        val lines = csv.trimEnd('\n').split('\n')
        assertEquals(
            "时间,车辆,方式,表显里程(km),充前%,充后%,金额(元),区间里程(km),区间用电%," +
                "区间电耗(%/百公里),区间电耗(kWh/百公里),区间状态,地点,备注",
            lines[0]
        )
        assertEquals("2026-09-28 22:10,我的电车,家充,37486,41,90,0.00,,,,,起点,,", lines[1])
        // 附录 A:312 km 用 73% → 23.40%/百公里,75 kWh 时 17.55 kWh/百公里。
        assertEquals("2026-10-02 15:20,我的电车,公共快充,37798,17,80,74.59,312,73,23.40,17.55,正常,,", lines[2])
        // 12 km 只用 2%:区间太短,列表不显示电耗,但导出给出原始值方便核对。
        assertEquals("2026-10-03 08:00,我的电车,家充,37810,78,82,0.00,12,2,16.67,12.50,区间太短,,", lines[3])
    }

    @Test
    fun chargeCsvLeavesKwhBlankWithoutCapacityAndKeepsVehiclesApart() {
        val noCapacity = vehicle.copy(id = EntityId("car-2"), name = "小白", batteryCapacityKwh = null)
        val csv = DataExporter.buildChargeRecordsCsv(
            vehicles = listOf(vehicle, noCapacity),
            chargeRecords = listOf(
                charge("b1", "2026-10-01T08:00", 1_000.0, 50, 90, 0, ChargeType.HOME, vehicleId = noCapacity.id),
                charge("a1", "2026-10-01T09:00", 5_000.0, 40, 90, 0, ChargeType.HOME),
                charge("b2", "2026-10-02T08:00", 1_200.0, 50, 90, 0, ChargeType.HOME, vehicleId = noCapacity.id),
                charge("a2", "2026-10-02T09:00", 5_100.0, 75, 90, 0, ChargeType.HOME, missedPrevious = true)
            )
        )

        val lines = csv.trimEnd('\n').split('\n')
        // 按车辆分组:先「我的电车」(创建在前),再「小白」;区间只在同一辆车内计算。
        assertEquals(listOf("我的电车", "我的电车", "小白", "小白"), lines.drop(1).map { it.split(',')[1] })
        assertEquals("2026-10-02 09:00,我的电车,家充,5100,75,90,0.00,100,15,,,漏记,,", lines[2])
        assertEquals("2026-10-02 08:00,小白,家充,1200,50,90,0.00,200,40,20.00,,正常,,", lines[4])
    }

    @Test
    fun chargeCsvEscapesCommasQuotesAndLineBreaks() {
        val csv = DataExporter.buildChargeRecordsCsv(
            vehicles = listOf(vehicle.copy(name = "小白,长续航")),
            chargeRecords = listOf(
                charge("c1", "2026-10-01T08:00", 1_000.0, 50, 90, 0, ChargeType.OTHER)
                    .copy(location = "\"超充\"站", note = "第一行\n第二行")
            )
        )

        val row = csv.substringAfter('\n')
        assertTrue(row.contains(",\"小白,长续航\","))
        assertTrue(row.contains(",\"\"\"超充\"\"站\","))
        assertTrue(row.endsWith(",\"第一行\n第二行\"\n"))
    }

    private fun charge(
        id: String,
        localDateTime: String,
        odometerKm: Double,
        socBefore: Int,
        socAfter: Int,
        costCents: Long,
        chargeType: ChargeType,
        vehicleId: EntityId = vehicle.id,
        missedPrevious: Boolean = false
    ): ChargeRecord {
        val occurredAt = LocalDateTime.parse(localDateTime).atZone(zone).toInstant()
        return ChargeRecord(
            id = EntityId(id),
            vehicleId = vehicleId,
            occurredAt = occurredAt,
            timeZoneId = zone.id,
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

    private fun item() = TrackableItem(
        id = EntityId("haircut"),
        name = "理发",
        createdAt = createdAt,
        updatedAt = createdAt
    )

    private fun event() = EventRecord(
        id = EntityId("event-1"),
        itemId = EntityId("haircut"),
        occurredAt = createdAt,
        timeZoneId = zone.id,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    private fun note() = Note(
        id = EntityId("note-1"),
        title = "换店",
        body = "试试新的店",
        createdAt = createdAt,
        updatedAt = createdAt
    )
}
