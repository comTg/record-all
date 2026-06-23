package com.vetoer.recordall.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SettingsViewModel(
    private val themePreferenceRepository: ThemePreferenceRepository,
    private val recordRepository: RecordRepository,
    private val noteRepository: NoteRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()

    val themeMode: StateFlow<ThemeMode> = themePreferenceRepository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeMode.SYSTEM
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferenceRepository.setThemeMode(mode)
        }
    }

    suspend fun buildJsonExport(): String {
        val today = LocalDate.now(zoneId)
        val active = recordRepository.observeItemOverviews(today, zoneId).first()
        val archived = recordRepository.observeArchivedItemOverviews(today, zoneId).first()
        val items = (active + archived).map { it.item }
        val events = recordRepository.observeAllEvents().first()
        val notes = noteRepository.observeNotes().first()
        return DataExporter.buildJson(items, events, notes, Instant.now().toString())
    }

    suspend fun buildCsvExport(): String {
        val today = LocalDate.now(zoneId)
        val active = recordRepository.observeItemOverviews(today, zoneId).first()
        val archived = recordRepository.observeArchivedItemOverviews(today, zoneId).first()
        val items = (active + archived).map { it.item }
        val events = recordRepository.observeAllEvents().first()
        return DataExporter.buildEventsCsv(items, events)
    }

    companion object {
        fun factory(
            themePreferenceRepository: ThemePreferenceRepository,
            recordRepository: RecordRepository,
            noteRepository: NoteRepository
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        themePreferenceRepository,
                        recordRepository,
                        noteRepository
                    ) as T
                }
            }
        }
    }
}
