package com.vetoer.recordall.settings

import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.Note
import com.vetoer.recordall.core.model.TrackableItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地数据导出。JSON 用于完整备份(事项 + 事件 + 笔记),CSV 用于事件明细。
 * 不做任何网络上传——导出内容由调用方写入用户选择的位置。
 */
object DataExporter {
    fun buildJson(
        items: List<TrackableItem>,
        events: List<EventRecord>,
        notes: List<Note>,
        exportedAtIso: String
    ): String {
        val root = JSONObject()
        root.put("version", 1)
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

    private fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }
}
