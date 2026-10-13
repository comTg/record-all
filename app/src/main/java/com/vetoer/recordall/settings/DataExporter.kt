package com.vetoer.recordall.settings

import com.vetoer.recordall.core.domain.vehicle.BatteryUnits
import com.vetoer.recordall.core.domain.vehicle.ChargeSegmentCalculator
import com.vetoer.recordall.core.domain.vehicle.SegmentStatus
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.Note
import com.vetoer.recordall.core.model.TrackableItem
import com.vetoer.recordall.core.model.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 本地数据导出。JSON 用于完整备份(事项 + 事件 + 笔记 + 用车),CSV 用于事件明细和充电明细。
 * 不做任何网络上传——导出内容由调用方写入用户选择的位置。
 */
object DataExporter {
    /** v2 起包含 `vehicles`、`chargeRecords`。 */
    const val JSON_VERSION = 2

    private val chargeTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun buildJson(
        items: List<TrackableItem>,
        events: List<EventRecord>,
        notes: List<Note>,
        vehicles: List<Vehicle>,
        chargeRecords: List<ChargeRecord>,
        exportedAtIso: String
    ): String {
        val root = JSONObject()
        root.put("version", JSON_VERSION)
        root.put("exportedAt", exportedAtIso)

        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(
                JSONObject().apply {
                    put("id", item.id.value)
                    put("name", item.name)
                    put("description", item.description ?: JSONObject.NULL)
                    put("iconKey", item.iconKey ?: JSONObject.NULL)
                    put("colorKey", item.colorKey ?: JSONObject.NULL)
                    put("sortOrder", item.sortOrder)
                    put("archived", item.archivedAt != null)
                    put("reminderEnabled", item.reminderEnabled)
                    put("reminderThresholdDays", item.reminderThresholdDays ?: JSONObject.NULL)
                }
            )
        }
        root.put("items", itemsArray)

        val eventsArray = JSONArray()
        events.forEach { event ->
            eventsArray.put(
                JSONObject().apply {
                    put("id", event.id.value)
                    put("itemId", event.itemId.value)
                    put("occurredAt", event.occurredAt.toString())
                    put("timeZoneId", event.timeZoneId)
                    put("note", event.note ?: JSONObject.NULL)
                }
            )
        }
        root.put("events", eventsArray)

        val notesArray = JSONArray()
        notes.forEach { note ->
            notesArray.put(
                JSONObject().apply {
                    put("id", note.id.value)
                    put("title", note.title)
                    put("body", note.body)
                    put("linkedItemId", note.linkedItemId?.value ?: JSONObject.NULL)
                    put("linkedEventId", note.linkedEventId?.value ?: JSONObject.NULL)
                    put("pinned", note.pinned)
                }
            )
        }
        root.put("notes", notesArray)

        val vehiclesArray = JSONArray()
        vehicles.forEach { vehicle ->
            vehiclesArray.put(
                JSONObject().apply {
                    put("id", vehicle.id.value)
                    put("name", vehicle.name)
                    put("batteryCapacityKwh", vehicle.batteryCapacityKwh ?: JSONObject.NULL)
                    put("archived", vehicle.archivedAt != null)
                    // 当前车辆取最早创建的未归档车辆,导入时需要靠它还原顺序。
                    put("createdAt", vehicle.createdAt.toString())
                }
            )
        }
        root.put("vehicles", vehiclesArray)

        val chargeRecordsArray = JSONArray()
        chargeRecords.forEach { record ->
            chargeRecordsArray.put(
                JSONObject().apply {
                    put("id", record.id.value)
                    put("vehicleId", record.vehicleId.value)
                    put("occurredAt", record.occurredAt.toString())
                    put("timeZoneId", record.timeZoneId)
                    put("odometerKm", record.odometerKm)
                    put("socBefore", record.socBefore)
                    put("socAfter", record.socAfter)
                    put("costCents", record.costCents)
                    put("chargeType", record.chargeType.name)
                    put("missedPrevious", record.missedPrevious)
                    put("location", record.location ?: JSONObject.NULL)
                    put("note", record.note ?: JSONObject.NULL)
                }
            )
        }
        root.put("chargeRecords", chargeRecordsArray)

        return root.toString(2)
    }

    fun buildEventsCsv(
        items: List<TrackableItem>,
        events: List<EventRecord>
    ): String {
        val nameById = items.associate { it.id.value to it.name }
        val builder = StringBuilder()
        builder.append("事件ID,事项ID,事项名称,发生时间,备注\n")
        events.forEach { event ->
            val row = listOf(
                event.id.value,
                event.itemId.value,
                nameById[event.itemId.value] ?: "",
                event.occurredAt.toString(),
                event.note ?: ""
            ).joinToString(",") { escapeCsv(it) }
            builder.append(row).append("\n")
        }
        return builder.toString()
    }

    /**
     * 充电明细。区间里程、用电和电耗在导出时按每辆车的全部记录计算,方便在表格里核对;
     * 电耗只给有效区间(正常、区间太短)填值,kWh 列在没填电池容量时留空。
     */
    fun buildChargeRecordsCsv(
        vehicles: List<Vehicle>,
        chargeRecords: List<ChargeRecord>
    ): String {
        val vehicleById = vehicles.associateBy { it.id }
        val vehicleOrder = vehicles.map { it.id }
        val builder = StringBuilder()
        builder.append(
            "时间,车辆,方式,表显里程(km),充前%,充后%,金额(元),区间里程(km),区间用电%," +
                "区间电耗(%/百公里),区间电耗(kWh/百公里),区间状态,地点,备注\n"
        )
        chargeRecords
            .groupBy { it.vehicleId }
            .entries
            .sortedBy { (vehicleId, _) -> vehicleOrder.indexOf(vehicleId).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .forEach { (vehicleId, records) ->
                val vehicle = vehicleById[vehicleId]
                ChargeSegmentCalculator.calculate(records).forEach { segment ->
                    val record = segment.record
                    val consumption = segment.consumptionPercentPer100Km
                    val row = listOf(
                        record.occurredAt.atZone(record.zoneOrDefault()).format(chargeTimeFormatter),
                        vehicle?.name.orEmpty(),
                        record.chargeType.csvLabel(),
                        plainNumber(record.odometerKm),
                        record.socBefore.toString(),
                        record.socAfter.toString(),
                        BigDecimal.valueOf(record.costCents).movePointLeft(2).toPlainString(),
                        segment.distanceKm?.let(::plainNumber).orEmpty(),
                        segment.socUsedPercent?.toString().orEmpty(),
                        consumption?.let(::twoDecimals).orEmpty(),
                        consumption
                            ?.let { BatteryUnits.percentToKwh(it, vehicle?.batteryCapacityKwh) }
                            ?.let(::twoDecimals)
                            .orEmpty(),
                        segment.status.csvLabel(),
                        record.location.orEmpty(),
                        record.note.orEmpty()
                    ).joinToString(",") { escapeCsv(it) }
                    builder.append(row).append("\n")
                }
            }
        return builder.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    private fun plainNumber(value: Double): String =
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    private fun twoDecimals(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun ChargeRecord.zoneOrDefault(): ZoneId =
        runCatching { ZoneId.of(timeZoneId) }.getOrDefault(ZoneId.systemDefault())

    private fun ChargeType.csvLabel(): String = when (this) {
        ChargeType.HOME -> "家充"
        ChargeType.PUBLIC_AC -> "公共慢充"
        ChargeType.PUBLIC_DC -> "公共快充"
        ChargeType.OTHER -> "其他"
    }

    private fun SegmentStatus.csvLabel(): String = when (this) {
        SegmentStatus.START -> "起点"
        SegmentStatus.NORMAL -> "正常"
        SegmentStatus.SHORT -> "区间太短"
        SegmentStatus.MISSED -> "漏记"
        SegmentStatus.NO_DISTANCE -> "里程未增加"
        SegmentStatus.ANOMALY -> "异常"
    }
}
