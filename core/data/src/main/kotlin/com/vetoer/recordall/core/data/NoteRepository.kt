package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Note
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeNotes(): Flow<List<Note>>

    fun observeNotesForItem(itemId: EntityId): Flow<List<Note>>

    suspend fun createNote(
        title: String,
        body: String,
        linkedItemId: EntityId? = null,
        linkedEventId: EntityId? = null,
        pinned: Boolean = false
    ): EntityId

    suspend fun updateNote(
        noteId: EntityId,
        title: String,
        body: String,
        linkedItemId: EntityId? = null,
        linkedEventId: EntityId? = null,
        pinned: Boolean = false
    )

    suspend fun setPinned(noteId: EntityId, pinned: Boolean)

    suspend fun deleteNote(noteId: EntityId)
}
