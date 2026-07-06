package com.vetoer.recordall.core.domain.stats

import com.vetoer.recordall.core.model.EventRecord
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class IntervalStats(
    val totalCount: Int,
    val latestOccurredAt: Instant?,
    val averageIntervalDays: Double?,
    val longestIntervalDays: Long?
)

object IntervalStatsCalculator {
    fun calculate(events: List<EventRecord>): IntervalStats {
        val activeEvents = events
            .filter { it.deletedAt == null }
            .sortedBy { it.occurredAt }

        if (activeEvents.isEmpty()) {
            return IntervalStats(
                totalCount = 0,
                latestOccurredAt = null,
                averageIntervalDays = null,
                longestIntervalDays = null
            )
        }

        // 间隔按“日历日”计算,并以每条事件自身存储的时区判定它发生在哪一天,
        // 与首页“距今天数”(core:data mapper)口径一致:相邻事件即使只隔几小时,
        // 只要跨过零点也算 1 天,而不是按经过的 24 小时块取整。
        val occurredDates = activeEvents
            .map { it.occurredAt.atZone(it.zoneId()).toLocalDate() }
            .sorted()
        val intervals = occurredDates.zipWithNext { previous, next ->
            ChronoUnit.DAYS.between(previous, next)
        }

        return IntervalStats(
            totalCount = activeEvents.size,
            latestOccurredAt = activeEvents.last().occurredAt,
            averageIntervalDays = intervals.takeIf { it.isNotEmpty() }?.average(),
            longestIntervalDays = intervals.maxOrNull()
        )
    }

    private fun EventRecord.zoneId(): ZoneId =
        runCatching { ZoneId.of(timeZoneId) }.getOrDefault(ZoneId.systemDefault())
}
