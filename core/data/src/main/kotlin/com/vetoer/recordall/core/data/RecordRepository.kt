package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.ItemOverview
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

interface RecordRepository {
    fun observeItemOverviews(
        today: LocalDate,
        zoneId: ZoneId
    ): Flow<List<ItemOverview>>

    fun observeMonthEventCount(
        month: YearMonth,
        zoneId: ZoneId
    ): Flow<Int>

    fun observeEventsForItem(itemId: EntityId): Flow<List<EventRecord>>

    suspend fun createItem(
        name: String,
        colorKey: String,
        reminderThresholdDays: Int? = null
    ): EntityId

    suspend fun recordEvent(
        itemId: EntityId,
        occurredAt: Instant,
        timeZoneId: String,
        note: String? = null
    ): EntityId

    suspend fun deleteEvent(eventId: EntityId)

    suspend fun seedPreviewDataIfEmpty()
}
