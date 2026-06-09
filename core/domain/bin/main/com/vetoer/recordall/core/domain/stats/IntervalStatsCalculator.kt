package com.vetoer.recordall.core.domain.stats

import com.vetoer.recordall.core.model.EventRecord
import java.time.Duration
import java.time.Instant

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

        val intervals = activeEvents
            .zipWithNext()
            .map { (previous, next) ->
                Duration.between(previous.occurredAt, next.occurredAt).toDays()
            }

        return IntervalStats(
            totalCount = activeEvents.size,
            latestOccurredAt = activeEvents.last().occurredAt,
            averageIntervalDays = intervals.takeIf { it.isNotEmpty() }?.average(),
            longestIntervalDays = intervals.maxOrNull()
        )
    }
}
