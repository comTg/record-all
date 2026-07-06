package com.vetoer.recordall.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.time.currentDateFlow
import com.vetoer.recordall.core.model.EventRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.ceil

class CalendarViewModel(
    private val recordRepository: RecordRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val initialToday: LocalDate = LocalDate.now(zoneId)
    private val todayFlow: Flow<LocalDate> = currentDateFlow(zoneId)

    private val currentMonth = MutableStateFlow(YearMonth.from(initialToday))
    private val selectedDate = MutableStateFlow<LocalDate?>(initialToday)
    private val filterItemId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthEvents: Flow<List<EventRecord>> = currentMonth.flatMapLatest { month ->
        val start = month.atDay(1).atStartOfDay(zoneId).toInstant()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant()
        recordRepository.observeEventsInRange(start, end)
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        combine(currentMonth, todayFlow) { month, today -> MonthToday(month, today) },
        selectedDate,
        filterItemId,
        monthEvents,
        recordRepository.observeItemOverviews(today = initialToday, zoneId = zoneId)
    ) { monthToday, selected, filterId, events, overviews ->
        val month = monthToday.month
        val today = monthToday.today
        val itemById = overviews.associate { it.item.id.value to it.item }
        val eventUis = events
            .filter { filterId == null || it.itemId.value == filterId }
            .map { event ->
                val item = itemById[event.itemId.value]
                CalendarEventUi(
                    id = event.id.value,
                    itemName = item?.name ?: "已删除事项",
                    colorKey = item?.colorKey,
                    note = event.note,
                    date = event.occurredAt.atZone(zoneId).toLocalDate()
                )
            }
        val eventsByDay = eventUis.groupBy { it.date }

        CalendarUiState(
            month = month,
            monthLabel = "${month.year}年${month.monthValue}月",
            weeks = buildWeeks(month, eventsByDay, today),
            selectedDate = selected,
            selectedDayEvents = selected?.let { eventsByDay[it] }.orEmpty(),
            filterItemId = filterId,
            filterItems = overviews.map { CalendarFilterItem(it.item.id.value, it.item.name) },
            today = today
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(
            month = YearMonth.from(initialToday),
            monthLabel = "${initialToday.year}年${initialToday.monthValue}月",
            selectedDate = initialToday,
            today = initialToday
        )
    )

    fun showPreviousMonth() {
        currentMonth.value = currentMonth.value.minusMonths(1)
    }

    fun showNextMonth() {
        currentMonth.value = currentMonth.value.plusMonths(1)
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun setFilter(itemId: String?) {
        filterItemId.value = itemId
    }

    companion object {
        fun factory(recordRepository: RecordRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CalendarViewModel(recordRepository) as T
                }
            }
        }
    }
}

private data class MonthToday(
    val month: YearMonth,
    val today: LocalDate
)

private fun buildWeeks(
    month: YearMonth,
    eventsByDay: Map<LocalDate, List<CalendarEventUi>>,
    today: LocalDate
): List<List<CalendarDayUi>> {
    val firstOfMonth = month.atDay(1)
    val leadingOffset = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
    val gridStart = firstOfMonth.minusDays(leadingOffset.toLong())
    val totalCells = leadingOffset + month.lengthOfMonth()
    val weekCount = ceil(totalCells / 7.0).toInt()
    val cells = (0 until weekCount * 7).map { offset ->
        val date = gridStart.plusDays(offset.toLong())
        val dayEvents = eventsByDay[date].orEmpty()
        CalendarDayUi(
            date = date,
            inMonth = YearMonth.from(date) == month,
            eventCount = dayEvents.size,
            dotColorKeys = dayEvents.map { it.colorKey ?: "leaf" }.distinct().take(3),
            isToday = date == today
        )
    }
    return cells.chunked(7)
}

data class CalendarUiState(
    val month: YearMonth,
    val monthLabel: String,
    val weeks: List<List<CalendarDayUi>> = emptyList(),
    val selectedDate: LocalDate? = null,
    val selectedDayEvents: List<CalendarEventUi> = emptyList(),
    val filterItemId: String? = null,
    val filterItems: List<CalendarFilterItem> = emptyList(),
    val today: LocalDate
)

data class CalendarDayUi(
    val date: LocalDate,
    val inMonth: Boolean,
    val eventCount: Int,
    val dotColorKeys: List<String>,
    val isToday: Boolean
)

data class CalendarEventUi(
    val id: String,
    val itemName: String,
    val colorKey: String?,
    val note: String?,
    val date: LocalDate
)

data class CalendarFilterItem(
    val id: String,
    val name: String
)
