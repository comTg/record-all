package com.vetoer.recordall.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Note
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class NotesViewModel(
    private val noteRepository: NoteRepository,
    private val recordRepository: RecordRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val today: LocalDate = LocalDate.now(zoneId)

    val uiState: StateFlow<NotesUiState> = combine(
        noteRepository.observeNotes(),
        recordRepository.observeItemOverviews(today = today, zoneId = zoneId)
    ) { notes, overviews ->
        val nameById = overviews.associate { it.item.id.value to it.item.name }
        NotesUiState(
            isLoading = false,
            notes = notes.map { it.toUi(nameById) },
            linkableItems = overviews.map { LinkItemUi(it.item.id.value, it.item.name) }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotesUiState(isLoading = true)
    )

    fun addNote(title: String, body: String, linkedItemId: String?, pinned: Boolean) {
        viewModelScope.launch {
            noteRepository.createNote(
                title = title.trim(),
                body = body.trim(),
                linkedItemId = linkedItemId?.let { EntityId(it) },
                pinned = pinned
            )
        }
    }

    fun updateNote(
        noteId: String,
        title: String,
        body: String,
        linkedItemId: String?,
        pinned: Boolean
    ) {
        viewModelScope.launch {
            noteRepository.updateNote(
                noteId = EntityId(noteId),
                title = title.trim(),
                body = body.trim(),
                linkedItemId = linkedItemId?.let { EntityId(it) },
                pinned = pinned
            )
        }
    }

    fun togglePin(noteId: String, pinned: Boolean) {
        viewModelScope.launch {
            noteRepository.setPinned(EntityId(noteId), pinned = pinned)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            noteRepository.deleteNote(EntityId(noteId))
        }
    }

    private fun Note.toUi(nameById: Map<String, String>): NoteUi {
        val linkedId = linkedItemId?.value
        return NoteUi(
            id = id.value,
            title = title,
            body = body,
            pinned = pinned,
            linkedItemId = linkedId,
            linkedItemName = linkedId?.let { nameById[it] }
        )
    }

    companion object {
        fun factory(
            noteRepository: NoteRepository,
            recordRepository: RecordRepository
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NotesViewModel(noteRepository, recordRepository) as T
                }
            }
        }
    }
}

data class NotesUiState(
    val isLoading: Boolean = false,
    val notes: List<NoteUi> = emptyList(),
    val linkableItems: List<LinkItemUi> = emptyList()
)

data class NoteUi(
    val id: String,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val linkedItemId: String?,
    val linkedItemName: String?
)

data class LinkItemUi(
    val id: String,
    val name: String
)
