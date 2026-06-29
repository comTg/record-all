package com.vetoer.recordall.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.model.ItemOverviewEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface RecordDao {
    @Transaction
    @Query(
        """
        SELECT
            trackable_items.*,
            latest.occurred_at AS last_occurred_at,
            latest.note AS latest_note,
            COUNT(events.id) AS event_count
        FROM trackable_items
        LEFT JOIN event_records AS latest
            ON latest.id = (
                SELECT id
                FROM event_records
                WHERE item_id = trackable_items.id
                    AND deleted_at IS NULL
                ORDER BY occurred_at DESC
                LIMIT 1
            )
        LEFT JOIN event_records AS events
            ON events.item_id = trackable_items.id
                AND events.deleted_at IS NULL
        WHERE trackable_items.deleted_at IS NULL
            AND trackable_items.archived_at IS NULL
        GROUP BY trackable_items.id
        ORDER BY
            CASE WHEN latest.occurred_at IS NULL THEN 1 ELSE 0 END,
            latest.occurred_at DESC,
            trackable_items.sort_order ASC,
            trackable_items.name ASC
        """
    )
    fun observeItemOverviews(): Flow<List<ItemOverviewEntity>>

    @Transaction
    @Query(
        """
        SELECT
            trackable_items.*,
            latest.occurred_at AS last_occurred_at,
            latest.note AS latest_note,
            COUNT(events.id) AS event_count
        FROM trackable_items
        LEFT JOIN event_records AS latest
            ON latest.id = (
                SELECT id
                FROM event_records
                WHERE item_id = trackable_items.id
                    AND deleted_at IS NULL
                ORDER BY occurred_at DESC
                LIMIT 1
            )
        LEFT JOIN event_records AS events
            ON events.item_id = trackable_items.id
                AND events.deleted_at IS NULL
        WHERE trackable_items.deleted_at IS NULL
            AND trackable_items.archived_at IS NOT NULL
        GROUP BY trackable_items.id
        ORDER BY
            trackable_items.archived_at DESC,
            trackable_items.name ASC
        """
    )
    fun observeArchivedItemOverviews(): Flow<List<ItemOverviewEntity>>

    @Query(
        """
        SELECT *
        FROM event_records
        WHERE item_id = :itemId
            AND deleted_at IS NULL
        ORDER BY occurred_at DESC
        """
    )
    fun observeEventsForItem(itemId: String): Flow<List<EventRecordEntity>>

    @Query(
        """
        SELECT COUNT(*)
        FROM event_records
        WHERE deleted_at IS NULL
            AND occurred_at >= :startInclusive
            AND occurred_at < :endExclusive
        """
    )
    fun observeEventCountBetween(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<Int>

    @Query(
        """
        SELECT *
        FROM event_records
        WHERE deleted_at IS NULL
            AND occurred_at >= :startInclusive
            AND occurred_at < :endExclusive
        ORDER BY occurred_at DESC
        """
    )
    fun observeEventsBetween(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<List<EventRecordEntity>>

    @Query(
        """
        SELECT *
        FROM event_records
        WHERE deleted_at IS NULL
        ORDER BY occurred_at DESC
        """
    )
    fun observeAllEvents(): Flow<List<EventRecordEntity>>

    @Query(
        """
        SELECT COUNT(*)
        FROM trackable_items
        WHERE deleted_at IS NULL
        """
    )
    suspend fun itemCount(): Int

    @Query(
        """
        SELECT MAX(sort_order)
        FROM trackable_items
        WHERE deleted_at IS NULL
        """
    )
    suspend fun maxSortOrder(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: TrackableItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<TrackableItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<EventRecordEntity>)

    @Query(
        """
        UPDATE event_records
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :eventId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteEvent(
        eventId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE trackable_items
        SET
            name = :name,
            color_key = :colorKey,
            icon_key = :iconKey,
            description = :description,
            reminder_enabled = :reminderEnabled,
            reminder_threshold_days = :reminderThresholdDays,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :itemId
            AND deleted_at IS NULL
        """
    )
    suspend fun updateItem(
        itemId: String,
        name: String,
        colorKey: String?,
        iconKey: String?,
        description: String?,
        reminderEnabled: Boolean,
        reminderThresholdDays: Int?,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE trackable_items
        SET
            archived_at = :archivedAt,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :itemId
            AND deleted_at IS NULL
        """
    )
    suspend fun setItemArchived(
        itemId: String,
        archivedAt: Instant?,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE trackable_items
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :itemId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteItem(
        itemId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE event_records
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE item_id = :itemId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteEventsForItem(
        itemId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Transaction
    suspend fun softDeleteItemAndEvents(
        itemId: String,
        deletedAt: Instant,
        syncState: String
    ) {
        softDeleteItem(itemId = itemId, deletedAt = deletedAt, syncState = syncState)
        softDeleteEventsForItem(itemId = itemId, deletedAt = deletedAt, syncState = syncState)
    }

    @Query(
        """
        UPDATE event_records
        SET
            occurred_at = :occurredAt,
            time_zone_id = :timeZoneId,
            note = :note,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :eventId
            AND deleted_at IS NULL
        """
    )
    suspend fun updateEvent(
        eventId: String,
        occurredAt: Instant,
        timeZoneId: String,
        note: String?,
        updatedAt: Instant,
        syncState: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query(
        """
        SELECT *
        FROM notes
        WHERE deleted_at IS NULL
            AND archived_at IS NULL
        ORDER BY pinned DESC, updated_at DESC
        """
    )
    fun observeNotes(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT *
        FROM notes
        WHERE deleted_at IS NULL
            AND archived_at IS NULL
            AND linked_item_id = :itemId
        ORDER BY pinned DESC, updated_at DESC
        """
    )
    fun observeNotesForItem(itemId: String): Flow<List<NoteEntity>>

    @Query(
        """
        UPDATE notes
        SET
            title = :title,
            body = :body,
            linked_item_id = :linkedItemId,
            linked_event_id = :linkedEventId,
            pinned = :pinned,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :noteId
            AND deleted_at IS NULL
        """
    )
    suspend fun updateNote(
        noteId: String,
        title: String,
        body: String,
        linkedItemId: String?,
        linkedEventId: String?,
        pinned: Boolean,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE notes
        SET
            pinned = :pinned,
            updated_at = :updatedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :noteId
            AND deleted_at IS NULL
        """
    )
    suspend fun setNotePinned(
        noteId: String,
        pinned: Boolean,
        updatedAt: Instant,
        syncState: String
    )

    @Query(
        """
        UPDATE notes
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :noteId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteNote(
        noteId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Transaction
    suspend fun upsertSeedData(
        items: List<TrackableItemEntity>,
        events: List<EventRecordEntity>
    ) {
        upsertItems(items)
        upsertEvents(events)
    }
}
