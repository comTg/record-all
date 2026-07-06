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

    @Test
    fun countsIntervalsByCalendarDayNotElapsedHours() {
        // 相邻两次仅隔 2 小时,但跨过零点 → 按日历日应计 1 天(而非按 24 小时块取整的 0)。
        val events = listOf(
            eventInZone("1", "2026-06-01T23:00:00Z", "UTC"),
            eventInZone("2", "2026-06-02T01:00:00Z", "UTC")
        )

        val stats = IntervalStatsCalculator.calculate(events)

        assertEquals(2, stats.totalCount)
        assertEquals(1.0, stats.averageIntervalDays)
        assertEquals(1, stats.longestIntervalDays)
    }

    @Test
    fun usesEachEventStoredTimeZoneToDecideTheDay() {
        // 每条事件用自身存储的时区判定“发生在哪一天”。
        val events = listOf(
            eventInZone("1", "2026-06-01T12:00:00Z", "UTC"),          // UTC → 2026-06-01
            eventInZone("2", "2026-06-02T02:00:00Z", "Asia/Shanghai") // +08:00 → 2026-06-02 10:00 → 2026-06-02
        )

        val stats = IntervalStatsCalculator.calculate(events)

        assertEquals(1, stats.longestIntervalDays)
    }

    private fun eventInZone(id: String, occurredAt: String, zoneId: String): EventRecord {
        val instant = Instant.parse(occurredAt)
        return EventRecord(
            id = EntityId(id),
            itemId = itemId,
            occurredAt = instant,
            timeZoneId = zoneId,
            createdAt = instant,
            updatedAt = instant
        )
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
