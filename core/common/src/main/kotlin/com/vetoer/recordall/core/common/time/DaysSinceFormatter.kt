package com.vetoer.recordall.core.common.time

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object DaysSinceFormatter {
    fun daysBetween(lastDate: LocalDate, today: LocalDate): Long {
        return ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0)
    }
}
