package com.vetoer.recordall.core.domain.stats

import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntervalStatsCalculatorTest {
    private val itemId = EntityId("tennis")

    @Test
    fun returnsEmptyStatsForNoEvents() {
        val stats = IntervalStatsCalculator.calculate(emptyList())

        assertEquals(0, stats.totalCount)
        assertNull(stats.latestOccurredAt)
        assertNull(stats.averageIntervalDays)
        assertNull(stats.longestIntervalDays)
    }

    @Test
    fun calculatesLatestAverageAndLongestIntervals() {
        val events = listOf(
            event("1", "2026-06-01T10:00:00Z"),
            event("2", "2026-06-05T10:00:00Z"),
            event("3", "2026-06-14T10:00:00Z")
        )

        val stats = IntervalStatsCalculator.calculate(events)

        assertEquals(3, stats.totalCount)
        assertEquals(Instant.parse("2026-06-14T10:00:00Z"), stats.latestOccurredAt)
        assertEquals(6.5, stats.averageIntervalDays)
        assertEquals(9, stats.longestIntervalDays)
    }

    private fun event(id: String, occurredAt: String): EventRecord {
        val instant = Instant.parse(occurredAt)
        return EventRecord(
            id = EntityId(id),
            itemId = itemId,
            occurredAt = instant,
            timeZoneId = "America/Los_Angeles",
            createdAt = instant,
            updatedAt = instant
        )
    }
}
