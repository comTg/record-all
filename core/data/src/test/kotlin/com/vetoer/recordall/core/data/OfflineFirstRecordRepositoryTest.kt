package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.model.EntityId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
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

    @Test
    fun updateItemWritesEditableFieldsAndMarksPendingUpdate() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "item-1" }
        )
        repository.createItem(name = "理发", colorKey = "coral")

        repository.updateItem(
            itemId = EntityId("item-1"),
            name = "剪发",
            colorKey = "blue",
            iconKey = "content_cut",
            description = "换一家店",
            reminderThresholdDays = 30
        )

        val item = dao.items.single()
        assertEquals("剪发", item.name)
        assertEquals("blue", item.colorKey)
        assertEquals("content_cut", item.iconKey)
        assertEquals("换一家店", item.description)
        assertTrue(item.reminderEnabled)
        assertEquals(30, item.reminderThresholdDays)
        assertEquals("PENDING_UPDATE", item.syncState)
        assertEquals(2, item.version)
    }

    @Test
    fun archiveItemHidesFromActiveOverviewAndUnarchiveRestores() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "item-1" }
        )
        val today = LocalDate.of(2026, 6, 9)
        val zone = ZoneId.of("America/Los_Angeles")
        repository.createItem(name = "理发", colorKey = "coral")

        repository.setItemArchived(EntityId("item-1"), archived = true)
        val activeAfterArchive = repository.observeItemOverviews(today, zone).first()
        val archived = repository.observeArchivedItemOverviews(today, zone).first()
        assertTrue(activeAfterArchive.isEmpty())
        assertEquals(1, archived.size)
        assertNotNull(dao.items.single().archivedAt)

        repository.setItemArchived(EntityId("item-1"), archived = false)
        val activeAfterUnarchive = repository.observeItemOverviews(today, zone).first()
        assertEquals(1, activeAfterUnarchive.size)
        assertNull(dao.items.single().archivedAt)
    }

    @Test
    fun deleteItemSoftDeletesItemAndEvents() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "item-1" }
        )
        val today = LocalDate.of(2026, 6, 9)
        val zone = ZoneId.of("America/Los_Angeles")
        repository.createItem(name = "理发", colorKey = "coral")
        repository.recordEvent(
            itemId = EntityId("item-1"),
            occurredAt = Instant.parse("2026-06-01T10:00:00Z"),
            timeZoneId = "America/Los_Angeles",
            note = null
        )

        repository.deleteItem(EntityId("item-1"))

        assertNotNull(dao.items.single().deletedAt)
        assertEquals("PENDING_DELETE", dao.items.single().syncState)
        assertNotNull(dao.events.single().deletedAt)
        assertEquals("PENDING_DELETE", dao.events.single().syncState)
        assertTrue(repository.observeItemOverviews(today, zone).first().isEmpty())
        assertTrue(repository.observeEventsForItem(EntityId("item-1")).first().isEmpty())
    }

    @Test
    fun updateEventModifiesOccurredAtAndNote() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "event-1" }
        )
        repository.recordEvent(
            itemId = EntityId("tennis"),
            occurredAt = Instant.parse("2026-06-01T10:00:00Z"),
            timeZoneId = "America/Los_Angeles",
            note = null
        )

        val updatedAt = Instant.parse("2026-06-05T08:00:00Z")
        repository.updateEvent(
            eventId = EntityId("event-1"),
            occurredAt = updatedAt,
            timeZoneId = "America/Los_Angeles",
            note = "改到周五"
        )

        val event = dao.events.single()
        assertEquals(updatedAt, event.occurredAt)
        assertEquals("改到周五", event.note)
        assertEquals("PENDING_UPDATE", event.syncState)
        assertEquals(2, event.version)
    }

    @Test
    fun createItemAssignsIncrementingSortOrder() = runTest {
        val dao = FakeRecordDao()
        var counter = 0
        val repository = OfflineFirstRecordRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "item-${counter++}" }
        )

        repository.createItem(name = "A", colorKey = "blue")
        repository.createItem(name = "B", colorKey = "coral")
        repository.createItem(name = "C", colorKey = "leaf")

        val sortOrders = dao.items.sortedBy { it.sortOrder }.map { it.sortOrder }
        assertEquals(listOf(0, 1, 2), sortOrders)
    }
}
