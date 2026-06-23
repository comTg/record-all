package com.vetoer.recordall.core.data.mapper

import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.model.ItemOverviewEntity
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.ItemOverview
import com.vetoer.recordall.core.model.Note
import com.vetoer.recordall.core.model.SyncState
import com.vetoer.recordall.core.model.TrackableItem
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal fun TrackableItemEntity.toModel(): TrackableItem {
    return TrackableItem(
        id = EntityId(id),
        name = name,
        description = description,
        iconKey = iconKey,
        colorKey = colorKey,
        sortOrder = sortOrder,
        archivedAt = archivedAt,
        reminderEnabled = reminderEnabled,
        reminderThresholdDays = reminderThresholdDays,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState.toSyncState()
    )
}

internal fun EventRecordEntity.toModel(): EventRecord {
    return EventRecord(
        id = EntityId(id),
        itemId = EntityId(itemId),
        occurredAt = occurredAt,
        timeZoneId = timeZoneId,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState.toSyncState()
    )
}

internal fun ItemOverviewEntity.toModel(
    today: LocalDate,
    zoneId: ZoneId
): ItemOverview {
    val trackableItem = item.toModel()
    val lastDate = lastOccurredAt?.atZone(zoneId)?.toLocalDate()
    val daysSinceLast = lastDate?.let { date ->
        ChronoUnit.DAYS.between(date, today).coerceAtLeast(0)
    }
    val reminderThresholdDays = trackableItem.reminderThresholdDays
    val attentionRequired = trackableItem.reminderEnabled &&
        reminderThresholdDays != null &&
        daysSinceLast != null &&
        daysSinceLast >= reminderThresholdDays

    return ItemOverview(
        item = trackableItem,
        lastOccurredAt = lastOccurredAt,
        daysSinceLast = daysSinceLast,
        latestNote = latestNote,
        attentionRequired = attentionRequired,
        eventCount = eventCount
    )
}

internal fun NoteEntity.toModel(): Note {
    return Note(
        id = EntityId(id),
        title = title,
        body = body,
        linkedItemId = linkedItemId?.let { EntityId(it) },
        linkedEventId = linkedEventId?.let { EntityId(it) },
        pinned = pinned,
        archivedAt = archivedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        version = version,
        syncState = syncState.toSyncState()
    )
}

internal fun String.toSyncState(): SyncState {
    return runCatching { SyncState.valueOf(this) }.getOrDefault(SyncState.LOCAL_ONLY)
}
