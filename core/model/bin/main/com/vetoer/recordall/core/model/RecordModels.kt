package com.vetoer.recordall.core.model

import java.time.Instant

@JvmInline
value class EntityId(val value: String)

enum class SyncState {
    LOCAL_ONLY,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_DELETE,
    SYNCED,
    CONFLICT
}

data class TrackableItem(
    val id: EntityId,
    val name: String,
    val description: String? = null,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val sortOrder: Int = 0,
    val archivedAt: Instant? = null,
    val reminderEnabled: Boolean = false,
    val reminderThresholdDays: Int? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class EventRecord(
    val id: EntityId,
    val itemId: EntityId,
    val occurredAt: Instant,
    val timeZoneId: String,
    val note: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class Note(
    val id: EntityId,
    val title: String,
    val body: String,
    val linkedItemId: EntityId? = null,
    val linkedEventId: EntityId? = null,
    val pinned: Boolean = false,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class ItemOverview(
    val item: TrackableItem,
    val lastOccurredAt: Instant?,
    val daysSinceLast: Long?,
    val latestNote: String?,
    val attentionRequired: Boolean,
    val eventCount: Int = 0
)
