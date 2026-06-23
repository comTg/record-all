package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.data.mapper.toModel
import com.vetoer.recordall.core.database.RecordDao
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Note
import com.vetoer.recordall.core.model.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID

class OfflineFirstNoteRepository(
    private val recordDao: RecordDao,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : NoteRepository {
    override fun observeNotes(): Flow<List<Note>> {
        return recordDao.observeNotes().map { notes -> notes.map { it.toModel() } }
    }

    override fun observeNotesForItem(itemId: EntityId): Flow<List<Note>> {
        return recordDao.observeNotesForItem(itemId.value).map { notes -> notes.map { it.toModel() } }
    }

    override suspend fun createNote(
        title: String,
        body: String,
        linkedItemId: EntityId?,
        linkedEventId: EntityId?,
        pinned: Boolean
    ): EntityId {
        val now = clock.instant()
        val id = EntityId(idGenerator())
        recordDao.upsertNote(
            NoteEntity(
                id = id.value,
                title = title,
                body = body,
                linkedItemId = linkedItemId?.value,
                linkedEventId = linkedEventId?.value,
                pinned = pinned,
                archivedAt = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                version = 1,
                syncState = SyncState.LOCAL_ONLY.name
            )
        )
        return id
    }

    override suspend fun updateNote(
        noteId: EntityId,
        title: String,
        body: String,
        linkedItemId: EntityId?,
        linkedEventId: EntityId?,
        pinned: Boolean
    ) {
        recordDao.updateNote(
            noteId = noteId.value,
            title = title,
            body = body,
            linkedItemId = linkedItemId?.value,
            linkedEventId = linkedEventId?.value,
            pinned = pinned,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun setPinned(noteId: EntityId, pinned: Boolean) {
        recordDao.setNotePinned(
            noteId = noteId.value,
            pinned = pinned,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun deleteNote(noteId: EntityId) {
        recordDao.softDeleteNote(
            noteId = noteId.value,
            deletedAt = clock.instant(),
            syncState = SyncState.PENDING_DELETE.name
        )
    }
}
