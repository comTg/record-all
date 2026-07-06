package com.vetoer.recordall.feature.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.time.currentDateFlow
import com.vetoer.recordall.core.domain.stats.IntervalStatsCalculator
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.ItemOverview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

class RecordsViewModel(
    private val recordRepository: RecordRepository,
    private val noteRepository: NoteRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val sortMode = MutableStateFlow(RecordSortMode.RECENT)
    private val todayFlow: Flow<LocalDate> = currentDateFlow(zoneId)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<RecordsUiState> = combine(
        todayFlow.flatMapLatest { day ->
            combine(
                recordRepository.observeItemOverviews(today = day, zoneId = zoneId),
                recordRepository.observeMonthEventCount(month = YearMonth.from(day), zoneId = zoneId)
            ) { overviews, monthCount -> DayOverview(day, overviews, monthCount) }
        },
        sortMode
    ) { dayOverview, mode ->
        RecordsUiState(
            isLoading = false,
            today = dayOverview.day,
            headerDate = formatHeaderDate(dayOverview.day),
            items = dayOverview.overviews.map { it.toUi() }.sortedByMode(mode),
            thisMonthRecordCount = dayOverview.monthCount,
            attentionCount = dayOverview.overviews.count { it.attentionRequired },
            sortMode = mode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecordsUiState(
            isLoading = true,
            today = LocalDate.now(zoneId),
            headerDate = formatHeaderDate(LocalDate.now(zoneId))
        )
    )

    fun observeItemDetail(itemId: String): Flow<RecordDetailUi> {
        return combine(
            recordRepository.observeEventsForItem(EntityId(itemId)),
            noteRepository.observeNotesForItem(EntityId(itemId))
        ) { events, notes ->
            val stats = IntervalStatsCalculator.calculate(events)
            RecordDetailUi(
                events = events.map { it.toUi() },
                totalCount = stats.totalCount,
                averageIntervalDays = stats.averageIntervalDays,
                longestIntervalDays = stats.longestIntervalDays,
                linkedNotes = notes.map { it.title.ifBlank { "(无标题)" } }
            )
        }
    }

    fun observeArchivedItems(): Flow<List<RecordItemUi>> {
        return recordRepository.observeArchivedItemOverviews(today = LocalDate.now(zoneId), zoneId = zoneId)
            .map { overviews -> overviews.map { it.toUi() }.sortedBy { it.name } }
    }

    fun setSortMode(mode: RecordSortMode) {
        sortMode.value = mode
    }

    fun addItem(
        name: String,
        colorKey: String,
        iconKey: String?,
        description: String?,
        reminderThresholdDays: Int?
    ) {
        viewModelScope.launch {
            recordRepository.createItem(
                name = name,
                colorKey = colorKey,
                iconKey = iconKey,
                description = description?.trim()?.takeIf { it.isNotBlank() },
                reminderThresholdDays = reminderThresholdDays
            )
        }
    }

    fun updateItem(
        itemId: String,
        name: String,
        colorKey: String,
        iconKey: String?,
        description: String?,
        reminderThresholdDays: Int?
    ) {
        viewModelScope.launch {
            recordRepository.updateItem(
                itemId = EntityId(itemId),
                name = name,
                colorKey = colorKey,
                iconKey = iconKey,
                description = description?.trim()?.takeIf { it.isNotBlank() },
                reminderThresholdDays = reminderThresholdDays
            )
        }
    }

    fun setItemArchived(itemId: String, archived: Boolean) {
        viewModelScope.launch {
            recordRepository.setItemArchived(EntityId(itemId), archived = archived)
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            recordRepository.deleteItem(EntityId(itemId))
        }
    }

    fun recordItem(itemId: String) {
        viewModelScope.launch {
            recordRepository.recordEvent(
                itemId = EntityId(itemId),
                occurredAt = Instant.now(),
                timeZoneId = zoneId.id,
                note = null
            )
        }
    }

    fun recordItem(
        itemId: String,
        occurredDate: LocalDate,
        note: String?
    ) {
        viewModelScope.launch {
            recordRepository.recordEvent(
                itemId = EntityId(itemId),
                occurredAt = occurredDate.atStartOfDay(zoneId).toInstant(),
                timeZoneId = zoneId.id,
                note = note?.trim()?.takeIf { it.isNotBlank() }
            )
        }
    }

    fun updateEvent(
        eventId: String,
        occurredDate: LocalDate,
        note: String?
    ) {
        viewModelScope.launch {
            recordRepository.updateEvent(
                eventId = EntityId(eventId),
                occurredAt = occurredDate.atStartOfDay(zoneId).toInstant(),
                timeZoneId = zoneId.id,
                note = note?.trim()?.takeIf { it.isNotBlank() }
            )
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            recordRepository.deleteEvent(
                eventId = EntityId(eventId)
            )
        }
    }

    private fun ItemOverview.toUi(): RecordItemUi {
        val occurredDate = lastOccurredAt?.atZone(zoneId)?.toLocalDate()
        val baseSummary = occurredDate?.let { "上次 ${formatMonthDay(it)}" }
        val lastSummary = when {
            baseSummary == null -> "尚未记录"
            item.reminderThresholdDays != null -> "$baseSummary · ${item.reminderThresholdDays}天提醒"
            latestNote != null -> "$baseSummary · 有笔记"
            daysSinceLast == 0L -> "今天已记录"
            else -> baseSummary
        }

        return RecordItemUi(
            id = item.id.value,
            name = item.name,
            lastSummary = lastSummary,
            daysSinceLast = daysSinceLast,
            attentionRequired = attentionRequired,
            colorKey = item.colorKey,
            iconKey = item.iconKey,
            description = item.description,
            reminderThresholdDays = item.reminderThresholdDays,
            sortOrder = item.sortOrder,
            eventCount = eventCount
        )
    }

    private fun EventRecord.toUi(): EventRecordUi {
        return EventRecordUi(
            id = id.value,
            occurredDate = occurredAt.atZone(zoneId).toLocalDate(),
            note = note
        )
    }

    companion object {
        fun factory(
            recordRepository: RecordRepository,
            noteRepository: NoteRepository
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RecordsViewModel(recordRepository, noteRepository) as T
                }
            }
        }
    }
}

private data class DayOverview(
    val day: LocalDate,
    val overviews: List<ItemOverview>,
    val monthCount: Int
)

enum class RecordSortMode(val label: String) {
    RECENT("最近记录"),
    NAME("名称"),
    ADDED("添加顺序")
}

private fun List<RecordItemUi>.sortedByMode(mode: RecordSortMode): List<RecordItemUi> {
    return when (mode) {
        RecordSortMode.RECENT -> sortedWith(
            compareBy({ it.daysSinceLast ?: Long.MAX_VALUE }, { it.name })
        )
        RecordSortMode.NAME -> sortedWith(compareBy { it.name })
        RecordSortMode.ADDED -> sortedWith(compareBy({ it.sortOrder }, { it.name }))
    }
}

data class RecordsUiState(
    val isLoading: Boolean = false,
    val today: LocalDate,
    val headerDate: String,
    val items: List<RecordItemUi> = emptyList(),
    val thisMonthRecordCount: Int = 0,
    val attentionCount: Int = 0,
    val sortMode: RecordSortMode = RecordSortMode.RECENT
)

data class RecordItemUi(
    val id: String,
    val name: String,
    val lastSummary: String,
    val daysSinceLast: Long?,
    val attentionRequired: Boolean,
    val colorKey: String?,
    val iconKey: String? = null,
    val description: String? = null,
    val reminderThresholdDays: Int? = null,
    val sortOrder: Int = 0,
    val eventCount: Int
)

data class EventRecordUi(
    val id: String,
    val occurredDate: LocalDate,
    val note: String?
)

data class RecordDetailUi(
    val events: List<EventRecordUi> = emptyList(),
    val totalCount: Int = 0,
    val averageIntervalDays: Double? = null,
    val longestIntervalDays: Long? = null,
    val linkedNotes: List<String> = emptyList()
)

private fun formatHeaderDate(date: LocalDate): String {
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
    return "${date.monthValue}月${date.dayOfMonth}日 $weekday"
}

private fun formatMonthDay(date: LocalDate): String {
    return "${date.monthValue}月${date.dayOfMonth}日"
}
