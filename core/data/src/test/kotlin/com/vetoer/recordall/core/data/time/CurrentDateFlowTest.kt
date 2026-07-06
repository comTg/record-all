package com.vetoer.recordall.core.data.time

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CurrentDateFlowTest {
    @Test
    fun emitsInitialDateThenOnlyOnRollover() = runTest {
        // 复查三次:同一天的重复值应被 distinctUntilChanged 过滤,只在跨零点时再次发射。
        val provided = ArrayDeque(
            listOf(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 2)
            )
        )

        val emitted = currentDateFlow(
            zoneId = ZoneOffset.UTC,
            checkIntervalMillis = 1_000L,
            dateProvider = { provided.removeFirst() }
        ).take(2).toList()

        assertEquals(
            listOf(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2)),
            emitted
        )
    }
}
