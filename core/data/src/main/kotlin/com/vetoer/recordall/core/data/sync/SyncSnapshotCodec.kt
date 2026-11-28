package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity
import com.vetoer.recordall.core.model.SyncState
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * 同步快照的 JSON 格式。
 *
 * - 时间用 ISO-8601 字符串,和数据库里的毫秒精度一致,读写无损。
 * - `sync_state` 是本机状态,不写入快照;读出来的行一律视为 [SyncState.SYNCED]。
 * - 每张表的行按 id 排序,内容不变时文件也不变,方便对比。
 *
 * 格式演进:新增表或字段时提升 [SCHEMA_VERSION]。旧版本 App 读到更高的版本会停止同步,
 * 而不是用缺字段的数据覆盖新版本写入的内容。
 */
object SyncSnapshotCodec {
    const val FORMAT = "record-all-sync"
    const val SCHEMA_VERSION = 1

    fun encode(snapshot: SyncSnapshot, generatedAt: Instant): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("generatedAt", generatedAt.toString())
        root.put(KEY_ITEMS, snapshot.items.sortedBy { it.id }.toJsonArray { it.toJson() })
        root.put(KEY_EVENTS, snapshot.events.sortedBy { it.id }.toJsonArray { it.toJson() })
        root.put(KEY_NOTES, snapshot.notes.sortedBy { it.id }.toJsonArray { it.toJson() })
        root.put(KEY_VEHICLES, snapshot.vehicles.sortedBy { it.id }.toJsonArray { it.toJson() })
        root.put(KEY_CHARGE_RECORDS, snapshot.chargeRecords.sortedBy { it.id }.toJsonArray { it.toJson() })
        return root.toString(2)
    }

    /**
     * @throws SyncFormatException 内容不是有效快照([SyncFormatException.Reason.CORRUPT]),
     *   或来自更新版本的 App([SyncFormatException.Reason.UNSUPPORTED_VERSION])。
     */
    fun decode(content: String): SyncSnapshot {
        val root = try {
            JSONObject(content)
        } catch (e: JSONException) {
            throw SyncFormatException(SyncFormatException.Reason.CORRUPT, "云端同步文件不是有效的 JSON", e)
        }
        if (root.optString("format") != FORMAT) {
            throw SyncFormatException(SyncFormatException.Reason.CORRUPT, "云端文件不是 Record All 的同步数据")
        }
        val schemaVersion = root.optInt("schemaVersion", 0)
        if (schemaVersion > SCHEMA_VERSION) {
            throw SyncFormatException(
                SyncFormatException.Reason.UNSUPPORTED_VERSION,
                "云端数据来自更新版本的 Record All，请先升级 App 再同步"
            )
        }
        if (schemaVersion < 1) {
            throw SyncFormatException(SyncFormatException.Reason.CORRUPT, "云端同步文件缺少版本号")
        }
        return try {
            SyncSnapshot(
                items = root.rows(KEY_ITEMS) { it.toItem() },
                events = root.rows(KEY_EVENTS) { it.toEvent() },
                notes = root.rows(KEY_NOTES) { it.toNote() },
                vehicles = root.rows(KEY_VEHICLES) { it.toVehicle() },
                chargeRecords = root.rows(KEY_CHARGE_RECORDS) { it.toChargeRecord() }
            )
        } catch (e: JSONException) {
            throw SyncFormatException(SyncFormatException.Reason.CORRUPT, "云端同步文件内容不完整", e)
        } catch (e: DateTimeParseException) {
            throw SyncFormatException(SyncFormatException.Reason.CORRUPT, "云端同步文件里有无效的时间", e)
        }
    }

    private const val KEY_ITEMS = "trackableItems"
    private const val KEY_EVENTS = "eventRecords"
    private const val KEY_NOTES = "notes"
    private const val KEY_VEHICLES = "vehicles"
    private const val KEY_CHARGE_RECORDS = "chargeRecords"

    private val SYNCED = SyncState.SYNCED.name

    private fun TrackableItemEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        putNullable("description", description)
        putNullable("iconKey", iconKey)
        putNullable("colorKey", colorKey)
        put("sortOrder", sortOrder)
        putInstant("archivedAt", archivedAt)
        put("reminderEnabled", reminderEnabled)
        putNullable("reminderThresholdDays", reminderThresholdDays)
        putMeta(createdAt, updatedAt, deletedAt, version)
    }

    private fun JSONObject.toItem() = TrackableItemEntity(
        id = getString("id"),
        name = getString("name"),
        description = stringOrNull("description"),
        iconKey = stringOrNull("iconKey"),
        colorKey = stringOrNull("colorKey"),
        sortOrder = getInt("sortOrder"),
        archivedAt = instantOrNull("archivedAt"),
        reminderEnabled = getBoolean("reminderEnabled"),
        reminderThresholdDays = intOrNull("reminderThresholdDays"),
        createdAt = instant("createdAt"),
        updatedAt = instant("updatedAt"),
        deletedAt = instantOrNull("deletedAt"),
        version = getLong("version"),
        syncState = SYNCED
    )

    private fun EventRecordEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("itemId", itemId)
        put("occurredAt", occurredAt.toString())
        put("timeZoneId", timeZoneId)
        putNullable("note", note)
        putMeta(createdAt, updatedAt, deletedAt, version)
    }

    private fun JSONObject.toEvent() = EventRecordEntity(
        id = getString("id"),
        itemId = getString("itemId"),
        occurredAt = instant("occurredAt"),
        timeZoneId = getString("timeZoneId"),
        note = stringOrNull("note"),
        createdAt = instant("createdAt"),
        updatedAt = instant("updatedAt"),
        deletedAt = instantOrNull("deletedAt"),
        version = getLong("version"),
        syncState = SYNCED
    )

    private fun NoteEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("body", body)
        putNullable("linkedItemId", linkedItemId)
        putNullable("linkedEventId", linkedEventId)
        put("pinned", pinned)
        putInstant("archivedAt", archivedAt)
        putMeta(createdAt, updatedAt, deletedAt, version)
    }

    private fun JSONObject.toNote() = NoteEntity(
        id = getString("id"),
        title = getString("title"),
        body = getString("body"),
        linkedItemId = stringOrNull("linkedItemId"),
        linkedEventId = stringOrNull("linkedEventId"),
        pinned = getBoolean("pinned"),
        archivedAt = instantOrNull("archivedAt"),
        createdAt = instant("createdAt"),
        updatedAt = instant("updatedAt"),
        deletedAt = instantOrNull("deletedAt"),
        version = getLong("version"),
        syncState = SYNCED
    )

    private fun VehicleEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        putNullable("batteryCapacityKwh", batteryCapacityKwh)
        putInstant("archivedAt", archivedAt)
        putMeta(createdAt, updatedAt, deletedAt, version)
    }

    private fun JSONObject.toVehicle() = VehicleEntity(
        id = getString("id"),
        name = getString("name"),
        batteryCapacityKwh = doubleOrNull("batteryCapacityKwh"),
        archivedAt = instantOrNull("archivedAt"),
        createdAt = instant("createdAt"),
        updatedAt = instant("updatedAt"),
        deletedAt = instantOrNull("deletedAt"),
        version = getLong("version"),
        syncState = SYNCED
    )

    private fun ChargeRecordEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("vehicleId", vehicleId)
        put("occurredAt", occurredAt.toString())
        put("timeZoneId", timeZoneId)
        put("odometerKm", odometerKm)
        put("socBefore", socBefore)
        put("socAfter", socAfter)
        put("costCents", costCents)
        put("chargeType", chargeType)
        put("missedPrevious", missedPrevious)
        putNullable("location", location)
        putNullable("note", note)
        putMeta(createdAt, updatedAt, deletedAt, version)
    }

    private fun JSONObject.toChargeRecord() = ChargeRecordEntity(
        id = getString("id"),
        vehicleId = getString("vehicleId"),
        occurredAt = instant("occurredAt"),
        timeZoneId = getString("timeZoneId"),
        odometerKm = getDouble("odometerKm"),
        socBefore = getInt("socBefore"),
        socAfter = getInt("socAfter"),
        costCents = getLong("costCents"),
        chargeType = getString("chargeType"),
        missedPrevious = getBoolean("missedPrevious"),
        location = stringOrNull("location"),
        note = stringOrNull("note"),
        createdAt = instant("createdAt"),
        updatedAt = instant("updatedAt"),
        deletedAt = instantOrNull("deletedAt"),
        version = getLong("version"),
        syncState = SYNCED
    )

    private inline fun <T> List<T>.toJsonArray(toJson: (T) -> JSONObject): JSONArray {
        val array = JSONArray()
        forEach { array.put(toJson(it)) }
        return array
    }

    private inline fun <T> JSONObject.rows(key: String, parse: (JSONObject) -> T): List<T> {
        val array = optJSONArray(key) ?: return emptyList()
        return List(array.length()) { index -> parse(array.getJSONObject(index)) }
    }

    private fun JSONObject.putMeta(createdAt: Instant, updatedAt: Instant, deletedAt: Instant?, version: Long) {
        put("createdAt", createdAt.toString())
        put("updatedAt", updatedAt.toString())
        putInstant("deletedAt", deletedAt)
        put("version", version)
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.putInstant(key: String, value: Instant?) {
        put(key, value?.toString() ?: JSONObject.NULL)
    }

    private fun JSONObject.isAbsent(key: String): Boolean = !has(key) || isNull(key)

    private fun JSONObject.stringOrNull(key: String): String? = if (isAbsent(key)) null else getString(key)

    private fun JSONObject.intOrNull(key: String): Int? = if (isAbsent(key)) null else getInt(key)

    private fun JSONObject.doubleOrNull(key: String): Double? = if (isAbsent(key)) null else getDouble(key)

    private fun JSONObject.instant(key: String): Instant = Instant.parse(getString(key))

    private fun JSONObject.instantOrNull(key: String): Instant? = stringOrNull(key)?.let(Instant::parse)
}

class SyncFormatException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    enum class Reason {
        /** 文件损坏或不是同步文件:可以用本地数据重建。 */
        CORRUPT,

        /** 来自更新版本的 App:不能覆盖,需要升级。 */
        UNSUPPORTED_VERSION
    }
}
