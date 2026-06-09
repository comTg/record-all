package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.database.RecordDao
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.model.ItemOverviewEntity
import com.vetoer.recordall.core.model.EntityId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class OfflineFirstRecordRepositoryTest {
    private val clock = Clock.fixed(
        Instant.parse("2026-06-09T12:00:00Z"),
        ZoneId.of("America/Los_Angeles")
    )

    @Test
    fun createItemWritesDefaults() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "new-item" }
        )

        val id = repository.createItem(
            name = "跑步",
            colorKey = "blue",
            reminderThresholdDays = 7
        )

        val item = dao.items.single()
        assertEquals(EntityId("new-item"), id)
        assertEquals("跑步", item.name)
        assertEquals("blue", item.colorKey)
        assertTrue(item.reminderEnabled)
        assertEquals(7, item.reminderThresholdDays)
        assertEquals(clock.instant(), item.createdAt)
    }

    @Test
    fun recordEventWritesEventForItem() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "new-event" }
        )
        val occurredAt = Instant.parse("2026-06-09T10:30:00Z")

        val id = repository.recordEvent(
            itemId = EntityId("tennis"),
            occurredAt = occurredAt,
            timeZoneId = "America/Los_Angeles",
            note = "快速记录"
        )

        val event = dao.events.single()
        assertEquals(EntityId("new-event"), id)
        assertEquals("tennis", event.itemId)
        assertEquals(occurredAt, event.occurredAt)
        assertEquals("America/Los_Angeles", event.timeZoneId)
        assertEquals("快速记录", event.note)
    }

    @Test
    fun seedPreviewDataOnlyRunsForEmptyDatabase() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock
        )

        repository.seedPreviewDataIfEmpty()
        val seededItemCount = dao.items.size
        val seededEventCount = dao.events.size
        repository.seedPreviewDataIfEmpty()

        assertEquals(4, seededItemCount)
        assertEquals(7, seededEventCount)
        assertEquals(seededItemCount, dao.items.size)
        assertEquals(seededEventCount, dao.events.size)
        assertFalse(dao.items.any { it.deletedAt != null })
    }

    @Test
    fun deleteEventSoftDeletesAndHidesEventFromQueries() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock
        )
        dao.upsertEvent(
            EventRecordEntity(
                id = "event-1",
                itemId = "tennis",
                occurredAt = Instant.parse("2026-06-09T10:30:00Z"),
                timeZoneId = "America/Los_Angeles",
                note = "练反手",
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
                deletedAt = null,
                version = 1,
                syncState = "LOCAL_ONLY"
            )
        )

        repository.deleteEvent(EntityId("event-1"))

        val storedEvent = dao.events.single()
        val visibleEvents = repository.observeEventsForItem(EntityId("tennis")).first()
        assertNotNull(storedEvent.deletedAt)
        assertEquals(2, storedEvent.version)
        assertEquals("PENDING_DELETE", storedEvent.syncState)
        assertTrue(visibleEvents.isEmpty())
    }
}

private class FakeRecordDao : RecordDao {
    private val itemsFlow = MutableStateFlow<List<TrackableItemEntity>>(emptyList())
    private val eventsFlow = MutableStateFlow<List<EventRecordEntity>>(emptyList())

    val items: List<TrackableItemEntity>
        get() = itemsFlow.value

    val events: List<EventRecordEntity>
        get() = eventsFlow.value

    override fun observeItemOverviews(): Flow<List<ItemOverviewEntity>> {
        return itemsFlow.map { items ->
            items.map { item ->
                val itemEvents = events.filter { event ->
                    event.itemId == item.id && event.deletedAt == null
                }
                val latest = itemEvents.maxByOrNull { it.occurredAt }
                ItemOverviewEntity(
                    item = item,
                    lastOccurredAt = latest?.occurredAt,
                    latestNote = latest?.note,
                    eventCount = itemEvents.size
                )
            }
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

    override suspend fun itemCount(): Int {
        return items.size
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

    override suspend fun upsertNote(note: NoteEntity) = Unit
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
