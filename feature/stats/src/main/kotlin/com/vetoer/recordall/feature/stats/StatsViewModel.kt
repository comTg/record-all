package com.vetoer.recordall.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.time.currentDateFlow
import com.vetoer.recordall.core.domain.stats.IntervalStatsCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class StatsViewModel(
    private val recordRepository: RecordRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val todayFlow: Flow<LocalDate> = currentDateFlow(zoneId)

    val uiState: StateFlow<StatsUiState> = combine(
        recordRepository.observeAllEvents(),
        recordRepository.observeItemOverviews(today = LocalDate.now(zoneId), zoneId = zoneId),
        todayFlow
    ) { events, overviews, today ->
        val eventsByItem = events.groupBy { it.itemId.value }
        val itemStats = overviews.map { overview ->
            val itemEvents = eventsByItem[overview.item.id.value].orEmpty()
            val stats = IntervalStatsCalculator.calculate(itemEvents)
            ItemStatUi(
                id = overview.item.id.value,
                name = overview.item.name,
                colorKey = overview.item.colorKey,
                count = stats.totalCount,
                averageIntervalDays = stats.averageIntervalDays,
                lastDate = stats.latestOccurredAt?.atZone(zoneId)?.toLocalDate()
            )
        }.sortedByDescending { it.count }

        val perItemAverages = itemStats.mapNotNull { it.averageIntervalDays }
        val months = (0 until MONTH_WINDOW).map {
            YearMonth.from(today).minusMonths((MONTH_WINDOW - 1 - it).toLong())
        }
        val countByMonth = events.groupingBy {
            YearMonth.from(it.occurredAt.atZone(zoneId).toLocalDate())
        }.eachCount()
        val weekdayCounts = IntArray(7)
        events.forEach { event ->
            val index = event.occurredAt.atZone(zoneId).toLocalDate().dayOfWeek.value - 1
            weekdayCounts[index]++
        }

        StatsUiState(
            isLoading = false,
            totalEvents = events.size,
            trackedItems = overviews.size,
            averageIntervalDays = perItemAverages.takeIf { it.isNotEmpty() }?.average(),
            mostActiveName = itemStats.firstOrNull { it.count > 0 }?.name,
            monthlyBars = months.map { MonthlyBar("${it.monthValue}月", countByMonth[it] ?: 0) },
            weekdayCounts = weekdayCounts.toList(),
            itemStats = itemStats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(isLoading = true)
    )

    companion object {
        private const val MONTH_WINDOW = 12

        fun factory(recordRepository: RecordRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StatsViewModel(recordRepository) as T
                }
            }
        }
    }
}

data class StatsUiState(
    val isLoading: Boolean = false,
    val totalEvents: Int = 0,
    val trackedItems: Int = 0,
    val averageIntervalDays: Double? = null,
    val mostActiveName: String? = null,
    val monthlyBars: List<MonthlyBar> = emptyList(),
    val weekdayCounts: List<Int> = emptyList(),
    val itemStats: List<ItemStatUi> = emptyList()
)

data class MonthlyBar(
    val label: String,
    val count: Int
)

data class ItemStatUi(
    val id: String,
    val name: String,
    val colorKey: String?,
    val count: Int,
    val averageIntervalDays: Double?,
    val lastDate: LocalDate?
)
