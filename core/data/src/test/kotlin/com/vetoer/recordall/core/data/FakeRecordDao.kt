package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.database.RecordDao
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.model.ItemOverviewEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class FakeRecordDao : RecordDao {
    private val itemsFlow = MutableStateFlow<List<TrackableItemEntity>>(emptyList())
    private val eventsFlow = MutableStateFlow<List<EventRecordEntity>>(emptyList())
    private val notesFlow = MutableStateFlow<List<NoteEntity>>(emptyList())

    val items: List<TrackableItemEntity>
        get() = itemsFlow.value

    val events: List<EventRecordEntity>
        get() = eventsFlow.value

    val notes: List<NoteEntity>
        get() = notesFlow.value

    private fun overviewOf(item: TrackableItemEntity): ItemOverviewEntity {
        val itemEvents = events.filter { it.itemId == item.id && it.deletedAt == null }
        val latest = itemEvents.maxByOrNull { it.occurredAt }
        return ItemOverviewEntity(
            item = item,
            lastOccurredAt = latest?.occurredAt,
            latestNote = latest?.note,
            eventCount = itemEvents.size
        )
    }

    override fun observeItemOverviews(): Flow<List<ItemOverviewEntity>> {
        return itemsFlow.map { items ->
            items.filter { it.deletedAt == null && it.archivedAt == null }.map(::overviewOf)
        }
    }

    override fun observeArchivedItemOverviews(): Flow<List<ItemOverviewEntity>> {
        return itemsFlow.map { items ->
            items.filter { it.deletedAt == null && it.archivedAt != null }.map(::overviewOf)
        }
    }

    override fun observeEventsForItem(itemId: String): Flow<List<EventRecordEntity>> {
        return eventsFlow.map { events ->
            events.filter { it.itemId == itemId && it.deletedAt == null }
                .sortedByDescending { it.occurredAt }
        }
    }

    override fun observeEventCountBetween(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<Int> {
        return eventsFlow.map { events ->
            events.count { event ->
                event.deletedAt == null &&
                    event.occurredAt >= startInclusive &&
                    event.occurredAt < endExclusive
            }
        }
    }

    override fun observeEventsBetween(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<List<EventRecordEntity>> {
        return eventsFlow.map { events ->
            events.filter {
                it.deletedAt == null &&
                    it.occurredAt >= startInclusive &&
                    it.occurredAt < endExclusive
            }.sortedByDescending { it.occurredAt }
        }
    }

    override fun observeAllEvents(): Flow<List<EventRecordEntity>> {
        return eventsFlow.map { events ->
            events.filter { it.deletedAt == null }.sortedByDescending { it.occurredAt }
        }
    }

    override suspend fun itemCount(): Int {
        return items.size
    }

    override suspend fun maxSortOrder(): Int? {
        return items.filter { it.deletedAt == null }.maxOfOrNull { it.sortOrder }
    }

    override suspend fun upsertItem(item: TrackableItemEntity) {
        itemsFlow.value = items.upsertById(item) { it.id }
    }

    override suspend fun upsertItems(items: List<TrackableItemEntity>) {
        items.forEach { upsertItem(it) }
    }

    override suspend fun upsertEvent(event: EventRecordEntity) {
        eventsFlow.value = events.upsertById(event) { it.id }
    }

    override suspend fun upsertEvents(events: List<EventRecordEntity>) {
        events.forEach { upsertEvent(it) }
    }

    override suspend fun softDeleteEvent(
        eventId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        eventsFlow.value = events.map { event ->
            if (event.id == eventId && event.deletedAt == null) {
                event.copy(
                    deletedAt = deletedAt,
                    updatedAt = deletedAt,
                    version = event.version + 1,
                    syncState = syncState
                )
            } else {
                event
            }
        }
    }

    override suspend fun updateItem(
        itemId: String,
        name: String,
        colorKey: String?,
        iconKey: String?,
        description: String?,
        reminderEnabled: Boolean,
        reminderThresholdDays: Int?,
        updatedAt: Instant,
        syncState: String
    ) {
        itemsFlow.value = items.map { item ->
            if (item.id == itemId && item.deletedAt == null) {
                item.copy(
                    name = name,
                    colorKey = colorKey,
                    iconKey = iconKey,
                    description = description,
                    reminderEnabled = reminderEnabled,
                    reminderThresholdDays = reminderThresholdDays,
                    updatedAt = updatedAt,
                    version = item.version + 1,
                    syncState = syncState
                )
            } else {
                item
            }
        }
    }

    override suspend fun setItemArchived(
        itemId: String,
        archivedAt: Instant?,
        updatedAt: Instant,
        syncState: String
    ) {
        itemsFlow.value = items.map { item ->
            if (item.id == itemId && item.deletedAt == null) {
                item.copy(
                    archivedAt = archivedAt,
                    updatedAt = updatedAt,
                    version = item.version + 1,
                    syncState = syncState
                )
            } else {
                item
            }
        }
    }

    override suspend fun softDeleteItem(
        itemId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        itemsFlow.value = items.map { item ->
            if (item.id == itemId && item.deletedAt == null) {
                item.copy(
                    deletedAt = deletedAt,
                    updatedAt = deletedAt,
                    version = item.version + 1,
                    syncState = syncState
                )
            } else {
                item
            }
        }
    }

    override suspend fun softDeleteEventsForItem(
        itemId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        eventsFlow.value = events.map { event ->
            if (event.itemId == itemId && event.deletedAt == null) {
                event.copy(
                    deletedAt = deletedAt,
                    updatedAt = deletedAt,
                    version = event.version + 1,
                    syncState = syncState
                )
            } else {
                event
            }
        }
    }

    override suspend fun updateEvent(
        eventId: String,
        occurredAt: Instant,
        timeZoneId: String,
        note: String?,
        updatedAt: Instant,
        syncState: String
    ) {
        eventsFlow.value = events.map { event ->
            if (event.id == eventId && event.deletedAt == null) {
                event.copy(
                    occurredAt = occurredAt,
                    timeZoneId = timeZoneId,
                    note = note,
                    updatedAt = updatedAt,
                    version = event.version + 1,
                    syncState = syncState
                )
            } else {
                event
            }
        }
    }

    override suspend fun upsertNote(note: NoteEntity) {
        notesFlow.value = notes.upsertById(note) { it.id }
    }

    override fun observeNotes(): Flow<List<NoteEntity>> {
        return notesFlow.map { notes ->
            notes.filter { it.deletedAt == null && it.archivedAt == null }
                .sortedWith(compareByDescending<NoteEntity> { it.pinned }.thenByDescending { it.updatedAt })
        }
    }

    override fun observeNotesForItem(itemId: String): Flow<List<NoteEntity>> {
        return notesFlow.map { notes ->
            notes.filter {
                it.deletedAt == null && it.archivedAt == null && it.linkedItemId == itemId
            }.sortedWith(compareByDescending<NoteEntity> { it.pinned }.thenByDescending { it.updatedAt })
        }
    }

    override suspend fun updateNote(
        noteId: String,
        title: String,
        body: String,
        linkedItemId: String?,
        linkedEventId: String?,
        pinned: Boolean,
        updatedAt: Instant,
        syncState: String
    ) {
        notesFlow.value = notes.map { note ->
            if (note.id == noteId && note.deletedAt == null) {
                note.copy(
                    title = title,
                    body = body,
                    linkedItemId = linkedItemId,
                    linkedEventId = linkedEventId,
                    pinned = pinned,
                    updatedAt = updatedAt,
                    version = note.version + 1,
                    syncState = syncState
                )
            } else {
                note
            }
        }
    }

    override suspend fun setNotePinned(
        noteId: String,
        pinned: Boolean,
        updatedAt: Instant,
        syncState: String
    ) {
        notesFlow.value = notes.map { note ->
            if (note.id == noteId && note.deletedAt == null) {
                note.copy(
                    pinned = pinned,
                    updatedAt = updatedAt,
                    version = note.version + 1,
                    syncState = syncState
                )
            } else {
                note
            }
        }
    }

    override suspend fun softDeleteNote(
        noteId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        notesFlow.value = notes.map { note ->
            if (note.id == noteId && note.deletedAt == null) {
                note.copy(
                    deletedAt = deletedAt,
                    updatedAt = deletedAt,
                    version = note.version + 1,
                    syncState = syncState
                )
            } else {
                note
            }
        }
    }
}

private inline fun <T> List<T>.upsertById(
    item: T,
    idSelector: (T) -> String
): List<T> {
    val id = idSelector(item)
    return if (any { idSelector(it) == id }) {
        map { if (idSelector(it) == id) item else it }
    } else {
        this + item
    }
}
