package com.vetoer.recordall.core.common.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class DaysSinceFormatterTest {
    @Test
    fun returnsZeroForToday() {
        val result = DaysSinceFormatter.daysBetween(
            lastDate = LocalDate.parse("2026-06-09"),
            today = LocalDate.parse("2026-06-09")
        )

        assertEquals(0, result)
    }

    @Test
    fun returnsPositiveDayDistance() {
        val result = DaysSinceFormatter.daysBetween(
            lastDate = LocalDate.parse("2026-05-04"),
            today = LocalDate.parse("2026-06-09")
        )

        assertEquals(36, result)
    }
}
