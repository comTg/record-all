package com.vetoer.recordall.feature.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.ItemOverview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    private val recordRepository: RecordRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val today: LocalDate = LocalDate.now(zoneId)
    private val currentMonth: YearMonth = YearMonth.from(today)

    val uiState: StateFlow<RecordsUiState> = combine(
        recordRepository.observeItemOverviews(today = today, zoneId = zoneId),
        recordRepository.observeMonthEventCount(month = currentMonth, zoneId = zoneId)
    ) { overviews, monthCount ->
        RecordsUiState(
            isLoading = false,
            today = today,
            headerDate = formatHeaderDate(today),
            items = overviews.map { it.toUi() },
            thisMonthRecordCount = monthCount,
            attentionCount = overviews.count { it.attentionRequired }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecordsUiState(
            isLoading = true,
            today = today,
            headerDate = formatHeaderDate(today)
        )
    )

    init {
        viewModelScope.launch {
            recordRepository.seedPreviewDataIfEmpty()
        }
    }

    fun observeEventsForItem(itemId: String): Flow<List<EventRecordUi>> {
        return recordRepository.observeEventsForItem(EntityId(itemId)).map { events ->
            events.map { it.toUi() }
        }
    }

    fun addItem(name: String, colorKey: String) {
        viewModelScope.launch {
            recordRepository.createItem(
                name = name,
                colorKey = colorKey
            )
        }
    }

    fun recordItem(itemId: String) {
        val note = "快速记录"
        viewModelScope.launch {
            recordRepository.recordEvent(
                itemId = EntityId(itemId),
                occurredAt = Instant.now(),
                timeZoneId = zoneId.id,
                note = note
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
        fun factory(recordRepository: RecordRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RecordsViewModel(recordRepository) as T
                }
            }
        }
    }
}

data class RecordsUiState(
    val isLoading: Boolean = false,
    val today: LocalDate,
    val headerDate: String,
    val items: List<RecordItemUi> = emptyList(),
    val thisMonthRecordCount: Int = 0,
    val attentionCount: Int = 0
)

data class RecordItemUi(
    val id: String,
    val name: String,
    val lastSummary: String,
    val daysSinceLast: Long?,
    val attentionRequired: Boolean,
    val colorKey: String?,
    val eventCount: Int
)

data class EventRecordUi(
    val id: String,
    val occurredDate: LocalDate,
    val note: String?
)

private fun formatHeaderDate(date: LocalDate): String {
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
    return "${date.monthValue}月${date.dayOfMonth}日 $weekday"
}

private fun formatMonthDay(date: LocalDate): String {
    return "${date.monthValue}月${date.dayOfMonth}日"
}
