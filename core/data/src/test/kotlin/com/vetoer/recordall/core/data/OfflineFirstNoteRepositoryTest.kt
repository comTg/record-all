package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.model.EntityId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class OfflineFirstNoteRepositoryTest {
    private val clock = Clock.fixed(
        Instant.parse("2026-06-09T12:00:00Z"),
        ZoneId.of("America/Los_Angeles")
    )

    @Test
    fun createNoteWritesDefaults() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstNoteRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "note-1" }
        )

        val id = repository.createNote(
            title = "网球计划",
            body = "练反手",
            linkedItemId = EntityId("tennis")
        )

        val note = dao.notes.single()
        assertEquals(EntityId("note-1"), id)
        assertEquals("网球计划", note.title)
        assertEquals("练反手", note.body)
        assertEquals("tennis", note.linkedItemId)
        assertFalse(note.pinned)
        assertEquals("LOCAL_ONLY", note.syncState)
        assertEquals(clock.instant(), note.createdAt)
    }

    @Test
    fun observeNotesPutsPinnedFirst() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstNoteRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = sequentialIds()
        )

        repository.createNote(title = "A", body = "a")
        val second = repository.createNote(title = "B", body = "b")
        repository.setPinned(second, pinned = true)

        val notes = repository.observeNotes().first()
        assertEquals(2, notes.size)
        assertEquals(second, notes.first().id)
        assertTrue(notes.first().pinned)
    }

    @Test
    fun updateNoteChangesFieldsAndMarksPendingUpdate() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstNoteRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "note-1" }
        )
        repository.createNote(title = "A", body = "a")

        repository.updateNote(
            noteId = EntityId("note-1"),
            title = "A2",
            body = "a2",
            linkedItemId = EntityId("tennis"),
            pinned = true
        )

        val note = dao.notes.single()
        assertEquals("A2", note.title)
        assertEquals("a2", note.body)
        assertEquals("tennis", note.linkedItemId)
        assertTrue(note.pinned)
        assertEquals("PENDING_UPDATE", note.syncState)
        assertEquals(2, note.version)
    }

    @Test
    fun deleteNoteSoftDeletesAndHides() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstNoteRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = { "note-1" }
        )
        repository.createNote(title = "A", body = "a")

        repository.deleteNote(EntityId("note-1"))

        assertTrue(repository.observeNotes().first().isEmpty())
        assertNotNull(dao.notes.single().deletedAt)
        assertEquals("PENDING_DELETE", dao.notes.single().syncState)
    }

    @Test
    fun observeNotesForItemFiltersByLink() = runTest {
        val dao = FakeRecordDao()
        val repository = OfflineFirstNoteRepository(
            recordDao = dao,
            clock = clock,
            idGenerator = sequentialIds()
        )

        repository.createNote(title = "linked", body = "x", linkedItemId = EntityId("tennis"))
        repository.createNote(title = "standalone", body = "y")

        val tennisNotes = repository.observeNotesForItem(EntityId("tennis")).first()
        assertEquals(1, tennisNotes.size)
        assertEquals("linked", tennisNotes.first().title)
    }
}

private fun sequentialIds(): () -> String {
    var index = 0
    return { "note-${index++}" }
}
