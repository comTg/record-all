package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.data.mapper.toModel
import com.vetoer.recordall.core.database.RecordDao
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import com.vetoer.recordall.core.model.ItemOverview
import com.vetoer.recordall.core.model.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

class OfflineFirstRecordRepository(
    private val recordDao: RecordDao,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : RecordRepository {
    override fun observeItemOverviews(
        today: LocalDate,
        zoneId: ZoneId
    ): Flow<List<ItemOverview>> {
        return recordDao.observeItemOverviews().map { overviews ->
            overviews.map { it.toModel(today = today, zoneId = zoneId) }
        }
    }

    override fun observeArchivedItemOverviews(
        today: LocalDate,
        zoneId: ZoneId
    ): Flow<List<ItemOverview>> {
        return recordDao.observeArchivedItemOverviews().map { overviews ->
            overviews.map { it.toModel(today = today, zoneId = zoneId) }
        }
    }

    override fun observeMonthEventCount(
        month: YearMonth,
        zoneId: ZoneId
    ): Flow<Int> {
        val start = month.atDay(1).atStartOfDay(zoneId).toInstant()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant()
        return recordDao.observeEventCountBetween(startInclusive = start, endExclusive = end)
    }

    override fun observeEventsForItem(itemId: EntityId): Flow<List<EventRecord>> {
        return recordDao.observeEventsForItem(itemId.value).map { events ->
            events.map { it.toModel() }
        }
    }

    override fun observeEventsInRange(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<List<EventRecord>> {
        return recordDao.observeEventsBetween(startInclusive, endExclusive).map { events ->
            events.map { it.toModel() }
        }
    }

    override fun observeAllEvents(): Flow<List<EventRecord>> {
        return recordDao.observeAllEvents().map { events ->
            events.map { it.toModel() }
        }
    }

    override suspend fun createItem(
        name: String,
        colorKey: String,
        iconKey: String?,
        description: String?,
        reminderThresholdDays: Int?
    ): EntityId {
        val now = clock.instant()
        val id = EntityId(idGenerator())
        val nextSortOrder = (recordDao.maxSortOrder() ?: -1) + 1
        recordDao.upsertItem(
            TrackableItemEntity(
                id = id.value,
                name = name,
                description = description,
                iconKey = iconKey,
                colorKey = colorKey,
                sortOrder = nextSortOrder,
                archivedAt = null,
                reminderEnabled = reminderThresholdDays != null,
                reminderThresholdDays = reminderThresholdDays,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                version = 1,
                syncState = SyncState.LOCAL_ONLY.name
            )
        )
        return id
    }

    override suspend fun updateItem(
        itemId: EntityId,
        name: String,
        colorKey: String?,
        iconKey: String?,
        description: String?,
        reminderThresholdDays: Int?
    ) {
        recordDao.updateItem(
            itemId = itemId.value,
            name = name,
            colorKey = colorKey,
            iconKey = iconKey,
            description = description,
            reminderEnabled = reminderThresholdDays != null,
            reminderThresholdDays = reminderThresholdDays,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun setItemArchived(itemId: EntityId, archived: Boolean) {
        recordDao.setItemArchived(
            itemId = itemId.value,
            archivedAt = if (archived) clock.instant() else null,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun deleteItem(itemId: EntityId) {
        recordDao.softDeleteItemAndEvents(
            itemId = itemId.value,
            deletedAt = clock.instant(),
            syncState = SyncState.PENDING_DELETE.name
        )
    }

    override suspend fun recordEvent(
        itemId: EntityId,
        occurredAt: Instant,
        timeZoneId: String,
        note: String?
    ): EntityId {
        val now = clock.instant()
        val id = EntityId(idGenerator())
        recordDao.upsertEvent(
            EventRecordEntity(
                id = id.value,
                itemId = itemId.value,
                occurredAt = occurredAt,
                timeZoneId = timeZoneId,
                note = note,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                version = 1,
                syncState = SyncState.LOCAL_ONLY.name
            )
        )
        return id
    }

    override suspend fun updateEvent(
        eventId: EntityId,
        occurredAt: Instant,
        timeZoneId: String,
        note: String?
    ) {
        recordDao.updateEvent(
            eventId = eventId.value,
            occurredAt = occurredAt,
            timeZoneId = timeZoneId,
            note = note,
            updatedAt = clock.instant(),
            syncState = SyncState.PENDING_UPDATE.name
        )
    }

    override suspend fun deleteEvent(eventId: EntityId) {
        recordDao.softDeleteEvent(
            eventId = eventId.value,
            deletedAt = clock.instant(),
            syncState = SyncState.PENDING_DELETE.name
        )
    }

    override suspend fun seedPreviewDataIfEmpty() {
        if (recordDao.itemCount() > 0) return

        val zoneId = clock.zone
        val now = clock.instant()
        val items = listOf(
            seedItem(
                id = "haircut",
                name = "理发",
                colorKey = "coral",
                sortOrder = 0,
                reminderThresholdDays = 30,
                now = now
            ),
            seedItem(
                id = "tennis",
                name = "打网球",
                colorKey = "leaf",
                sortOrder = 1,
                reminderThresholdDays = null,
                now = now
            ),
            seedItem(
                id = "checkup",
                name = "体检",
                colorKey = "blue",
                sortOrder = 2,
                reminderThresholdDays = null,
                now = now
            ),
            seedItem(
                id = "toothbrush",
                name = "换牙刷",
                colorKey = "amber",
                sortOrder = 3,
                reminderThresholdDays = 45,
                now = now
            )
        )
        val events = listOf(
            seedEvent("haircut-2026-05-03", "haircut", LocalDate.of(2026, 5, 3), zoneId, now, "修短一点，下一次可以试试新的店"),
            seedEvent("haircut-2026-03-28", "haircut", LocalDate.of(2026, 3, 28), zoneId, now, null),
            seedEvent("tennis-2026-06-03", "tennis", LocalDate.of(2026, 6, 3), zoneId, now, "反手还要练，晚上场地更舒服"),
            seedEvent("tennis-2026-05-24", "tennis", LocalDate.of(2026, 5, 24), zoneId, now, null),
            seedEvent("tennis-2026-05-11", "tennis", LocalDate.of(2026, 5, 11), zoneId, now, null),
            seedEvent("checkup-2026-03-18", "checkup", LocalDate.of(2026, 3, 18), zoneId, now, null),
            seedEvent("toothbrush-2026-05-24", "toothbrush", LocalDate.of(2026, 5, 24), zoneId, now, null)
        )

        recordDao.upsertSeedData(items = items, events = events)
    }

    private fun seedItem(
        id: String,
        name: String,
        colorKey: String,
        sortOrder: Int,
        reminderThresholdDays: Int?,
        now: Instant
    ): TrackableItemEntity {
        return TrackableItemEntity(
            id = id,
            name = name,
            description = null,
            iconKey = null,
            colorKey = colorKey,
            sortOrder = sortOrder,
            archivedAt = null,
            reminderEnabled = reminderThresholdDays != null,
            reminderThresholdDays = reminderThresholdDays,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            version = 1,
            syncState = SyncState.LOCAL_ONLY.name
        )
    }

    private fun seedEvent(
        id: String,
        itemId: String,
        occurredDate: LocalDate,
        zoneId: ZoneId,
        now: Instant,
        note: String?
    ): EventRecordEntity {
        return EventRecordEntity(
            id = id,
            itemId = itemId,
            occurredAt = occurredDate.atStartOfDay(zoneId).toInstant(),
            timeZoneId = zoneId.id,
            note = note,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            version = 1,
            syncState = SyncState.LOCAL_ONLY.name
        )
    }
}
